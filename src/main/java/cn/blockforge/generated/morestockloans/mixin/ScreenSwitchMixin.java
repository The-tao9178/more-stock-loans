package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.market.StockRoster;
import cn.blockforge.generated.sharedstockexchange.client.MarketScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 跟踪「现在开着的是不是交易所主界面」，决定股票总表要不要按 8 行一页裁剪。
 *
 * <p>为什么要在切换界面这一步统一判断：主模组的交易界面自己没重写 {@code removed()}，
 * 没法只盯着它的关闭；而进详情页、进设置页、打开行情版、回主菜单全都会经过
 * {@code Minecraft.setScreen}。这里在切换前看一眼目标界面：
 * <ul>
 *   <li>目标是交易所主界面 → 按 8 行一页窗口（主界面本来就是 8 行的排版）；</li>
 *   <li>其它任何界面 / 关界面 → 完整名单（详情页、手机、行情版看到全部公司）。</li>
 * </ul>
 * 这个 Mixin 只注册在客户端列表里，专用服务器不会加载。
 */
@Mixin(Minecraft.class)
public abstract class ScreenSwitchMixin {
    @Inject(method = "setScreen", at = @At("HEAD"))
    private void moreStockLoans$trackMarketWindow(Screen screen, CallbackInfo callback) {
        StockRoster.setWindowed(screen instanceof MarketScreen);
    }
}
