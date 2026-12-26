package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import net.minecraft.server.MinecraftServer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 八家老公司的「重定发行价」。
 *
 * <p>主模组原来的发行价是照着等价交换里物品的 EMC 写的：煤矿 256、粮油 16384，
 * 于是「挖煤的不如卖粮的」——行业和股价完全对不上。这里不改主模组源码，
 * 在 {@link StockRoster#install} 接管股票表的时候，把八家老公司的发行价换成一版
 * 更符合行业规模的数：
 * <ul>
 *   <li>数字科技最高（1180），房地产次之（780），煤矿 580；</li>
 *   <li>粮油食品 420、水泥 360、物流 340、织布 260、自媒体 220；</li>
 *   <li>总股本不变（都是 1000 股），所以初始市值 = 股价 × 1000，横向好比较。</li>
 * </ul>
 *
 * <p>旧存档里行情池已经按老价格存下来了：{@link #migrate} 在开服时做一次「无主重置」——
 * 只有没人持仓的老公司才把价格改回新发行价；有人持仓的交给行情波动慢慢向新参考价回归，
 * 不去动玩家手里的持仓，避免一更新就把人家的资产凭空改掉。
 */
public final class InitialPrices {
    /** 迁移版本号：写进报纸存档，保证一段存档只迁一次。 */
    public static final int REVISION = 1;

    /** 八家老公司的平衡后发行价（EMC/股）。 */
    private static final Map<String, Double> PRICES = new LinkedHashMap<>();

    static {
        PRICES.put("iron", 580.0D);          // 铁山煤矿
        PRICES.put("copper", 260.0D);        // 锦云织布厂
        PRICES.put("redstone", 220.0D);      // 星火自媒体公司
        PRICES.put("lapis", 780.0D);         // 安泰房地产
        PRICES.put("gold", 1180.0D);         // 云智数字科技
        PRICES.put("diamond", 360.0D);       // 磐石水泥厂
        PRICES.put("emerald", 420.0D);       // 康禾粮油
        PRICES.put("ender_pearl", 340.0D);   // 顺捷物流
    }

    private InitialPrices() {
    }

    /** 某只股票的平衡后发行价；不在表里（新公司）就用它自己的发行价。 */
    public static double priceOf(String stockId, double fallback) {
        Double price = stockId == null ? null : PRICES.get(stockId);
        return price == null ? fallback : price;
    }

    /** 把老公司的定义换成新发行价；新公司和认不出的 id 原样保留。 */
    public static List<StockDefinition> balance(List<StockDefinition> original) {
        if (original == null || original.isEmpty()) {
            return List.of();
        }
        List<StockDefinition> out = new ArrayList<>(original.size());
        for (StockDefinition definition : original) {
            if (definition == null) {
                continue;
            }
            double price = priceOf(definition.id(), definition.basePrice());
            if (Math.abs(price - definition.basePrice()) < 1.0E-6D) {
                out.add(definition);
            } else {
                out.add(new StockDefinition(definition.id(), definition.itemId(), price,
                        definition.totalShares()));
            }
        }
        return List.copyOf(out);
    }

    /**
     * 旧存档价格迁移：只迁一次，而且只动「没人持仓」的老公司。
     *
     * <p>已经有人买的股票保持原价，交给 {@link MarketDrift} 用新的参考价慢慢拉回来。
     */
    public static void migrate(MinecraftServer server, NewsData news) {
        if (server == null || news == null || news.priceRevision() >= REVISION) {
            return;
        }
        try {
            MarketData market = MarketManager.data(server);
            for (Map.Entry<String, Double> entry : PRICES.entrySet()) {
                String stockId = entry.getKey();
                double target = entry.getValue();
                double pool = market.emcPool(stockId);
                double sharePool = market.sharePool(stockId);
                if (!(pool > 0.0D) || !(sharePool > 1.0E-5D)) {
                    continue;
                }
                if (market.totalHeld(stockId) > 0L) {
                    continue;
                }
                double next = target * sharePool;
                if (next > 1.0E-6D && Double.isFinite(next)) {
                    market.setEmcPool(stockId, next);
                    market.recordPrice(stockId);
                }
            }
            market.setDirty();
            news.setPriceRevision(REVISION);
        } catch (RuntimeException ignored) {
            // 迁移只是锦上添花：失败了下一次开服再试，不影响正常游戏
        }
    }
}
