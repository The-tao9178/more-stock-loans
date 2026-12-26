package cn.blockforge.generated.morestockloans.data;

/**
 * 一笔贷款的生命周期状态。
 *
 * <p>四个状态里，只有「正常」和「逾期」是会继续滚利息的；「违约」还会额外锁掉再贷的资格，
 * 「已结清」是终态，合同会留在存档里当还款记录，但不再参与任何计算。
 */
public enum LoanStatus {
    /** 还没到期，按天正常计息。 */
    ACTIVE,
    /** 到期了但没还清（或者每日应还部分没付），罚息开始滚。 */
    OVERDUE,
    /** 逾期超过宽限期：禁止再贷，按银行规则可能触发强制平仓。 */
    DEFAULTED,
    /** 本金和利息都还完了。 */
    SETTLED;

    public static LoanStatus byOrdinal(int ordinal) {
        LoanStatus[] all = values();
        if (ordinal < 0 || ordinal >= all.length) {
            return ACTIVE;
        }
        return all[ordinal];
    }
}
