package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.logic.ChartHistory;
import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Deque;
import java.util.Map;

/**
 * 涨跌图的历史数据自动削旧（配合 {@code ChartStepsMixin} 的局部放大）。
 *
 * <p>主模组每只股票最多留 120 个价格点，每次行情波动都记一个。图既然只看最近一段，
 * 更早的点就是纯负担：存档更大、内存更大。这里在服务端把队列削到 {@link ChartHistory#CAP} 个，
 * 存档里每只股票就只写 80 个点。
 *
 * <p><b>只削队列，不要动 {@code historyArray()} 的返回长度。</b>
 * 主模组的 {@code MarketManager.snapshot} 要求每只股票固定 120 个点：
 * {@code System.arraycopy(samples, 0, history, i * 120, 120)}。
 * 曾经在这里把返回值也裁成 80 个，导致进世界时从 {@code float[80]} 里拷索引 120，
 * 抛 {@code ArrayIndexOutOfBoundsException}，玩家被当作「无效的玩家数据」踢下线。
 * 现在数组长度保持 120 交给主模组补位，客户端按定长切分不会错位。
 */
@Mixin(value = MarketData.class, remap = false)
public abstract class MarketDataMixin {
    @Shadow
    private Map<String, Deque<Double>> histories;

    @Inject(method = "recordPrice", at = @At("TAIL"))
    private void moreStockLoans$trimHistory(String stockId, CallbackInfo callback) {
        ChartHistory.trim(this.histories.get(stockId));
    }
}
