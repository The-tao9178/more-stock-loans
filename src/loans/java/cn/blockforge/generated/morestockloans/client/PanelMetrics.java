package cn.blockforge.generated.morestockloans.client;

/**
 * 主模组界面底座的「设计尺寸」。
 *
 * <p>主模组的界面控件都按一个固定设计尺寸摆坐标（比如交易所主界面宽 424、高 302），
 * 绘制时整块等比缩放。附属模组想往这些界面上加自己的按钮，就得知道这一次用的是哪套尺寸，
 * 否则按钮会跑到面板外面去。
 *
 * <p>由 {@code UiPanelScreenMetricsMixin} 在运行时织进主模组的界面底座；
 * 没织上时强转会失败，调用方自己兜住（最差就是没有那个入口，原有功能不受影响）。
 */
public interface PanelMetrics {
    /** 这一次界面用的设计宽度（面板坐标）。 */
    int moreStockLoans$designWidth();

    /** 这一次界面用的设计高度（面板坐标）。 */
    int moreStockLoans$designHeight();

    /**
     * 用新的设计宽高重新算一遍缩放和居中偏移（交易界面紧凑排版放大后要重算）。
     * 和主模组 {@code applyDesignSize} 是同一套算法。
     */
    void moreStockLoans$applyDesignSize(int width, int height);
}
