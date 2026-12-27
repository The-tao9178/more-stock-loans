package cn.blockforge.generated.morestockloans.net;

import net.minecraft.network.FriendlyByteBuf;


/**
 * 客户端 -> 服务器：打开报纸/手机新闻 App 时，先要一份最新稿子。
 *
 * <p>两个动作：要一份报纸快照；或者在「行情版」里要一份最新报价。
 * 下单不在这里——买卖直接复用主模组的交易包，走它原来那套扣钱/手续费/分红逻辑。
 */
public record NewsActionPayload(int action) {
    /** 要一份最新报纸快照。 */
    public static final int ACTION_SYNC = 0;
    /** 要一份「行情版」报价（只在打开行情页时发）。 */
    public static final int ACTION_BOARD = 1;

    public static NewsActionPayload sync() {
        return new NewsActionPayload(ACTION_SYNC);
    }

    public static NewsActionPayload board() {
        return new NewsActionPayload(ACTION_BOARD);
    }

    public static void encode(NewsActionPayload payload, FriendlyByteBuf buffer) {
        buffer.writeVarInt(payload.action);
    }

    public static NewsActionPayload decode(FriendlyByteBuf buffer) {
        return new NewsActionPayload(buffer.readVarInt());
    }
}
