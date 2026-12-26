package cn.blockforge.generated.morestockloans.client;

/**
 * 涨跌图的「局部放大」算法。
 *
 * <p>要解决的现象：一只股票从 100 涨到 5000 以后，图还是按「整段最高/最低」拉满高度，
 * 最近几天的 5000 → 5100 就只有一两个像素，根本看不出是在涨还是在跌。
 * 现实里的行情软件也是这么处理的：最近一段占满屏幕，更早的部分压缩到边上当背景。
 *
 * <p>这里做两件事，都是纯计算，不依赖 Minecraft，可以单独核对：
 * <ol>
 *   <li><b>{@link #focus}：只取最近一段重新算「图的范围」。</b>
 *       最近 {@link #FOCUS_RATIO} 的点（至少 {@link #MIN_FOCUS_POINTS} 个）决定上下边界，
 *       于是最近的波动铺满整张图。为了不把噪声放大成过山车，新范围至少保留全段的
 *       {@link #MIN_FOCUS_SPAN_RATIO}，横盘时不会变成一条锯齿。</li>
 *   <li><b>{@link #projectY}：把超出去的老价格压到边上。</b>
 *       中间 60% 的区域线性（甚至略微拉伸），越靠边压得越狠，用的是 tanh 曲线。
 *       这样早年的低价不会把整张图拉长，而是被压成贴着底边的一条趋势带——
 *       既能看到「以前便宜、现在贵」，又不会占掉最近的细节。</li>
 * </ol>
 */
public final class ChartZoom {
    /** 放大区占整段点数的比例：最近 40% 的点决定图的上下范围。 */
    public static final double FOCUS_RATIO = 0.40D;
    /** 放大区最少要看几个点（点太少就退回原来的整段范围）。 */
    public static final int MIN_FOCUS_POINTS = 12;
    /** 放大后的范围至少保留全段幅度的多少：防止横盘时被放大成锯齿。 */
    public static final double MIN_FOCUS_SPAN_RATIO = 0.25D;
    /** 上下各留一点空，折线不会贴着边框。 */
    public static final double PADDING = 0.06D;
    /** tanh 压缩强度：越大中间越拉伸、边缘压得越狠。 */
    public static final double SQUASH = 2.6D;
    /** 分母只算一次：投影每帧要调用几百次，别每次都重算 Math.tanh。 */
    private static final double TANH_HALF = Math.tanh(0.5D * SQUASH);

    private ChartZoom() {
    }

    /**
     * 用「最近一段」代替整段来算图的上下边界。
     *
     * @param values   整条走势
     * @param start    这一段从哪里开始
     * @param end      到哪里结束（不含）
     * @param fallback 原来按整段算出来的 {最低, 最高}；点太少时原样返回
     * @return 新的 {最低, 最高}，调用方（bounds）直接当范围用
     */
    public static float[] focus(float[] values, int start, int end, float[] fallback) {
        if (values == null || fallback == null || fallback.length < 2) {
            return fallback;
        }
        // 数组下标先夹到合法范围：调用方传进来的 end 万一越界（比如主模组以后换了快照长度），
        // 这里也只当「没有足够的点」，原样退回，绝不让图表把游戏崩掉
        int safeStart = Math.max(0, Math.min(start, values.length));
        int safeEnd = Math.max(safeStart, Math.min(end, values.length));
        if (safeEnd - safeStart < MIN_FOCUS_POINTS * 2) {
            return fallback;
        }
        int total = safeEnd - safeStart;
        int focus = Math.max(MIN_FOCUS_POINTS, (int) Math.round((double) total * FOCUS_RATIO));
        if (focus >= total) {
            return fallback;
        }
        int from = safeEnd - focus;
        float low = Float.MAX_VALUE;
        float high = -Float.MAX_VALUE;
        for (int i = from; i < safeEnd; i++) {
            float value = values[i];
            if (value < low) {
                low = value;
            }
            if (value > high) {
                high = value;
            }
        }
        if (low == Float.MAX_VALUE) {
            return fallback;
        }
        double globalLow = fallback[0];
        double globalHigh = fallback[1];
        double globalSpan = globalHigh - globalLow;
        double span = high - low;
        if (!Double.isFinite(globalSpan) || !Double.isFinite(span)) {
            return fallback;
        }
        // 最近这段太窄（几乎横盘）时放大到全段幅度的 25%，别把噪声画成瀑布
        double minSpan = globalSpan * MIN_FOCUS_SPAN_RATIO;
        if (span < minSpan && minSpan > 1.0E-9D) {
            double center = (low + high) * 0.5D;
            low = (float) (center - minSpan * 0.5D);
            high = (float) (center + minSpan * 0.5D);
            span = minSpan;
        }
        if (span < 1.0E-9D) {
            return fallback;
        }
        double pad = span * PADDING;
        double resultLow = low - pad;
        double resultHigh = high + pad;
        // 不越出整段的真实范围：否则「最高价 / 最低价」那两行字会和图对不上
        if (globalSpan > 1.0E-9D) {
            resultLow = Math.max(resultLow, globalLow);
            resultHigh = Math.min(resultHigh, globalHigh);
        }
        if (resultHigh - resultLow < 1.0E-9D) {
            return fallback;
        }
        return new float[]{(float) resultLow, (float) resultHigh};
    }

    /**
     * 某个价格在框里的高度：中间用 tanh 曲线略微拉伸，越靠边压得越狠。
     * 和原来的纯线性换算相比，最新一段的上下起伏会被放大，早年的极端值被压到边缘。
     */
    public static int projectY(double value, double min, double max, int y, int height) {
        if (height <= 1) {
            return y;
        }
        double span = max - min;
        if (span < 1.0E-6D) {
            return y + height / 2;
        }
        double ratio = (value - min) / span;
        double squashed = 0.5D + 0.5D * Math.tanh((ratio - 0.5D) * SQUASH) / TANH_HALF;
        if (!(squashed >= 0.0D)) {
            squashed = 0.0D;
        } else if (squashed > 1.0D) {
            squashed = 1.0D;
        }
        int py = y + height - 1 - (int) Math.round(squashed * (double) (height - 1));
        return Math.max(y, Math.min(y + height - 1, py));
    }

    /**
     * 放大区从图的第几列开始（按像素算），用来在图里画一条分界虚线。
     * 返回 -1 表示这张图太窄或点太少，不用画。
     */
    public static int focusColumn(int x, int width, int start, int end) {
        if (width < 140 || end <= start) {
            return -1;
        }
        int total = end - start;
        if (total < MIN_FOCUS_POINTS * 2) {
            return -1;
        }
        int focus = Math.max(MIN_FOCUS_POINTS, (int) Math.round((double) total * FOCUS_RATIO));
        if (focus >= total) {
            return -1;
        }
        double ratio = (double) (total - focus) / (double) (total - 1);
        return x + (int) Math.round(ratio * (double) (width - 1));
    }
}
