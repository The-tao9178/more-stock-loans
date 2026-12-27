package cn.blockforge.generated.morestockloans.logic;

/**
 * 贷款的风险等级，以及「风险等级决定什么时候强平」。
 *
 * <p>为什么用利率算风险：利率本身就是风险的价钱。日息越高、期限越短（快还），
 * 玩家越可能是「借了马上冲股票」，一旦被套就还不上，所以惩罚来得越早。
 * <pre>
 *   日息 ≥ 2%/天        高风险  → 一逾期（宽限期没过也算）当天就强制平仓，卖出的钱先还贷
 *   日息 ≥ 0.7%/天      中风险  → 宽限期过完判违约时才强平（如果这家银行允许）
 *   0.7%/天 以下        低风险  → 同上，但通常这些是低息长期，银行默认不强制平仓
 * </pre>
 *
 * <p>房主改银行规则时，风险等级会跟着实际日息自动变——这也算一条边界：
 * 把利率调高，惩罚就更狠；调到 2% 以下，它自然就不再是高风险。
 */
public final class LoanRisk {
    /** 高风险线：日息 2%/天。 */
    public static final double HIGH_RATE = 0.02D;
    /** 中风险线：日息 0.7%/天。 */
    public static final double MID_RATE = 0.007D;

    /** 低 = 0，中 = 1，高 = 2。和界面上的「风险低/中/高」一一对应。 */
    public static final int LOW = 0;
    public static final int MID = 1;
    public static final int HIGH = 2;

    private LoanRisk() {
    }

    public static int level(double ratePerDay) {
        if (!(ratePerDay > 0.0D)) {
            return LOW;
        }
        if (ratePerDay >= HIGH_RATE) {
            return HIGH;
        }
        return ratePerDay >= MID_RATE ? MID : LOW;
    }

    /** 这种日息的贷款，逾期当天就要不要动手强制平仓。 */
    public static boolean liquidateOnOverdue(double ratePerDay) {
        return level(ratePerDay) == HIGH;
    }
}
