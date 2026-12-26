package cn.blockforge.generated.morestockloans.net;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

/**
 * 服务器 -> 客户端：贷款界面要用的全部数据（只读快照）。
 *
 * <p>客户端不允许自己算欠款：欠款数字以服务器算出来的为准，
 * 余额显示、合同列表、挂单列表、收账列表都从这份快照里取。
 */
public record LoanSnapshotPayload(
        long cash,
        long debt,
        long banDaysLeft,
        long pendingPayout,
        boolean canManage,
        boolean mortgageEnabled,
        long mortgageLimit,
        double positionValue,
        int creditScore,
        int creditFactorPercent,
        long arrearsTotal,
        List<ArrearView> arrears,
        List<BankView> banks,
        List<ContractView> contracts,
        List<OfferView> offers,
        List<LenderView> lending,
        List<AdminView> admin,
        /** 这个存档「同时营业的银行上限」（1~10，房主可在「银行规则」页改）。 */
        int bankLimit,
        /**
         * 这个存档的强平线百分比（5~50，默认 10）：权益跌破「持仓变现价值 × 它」就强制平仓。
         * 客户端收到就同步给 {@code LiquidationLine}，主模组的股票详情页显示的就是这条线。
         */
        int liquidationPercent) implements CustomPacketPayload {

    /**
     * 一家银行在界面上要显示的东西。
     * 这些是「现在生效」的值：房主/管理员改过规则后，推下来的就是改完之后的数。
     */
    public record BankView(String id, String nameKey, double ratePerDay, int termDays, long minAmount,
                           long maxAmount, int active, int maxActive, int mode,
                           double lateRatePerDay, int graceDays) {
    }

    /** 「平仓后仍欠哪家银行」的一行：银行名 + 金额（真正的钱记在余额负数上，这里只是归属）。 */
    public record ArrearView(String bankName, long amount) {
    }

    /** 我作为借款方的一份合同。 */
    public record ContractView(String id, String lenderName, long principal, long remaining, long interest,
                               double ratePerDay, int status, long daysToDue, int overdueDays, int mode) {
    }

    /**
     * 玩家市场里的一张挂单（放贷单或借款需求）。
     *
     * <ul>
     *   <li>{@code lending}：true = 放贷方挂的（我能接来借）；false = 借款需求（我能出借）；</li>
     *   <li>{@code mine}：是不是我自己挂的（只能撤回）；</li>
     *   <li>{@code targeted} / {@code incoming}：定向单，以及是不是点名发给我的；</li>
     *   <li>{@code termDays} 为 0 表示期限面议，成交时用输入框里的天数。</li>
     * </ul>
     */
    public record OfferView(String id, String ownerName, long principal, double ratePerDay, int termDays,
                            boolean lending, boolean mine, boolean targeted, boolean incoming,
                            long daysLeft, String targetName) {
    }

    /** 我作为放贷方的一份合同（收账列表用）。 */
    public record LenderView(String id, String borrowerName, long principal, long remaining, long interest,
                             double ratePerDay, int status, long daysToDue, int overdueDays, long paid) {
    }

    /**
     * 「管理」页签用的一行：服务器上任意一份没结清的合同（管理员/房主才收得到这个列表）。
     * lenderName 是原始字符串：银行合同存的是语言键，客户端用 LoanNames 翻译。
     */
    public record AdminView(String id, String borrowerName, String lenderName, long principal,
                            long remaining, int status, long daysToDue, int overdueDays) {
    }

    public static final Type<LoanSnapshotPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MOD_ID, "loan_snapshot"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LoanSnapshotPayload> STREAM_CODEC = StreamCodec.of(
            LoanSnapshotPayload::encode,
            LoanSnapshotPayload::decode
    );

    private static void encode(RegistryFriendlyByteBuf buffer, LoanSnapshotPayload payload) {
        buffer.writeLong(payload.cash);
        buffer.writeLong(payload.debt);
        buffer.writeLong(payload.banDaysLeft);
        buffer.writeLong(payload.pendingPayout);
        buffer.writeBoolean(payload.canManage);
        buffer.writeBoolean(payload.mortgageEnabled);
        buffer.writeLong(payload.mortgageLimit);
        buffer.writeDouble(payload.positionValue);
        buffer.writeVarInt(payload.creditScore);
        buffer.writeVarInt(payload.creditFactorPercent);
        buffer.writeLong(payload.arrearsTotal);
        buffer.writeVarInt(payload.arrears.size());
        for (ArrearView arrear : payload.arrears) {
            buffer.writeUtf(arrear.bankName, 128);
            buffer.writeLong(arrear.amount);
        }
        buffer.writeVarInt(payload.banks.size());
        for (BankView bank : payload.banks) {
            buffer.writeUtf(bank.id, 64);
            buffer.writeUtf(bank.nameKey, 128);
            buffer.writeDouble(bank.ratePerDay);
            buffer.writeVarInt(bank.termDays);
            buffer.writeLong(bank.minAmount);
            buffer.writeLong(bank.maxAmount);
            buffer.writeVarInt(bank.active);
            buffer.writeVarInt(bank.maxActive);
            buffer.writeVarInt(bank.mode);
            buffer.writeDouble(bank.lateRatePerDay);
            buffer.writeVarInt(bank.graceDays);
        }
        buffer.writeVarInt(payload.contracts.size());
        for (ContractView contract : payload.contracts) {
            buffer.writeUtf(contract.id, 64);
            buffer.writeUtf(contract.lenderName, 128);
            buffer.writeLong(contract.principal);
            buffer.writeLong(contract.remaining);
            buffer.writeLong(contract.interest);
            buffer.writeDouble(contract.ratePerDay);
            buffer.writeVarInt(contract.status);
            buffer.writeLong(contract.daysToDue);
            buffer.writeVarInt(contract.overdueDays);
            buffer.writeVarInt(contract.mode);
        }
        buffer.writeVarInt(payload.offers.size());
        for (OfferView offer : payload.offers) {
            buffer.writeUtf(offer.id, 64);
            buffer.writeUtf(offer.ownerName, 128);
            buffer.writeLong(offer.principal);
            buffer.writeDouble(offer.ratePerDay);
            buffer.writeVarInt(offer.termDays);
            buffer.writeBoolean(offer.lending);
            buffer.writeBoolean(offer.mine);
            buffer.writeBoolean(offer.targeted);
            buffer.writeBoolean(offer.incoming);
            buffer.writeLong(offer.daysLeft);
            buffer.writeUtf(offer.targetName, 128);
        }
        buffer.writeVarInt(payload.lending.size());
        for (LenderView view : payload.lending) {
            buffer.writeUtf(view.id, 64);
            buffer.writeUtf(view.borrowerName, 128);
            buffer.writeLong(view.principal);
            buffer.writeLong(view.remaining);
            buffer.writeLong(view.interest);
            buffer.writeDouble(view.ratePerDay);
            buffer.writeVarInt(view.status);
            buffer.writeLong(view.daysToDue);
            buffer.writeVarInt(view.overdueDays);
            buffer.writeLong(view.paid);
        }
        buffer.writeVarInt(payload.admin.size());
        for (AdminView view : payload.admin) {
            buffer.writeUtf(view.id, 64);
            buffer.writeUtf(view.borrowerName, 128);
            buffer.writeUtf(view.lenderName, 128);
            buffer.writeLong(view.principal);
            buffer.writeLong(view.remaining);
            buffer.writeVarInt(view.status);
            buffer.writeLong(view.daysToDue);
            buffer.writeVarInt(view.overdueDays);
        }
        buffer.writeVarInt(payload.bankLimit);
        buffer.writeVarInt(payload.liquidationPercent);
    }

    private static LoanSnapshotPayload decode(RegistryFriendlyByteBuf buffer) {
        long cash = buffer.readLong();
        long debt = buffer.readLong();
        long ban = buffer.readLong();
        long pendingPayout = buffer.readLong();
        boolean canManage = buffer.readBoolean();
        boolean mortgageEnabled = buffer.readBoolean();
        long mortgageLimit = buffer.readLong();
        double positionValue = buffer.readDouble();
        int creditScore = buffer.readVarInt();
        int creditFactorPercent = buffer.readVarInt();
        long arrearsTotal = buffer.readLong();
        int arrearCount = buffer.readVarInt();
        List<ArrearView> arrears = new ArrayList<>(arrearCount);
        for (int i = 0; i < arrearCount; i++) {
            arrears.add(new ArrearView(buffer.readUtf(128), buffer.readLong()));
        }
        int bankCount = buffer.readVarInt();
        List<BankView> banks = new ArrayList<>(bankCount);
        for (int i = 0; i < bankCount; i++) {
            banks.add(new BankView(buffer.readUtf(64), buffer.readUtf(128), buffer.readDouble(),
                    buffer.readVarInt(), buffer.readLong(), buffer.readLong(), buffer.readVarInt(),
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readDouble(),
                    buffer.readVarInt()));
        }
        int contractCount = buffer.readVarInt();
        List<ContractView> contracts = new ArrayList<>(contractCount);
        for (int i = 0; i < contractCount; i++) {
            contracts.add(new ContractView(buffer.readUtf(64), buffer.readUtf(128), buffer.readLong(),
                    buffer.readLong(), buffer.readLong(), buffer.readDouble(), buffer.readVarInt(),
                    buffer.readLong(), buffer.readVarInt(), buffer.readVarInt()));
        }
        int offerCount = buffer.readVarInt();
        List<OfferView> offers = new ArrayList<>(offerCount);
        for (int i = 0; i < offerCount; i++) {
            offers.add(new OfferView(buffer.readUtf(64), buffer.readUtf(128), buffer.readLong(),
                    buffer.readDouble(), buffer.readVarInt(), buffer.readBoolean(), buffer.readBoolean(),
                    buffer.readBoolean(), buffer.readBoolean(), buffer.readLong(), buffer.readUtf(128)));
        }
        int lendingCount = buffer.readVarInt();
        List<LenderView> lending = new ArrayList<>(lendingCount);
        for (int i = 0; i < lendingCount; i++) {
            lending.add(new LenderView(buffer.readUtf(64), buffer.readUtf(128), buffer.readLong(),
                    buffer.readLong(), buffer.readLong(), buffer.readDouble(), buffer.readVarInt(),
                    buffer.readLong(), buffer.readVarInt(), buffer.readLong()));
        }
        int adminCount = buffer.readVarInt();
        List<AdminView> admin = new ArrayList<>(adminCount);
        for (int i = 0; i < adminCount; i++) {
            admin.add(new AdminView(buffer.readUtf(64), buffer.readUtf(128), buffer.readUtf(128),
                    buffer.readLong(), buffer.readLong(), buffer.readVarInt(), buffer.readLong(),
                    buffer.readVarInt()));
        }
        int bankLimit = buffer.readVarInt();
        int liquidationPercent = buffer.readVarInt();
        return new LoanSnapshotPayload(cash, debt, ban, pendingPayout, canManage, mortgageEnabled,
                mortgageLimit, positionValue, creditScore, creditFactorPercent, arrearsTotal, arrears,
                banks, contracts, offers, lending, admin, bankLimit, liquidationPercent);
    }

    @Override
    public Type<LoanSnapshotPayload> type() {
        return TYPE;
    }
}
