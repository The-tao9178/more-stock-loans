package cn.blockforge.generated.morestockloans.logic;

import net.minecraft.network.chat.Component;

/**
 * 放贷方名字的显示规则。
 *
 * <p>银行合同里存的是语言键（{@code gui.more_stock_loans.bank.village}），玩家合同里存的是玩家名。
 * 直接对玩家名做 {@code Component.translatable} 有两个坑：名字里有 {@code %} 会因为格式化出错，
 * 而且翻译键找不到时行为也不一样。这里按前缀区分：像键的当键，其余一律当纯文字。
 */
public final class LoanNames {
    private LoanNames() {
    }

    public static Component of(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Component.literal("");
        }
        if (raw.startsWith("gui.") || raw.startsWith("message.") || raw.startsWith("item.")
                || raw.startsWith("app.")) {
            return Component.translatable(raw);
        }
        return Component.literal(raw);
    }
}
