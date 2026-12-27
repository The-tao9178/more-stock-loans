package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.logic.LiquidationLine;
import cn.blockforge.generated.morestockloans.net.LoanSnapshotPayload;

/**
 * 客户端手里最近一份贷款快照。
 *
 * <p>所有贷款相关的界面（贷款系统界面、主模组界面上补的「(-欠款)」）都只读这一份数据，
 * 保证「余额显示」只有一套规则、一个数字来源。
 *
 * <p>{@link #revision()} 是个自增号：主模组的界面有自己的文字缓存，贷款数字一变，
 * Mixin 靠它把缓存作废重算，避免每帧都重新拼字符串。
 */
public final class LoanClientState {
    private static volatile LoanSnapshotPayload snapshot;
    private static volatile long revision;

    private LoanClientState() {
    }

    public static void update(LoanSnapshotPayload payload) {
        if (payload == null) {
            return;
        }
        // 强平线跟着快照走：主模组的股票详情页、买入前的爆仓判断都读这个静态值。
        // 放在「有没有变化」的判断之前：哪怕这份快照和上一份一样，也顺手校准一次（一次比较而已）。
        LiquidationLine.set(payload.liquidationPercent() / 100.0D);
        // 内容和上一份一模一样就别刷新了：界面不用整块重建，主模组那边补的「(-欠款)」文字缓存也不用作废。
        // 自己操作完服务器回的那份，经常和刚刚推下来的一模一样（实时刷新也会推一份），这一句就把重复的活全免了。
        if (payload.equals(snapshot)) {
            return;
        }
        snapshot = payload;
        revision = revision + 1L;
    }

    public static LoanSnapshotPayload snapshot() {
        return snapshot;
    }

    public static long revision() {
        return revision;
    }

    /** 还欠多少（界面显示用；没有数据就是 0）。 */
    public static long debt() {
        LoanSnapshotPayload current = snapshot;
        return current == null ? 0L : current.debt();
    }

    /** 现金：优先用贷款快照里的（服务器算的），没有再退回 0。 */
    public static long cash() {
        LoanSnapshotPayload current = snapshot;
        return current == null ? 0L : current.cash();
    }
}
