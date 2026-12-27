package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.market.CompanyLifecycle;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 下单前把新公司的行情池子检查一遍。
 *
 * <p>新公司现在已经进入主模组的股票总表（见 {@code StockRoster}），所以持仓估值、清仓、
 * 分红、波动主模组都会自动照顾到，以前在这里给它们打的两块「补丁」
 * （额外加持仓价值、清仓前先卖新公司）已经去掉，避免同一笔账算两遍。
 *
 * <p>仍然保留这一处注入：池子不在的时候，主模组会算出「可买 0 股」，玩家点「买入」
 * 只会得到「盘面不够」——看着就是「新公司的股票买不了」。这里在真正扣钱之前补一次池子，
 * 只有真的不见了才会动手（正常交易时是一次极便宜的存在性检查）。
 *
 * <p>补池子本身出错就照常走主模组原流程：最差是这次买不了，不会崩服务器。
 */
@Mixin(value = MarketManager.class, remap = false)
public abstract class MarketManagerPortfolioMixin {
    @Inject(method = "trade", at = @At("HEAD"))
    private static void moreStockLoans$ensurePoolBeforeTrade(ServerPlayer player, String stockId, int shares,
                                                             boolean buying,
                                                             CallbackInfoReturnable<Component> callback) {
        try {
            if (player != null) {
                CompanyLifecycle.ensurePool(player.getServer(), stockId);
            }
        } catch (RuntimeException exception) {
            LoggerFactory.getLogger("MoreStockLoans")
                    .error("[更多炒股] 下单前补行情池子出错（这次照常走主模组流程）", exception);
        }
    }
}
