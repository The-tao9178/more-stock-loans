package cn.blockforge.generated.morestockloans.data;

/**
 * 系统给所有人划的「允许范围」——不管银行 JSON 里怎么写、玩家自己怎么填，
 * 最后都会被夹进这几条线里。玩家放贷不能靠改参数变成「无限印钞机」。
 *
 * <p>这些是代码里的安全边界（防溢出、防把游戏玩壞），不是业务规则；
 * 各个银行具体的利率、期限、额度上限，全部写在 data/more_stock_loans/loans/banks/*.json 里，
 * 加一个银行 = 丢一个 json 文件，不用改代码。
 */
public final class LoanLimits {
    /** 单笔最小本金。 */
    public static final long MIN_PRINCIPAL = 100L;
    /** 单笔最大本金（也防 long 溢出）。 */
    public static final long MAX_PRINCIPAL = 5_000_000L;
    /** 一个玩家同时背着的合同数上限。 */
    public static final int MAX_ACTIVE_LOANS = 6;
    /**
     * 银行规则里日利率的硬上限：5%/天。
     * 银行是「虚拟机构」，规则由数据包写；这里只是防「有人把 json 改成 100%/天」把经济玩壞。
     */
    public static final double MAX_DAILY_RATE = 0.05D;
    /** 玩家自己发的报价日利率上限：2%/天（玩家不能拥有无限权力）。 */
    public static final double MAX_PLAYER_DAILY_RATE = 0.02D;
    /** 单笔合同每天的逾期罚息上限：5%。 */
    public static final double MAX_LATE_RATE = 0.05D;
    /** 期限（游戏日）范围。 */
    public static final int MIN_TERM_DAYS = 1;
    public static final int MAX_TERM_DAYS = 180;
    /**
     * 房主/管理员调银行规则时，日息能调到的最低值：0.1%/天。
     * 有这一条，银行就不可能被改成「免息借钱」——那等于破坏整个炒股经济。
     */
    public static final double MIN_BANK_DAILY_RATE = 0.001D;
    /** 房主/管理员调银行规则时，期限最少几个游戏日（不能改成当天到期）。 */
    public static final int MIN_BANK_TERM_DAYS = 2;
    /**
     * 管理员/房主改还款日时能设到多远：从合同开始日算起最多 3650 个游戏日（约 10 个游戏年）。
     * 这不是玩家能用的额度，只是给「改还款时间」这个管理员功能划一条防呆线。
     */
    public static final int ADMIN_MAX_TERM_DAYS = 3650;
    /** 逾期的宽限天数范围（超过宽限才判违约）。 */
    public static final int MAX_GRACE_DAYS = 30;
    /** 一个玩家所有贷款的剩余欠款上限，超过就不许再借（也防金额溢出）。 */
    public static final long MAX_TOTAL_DEBT = 100_000_000L;
    /**
     * 抵押机制开着时，每个人都有的一笔「无抵押小额信用」（EMC）。
     * 有它，刚开档一分股票都没有的人也能借到一笔小钱起步；
     * 想借更多就必须拿持仓当抵押（持仓变现价值 × 50%），杠杆不会无限放大。
     */
    public static final long MORTGAGE_BASE_CREDIT = 1_000L;
    /** 违约后禁止再贷多少天。 */
    public static final int DEFAULT_BAN_DAYS = 10;
    /**
     * 一次结算最多往前算多少天。
     * 有人用 /time set 直接跳几千天时，不能让利息一口气滚成天文数字，
     * 也不能让循环跑几千次（那才是真的卡）；超出的部分直接跳过，并把结算进度推到当天。
     */
    public static final int MAX_ACCRUAL_DAYS = 30;
    /** 玩家挂出来的单子（放贷单/借款需求）有效期（游戏日），过期自动作废。 */
    public static final int OFFER_LIFETIME_DAYS = 7;
    /** 同一个玩家同时挂着的单子上限（放贷和借款需求一起算）。 */
    public static final int MAX_OPEN_OFFERS = 5;
    /** 全服公开挂单的条数上限，防止有人刷屏把界面挤爆。 */
    public static final int MAX_WORLD_OFFERS = 60;
    /**
     * 挂单时「期限面议」的写法：填 0 或者留空。
     * 成交时如果双方都没定天数，就按这个默认值签（30 天，和现实里常见的短期周转接近）。
     */
    public static final int NEGOTIATED_TERM_DAYS = 30;
    /**
     * 一个世界「同时营业的银行」家数上限：房主/管理员能在游戏里改，
     * 默认 8 家（和之前版本一样），最多 10 家（管理页一屏正好排得下）。
     *
     * <p>为什么不许低到 0：一家都不留，玩家就没地方借钱了。
     * 调低上限也不会强制关掉已经开着的银行，只是不再自动开新的——
     * 已经借出去的钱不该因为一句设置就被搅乱。
     */
    public static final int MIN_BANK_LIMIT = 1;
    public static final int DEFAULT_BANK_LIMIT = 8;
    public static final int MAX_BANK_LIMIT = 10;
    /**
     * 强平线（维持保证金比例）：权益跌破「持仓变现价值 × 这个比例」就会被强制平仓。
     *
     * <p>默认 10%，和主模组原来写死的那个数一模一样——没人去改的时候，
     * 装不装这个附属、新存档老存档，强平的时机都不变。
     * 房主/管理员能在 5%~50% 之间调：调高＝更严格（股价一跌就卖），调低＝更宽容。
     * 上限卡在 50%，不然「持仓的一半」这条线会把正常波动也当成爆仓。
     */
    public static final double DEFAULT_LIQUIDATION_RATIO = 0.1D;
    public static final double MIN_LIQUIDATION_RATIO = 0.05D;
    public static final double MAX_LIQUIDATION_RATIO = 0.5D;

    private LoanLimits() {
    }

    public static long clampPrincipal(long value) {
        return Math.max(MIN_PRINCIPAL, Math.min(MAX_PRINCIPAL, value));
    }

    public static double clampDailyRate(double value) {
        if (!Double.isFinite(value)) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(MAX_DAILY_RATE, value));
    }

    public static double clampBankRate(double value) {
        if (!Double.isFinite(value)) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(MAX_DAILY_RATE, value));
    }

    /** 玩家发报价时用的利率上限（比银行更严）。 */
    public static double clampPlayerRate(double value) {
        if (!Double.isFinite(value)) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(MAX_PLAYER_DAILY_RATE, value));
    }

    public static double clampLateRate(double value) {
        if (!Double.isFinite(value)) {
            return 0.0D;
        }
        return Math.max(0.0D, Math.min(MAX_LATE_RATE, value));
    }

    public static int clampTermDays(int value) {
        return Math.max(MIN_TERM_DAYS, Math.min(MAX_TERM_DAYS, value));
    }

    /** 挂单的期限：允许 0（面议），其余夹进正常范围。 */
    public static int clampOfferTermDays(int value) {
        if (value <= 0) {
            return 0;
        }
        return clampTermDays(value);
    }

    public static int clampGraceDays(int value) {
        return Math.max(0, Math.min(MAX_GRACE_DAYS, value));
    }

    /** 银行家数上限夹进 1~10：设置里写了 0 或者 99 都不会把银行系统关掉 / 撑爆界面。 */
    public static int clampBankLimit(int value) {
        return Math.max(MIN_BANK_LIMIT, Math.min(MAX_BANK_LIMIT, value));
    }

    /** 强平线夹进 5%~50%；读坏了（NaN、负数）就用默认的 10%。 */
    public static double clampLiquidationRatio(double value) {
        if (!Double.isFinite(value)) {
            return DEFAULT_LIQUIDATION_RATIO;
        }
        return Math.max(MIN_LIQUIDATION_RATIO, Math.min(MAX_LIQUIDATION_RATIO, value));
    }

    /** 「12.5%」这种比例 → 存档/界面用的整数百分比（5~50）。 */
    public static int liquidationPercent(double ratio) {
        return (int) Math.round(clampLiquidationRatio(ratio) * 100.0D);
    }
}
