package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * 新上市公司的持仓估值。
 *
 * <p>主模组算「你手上的股票值多少钱」时只遍历它写死的八只股票，新公司不在里面——
 * 于是玩家买了新公司的股票，现金少了、质押物却没多，保证金比例会被算低，
 * 可能平白触发强平。这显然不对。
 *
 * <p>这里按主模组同一个口径（「现在全部卖掉能拿回多少」，而不是「现价 × 股数」）
 * 把新公司的持仓补上，由 {@code MarketManagerPortfolioMixin} 加进主模组的
 * {@code positionValue} 结果里。这样贷款抵押、保证金、强平判断和界面上看到的数字就是一套。
 */
public final class DynamicPortfolio {
    private DynamicPortfolio() {
    }

    /** 这个玩家在新上市公司上的持仓，现在全卖掉能拿回多少 EMC。 */
    public static double value(MarketData data, UUID playerId) {
        if (data == null || playerId == null) {
            return 0.0D;
        }
        double total = 0.0D;
        for (Companies.Info info : Companies.all()) {
            if (info.flagship() || !info.listed()) {
                continue;
            }
            long held = data.holding(playerId, info.stockId());
            if (held <= 0L) {
                continue;
            }
            double proceeds = data.proceedsForShares(info.stockId(), held);
            if (Double.isFinite(proceeds) && proceeds > 0.0D) {
                total += proceeds;
            }
        }
        return total;
    }

    /**
     * 把玩家在新上市公司上的持仓全部卖掉（「清仓全部」时用）。
     *
     * <p>主模组的「清仓全部」只遍历它写死的八只股票，新公司不在那张表里——
     * 玩家点了清仓，主界面看着是清干净了，其实新公司的股票还留在账上。
     * 这里补上这一段，全部走主模组自己的 {@code trade}，手续费、税、公告和提示都是同一套。
     *
     * <p>卖完一只再看还剩多少股：万一服务器只成交了一部分（盘面不够），
     * 下一次循环接着卖，直到卖光或者一股都卖不动为止，不会死循环。
     */
    public static int sellAll(ServerPlayer player) {
        MinecraftServer server = player == null ? null : player.getServer();
        if (server == null) {
            return 0;
        }
        MarketData data = MarketManager.data(server);
        UUID playerId = player.getUUID();
        int kinds = 0;
        for (Companies.Info info : Companies.all()) {
            if (info.flagship() || !info.listed()) {
                continue;
            }
            String stockId = info.stockId();
            long held = data.holding(playerId, stockId);
            if (held <= 0L) {
                continue;
            }
            kinds++;
            for (int guard = 0; guard < 16 && held > 0L; guard++) {
                int chunk = (int) Math.min(held, (long) MarketManager.MAX_SHARES_PER_TRADE);
                MarketManager.trade(player, stockId, chunk, false);
                long after = data.holding(playerId, stockId);
                if (after >= held) {
                    // 卖不动了（钱打不过去、或者没有这只股票）：留着，别在这儿空转
                    break;
                }
                held = after;
            }
        }
        return kinds;
    }
}
