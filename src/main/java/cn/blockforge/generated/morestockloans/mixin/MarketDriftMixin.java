package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.MarketDrift;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 接管主模组的行情波动和参考价，让新公司真正融入主模组的盘面。
 *
 * <ul>
 *   <li>{@code drift}：换成 {@link MarketDrift#run}——八家老公司公式不变，
 *       新公司按体质分档波动（也避免和之前自己的波动逻辑重复跑两遍）；</li>
 *   <li>{@code anchorPrice}：新公司的参考价固定用发行价，而不是它所属行业物品的 EMC
 *       （否则铁矿公司和钻石矿公司会顶着一个和发行价差好几倍的「参考价」，看着像 bug）。</li>
 * </ul>
 */
@Mixin(value = MarketManager.class, remap = false)
public abstract class MarketDriftMixin {
    @Inject(method = "drift", at = @At("HEAD"), cancellable = true)
    private static void moreStockLoans$replaceDrift(MinecraftServer server, CallbackInfo callback) {
        try {
            MarketDrift.run(server);
            callback.cancel();
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.error("[更多炒股] 接管行情波动出错，这次退回主模组原公式", exception);
        }
    }

    @Inject(method = "anchorPrice", at = @At("HEAD"), cancellable = true)
    private static void moreStockLoans$dynamicAnchor(StockDefinition definition,
                                                     CallbackInfoReturnable<Double> callback) {
        if (definition == null) {
            return;
        }
        String id = definition.id();
        // 八家老公司和后面上市的新公司都统一用自己的发行价做参考价：
        // 老公司原来会拿等价交换物品的 EMC 当参考价（粮油 16384、煤矿 256），
        // 行情一直往那个离谱的价拉；现在发行价已经按行业规模平衡过，参考价跟着它走。
        if (id != null) {
            callback.setReturnValue(cn.blockforge.generated.morestockloans.market.InitialPrices.priceOf(
                    id, definition.basePrice()));
        }
    }
}
