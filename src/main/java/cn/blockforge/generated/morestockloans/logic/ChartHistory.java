package cn.blockforge.generated.morestockloans.logic;

/**
 * 涨跌图历史数据的「自动削旧」。
 *
 * <p>主模组每只股票在存档里最多留 120 个价格点，每次行情波动、每笔成交都会记一个点。
 * 这和「局部放大」是配套的：图只关心最近一段，更早的点除了占内存、占存档以外没有用，
 * 所以这里在服务端把队列削到 {@link #CAP} 个。
 *
 * <p><b>只削队列，不动发出去的数据长度。</b>这里踩过一次坑，记下来免得以后再犯：
 * 主模组的 {@code MarketManager.snapshot} 是按「每只股票固定 {@code HISTORY_LENGTH}(120) 个点」
 * 拼成一整条一维数组的：
 * <pre>
 * float[] history = new float[size * 120];
 * System.arraycopy(samples, 0, history, i * 120, 120);
 * </pre>
 * 之前这里把 {@code historyArray()} 的返回值也裁成 80 个，结果那一行 {@code arraycopy}
 * 要从只有 80 个元素的数组里拷 120 个，进世界、刷新盘面时直接
 * {@code ArrayIndexOutOfBoundsException}，玩家被踢出去。
 *
 * <p>现在的做法：队列只有 {@link #CAP} 个真实点，但主模组的 {@code historyArray()} 本来就会
 * 用「最早的价格」把前面补齐成 120 个（不足时是一段平线，和开局时的表现一样），
 * 所以发出去的数组长度始终是 120，所有按定长切分的代码（快照、客户端 {@code samplesPerStock}、
 * {@code /stock chart}）都不用改，也不会错位。省下来的存档体积和内存照样有。
 */
public final class ChartHistory {
    /** 每只股票在存档和内存里实际保留多少个价格点（原来 120，削掉三分之一）。 */
    public static final int CAP = 80;

    private ChartHistory() {
    }

    /** 记完一个点以后调用：只留最近 {@link #CAP} 个。返回有没有删东西。 */
    public static boolean trim(java.util.Deque<Double> deque) {
        if (deque == null) {
            return false;
        }
        boolean removed = false;
        while (deque.size() > CAP) {
            deque.removeFirst();
            removed = true;
        }
        return removed;
    }
}
