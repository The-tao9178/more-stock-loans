package cn.blockforge.generated.morestockloans.data;

/** 还款方式。第一阶段只做这两种，够用又好懂。 */
public enum LoanMode {
    /** 到期一次还清：平时只滚利息，到期那天连本带息一起扣。 */
    BULLET,
    /** 每天还一点：每天自动扣一笔（本金平摊 + 当天利息），扣不到就算逾期。 */
    DAILY;

    public static LoanMode byName(String name) {
        if (name == null) {
            return BULLET;
        }
        String lower = name.toLowerCase(java.util.Locale.ROOT);
        return "daily".equals(lower) || "installment".equals(lower) ? DAILY : BULLET;
    }

    public static LoanMode byOrdinal(int ordinal) {
        LoanMode[] all = values();
        if (ordinal < 0 || ordinal >= all.length) {
            return BULLET;
        }
        return all[ordinal];
    }
}
