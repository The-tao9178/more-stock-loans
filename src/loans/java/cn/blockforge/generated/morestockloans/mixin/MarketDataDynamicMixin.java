package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.market.DynamicMarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 给主模组的 {@code MarketData} 加「新上市公司」的资金池管理，主模组源码一个字节不动。
 *
 * <p>三件事：
 * <ol>
 *   <li><b>上市</b>：新建资金池 / 股份池，价格就等于发行价；</li>
 *   <li><b>退市</b>：按最后价格给股东清偿（钱从公司资金池出，不够按比例），清掉池子和持仓；</li>
 *   <li><b>读档</b>：主模组读档时只认真写死的那几只股票，这里在 {@code load} 返回前
 *       把新公司的池子和走势补回去，否则重启服务器新公司的价格会被重置。</li>
 * </ol>
 *
 * <p>所有改动都只在服务器存档里，客户端不碰（见 {@code NewsSnapshotPayload} 的说明）。
 */
@Mixin(MarketData.class)
public abstract class MarketDataDynamicMixin implements DynamicMarketData {
    @Shadow
    private Map<String, Double> emcPools;
    @Shadow
    private Map<String, Double> sharePools;
    @Shadow
    private Map<UUID, Map<String, Long>> holdings;
    @Shadow
    private Map<UUID, Map<String, Double>> costBasis;
    @Shadow
    private Map<String, Deque<Double>> histories;
    @Shadow
    private Map<String, Double> dividendPools;
    @Shadow
    private Map<UUID, Long> pendingDividends;
    @Shadow
    private Map<String, UUID> topHolders;

    @Override
    public void moreStockLoans$listStock(String stockId, double emcPool, double sharePool) {
        if (stockId == null || stockId.isEmpty()) {
            return;
        }
        this.emcPools.put(stockId, Math.max(1.0D, emcPool));
        this.sharePools.put(stockId, Math.max(1.0E-6D, sharePool));
        this.histories.computeIfAbsent(stockId, key -> new ArrayDeque<>(MarketData.HISTORY_LENGTH));
    }

    @Override
    public void moreStockLoans$restoreStock(String stockId, double emcPool, double sharePool) {
        if (stockId == null || stockId.isEmpty()) {
            return;
        }
        if (this.emcPools.containsKey(stockId)) {
            return;
        }
        this.emcPools.put(stockId, Math.max(1.0D, emcPool));
        this.sharePools.put(stockId, Math.max(1.0E-6D, sharePool));
    }

    @Override
    public void moreStockLoans$restoreHistory(String stockId, List<Double> prices) {
        if (stockId == null || prices == null || prices.isEmpty()) {
            return;
        }
        Deque<Double> deque = this.histories.computeIfAbsent(stockId,
                key -> new ArrayDeque<>(MarketData.HISTORY_LENGTH));
        int start = Math.max(0, prices.size() - MarketData.HISTORY_LENGTH);
        for (int i = start; i < prices.size(); i++) {
            Double value = prices.get(i);
            if (value != null && Double.isFinite(value)) {
                deque.addLast(value);
            }
        }
    }

    @Override
    public long moreStockLoans$delistStock(String stockId, double multiplier) {
        if (stockId == null || stockId.isEmpty()) {
            return 0L;
        }
        double emc = this.emcPools.getOrDefault(stockId, 0.0D);
        double shares = this.sharePools.getOrDefault(stockId, 0.0D);
        double price = shares > 0.0D ? emc / shares : 0.0D;
        double payoutPrice = Math.max(0.0D, price * Math.max(0.0D, multiplier));

        // 先把每个人的持股记下来：股东越多，越要先算总额再清持仓
        List<Map.Entry<UUID, Long>> owners = new ArrayList<>();
        long totalSharesHeld = 0L;
        for (Map.Entry<UUID, Map<String, Long>> entry : this.holdings.entrySet()) {
            Long owned = entry.getValue().get(stockId);
            if (owned == null || owned <= 0L) {
                continue;
            }
            owners.add(Map.entry(entry.getKey(), owned));
            totalSharesHeld = Math.min(Long.MAX_VALUE / 4L, totalSharesHeld + owned);
        }

        double want = payoutPrice * (double) totalSharesHeld;
        // 钱只能从公司自己的资金池里出：不够就按比例打折，绝不凭空印钱
        double available = Math.max(0.0D, emc);
        double factor = want > 0.0D && available < want ? available / want : 1.0D;
        long paid = 0L;
        for (Map.Entry<UUID, Long> owner : owners) {
            long amount = (long) Math.floor(payoutPrice * (double) owner.getValue() * factor);
            if (amount > 0L) {
                this.pendingDividends.merge(owner.getKey(), amount, Long::sum);
                paid += amount;
            }
            Map<String, Long> ownedMap = this.holdings.get(owner.getKey());
            if (ownedMap != null) {
                ownedMap.remove(stockId);
                if (ownedMap.isEmpty()) {
                    this.holdings.remove(owner.getKey());
                }
            }
            Map<String, Double> costMap = this.costBasis.get(owner.getKey());
            if (costMap != null) {
                costMap.remove(stockId);
                if (costMap.isEmpty()) {
                    this.costBasis.remove(owner.getKey());
                }
            }
        }

        // 池子、走势、待分红、大股东记录一起清掉；没分完的钱就随着公司一起消失（清算损耗）
        this.emcPools.remove(stockId);
        this.sharePools.remove(stockId);
        this.histories.remove(stockId);
        this.dividendPools.remove(stockId);
        this.topHolders.remove(stockId);
        return paid;
    }

    /**
     * 主模组读档时只认它自己那张股票表。读档结束后把新公司的池子和走势补回来。
     *
     * <p>只认「存档里 stocks 段有、但初始化表里没有」的 id，读不出来的数据直接跳过，
     * 坏存档不会因此崩掉，最多丢掉一只新公司的历史价格。
     */
    @Inject(method = "load", at = @At("RETURN"))
    private static void moreStockLoans$restoreDynamicStocks(CompoundTag tag, HolderLookup.Provider registries,
                                                            CallbackInfoReturnable<MarketData> callback) {
        MarketData data = callback.getReturnValue();
        if (data == null) {
            return;
        }
        try {
            moreStockLoans$restoreStocks(tag, data);
        } catch (RuntimeException exception) {
            // 这个注入点是在「世界读档」的关键路径上：这里抛异常 = 整个世界读不出来、玩家进不去。
            // 新公司的价格历史本来就是附加信息，读坏了最多是那几家的走势线从今天重新画，
            // 绝不能因此拦着人进世界。
            org.slf4j.LoggerFactory.getLogger("MoreStockLoans")
                    .error("[更多炒股] 恢复新上市公司存档出错（旧价格历史会丢，其它照常）", exception);
        }
    }

    private static void moreStockLoans$restoreStocks(CompoundTag tag, MarketData data) {
        CompoundTag stocksTag = tag.getCompound("stocks");
        DynamicMarketData dynamic = (DynamicMarketData) (Object) data;
        for (String stockId : stocksTag.getAllKeys()) {
            if (stockId == null || stockId.isEmpty()) {
                continue;
            }
            // 这家公司已经在主模组初始化表里（现在股票总表包含新公司）：主模组读档时
            // 已经把它恢复过了，这里再恢复一次会把价格历史重复追加一遍
            if (data.emcPool(stockId) > 0.0D) {
                continue;
            }
            CompoundTag one = stocksTag.getCompound(stockId);
            dynamic.moreStockLoans$restoreStock(stockId,
                    one.contains("emc") ? one.getDouble("emc") : 1.0D,
                    one.contains("shares") ? one.getDouble("shares") : 1.0D);
            ListTag prices = one.getList("prices", Tag.TAG_DOUBLE);
            if (!prices.isEmpty()) {
                List<Double> values = new ArrayList<>(prices.size());
                for (int i = 0; i < prices.size(); i++) {
                    values.add(prices.getDouble(i));
                }
                dynamic.moreStockLoans$restoreHistory(stockId, values);
            }
        }
    }
}
