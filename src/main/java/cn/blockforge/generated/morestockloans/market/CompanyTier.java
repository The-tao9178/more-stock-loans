package cn.blockforge.generated.morestockloans.market;

/**
 * 公司的「体质分级」——小、中、偏大、大、龙头。
 *
 * <p><b>这个分级不对玩家显示。</b>它只在服务器后台决定三件事：
 * <ul>
 *   <li>事件冲击的放大倍数：小公司一条消息就能涨跌一大截，龙头股则像压了舱的货轮，动得很慢；</li>
 *   <li>被抽中当新闻主角的概率：大公司天天上头条，小公司偶尔露个脸；</li>
 *   <li>倒闭的难度：小公司跌破发行价三成基本就要退市，龙头股得连续出大事才倒。</li>
 * </ul>
 *
 * <p>公司「实力值」（{@link CompanyState#strength()}，0~100）随利好利空事件涨跌，
 * 跨过阈值时自动升/降一级。玩家看到的只有股价、新闻和公告，看不到这层标签。
 */
public enum CompanyTier {
    /** 刚成立的小公司：股价便宜、消息一碰就跳、也最容易倒闭。 */
    SMALL("小", 0, 1.8D, 1, 0.30D),
    /** 中小公司。 */
    MEDIUM("中", 22, 1.45D, 2, 0.16D),
    /** 偏大的公司。 */
    LARGE_MID("偏大", 44, 1.20D, 3, 0.075D),
    /** 大公司：默认那八家有专门画图标的就是这一级。 */
    LARGE("大", 66, 1.00D, 5, 0.018D),
    /** 龙头：行业里说话算数的公司，除非连续出大事，否则不会倒。 */
    LEADER("龙头", 86, 0.78D, 7, 0.004D);

    private final String label;
    private final int minStrength;
    private final double impactScale;
    private final int newsWeight;
    private final double delistChance;

    CompanyTier(String label, int minStrength, double impactScale, int newsWeight, double delistChance) {
        this.label = label;
        this.minStrength = minStrength;
        this.impactScale = impactScale;
        this.newsWeight = newsWeight;
        this.delistChance = delistChance;
    }

    /** 只在服务器日志和调试里用；界面上不显示。 */
    public String label() {
        return this.label;
    }

    public int minStrength() {
        return this.minStrength;
    }

    /** 事件冲击乘数：小公司 1.8 倍，龙头只有 0.78 倍。 */
    public double impactScale() {
        return this.impactScale;
    }

    /** 被抽中当新闻主角的相对权重。 */
    public int newsWeight() {
        return this.newsWeight;
    }

    /** 一次「体检」里被淘汰的基础概率。 */
    public double delistChance() {
        return this.delistChance;
    }

    /** 按实力值找档位；实力值到顶就是龙头。 */
    public static CompanyTier of(int strength) {
        CompanyTier result = SMALL;
        for (CompanyTier tier : values()) {
            if (strength >= tier.minStrength) {
                result = tier;
            }
        }
        return result;
    }

    /**
     * 有专门画图标的「老牌公司」：默认至少是大公司，实力值够高可以变成龙头。
     * 这样八家老公司不会被一次小事故打成中小公司。
     */
    public static CompanyTier forFlagship(int strength) {
        return strength >= LEADER.minStrength ? LEADER : LARGE;
    }

    public CompanyTier next() {
        int index = ordinal() + 1;
        return index < values().length ? values()[index] : this;
    }

    public CompanyTier previous() {
        int index = ordinal() - 1;
        return index >= 0 ? values()[index] : this;
    }
}
