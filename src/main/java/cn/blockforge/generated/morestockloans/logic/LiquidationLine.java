package cn.blockforge.generated.morestockloans.logic;

import cn.blockforge.generated.morestockloans.data.LoanLimits;

/**
 * 全服「现在生效的强平线」（维持保证金比例）。
 *
 * <p>为什么要一个静态字段：强平线本来写死在主模组的 {@code MarketMath.maintenanceLine} 里
 * （持仓变现价值 × 10%）。那个方法是静态的，而且服务端每秒的强平巡查、客户端的股票详情页、
 * 买入前的「买完会不会当场爆仓」判断全都调它。附属不改主模组源码，只用
 * {@code MarketMathMixin} 在这个方法头上把 10% 换成这里的比例——
 * 于是「房主改了强平线」对上面每一条路都自动生效，不会出现「界面说 20%、服务器按 10% 平」。
 *
 * <p>两边的值怎么对上：
 * <ul>
 *   <li>服务器：{@link LoanManager#data} 每次取存档时把存档里的值同步进来，
 *       房主改完也会立刻更新；</li>
 *   <li>客户端：贷款快照里带着这个比例，{@code LoanClientState} 收到就更新
 *       （进世界时服务器就会推一份，所以不用打开界面也有）。</li>
 * </ul>
 * 单人游戏里客户端和服务端在同一个进程，两边写的是同一个值，不会打架。
 *
 * <p>开销：一次 volatile 读，比原来算一次乘法还便宜，放在每帧都跑的界面里也没问题。
 */
public final class LiquidationLine {
    /** 现在生效的强平线比例（0.05~0.5）。 */
    private static volatile double ratio = LoanLimits.DEFAULT_LIQUIDATION_RATIO;

    private LiquidationLine() {
    }

    /** 现在生效的强平线比例：0.1 = 权益跌破持仓的 10% 就强平。 */
    public static double ratio() {
        return ratio;
    }

    /** 设一个新的比例（会夹进 5%~50%）；值没变就什么都不做。 */
    public static void set(double value) {
        double applied = LoanLimits.clampLiquidationRatio(value);
        if (applied != ratio) {
            ratio = applied;
        }
    }

    /** 回到主模组原来那条线（10%）：退出世界、以及「恢复默认」时用。 */
    public static void reset() {
        set(LoanLimits.DEFAULT_LIQUIDATION_RATIO);
    }

    /**
     * 这个持仓变现价值对应的强平线金额，和主模组 {@code MarketMath.maintenanceLine} 同一个口径。
     * Mixin 直接把它的返回值交回去，所以这里必须和原来那句 {@code max(position, 0) * 比例} 完全一致。
     */
    public static double lineFor(double positionValue) {
        return Math.max(positionValue, 0.0D) * ratio;
    }
}
