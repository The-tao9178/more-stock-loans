package cn.blockforge.generated.morestockloans.data;

import net.minecraft.nbt.CompoundTag;

import java.util.UUID;

/**
 * 玩家之间的「挂单」——现在两个方向都能挂：
 *
 * <pre>
 *   LEND   放贷单：我手里有钱，挂出来「可借 1000 EMC、日息 1%、7 天」。
 *   BORROW 借款需求：我想借钱，挂出来「我要借 1000 EMC，愿意付日息 1%、7 天」。
 * </pre>
 *
 * <p>挂单本身不占任何人的钱、也不产生负债，只是挂在市场上的一张「报价」。
 * 只有对方点了成交（接受 / 出借）的那一瞬间才真正过钱：放贷方钱包扣本金、
 * 借款方进现金，然后在存档里生成一份 {@link LoanContract}。
 *
 * <p><b>定向还是公开</b>：{@link #targetId()} 为空 = 公开挂单，谁都能接；
 * 不为空 = 只发给这个玩家的定向单（界面上只有他看到「接受/出借」）。
 * 这就是需求里「借款不用输入玩家全名，搜一下点名字就能找到人」的那个「点名」。
 *
 * <p><b>期限可以面议</b>：{@link #termDays()} 为 0 表示挂单方不限期限，
 * 成交时由接受方用自己的「天数」输入框定（服务端会再夹一遍范围）。
 */
public final class PlayerOffer {
    /** 挂的是哪一边。 */
    public enum Side { LEND, BORROW }

    private final UUID id;
    private final Side side;
    /** 发布人：LEND 是放贷方，BORROW 是借款方。 */
    private final UUID ownerId;
    private final String ownerName;
    /** 定向对象：LEND 是借款人，BORROW 是放贷人；null/空 = 公开挂单。 */
    private final UUID targetId;
    private final String targetName;
    private final long principal;
    private final double dailyRate;
    private final int termDays;
    private final LoanMode mode;
    private final double lateRate;
    private final int graceDays;
    private final long createdDay;
    /** 第几天之后作废。 */
    private final long expiresDay;

    public PlayerOffer(UUID id, Side side, UUID ownerId, String ownerName, UUID targetId, String targetName,
                       long principal, double dailyRate, int termDays, LoanMode mode, double lateRate,
                       int graceDays, long createdDay) {
        this.id = id;
        this.side = side == null ? Side.LEND : side;
        this.ownerId = ownerId;
        this.ownerName = ownerName == null ? "" : ownerName;
        this.targetId = targetId;
        this.targetName = targetName == null ? "" : targetName;
        this.principal = LoanLimits.clampPrincipal(principal);
        this.dailyRate = LoanLimits.clampPlayerRate(dailyRate);
        this.termDays = LoanLimits.clampOfferTermDays(termDays);
        this.mode = mode == null ? LoanMode.BULLET : mode;
        this.lateRate = LoanLimits.clampLateRate(lateRate);
        this.graceDays = LoanLimits.clampGraceDays(graceDays);
        this.createdDay = Math.max(0L, createdDay);
        this.expiresDay = this.createdDay + LoanLimits.OFFER_LIFETIME_DAYS;
    }

    public UUID id() {
        return this.id;
    }

    public Side side() {
        return this.side;
    }

    /** 这张单子是放贷方挂的（true）还是借款方挂的（false）。 */
    public boolean lending() {
        return this.side == Side.LEND;
    }

    public UUID ownerId() {
        return this.ownerId;
    }

    public String ownerName() {
        return this.ownerName;
    }

    public UUID targetId() {
        return this.targetId;
    }

    public String targetName() {
        return this.targetName;
    }

    /** 有没有点名给某个玩家（定向单）。 */
    public boolean targeted() {
        return this.targetId != null;
    }

    public long principal() {
        return this.principal;
    }

    public double dailyRate() {
        return this.dailyRate;
    }

    public int termDays() {
        return this.termDays;
    }

    /** 期限面议（挂单时没填天数）。 */
    public boolean termFree() {
        return this.termDays <= 0;
    }

    public LoanMode mode() {
        return this.mode;
    }

    public double lateRate() {
        return this.lateRate;
    }

    public int graceDays() {
        return this.graceDays;
    }

    public long createdDay() {
        return this.createdDay;
    }

    public long expiresDay() {
        return this.expiresDay;
    }

    public boolean expired(long today) {
        return today > this.expiresDay;
    }

    /** 这个人能不能看见这张单子：公开的全部能看，定向的只有发起人和目标能看。 */
    public boolean visibleTo(UUID viewer) {
        if (viewer == null) {
            return false;
        }
        if (!this.targeted()) {
            return true;
        }
        return viewer.equals(this.ownerId) || viewer.equals(this.targetId);
    }

    /** 这张单子是不是「点名发给我的」。 */
    public boolean incomingFor(UUID viewer) {
        return viewer != null && this.targeted() && viewer.equals(this.targetId);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("id", this.id.toString());
        tag.putString("side", this.side.name());
        tag.putString("ownerId", this.ownerId.toString());
        tag.putString("ownerName", this.ownerName);
        tag.putString("targetId", this.targetId == null ? "" : this.targetId.toString());
        tag.putString("targetName", this.targetName);
        tag.putLong("principal", this.principal);
        tag.putDouble("rate", this.dailyRate);
        tag.putInt("term", this.termDays);
        tag.putString("mode", this.mode.name());
        tag.putDouble("lateRate", this.lateRate);
        tag.putInt("grace", this.graceDays);
        tag.putLong("created", this.createdDay);
        return tag;
    }

    public static PlayerOffer load(CompoundTag tag) {
        UUID id = uuid(tag.getString("id"));
        if (id == null) {
            return null;
        }
        LoanMode mode;
        try {
            mode = LoanMode.valueOf(tag.getString("mode"));
        } catch (IllegalArgumentException exception) {
            mode = LoanMode.BULLET;
        }
        // 老存档（升级前只有「放贷方 → 借款方」一种）：按定向放贷单读回来，
        // 免得升级那一刻挂着的报价全变成坏数据。反正它们最多几天就过期了。
        if (!tag.contains("side")) {
            UUID lenderId = uuid(tag.getString("lenderId"));
            UUID borrowerId = uuid(tag.getString("borrowerId"));
            if (lenderId == null) {
                return null;
            }
            return new PlayerOffer(id, Side.LEND, lenderId, tag.getString("lenderName"), borrowerId,
                    tag.getString("borrowerName"), tag.getLong("principal"), tag.getDouble("rate"),
                    tag.getInt("term"), mode, tag.getDouble("lateRate"), tag.getInt("grace"),
                    tag.getLong("created"));
        }
        Side side;
        try {
            side = Side.valueOf(tag.getString("side"));
        } catch (IllegalArgumentException exception) {
            side = Side.LEND;
        }
        UUID ownerId = uuid(tag.getString("ownerId"));
        UUID targetId = uuid(tag.getString("targetId"));
        if (ownerId == null) {
            return null;
        }
        return new PlayerOffer(id, side, ownerId, tag.getString("ownerName"), targetId,
                tag.getString("targetName"), tag.getLong("principal"), tag.getDouble("rate"),
                tag.getInt("term"), mode, tag.getDouble("lateRate"), tag.getInt("grace"),
                tag.getLong("created"));
    }

    private static UUID uuid(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }
}
