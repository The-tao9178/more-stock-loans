package cn.blockforge.generated.morestockloans.data;

import net.minecraft.nbt.CompoundTag;

/**
 * 一家「活着的」银行：名字 + 一组放贷规则 + 什么时候开业、什么时候倒闭。
 *
 * <p>为什么不是直接读数据包：数据包里的银行是「模板」（快闪钱庄、城市商业银行……），
 * 数量固定、名字固定。想让银行像现实里一样又多又换，就得在世界存档里存一份
 * 「这一局现在有哪些银行」——由模板随机生成、可以倒闭、倒闭以后还能开新的。
 * 名字也在这里，是从 {@code logic.BankCatalog} 的几个名字池里抽的，不会重名。
 *
 * <p>合同里存的是银行名字本身（语言键或字面名字），所以银行倒闭以后，
 * 老玩家手里那些合同照样能显示「欠哪家银行」，不受影响。
 */
public final class DynamicBank {
    /** 存档里表示「还在营业」的倒闭日。 */
    public static final long OPEN = Long.MIN_VALUE;

    private final String id;
    private final String name;
    /** 规则来自哪个模板（数据包 id 或内置模板名），只用来排查和恢复默认值。 */
    private final String template;
    private double ratePerDay;
    private final double lateRatePerDay;
    private final int termDays;
    private final long minAmount;
    private final long maxAmount;
    private final int maxActive;
    private final int graceDays;
    private final boolean liquidationOnDefault;
    private final LoanMode mode;
    private final long openedDay;
    /** 房主/管理员亲手开的银行：系统每天那次随机倒闭不会碰它。 */
    private final boolean manual;
    private long closedDay = OPEN;

    public DynamicBank(String id, String name, String template, BankDefinition rule, LoanMode mode, long openedDay) {
        this(id, name, template, rule, mode, openedDay, false);
    }

    public DynamicBank(String id, String name, String template, BankDefinition rule, LoanMode mode, long openedDay,
                       boolean manual) {
        this.id = id;
        this.name = name;
        this.template = template;
        this.ratePerDay = rule.ratePerDay();
        this.lateRatePerDay = rule.lateRatePerDay();
        this.termDays = rule.termDays();
        this.minAmount = rule.minAmount();
        this.maxAmount = rule.maxAmount();
        this.maxActive = rule.maxActive();
        this.graceDays = rule.graceDays();
        this.liquidationOnDefault = rule.liquidationOnDefault();
        this.mode = mode == null ? LoanMode.BULLET : mode;
        this.openedDay = Math.max(0L, openedDay);
        this.manual = manual;
    }

    private DynamicBank(CompoundTag tag) {
        this.id = tag.getString("id");
        this.name = tag.getString("name");
        this.template = tag.getString("template");
        this.ratePerDay = tag.getDouble("rate");
        this.lateRatePerDay = tag.getDouble("late");
        this.termDays = tag.getInt("term");
        this.minAmount = tag.getLong("min");
        this.maxAmount = tag.getLong("max");
        this.maxActive = tag.getInt("maxActive");
        this.graceDays = tag.getInt("grace");
        this.liquidationOnDefault = tag.getBoolean("liquid");
        this.mode = LoanMode.byName(tag.getString("mode"));
        this.openedDay = tag.getLong("opened");
        this.manual = tag.getBoolean("manual");
        this.closedDay = tag.contains("closed") ? tag.getLong("closed") : OPEN;
    }

    /** 这家银行现在生效的规则（还没叠房主的覆盖值，覆盖在 {@link BankRules} 里叠）。 */
    public BankDefinition definition() {
        return new BankDefinition(this.id, this.name, this.ratePerDay, this.lateRatePerDay,
                this.termDays, this.minAmount, this.maxAmount, this.maxActive, this.graceDays,
                this.liquidationOnDefault, this.mode);
    }

    public String id() {
        return this.id;
    }

    /** 显示名。字面名字（不是语言键）由 {@code LoanNames.of} 按纯文字显示。 */
    public String name() {
        return this.name;
    }

    public String template() {
        return this.template;
    }

    public LoanMode mode() {
        return this.mode;
    }

    public long openedDay() {
        return this.openedDay;
    }

    public long closedDay() {
        return this.closedDay;
    }

    public boolean open() {
        return this.closedDay == OPEN;
    }

    /** 这家银行是不是房主/管理员亲手开的（那种银行不让系统随机倒闭）。 */
    public boolean manual() {
        return this.manual;
    }

    /**
     * 调整放贷利率（银行「促销降息」或「缺钱加息」事件用）。
     * 只改之后新签的贷款，已经放出去的合同按签约时的利率走。
     */
    public void adjustRate(double newRate) {
        if (Double.isFinite(newRate) && newRate > 0.0D) {
            this.ratePerDay = newRate;
        }
    }

    /** 倒闭（一旦倒闭就不再营业，但老合同继续有效）。 */
    public void close(long day) {
        if (this.open()) {
            this.closedDay = day;
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", this.id);
        tag.putString("name", this.name);
        tag.putString("template", this.template);
        tag.putDouble("rate", this.ratePerDay);
        tag.putDouble("late", this.lateRatePerDay);
        tag.putInt("term", this.termDays);
        tag.putLong("min", this.minAmount);
        tag.putLong("max", this.maxAmount);
        tag.putInt("maxActive", this.maxActive);
        tag.putInt("grace", this.graceDays);
        tag.putBoolean("liquid", this.liquidationOnDefault);
        tag.putString("mode", this.mode.name());
        tag.putLong("opened", this.openedDay);
        tag.putLong("closed", this.closedDay);
        tag.putBoolean("manual", this.manual);
        return tag;
    }

    public static DynamicBank load(CompoundTag tag) {
        if (tag == null || tag.getString("id").isEmpty() || tag.getString("name").isEmpty()) {
            return null;
        }
        return new DynamicBank(tag);
    }
}
