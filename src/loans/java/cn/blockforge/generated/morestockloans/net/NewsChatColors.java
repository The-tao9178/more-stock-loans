package cn.blockforge.generated.morestockloans.net;

import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/**
 * 聊天公告里「涨跌百分比」的颜色占位。
 *
 * <p>服务器不知道每个玩家在设置里把上涨色 / 下跌色改成了什么（那是客户端本机的设置），
 * 所以不能直接带着固定绿红发出去。这里改用两个「占位颜色」：
 * 服务器发公告时给涨跌数字挂上占位色，客户端收到聊天消息时（见
 * {@code NewsClientEvents} 的聊天事件）把占位色换成玩家自己的上涨 / 下跌色。
 *
 * <p>这样换颜色是「从代码上同步」的：改设置 → 配色表失效重算 → 下一条公告直接用新颜色，
 * 不是客户端每帧去比对不对得上。两个占位值故意选人类不会挑的怪色，
 * 就算真有玩家选到同色，也只是那条公告跟他自己选的颜色一致，不会有副作用。
 */
public final class NewsChatColors {
    /** 「上涨」占位色（RGB）。 */
    public static final int UP_PLACEHOLDER = 0x01F2E3;
    /** 「下跌」占位色（RGB）。 */
    public static final int DOWN_PLACEHOLDER = 0xF2E301;

    private NewsChatColors() {
    }

    /** 给涨跌数字挂上占位色的样式。 */
    public static Style styleFor(boolean bull) {
        return Style.EMPTY.withColor(TextColor.fromRgb(bull ? UP_PLACEHOLDER : DOWN_PLACEHOLDER));
    }
}
