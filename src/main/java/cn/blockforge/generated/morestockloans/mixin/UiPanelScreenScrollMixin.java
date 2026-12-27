package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.client.MarketScreenPaging;
import cn.blockforge.generated.sharedstockexchange.client.UiPanelScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 让交易所主界面能用鼠标滚轮翻页。
 *
 * <p>主模组底座 {@code UiPanelScreen.mouseScrolled} 里调用的是 {@code super.mouseScrolled}，
 * 它在编译期就绑到了 {@code Screen} 上，所以就算在 {@code MarketScreen} 里重写一个
 * {@code mouseScrolled} 也永远不会被调到（这就是之前滚轮翻页失效的原因）。
 * 这里直接拦底座的入口：是交易界面就交给它自己的翻页逻辑，翻不动就保持原样。
 * <p>注入名说明：1.20.1 正式客户端里原版 {@code mouseClicked}/{@code mouseScrolled} 会被混淆成
 * {@code m_6375_}/{@code m_6050_}，所以这里直接写正式名并关掉自动重映射。
 */
@Mixin(UiPanelScreen.class)
public abstract class UiPanelScreenScrollMixin {
    @Inject(method = "m_6375_(DDI)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void moreStockLoans$popupClick(double mouseX, double mouseY, int button,
                                           CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this instanceof MarketScreenPaging paging
                && paging.moreStockLoans$popupClick(mouseX, mouseY, button)) {
            callback.setReturnValue(true);
        }
    }

    @Inject(method = "m_6050_(DDD)Z", at = @At("HEAD"), cancellable = true, remap = false)
    private void moreStockLoans$wheelPaging(double mouseX, double mouseY, double scrollY,
                                            CallbackInfoReturnable<Boolean> callback) {
        if ((Object) this instanceof MarketScreenPaging paging) {
            // 弹出选择面板开着时，滚轮先滚列表，不要翻页
            if (scrollY != 0.0D && paging.moreStockLoans$popupScroll(mouseX, mouseY, scrollY)) {
                callback.setReturnValue(true);
                return;
            }
            if (scrollY != 0.0D && paging.moreStockLoans$scrollPage(scrollY)) {
                callback.setReturnValue(true);
            }
        }
    }
}
