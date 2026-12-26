package cn.blockforge.generated.morestockloans.data;

import net.minecraft.nbt.CompoundTag;

/**
 * 一个玩家的信用记录。
 *
 * <p>现实里的征信就是这个意思：你按时还钱，分数慢慢回来；经常拖到逾期、甚至违约，
 * 分数掉下去，以后能借到的额度就变小。这里不另记钱，只记「这个人靠不靠谱」。
 *
 * <pre>
 *   300 ~ 850 分，新玩家 700 分（相当于「没打过交道，算一般」）
 *   逾期一天        -8 分（同一笔合同同一天只扣一次）
 *   判违约          -60 分（同上）
 *   每天            ±1 分，慢慢往 700 靠：好信用会自然衰减，坏信用也会慢慢修复
 * </pre>
 *
 * <p>分数怎么用：{@link #factor()} 是 0.35 ~ 1.00 的系数，直接乘在抵押额度上
 * （见 {@code LoanManager.mortgageLimit}）。700 分约等于 82%，跌到 500 分只剩下 59%。
 *
 * <p>为什么慢慢回而不是一次回满：现实里征信记录要养好几年；游戏里按游戏日算，
 * 违约掉 60 分、想回到 700 大约要 60 个游戏日，够玩家记住教训，又不至于一棍子打死。
 */
public final class CreditRecord {
    /** 分数区间。 */
    public static final int MIN_SCORE = 300;
    public static final int MAX_SCORE = 850;
    /** 新玩家的起步分。 */
    public static final int BASE_SCORE = 700;
    /** 逾期一天扣多少。 */
    public static final int OVERDUE_PENALTY = 8;
    /** 违约一次扣多少。 */
    public static final int DEFAULT_PENALTY = 60;
    /** 分数低于多少就基本借不到钱了（界面会标红提醒）。 */
    public static final int BAD_SCORE = 550;

    private int score = BASE_SCORE;
    /** 累计逾期天数（只用于界面展示和 /loans credit）。 */
    private int overdueDays;
    /** 累计违约次数。 */
    private int defaults;
    private long lastOverdueDay = Long.MIN_VALUE;
    private long lastDefaultDay = Long.MIN_VALUE;
    private long lastDailyDay = Long.MIN_VALUE;

    public CreditRecord() {
    }

    public int score() {
        return this.score;
    }

    public int overdueDays() {
        return this.overdueDays;
    }

    public int defaults() {
        return this.defaults;
    }

    /** 信用系数：0.35 ~ 1.00，乘在抵押额度上。 */
    public double factor() {
        return factorOf(this.score);
    }

    /** 按分数算系数（不创建记录也能算，读接口用）。 */
    public static double factorOf(int score) {
        double ratio = (double) (clamp(score) - MIN_SCORE) / (double) (MAX_SCORE - MIN_SCORE);
        return 0.35D + 0.65D * Math.max(0.0D, Math.min(1.0D, ratio));
    }

    /** 记一次逾期（同一游戏日只扣一次，免得一天扣好几笔合同把分数扣穿）。 */
    public void onOverdue(long today) {
        if (today == this.lastOverdueDay) {
            return;
        }
        this.lastOverdueDay = today;
        this.overdueDays = safeAdd(this.overdueDays, 1);
        this.score = clamp(this.score - OVERDUE_PENALTY);
    }

    /** 记一次违约。 */
    public void onDefault(long today) {
        if (today == this.lastDefaultDay) {
            return;
        }
        this.lastDefaultDay = today;
        this.defaults = safeAdd(this.defaults, 1);
        this.score = clamp(this.score - DEFAULT_PENALTY);
    }

    /**
     * 每天走一格：高于 700 慢慢衰减，低于 700 慢慢修复。
     * 时间被往回拨时只把进度对齐，不重复加减。
     *
     * @return 分数有没有变（调用方据此决定要不要存盘）
     */
    public boolean daily(long today) {
        if (today == this.lastDailyDay) {
            return false;
        }
        if (today < this.lastDailyDay) {
            this.lastDailyDay = today;
            return false;
        }
        this.lastDailyDay = today;
        if (this.score > BASE_SCORE) {
            this.score--;
            return true;
        }
        if (this.score < BASE_SCORE) {
            this.score++;
            return true;
        }
        return false;
    }

    /** 界面上的中文评价：极好 / 良好 / 一般 / 较差 / 很差。 */
    public int grade() {
        if (this.score >= 780) {
            return 4;
        }
        if (this.score >= BASE_SCORE) {
            return 3;
        }
        if (this.score >= 620) {
            return 2;
        }
        if (this.score >= BAD_SCORE) {
            return 1;
        }
        return 0;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("score", this.score);
        tag.putInt("overdue", this.overdueDays);
        tag.putInt("defaults", this.defaults);
        tag.putLong("overdueDay", this.lastOverdueDay);
        tag.putLong("defaultDay", this.lastDefaultDay);
        tag.putLong("dailyDay", this.lastDailyDay);
        return tag;
    }

    public static CreditRecord load(CompoundTag tag) {
        CreditRecord record = new CreditRecord();
        if (tag.contains("score")) {
            record.score = clamp(tag.getInt("score"));
        }
        record.overdueDays = Math.max(0, tag.getInt("overdue"));
        record.defaults = Math.max(0, tag.getInt("defaults"));
        if (tag.contains("overdueDay")) {
            record.lastOverdueDay = tag.getLong("overdueDay");
        }
        if (tag.contains("defaultDay")) {
            record.lastDefaultDay = tag.getLong("defaultDay");
        }
        if (tag.contains("dailyDay")) {
            record.lastDailyDay = tag.getLong("dailyDay");
        }
        return record;
    }

    private static int clamp(int value) {
        return Math.max(MIN_SCORE, Math.min(MAX_SCORE, value));
    }

    private static int safeAdd(int a, int b) {
        int result = a + b;
        return result < 0 ? Integer.MAX_VALUE : result;
    }
}
