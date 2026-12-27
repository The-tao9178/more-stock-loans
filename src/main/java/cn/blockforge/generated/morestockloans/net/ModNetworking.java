package cn.blockforge.generated.morestockloans.net;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/**
 * 1.20.1 Forge 的网络层：一个频道注册全部 7 个包（贷款/报纸/行情版/股神面板）。
 *
 * <p>和主模组 {@code MarketNetworking} 同一套做法：{@code SimpleChannel} + 静态收发。
 * 协议版本号仍跟着「包里的字段」走，主/客端不一致时 Forge 会在握手阶段直接判不兼容。
 */
public final class ModNetworking {
    private static final String PROTOCOL = "12";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MoreStockLoans.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private ModNetworking() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, LoanActionPayload.class,
                LoanActionPayload::encode, LoanActionPayload::decode, (payload, context) -> {
                    NetworkEvent.Context ctx = context.get();
                    ctx.enqueueWork(() -> LoanNetworking.handleAction(payload, ctx.getSender()));
                    ctx.setPacketHandled(true);
                });
        CHANNEL.registerMessage(1, LoanSnapshotPayload.class,
                LoanSnapshotPayload::encode, LoanSnapshotPayload::decode, (payload, context) -> {
                    NetworkEvent.Context ctx = context.get();
                    ctx.enqueueWork(() -> LoanNetworking.handleSnapshot(payload));
                    ctx.setPacketHandled(true);
                });
        CHANNEL.registerMessage(2, NewsActionPayload.class,
                NewsActionPayload::encode, NewsActionPayload::decode, (payload, context) -> {
                    NetworkEvent.Context ctx = context.get();
                    ctx.enqueueWork(() -> NewsNetworking.handleAction(payload, ctx.getSender()));
                    ctx.setPacketHandled(true);
                });
        CHANNEL.registerMessage(3, NewsSnapshotPayload.class,
                NewsSnapshotPayload::encode, NewsSnapshotPayload::decode, (payload, context) -> {
                    NetworkEvent.Context ctx = context.get();
                    ctx.enqueueWork(() -> NewsNetworking.handleSnapshot(payload));
                    ctx.setPacketHandled(true);
                });
        CHANNEL.registerMessage(4, BoardPayload.class,
                BoardPayload::encode, BoardPayload::decode, (payload, context) -> {
                    NetworkEvent.Context ctx = context.get();
                    ctx.enqueueWork(() -> NewsNetworking.handleBoard(payload));
                    ctx.setPacketHandled(true);
                });
        CHANNEL.registerMessage(5, StockGodPayload.class,
                StockGodPayload::encode, StockGodPayload::decode, (payload, context) -> {
                    NetworkEvent.Context ctx = context.get();
                    ctx.enqueueWork(() -> NewsNetworking.handleGod(payload, ctx.getSender()));
                    ctx.setPacketHandled(true);
                });
    }

    public static void sendToServer(Object payload) {
        CHANNEL.sendToServer(payload);
    }

    public static void sendToPlayer(ServerPlayer player, Object payload) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), payload);
    }
}
