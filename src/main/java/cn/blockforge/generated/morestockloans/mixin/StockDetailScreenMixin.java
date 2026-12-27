package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.client.DynamicLogoRenderer;
import cn.blockforge.generated.morestockloans.client.StockDetailCeoOverlay;
import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.sharedstockexchange.client.StockDetailScreen;
import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import cn.blockforge.generated.sharedstockexchange.market.Stocks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在股票详情页叠一行 CEO（不改主模组源码）。
 *
 * <p>注入点在 {@code render} 的末尾：此时主模组已经把整页画完、也把缩放矩阵弹掉了，
 * 我们再用同样的设计尺寸/缩放把「CEO 某某」补到标题行右边的空白处（见
 * {@link StockDetailCeoOverlay}）。
 *
 * <p>{@code defaultRequire=0}：哪天主模组改了 render 的签名，这里不织也不会崩，
 * 只是详情页少一行 CEO。
 * <p>注入名说明：1.20.1 正式客户端里原版 {@code render(...)} 会被混淆成 {@code m_88315_}，所以这里直接写正式名并关掉自动重映射。
 */
@Mixin(StockDetailScreen.class)
public abstract class StockDetailScreenMixin {
    @Shadow(remap = false)
    private int index;

    @Inject(method = "m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("TAIL"), remap = false)
    private void moreStockLoans$drawCeo(GuiGraphics graphics, int mouseX, int mouseY, float partialTick,
                                       CallbackInfo callback) {
        StockDetailCeoOverlay.draw((Screen) (Object) this, this.index, graphics);
    }

    /** 新上市公司的图标照旧用代码徽标画，八家老公司保持原样。 */
    @Redirect(method = "m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;m_280480_(Lnet/minecraft/world/item/ItemStack;II)V"),
            remap = false)
    private void moreStockLoans$drawCompanyIcon(GuiGraphics graphics, ItemStack stack, int x, int y) {
        if (this.index >= 0 && this.index < Stocks.ALL.size()) {
            StockDefinition definition = Stocks.ALL.get(this.index);
            if (definition != null && !Companies.flagship(definition.id())) {
                DynamicLogoRenderer.draw(graphics, Companies.symbolOf(definition.id()),
                        Companies.sectorId(definition.id()), Companies.logoStyle(definition.id()), x, y, 16);
                return;
            }
        }
        graphics.renderItem(stack, x, y);
    }
}
