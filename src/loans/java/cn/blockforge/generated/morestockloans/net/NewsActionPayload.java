package cn.blockforge.generated.morestockloans.net;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务器：打开报纸/手机新闻 App 时，先要一份最新稿子。
 *
 * <p>两个动作：要一份报纸快照；或者在「行情版」里要一份最新报价。
 * 下单不在这里——买卖直接复用主模组的交易包，走它原来那套扣钱/手续费/分红逻辑。
 */
public record NewsActionPayload(int action) implements CustomPacketPayload {
    /** 要一份最新报纸快照。 */
    public static final int ACTION_SYNC = 0;
    /** 要一份「行情版」报价（只在打开行情页时发）。 */
    public static final int ACTION_BOARD = 1;

    public static final Type<NewsActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MOD_ID, "news_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NewsActionPayload> STREAM_CODEC =
            StreamCodec.of(NewsActionPayload::encode, NewsActionPayload::decode);

    public static NewsActionPayload sync() {
        return new NewsActionPayload(ACTION_SYNC);
    }

    public static NewsActionPayload board() {
        return new NewsActionPayload(ACTION_BOARD);
    }

    private static void encode(RegistryFriendlyByteBuf buffer, NewsActionPayload payload) {
        buffer.writeVarInt(payload.action);
    }

    private static NewsActionPayload decode(RegistryFriendlyByteBuf buffer) {
        return new NewsActionPayload(buffer.readVarInt());
    }

    @Override
    public Type<NewsActionPayload> type() {
        return TYPE;
    }
}
