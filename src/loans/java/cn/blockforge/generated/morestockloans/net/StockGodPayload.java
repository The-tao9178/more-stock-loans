package cn.blockforge.generated.morestockloans.net;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务器：「股神」面板（测试模式）里做的每一个操作。
 *
 * <p>一个包够用：{@code action} 说做什么，{@code target} / {@code arg} / {@code value} 是参数
 * （比如公司 id、事件 id、行业、风格下标、刷新秒数、CEO 名字）。
 *
 * <p><b>权限在服务器上查</b>：每个操作进来都要过 {@code StockGodActions.canUse()}
 * ——测试模式开着、而且这个玩家是管理员（OP 2 级）或者单人存档房主。客户端改不了这个判断，
 * 就算有人自己发假包也会被拦下来。
 */
public record StockGodPayload(int action, String target, String arg, int value)
        implements CustomPacketPayload {
    /** 改事件刷新间隔（value = 秒）。 */
    public static final int ACTION_SET_INTERVAL = 1;
    /** 立刻演一条指定事件（target = 事件 id，arg = 公司 id 或空串）。 */
    public static final int ACTION_TRIGGER_EVENT = 2;
    /** 马上抽一轮新闻（等于把下一期提前）。 */
    public static final int ACTION_RANDOM = 3;
    /** 开一家新公司上市（target = 行业，value = 风格下标，-1 = 随机）。 */
    public static final int ACTION_IPO = 4;
    /** 让一家新公司按最后价退市（target = 公司 id）。 */
    public static final int ACTION_DELIST = 5;
    /** 让一家新公司清算离场（target = 公司 id）。 */
    public static final int ACTION_BANKRUPT = 6;
    /** 改隐藏实力值（target = 公司 id，value = 0~100）。 */
    public static final int ACTION_SET_STRENGTH = 7;
    /** 改 CEO（target = 公司 id，arg = 名字）。 */
    public static final int ACTION_SET_CEO = 8;
    /** 清空报纸库存。 */
    public static final int ACTION_CLEAR_NEWS = 9;
    /** 打开 / 关闭测试模式（value = 1 / 0）。 */
    public static final int ACTION_SET_TEST_MODE = 10;
    /** 打开 / 关闭自定义模式（value = 1 / 0）。 */
    public static final int ACTION_SET_CUSTOM_MODE = 11;
    /** 让一家已退市公司重新上市（target = 公司 id）。 */
    public static final int ACTION_RELIST = 12;
    /** 彻底删除一家已退市公司的全部数据（target = 公司 id）。 */
    public static final int ACTION_DELETE_COMPANY = 13;

    public static final Type<StockGodPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MOD_ID, "stock_god"));

    public static final StreamCodec<RegistryFriendlyByteBuf, StockGodPayload> STREAM_CODEC =
            StreamCodec.of(StockGodPayload::encode, StockGodPayload::decode);

    public static StockGodPayload simple(int action) {
        return new StockGodPayload(action, "", "", 0);
    }

    public static StockGodPayload of(int action, String target) {
        return new StockGodPayload(action, safe(target), "", 0);
    }

    public static StockGodPayload of(int action, String target, int value) {
        return new StockGodPayload(action, safe(target), "", value);
    }

    public static StockGodPayload event(String eventId, String companyId) {
        return new StockGodPayload(ACTION_TRIGGER_EVENT, safe(eventId), safe(companyId), 0);
    }

    public static StockGodPayload ceo(String companyId, String name) {
        return new StockGodPayload(ACTION_SET_CEO, safe(companyId), safe(name), 0);
    }

    private static String safe(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.length() > 48 ? raw.substring(0, 48) : raw;
    }

    private static void encode(RegistryFriendlyByteBuf buffer, StockGodPayload payload) {
        buffer.writeVarInt(payload.action);
        buffer.writeUtf(safe(payload.target), 48);
        buffer.writeUtf(safe(payload.arg), 48);
        buffer.writeVarInt(payload.value);
    }

    private static StockGodPayload decode(RegistryFriendlyByteBuf buffer) {
        return new StockGodPayload(buffer.readVarInt(), buffer.readUtf(48), buffer.readUtf(48),
                buffer.readVarInt());
    }

    @Override
    public Type<StockGodPayload> type() {
        return TYPE;
    }
}
