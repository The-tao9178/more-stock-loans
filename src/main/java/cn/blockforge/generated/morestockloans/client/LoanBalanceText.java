package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.sharedstockexchange.market.MarketFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * 余额显示的唯一规则。
 *
 * <p>主模组原来直接把余额画出来。贷款系统上线后按需求改成：
 * <pre>
 *   1000 (-500)     现金 1000，还欠 500（还没到自动扣款，欠款用括号挂在旁边）
 *   1000            不欠钱，什么都不加
 *   -500（欠 500，已从余额扣除）   到期自动扣款把余额扣成负数，负数就是欠款
 *   -500（共欠 800，其中余额透支 500）  扣成负数后又有新合同欠款
 * </pre>
 * 主交易界面、设置页、贷款界面全部调这里，不各写各的。
 *
 * <p>负数那里特意换了一种说法：余额本身已经带一个负号，括号里就不再重复挂一个
 * 「(-500)」——否则玩家会看到「-500 (-500)」，分不清哪个是余额、哪个是欠款。
 */
public final class LoanBalanceText {
    private LoanBalanceText() {
    }

    /** 把「还欠多少」挂到一行已有的余额文字后面。不欠钱就原样返回。 */
    public static Component decorate(Component base, long cash, long loanDebt) {
        if (base == null) {
            return null;
        }
        long contractDebt = Math.max(0L, loanDebt);
        long overdraft = Math.max(-cash, 0L);
        long total = Math.min(Long.MAX_VALUE, contractDebt + overdraft);
        if (total <= 0L) {
            return base;
        }
        if (overdraft > 0L) {
            // 余额本身已经是负数：余额上的负号就是欠款，括号里只补充说明，不再叠第二个负号
            if (contractDebt <= 0L) {
                return base.copy().append(Component.translatable("gui.more_stock_loans.debt_overdraft",
                        MarketFormat.emc((double) overdraft)).withStyle(ChatFormatting.RED));
            }
            return base.copy().append(Component.translatable("gui.more_stock_loans.debt_overdraft_mixed",
                    MarketFormat.emc((double) total), MarketFormat.emc((double) overdraft))
                    .withStyle(ChatFormatting.RED));
        }
        // 余额还是正的，欠款用括号挂在旁边（需求：这一条不要改）
        return base.copy().append(Component.translatable("gui.more_stock_loans.debt_suffix",
                MarketFormat.emc((double) contractDebt)).withStyle(ChatFormatting.RED));
    }

    /** 给贷款界面自己用的一行现金 + 欠款。 */
    public static Component balanceLine(long cash, long loanDebt) {
        return decorate(Component.translatable("gui.more_stock_loans.cash", MarketFormat.emc((double) cash)),
                cash, loanDebt);
    }
}
