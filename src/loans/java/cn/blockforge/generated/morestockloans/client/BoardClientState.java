package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.net.BoardPayload;

/**
 * 客户端手里最近一份「行情版」报价。
 *
 * <p>报纸的行情页、手机里同一个页面都读这一份，保证「现价 / 持仓 / 成本」这几处显示的是同一份数据。
 * {@link #revision()} 是自增号：界面靠它判断要不要重算排好序的行。
 *
 * <p>没有报价（还没拉过、断线）时所有查询都返回 null / 0，界面显示「—」，
 * 不会出现空指针，也不会显示上一局的旧价格。
 */
public final class BoardClientState {
    private static volatile BoardPayload payload;
    private static volatile long revision;

    private BoardClientState() {
    }

    public static void update(BoardPayload next) {
        if (next == null) {
            return;
        }
        if (next.equals(payload)) {
            return;
        }
        payload = next;
        revision = revision + 1L;
    }

    public static void reset() {
        payload = null;
        revision = revision + 1L;
    }

    public static BoardPayload payload() {
        return payload;
    }

    public static long revision() {
        return revision;
    }

    public static long balance() {
        BoardPayload current = payload;
        return current == null ? 0L : current.balance();
    }

    /** 某只股票的报价；没有返回 null。 */
    public static BoardPayload.Row row(String stockId) {
        BoardPayload current = payload;
        return current == null || stockId == null ? null : current.rowOf(stockId);
    }
}
