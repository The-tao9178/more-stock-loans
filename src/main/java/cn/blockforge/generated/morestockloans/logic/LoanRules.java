package cn.blockforge.generated.morestockloans.logic;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.GameRules;

/**
 * 附属模组自己的两条游戏规则（世界创建时就有了，老存档读档时自动补上默认值）。
 *
 * <pre>
 *   loanDisableRefund   删掉「未成年退款」：设置页按钮消失、/stock refund 直接拒绝。
 *                       默认 false（保留退款），给怕把服务器玩崩的房主一个总开关。
 *   loanMortgage        贷款抵押机制：想借钱得先有抵押物（持仓市值 + 手头现金），
 *                       不能无限加杠杆。默认 true（开着，更接近现实）。
 * </pre>
 *
 * <p>这两条都用标准的 {@link GameRules#register} 注册，所以游戏自带的
 * {@code /gamerule loanDisableRefund true} 就能改；为了新手看得懂，
 * 另外还提供 {@code /loans rules ...}（见 {@code LoanCommands}）。
 *
 * <p>为什么放在静态字段里：游戏在创建世界/读档时会把所有规则实例化一遍，
 * 只要类在被用到之前加载过（{@code MoreStockLoans} 构造器里调了 {@link #bootstrap()}），
 * 新规则就一定会出现在世界里，不需要 Mixin 织进 GameRules。
 */
public final class LoanRules {
    /** 删掉未成年退款。 */
    public static final GameRules.Key<GameRules.BooleanValue> DISABLE_REFUND =
            register("loanDisableRefund", false);
    /** 贷款抵押机制（默认开）。 */
    public static final GameRules.Key<GameRules.BooleanValue> MORTGAGE =
            register("loanMortgage", true);

    private LoanRules() {
    }

    /** 空方法：只是让这个类在服务器/客户端启动时完成加载与注册。 */
    public static void bootstrap() {
        // 规则名也在这里念一遍，方便排查「有没有注册上」
        MoreStockLoans.LOGGER.debug("[更多炒股] 游戏规则已注册：loanDisableRefund / loanMortgage");
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static GameRules.Key<GameRules.BooleanValue> register(String name, boolean defaultValue) {
        try {
            return (GameRules.Key<GameRules.BooleanValue>) (GameRules.Key) GameRules.register(
                    name, GameRules.Category.MISC, GameRules.BooleanValue.create(defaultValue));
        } catch (RuntimeException exception) {
            // 真出问题（比如规则名被别的模组占了）也不能让游戏起不来：退化成「永远用默认值」
            MoreStockLoans.LOGGER.warn("[更多炒股] 游戏规则 {} 注册失败：{}", name, exception.toString());
            return null;
        }
    }

    /** 未成年退款是不是被规则关掉了。 */
    /** 规则有没有注册成功（客户端/服务端都可能没加载到，读的时候要防一手）。 */
    public static boolean registered() {
        return DISABLE_REFUND != null && MORTGAGE != null;
    }

    public static boolean refundDisabled(MinecraftServer server) {
        return server != null && refundDisabled(server.getGameRules());
    }

    public static boolean refundDisabled(GameRules rules) {
        if (DISABLE_REFUND == null || rules == null) {
            return false;
        }
        try {
            return rules.getBoolean(DISABLE_REFUND);
        } catch (RuntimeException exception) {
            // 这个世界是在规则注册之前创建的（比如客户端还没同步到）：按默认值处理，别崩
            return false;
        }
    }

    /** 抵押机制是不是开着（默认开；读不到时也按开处理）。 */
    public static boolean mortgageEnabled(GameRules rules) {
        if (MORTGAGE == null || rules == null) {
            return true;
        }
        try {
            return rules.getBoolean(MORTGAGE);
        } catch (RuntimeException exception) {
            return true;
        }
    }

    public static boolean mortgageEnabled(MinecraftServer server) {
        return server == null || mortgageEnabled(server.getGameRules());
    }

    /** 改一条规则，返回改完以后的值。 */
    public static boolean set(MinecraftServer server, GameRules.Key<GameRules.BooleanValue> key, boolean value) {
        if (server == null || key == null) {
            return value;
        }
        GameRules rules = server.getGameRules();
        try {
            GameRules.Value rule = rules.getRule(key);
            if (rule instanceof GameRules.BooleanValue booleanValue) {
                booleanValue.set(value, server);
            }
            return rules.getBoolean(key);
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.warn("[更多炒股] 规则设置失败：{}", exception.toString());
            return value;
        }
    }

    /** 抵押率：抵押物能借到多少钱（50%，和现实里的股票质押率接近）。 */
    public static final double MORTGAGE_RATIO = 0.5D;
}
