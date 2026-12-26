package cn.blockforge.generated.morestockloans.data;

import com.google.gson.JsonObject;

/**
 * 一家虚拟银行的放贷规则。整份规则从数据包 JSON 读，不在代码里写死：
 * 以后要加银行（或者改某家银行的利率），只要往 {@code data/<命名空间>/loans/banks/} 丢一个 json。
 *
 * <p>字段（都写在 json 里）：
 * <pre>
 *   name                    显示名，写语言键（如 "gui.more_stock_loans.bank.village"）
 *   rate_per_day            每天利率（0.003 = 每天 0.3%）
 *   late_rate_per_day       逾期后每天的罚息
 *   term_days               期限（游戏日）
 *   min_amount / max_amount 单笔额度范围
 *   max_active              同一个人在这家银行最多同时背几笔
 *   grace_days              逾期多少天后判违约
 *   liquidation_on_default  违约时要不要调主模组的强制平仓
 *   mode                    "bullet"（到期一次还清）或 "daily"（每天还一点）
 * </pre>
 *
 * <p>读进来的时候所有数字都会被 {@link LoanLimits} 夹一遍：数据包写错了也不会把经济系统玩坏。
 */
public record BankDefinition(
        String id,
        String nameKey,
        double ratePerDay,
        double lateRatePerDay,
        int termDays,
        long minAmount,
        long maxAmount,
        int maxActive,
        int graceDays,
        boolean liquidationOnDefault,
        LoanMode mode) {

    /** json 里缺字段时用的保守默认值（不是业务规则，只是「读不出来别崩」）。 */
    public static BankDefinition fromJson(String id, JsonObject json) {
        String name = getString(json, "name", "gui.more_stock_loans.bank.unknown");
        double rate = LoanLimits.clampBankRate(getDouble(json, "rate_per_day", 0.005D));
        double late = LoanLimits.clampLateRate(getDouble(json, "late_rate_per_day", 0.01D));
        int term = LoanLimits.clampTermDays(getInt(json, "term_days", 14));
        long min = Math.max(LoanLimits.MIN_PRINCIPAL, getLong(json, "min_amount", 500L));
        long max = LoanLimits.clampPrincipal(getLong(json, "max_amount", 20_000L));
        if (max < min) {
            long swap = max;
            max = min;
            min = swap;
        }
        int maxActive = Math.max(1, Math.min(LoanLimits.MAX_ACTIVE_LOANS, getInt(json, "max_active", 1)));
        int grace = LoanLimits.clampGraceDays(getInt(json, "grace_days", 3));
        boolean liquidation = getBoolean(json, "liquidation_on_default", false);
        LoanMode mode = LoanMode.byName(getString(json, "mode", "bullet"));
        return new BankDefinition(id, name, rate, late, term, min, max, maxActive, grace, liquidation, mode);
    }

    private static String getString(JsonObject json, String key, String fallback) {
        return json.has(key) && json.get(key).isJsonPrimitive() ? json.get(key).getAsString() : fallback;
    }

    private static double getDouble(JsonObject json, String key, double fallback) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return json.get(key).getAsDouble();
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    private static int getInt(JsonObject json, String key, int fallback) {
        return (int) getLong(json, key, fallback);
    }

    private static long getLong(JsonObject json, String key, long fallback) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return json.get(key).getAsLong();
        } catch (RuntimeException exception) {
            return fallback;
        }
    }

    private static boolean getBoolean(JsonObject json, String key, boolean fallback) {
        if (!json.has(key) || !json.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return json.get(key).getAsBoolean();
        } catch (RuntimeException exception) {
            return fallback;
        }
    }
}
