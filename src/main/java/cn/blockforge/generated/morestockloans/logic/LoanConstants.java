package cn.blockforge.generated.morestockloans.logic;

/** 金额的存储边界，纯粹防溢出，不是业务规则。 */
public final class LoanConstants {
    /** 余额下限（-9e15 量级，再低 long 就要出问题了）。 */
    public static final long MONEY_FLOOR = 9_000_000_000_000_000L;
    /** 余额上限。 */
    public static final long MONEY_CEIL = 9_000_000_000_000_000L;

    private LoanConstants() {
    }
}
