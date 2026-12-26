package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.market.StockRoster;
import cn.blockforge.generated.sharedstockexchange.net.MarketSnapshotPayload;

/**
 * 把服务器的完整行情快照「切一页」给主模组交易界面用。
 *
 * <p>主模组的交易界面固定画 8 行，数据按 {@code Stocks.ALL} 的顺序从快照数组里取。
 * 现在 {@code Stocks.ALL} 在交易界面打开期间会切成 8 行一页（见 {@link StockRoster}），
 * 所以快照也要跟着切同样的一段，否则第 2 页的 8 行会显示成前 8 家的价格。
 *
 * <p>只在翻页（窗口偏移 &gt; 0）时才真的复制数组；第一页直接返回原快照，零开销。
 * 结果按「快照对象 + 窗口偏移 + 名单版本」缓存，同一份数据一帧里被取好几次也只切一次。
 */
public final class MarketSnapshotProjection {
    private static MarketSnapshotPayload cachedSource;
    private static MarketSnapshotPayload cachedResult;
    private static int cachedOffset = -1;
    private static long cachedGeneration = -1L;
    private static int cachedWindow = -1;
    private static volatile MarketSnapshotPayload lastFull;

    private MarketSnapshotProjection() {
    }

    /** 客户端 {@code MarketCache.snapshot()} 实际返回的东西。 */
    public static MarketSnapshotPayload project(MarketSnapshotPayload source) {
        if (source != null) {
            lastFull = source;
        }
        if (source == null || !StockRoster.windowed()) {
            return source;
        }
        int offset = StockRoster.offset();
        // 没翻页 + 没筛选 = 和完整快照完全一致，直接原样返回，零开销
        if (offset <= 0 && !StockRoster.filtered()) {
            return source;
        }
        int window = StockRoster.viewSize();
        long generation = StockRoster.generation();
        if (source == cachedSource && offset == cachedOffset && generation == cachedGeneration
                && window == cachedWindow && cachedResult != null) {
            return cachedResult;
        }
        MarketSnapshotPayload result = slice(source, window);
        cachedSource = source;
        cachedResult = result;
        cachedOffset = offset;
        cachedGeneration = generation;
        cachedWindow = window;
        return result;
    }

    /** 最近一次收到的完整行情快照（没被切页的）；没收到过返回 null。 */
    public static MarketSnapshotPayload lastFull() {
        return lastFull;
    }

    /** 退出世界 / 收到空快照时清空，避免下一局还拿着上一局的持仓数算总资产。 */
    public static void clear() {
        lastFull = null;
        cachedSource = null;
        cachedResult = null;
        cachedOffset = -1;
        cachedGeneration = -1L;
        cachedWindow = -1;
    }

    /**
     * 按 {@link StockRoster#globalIndexAt(int)} 给出的「窗口里第 i 行 → 完整名单第几家」重新拼一份快照。
     * 翻页和筛选走的是同一条路，所以筛选后第 1 行显示的价格/涨跌/持仓一定是那一家公司的。
     */
    private static MarketSnapshotPayload slice(MarketSnapshotPayload source, int window) {
        int count = Math.max(0, window);
        double[] prices = new double[count];
        double[] emcPools = new double[count];
        double[] sharePools = new double[count];
        long[] holdings = new long[count];
        double[] costs = new double[count];
        double[] dividends = new double[count];
        double[] anchors = new double[count];
        String[] topNames = new String[count];
        long[] topShares = new long[count];

        int per = source.samplesPerStock();
        float[] history = new float[count * per];

        for (int i = 0; i < count; i++) {
            int global = StockRoster.globalIndexAt(i);
            prices[i] = readDouble(source.prices(), global, 0.0D);
            emcPools[i] = readDouble(source.emcPools(), global, 0.0D);
            sharePools[i] = readDouble(source.sharePools(), global, 0.0D);
            holdings[i] = readLong(source.holdings(), global, 0L);
            costs[i] = readDouble(source.costs(), global, 0.0D);
            dividends[i] = readDouble(source.dividends(), global, 0.0D);
            anchors[i] = readDouble(source.anchors(), global, 0.0D);
            topNames[i] = global < source.topNames().length && source.topNames()[global] != null
                    ? source.topNames()[global] : "";
            topShares[i] = readLong(source.topShares(), global, 0L);
            int sourceBase = global * per;
            int targetBase = i * per;
            int available = Math.min(per, Math.max(0, source.history().length - sourceBase));
            if (sourceBase >= 0 && available > 0) {
                System.arraycopy(source.history(), sourceBase, history, targetBase, available);
            }
        }
        return new MarketSnapshotPayload(prices, emcPools, sharePools, holdings, costs, history,
                dividends, anchors, topNames, topShares,
                source.balance(), source.pendingDividend(), source.cashMode(), source.driftSeconds(),
                source.debtAllowed(), source.liquidationEnabled());
    }

    private static double readDouble(double[] array, int index, double fallback) {
        return array != null && index >= 0 && index < array.length ? array[index] : fallback;
    }

    private static long readLong(long[] array, int index, long fallback) {
        return array != null && index >= 0 && index < array.length ? array[index] : fallback;
    }
}
