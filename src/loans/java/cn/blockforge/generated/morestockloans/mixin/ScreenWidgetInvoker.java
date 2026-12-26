package cn.blockforge.generated.morestockloans.mixin;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 让附属模组能调用界面底座的 {@code addRenderableWidget}（它是 protected 的，跨包调不到）。
 *
 * <p>只在 {@code MarketScreenMixin} 里给交易所主界面加「新股行情」按钮时用一次，
 * 不改主模组任何行为。
 */
@Mixin(Screen.class)
public interface ScreenWidgetInvoker {
    @Invoker("addRenderableWidget")
    GuiEventListener moreStockLoans$addRenderableWidget(GuiEventListener widget);

    /** 翻页时让主界面按新一页重建行按钮（行数可能比上一页少）。 */
    @Invoker("rebuildWidgets")
    void moreStockLoans$rebuildWidgets();
}
