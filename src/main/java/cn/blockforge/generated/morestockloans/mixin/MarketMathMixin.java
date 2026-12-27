package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.logic.LiquidationLine;
import cn.blockforge.generated.sharedstockexchange.market.MarketMath;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 「强平线由房主/管理员定」的实际执行点，不改主模组源码。
 *
 * <p>主模组原来把强平线写死成「持仓变现价值 × {@code MAINTENANCE_MARGIN}(10%)」，
 * 而这条线会被三处同时用到：
 * <ul>
 *   <li>服务端每秒一次的保证金巡查（{@code MarketManager#checkMarginCalls}）——决定什么时候真的强平；</li>
 *   <li>客户端股票详情页——显示「强平线 X」和「已跌破」的红色提示；</li>
 *   <li>买入前的「买完会不会当场爆仓」判断、以及双击状态里的权益/强平线。</li>
 * </ul>
 * 所以不去改每一个调用点，只在 {@code maintenanceLine} 这个唯一出口上换掉比例：
 * 上面三处一起跟着变，绝不会出现「界面说 20%、服务器按 10% 平」这种不一致。
 *
 * <p>比例本身存在附属的存档里（房主能在「银行规则」页改），客户端靠贷款快照同步，
 * 见 {@link LiquidationLine}。没人改过时它就是默认的 10%，和主模组原来的行为一模一样。
 *
 * <p>注入没匹配上时（比如主模组改了方法名）{@code injectors.defaultRequire} 是 0，游戏不会崩，
 * 只是强平线回到写死的 10%——贷款本身照常能用。
 */
@Mixin(value = MarketMath.class, remap = false)
public abstract class MarketMathMixin {
    @Inject(method = "maintenanceLine", at = @At("HEAD"), cancellable = true)
    private static void moreStockLoans$useConfiguredLiquidationLine(double positionValue,
                                                                   CallbackInfoReturnable<Double> callback) {
        callback.setReturnValue(LiquidationLine.lineFor(positionValue));
    }
}
