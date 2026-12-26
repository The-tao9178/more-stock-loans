package cn.blockforge.generated.morestockloans.net;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * 客户端 -> 服务器：借、还、结清、发挂单、成交/撤回挂单、强制平仓。
 *
 * <p>规矩和主模组一样：客户端只是「提要求」，金额、利率、期限全部由服务器重新校验，
 * 客户端改包也放不出无限额度、无限利率的贷款。
 */
public record LoanActionPayload(int action, String target, long amount, int termDays,
                                int graceDays, double rate, double lateRate,
                                int mode, int flag, long minAmount) implements CustomPacketPayload {
    public static final int ACTION_SYNC = 0;
    public static final int ACTION_BANK_BORROW = 1;
    public static final int ACTION_REPAY = 2;
    public static final int ACTION_SETTLE_EARLY = 3;
    public static final int ACTION_OFFER_CREATE = 4;
    public static final int ACTION_OFFER_ACCEPT = 5;
    public static final int ACTION_OFFER_CANCEL = 6;
    public static final int ACTION_FORCE_LIQUIDATE = 7;
    /** 放贷方在收账列表上点「催收」。 */
    public static final int ACTION_REMIND = 8;
    /**
     * 管理员/房主在「管理」页签上改还款日：target = 合同 id，amount = 「今天 + 多少天」。
     * 权限由服务器再查一遍，客户端改包也改不了别人的还款日。
     */
    public static final int ACTION_SET_DUE = 9;
    /**
     * 管理员/房主改银行贷款规则：target = 银行 id，其余字段就是新规则
     * （rate = 日息、termDays = 期限、graceDays = 宽限、lateRate = 罚息、amount = 额度上限）。
     * 服务器会再夹一遍范围，客户端改包也改不出「免息贷款」。
     */
    public static final int ACTION_SET_BANK = 10;
    /** 把某家银行的规则恢复成数据包默认值：target = 银行 id。 */
    public static final int ACTION_RESET_BANK = 11;
    /**
     * 打开贷款界面：服务器把这个人记成「正在看界面的人」，
     * 之后别人发布/撤回/成交挂单时，服务器会顺手推一份新快照给他，界面不用重开就能看到。
     * 这一次请求的响应照旧是一份完整快照，所以打开界面只发这一个包。
     */
    public static final int ACTION_SCREEN_OPEN = 12;
    /** 关掉贷款界面：把这个人从「正在看界面的人」里拿掉，之后不再给他推实时刷新。 */
    public static final int ACTION_SCREEN_CLOSE = 13;
    /**
     * 房主/管理员开一家新银行：target = 银行名字，其余字段就是这家银行的规则
     * （rate = 日息、termDays = 期限、graceDays = 宽限、lateRate = 罚息、amount = 额度上限、
     * minAmount = 起借额度、mode = 还款方式、flag 的最低位 = 违约要不要强平）。
     * 服务器会夹范围、查重名、查名额，客户端改包也开不出「免息无限额度」的银行。
     */
    public static final int ACTION_OPEN_BANK = 14;
    /** 房主/管理员让某家银行倒闭：target = 银行 id（至少留一家，最后一家关不掉）。 */
    public static final int ACTION_CLOSE_BANK = 15;
    /** 房主/管理员改「同时营业的银行上限」：amount = 新上限（1~10，服务器再夹一遍）。 */
    public static final int ACTION_SET_BANK_LIMIT = 16;
    /** 房主/管理员改全服强平线：amount = 百分比（5~50，服务器再夹一遍）。 */
    public static final int ACTION_SET_LIQUIDATION_LINE = 17;

    /** ACTION_OFFER_CREATE 的 flag：挂的是「借款需求」；不填就是「放贷单」。 */
    public static final int FLAG_BORROW_REQUEST = 1;
    /** ACTION_OPEN_BANK 的 flag 最低位：这家银行「违约时要不要强平」。 */
    public static final int FLAG_BANK_LIQUIDATE_ON_DEFAULT = 1;

    public static final Type<LoanActionPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MOD_ID, "loan_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LoanActionPayload> STREAM_CODEC = StreamCodec.of(
            LoanActionPayload::encode,
            LoanActionPayload::decode
    );

    public static LoanActionPayload simple(int action) {
        return new LoanActionPayload(action, "", 0L, 0, 0, 0.0D, 0.0D, 0, 0, 0L);
    }

    public static LoanActionPayload of(int action, String target, long amount) {
        return new LoanActionPayload(action, target, amount, 0, 0, 0.0D, 0.0D, 0, 0, 0L);
    }

    /**
     * 发一张挂单（放贷单或借款需求）。
     *
     * @param target 点名发给谁；空串 = 公开挂单
     * @param flag   0 = 放贷单，{@link #FLAG_BORROW_REQUEST} = 借款需求
     */
    public static LoanActionPayload offer(String target, long amount, int termDays, int graceDays,
                                          double rate, double lateRate, int mode, int flag) {
        return new LoanActionPayload(ACTION_OFFER_CREATE, target, amount, termDays, graceDays,
                rate, lateRate, mode, flag, 0L);
    }

    /**
     * 成交一张挂单：target = 挂单 id，termDays = 挂单写着「期限面议」时自己定的天数。
     */
    public static LoanActionPayload accept(String offerId, int chosenTerm) {
        return new LoanActionPayload(ACTION_OFFER_ACCEPT, offerId, 0L, chosenTerm, 0, 0.0D, 0.0D, 0, 0, 0L);
    }

    /**
     * 房主/管理员开一家新银行（名字 + 界面上填的全部规则，不再套用任何模板）。
     *
     * @param maxAmount           额度上限
     * @param minAmount           起借额度
     * @param liquidateOnDefault  这家银行判违约时要不要强制平仓
     */
    public static LoanActionPayload openBank(String name, long maxAmount, long minAmount, int termDays,
                                             int graceDays, double rate, double lateRate, int mode,
                                             boolean liquidateOnDefault) {
        return new LoanActionPayload(ACTION_OPEN_BANK, name == null ? "" : name, maxAmount,
                termDays, graceDays, rate, lateRate, mode,
                liquidateOnDefault ? FLAG_BANK_LIQUIDATE_ON_DEFAULT : 0, minAmount);
    }

    /** 房主/管理员点名让一家银行倒闭（传银行 id）。 */
    public static LoanActionPayload closeBank(String bankId) {
        return new LoanActionPayload(ACTION_CLOSE_BANK, bankId == null ? "" : bankId, 0L,
                0, 0, 0.0D, 0.0D, 0, 0, 0L);
    }

    /** 房主/管理员改银行数量上限（amount 就是新上限）。 */
    public static LoanActionPayload bankLimit(int limit) {
        return new LoanActionPayload(ACTION_SET_BANK_LIMIT, "", Math.max(0, limit), 0, 0,
                0.0D, 0.0D, 0, 0, 0L);
    }

    /** 房主/管理员改全服强平线（amount 就是百分比，5~50）。 */
    public static LoanActionPayload liquidationLine(int percent) {
        return new LoanActionPayload(ACTION_SET_LIQUIDATION_LINE, "", Math.max(0, percent), 0, 0,
                0.0D, 0.0D, 0, 0, 0L);
    }

    private static void encode(RegistryFriendlyByteBuf buffer, LoanActionPayload payload) {
        buffer.writeVarInt(payload.action);
        buffer.writeUtf(payload.target == null ? "" : payload.target, 64);
        buffer.writeLong(payload.amount);
        buffer.writeVarInt(payload.termDays);
        buffer.writeVarInt(payload.graceDays);
        buffer.writeDouble(payload.rate);
        buffer.writeDouble(payload.lateRate);
        buffer.writeVarInt(payload.mode);
        buffer.writeVarInt(payload.flag);
        buffer.writeLong(payload.minAmount);
    }

    private static LoanActionPayload decode(RegistryFriendlyByteBuf buffer) {
        return new LoanActionPayload(buffer.readVarInt(), buffer.readUtf(64), buffer.readLong(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readDouble(), buffer.readDouble(),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readLong());
    }

    @Override
    public Type<LoanActionPayload> type() {
        return TYPE;
    }
}
