package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 接管主模组的「负债开关」，还是不改主模组源码，只在运行时织进去。
 *
 * <p>装了这个附属以后，欠钱只应该来自贷款（到期自动扣款扣成负数），
 * 不应该再来自「买股票钱不够也可以扣成负数」。所以这里做三件事：
 * <ol>
 *   <li><b>不让打开负债</b>：主模组设置页的开关、{@code /stock debt on} 最后都会调
 *       {@code enableDebt}，这里直接取消，开关始终保持关闭。</li>
 *   <li><b>关掉负债时不清零</b>：主模组原本关负债会把所有人手里的负数 EMC 抹成 0，
 *       可贷款到期扣出来的负数就是玩家欠的钱，抹掉等于帮人赖账。这里改成只改开关。</li>
 *   <li><b>上线不清零</b>：主模组在玩家进服时会再清一次负数（离线玩家的 EMC 写不进去，
 *       只能等上线补），这里同样取消，保证欠款一直挂在余额上，直到玩家自己赚 EMC 填回来。</li>
 * </ol>
 *
 * <p>如果哪天主模组改了方法名导致注入失败，{@code injectors.defaultRequire} 是 0，
 * 游戏不会崩；启动日志里会有一条「没能关掉主模组负债开关」的警告，方便排查。
 */
@Mixin(value = MarketManager.class, remap = false)
public abstract class MarketManagerMixin {
    @Inject(method = "enableDebt", at = @At("HEAD"), cancellable = true)
    private static void moreStockLoans$keepDebtDisabled(MinecraftServer server, CallbackInfo callback) {
        callback.cancel();
    }

    @Inject(method = "disableDebt", at = @At("HEAD"), cancellable = true)
    private static void moreStockLoans$disableWithoutClearing(MinecraftServer server,
                                                              CallbackInfoReturnable<Integer> callback) {
        // 只把开关拨到「关」，不清负数：负数在这里是贷款欠款，不是历史透支
        MarketManager.data(server).setDebtAllowed(false);
        callback.setReturnValue(0);
    }

    @Inject(method = "settleDebtIfDisabled", at = @At("HEAD"), cancellable = true)
    private static void moreStockLoans$keepNegativeBalance(MinecraftServer server, ServerPlayer player,
                                                           CallbackInfo callback) {
        callback.cancel();
    }

    /**
     * 主模组自己「每秒巡一次保证金」把股票强平掉以后，把这件事接到贷款系统上。
     *
     * <p>主模组不知道玩家欠着银行的钱，卖出所得只会躺在余额里；这里回调一次，
     * 让这笔钱先还贷、不够的部分记成「欠哪家银行」的负数（见
     * {@code LoanManager#afterExternalLiquidation}）。主模组自己的强平逻辑一点没改。
     */
    @Inject(method = "forceLiquidate", at = @At("TAIL"))
    private static void moreStockLoans$linkLiquidationToLoans(MinecraftServer server, MarketData data,
                                                              ServerPlayer player, CallbackInfo callback) {
        cn.blockforge.generated.morestockloans.logic.LoanManager.afterExternalLiquidation(server, player);
    }
}
