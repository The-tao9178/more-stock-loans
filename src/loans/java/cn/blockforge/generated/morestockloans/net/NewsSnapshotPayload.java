package cn.blockforge.generated.morestockloans.net;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务器 -> 客户端：一份「股市热点」快照。
 *
 * <p>内容包括：游戏日、期号、全部公司的档案（人事 + 挂牌资料 + 还在不在交易）、最近的新闻库存。
 * 新闻正文本身不传字符串，只传事件 id，客户端用语言文件翻译——包小，换语言也能跟着变。
 * 公司名字不一样：新公司的名字是服务器随机生成的，所以只能传字符串；八家老公司仍然走语言键。
 *
 * <p><b>顺序有讲究</b>：{@code companies} 的顺序就是服务器那边的挂牌顺序（八家老公司在前），
 * 客户端的行情版按这个顺序对主模组行情包里的下标——两边必须是同一套顺序。
 * 退市的公司排在最后（{@code listed = false}），这样老报纸里的名字还能显示，
 * 又不会挤乱还在交易的那几家。
 *
 * <p>所有字符串都有长度上限，条数也有上限，坏存档不会把客户端拖死。
 *
 * <p><b>隐藏评级怎么传</b>：只有房主打开了测试模式，{@code strengthOf} 才会是 0~100 的真实值，
 * 平时一律 -1，客户端因此也就画不出来、玩家也就看不到。
 *
 * <p>{@code customMode} 和 {@code eventIntervalSeconds} 是「股神」面板用的两个状态：
 * 自定义模式开没开、现在事件隔多少秒刷一次。都跟着快照走，客户端不用额外请数据。
 */
public record NewsSnapshotPayload(int day, int issue, boolean testMode, boolean customMode,
                                  int eventIntervalSeconds,
                                  List<CompanyView> companies, List<ItemView> items)
        implements CustomPacketPayload {
    /** 一次最多推多少条新闻：比服务器存档上限少一点，控制包大小。 */
    public static final int MAX_ITEMS = 40;
    /** 一次最多推多少家公司。 */
    public static final int MAX_COMPANIES = 48;
    private static final int MAX_STRING = 64;
    /** 评级没开放给客户端时，strength 统一用这个值。 */
    public static final int STRENGTH_HIDDEN = -1;

    /**
     * 一家公司的公开档案。ceo 为空串表示暂时空缺。
     * {@code name} 为空串表示名字在语言文件里（八家老公司）。
     * {@code strength} 为 {@link #STRENGTH_HIDDEN} 表示这家公司的隐藏评级不告诉客户端。
     */
    public record CompanyView(String stockId, String name, String symbol, String sectorId, boolean listed,
                              String ceo, String prevCeo, String team, long changedDay, long foundedDay,
                              double basePrice, long totalShares, String itemId, String founder,
                              int strength, int logoStyle, int ceoVacancySeconds) {
    }

    /**
     * 报纸上的一条新闻。percentBp 是「基点」（万分之一），0.06 → 600。
     * ceoBefore / ceoAfter 都为空串表示这条新闻没动人事。
     * {@code sectorId} 不为空且 {@code companyId} 为空 → 板块新闻。
     * {@code id} 是这条稿子的永久编号，玩家「删掉我自己那份」时按它记。
     */
    public record ItemView(long id, String companyId, String eventId, String sectorId, int percentBp, int day,
                           boolean marketWide, String chainFrom, String ceoBefore, String ceoAfter,
                           String actor) {
    }

    public static final Type<NewsSnapshotPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MOD_ID, "news_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NewsSnapshotPayload> STREAM_CODEC =
            StreamCodec.of(NewsSnapshotPayload::encode, NewsSnapshotPayload::decode);

    /** 某家公司的档案；没有就返回 null。 */
    public CompanyView companyOf(String stockId) {
        for (CompanyView view : this.companies) {
            if (view.stockId().equals(stockId)) {
                return view;
            }
        }
        return null;
    }

    /** 这只股票最近一条新闻在列表里的下标；没有就返回 -1。 */
    public int latestIndexOf(String stockId) {
        for (int i = 0; i < this.items.size(); i++) {
            ItemView item = this.items.get(i);
            if (!item.marketWide() && item.companyId().equals(stockId)) {
                return i;
            }
        }
        return -1;
    }

    /** 还在交易的公司（按挂牌顺序，和行情包下标一一对应）。 */
    public List<CompanyView> listedCompanies() {
        List<CompanyView> out = new ArrayList<>();
        for (CompanyView view : this.companies) {
            if (view.listed()) {
                out.add(view);
            }
        }
        return out;
    }

    private static void encode(RegistryFriendlyByteBuf buffer, NewsSnapshotPayload payload) {
        buffer.writeVarInt(payload.day);
        buffer.writeVarInt(payload.issue);
        buffer.writeBoolean(payload.testMode);
        buffer.writeBoolean(payload.customMode);
        buffer.writeVarInt(payload.eventIntervalSeconds);
        int companyCount = Math.min(payload.companies.size(), MAX_COMPANIES);
        buffer.writeVarInt(companyCount);
        for (int i = 0; i < companyCount; i++) {
            CompanyView company = payload.companies.get(i);
            buffer.writeUtf(safe(company.stockId()), MAX_STRING);
            buffer.writeUtf(safe(company.name()), MAX_STRING);
            buffer.writeUtf(safe(company.symbol()), MAX_STRING);
            buffer.writeUtf(safe(company.sectorId()), MAX_STRING);
            buffer.writeBoolean(company.listed());
            buffer.writeUtf(safe(company.ceo()), MAX_STRING);
            buffer.writeUtf(safe(company.prevCeo()), MAX_STRING);
            buffer.writeUtf(safe(company.team()), MAX_STRING);
            buffer.writeLong(company.changedDay());
            buffer.writeLong(company.foundedDay());
            buffer.writeDouble(company.basePrice());
            buffer.writeLong(company.totalShares());
            buffer.writeUtf(safe(company.itemId()), MAX_STRING);
            buffer.writeUtf(safe(company.founder()), MAX_STRING);
            buffer.writeVarInt(company.strength());
            buffer.writeVarInt(company.logoStyle());
            buffer.writeVarInt(Math.max(0, company.ceoVacancySeconds()));
        }
        int itemCount = Math.min(payload.items.size(), MAX_ITEMS);
        buffer.writeVarInt(itemCount);
        for (int i = 0; i < itemCount; i++) {
            ItemView item = payload.items.get(i);
            buffer.writeLong(item.id());
            buffer.writeUtf(safe(item.companyId()), MAX_STRING);
            buffer.writeUtf(safe(item.eventId()), MAX_STRING);
            buffer.writeUtf(safe(item.sectorId()), MAX_STRING);
            buffer.writeVarInt(item.percentBp());
            buffer.writeVarInt(item.day());
            buffer.writeBoolean(item.marketWide());
            buffer.writeUtf(safe(item.chainFrom()), MAX_STRING);
            buffer.writeUtf(safe(item.ceoBefore()), MAX_STRING);
            buffer.writeUtf(safe(item.ceoAfter()), MAX_STRING);
            buffer.writeUtf(safe(item.actor()), MAX_STRING);
        }
    }

    private static NewsSnapshotPayload decode(RegistryFriendlyByteBuf buffer) {
        int day = buffer.readVarInt();
        int issue = buffer.readVarInt();
        boolean testMode = buffer.readBoolean();
        boolean customMode = buffer.readBoolean();
        int eventIntervalSeconds = Math.max(1, Math.min(3600, buffer.readVarInt()));
        // 数量也夹一下：万一收到畸形包，宁可少读几条，也不要按一个天文数字去 new 一个巨大的 List
        int companyCount = Math.min(Math.max(0, buffer.readVarInt()), MAX_COMPANIES);
        List<CompanyView> companies = new ArrayList<>();
        for (int i = 0; i < companyCount; i++) {
            companies.add(new CompanyView(
                    buffer.readUtf(MAX_STRING), buffer.readUtf(MAX_STRING), buffer.readUtf(MAX_STRING),
                    buffer.readUtf(MAX_STRING), buffer.readBoolean(),
                    buffer.readUtf(MAX_STRING), buffer.readUtf(MAX_STRING), buffer.readUtf(MAX_STRING),
                    buffer.readLong(), buffer.readLong(), buffer.readDouble(), buffer.readLong(),
                    buffer.readUtf(MAX_STRING), buffer.readUtf(MAX_STRING), buffer.readVarInt(),
                    buffer.readVarInt(), Math.max(0, buffer.readVarInt())));
        }
        int itemCount = Math.min(Math.max(0, buffer.readVarInt()), MAX_ITEMS);
        List<ItemView> items = new ArrayList<>();
        for (int i = 0; i < itemCount; i++) {
            items.add(new ItemView(buffer.readLong(), buffer.readUtf(MAX_STRING), buffer.readUtf(MAX_STRING),
                    buffer.readUtf(MAX_STRING), buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(),
                    buffer.readUtf(MAX_STRING), buffer.readUtf(MAX_STRING), buffer.readUtf(MAX_STRING),
                    buffer.readUtf(MAX_STRING)));
        }
        return new NewsSnapshotPayload(day, issue, testMode, customMode, eventIntervalSeconds,
                companies, items);
    }

    private static String safe(String raw) {
        if (raw == null) {
            return "";
        }
        // writeUtf 超过上限会直接抛异常：存档里的坏字符串先在这里截断，
        // 宁可少显示最后几个字，也不能让一次推送把玩家踢下线
        return raw.length() > MAX_STRING ? raw.substring(0, MAX_STRING) : raw;
    }

    @Override
    public Type<NewsSnapshotPayload> type() {
        return TYPE;
    }
}
