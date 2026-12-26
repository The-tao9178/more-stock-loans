package cn.blockforge.generated.morestockloans.net;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务器 -> 客户端：报纸「行情版」用的报价表。
 *
 * <p>主模组自带的行情包只装它写死的那八只股票，新公司塞不进去（数量一变，主模组的界面就画不下）。
 * 所以新公司单独走这一条包，只在玩家打开「行情版」时按需拉取，不打开就一个字节都不发。
 *
 * <p>每行给的是：现价、锚定价（八家老公司是等价交换锚定价，新公司是发行价）、
 * 你手上有多少股、平均成本、行业。客户端拿这些就能算出市值、盈亏和涨跌幅。
 */
public record BoardPayload(int day, long balance, List<Row> rows) implements CustomPacketPayload {
    /** 最多多少个报价：市场容量上限 20 家，留一点余量。 */
    public static final int MAX_ROWS = 24;

    /**
     * 一只在交易中的股票。
     *
     * @param held    玩家持仓股数
     * @param avgCost 玩家平均成本（没持仓就是 0）
     */
    public record Row(String stockId, double price, double reference, long held, double avgCost,
                      String sectorId) {
    }

    public static final Type<BoardPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MOD_ID, "board"));

    public static final StreamCodec<RegistryFriendlyByteBuf, BoardPayload> STREAM_CODEC =
            StreamCodec.of(BoardPayload::encode, BoardPayload::decode);

    private static void encode(RegistryFriendlyByteBuf buffer, BoardPayload payload) {
        buffer.writeVarInt(payload.day);
        buffer.writeLong(payload.balance);
        int count = Math.min(payload.rows.size(), MAX_ROWS);
        buffer.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            Row row = payload.rows.get(i);
            buffer.writeUtf(row.stockId(), 64);
            buffer.writeDouble(row.price());
            buffer.writeDouble(row.reference());
            buffer.writeLong(row.held());
            buffer.writeDouble(row.avgCost());
            buffer.writeUtf(row.sectorId(), 64);
        }
    }

    private static BoardPayload decode(RegistryFriendlyByteBuf buffer) {
        int day = buffer.readVarInt();
        long balance = buffer.readLong();
        int count = Math.min(Math.max(0, buffer.readVarInt()), MAX_ROWS);
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            rows.add(new Row(buffer.readUtf(64), buffer.readDouble(), buffer.readDouble(),
                    buffer.readLong(), buffer.readDouble(), buffer.readUtf(64)));
        }
        return new BoardPayload(day, balance, rows);
    }

    /** 某只股票的报价；没有返回 null。 */
    public Row rowOf(String stockId) {
        for (Row row : this.rows) {
            if (row.stockId().equals(stockId)) {
                return row;
            }
        }
        return null;
    }

    @Override
    public Type<BoardPayload> type() {
        return TYPE;
    }
}
