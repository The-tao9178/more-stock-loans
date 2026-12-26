package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.morestockloans.net.NewsNetworking;
import cn.blockforge.generated.morestockloans.net.StockGodPayload;
import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Locale;

/**
 * 「股神」面板背后的服务器操作：把 {@code /stocktest} 那套测试能力做成一串可直接调用的方法。
 *
 * <p>为什么不直接复用命令：命令是给玩家手打的（还要想 id），面板里点按钮的时候
 * 服务器需要「先验权限、再执行、再回一句人话、最后把新报纸推给所有人」这一整套。
 * 两者走的是同一批底层方法（{@link MarketEventManager#force}、{@link CompanyLifecycle}……），
 * 所以面板里点出来的效果和命令、和正常玩出来的完全一致。
 *
 * <p><b>权限</b>：每个操作都先过 {@link #canUse}——服务器开着测试模式，且玩家是 OP 2 级以上
 * 或单人存档房主。客户端只是发请求，判断永远在服务器这边。
 */
public final class StockGodActions {
    private StockGodActions() {
    }

    /** 这个玩家能不能用股神面板：测试模式开着 + 有管理权限。 */
    public static boolean canUse(MinecraftServer server, ServerPlayer player) {
        if (server == null || player == null) {
            return false;
        }
        try {
            NewsData data = MarketEventManager.data(server);
            if (!data.testMode()) {
                return false;
            }
            return player.hasPermissions(2) || server.isSingleplayerOwner(player.getGameProfile());
        } catch (RuntimeException exception) {
            return false;
        }
    }

    /** 没权限时的提示。 */
    public static Component denied() {
        return Component.translatable("god.more_stock_loans.msg.denied").withStyle(ChatFormatting.RED);
    }

    /** 执行一个面板操作，返回要发给操作人的提示（可能为 null）。 */
    public static Component apply(MinecraftServer server, StockGodPayload payload) {
        if (server == null || payload == null) {
            return null;
        }
        NewsData data = MarketEventManager.data(server);
        int day = (int) MarketEventManager.today(server);
        data.ensureBase(day);
        Component feedback = switch (payload.action()) {
            case StockGodPayload.ACTION_SET_INTERVAL ->
                    setInterval(server, data, payload.value());
            case StockGodPayload.ACTION_TRIGGER_EVENT ->
                    triggerEvent(server, payload.target(), payload.arg());
            case StockGodPayload.ACTION_RANDOM -> randomCycle(server);
            case StockGodPayload.ACTION_IPO -> ipo(server, data, payload.target(), payload.value());
            case StockGodPayload.ACTION_DELIST -> delist(server, data, payload.target(), false);
            case StockGodPayload.ACTION_BANKRUPT -> delist(server, data, payload.target(), true);
            case StockGodPayload.ACTION_SET_STRENGTH ->
                    setStrength(server, data, payload.target(), payload.value());
            case StockGodPayload.ACTION_SET_CEO -> setCeo(server, data, payload.target(), payload.arg());
            case StockGodPayload.ACTION_CLEAR_NEWS -> clearNews(server, data);
            case StockGodPayload.ACTION_SET_TEST_MODE -> setTestMode(server, data, payload.value() != 0);
            case StockGodPayload.ACTION_SET_CUSTOM_MODE -> setCustomMode(server, data, payload.value() != 0);
            case StockGodPayload.ACTION_RELIST -> relist(server, data, payload.target());
            case StockGodPayload.ACTION_DELETE_COMPANY -> deleteCompany(server, data, payload.target());
            default -> null;
        };
        // 面板上看到的所有数字都来自报纸快照 / 主模组行情：改完立刻重推一遍
        try {
            MarketManager.broadcast(server);
        } catch (RuntimeException ignored) {
            // 行情推不动不影响报纸
        }
        try {
            NewsNetworking.broadcast(server);
        } catch (RuntimeException ignored) {
            // 同理
        }
        return feedback;
    }

    // ------------------------------------------------------------------ 各条操作

    private static Component setInterval(MinecraftServer server, NewsData data, int seconds) {
        int clamped = MarketEventManager.setIntervalSeconds(server, data, seconds);
        return Component.translatable("god.more_stock_loans.msg.interval", clamped)
                .withStyle(ChatFormatting.AQUA);
    }

    private static Component triggerEvent(MinecraftServer server, String eventId, String companyId) {
        MarketEvent event = MarketEvents.byId(eventId);
        if (event == null) {
            return Component.translatable("god.more_stock_loans.msg.event_missing", eventId)
                    .withStyle(ChatFormatting.RED);
        }
        boolean fired = MarketEventManager.force(server, eventId, companyId == null ? "" : companyId);
        if (!fired) {
            return Component.translatable("god.more_stock_loans.msg.failed")
                    .withStyle(ChatFormatting.RED);
        }
        return Component.translatable("god.more_stock_loans.msg.event",
                Component.translatable(MarketEventManager.eventTextKey(eventId)))
                .withStyle(ChatFormatting.AQUA);
    }

    private static Component randomCycle(MinecraftServer server) {
        boolean fired = MarketEventManager.forceCycle(server);
        if (!fired) {
            return Component.translatable("god.more_stock_loans.msg.random_empty")
                    .withStyle(ChatFormatting.YELLOW);
        }
        return Component.translatable("god.more_stock_loans.msg.random").withStyle(ChatFormatting.AQUA);
    }

    private static Component ipo(MinecraftServer server, NewsData data, String sector, int styleIndex) {
        int day = (int) MarketEventManager.today(server);
        long now = server.overworld().getGameTime();
        String chosen = sector == null || sector.isBlank() || !Companies.sectorIds().contains(sector)
                ? CompanyFactory.randomSector() : sector;
        CompanyState created = CompanyLifecycle.ipo(server, data, day, now, chosen, "", "life_ipo",
                styleIndex);
        if (created == null) {
            return Component.translatable("god.more_stock_loans.msg.market_full", NewsData.MAX_COMPANIES)
                    .withStyle(ChatFormatting.RED);
        }
        data.nextIssue();
        return Component.translatable("god.more_stock_loans.msg.ipo",
                        Component.translatable(Companies.nameKey(created.stockId())),
                        Component.literal(created.symbol()),
                        Component.translatable(Companies.sectorNameKey(created.sectorId())))
                .withStyle(ChatFormatting.AQUA);
    }

    private static Component delist(MinecraftServer server, NewsData data, String companyId, boolean bankrupt) {
        CompanyState state = data.company(companyId);
        if (state == null) {
            return Component.translatable("god.more_stock_loans.msg.no_company", companyId)
                    .withStyle(ChatFormatting.RED);
        }
        if (Companies.flagship(companyId)) {
            return Component.translatable("god.more_stock_loans.msg.flagship").withStyle(ChatFormatting.RED);
        }
        if (!state.listed()) {
            return Component.translatable("god.more_stock_loans.msg.already_delisted")
                    .withStyle(ChatFormatting.YELLOW);
        }
        int day = (int) MarketEventManager.today(server);
        long now = server.overworld().getGameTime();
        double price = MarketManager.data(server).price(companyId);
        double ratio = state.basePrice() > 0.0D ? price / state.basePrice() - 1.0D : 0.0D;
        String eventId = bankrupt ? "life_bankrupt" : "life_delist";
        double multiplier = bankrupt ? 0.6D : 1.0D;
        boolean done = CompanyLifecycle.delist(server, data, state, eventId, multiplier, ratio, now, day);
        if (!done) {
            return Component.translatable("god.more_stock_loans.msg.already_delisted")
                    .withStyle(ChatFormatting.YELLOW);
        }
        data.nextIssue();
        Component name = Component.translatable(Companies.nameKey(companyId));
        return Component.translatable(bankrupt
                        ? "god.more_stock_loans.msg.bankrupt" : "god.more_stock_loans.msg.delist", name)
                .withStyle(ChatFormatting.AQUA);
    }

    private static Component relist(MinecraftServer server, NewsData data, String companyId) {
        CompanyState state = data.company(companyId);
        if (state == null) {
            return Component.translatable("god.more_stock_loans.msg.no_company", companyId)
                    .withStyle(ChatFormatting.RED);
        }
        if (Companies.flagship(companyId)) {
            return Component.translatable("god.more_stock_loans.msg.flagship").withStyle(ChatFormatting.RED);
        }
        if (state.listed()) {
            return Component.translatable("god.more_stock_loans.msg.already_listed")
                    .withStyle(ChatFormatting.YELLOW);
        }
        if (!data.hasRoom()) {
            return Component.translatable("god.more_stock_loans.msg.market_full", NewsData.MAX_COMPANIES)
                    .withStyle(ChatFormatting.RED);
        }
        int day = (int) MarketEventManager.today(server);
        long now = server.overworld().getGameTime();
        boolean done = CompanyLifecycle.relist(server, data, state, "life_relist", now, day);
        if (!done) {
            return Component.translatable("god.more_stock_loans.msg.relist_failed")
                    .withStyle(ChatFormatting.RED);
        }
        data.nextIssue();
        return Component.translatable("god.more_stock_loans.msg.relist",
                        Component.translatable(displayNameKey(state)), Component.literal(state.symbol()))
                .withStyle(ChatFormatting.AQUA);
    }

    private static Component deleteCompany(MinecraftServer server, NewsData data, String companyId) {
        CompanyState state = data.company(companyId);
        if (state == null) {
            return Component.translatable("god.more_stock_loans.msg.no_company", companyId)
                    .withStyle(ChatFormatting.RED);
        }
        if (Companies.flagship(companyId)) {
            return Component.translatable("god.more_stock_loans.msg.flagship").withStyle(ChatFormatting.RED);
        }
        if (state.listed()) {
            return Component.translatable("god.more_stock_loans.msg.delete_needs_delisted")
                    .withStyle(ChatFormatting.YELLOW);
        }
        String name = displayName(state);
        // 兜底清理行情池/持仓残留：正常退市流程已经清过，但旧存档或指令直接标退市可能还在
        try {
            MarketData market = MarketManager.data(server);
            ((DynamicMarketData) (Object) market).moreStockLoans$delistStock(companyId, 0.0D);
            market.setDirty();
        } catch (RuntimeException ignored) {
            // 行情池清理失败也不拦着删档案：公司已经从名单里移除，后续行情按不存在处理
        }
        if (!data.removeCompany(companyId)) {
            return Component.translatable("god.more_stock_loans.msg.delete_failed")
                    .withStyle(ChatFormatting.RED);
        }
        return Component.translatable("god.more_stock_loans.msg.delete_company", name)
                .withStyle(ChatFormatting.AQUA);
    }

    /** 公司的展示名：老公司走语言键，新公司直接是字符串。 */
    private static String displayName(CompanyState state) {
        String key = Companies.nameKey(state.stockId());
        if (key == null) {
            return state.name() == null || state.name().isBlank() ? state.symbol() : state.name();
        }
        return Component.translatable(key).getString();
    }

    private static Component setStrength(MinecraftServer server, NewsData data, String companyId, int value) {
        CompanyState state = data.company(companyId);
        if (state == null) {
            return Component.translatable("god.more_stock_loans.msg.no_company", companyId)
                    .withStyle(ChatFormatting.RED);
        }
        state.setStrengthValue(value);
        data.setDirty();
        return Component.translatable("god.more_stock_loans.msg.strength",
                        Component.translatable(displayNameKey(state)),
                        state.strength(),
                        Component.translatable(tierKey(state.tier())))
                .withStyle(ChatFormatting.AQUA);
    }

    private static Component setCeo(MinecraftServer server, NewsData data, String companyId, String name) {
        CompanyState state = data.company(companyId);
        if (state == null) {
            return Component.translatable("god.more_stock_loans.msg.no_company", companyId)
                    .withStyle(ChatFormatting.RED);
        }
        String clean = name == null ? "" : name.strip();
        if (clean.isEmpty()) {
            return Component.translatable("god.more_stock_loans.msg.ceo_empty")
                    .withStyle(ChatFormatting.RED);
        }
        if (clean.length() > 24) {
            clean = clean.substring(0, 24);
        }
        int day = (int) MarketEventManager.today(server);
        long now = server.overworld().getGameTime();
        String before = state.ceo();
        if (clean.equals(before)) {
            return Component.translatable("god.more_stock_loans.msg.ceo",
                            Component.translatable(displayNameKey(state)), clean)
                    .withStyle(ChatFormatting.AQUA);
        }
        // 这个人在别处、或者本单位出现过没有：
        //   · 本公司前任 CEO → 旧 CEO 回归（hr_16）
        //   · 别家公司的现任 CEO → 被我们挖来了，对方公司当场空缺（hr_02 + hr_victim）
        //   · 别家公司的前任 CEO（现在没在别处当 CEO）→ 旧帅再就业（hr_23 + hr_ex）
        //   · 高管团队里的人（本单位或别家）→ 视作「原 CEO 因某事离职被顶替 / 被优化」，新人上任
        boolean formerHere = clean.equals(state.previousCeo()) && !clean.equals(before);
        CompanyState currentEmployer = data.companyByCeo(clean);
        CompanyState ceoOf = currentEmployer != null && currentEmployer != state ? currentEmployer : null;
        CompanyState execOf = null;
        CompanyState formerOf = null;
        if (ceoOf == null) {
            for (CompanyState other : data.companies().values()) {
                if (other == null || other == state) {
                    continue;
                }
                if (!other.team().isBlank() && containsMember(other.team(), clean)) {
                    execOf = other;
                }
                if (clean.equals(other.previousCeo()) && formerOf == null) {
                    formerOf = other;
                }
            }
        }
        boolean execHere = containsMember(state.team(), clean);
        state.replaceCeo(clean, day);
        data.setDirty();

        if (formerHere) {
            // 旧 CEO 回归：老员工回来了，市场用大涨迎接
            MarketEventManager.publishCeo(server, data, "hr_16", state, before, clean, clean,
                    1.0D, now, day);
            data.nextIssue();
            return Component.translatable("god.more_stock_loans.msg.ceo_return",
                            Component.translatable(displayNameKey(state)), clean)
                    .withStyle(ChatFormatting.AQUA);
        }
        if (ceoOf != null) {
            // 从别的公司挖来现任 CEO：对方公司进入 CEO 空档期，两边各一条新闻
            CompanyLifecycle.beginCeoVacancy(ceoOf, day, now);
            MarketEventManager.publishCeo(server, data, "hr_02", state, before, clean, clean,
                    1.0D, now, day);
            MarketEventManager.publishCeo(server, data, "hr_victim", ceoOf, clean, "", clean,
                    1.0D, now, day);
            data.nextIssue();
            return Component.translatable("god.more_stock_loans.msg.ceo_poach",
                            Component.translatable(displayNameKey(state)), clean,
                            Component.translatable(displayNameKey(ceoOf)))
                    .withStyle(ChatFormatting.AQUA);
        }
        if (formerOf != null) {
            // 别家公司被顶替的旧 CEO：直接被我们挖来重新出山（旧帅再就业）
            MarketEventManager.publishCeo(server, data, "hr_23", state, before, clean, clean,
                    1.0D, now, day);
            MarketEventManager.publishCeo(server, data, "hr_ex", formerOf, "", "", clean,
                    1.0D, now, day);
            data.nextIssue();
            return Component.translatable("god.more_stock_loans.msg.ceo_former_hire",
                            Component.translatable(displayNameKey(state)), clean,
                            Component.translatable(displayNameKey(formerOf)))
                    .withStyle(ChatFormatting.AQUA);
        }
        if (execHere || execOf != null) {
            // 同名高管（本单位提拔 / 别家高管被顶替后过来）：当作原 CEO 离职被顶替，新人接任
            if (execHere) {
                // 从自己的高管团队里扶正：团队名单里把他划掉
                state.setTeam(removeMember(state.team(), clean));
                data.setDirty();
            }
            if (execOf != null && !execHere) {
                execOf.setTeam(removeMember(execOf.team(), clean));
                data.setDirty();
            }
            MarketEventManager.publishCeo(server, data, "hr_01", state, before, "", clean,
                    1.0D, now, day);
            MarketEventManager.publishCeo(server, data, "hr_17", state, "", clean, clean,
                    1.0D, now, day);
            data.nextIssue();
            return Component.translatable(execHere
                            ? "god.more_stock_loans.msg.ceo_promote" : "god.more_stock_loans.msg.ceo_replace",
                            Component.translatable(displayNameKey(state)), clean)
                    .withStyle(ChatFormatting.AQUA);
        }
        // 完全新人：只换人，不额外编新闻（和原来一样）。
        // 但被换下来的旧 CEO 现在是「闲置前任」，给他排一条被其它公司挖走的后续连锁，
        // 让玩家手动换 CEO 也和旧帅再就业联动上。
        if (before != null && !before.isBlank()) {
            MarketEventManager.scheduleFormerCeoChain(data, state.stockId(), now);
            data.setDirty();
        }
        return Component.translatable("god.more_stock_loans.msg.ceo",
                        Component.translatable(displayNameKey(state)), clean)
                .withStyle(ChatFormatting.AQUA);
    }

    /** 高管团队是一串用「、」隔开的名字。 */
    private static boolean containsMember(String team, String name) {
        if (team == null || team.isBlank() || name == null || name.isBlank()) {
            return false;
        }
        for (String raw : team.split("、")) {
            if (name.equals(raw.strip())) {
                return true;
            }
        }
        return false;
    }

    private static String removeMember(String team, String name) {
        if (team == null || team.isBlank() || name == null || name.isBlank()) {
            return team == null ? "" : team;
        }
        StringBuilder out = new StringBuilder();
        for (String raw : team.split("、")) {
            String member = raw.strip();
            if (member.isEmpty() || name.equals(member)) {
                continue;
            }
            if (out.length() > 0) {
                out.append('、');
            }
            out.append(member);
        }
        return out.toString();
    }

    private static Component clearNews(MinecraftServer server, NewsData data) {
        int removed = data.items().size();
        data.clearItems();
        return Component.translatable("god.more_stock_loans.msg.clear", removed)
                .withStyle(ChatFormatting.AQUA);
    }

    private static Component setTestMode(MinecraftServer server, NewsData data, boolean enabled) {
        data.setTestMode(enabled);
        if (!enabled) {
            // 测试模式关了，自定义模式也一起关掉，免得留下一个点不动的开关
            data.setCustomMode(false);
        }
        return Component.translatable(enabled
                        ? "god.more_stock_loans.msg.test_on" : "god.more_stock_loans.msg.test_off")
                .withStyle(ChatFormatting.AQUA);
    }

    private static Component setCustomMode(MinecraftServer server, NewsData data, boolean enabled) {
        if (enabled && !data.testMode()) {
            return Component.translatable("god.more_stock_loans.msg.custom_needs_test")
                    .withStyle(ChatFormatting.RED);
        }
        data.setCustomMode(enabled);
        return Component.translatable(enabled
                        ? "god.more_stock_loans.msg.custom_on" : "god.more_stock_loans.msg.custom_off")
                .withStyle(ChatFormatting.AQUA);
    }

    // ------------------------------------------------------------------ 工具

    /** 公司名的语言键：老公司走语言文件里的名字，新公司用生成的名字本身。 */
    private static String displayNameKey(CompanyState state) {
        return Companies.nameKey(state.stockId()) == null ? state.stockId() : Companies.nameKey(state.stockId());
    }

    private static String tierKey(CompanyTier tier) {
        return "tier.more_stock_loans." + tier.name().toLowerCase(Locale.ROOT);
    }
}
