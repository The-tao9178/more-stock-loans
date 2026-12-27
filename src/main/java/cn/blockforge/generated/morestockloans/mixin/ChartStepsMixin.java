package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.client.ChartZoom;
import cn.blockforge.generated.sharedstockexchange.client.ChartSteps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 给主模组的涨跌图加「局部放大」，不改主模组源码。
 *
 * <p>主模组的折线几何全在 {@code ChartSteps} 里：{@code bounds} 算图的范围，
 * {@code projectY} 把价格换算成像素。这里只替换这两个纯计算：
 * <ul>
 *   <li>范围改成「最近 40% 的点」——最近的涨跌铺满整张图，这是局部放大本身；</li>
 *   <li>换算用 tanh 曲线——中间放大、边上压缩，早年的极端价格被压成贴边趋势带。</li>
 * </ul>
 *
 * <p>只动这两个方法的好处是「一处改、处处生效」：详情页大图、交易列表里的小走势图、
 * 手机 App 里的趋势图、设置页的预览，全都走这两个方法，而且折线、面积、均价线、
 * 起点虚线用的是同一套换算，不会出现「线和参考线错位」。
 *
 * <p>{@code injectors.defaultRequire} 是 0：哪天主模组改名了，这里注入失败只会让图回到原样，
 * 不会崩游戏。
 */
@Mixin(value = ChartSteps.class, remap = false)
public abstract class ChartStepsMixin {
    @Inject(method = "bounds", at = @At("RETURN"), cancellable = true)
    private static void moreStockLoans$focusedBounds(float[] values, int start, int end,
                                                     CallbackInfoReturnable<float[]> callback) {
        float[] original = callback.getReturnValue();
        callback.setReturnValue(ChartZoom.focus(values, start, end, original));
    }

    @Inject(method = "projectY", at = @At("HEAD"), cancellable = true)
    private static void moreStockLoans$squashY(double value, double min, double max, int y, int height,
                                               CallbackInfoReturnable<Integer> callback) {
        callback.setReturnValue(ChartZoom.projectY(value, min, max, y, height));
    }

    /**
     * 大图（宽度 ≥ 140 像素）上「放大区」的起点画一条淡淡的竖虚线：
     * 从这里往右是最近一段时间（细节被放大），往左是更早的历史（被压缩成趋势带）。
     * 小走势图不画，免得糊成一团。
     */
    @Inject(method = "moves", at = @At("RETURN"))
    private static void moreStockLoans$focusMarker(int x, int y, int width, int height, float[] values,
                                                   int offset, int count, int upColor, int downColor,
                                                   int flatColor, int thickness, ChartSteps.Sink sink,
                                                   CallbackInfo callback) {
        if (sink == null || values == null || count <= 0) {
            return;
        }
        int start = Math.max(0, offset);
        int end = Math.min(offset + count, values.length);
        int column = ChartZoom.focusColumn(x, width, start, end);
        if (column < 0) {
            return;
        }
        int color = (upColor & 0x00FFFFFF) | 0x30000000;
        for (int row = y; row < y + height; row += 3) {
            sink.fill(column, row, column + 1, Math.min(row + 1, y + height), color);
        }
    }
}
