package cn.blockforge.generated.morestockloans.market;

/**
 * 一条「事件股价」事件的定义。
 *
 * <p>字段含义和事件表一一对应：
 * <ul>
 *   <li>{@code id}：事件编号，语言文件里的正文键是 {@code news.more_stock_loans.event.<id>}；</li>
 *   <li>{@code category}：人事 / 产品 / 财务 / 公关 / 板块 / 上市退市，报纸上用来分类；</li>
 *   <li>{@code direction}：利好还是利空；</li>
 *   <li>{@code magnitude}：影响幅度（小 / 中 / 大 / 极大），决定股价跳多少；</li>
 *   <li>{@code weight}：抽中的权重，沿用事件表里的概率数字；</li>
 *   <li>{@code marketWide}：true 表示全市场一起受影响（政策、经济危机这种）；</li>
 *   <li>{@code sector}：不为空时，这条新闻只跟某个行业有关（煤价、棉花、流量分成……）；</li>
 *   <li>{@code sectorWide}：配合 {@code sector}，true 表示整个板块一起动，false 表示抽中板块里的一家；</li>
 *   <li>{@code special}：需要额外动作的事件（挖高管、自立门户、被收购退市……）；</li>
 *   <li>{@code genre}：报道体裁（快讯 / 消息 / 通讯 / 评论 / 简讯），报纸按它排版。</li>
 * </ul>
 */
public record MarketEvent(String id, Category category, Direction direction, Magnitude magnitude,
                          int weight, boolean marketWide, String sector, boolean sectorWide,
                          Special special, Genre genre) {

    public enum Category {
        HR("hr"), PRODUCT("product"), FINANCE("finance"), PR("pr"), FUN("fun"),
        SECTOR("sector"), LISTING("listing");

        private final String key;

        Category(String key) {
            this.key = key;
        }

        public String langKey() {
            return "news.more_stock_loans.cat." + this.key;
        }
    }

    public enum Direction {
        BULL, BEAR
    }

    /** 需要额外动作的特殊事件。 */
    public enum Special {
        /** 普通事件：只改股价。 */
        NONE,
        /** 挖角：只能从同行业的对手那里挖，被挖的一方 CEO 空缺。 */
        POACH,
        /** 自立门户：CEO 或项目总监离职，出去创办一家新公司。 */
        SPINOFF,
        /** 被溢价收购、私有化退市：只对可以退市的新公司生效。 */
        BUYOUT,
        /** 审计/退市警告：小公司会被追加一次退市判定。 */
        DELIST_RISK,
        /** 旧 CEO 回归重新上任（要求档案里有前任且和现任不同）。 */
        RETURN_CEO,
        /** 公司正处在 CEO 空档期（只对空缺中的公司生效）。 */
        VACANCY,
        /** 已退市公司重新挂牌上市。 */
        RELIST,
        /** 被顶替的旧 CEO 被其它公司挖走、重新出山（旧东家会吃一条连带利空）。 */
        POACH_FORMER
    }

    /** 报道体裁。 */
    public enum Genre {
        FLASH("flash"), REPORT("report"), FEATURE("feature"), COMMENT("comment"), BRIEF("brief");

        private final String key;

        Genre(String key) {
            this.key = key;
        }

        public String langKey() {
            return "news.more_stock_loans.genre." + this.key;
        }
    }

    /**
     * 影响幅度 → 股价跳动的百分比。
     * 数值参考事件表：小 1.2%、中 3%、大 6%、极大 10%。
     * 真正的跳幅还会上下浮动 15%，再乘公司体质系数（小公司跳得更凶）。
     */
    public enum Magnitude {
        SMALL(0.012D), MEDIUM(0.03D), LARGE(0.06D), HUGE(0.10D);

        private final double percent;

        Magnitude(double percent) {
            this.percent = percent;
        }

        public double percent() {
            return this.percent;
        }

        /** 对「体质」的影响：大消息让小公司长大或者伤得更重。 */
        public int strengthDelta() {
            return switch (this) {
                case SMALL -> 2;
                case MEDIUM -> 4;
                case LARGE -> 7;
                case HUGE -> 12;
            };
        }
    }

    /** 带正负号的冲击比例：利好是正数，利空是负数。 */
    public double signedPercent() {
        double base = this.magnitude.percent();
        return this.direction == Direction.BULL ? base : -base;
    }

    /** 只跟某个行业有关的新闻（含板块新闻）。 */
    public boolean sectorBound() {
        return this.sector != null && !this.sector.isEmpty();
    }

    /**
     * 这条新闻能不能落到这家公司头上：板块新闻要求行业对得上，
     * 收购退市只对新公司生效，其余不挑公司。
     */
    public boolean appliesTo(CompanyState state) {
        if (state == null) {
            return false;
        }
        if (special == Special.RELIST) {
            return !state.listed() && !Companies.flagship(state.stockId());
        }
        if (!state.listed()) {
            return false;
        }
        if (sectorBound() && !sector.equals(state.sectorId())) {
            return false;
        }
        if (special == Special.BUYOUT && Companies.flagship(state.stockId())) {
            return false;
        }
        if (special == Special.RETURN_CEO) {
            String prev = state.previousCeo();
            return !state.ceoVacant() && prev != null && !prev.isBlank() && !prev.equals(state.ceo());
        }
        if (special == Special.VACANCY) {
            return state.ceoVacant();
        }
        if (special == Special.POACH_FORMER) {
            // 旧帅再就业：这家公司档案里得留着一位「已经不在这里当 CEO」的前任
            String prev = state.previousCeo();
            return state.listed() && prev != null && !prev.isBlank() && !prev.equals(state.ceo());
        }
        // 「CEO 离职 / 新任 CEO」类事件不能落在本来就空缺的公司上
        if ("hr_01".equals(id) || "hr_03".equals(id) || "hr_06".equals(id)
                || "hr_10".equals(id) || "hr_12".equals(id)) {
            return !state.ceoVacant();
        }
        return true;
    }
}
