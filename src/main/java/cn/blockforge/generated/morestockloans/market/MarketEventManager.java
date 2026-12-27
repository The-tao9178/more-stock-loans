package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * 「事件股价」的服务器端大脑：定时抽新闻、改股价、换 CEO、开公司、退市、排连锁、发全服公告。
 *
 * <p>节奏：每 {@link #EVENT_INTERVAL_TICKS} tick（75 秒）开一次「新闻时段」，每次抽 1 条事件，
 * 如果之前排的连锁刚好到点，就先补一条后续报道。公司上市/退市交给
 * {@link CompanyLifecycle}，每 10 分钟体检一次，也可能什么都没发生。
 *
 * <p>选事件的规矩（都是为了让新闻像真的）：
 * <ul>
 *   <li>板块新闻只挑那个行业还在交易的公司；</li>
 *   <li>「挖角」只能是同行业的对手，而且只有比你大的公司挖得动你——不会出现
 *       煤矿去挖织布厂 CEO 这种事；</li>
 *   <li>「自立门户」得还有人当 CEO，市场里也还有空位；</li>
 *   <li>收购退市只对新公司生效，八家老公司只会当成一条大新闻。</li>
 * </ul>
 *
 * <p>性能：入口由服务器 tick 每秒调一次，先比几个 long，没到点直接返回；
 * 一次事件只改几个资金池、写几条新闻，不遍历玩家存档。
 */
public final class MarketEventManager {
    /** 两次新闻时段之间隔多久（tick）。75 秒一条，节奏和真实财经媒体差不多。 */
    public static final int EVENT_INTERVAL_TICKS = 1500;
    /** 开服后多久出第一条新闻（tick）：留 30 秒给玩家进世界。 */
    private static final int FIRST_DELAY_TICKS = 600;
    /** 新闻时段再加 0~20 秒抖动，免得每次都在同一秒爆发。 */
    private static final int JITTER_TICKS = 400;
    /** 「股神」面板里能自定义的刷新间隔范围（秒）。 */
    public static final int MIN_INTERVAL_SECONDS = 5;
    public static final int MAX_INTERVAL_SECONDS = 3600;
    /** 连锁最多再连两层：A → B → C（原事件算第一层），不会无限套娃。 */
    private static final int MAX_CHAIN_DEPTH = 3;

    private static final Random RANDOM = new Random();

    private MarketEventManager() {
    }

    /**
     * 取报纸存档。
     *
     * <p><b>这里是整个事件系统的总闸。</b>读档失败（坏存档、旧版本格式、磁盘抽风）时
     * 不能把异常抛给调用方——调用方是「玩家进世界」和「服务器 tick」，
     * 抛出去就是进世界被踢、或者整个服务器崩。所以读不出来就当场用一份新的顶上去，
     * 扔掉的只是报纸历史，公司、股价、贷款一个都不受影响。
     */
    public static NewsData data(MinecraftServer server) {
        DimensionDataStorage storage = server.overworld().getDataStorage();
        try {
            return storage.computeIfAbsent(NewsData.READER, NewsData::new, NewsData.NAME);
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.error("[更多炒股] 报纸存档读不出来，先用一份新的顶上（旧报纸会丢）", exception);
            NewsData fresh = new NewsData();
            try {
                storage.set(NewsData.NAME, fresh);
            } catch (RuntimeException ignored) {
                // 连存都存不进去也不影响这一次玩：内存里用着这份就行
            }
            return fresh;
        }
    }

    /** 和贷款系统用同一个「游戏日」口径，报纸上的日期和还款日对得上。 */
    public static long today(MinecraftServer server) {
        return server.overworld().getDayTime() / 24000L;
    }

    /**
     * 服务器 tick 调一次。返回 true 表示这一轮有新闻/公司变动（调用方要顺手推新报纸）。
     *
     * <p>整个方法包在调用方的 try/catch 里：新闻系统出问题也绝不能把服务器 tick 带崩。
     */
    public static boolean tick(MinecraftServer server) {
        NewsData data = data(server);
        int day = (int) today(server);
        data.ensureBase(day);
        long now = server.overworld().getGameTime();

        // 新公司的自然波动和分红（这些不需要推报纸，行情版是按需拉的）
        CompanyLifecycle.tickMarket(server, data, now);

        // CEO 空档期到点：自动任命继任者（有备选从高管里提拔，没备选外部招聘）
        boolean fired = settleCeoVacancies(server, data, day, now);
        int interval = intervalTicks(data);
        if (data.nextEventTick() < 0L) {
            data.setNextEventTick(now + FIRST_DELAY_TICKS);
        } else if (now >= data.nextEventTick()) {
            // 抖动量跟着间隔走：间隔调到 5 秒时不能再抖 20 秒，否则「调了没反应」
            int jitter = Math.max(0, Math.min(JITTER_TICKS, interval / 4));
            data.setNextEventTick(now + interval + (jitter <= 0 ? 0 : RANDOM.nextInt(jitter)));
            fired = runNewsCycle(server, data, now, day);
        }

        if (data.nextCycleTick() < 0L) {
            data.setNextCycleTick(now + CompanyLifecycle.FIRST_CYCLE_DELAY_TICKS);
        } else if (now >= data.nextCycleTick()) {
            data.setNextCycleTick(now + CompanyLifecycle.CYCLE_TICKS + RANDOM.nextInt(CompanyLifecycle.CYCLE_JITTER_TICKS));
            fired |= CompanyLifecycle.runCycle(server, data, day, now);
        }

        // 资金循序渐进：资金会（按概率）追上近期涨得快的、抛弃跌得狠的，
        // 涨过头还会招来「泡沫」和「巨头不看好」的冷水 —— 见 CapitalFlow
        try {
            fired |= CapitalFlow.tick(server, data, now, day);
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.warn("[更多炒股] 资金流动这一步出错（行情照常继续）", exception);
        }

        if (fired) {
            // 一期 = 一轮新闻时段（可能两条稿子，外加上市/退市公告）
            data.nextIssue();
        }
        return fired;
    }

    /** 结算所有到期的 CEO 空档期：任命继任者、发到任新闻和公告。 */
    private static boolean settleCeoVacancies(MinecraftServer server, NewsData data, int day, long now) {
        boolean fired = false;
        MarketData market = MarketManager.data(server);
        MarketEvent appointment = MarketEvents.byId("hr_17");
        for (CompanyState state : new ArrayList<>(data.listed())) {
            if (!state.ceoVacant()) {
                continue;
            }
            long until = state.ceoVacantUntil();
            if (until < 0L) {
                // 老存档里留下的空缺：从这一刻开始物色，不让人永远空着
                CompanyLifecycle.beginCeoVacancy(state, day, now);
                data.setDirty();
                continue;
            }
            if (now < until) {
                continue;
            }
            String next = CompanyLifecycle.takeSuccessor(data, state);
            if (next == null || next.isBlank()) {
                next = CeoGenerator.generate(data.takenNames(null));
            }
            state.replaceCeo(next, day);
            double move = appointment == null ? 0.0D : applyMove(market, state, appointment);
            if (appointment != null) {
                recordNews(data, now, day, state.stockId(), appointment, move, false, "", "", next, "");
                announce(server, appointment, state.stockId(), move, "", new CeoOutcome("", next, "", ""));
            }
            data.setDirty();
            fired = true;
        }
        return fired;
    }

    /** 当前生效的事件刷新间隔（tick）：玩家在股神面板里改过就用改过的，没改过用默认。 */
    public static int intervalTicks(NewsData data) {
        int custom = data == null ? 0 : data.eventIntervalTicks();
        return custom > 0 ? custom : EVENT_INTERVAL_TICKS;
    }

    /**
     * 改事件刷新间隔（秒）：夹在 5~3600 秒之间，并且把下一次新闻时段重排成「从现在算起一个间隔」，
     * 这样改完立刻就能感觉到，不用等上一个 75 秒走完。
     */
    public static int setIntervalSeconds(MinecraftServer server, NewsData data, int seconds) {
        int clamped = Math.max(MIN_INTERVAL_SECONDS, Math.min(MAX_INTERVAL_SECONDS, seconds));
        int ticks = clamped * 20;
        data.setEventIntervalTicks(ticks);
        long now = server.overworld().getGameTime();
        data.setNextEventTick(now + ticks);
        data.setDirty();
        return clamped;
    }

    // ------------------------------------------------------------------ 抽事件

    private static boolean runNewsCycle(MinecraftServer server, NewsData data, long now, int day) {
        boolean fired = false;

        // 先补到点的后续报道：一件事的余波比新事件更重要
        NewsData.PendingChain due = data.takeDueChain(now);
        if (due != null) {
            MarketEvent followUp = MarketEvents.byId(due.followUpId());
            if (followUp != null) {
                fired |= dispatch(server, data, followUp, due.companyId(), due.chainFrom(), due.depth() + 1, now, day);
            }
        }

        MarketEvent event = MarketEvents.pick(RANDOM, candidate -> eligible(data, candidate));
        if (event != null) {
            fired |= dispatch(server, data, event, "", "", 1, now, day);
        }
        return fired;
    }

    /** 这条事件现在能不能召开：板块有没有公司、有没有人可挖、有没有空位上市。 */
    private static boolean eligible(NewsData data, MarketEvent event) {
        if (event.special() == MarketEvent.Special.RELIST) {
            return data.hasRoom() && findRelistCandidate(data) != null;
        }
        if (data.listedCount() <= 0) {
            return false;
        }
        switch (event.special()) {
            case POACH -> {
                return findPoachPair(data) != null;
            }
            case SPINOFF -> {
                return data.hasRoom() && hasCeo(data);
            }
            case BUYOUT -> {
                return !data.listedDynamic().isEmpty();
            }
            case DELIST_RISK -> {
                return !data.listedDynamic().isEmpty();
            }
            case RETURN_CEO -> {
                for (CompanyState state : data.listed()) {
                    if (event.appliesTo(state)) {
                        return true;
                    }
                }
                return false;
            }
            case VACANCY -> {
                for (CompanyState state : data.listed()) {
                    if (state.ceoVacant()) {
                        return true;
                    }
                }
                return false;
            }
            case POACH_FORMER -> {
                return findFormerPoach(data, null) != null;
            }
            default -> {
                // 普通事件
            }
        }
        if (event.sectorBound()) {
            return !inSector(data, event.sector()).isEmpty();
        }
        return true;
    }

    private static boolean hasCeo(NewsData data) {
        for (CompanyState state : data.listed()) {
            if (!state.ceo().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ 触发

    private static boolean dispatch(MinecraftServer server, NewsData data, MarketEvent event,
                                    String preferredCompanyId, String chainFrom, int depth, long now, int day) {
        MarketData market = MarketManager.data(server);

        // 退市 / 破产 / 被收购：这三条以前只记了一条新闻，公司还留在盘面上接着交易。
        // 从股神面板（或任何地方）触发它们时，必须真的走一遍退市流程，股票才会从交易界面消失。
        if ("life_delist".equals(event.id()) || "life_bankrupt".equals(event.id())) {
            CompanyState target = pickTarget(data, event, preferredCompanyId);
            if (target == null || !target.listed() || Companies.flagship(target.stockId())) {
                return false;
            }
            boolean bankrupt = "life_bankrupt".equals(event.id());
            return CompanyLifecycle.delist(server, data, target, event.id(),
                    bankrupt ? 0.35D : 1.0D, bankrupt ? -0.65D : 0.0D, now, day);
        }
        if ("life_buyout".equals(event.id())) {
            CompanyState target = pickTarget(data, event, preferredCompanyId);
            if (target == null || !target.listed() || Companies.flagship(target.stockId())) {
                return false;
            }
            return CompanyLifecycle.delist(server, data, target, event.id(), 1.25D, 0.25D, now, day);
        }

        // 重新上市：目标可以是已退市的公司，要在「必须还在交易」的检查之前处理
        if (event.special() == MarketEvent.Special.RELIST) {
            CompanyState state = pickRelistTarget(data, preferredCompanyId);
            if (state == null) {
                return false;
            }
            return CompanyLifecycle.relist(server, data, state, event.id(), now, day);
        }

        // 全市场：一次动所有公司，只写一条新闻
        if (event.marketWide()) {
            List<CompanyState> targets = data.listed();
            if (targets.isEmpty()) {
                return false;
            }
            double sum = 0.0D;
            for (CompanyState target : targets) {
                sum += applyMove(market, target, event);
            }
            double avg = sum / (double) targets.size();
            recordNews(data, now, day, "", event, avg, true, chainFrom, "", "", "");
            announce(server, event, "", avg, chainFrom, null);
            // 全市场事件也留后续：拿一家受影响的公司做上下文，下一次连锁能自然落到具体公司上
            String contextId = targets.get(RANDOM.nextInt(targets.size())).stockId();
            scheduleChains(data, event, contextId, now, depth);
            data.setDirty();
            return true;
        }

        // 板块：整块一起动
        if (event.sectorBound() && event.sectorWide()) {
            List<CompanyState> targets = inSector(data, event.sector());
            if (targets.isEmpty()) {
                return false;
            }
            double sum = 0.0D;
            for (CompanyState target : targets) {
                sum += applyMove(market, target, event);
            }
            double avg = sum / (double) targets.size();
            recordNews(data, now, day, "", event, avg, false, chainFrom, "", "", event.sector());
            announce(server, event, "", avg, chainFrom, null);
            // 板块事件也排后续：从这一批公司里抽一家做上下文
            String contextId = targets.get(RANDOM.nextInt(targets.size())).stockId();
            scheduleChains(data, event, contextId, now, depth);
            data.setDirty();
            return true;
        }

        // 旧帅再就业：被顶替的旧 CEO 被别的公司挖走，旧东家也跟着挨一条连带利空
        if (event.special() == MarketEvent.Special.POACH_FORMER) {
            FormerPoach chosen = findFormerPoach(data, preferredCompanyId);
            if (chosen == null) {
                return false;
            }
            CompanyState source = chosen.source();
            CompanyState poacher = chosen.poacher();
            String former = source.previousCeo();
            String poacherBefore = poacher.ceo();
            poacher.replaceCeo(former, day);
            double move = applyMove(market, poacher, event);
            recordNews(data, now, day, poacher.stockId(), event, move, false, chainFrom,
                    poacherBefore, former, "");
            // 旧东家那条线：前 CEO 转投对手，股价跟跌
            MarketEvent exEvent = MarketEvents.byId("hr_ex");
            if (exEvent != null) {
                double exMove = applyMove(market, source, exEvent);
                recordNews(data, now, day, source.stockId(), exEvent, exMove, false, "", "", "", "", former);
            }
            announce(server, event, poacher.stockId(), move, chainFrom,
                    new CeoOutcome(poacherBefore, former, source.stockId(), former, true));
            scheduleChains(data, event, poacher.stockId(), now, depth);
            data.setDirty();
            return true;
        }

        CompanyState target = pickTarget(data, event, preferredCompanyId);
        if (target == null || !target.listed() || !event.appliesTo(target)) {
            return false;
        }
        String stockId = target.stockId();
        String ceoBefore = "";
        String ceoAfter = "";

        switch (event.special()) {
            case POACH -> {
                CompanyState victim = pickVictim(data, target);
                if (victim == null) {
                    return false;
                }
                // 同行业、而且挖得动：把对手的 CEO 请过来，对手那边当场空缺
                String stolen = victim.ceo();
                ceoBefore = target.ceo();
                ceoAfter = stolen;
                target.replaceCeo(stolen, day);
                CompanyLifecycle.beginCeoVacancy(victim, day, now);
                double move = applyMove(market, target, event);
                recordNews(data, now, day, stockId, event, move, false, chainFrom, ceoBefore, ceoAfter, "");
                MarketEvent victimEvent = MarketEvents.byId("hr_victim");
                double victimMove = victimEvent == null ? -0.03D : applyMove(market, victim, victimEvent);
                recordNews(data, now, day, victim.stockId(), victimEvent, victimMove, false, "", stolen, "", "");
                announce(server, event, stockId, move, chainFrom,
                        new CeoOutcome(ceoBefore, ceoAfter, victim.stockId(), stolen));
                scheduleChains(data, event, stockId, now, depth);
                data.setDirty();
                return true;
            }
            case SPINOFF -> {
                if (target.ceo().isEmpty()) {
                    return false;
                }
                String leaving = target.ceo();
                CompanyState created = CompanyLifecycle.spinoff(server, data, target, day, now);
                if (created == null) {
                    return false;
                }
                double move = applyMove(market, target, event);
                recordNews(data, now, day, stockId, event, move, false, chainFrom, leaving, "", "");
                announce(server, event, stockId, move, chainFrom, new CeoOutcome(leaving, "", created.stockId(), leaving));
                scheduleChains(data, event, stockId, now, depth);
                data.setDirty();
                return true;
            }
            case BUYOUT -> {
                if (!Companies.flagship(stockId)) {
                    // 新公司被溢价收购 = 真的私有化退市，股东拿溢价
                    return CompanyLifecycle.delist(server, data, target, "life_buyout", 1.25D, 0.25D, now, day);
                }
                // 老公司只当一条大新闻，不会退市
            }
            case DELIST_RISK -> {
                double move = applyMove(market, target, event);
                recordNews(data, now, day, stockId, event, move, false, chainFrom, "", "", "");
                announce(server, event, stockId, move, chainFrom, null);
                if (!Companies.flagship(stockId)) {
                    CompanyLifecycle.delistRiskRoll(server, data, target, day, now);
                }
                scheduleChains(data, event, stockId, now, depth);
                data.setDirty();
                return true;
            }
            default -> {
                // 普通事件继续往下走
            }
        }

        // 普通事件：先动股价，再看要不要动人事
        double move = applyMove(market, target, event);
        CeoOutcome ceo = applyCeoChange(data, event, target, day, now);
        recordNews(data, now, day, stockId, event, move, false, chainFrom,
                ceo == null ? "" : ceo.before(), ceo == null ? "" : ceo.after(), "");
        // 连锁/随机走到「泡沫论」「巨头看空」时也要记进打脸观察名单
        if ("an_01".equals(event.id()) || "an_02".equals(event.id())) {
            CapitalFlow.watchBubble(stockId, now, market.price(stockId), event.id(), "");
        }
        // 回归类事件可能把别家公司现任 CEO 请回来（对方当场空缺）：给被挖的那家补一条受害者新闻
        if (ceo != null && !ceo.rivalId().isEmpty()) {
            CompanyState rival = data.company(ceo.rivalId());
            MarketEvent victimEvent = MarketEvents.byId("hr_victim");
            if (rival != null && rival.listed() && victimEvent != null) {
                double victimMove = applyMove(market, rival, victimEvent);
                recordNews(data, now, day, rival.stockId(), victimEvent, victimMove, false, "",
                        ceo.rivalName(), "", "");
            }
        }
        announce(server, event, stockId, move, chainFrom, ceo);
        scheduleChains(data, event, stockId, now, depth);
        data.setDirty();
        return true;
    }

    /**
     * 按事件 id 对某家公司发一条新闻（上市、退市、业绩预警这类「系统稿」用）。
     *
     * <p>走的是和随机事件完全一样的流程：改价 → 记进报纸 → 全服公告 → 记连锁。
     * 抽不到这条事件（语言/存档对不上）就什么也不做。
     */
    public static boolean publish(MinecraftServer server, NewsData data, String eventId,
                                  CompanyState target, long now, int day) {
        MarketEvent event = MarketEvents.byId(eventId);
        if (event == null || target == null || !target.listed()) {
            return false;
        }
        MarketData market = MarketManager.data(server);
        double move = applyMove(market, target, event);
        recordNews(data, now, day, target.stockId(), event, move, false, "", "", "", "");
        announce(server, event, target.stockId(), move, "", null);
        data.setDirty();
        return true;
    }

    /**
     * 发一条带「当事人」的新闻（玩家大额买卖、资金动向、学者/巨头表态都走这里）。
     *
     * <p>和随机事件走同一条流水线：改价 → 记进报纸（带当事人）→ 全服公告 → 排连锁，
     * 所以玩家操作引发的新闻也能像别的事件一样接着出后续报道。
     *
     * @param scale 冲击缩放：1 = 事件本来的幅度；资金流动这种想更温柔的传小一点（如 0.4）
     */
    public static boolean publishActor(MinecraftServer server, NewsData data, String eventId,
                                       CompanyState target, String actor, double scale, long now, int day) {
        MarketEvent event = MarketEvents.byId(eventId);
        if (event == null || target == null || !target.listed() || !event.appliesTo(target)) {
            return false;
        }
        MarketData market = MarketManager.data(server);
        double move = applyMoveScaled(market, target, event, scale);
        recordNews(data, now, day, target.stockId(), event, move, false, "", "", "", "", actor);
        // 泡沫论 / 巨头看空：记进打脸观察名单，之后行情继续涨就发「打脸」新闻
        if ("an_01".equals(eventId) || "an_02".equals(eventId)) {
            CapitalFlow.watchBubble(target.stockId(), now, market.price(target.stockId()), eventId, actor);
        }
        announce(server, event, target.stockId(), move, "", null);
        scheduleChains(data, event, target.stockId(), now, 1);
        data.setDirty();
        return true;
    }

    /**
     * 发一条「人事任命」新闻（股神面板手动换 CEO 时用）。
     *
     * <p>和 {@link #publishActor} 的区别：这里可以带「换之前是谁 / 换之后是谁」，
     * 报纸上会照正常人事新闻那样写出来；也不做 {@code appliesTo} 检查
     * （比如手动把前任 CEO 请回来，本来就不满足「有前任且和现任不同」的自动条件）。
     */
    public static boolean publishCeo(MinecraftServer server, NewsData data, String eventId,
                                     CompanyState target, String ceoBefore, String ceoAfter,
                                     String actor, double scale, long now, int day) {
        MarketEvent event = MarketEvents.byId(eventId);
        if (event == null || target == null || !target.listed()) {
            return false;
        }
        MarketData market = MarketManager.data(server);
        double move = applyMoveScaled(market, target, event, scale);
        recordNews(data, now, day, target.stockId(), event, move, false, "",
                ceoBefore == null ? "" : ceoBefore, ceoAfter == null ? "" : ceoAfter, "", actor);
        announce(server, event, target.stockId(), move, "",
                new CeoOutcome(ceoBefore == null ? "" : ceoBefore, ceoAfter == null ? "" : ceoAfter,
                        "", ""));
        scheduleChains(data, event, target.stockId(), now, 1);
        data.setDirty();
        return true;
    }

    // ------------------------------------------------------------------ 测试模式

    /**
     * 测试模式：立刻把指定的那条事件演一遍（不抽签、不看权重，但该有的连锁照旧）。
     *
     * <p>和随机事件走的是同一个 {@code dispatch}，所以挖角只能挖同行业、收购只对新公司生效
     * 这些规矩照样管用——测出来的效果和真跑出来的完全一样。
     *
     * @param companyId 指定主角公司；空串表示按事件自己挑
     * @return 有没有真的发生（条件不满足时返回 false，命令那边会提示原因）
     */
    public static boolean force(MinecraftServer server, String eventId, String companyId) {
        MarketEvent event = MarketEvents.byId(eventId);
        if (event == null) {
            return false;
        }
        NewsData data = data(server);
        int day = (int) today(server);
        long now = server.overworld().getGameTime();
        data.ensureBase(day);
        boolean fired = dispatch(server, data, event, companyId == null ? "" : companyId, "", 1, now, day);
        if (fired) {
            data.nextIssue();
            data.setDirty();
        }
        return fired;
    }

    /**
     * 玩家在股神面板手动换了 CEO 之后，给被顶替的旧 CEO 排一条「被其它公司挖走」的后续。
     * 自动事件里的 hr_01 / hr_06 / hr_10 / hr_02 / hr_16 走的是连锁表，这里专供手动替换收尾。
     */
    public static void scheduleFormerCeoChain(NewsData data, String companyId, long now) {
        if (data == null || companyId == null || companyId.isEmpty()) {
            return;
        }
        if (RANDOM.nextDouble() < 0.55D) {
            int delay = 1 + RANDOM.nextInt(3);
            data.scheduleChain(new NewsData.PendingChain("hr_23", companyId,
                    now + (long) delay * intervalTicks(data), "", 1));
        }
    }

    /** 测试模式：马上排一轮新闻时段（等于把「下一期」提前到现在）。 */
    public static boolean forceCycle(MinecraftServer server) {
        NewsData data = data(server);
        int day = (int) today(server);
        long now = server.overworld().getGameTime();
        data.ensureBase(day);
        boolean fired = runNewsCycle(server, data, now, day);
        if (fired) {
            data.nextIssue();
            data.setDirty();
        }
        return fired;
    }

    // ------------------------------------------------------------------ 选公司

    private static List<CompanyState> relistCandidates(NewsData data) {
        List<CompanyState> out = new ArrayList<>();
        for (CompanyState state : data.companies().values()) {
            if (!state.listed() && !Companies.flagship(state.stockId())) {
                out.add(state);
            }
        }
        return out;
    }

    private static CompanyState findRelistCandidate(NewsData data) {
        List<CompanyState> list = relistCandidates(data);
        return list.isEmpty() ? null : list.get(0);
    }

    private static CompanyState pickRelistTarget(NewsData data, String preferredId) {
        List<CompanyState> list = relistCandidates(data);
        if (list.isEmpty()) {
            return null;
        }
        if (preferredId != null && !preferredId.isEmpty()) {
            for (CompanyState state : list) {
                if (state.stockId().equals(preferredId)) {
                    return state;
                }
            }
        }
        return list.get(RANDOM.nextInt(list.size()));
    }

    private static CompanyState pickTarget(NewsData data, MarketEvent event, String preferredId) {
        if (preferredId != null && !preferredId.isEmpty()) {
            CompanyState state = data.company(preferredId);
            if (state != null && state.listed() && event.appliesTo(state)) {
                return state;
            }
        }
        List<CompanyState> candidates = event.special() == MarketEvent.Special.POACH
                ? poachers(data)
                : event.sectorBound() ? inSector(data, event.sector()) : data.listed();
        return weightedPick(candidates, event);
    }

    /** 按体质权重抽一家：大公司更容易上头条。 */
    private static CompanyState weightedPick(List<CompanyState> candidates, MarketEvent event) {
        List<CompanyState> pool = new ArrayList<>();
        for (CompanyState state : candidates) {
            if (state != null && state.listed() && event.appliesTo(state)) {
                pool.add(state);
            }
        }
        if (pool.isEmpty()) {
            return null;
        }
        int total = 0;
        for (CompanyState state : pool) {
            total += Math.max(1, state.tier().newsWeight());
        }
        int roll = RANDOM.nextInt(total);
        for (CompanyState state : pool) {
            roll -= Math.max(1, state.tier().newsWeight());
            if (roll < 0) {
                return state;
            }
        }
        return pool.get(pool.size() - 1);
    }

    private static List<CompanyState> inSector(NewsData data, String sectorId) {
        List<CompanyState> out = new ArrayList<>();
        for (CompanyState state : data.listed()) {
            if (state.sectorId().equals(sectorId)) {
                out.add(state);
            }
        }
        return out;
    }

    /** 能出去挖人的公司：至少是中型，而且同行业里有能挖的对手。 */
    private static List<CompanyState> poachers(NewsData data) {
        List<CompanyState> out = new ArrayList<>();
        for (CompanyState state : data.listed()) {
            if (state.tier().ordinal() >= CompanyTier.MEDIUM.ordinal() && pickVictim(data, state) != null) {
                out.add(state);
            }
        }
        return out;
    }

    /**
     * 被挖的对象：必须同行业、有 CEO、而且「挖得起」。
     * 小公司挖不动大公司；八家老公司的 CEO 只有龙头才挖得动。
     */
    private static CompanyState pickVictim(NewsData data, CompanyState poacher) {
        List<CompanyState> candidates = new ArrayList<>();
        for (CompanyState other : inSector(data, poacher.sectorId())) {
            if (other == poacher || other.ceo().isEmpty()) {
                continue;
            }
            if (other.tier().ordinal() > poacher.tier().ordinal()) {
                continue;
            }
            if (Companies.flagship(other.stockId()) && poacher.tier() != CompanyTier.LEADER) {
                continue;
            }
            candidates.add(other);
        }
        if (candidates.isEmpty()) {
            return null;
        }
        return candidates.get(RANDOM.nextInt(candidates.size()));
    }

    private static CompanyState findPoachPair(NewsData data) {
        for (CompanyState poacher : poachers(data)) {
            if (pickVictim(data, poacher) != null) {
                return poacher;
            }
        }
        return null;
    }

    /** 旧帅再就业的一组结果：前 CEO 来自 source，被 poacher 请去当 CEO。 */
    private record FormerPoach(CompanyState source, CompanyState poacher) {
    }

    /**
     * 找一组「旧 CEO 被挖走」：source 档案里留着一位目前在别处没当 CEO 的前任，
     * poacher 是另一家还开得起价的公司（至少中型）。优先同行业，实在没有再跨行业。
     *
     * @param preferredSourceId 连锁 / 股神面板指定的旧东家；空串表示自动挑
     */
    private static FormerPoach findFormerPoach(NewsData data, String preferredSourceId) {
        if (data == null) {
            return null;
        }
        List<CompanyState> sources = new ArrayList<>();
        String preferred = preferredSourceId == null ? "" : preferredSourceId;
        for (CompanyState state : data.listed()) {
            String prev = state.previousCeo();
            if (prev == null || prev.isBlank() || prev.equals(state.ceo())) {
                continue;
            }
            // 这个人现在正在别家当 CEO 的话，就不算「闲置的旧 CEO」了
            if (data.companyByCeo(prev) != null) {
                continue;
            }
            if (!preferred.isEmpty() && !state.stockId().equals(preferred)) {
                continue;
            }
            sources.add(state);
        }
        if (sources.isEmpty()) {
            return null;
        }
        for (int pass = 0; pass < 2; pass++) {
            boolean sameSectorOnly = pass == 0;
            List<FormerPoach> pairs = new ArrayList<>();
            for (CompanyState source : sources) {
                for (CompanyState poacher : data.listed()) {
                    if (poacher == source || poacher.ceo().equals(source.previousCeo())) {
                        continue;
                    }
                    if (poacher.tier().ordinal() < CompanyTier.MEDIUM.ordinal()) {
                        continue;
                    }
                    if (sameSectorOnly && !poacher.sectorId().equals(source.sectorId())) {
                        continue;
                    }
                    pairs.add(new FormerPoach(source, poacher));
                }
            }
            if (!pairs.isEmpty()) {
                return pairs.get(RANDOM.nextInt(pairs.size()));
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ 改价

    /**
     * 把冲击乘进资金池。体质越硬，同样一条新闻跳得越少；
     * 每次还有 ±15% 的浮动，避免玩家把「看到这条就无脑买」背下来。
     *
     * @return 实际发生在股价上的百分比
     */
    private static double applyMove(MarketData market, CompanyState state, MarketEvent event) {
        return applyMoveScaled(market, state, event, 1.0D);
    }

    private static double applyMoveScaled(MarketData market, CompanyState state, MarketEvent event,
                                          double scale) {
        double shim = Double.isFinite(scale) ? Math.max(0.05D, Math.min(2.0D, scale)) : 1.0D;
        double percent = event.signedPercent() * state.tier().impactScale()
                * (0.85D + RANDOM.nextDouble() * 0.30D) * shim;
        double multiplier = 1.0D + percent;
        if (!(multiplier > 0.0D) || !Double.isFinite(percent)) {
            return 0.0D;
        }
        double pool = market.emcPool(state.stockId());
        if (!(pool > 0.0D)) {
            return 0.0D;
        }
        double next = pool * multiplier;
        if (!Double.isFinite(next) || next <= 1.0E-6D) {
            return 0.0D;
        }
        market.setEmcPool(state.stockId(), next);
        market.recordPrice(state.stockId());
        int delta = event.magnitude().strengthDelta();
        state.addStrength(event.direction() == MarketEvent.Direction.BULL ? delta : -delta);
        return percent;
    }

    // ------------------------------------------------------------------ CEO 联动

    /** 一次 CEO 变动的结果；{@code after} 是空串表示暂时空缺。 */
    private record CeoOutcome(String before, String after, String rivalId, String rivalName, boolean former) {
        CeoOutcome(String before, String after, String rivalId, String rivalName) {
            this(before, after, rivalId, rivalName, false);
        }
    }

    /**
     * 哪些事会真的动 CEO：
     * <ul>
     *   <li>明星 CEO 离职 / 贪污被查 / 董事会内斗：换一位新 CEO；</li>
     *   <li>新任 CEO 缺乏经验：如果现在是空缺，补一位；</li>
     *   <li>核心技术团队跳槽：换一整套高管团队（CEO 不动）；</li>
     *   <li>其余事件只影响股价，不碰人事。</li>
     * </ul>
     * 「挖角」不在这里：它需要同行业的对手，走 {@code dispatch} 里的 POACH 分支。
     */
    private static CeoOutcome applyCeoChange(NewsData data, MarketEvent event, CompanyState state,
                                             int day, long now) {
        if (state == null) {
            return null;
        }
        Set<String> taken = data.takenNames(null);
        if (event.special() == MarketEvent.Special.RETURN_CEO) {
            String before = state.ceo();
            String returning = state.previousCeo();
            // 如果这位前任现在正在对手公司当 CEO：请回来等于把对方挖空，对手当场空缺
            CompanyState employer = data.companyByCeo(returning);
            if (!state.restoreFormerCeo(day)) {
                return null;
            }
            if (employer != null && employer != state) {
                CompanyLifecycle.beginCeoVacancy(employer, day, now);
                return new CeoOutcome(before, returning, employer.stockId(), returning);
            }
            return new CeoOutcome(before, returning, "", "");
        }
        if (event.special() == MarketEvent.Special.VACANCY) {
            // 空缺评论稿：只报道空档期，不替公司任命
            return null;
        }
        switch (event.id()) {
            case "hr_01", "hr_06", "hr_10" -> {
                String before = state.ceo();
                if (before == null || before.isBlank()) {
                    return null;
                }
                // 不再秒换：先进入空档期，过一阵子才有人接手
                CompanyLifecycle.beginCeoVacancy(state, day, now);
                return new CeoOutcome(before, "", "", "");
            }
            case "hr_03" -> {
                // 「新任 CEO 缺乏经验」只评论现状，空档期由系统按时任命继任者
                return null;
            }
            case "hr_04" -> {
                state.setTeam(CeoGenerator.generateTeam(taken));
                data.setDirty();
                return null;
            }
            default -> {
                return null;
            }
        }
    }

    // ------------------------------------------------------------------ 连锁

    private static void scheduleChains(NewsData data, MarketEvent event, String companyId, long now, int depth) {
        if (depth >= MAX_CHAIN_DEPTH) {
            return;
        }
        for (MarketEvents.Chain chain : MarketEvents.chainsFrom(event.id())) {
            if (RANDOM.nextDouble() >= chain.chance()) {
                continue;
            }
            int delay = chain.minDelayCycles()
                    + RANDOM.nextInt(Math.max(1, chain.maxDelayCycles() - chain.minDelayCycles() + 1));
            // 用玩家当前设定的刷新间隔来排后续，改短了间隔后连锁也能跟着变快
            data.scheduleChain(new NewsData.PendingChain(chain.followUpId(), companyId,
                    now + (long) delay * intervalTicks(data), event.id(), depth));
        }
    }

    private static boolean sectorWide(MarketEvent event) {
        return event.sectorBound() && event.sectorWide();
    }

    // ------------------------------------------------------------------ 报纸与公告

    private static void recordNews(NewsData data, long now, int day, String companyId, MarketEvent event,
                                   double percent, boolean marketWide, String chainFrom,
                                   String ceoBefore, String ceoAfter, String sectorId) {
        recordNews(data, now, day, companyId, event, percent, marketWide, chainFrom, ceoBefore, ceoAfter,
                sectorId, "");
    }

    /** 同上，多带一个「当事人」（玩家名 / 学者名 / 机构名），报纸上会补一句「当事人：XXX」。 */
    private static void recordNews(NewsData data, long now, int day, String companyId, MarketEvent event,
                                   double percent, boolean marketWide, String chainFrom,
                                   String ceoBefore, String ceoAfter, String sectorId, String actor) {
        if (event == null) {
            return;
        }
        data.addItem(new NewsItem(now, day, companyId == null ? "" : companyId, event.id(), percent,
                marketWide, chainFrom == null ? "" : chainFrom, ceoBefore == null ? "" : ceoBefore,
                ceoAfter == null ? "" : ceoAfter, sectorId == null ? "" : sectorId,
                actor == null ? "" : actor));
    }

    private static void announce(MinecraftServer server, MarketEvent event, String companyId, double percent,
                                 String chainFrom, CeoOutcome ceo) {
        boolean chained = chainFrom != null && !chainFrom.isEmpty();
        MutableComponent line;
        String headline = eventTextKey(event.id());
        if (event.marketWide()) {
            line = Component.translatable(chained
                            ? "news.more_stock_loans.broadcast.market_chain"
                            : "news.more_stock_loans.broadcast.market",
                    Component.translatable(headline));
        } else if (sectorWide(event)) {
            line = Component.translatable("news.more_stock_loans.broadcast.sector",
                    Component.translatable(Companies.sectorNameKey(event.sector())),
                    Component.translatable(headline));
        } else {
            Component company = Component.translatable(Companies.nameKey(companyId));
            line = Component.translatable(chained
                            ? "news.more_stock_loans.broadcast.chain"
                            : "news.more_stock_loans.broadcast",
                    company, Component.translatable(headline));
        }
        line.append(" ");
        // 涨跌数字挂「占位色」：客户端收到聊天消息后会换成玩家在设置里自己选的上涨 / 下跌色
        line.append(Component.literal((percent >= 0.0D ? "\u25B2 +" : "\u25BC ")
                        + String.format(Locale.ROOT, "%.1f%%", Math.abs(percent) * 100.0D))
                .withStyle(cn.blockforge.generated.morestockloans.net.NewsChatColors.styleFor(percent >= 0.0D)));
        server.getPlayerList().broadcastSystemMessage(line.withStyle(
                event.direction() == MarketEvent.Direction.BULL ? ChatFormatting.GOLD : ChatFormatting.RED), false);

        if (ceo != null) {
            if (ceo.after().isEmpty()) {
                server.getPlayerList().broadcastSystemMessage(Component.translatable(
                                "news.more_stock_loans.broadcast.ceo_vacant",
                                Component.translatable(Companies.nameKey(companyId)), ceo.before())
                        .withStyle(ChatFormatting.YELLOW), false);
            } else {
                server.getPlayerList().broadcastSystemMessage(Component.translatable(
                                "news.more_stock_loans.broadcast.ceo",
                                Component.translatable(Companies.nameKey(companyId)),
                                ceo.before().isEmpty()
                                        ? Component.translatable("news.more_stock_loans.ceo_vacant_short")
                                        : Component.literal(ceo.before()),
                                ceo.after())
                        .withStyle(ChatFormatting.AQUA), false);
            }
            if (!ceo.rivalId().isEmpty()) {
                server.getPlayerList().broadcastSystemMessage(Component.translatable(
                                ceo.former() ? "news.more_stock_loans.broadcast.former_poached"
                                        : "news.more_stock_loans.broadcast.poached",
                                Component.translatable(Companies.nameKey(ceo.rivalId())), ceo.rivalName())
                        .withStyle(ChatFormatting.GRAY), false);
            }
        }
    }

    /** 事件正文的语言键。 */
    public static String eventTextKey(String eventId) {
        return "news.more_stock_loans.event." + eventId;
    }
}
