package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketFormat;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * 公司的生老病死：上市、退市、以及「有人辞职出去开新公司」。
 *
 * <p>节奏：每 {@link #CYCLE_TICKS}（10 分钟）做一次「行业体检」：先看有没有撑不下去的新公司，
 * 再看要不要放一家新公司上市——两边都有概率落空，所以市场不会每分钟都在变。
 *
 * <p>新公司现在也会进到主模组的股票总表里（{@link StockRoster}），所以日常波动、分红
 * 已经由主模组自己的 {@code drift} / {@code dividendCycle} 覆盖全部股票，
 * 这里不再重复做一遍；只有「波动幅度按公司体质分档」这一条通过
 * {@code MarketDriftMixin} 接管主模组的 {@code drift} 实现（八家老公司规则不变）。
 *
 * <p>退市的钱从公司自己的资金池里出，池子不够就按比例打折——不凭空印钱，
 * 这也是「小公司跌起来快、退市可能血本无归」的由来。
 */
public final class CompanyLifecycle {
    /** 行业体检间隔：10 分钟。 */
    public static final int CYCLE_TICKS = 12_000;
    /** 体检时间带一点抖动，免得每次都卡在同一个 tick。 */
    public static final int CYCLE_JITTER_TICKS = 2_400;
    /** 开服后多久做第一次体检。 */
    public static final int FIRST_CYCLE_DELAY_TICKS = 2_400;
    private static final Random RANDOM = new Random();

    private CompanyLifecycle() {
    }

    /** 换存档 / 重开服务器时的重置钩子（波动与分红已交回主模组统一计时，这里不用清什么）。 */
    public static void reset() {
    }

    /**
     * 给一只「在交易、但行情池子不见了」的股票把池子补回来，返回有没有补。
     *
     * <p>主模组的股价 = 资金池 ÷ 股份池，两个池子是这个附属模组在上市那一刻建的。
     * 池子一旦不在（老存档里没有这家公司、读档那一小段被跳过、公司是在池子机制之前建的），
     * 股价就是 0、可买股数就是 0——玩家点了「买入」只会看到「盘面不够」，
     * 体感就是「新公司的股票买不了」。这里按发行价 × 总股本把池子重建成上市那一刻的样子。
     *
     * <p>八家老公司的池子永远在，这里对它们是一次便宜的「看一眼就走」。
     */
    public static boolean ensurePool(MinecraftServer server, String stockId) {
        if (server == null || stockId == null || stockId.isEmpty()) {
            return false;
        }
        return ensurePool(MarketManager.data(server), Companies.resolve(stockId));
    }

    /** 池子体检的本体：池子在就什么都不做，不在就按发行价 × 总股本重建。 */
    private static boolean ensurePool(MarketData market, Companies.Info info) {
        if (market == null || info == null || info.stockId() == null || info.stockId().isEmpty()) {
            return false;
        }
        String stockId = info.stockId();
        if (market.emcPool(stockId) > 0.0D && market.sharePool(stockId) > 1.0E-5D) {
            return false;
        }
        long shares = Math.max(1L, info.totalShares());
        double pool = Math.max(1.0D, info.basePrice()) * (double) shares;
        ((DynamicMarketData) (Object) market).moreStockLoans$listStock(stockId, pool, (double) shares);
        market.recordPrice(stockId);
        market.setDirty();
        MoreStockLoans.LOGGER.warn("[更多炒股] {} 的行情池子不见了，已按发行价 {} 重建（{} 股）",
                stockId, String.format(java.util.Locale.ROOT, "%.2f", info.basePrice()), shares);
        return true;
    }

    /** 把所有在交易的公司的池子都过一遍（开服时、打开行情版时各来一次）。返回修好了几家。 */
    public static int ensurePools(MinecraftServer server) {
        if (server == null) {
            return 0;
        }
        MarketData market = MarketManager.data(server);
        int repaired = 0;
        for (Companies.Info info : Companies.listed()) {
            if (ensurePool(market, info)) {
                repaired++;
            }
        }
        return repaired;
    }

    /**
     * 每次服务器 tick 调用的钩子。
     *
     * <p>现在股票总表里已经包含新公司，日常波动与分红都由主模组统一处理
     * （{@code drift} 的体质分档由 {@code MarketDriftMixin} 接管），这里不再重复做，
     * 保留方法只是让外部调用点不用改。
     */
    public static void tickMarket(MinecraftServer server, NewsData data, long now) {
    }

    /**
     * 行业体检：退市 + 上市。
     *
     * @return 这一轮有没有真的发生公司变动（有新公司或退市）
     */
    public static boolean runCycle(MinecraftServer server, NewsData data, int day, long now) {
        MarketData market = MarketManager.data(server);
        boolean fired = false;

        // 先看谁撑不下去了：只有跌破发行价不少、又抽中了退市概率才会退
        for (CompanyState state : new ArrayList<>(data.listedDynamic())) {
            if (!state.listed()) {
                continue;
            }
            double price = market.price(state.stockId());
            double ratio = state.basePrice() > 0.0D ? price / state.basePrice() : 1.0D;
            double risk = delistRisk(state, ratio);
            if (risk > 0.0D && RANDOM.nextDouble() < risk) {
                boolean distressed = ratio < 0.85D;
                if (distressed) {
                    // 股价长期低迷：按最后成交价清偿
                    fired |= delist(server, data, state, "life_delist", 1.0D, ratio - 1.0D, now, day);
                } else {
                    // 经营突然崩了：清算离场，股东按清算价拿回六成左右
                    fired |= delist(server, data, state, "life_bankrupt", 0.6D, -0.4D, now, day);
                }
            }
        }

        // 经营预警：小公司撑不住之前，先发一条「利润可能不及预期」的稿子，
        // 让下行有个过程，而不是某天突然就退市了
        if (RANDOM.nextDouble() < 0.25D) {
            CompanyState weakest = pickWarningTarget(data.listedDynamic());
            if (weakest != null) {
                fired |= MarketEventManager.publish(server, data, "fi_34", weakest, now, day);
            }
        }

        // 再看要不要放一家新公司进来。市场越满，越难再进人
        if (data.hasRoom()) {
            double chance = 0.55D - 0.035D * (double) data.dynamicCount();
            if (RANDOM.nextDouble() < chance) {
                fired |= ipo(server, data, day, now, CompanyFactory.randomSector(), "", "life_ipo") != null;
            }
        }
        return fired;
    }

    /**
     * 退市概率：体质越硬越难倒；只有股价真的跌惨了才会有明显的退市风险，
     * 经营正常的公司不会因为一次抽签就突然消失（不然玩家会觉得「公司凭空没了」）。
     *
     * <p>曲线分三段：跌破八成五才开始有风险，跌破一半才真正危险；
     * 同样的情况下，体质越硬（＝隐藏级别越高）越扛得住。
     */
    private static double delistRisk(CompanyState state, double ratio) {
        // 就算经营看着正常，小公司也会有一定概率突然倒下（这就是「过一段时间可能有公司倒闭」）；
        // 股价跌得越惨，这个概率越高。体质越硬（隐藏级别越高），两项都越低。
        double structural = 0.15D;
        double distress = ratio >= 0.85D ? 0.0D : Math.min(1.0D, (0.85D - ratio) / 0.85D);
        return state.tier().delistChance() * (structural + distress * 2.2D);
    }

    /** 业绩预警优先挑小公司：越弱越容易先出事。 */
    private static CompanyState pickWarningTarget(List<CompanyState> candidates) {
        List<CompanyState> pool = new ArrayList<>();
        for (CompanyState state : candidates) {
            int weight = switch (state.tier()) {
                case SMALL -> 4;
                case MEDIUM -> 3;
                case LARGE_MID -> 2;
                case LARGE -> 1;
                case LEADER -> 0;
            };
            for (int i = 0; i < weight; i++) {
                pool.add(state);
            }
        }
        if (pool.isEmpty()) {
            return null;
        }
        return pool.get(RANDOM.nextInt(pool.size()));
    }

    /**
     * 让一家新公司上市。钱、股份、走势都按主模组那套池子机制建。
     *
     * @param sectorId 行业；空串表示随机
     * @param founder  创办人（自立门户时用），空串表示正常新设
     * @param eventId  上报纸用的事件 id（life_ipo / life_spinoff）
     */
    public static CompanyState ipo(MinecraftServer server, NewsData data, int day, long now,
                                   String sectorId, String founder, String eventId) {
        return ipo(server, data, day, now, sectorId, founder, eventId, -1);
    }

    /**
     * 让一家新公司上市，并指定图标风格。
     *
     * @param styleIndex 指定风格下标（本行业风格池里的第几套）；小于 0 表示照旧随机摸奖
     */
    public static CompanyState ipo(MinecraftServer server, NewsData data, int day, long now,
                                   String sectorId, String founder, String eventId, int styleIndex) {
        if (!data.hasRoom()) {
            return null;
        }
        String stockId = data.nextCompanyId();
        Set<String> takenNames = data.takenNames(null);
        CompanyState state = CompanyFactory.create(stockId, takenNames, data.takenSymbols(),
                sectorId, founder, day);
        if (styleIndex >= 0) {
            // 股神面板里手选的风格：夹回本行业风格池的范围，写进公司档案
            int count = LogoStyle.schemeCount(state.sectorId());
            state.setLogoStyle(count > 0 ? Math.floorMod(styleIndex, count) : 0);
        }

        Set<String> taken = data.takenNames(null);
        String ceo = founder == null || founder.isBlank() ? CeoGenerator.generate(taken) : founder;
        taken.add(ceo);
        state.replaceCeo(ceo, day);
        state.setTeam(CeoGenerator.generateTeam(taken));
        data.addCompany(state);

        MarketData market = MarketManager.data(server);
        double pool = state.basePrice() * (double) state.totalShares();
        DynamicMarketData dynamic = (DynamicMarketData) (Object) market;
        dynamic.moreStockLoans$listStock(stockId, pool, (double) state.totalShares());

        // 上市首日：多数上涨，偶尔破发。这个百分比会写进新闻，报纸上就是「首日涨 X%」
        double debut = RANDOM.nextInt(5) == 0
                ? -(0.02D + RANDOM.nextDouble() * 0.06D)
                : 0.02D + RANDOM.nextDouble() * 0.12D;
        market.setEmcPool(stockId, pool * (1.0D + debut));
        market.recordPrice(stockId);
        market.setDirty();

        data.addItem(new NewsItem(now, day, stockId, eventId, debut, false, "", "", "", ""));
        announce(server, Component.translatable(
                "life_spinoff".equals(eventId)
                        ? "news.more_stock_loans.broadcast.spinoff"
                        : "news.more_stock_loans.broadcast.ipo",
                Component.translatable(Companies.nameKey(stockId)),
                Component.literal(state.symbol()),
                Component.translatable(Companies.sectorNameKey(state.sectorId())),
                Component.literal(MarketFormat.emc(state.basePrice())),
                Component.literal(percentText(debut))
                        .withStyle(cn.blockforge.generated.morestockloans.net.NewsChatColors
                                .styleFor(debut >= 0.0D))).withStyle(ChatFormatting.GOLD));
        return state;
    }

    /**
     * 让一家新公司退市。
     *
     * @param multiplier 清偿倍率：1 = 按最后价格，1.25 = 溢价收购
     * @param move       报纸上显示的「当日涨跌」
     * @return 有没有真的退市
     */
    public static boolean delist(MinecraftServer server, NewsData data, CompanyState state,
                                 String eventId, double multiplier, double move, long now, int day) {
        if (state == null || !state.listed() || Companies.flagship(state.stockId())) {
            return false;
        }
        String stockId = state.stockId();
        MarketData market = MarketManager.data(server);
        double price = market.price(stockId);
        List<UUID> holders = new ArrayList<>();
        for (Map.Entry<UUID, Long> entry : market.holders(stockId)) {
            if (entry.getValue() != null && entry.getValue() > 0L) {
                holders.add(entry.getKey());
            }
        }
        long paid = ((DynamicMarketData) (Object) market).moreStockLoans$delistStock(stockId, multiplier);
        market.setDirty();
        data.markDelisted(stockId);

        data.addItem(new NewsItem(now, day, stockId, eventId, move, false, "", "", "", ""));
        Component name = Component.translatable(Companies.nameKey(stockId));
        if ("life_bankrupt".equals(eventId)) {
            announce(server, Component.translatable("news.more_stock_loans.broadcast.bankrupt",
                    name, Component.literal(state.symbol()),
                    Component.literal(MarketFormat.emc(price * multiplier)),
                    Component.literal(MarketFormat.emc((double) paid))).withStyle(ChatFormatting.RED));
        } else if ("life_buyout".equals(eventId)) {
            announce(server, Component.translatable("news.more_stock_loans.broadcast.buyout",
                    name, Component.literal(state.symbol()),
                    Component.literal(MarketFormat.emc(price * multiplier)),
                    Component.literal(MarketFormat.emc((double) paid))).withStyle(ChatFormatting.GOLD));
        } else {
            announce(server, Component.translatable("news.more_stock_loans.broadcast.delist",
                    name, Component.literal(state.symbol()),
                    Component.literal(MarketFormat.emc(price)),
                    Component.literal(MarketFormat.emc((double) paid))).withStyle(ChatFormatting.RED));
        }
        // 在线的股东马上把清偿款领到手，不用等下次上线
        for (UUID holder : holders) {
            ServerPlayer online = server.getPlayerList().getPlayer(holder);
            if (online == null) {
                continue;
            }
            MarketManager.claimDividends(server, online);
            // 联动：这只股票原本可能是他贷款的质押物，退市后质押物少了一块，
            // 有欠款的人要当场知道，别等下次查保证金才发现
            if (MarketManager.outstandingDebt(server, online) > 0L) {
                online.sendSystemMessage(Component.translatable(
                                "news.more_stock_loans.broadcast.collateral_warning",
                                name, Component.literal(state.symbol()))
                        .withStyle(ChatFormatting.YELLOW));
            }
        }
        return true;
    }

    /**
     * 自立门户：现任 CEO 辞职，用他的名义在同行业开一家新公司。
     * 原公司当场失去 CEO（股价由调用方按事件冲击处理）。
     */
    public static CompanyState spinoff(MinecraftServer server, NewsData data, CompanyState origin,
                                       int day, long now) {
        if (origin == null || origin.ceo().isEmpty() || !data.hasRoom()) {
            return null;
        }
        String ceo = origin.ceo();
        beginCeoVacancy(origin, day, now);
        CompanyState created = ipo(server, data, day, now, origin.sectorId(), ceo, "life_spinoff");
        if (created == null) {
            // 名额刚好被别人占了：人还是走了，只是公司没开成
            return null;
        }
        return created;
    }

    // ------------------------------------------------------------------ CEO 空档期

    /** 公司里有没有能立刻顶上来的备选（高管团队有人，且不是刚起步的小／中小公司，或代码命中）。 */
    public static boolean hasReadySuccessor(CompanyState state) {
        if (state == null) {
            return false;
        }
        String team = state.team();
        if (team == null || team.isBlank()) {
            return false;
        }
        boolean senior = state.tier() != CompanyTier.SMALL && state.tier() != CompanyTier.MEDIUM;
        return senior || Math.floorMod(state.stockId().hashCode(), 100) < 55;
    }

    /**
     * CEO 空档期时长（tick）：有备选的公司 2~5 分钟就能顶上；没有备选的要重新物色，10~20 分钟。
     */
    public static long vacancyTicks(CompanyState state) {
        if (hasReadySuccessor(state)) {
            return (120L + RANDOM.nextInt(181)) * 20L;
        }
        return (600L + RANDOM.nextInt(601)) * 20L;
    }

    /** 让一家公司进入 CEO 空档期（旧 CEO 记入档案），到点由服务器 tick 自动任命继任者。 */
    public static long beginCeoVacancy(CompanyState state, int day, long now) {
        if (state == null) {
            return -1L;
        }
        if (state.ceoVacant()) {
            if (state.ceoVacantUntil() < 0L) {
                long until = now + vacancyTicks(state);
                state.setCeoVacantUntil(until);
                return until;
            }
            return state.ceoVacantUntil();
        }
        long until = now + vacancyTicks(state);
        state.vacateCeo(day, until);
        return until;
    }

    /** 空档期结束时挑一位继任者：有备选从高管里提拔，没备选就外部招聘。 */
    public static String takeSuccessor(NewsData data, CompanyState state) {
        if (state == null) {
            return "";
        }
        if (hasReadySuccessor(state)) {
            String team = state.team();
            String[] members = team == null ? new String[0] : team.split("、");
            List<String> remaining = new ArrayList<>();
            String chosen = "";
            Set<String> taken = data.takenNames(null);
            for (String raw : members) {
                String name = raw == null ? "" : raw.strip();
                if (name.isEmpty()) {
                    continue;
                }
                if (chosen.isEmpty() && !taken.contains(name)) {
                    chosen = name;
                } else {
                    remaining.add(name);
                }
            }
            if (!chosen.isEmpty()) {
                state.setTeam(String.join("、", remaining));
                return chosen;
            }
        }
        return CeoGenerator.generate(data.takenNames(null));
    }

    // ------------------------------------------------------------------ 重新上市 / 删除

    /**
     * 让一家已退市的公司重新挂牌上市（股神面板 / 重新上市事件）。
     * 公司档案、CEO、团队、风格都延续，资金池按发行价 × 总股本重新建立。
     */
    public static boolean relist(MinecraftServer server, NewsData data, CompanyState state,
                                 String eventId, long now, int day) {
        if (server == null || data == null || state == null
                || state.listed() || Companies.flagship(state.stockId())) {
            return false;
        }
        if (!data.hasRoom()) {
            return false;
        }
        String stockId = state.stockId();
        if (!data.relist(stockId)) {
            return false;
        }
        MarketData market = MarketManager.data(server);
        double pool = Math.max(1.0D, state.basePrice()) * (double) Math.max(1L, state.totalShares());
        DynamicMarketData dynamic = (DynamicMarketData) (Object) market;
        dynamic.moreStockLoans$listStock(stockId, pool, (double) state.totalShares());
        double debut = RANDOM.nextInt(5) == 0
                ? -(0.02D + RANDOM.nextDouble() * 0.06D)
                : 0.02D + RANDOM.nextDouble() * 0.12D;
        market.setEmcPool(stockId, pool * (1.0D + debut));
        market.recordPrice(stockId);
        market.setDirty();
        if (state.ceoVacant()) {
            // 退市期间空档期停摆：重新上市后重新计时
            state.setCeoVacantUntil(now + vacancyTicks(state));
        }
        data.addItem(new NewsItem(now, day, stockId,
                eventId == null || eventId.isBlank() ? "life_relist" : eventId, debut, false,
                "", "", "", ""));
        Component name = Component.translatable(Companies.nameKey(stockId));
        announce(server, Component.translatable("news.more_stock_loans.broadcast.relist",
                name, Component.literal(state.symbol()),
                Component.literal(percentText(debut))
                        .withStyle(cn.blockforge.generated.morestockloans.net.NewsChatColors
                                .styleFor(debut >= 0.0D))).withStyle(ChatFormatting.GOLD));
        return true;
    }

    /** 退市/收购之后给「审计警告」事件用的追加判定：小公司更容易被直接带走。 */
    public static boolean delistRiskRoll(MinecraftServer server, NewsData data, CompanyState state, int day, long now) {
        if (state == null || !state.listed() || Companies.flagship(state.stockId())) {
            return false;
        }
        MarketData market = MarketManager.data(server);
        double price = market.price(state.stockId());
        double ratio = state.basePrice() > 0.0D ? price / state.basePrice() : 1.0D;
        double risk = Math.min(0.85D, state.tier().delistChance() * 1.6D + (ratio < 0.5D ? 0.25D : 0.0D));
        if (RANDOM.nextDouble() >= risk) {
            return false;
        }
        return delist(server, data, state, "life_delist", 1.0D, ratio - 1.0D, now, day);
    }

    private static String percentText(double percent) {
        String arrow = percent >= 0.0D ? "\u25B2 +" : "\u25BC ";
        return arrow + String.format(java.util.Locale.ROOT, "%.1f%%", Math.abs(percent) * 100.0D);
    }

    private static void announce(MinecraftServer server, Component message) {
        server.getPlayerList().broadcastSystemMessage(message, false);
    }
}
