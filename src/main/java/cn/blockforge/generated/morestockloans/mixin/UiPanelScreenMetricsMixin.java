package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.client.PanelMetrics;
import cn.blockforge.generated.sharedstockexchange.client.UiPanelScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * 把主模组界面底座的「设计尺寸」暴露给我方：{@code PanelMetrics}。
 *
 * <p>主模组的界面会按窗口大小在两套排版之间切换（宽 424 / 窄 300），
 * 附属模组加按钮时要按当前这套尺寸算位置，不能写死。
 *
 * <p>除了读设计尺寸，还提供一个「换了尺寸重算缩放」的入口：
 * 交易界面紧凑排版被 {@code MarketScreenLayoutTuning} 放大后要重算缩放和居中。
 * 算法和主模组 {@code applyDesignSize} 完全一致，只是参数由附属模组给。
 */
@Mixin(UiPanelScreen.class)
public abstract class UiPanelScreenMetricsMixin implements PanelMetrics {
    @Shadow(remap = false)
    private int designWidth;

    @Shadow(remap = false)
    private int designHeight;

    @Shadow(remap = false)
    private float uiScale;

    @Shadow(remap = false)
    private int offsetX;

    @Shadow(remap = false)
    private int offsetY;

    @Override
    public int moreStockLoans$designWidth() {
        return this.designWidth;
    }

    @Override
    public int moreStockLoans$designHeight() {
        return this.designHeight;
    }

    @Override
    public void moreStockLoans$applyDesignSize(int width, int height) {
        this.designWidth = Math.max(1, width);
        this.designHeight = Math.max(1, height);
        Screen screen = (Screen) (Object) this;
        // 和主模组 UiPanelScreen.fitScale 一致：最多放大到 100%，最小缩到 35%
        float fitX = ((float) screen.width - 4.0F) / (float) this.designWidth;
        float fitY = ((float) screen.height - 4.0F) / (float) this.designHeight;
        this.uiScale = Math.max(0.35F, Math.min(1.0F, Math.min(fitX, fitY)));
        this.offsetX = Math.round(((float) screen.width - (float) this.designWidth * this.uiScale) * 0.5F);
        this.offsetY = Math.round(((float) screen.height - (float) this.designHeight * this.uiScale) * 0.5F);
    }
}
