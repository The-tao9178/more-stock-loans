package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.sharedstockexchange.client.UiTheme;

/**
 * 报纸 / 手机新闻 / 聊天公告里「涨、跌」两种颜色的唯一来源。
 *
 * <p>原炒股模组的设置页里可以改「上涨色 / 下跌色」（存在 {@code UiColors} 里，
 * 再折进 {@link UiTheme#palette()} 的 up / down 两个角色）。这里不再各写一份写死的绿红，
 * 而是统一从配色表取：玩家在设置里换了颜色，报纸、配图 K 线、手机新闻和聊天公告
 * 下一帧就跟着变，不需要轮询配置文件，也不是「每帧去检测玩家改没改」——
 * 就是同一份配色表被几处共用，改一次全部生效。
 */
public final class NewsColors {
    private NewsColors() {
    }

    /** 当前「上涨」颜色（ARGB，已含主题与玩家自定义）。 */
    public static int up() {
        return UiTheme.palette().up();
    }

    /** 当前「下跌」颜色（ARGB，已含主题与玩家自定义）。 */
    public static int down() {
        return UiTheme.palette().down();
    }

    /** 按涨跌取色：{@code bull} 为 true 用上涨色，否则下跌色。 */
    public static int of(boolean bull) {
        UiTheme.Palette palette = UiTheme.palette();
        return bull ? palette.up() : palette.down();
    }
}
