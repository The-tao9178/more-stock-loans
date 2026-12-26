package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.sharedstockexchange.client.UiPanelScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 小窗显示修复：主模组的面板界面用 PoseStack 缩放 / 平移来适配窗口，
 * 而原版按钮在文字放不下时会走 {@code renderScrollingString}，那里调用的
 * {@code GuiGraphics.enableScissor} 是按屏幕逻辑坐标裁剪的，不认当前的 pose 缩放。
 * 结果就是小窗下按钮里的动态文字被剪歪：选中高亮时整行变空、只剩一条细缝。
 *
 * <p>这里只对主模组的 {@link UiPanelScreen} 及其子界面生效：文字太长时不进入原版的滚动裁剪，
 * 而是按按钮宽度预先截断并加省略号居中画出来。原生界面的按钮行为完全不变。
 */
@Mixin(AbstractButton.class)
public abstract class AbstractButtonClipMixin {
    @Inject(method = "renderString", at = @At("HEAD"), cancellable = true)
    private void moreStockLoans$clipButtonText(GuiGraphics graphics, Font font, int color, CallbackInfo ci) {
        try {
            if (Minecraft.getInstance() == null || !(Minecraft.getInstance().screen instanceof UiPanelScreen)) {
                return;
            }
            AbstractWidget self = (AbstractWidget) (Object) this;
            Component message = self.getMessage();
            if (message == null) {
                return;
            }
            // 文字放得下就交回原版：样式、居中完全保持原样，只有会触发滚动裁剪的长文案才接管
            if (font.width(message) <= Math.max(4, self.getWidth() - 4)) {
                return;
            }
            String raw = message.getString();
            int maxWidth = Math.max(8, self.getWidth() - 8);
            int cut = Math.max(1, maxWidth - font.width("\u2026"));
            String text = font.plainSubstrByWidth(raw, cut) + "\u2026";
            int x = self.getX() + (self.getWidth() - font.width(text)) / 2;
            int y = self.getY() + (self.getHeight() - 8) / 2;
            MutableComponent drawn = Component.literal(text).withStyle(message.getStyle());
            graphics.drawString(font, drawn, x, y, color, true);
            ci.cancel();
        } catch (RuntimeException ignored) {
            // 取不到界面/字体就退回原版画法，绝不让按钮渲染把整帧带崩
        }
    }
}
