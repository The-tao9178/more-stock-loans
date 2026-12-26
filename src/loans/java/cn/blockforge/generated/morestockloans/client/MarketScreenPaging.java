package cn.blockforge.generated.morestockloans.client;

/**
 * 交易所主界面（Mixin 织进去的翻页功能）对外暴露的「滚轮翻页」入口。
 *
 * <p>主模组界面底座的 {@code mouseScrolled} 会先做坐标缩放再调父类，界面自己并没有重写它；
 * 如果只在 {@code MarketScreen} 上新增一个同名方法，父类里的 {@code super.mouseScrolled(...)}
 * 是静态绑定到 {@code Screen} 的，永远调不到。所以由 {@code UiPanelScreenScrollMixin} 在底座
 * 的鼠标滚轮入口拦一道，认出交易界面后调这里。
 */
public interface MarketScreenPaging {
    /** 滚轮翻一页；真的翻动了返回 true（调用方据此吞掉这次滚轮事件）。 */
    boolean moreStockLoans$scrollPage(double scrollY);

    /**
     * 筛选弹出面板打开时的点击入口（屏幕坐标由实现换算成设计坐标）。
     * 返回 true 表示这一下点击已经被面板吃掉，外层不要再处理。
     */
    boolean moreStockLoans$popupClick(double screenX, double screenY, int button);

    /** 筛选弹出面板打开时的滚轮入口：滚动列表，返回 true 表示吃掉这次滚轮。 */
    boolean moreStockLoans$popupScroll(double screenX, double screenY, double scrollY);
}
