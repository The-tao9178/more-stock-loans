package cn.blockforge.generated.morestockloans.logic;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * 把「借贷申请」发进 MCphone 的聊天软件里（软联动，没装 MCphone 就静静跳过）。
 *
 * <p>MCphone 给的公开接口是 {@code com.november.mcphone.api.chat.PhoneChat#sendText}。
 * 这里<b>故意用反射</b>调它，而不是直接 import：
 * <ul>
 *   <li>我们的 jar 里不带 MCphone 的类（compileOnly），没装 MCphone 的玩家装了我们也照样能进游戏；</li>
 *   <li>直接 import 的话，类加载器在解析我们这个类时就要找 PhoneChat，找不到就是一个
 *       {@code NoClassDefFoundError}——那种问题最难查，也最容易把玩家挡在游戏外面。</li>
 *   <li>反射找不到方法（MCphone 改了接口）时只是这条消息发不出去，聊天框里的提醒照旧，
 *       不会让成交流程崩掉。</li>
 * </ul>
 *
 * <p>只碰 {@code api} 层：不反射任何内部实现，和主模组的联动规矩一致。
 */
public final class PhoneChatBridge {
    /** MCphone 的 modid，只用来判断装没装，不加载它的任何类。 */
    private static final String MCPHONE_MODID = "mcphone";
    /** 公开接口类。 */
    private static final String CHAT_CLASS = "com.november.mcphone.api.chat.PhoneChat";

    private static boolean resolved;
    private static boolean available;
    private static Method sendText;

    private PhoneChatBridge() {
    }

    /**
     * 给某个玩家发一条手机聊天消息。
     *
     * @return true 表示确实投递出去了（对方在线收到，或者存成离线消息）
     */
    public static boolean send(ServerPlayer from, UUID to, String text) {
        if (from == null || to == null || text == null || text.isEmpty()) {
            return false;
        }
        try {
            if (!resolved) {
                resolve();
            }
            if (!available) {
                return false;
            }
            Object result = sendText.invoke(null, from, to, shorten(text));
            if (result == null) {
                return false;
            }
            String name = result.toString();
            // SendResult.DELIVERED / STORED_OFFLINE 都算发到了
            return "DELIVERED".equals(name) || "STORED_OFFLINE".equals(name);
        } catch (Throwable throwable) {
            // 反射失败（没装、版本对不上、对方没手机）都不是错误：聊天框里还会有普通提醒
            available = false;
            resolved = true;
            MoreStockLoans.LOGGER.debug("[更多炒股] MCphone 聊天消息发送跳过：{}", throwable.toString());
            return false;
        }
    }

    /** 太长的消息截短（手机聊天有长度上限，超了整条会被拒收）。 */
    private static String shorten(String text) {
        if (text.length() <= 240) {
            return text;
        }
        int cut = 240;
        // 别把 emoji 这类两个 char 的字符劈成一半
        if (Character.isHighSurrogate(text.charAt(cut - 1))) {
            cut--;
        }
        return text.substring(0, cut);
    }

    private static void resolve() {
        resolved = true;
        available = false;
        if (!ModList.get().isLoaded(MCPHONE_MODID)) {
            return;
        }
        try {
            Class<?> chat = Class.forName(CHAT_CLASS);
            Method method = chat.getMethod("sendText", ServerPlayer.class, UUID.class, String.class);
            sendText = method;
            available = true;
        } catch (Throwable throwable) {
            MoreStockLoans.LOGGER.debug("[更多炒股] 没找到 MCphone 的聊天接口：{}", throwable.toString());
        }
    }
}
