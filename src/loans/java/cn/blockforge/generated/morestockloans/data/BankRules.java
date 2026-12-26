package cn.blockforge.generated.morestockloans.data;

/**
 * 把「房主想改成的规则」夹进系统允许的范围，再算出这家银行现在实际生效的规则。
 *
 * <p>为什么要夹：银行贷款规则可以由房主/管理员在游戏里调，但「本质不能变」。
 * 比如「快闪钱庄」本来是高息快还，房主可以把它调得更狠或稍微宽松一点，
 * 但不能把它改成 0 利息的长期贷款、也不能调成一天就到期、利息变成天文数字。
 *
 * <p>所以每一项都只能在自己「设计值」的附近挪：
 * <pre>
 *   日息      设计值的 0.5 ~ 2 倍，且不低于 0.1%/天（不能免费借钱）
 *   期限      设计值的 0.5 ~ 2 倍，且至少 2 个游戏日
 *   逾期罚息  设计值的 0.5 ~ 2 倍，且不超过系统的罚息硬上限
 *   宽限期    0 ~ 设计值 2 倍 + 1 天（最多 30 天）
 *   额度上限  设计值的 1 ~ 2 倍（不能比原来还高太多，也不能低于起借额度）
 * </pre>
 * 超出的部分不会报错，而是「按边界算」并把实际生效的值告诉玩家，免得他改完一脸茫然。
 */
public final class BankRules {
    /** 可以在设计值的这个倍数区间内调整。 */
    private static final double BAND_LOW = 0.5D;
    private static final double BAND_HIGH = 2.0D;

    private BankRules() {
    }

    /** 数据包里的原始规则 → 一份「当前值」覆盖对象（没改过时用来填输入框）。 */
    public static BankOverride designRule(BankDefinition design) {
        return new BankOverride(design.ratePerDay(), design.termDays(), design.lateRatePerDay(),
                design.graceDays(), design.maxAmount());
    }

    /** 把想改成的值夹进允许范围，返回真正会生效的覆盖值。 */
    public static BankOverride clamp(BankDefinition design, BankOverride wanted) {
        double rate = band(wanted.ratePerDay(), design.ratePerDay(), BAND_LOW, BAND_HIGH);
        rate = Math.max(LoanLimits.MIN_BANK_DAILY_RATE, Math.min(LoanLimits.MAX_DAILY_RATE, rate));

        int term = (int) Math.round(band(wanted.termDays(), design.termDays(), BAND_LOW, BAND_HIGH));
        term = Math.max(LoanLimits.MIN_BANK_TERM_DAYS, Math.min(LoanLimits.MAX_TERM_DAYS, term));

        double late = band(wanted.lateRatePerDay(), design.lateRatePerDay(), BAND_LOW, BAND_HIGH);
        late = Math.max(0.0D, Math.min(LoanLimits.MAX_LATE_RATE, late));

        int graceHigh = (int) Math.min(LoanLimits.MAX_GRACE_DAYS, (long) design.graceDays() * 2L + 1L);
        int grace = Math.max(0, Math.min(graceHigh, wanted.graceDays()));

        long amountHigh = Math.max(design.minAmount(),
                Math.min(LoanLimits.MAX_PRINCIPAL, design.maxAmount() * 2L));
        long amount = Math.max(design.minAmount(), Math.min(amountHigh, wanted.maxAmount()));

        return new BankOverride(rate, term, late, grace, amount);
    }

    /** 覆盖值 + 数据包默认值 = 现在真正生效的银行规则。 */
    public static BankDefinition effective(BankDefinition design, BankOverride override) {
        if (override == null) {
            return design;
        }
        return new BankDefinition(design.id(), design.nameKey(),
                LoanLimits.clampBankRate(override.ratePerDay()),
                LoanLimits.clampLateRate(override.lateRatePerDay()),
                LoanLimits.clampTermDays(override.termDays()),
                design.minAmount(),
                Math.max(design.minAmount(), LoanLimits.clampPrincipal(override.maxAmount())),
                design.maxActive(),
                LoanLimits.clampGraceDays(override.graceDays()),
                design.liquidationOnDefault(),
                design.mode());
    }

    /** 以设计值为中心，取 [低倍, 高倍] 之间；设计值是 0 的就保持 0（别把 0 变成非 0）。 */
    private static double band(double wanted, double design, double low, double high) {
        if (!Double.isFinite(wanted)) {
            return design;
        }
        if (design <= 0.0D) {
            return Math.max(0.0D, wanted);
        }
        return Math.max(design * low, Math.min(design * high, wanted));
    }
}
