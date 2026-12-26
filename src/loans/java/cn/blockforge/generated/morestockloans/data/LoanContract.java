package cn.blockforge.generated.morestockloans.data;

import net.minecraft.nbt.CompoundTag;

import java.util.UUID;

/**
 * 一份贷款合同：只存「合同参数」和「还款进度」，不存钱。
 *
 * <p>为什么这样分：现金永远在主模组那本账上（等价交换的 EMC）。这份合同回答的是
 * 「这笔钱是谁借给谁的、利率多少、还有多少没还、逾期几天了」。
 * 放款、还款、扣款这些真正动钱的动作，全部由 {@code LoanManager} 转调主模组的钱包，
 * 这里只跟着改「进度」——所以不存在第二本负债账，删档重进也不会出现「合同还了钱却没还」的对不上。
 *
 * <p>合同一旦生效，参数（本金、利率、期限、还款方式、罚息）就只读：没有 setter，
 * 只有「还款进度」和「状态」会变。想改条款只能结清后重新签。
 */
public final class LoanContract {
    /** 放贷方是银行还是玩家。 */
    public enum Kind { BANK, PLAYER }

    private final UUID id;
    private final Kind kind;
    /** 银行贷：银行 id；玩家贷：空串。 */
    private final String bankId;
    /** 界面上显示的放贷方名字：银行是语言键，玩家是玩家名。 */
    private final String lenderName;
    /** 玩家贷的放贷方 UUID；银行贷为 null。 */
    private final UUID lenderId;
    private final UUID borrowerId;
    private final String borrowerName;
    /** 原始本金（合同金额，不随还款变化，用来在界面上写「借了多少」）。 */
    private final long principal;
    private final double dailyRate;
    /** 期限（游戏日）。管理员/房主改还款日时会跟着到期日一起变，所以不是 final。 */
    private int termDays;
    private final LoanMode mode;
    private final double lateRate;
    private final int graceDays;
    private final boolean liquidationOnDefault;
    private final long startDay;
    /** 到期日（第几个游戏日）。管理员/房主可以改，所以不是 final。 */
    private long dueDay;

    // ---- 下面这些是「进度」，会随结算变化 ----
    /** 已经算到第几个游戏日（含）。同一天绝不会再算第二次。 */
    private long lastSettledDay;
    /** 最近一次尝试自动扣款是哪一天。同一天只扣一次。 */
    private long lastChargedDay;
    /** 还没还的本金。 */
    private long principalLeft;
    /** 还没还的利息（含逾期罚息）。 */
    private long interestLeft;
    /** 累计已还（本金 + 利息），只用来展示还款记录。 */
    private long paidTotal;
    /** 连续逾期天数。 */
    private int overdueDays;
    private LoanStatus status;
    /** 违约那一次是不是已经调用过主模组的强制平仓了（避免每天重复卖一次股票）。 */
    private boolean penaltyApplied;
    /** 最近一次给玩家发逾期提示是哪一天，免得每天刷屏。 */
    private long lastNoticeDay = Long.MIN_VALUE;
    /** 放贷方最近一次催收是哪一天（同一天只催一次，别拿聊天框刷屏）。 */
    private long lastRemindDay = Long.MIN_VALUE;
    /** 最近一次因为这笔贷款被强制平仓是哪一天（同一天最多卖一次股票）。 */
    private long lastLiquidateDay = Long.MIN_VALUE;

    private LoanContract(UUID id, Kind kind, String bankId, String lenderName, UUID lenderId,
                         UUID borrowerId, String borrowerName, long principal, double dailyRate,
                         int termDays, LoanMode mode, double lateRate, int graceDays,
                         boolean liquidationOnDefault, long startDay) {
        this.id = id;
        this.kind = kind;
        this.bankId = bankId == null ? "" : bankId;
        this.lenderName = lenderName == null ? "" : lenderName;
        this.lenderId = lenderId;
        this.borrowerId = borrowerId;
        this.borrowerName = borrowerName == null ? "" : borrowerName;
        this.principal = principal;
        this.dailyRate = dailyRate;
        this.termDays = termDays;
        this.mode = mode;
        this.lateRate = lateRate;
        this.graceDays = graceDays;
        this.liquidationOnDefault = liquidationOnDefault;
        this.startDay = startDay;
        this.dueDay = startDay + termDays;
        this.principalLeft = principal;
        this.interestLeft = 0L;
        this.status = LoanStatus.ACTIVE;
        this.lastSettledDay = startDay;
        this.lastChargedDay = startDay;
    }

    /** 新签一份合同。参数在这里就被夹进系统允许的范围，合同生效后不再接受任何修改。 */
    public static LoanContract create(UUID id, Kind kind, String bankId, String lenderName, UUID lenderId,
                                      UUID borrowerId, String borrowerName, long principal, double dailyRate,
                                      int termDays, LoanMode mode, double lateRate, int graceDays,
                                      boolean liquidationOnDefault, long startDay) {
        long amount = LoanLimits.clampPrincipal(principal);
        return new LoanContract(id, kind, bankId, lenderName, lenderId, borrowerId, borrowerName,
                amount, LoanLimits.clampDailyRate(dailyRate), LoanLimits.clampTermDays(termDays),
                mode == null ? LoanMode.BULLET : mode, LoanLimits.clampLateRate(lateRate),
                LoanLimits.clampGraceDays(graceDays), liquidationOnDefault, Math.max(0L, startDay));
    }

    // ---- 只读参数 ----

    public UUID id() {
        return this.id;
    }

    public Kind kind() {
        return this.kind;
    }

    public boolean bankLoan() {
        return this.kind == Kind.BANK;
    }

    public String bankId() {
        return this.bankId;
    }

    public String lenderName() {
        return this.lenderName;
    }

    public UUID lenderId() {
        return this.lenderId;
    }

    public UUID borrowerId() {
        return this.borrowerId;
    }

    public String borrowerName() {
        return this.borrowerName;
    }

    public long principal() {
        return this.principal;
    }

    public double dailyRate() {
        return this.dailyRate;
    }

    public int termDays() {
        return this.termDays;
    }

    public LoanMode mode() {
        return this.mode;
    }

    public double lateRate() {
        return this.lateRate;
    }

    public int graceDays() {
        return this.graceDays;
    }

    public boolean liquidationOnDefault() {
        return this.liquidationOnDefault;
    }

    public long startDay() {
        return this.startDay;
    }

    public long dueDay() {
        return this.dueDay;
    }

    /**
     * 管理员/房主改还款时间：把这份合同的到期日挪到 {@code newDueDay}，再夹进系统允许的范围。
     *
     * <p>几条规矩：
     * <ul>
     *   <li>最早只能设到「明天」——还款日设在过去没有意义，也没法把时间倒回去补扣。</li>
     *   <li>最晚到「今天 + {@link LoanLimits#ADMIN_MAX_TERM_DAYS} 天」，防止期限被改成一百年后。
     *       这个上限是相对「今天」算的，不是相对合同开始日——否则开服很久的老存档里，
     *       一份几年前的合同会被判成「已经超过上限」，反而只能设到明天。</li>
     *   <li>「按天还」的合同同步改「分几期」（{@link #termDays}），不然改了到期日、每期金额还是旧的，两边对不上。</li>
     *   <li>改到未来以后，之前攒的逾期天数清零、状态回到正常（相当于重新给了个期限）；
     *       但违约状态和禁贷不在这里撤销——那是另一层惩罚，要还清才解除。</li>
     * </ul>
     *
     * @return true 表示确实改动了东西（调用方负责存盘、通知双方）
     */
    public boolean reschedule(long newDueDay, long today) {
        long earliest = today + 1L;
        long latest = today + LoanLimits.ADMIN_MAX_TERM_DAYS;
        long target = Math.max(earliest, Math.min(latest, newDueDay));
        boolean changed = false;
        if (target != this.dueDay) {
            this.dueDay = target;
            this.termDays = (int) Math.max(LoanLimits.MIN_TERM_DAYS,
                    Math.min(LoanLimits.ADMIN_MAX_TERM_DAYS, target - this.startDay));
            changed = true;
        }
        if (target > today) {
            // 重新给了期限：逾期天数从 0 开始算，不然「改到 30 天后」第二天就又被判违约。
            // 违约状态本身不撤销（那是另一层惩罚），但逾期计数要清掉。
            if (this.status == LoanStatus.OVERDUE) {
                this.status = LoanStatus.ACTIVE;
            }
            if (this.overdueDays > 0) {
                this.overdueDays = 0;
                changed = true;
            }
        }
        return changed;
    }

    // ---- 进度 ----

    public long lastSettledDay() {
        return this.lastSettledDay;
    }

    public void setLastSettledDay(long day) {
        this.lastSettledDay = day;
    }

    public long lastChargedDay() {
        return this.lastChargedDay;
    }

    public void setLastChargedDay(long day) {
        this.lastChargedDay = day;
    }

    public long principalLeft() {
        return this.principalLeft;
    }

    public long interestLeft() {
        return this.interestLeft;
    }

    /** 还欠多少（本金 + 利息）。 */
    public long remaining() {
        return this.principalLeft + this.interestLeft;
    }

    public long paidTotal() {
        return this.paidTotal;
    }

    public int overdueDays() {
        return this.overdueDays;
    }

    public LoanStatus status() {
        return this.status;
    }

    public void setStatus(LoanStatus status) {
        this.status = status == null ? LoanStatus.ACTIVE : status;
    }

    public boolean penaltyApplied() {
        return this.penaltyApplied;
    }

    public void markPenaltyApplied() {
        this.penaltyApplied = true;
    }

    public long lastNoticeDay() {
        return this.lastNoticeDay;
    }

    public void setLastNoticeDay(long day) {
        this.lastNoticeDay = day;
    }

    public long lastRemindDay() {
        return this.lastRemindDay;
    }

    public void setLastRemindDay(long day) {
        this.lastRemindDay = day;
    }

    public long lastLiquidateDay() {
        return this.lastLiquidateDay;
    }

    public void setLastLiquidateDay(long day) {
        this.lastLiquidateDay = day;
    }

    /** 这笔贷款的风险等级（0 低 / 1 中 / 2 高），由签约时的日息算出来，见 {@link cn.blockforge.generated.morestockloans.logic.LoanRisk}。 */
    public int riskLevel() {
        return cn.blockforge.generated.morestockloans.logic.LoanRisk.level(this.dailyRate);
    }

    /** 还到期了吗（不含每天还款的模式）。 */
    public boolean matured(long today) {
        return today >= this.dueDay;
    }

    /** 今天「应该还多少」：先利息后本金。0 表示今天不用还。 */
    public long requiredToday(long today) {
        if (this.remaining() <= 0L) {
            return 0L;
        }
        if (this.mode == LoanMode.BULLET) {
            return this.matured(today) ? this.remaining() : 0L;
        }
        if (today <= this.startDay) {
            return 0L;
        }
        long installment = Math.max(1L, (this.principal + this.termDays - 1L) / Math.max(1, this.termDays));
        long principalDue = Math.min(installment, this.principalLeft);
        return principalDue + this.interestLeft;
    }

    /**
     * 加一天利息。返回加了多少。
     * 利息按「还没还的本金」算，所以还了本金以后每天的利息会跟着降下来。
     */
    public long accrueOneDay() {
        if (this.remaining() <= 0L || this.principalLeft <= 0L || this.dailyRate <= 0.0D) {
            return 0L;
        }
        long interest = (long) Math.ceil((double) this.principalLeft * this.dailyRate);
        if (interest <= 0L) {
            return 0L;
        }
        this.interestLeft = safeAdd(this.interestLeft, interest);
        return interest;
    }

    /** 逾期一天：罚息记到「欠的利息」里，逾期天数 +1。 */
    public long applyOverdueDay(long unpaid) {
        this.overdueDays++;
        if (this.lateRate <= 0.0D || unpaid <= 0L) {
            return 0L;
        }
        long fee = (long) Math.ceil((double) unpaid * this.lateRate);
        if (fee <= 0L) {
            return 0L;
        }
        this.interestLeft = safeAdd(this.interestLeft, fee);
        return fee;
    }

    /**
     * 收到一笔还款：先填利息，再还本金（需求里写死的顺序）。
     * 返回实际用掉的钱（调用方保证这笔钱已经从钱包扣过了）。
     */
    public long applyPayment(long money) {
        if (money <= 0L) {
            return 0L;
        }
        long used = 0L;
        long toInterest = Math.min(money, this.interestLeft);
        this.interestLeft -= toInterest;
        used += toInterest;
        long rest = money - toInterest;
        if (rest > 0L) {
            long toPrincipal = Math.min(rest, this.principalLeft);
            this.principalLeft -= toPrincipal;
            used += toPrincipal;
        }
        this.paidTotal = safeAdd(this.paidTotal, used);
        this.refreshStatus();
        return used;
    }

    /** 根据余额把状态推一下：还清了就是结清，逾期了就是逾期/违约。 */
    public void refreshStatus() {
        if (this.remaining() <= 0L) {
            this.principalLeft = 0L;
            this.interestLeft = 0L;
            this.status = LoanStatus.SETTLED;
            this.overdueDays = 0;
        } else if (this.status == LoanStatus.SETTLED) {
            // 结清后理论上不会再变回欠款，除非合同被强行改过——这里只做兜底
            this.status = LoanStatus.OVERDUE;
        }
    }

    public boolean settled() {
        return this.remaining() <= 0L || this.status == LoanStatus.SETTLED;
    }

    private static long safeAdd(long a, long b) {
        long result = a + b;
        if (((a ^ result) & (b ^ result)) < 0L) {
            return Long.MAX_VALUE;
        }
        return result;
    }

    // ---- 存档 ----

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", this.id.toString());
        tag.putString("kind", this.kind.name());
        tag.putString("bank", this.bankId);
        tag.putString("lenderName", this.lenderName);
        tag.putString("lenderId", this.lenderId == null ? "" : this.lenderId.toString());
        tag.putString("borrowerId", this.borrowerId.toString());
        tag.putString("borrowerName", this.borrowerName);
        tag.putLong("principal", this.principal);
        tag.putDouble("rate", this.dailyRate);
        tag.putInt("term", this.termDays);
        tag.putString("mode", this.mode.name());
        tag.putDouble("lateRate", this.lateRate);
        tag.putInt("grace", this.graceDays);
        tag.putBoolean("liquidation", this.liquidationOnDefault);
        tag.putLong("start", this.startDay);
        tag.putLong("due", this.dueDay);
        tag.putLong("settledDay", this.lastSettledDay);
        tag.putLong("chargedDay", this.lastChargedDay);
        tag.putLong("principalLeft", this.principalLeft);
        tag.putLong("interestLeft", this.interestLeft);
        tag.putLong("paid", this.paidTotal);
        tag.putInt("overdue", this.overdueDays);
        tag.putString("status", this.status.name());
        tag.putBoolean("penalty", this.penaltyApplied);
        tag.putLong("noticeDay", this.lastNoticeDay);
        tag.putLong("remindDay", this.lastRemindDay);
        tag.putLong("liquidateDay", this.lastLiquidateDay);
        return tag;
    }

    public static LoanContract load(CompoundTag tag) {
        UUID id = uuid(tag.getString("id"));
        UUID lenderId = uuid(tag.getString("lenderId"));
        UUID borrowerId = uuid(tag.getString("borrowerId"));
        if (id == null || borrowerId == null) {
            return null;
        }
        Kind kind;
        try {
            kind = Kind.valueOf(tag.getString("kind"));
        } catch (IllegalArgumentException exception) {
            kind = lenderId == null ? Kind.BANK : Kind.PLAYER;
        }
        LoanMode mode;
        try {
            mode = LoanMode.valueOf(tag.getString("mode"));
        } catch (IllegalArgumentException exception) {
            mode = LoanMode.BULLET;
        }
        LoanContract contract = create(id, kind, tag.getString("bank"), tag.getString("lenderName"),
                lenderId, borrowerId, tag.getString("borrowerName"), tag.getLong("principal"),
                tag.getDouble("rate"), tag.getInt("term"), mode, tag.getDouble("lateRate"),
                tag.getInt("grace"), tag.getBoolean("liquidation"), tag.getLong("start"));
        contract.lastSettledDay = tag.getLong("settledDay");
        contract.lastChargedDay = tag.getLong("chargedDay");
        // 到期日以存档里的为准：管理员改过还款日的话，它和「开始日 + 期限」已经不一样了
        if (tag.contains("due")) {
            long savedDue = tag.getLong("due");
            if (savedDue > contract.startDay) {
                contract.dueDay = savedDue;
                contract.termDays = (int) Math.max(LoanLimits.MIN_TERM_DAYS,
                        Math.min(LoanLimits.ADMIN_MAX_TERM_DAYS, savedDue - contract.startDay));
            }
        }
        contract.principalLeft = Math.max(0L, Math.min(contract.principal, tag.getLong("principalLeft")));
        contract.interestLeft = Math.max(0L, tag.getLong("interestLeft"));
        contract.paidTotal = Math.max(0L, tag.getLong("paid"));
        contract.overdueDays = Math.max(0, tag.getInt("overdue"));
        try {
            contract.status = LoanStatus.valueOf(tag.getString("status"));
        } catch (IllegalArgumentException exception) {
            contract.status = LoanStatus.ACTIVE;
        }
        contract.penaltyApplied = tag.getBoolean("penalty");
        contract.lastNoticeDay = tag.contains("noticeDay") ? tag.getLong("noticeDay") : Long.MIN_VALUE;
        contract.lastRemindDay = tag.contains("remindDay") ? tag.getLong("remindDay") : Long.MIN_VALUE;
        contract.lastLiquidateDay = tag.contains("liquidateDay")
                ? tag.getLong("liquidateDay") : Long.MIN_VALUE;
        return contract;
    }

    private static UUID uuid(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
