package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;

/**
 * 一家公司的全部可变状态：人事 + 挂牌资料 + 隐藏的「体质」。
 *
 * <p>对象只在服务器上改，跟着存档保存；客户端只收一份只读快照。
 *
 * <p>三个部分：
 * <ul>
 *   <li><b>人事</b>：现任 CEO、上一任、高管团队、上次换人是第几天。CEO 为空串表示暂时空缺；</li>
 *   <li><b>挂牌资料</b>：名字、代码、行业、发行价、总股本、上市/成立日、还在不在交易。
 *       八家老公司的名字走语言键（{@code name} 为空），新公司存随机生成的名字；</li>
 *   <li><b>体质</b>（{@code strength}）：0~100 的实力值，事件利好会涨、利空会跌，
 *       跨过阈值自动升降级（见 {@link CompanyTier}）。这个数字不对玩家显示。</li>
 * </ul>
 */
public final class CompanyState {
    private final String stockId;
    private String ceo;
    private String previousCeo;
    private String team;
    private long ceoChangedDay;

    private String name;
    private String symbol;
    private String sectorId;
    private String itemId;
    private boolean listed;
    private long foundedDay;
    private double basePrice;
    private long totalShares;
    private int strength;
    private String founder;
    /** 上市时摸奖抽中的图标风格下标（本行业风格池里的第几套）；-1 表示老存档没存。 */
    private int logoStyle = -1;
    /** CEO 空缺时，自动任命新 CEO 的 gameTime；-1 表示不空缺（或老存档未记录）。 */
    private long ceoVacantUntil = -1L;

    /** 新建时的最小构造：其他字段由工厂/读档填。 */
    public CompanyState(String stockId) {
        this.stockId = stockId == null ? "" : stockId;
        this.ceo = "";
        this.previousCeo = "";
        this.team = "";
        this.ceoChangedDay = 0L;
        this.name = "";
        this.symbol = "???";
        this.sectorId = "";
        this.itemId = "minecraft:paper";
        this.listed = true;
        this.foundedDay = 0L;
        this.basePrice = 1.0D;
        this.totalShares = 1000L;
        this.strength = 10;
        this.founder = "";
        this.logoStyle = -1;
        this.ceoVacantUntil = -1L;
    }

    /** 八家老公司：直接照主模组的股票定义建档案。 */
    public static CompanyState flagship(StockDefinition definition, String symbol, String sectorId, long day) {
        CompanyState state = new CompanyState(definition.id());
        state.symbol = symbol;
        state.sectorId = sectorId;
        state.itemId = definition.itemId();
        state.basePrice = definition.basePrice();
        state.totalShares = definition.totalShares();
        state.listed = true;
        state.foundedDay = day;
        // 老公司默认就是「大公司」体质：80 分左右，跌一点也不会掉出大公司档
        state.strength = 74;
        return state;
    }

    public String stockId() {
        return this.stockId;
    }

    public String name() {
        return this.name;
    }

    public String symbol() {
        return this.symbol;
    }

    public String sectorId() {
        return this.sectorId;
    }

    public String itemId() {
        return this.itemId;
    }

    public boolean listed() {
        return this.listed;
    }

    public long foundedDay() {
        return this.foundedDay;
    }

    public double basePrice() {
        return this.basePrice;
    }

    public long totalShares() {
        return this.totalShares;
    }

    public int strength() {
        return this.strength;
    }

    public String founder() {
        return this.founder;
    }

    /** 图标风格下标；-1 表示没有抽过（老公司 / 老存档），画的时候按代码算一个固定的。 */
    public int logoStyle() {
        return this.logoStyle;
    }

    public void setLogoStyle(int logoStyle) {
        this.logoStyle = logoStyle;
    }

    public String ceo() {
        return this.ceo;
    }

    public String previousCeo() {
        return this.previousCeo;
    }

    public String team() {
        return this.team;
    }

    public long ceoChangedDay() {
        return this.ceoChangedDay;
    }

    /** CEO 空缺到期时间（gameTime）；小于 0 表示当前不处于空档期。 */
    public long ceoVacantUntil() {
        return this.ceoVacantUntil;
    }

    public void setCeoVacantUntil(long untilTick) {
        this.ceoVacantUntil = untilTick;
    }

    /** 当前 CEO 是否空缺。 */
    public boolean ceoVacant() {
        return this.ceo == null || this.ceo.isBlank();
    }

    /** 这家公司的体质级别；有专门画图标的老公司至少是大公司。 */
    public CompanyTier tier() {
        return Companies.flagship(this.stockId)
                ? CompanyTier.forFlagship(this.strength)
                : CompanyTier.of(this.strength);
    }

    public StockDefinition definition() {
        return new StockDefinition(this.stockId, this.itemId, this.basePrice, this.totalShares);
    }

    /** 客户端展示用的只读资料（和服务器同一份字段）。 */
    public Companies.Info info() {
        return new Companies.Info(this.stockId, this.name, this.symbol, this.sectorId,
                this.listed, Companies.flagship(this.stockId), this.basePrice, this.totalShares,
                this.itemId, this.logoStyle);
    }

    // ------------------------------------------------------------------ 体质

    /** 事件冲击对实力值的影响：利好多、利空少，长期看公司会慢慢长大。 */
    public void addStrength(int delta) {
        this.strength = Math.max(0, Math.min(100, this.strength + delta));
    }

    /** 直接把实力值设成某个数（测试 / 股神面板里手改评级用），夹在 0~100。 */
    public void setStrengthValue(int value) {
        this.strength = Math.max(0, Math.min(100, value));
    }

    /** 一次「体质体检」之后调用：返回升降级后的新级别（日志用）。 */
    public CompanyTier refreshTier() {
        return tier();
    }

    // ------------------------------------------------------------------ 人事

    /** 换 CEO：旧名字记进档案，新名字立刻生效。从「空缺」补人时保留更早的那位前任。 */
    public void replaceCeo(String next, long day) {
        if (!this.ceo.isEmpty()) {
            this.previousCeo = this.ceo;
        }
        this.ceo = next == null ? "" : next;
        this.ceoChangedDay = day;
        // 新 CEO 到任，空档期结束
        this.ceoVacantUntil = -1L;
    }

    /** 被对手挖走：CEO 暂时空缺（旧名字仍然留在档案里）；空档期时长由生命周期那边算。 */
    public void vacateCeo(long day) {
        vacateCeo(day, -1L);
    }

    /** 进入 CEO 空档期，并在 {@code untilTick} 自动物色继任者。 */
    public void vacateCeo(long day, long untilTick) {
        if (!this.ceo.isEmpty()) {
            this.previousCeo = this.ceo;
        }
        this.ceo = "";
        this.ceoChangedDay = day;
        this.ceoVacantUntil = untilTick;
    }

    /**
     * 旧 CEO 回锅重新上任（参考现实里创始人/老将回归）。
     * 当前这位（如果还在）记进前任档案，避免「前任」和现任同名导致回归事件重复触发。
     *
     * @return 有没有可回归的旧 CEO
     */
    public boolean restoreFormerCeo(long day) {
        String old = this.previousCeo == null ? "" : this.previousCeo;
        if (old.isBlank() || old.equals(this.ceo)) {
            return false;
        }
        this.previousCeo = this.ceo;
        this.ceo = old;
        this.ceoChangedDay = day;
        this.ceoVacantUntil = -1L;
        return true;
    }

    public void setTeam(String team) {
        this.team = team == null ? "" : team;
    }

    // ------------------------------------------------------------------ 挂牌资料

    public void setListing(String name, String symbol, String sectorId, String itemId,
                           double basePrice, long totalShares, long foundedDay, String founder) {
        this.name = name == null ? "" : name;
        this.symbol = symbol == null ? "???" : symbol;
        this.sectorId = sectorId == null ? "" : sectorId;
        this.itemId = itemId == null ? "minecraft:paper" : itemId;
        this.basePrice = basePrice > 0.0D ? basePrice : 1.0D;
        this.totalShares = Math.max(1L, totalShares);
        this.foundedDay = foundedDay;
        this.founder = founder == null ? "" : founder;
        this.listed = true;
    }

    /**
     * 只更新发行价（老存档的八家老公司价格迁移用）：不动名字、行业、股本这些字段。
     */
    public void updateBasePrice(double basePrice) {
        if (basePrice > 0.0D && Double.isFinite(basePrice)) {
            this.basePrice = basePrice;
        }
    }

    public void delist() {
        this.listed = false;
    }

    /** 重新上市（重新挂牌交易，经营档案延续）。 */
    public void relist() {
        this.listed = true;
    }

    /** 读档用：把字段原样装回去（缺的字段按默认值处理，老存档也能读）。 */
    public void restore(String ceo, String previousCeo, String team, long ceoChangedDay,
                        String name, String symbol, String sectorId, String itemId,
                        boolean listed, long foundedDay, double basePrice, long totalShares,
                        int strength, String founder, int logoStyle) {
        restore(ceo, previousCeo, team, ceoChangedDay, name, symbol, sectorId, itemId,
                listed, foundedDay, basePrice, totalShares, strength, founder, logoStyle, -1L);
    }

    /** 读档用（带 CEO 空档期到期时间）。 */
    public void restore(String ceo, String previousCeo, String team, long ceoChangedDay,
                        String name, String symbol, String sectorId, String itemId,
                        boolean listed, long foundedDay, double basePrice, long totalShares,
                        int strength, String founder, int logoStyle, long ceoVacantUntil) {
        this.ceo = ceo == null ? "" : ceo;
        this.previousCeo = previousCeo == null ? "" : previousCeo;
        this.team = team == null ? "" : team;
        this.ceoChangedDay = ceoChangedDay;
        this.name = name == null ? "" : name;
        this.symbol = symbol == null || symbol.isEmpty() ? "???" : symbol;
        this.sectorId = sectorId == null ? "" : sectorId;
        this.itemId = itemId == null || itemId.isEmpty() ? "minecraft:paper" : itemId;
        this.listed = listed;
        this.foundedDay = foundedDay;
        this.basePrice = basePrice > 0.0D ? basePrice : 1.0D;
        this.totalShares = Math.max(1L, totalShares);
        this.strength = Math.max(0, Math.min(100, strength));
        this.founder = founder == null ? "" : founder;
        this.logoStyle = logoStyle;
        this.ceoVacantUntil = ceoVacantUntil;
    }
}
