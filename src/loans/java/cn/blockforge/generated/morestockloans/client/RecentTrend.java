package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.net.BoardPayload;
import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import cn.blockforge.generated.sharedstockexchange.net.MarketSnapshotPayload;

import java.util.List;

/**
 * 「近期涨跌」：筛选里「近期涨 / 近期跌」用到的那个数字。
 *
 * <p>取最近一小段走势（整段走势最后四分之一）算涨跌幅，比「相对发行价涨了多少」更贴近玩家
 * 眼里的「最近在涨 / 最近在跌」。数据来源按优先级：
 * <ol>
 *   <li>最近一份<b>完整</b>行情快照（{@link MarketSnapshotProjection#lastFull()}）——交易界面、
 *       手机炒股页开着的时候就有；</li>
 *   <li>没有快照时退回行情版报价：现价相对参考价的涨跌（{@link BoardPayload.Row}）。</li>
 * </ol>
 *
 * <p>拿不到数据的股票返回 0（当成「平」），筛选时不会被算进涨或跌里。
 * 所有查询都是纯内存读，不分配集合，可以在一帧里调几十次。
 */
public final class RecentTrend {
    /** 只看走势最后这一段：整段的四分之一。 */
    private static final int WINDOW_DIVISOR = 4;

    private RecentTrend() {
    }

    /** 这只股票最近这一小段的涨跌幅（0.06 = 涨 6%）；拿不到数据返回 0。 */
    public static double recent(String stockId) {
        if (stockId == null || stockId.isEmpty()) {
            return 0.0D;
        }
        double fromSnapshot = fromSnapshot(stockId);
        if (!Double.isNaN(fromSnapshot)) {
            return fromSnapshot;
        }
        BoardPayload.Row row = BoardClientState.row(stockId);
        if (row != null && row.reference() > 0.0D && row.price() > 0.0D) {
            return row.price() / row.reference() - 1.0D;
        }
        return 0.0D;
    }

    /** 从完整快照里算；没这份数据返回 NaN（好让调用方区分「真的是 0」和「没数据」）。 */
    private static double fromSnapshot(String stockId) {
        MarketSnapshotPayload full = MarketSnapshotProjection.lastFull();
        if (full == null) {
            return Double.NaN;
        }
        int index = globalIndex(stockId);
        if (index < 0) {
            return Double.NaN;
        }
        int per = full.samplesPerStock();
        if (per <= 1) {
            return Double.NaN;
        }
        int base = index * per;
        if (base < 0 || base + per > full.history().length) {
            return Double.NaN;
        }
        int window = Math.max(1, per / WINDOW_DIVISOR);
        float last = full.history()[base + per - 1];
        float earlier = full.history()[base + per - 1 - window];
        if (!(earlier > 0.0F) || !(last > 0.0F)) {
            return Double.NaN;
        }
        return (double) last / (double) earlier - 1.0D;
    }

    /** 股票 id 在完整名单（不是当前翻页 / 筛选后的窗口）里的下标；没有返回 -1。 */
    private static int globalIndex(String stockId) {
        List<StockDefinition> full = cn.blockforge.generated.morestockloans.market.StockRoster.currentDefinitions();
        for (int i = 0; i < full.size(); i++) {
            StockDefinition definition = full.get(i);
            if (definition != null && stockId.equals(definition.id())) {
                return i;
            }
        }
        return -1;
    }
}
