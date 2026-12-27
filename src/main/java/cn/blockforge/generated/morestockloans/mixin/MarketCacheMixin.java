package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.client.MarketSnapshotProjection;
import cn.blockforge.generated.sharedstockexchange.market.MarketCache;
import cn.blockforge.generated.sharedstockexchange.net.MarketSnapshotPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 客户端取行情快照时，如果主模组交易界面正开着并且翻到了第 2 页以后，
 * 就把快照切成跟界面窗口同一段再返回（第 1 页 / 其它界面原样返回，不做多余拷贝）。
 *
 * <p>只改返回值，不动主模组缓存的那份完整快照——手机界面、详情页读到的仍然是全部股票。
 */
@Mixin(value = MarketCache.class, remap = false)
public abstract class MarketCacheMixin {
    @Inject(method = "snapshot", at = @At("RETURN"), cancellable = true)
    private static void moreStockLoans$projectWindow(CallbackInfoReturnable<MarketSnapshotPayload> callback) {
        MarketSnapshotPayload original = callback.getReturnValue();
        if (original == null) {
            return;
        }
        MarketSnapshotPayload projected = MarketSnapshotProjection.project(original);
        if (projected != original) {
            callback.setReturnValue(projected);
        }
    }

    @Inject(method = "update", at = @At("TAIL"))
    private static void moreStockLoans$clearProjection(MarketSnapshotPayload payload, CallbackInfo callback) {
        if (payload == null) {
            MarketSnapshotProjection.clear();
        }
    }
}
