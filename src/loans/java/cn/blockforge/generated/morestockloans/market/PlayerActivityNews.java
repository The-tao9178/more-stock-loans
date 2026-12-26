package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 玩家自己的操作也能上报纸、也能影响行情，并且会触发隐藏成就。
 *
 * <p>怎么接进来的：主模组的 {@code MarketManager.trade} 前后各被 Mixin 拦一下
 * （见 {@code MarketManagerTradeMixin}）——前一次记下「这笔交易之前他有几股」，
 * 后一次比对「现在有几股」，差出来的就是真正成交的数量（交易失败时差是 0，不会误报）。
 *
 * <p>什么事会触发玩家事件（每条都有冷却，不会刷屏）：
 * <ul>
 *   <li><b>pl_01 / pl_02</b>：大额买入 / 集中减持（原有规则）；</li>
 *   <li><b>pl_05</b>：首次举牌成为第一大股东（持股 ≥ 20% 且是全市场最大持有人）；</li>
 *   <li><b>pl_03</b>：原本的第一大股东一次性清仓离场；</li>
 *   <li><b>pl_06</b>：买下某家公司 ≥ 99% 的股份（同时解锁隐藏成就「一股不剩」）；</li>
 *   <li><b>pl_07</b>：把全市场所有上市公司都买到 ≥ 99%（解锁超级隐藏成就「扫货全市场」）；</li>
 *   <li><b>pl_08</b>：清空全部持仓离场；</li>
 *   <li><b>pl_04</b>：大额贷款入市（由 {@link #onLoan} 触发，金额越大越容易上报纸）。</li>
 * </ul>
 */
public final class PlayerActivityNews {
    /** 成交股数占总股本超过这个比例才发稿。 */
    private static final double BIG_RATIO = 0.03D;
    /** 或者成交金额超过这个数（EMC）也算大额。 */
    private static final double BIG_VALUE = 200_000.0D;
    /** 成为「第一大股东」的门槛比例。 */
    private static final double MAJOR_RATIO = 0.20D;
    /** 视为「买光」的比例门槛：差额留 1% 给恒定乘积市场里永远买不掉的那点流通盘。 */
    private static final double FULL_RATIO = 0.99D;
    /** 同一只股票同一种稿子的冷却（tick）。 */
    private static final long COOLDOWN_TICKS = 3_000L;

    private static final Map<String, Long> LAST_NEWS = new ConcurrentHashMap<>();
    private static final Random RANDOM = new Random();

    /** 一笔交易开始前的快照：只在一个服务器线程里用，用 ThreadLocal 最省事也最安全。 */
    private record Pending(UUID playerId, String stockId, boolean buying, long holdingsBefore) {
    }

    private static final ThreadLocal<Pending> PENDING = new ThreadLocal<>();

    private PlayerActivityNews() {
    }

    /** {@code trade} 开头调用：记下这笔交易之前的持仓。 */
    public static void before(ServerPlayer player, String stockId, boolean buying) {
        if (player == null || stockId == null || stockId.isEmpty()) {
            PENDING.remove();
            return;
        }
        try {
            MinecraftServer server = player.getServer();
            if (server == null) {
                PENDING.remove();
                return;
            }
            long before = MarketManager.data(server).holding(player.getUUID(), stockId);
            PENDING.set(new Pending(player.getUUID(), stockId, buying, before));
        } catch (RuntimeException exception) {
            PENDING.remove();
        }
    }

    /** {@code trade} 返回后调用：比对持仓变化，够大 / 触发里程碑就写一条带玩家名字的新闻。 */
    public static void after(ServerPlayer player) {
        Pending pending = PENDING.get();
        PENDING.remove();
        if (player == null || pending == null) {
            return;
        }
        try {
            MinecraftServer server = player.getServer();
            if (server == null) {
                return;
            }
            MarketData market = MarketManager.data(server);
            long now = server.overworld().getGameTime();
            UUID playerId = player.getUUID();
            long after = market.holding(playerId, pending.stockId());
            long delta = after - pending.holdingsBefore();
            if (delta == 0L) {
                // 交易没成交（余额不够 / 盘面不够 / 条件不满足）：不写新闻
                return;
            }
            NewsData data = MarketEventManager.data(server);
            CompanyState state = data.company(pending.stockId());
            if (state == null || !state.listed()) {
                return;
            }
            long shares = Math.max(1L, state.totalShares());
            long fullLine = (long) Math.ceil(shares * FULL_RATIO);
            long majorLine = (long) Math.ceil(shares * MAJOR_RATIO);
            long beforeShares = pending.holdingsBefore();
            double price = market.price(pending.stockId());
            double value = Math.abs(delta) * (price > 0.0D ? price : 1.0D);
            int day = (int) MarketEventManager.today(server);
            String name = player.getName().getString();
            boolean fired = false;

            if (delta > 0L && after >= fullLine && beforeShares < fullLine) {
                // 买光一家公司：隐藏成就 + 新闻
                if (ready("pl_06", pending.stockId(), now)) {
                    fired |= MarketEventManager.publishActor(server, data, "pl_06", state, name, 1.0D,
                            now, day);
                }
                PlayerAchievements.award(server, player, PlayerAchievements.ALL_SHARES,
                        "message.more_stock_loans.achievement.all_shares");
                if (allCompaniesOwned(market, data, playerId)) {
                    if (ready("pl_07", pending.stockId(), now)) {
                        fired |= MarketEventManager.publishActor(server, data, "pl_07", state, name,
                                1.0D, now, day);
                    }
                    PlayerAchievements.award(server, player, PlayerAchievements.ALL_MARKET,
                            "message.more_stock_loans.achievement.all_market");
                }
            }

            if (delta > 0L && beforeShares < majorLine && after >= majorLine
                    && isTopHolder(market, playerId, pending.stockId())) {
                if (ready("pl_05", pending.stockId(), now)) {
                    fired |= MarketEventManager.publishActor(server, data, "pl_05", state, name, 0.8D,
                            now, day);
                }
            }

            if (delta < 0L && beforeShares >= majorLine && after == 0L) {
                // 原本的大股东一把清仓：比普通减持更劲爆
                if (ready("pl_03", pending.stockId(), now)) {
                    fired |= MarketEventManager.publishActor(server, data, "pl_03", state, name, 1.0D,
                            now, day);
                }
            }

            if (delta < 0L && after == 0L && beforeShares > 0L
                    && noHoldingsLeft(market, playerId)) {
                if (ready("pl_08", pending.stockId(), now)) {
                    fired |= MarketEventManager.publishActor(server, data, "pl_08", state, name, 0.6D,
                            now, day);
                }
            }

            double ratio = (double) Math.abs(delta) / (double) shares;
            if (ratio >= BIG_RATIO || value >= BIG_VALUE) {
                String eventId = delta > 0L ? "pl_01" : "pl_02";
                if (ready(eventId, pending.stockId(), now)) {
                    fired |= MarketEventManager.publishActor(server, data, eventId, state, name, 0.8D,
                            now, day);
                }
            }

            if (fired) {
                // 刚写进去的新闻要马上推给所有玩家（报纸 / 手机才有得看），行情也顺便刷新
                MarketManager.broadcast(server);
                cn.blockforge.generated.morestockloans.net.NewsNetworking.broadcast(server);
            }
        } catch (RuntimeException exception) {
            // 玩家交易绝对不能因为「写新闻」这一步出错而被回滚：只记一笔日志
            cn.blockforge.generated.morestockloans.MoreStockLoans.LOGGER.debug(
                    "[更多炒股] 玩家活动新闻跳过：{}", exception.getMessage());
        }
    }

    /**
     * 玩家借了一笔大额贷款：按金额给个概率发一条「举债入市」的新闻。
     *
     * <p>只在借款成功（钱真的到账）之后调用。金额越大越容易上报纸；
     * 小额贷款不会触发，免得每次周转都被写成新闻。
     */
    public static void onLoan(MinecraftServer server, ServerPlayer player, long amount) {
        if (server == null || player == null || amount <= 0L) {
            return;
        }
        try {
            double chance = amount >= 50_000L ? 0.75D
                    : amount >= 20_000L ? 0.50D
                    : amount >= 5_000L ? 0.30D : 0.0D;
            if (chance <= 0.0D || RANDOM.nextDouble() > chance) {
                return;
            }
            MarketData market = MarketManager.data(server);
            NewsData data = MarketEventManager.data(server);
            CompanyState target = targetForLoan(market, data, player.getUUID());
            if (target == null || !target.listed()) {
                return;
            }
            long now = server.overworld().getGameTime();
            if (!ready("pl_04", target.stockId(), now)) {
                return;
            }
            int day = (int) MarketEventManager.today(server);
            if (MarketEventManager.publishActor(server, data, "pl_04", target, player.getName().getString(),
                    0.6D, now, day)) {
                MarketManager.broadcast(server);
                cn.blockforge.generated.morestockloans.net.NewsNetworking.broadcast(server);
            }
        } catch (RuntimeException exception) {
            cn.blockforge.generated.morestockloans.MoreStockLoans.LOGGER.debug(
                    "[更多炒股] 贷款新闻跳过：{}", exception.getMessage());
        }
    }

    /** 贷款新闻落在哪家公司：玩家持仓最多的那家，没有持仓就随机挑一家在交易的。 */
    private static CompanyState targetForLoan(MarketData market, NewsData data, UUID playerId) {
        CompanyState best = null;
        long bestHeld = 0L;
        for (CompanyState state : data.listed()) {
            long held = market.holding(playerId, state.stockId());
            if (held > bestHeld) {
                bestHeld = held;
                best = state;
            }
        }
        if (best != null) {
            return best;
        }
        List<CompanyState> listed = data.listed();
        if (listed.isEmpty()) {
            return null;
        }
        CompanyState fallback = null;
        int seen = 0;
        for (CompanyState state : listed) {
            seen++;
            if (RANDOM.nextInt(seen) == 0) {
                fallback = state;
            }
        }
        return fallback;
    }

    private static boolean isTopHolder(MarketData market, UUID playerId, String stockId) {
        List<Map.Entry<UUID, Long>> top = market.holdersSorted(stockId, 1);
        return !top.isEmpty() && top.get(0).getKey().equals(playerId);
    }

    /** 这位玩家是否已经买下一家公司 ≥ 99% 的股份（或盘面已经买不到更多）。 */
    private static boolean ownsCompany(MarketData market, UUID playerId, String stockId, long totalShares) {
        long shares = Math.max(1L, totalShares);
        long held = market.holding(playerId, stockId);
        if (held <= 0L) {
            return false;
        }
        if (held >= (long) Math.ceil(shares * FULL_RATIO)) {
            return true;
        }
        return market.maxBuyable(stockId) <= 0L && held * 2L >= shares;
    }

    /** 全市场所有上市公司都被这位玩家买光了吗？ */
    private static boolean allCompaniesOwned(MarketData market, NewsData data, UUID playerId) {
        List<CompanyState> listed = data.listed();
        if (listed.isEmpty()) {
            return false;
        }
        for (CompanyState state : listed) {
            if (!ownsCompany(market, playerId, state.stockId(), state.totalShares())) {
                return false;
            }
        }
        return true;
    }

    /** 这位玩家在交易里的所有公司上是否已经没有任何持仓。 */
    private static boolean noHoldingsLeft(MarketData market, UUID playerId) {
        for (Companies.Info info : Companies.all()) {
            if (info != null && market.holding(playerId, info.stockId()) > 0L) {
                return false;
            }
        }
        return true;
    }

    private static boolean ready(String eventId, String stockId, long now) {
        if (LAST_NEWS.size() > 256) {
            LAST_NEWS.clear();
        }
        String key = eventId + "|" + stockId;
        Long last = LAST_NEWS.get(key);
        if (last != null && now - last < COOLDOWN_TICKS) {
            return false;
        }
        LAST_NEWS.put(key, now);
        return true;
    }

    /** 退出世界 / 换存档时清掉冷却。 */
    public static void reset() {
        LAST_NEWS.clear();
        PENDING.remove();
        PlayerAchievements.reset();
    }
}
