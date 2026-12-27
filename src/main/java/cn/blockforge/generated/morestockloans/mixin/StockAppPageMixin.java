package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.client.DynamicLogoRenderer;
import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.sharedstockexchange.client.mcphone.StockAppPage;
import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import cn.blockforge.generated.sharedstockexchange.market.Stocks;
import cn.blockforge.generated.sharedstockexchange.net.MarketSnapshotPayload;
import com.november.mcphone.api.client.ui.PhoneCanvas;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;

/**
 * 手机里的炒股页适配「新公司会随时上市」：
 * <ul>
 *   <li>主模组原来的行点击矩形数组是按打开时 {@code Stocks.ALL.size()} 建的定长数组，
 *       新公司上市后列表变长就会数组越界。这里在每次渲染前把数组补长，不需要改主模组源码；</li>
 *   <li>新上市公司的行首图标也画成代码徽标（按这一行在列表里的下标找股票），
 *       八家老公司保持原来的图标。</li>
 * </ul>
 */
@Mixin(value = StockAppPage.class, remap = false)
public abstract class StockAppPageMixin {
    @Shadow
    @Final
    @Mutable
    private int[] rowY;

    @Shadow
    @Final
    @Mutable
    private int[] rowH;

    @Shadow
    private int scroll;

    /** 这一帧的列表视口顶边（屏幕坐标），用来由图标 y 坐标反推行号。 */
    @Unique
    private int moreStockLoans$listTop;

    @Unique
    private boolean moreStockLoans$listTopValid;

    @Inject(method = "render", at = @At("HEAD"))
    private void moreStockLoans$ensureRows(PhoneCanvas canvas, CallbackInfo callback) {
        int need = Stocks.ALL.size();
        if (this.rowY == null || this.rowY.length < need) {
            this.rowY = this.rowY == null ? new int[need] : Arrays.copyOf(this.rowY, need);
        }
        if (this.rowH == null || this.rowH.length < need) {
            this.rowH = this.rowH == null ? new int[need] : Arrays.copyOf(this.rowH, need);
        }
    }

    @Inject(method = "renderList", at = @At("HEAD"))
    private void moreStockLoans$rememberListTop(PhoneCanvas canvas, MarketSnapshotPayload snapshot,
                                                CallbackInfo callback) {
        // 主模组列表顶部固定是画布顶边往下 12 像素（余额条高度），行高 16
        this.moreStockLoans$listTop = canvas.y() + 12;
        this.moreStockLoans$listTopValid = true;
    }

    /**
     * 行首图标。
     *
     * <p><b>注意目标方法名</b>：主模组这张列表画在 {@code canvas.clipped(...)} 的 lambda 里，
     * 所以 {@code renderItem} 这个调用实际位于编译出来的 {@code lambda$renderList$0} 方法中，
     * 而不是 {@code renderList} 本身。以前写的是 {@code renderList}，注入匹配不到、又被
     * {@code defaultRequire = 0} 静默跳过，结果手机里新上市公司一直顶着主模组那张原料物品图标
     * （建材公司顶着个石头方块）——这就是「手机应用里的公司图标不同步」的根因。
     */
    @Redirect(method = "lambda$renderList$0",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;m_280480_(Lnet/minecraft/world/item/ItemStack;II)V"))
    private void moreStockLoans$drawRowIcon(GuiGraphics graphics, ItemStack stack, int x, int y) {
        if (!this.moreStockLoans$listTopValid) {
            graphics.renderItem(stack, x, y);
            return;
        }
        int startY = this.moreStockLoans$listTop - this.scroll;
        int row = (y - startY) / 16;
        if (y == startY + row * 16 && row >= 0 && row < Stocks.ALL.size()) {
            StockDefinition definition = Stocks.ALL.get(row);
            if (definition != null && !Companies.flagship(definition.id())) {
                DynamicLogoRenderer.draw(graphics, Companies.symbolOf(definition.id()),
                        Companies.sectorId(definition.id()), Companies.logoStyle(definition.id()), x, y, 16);
                return;
            }
        }
        graphics.renderItem(stack, x, y);
    }
}
