package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import cn.blockforge.generated.sharedstockexchange.market.Stocks;
import net.minecraft.server.MinecraftServer;

import java.util.Random;

/**
 * 主模组行情波动 {@code MarketManager.drift} 的接管实现。
 *
 * <p>为什么接管：主模组自己的波动幅度对所有股票一视同仁；之前新公司在它自己的
 * 循环里额外波动一次，现在新公司也进了主模组的股票总表，如果两边都跑就会波动两次。
 * 这里统一跑一遍：
 * <ul>
 *   <li><b>八家老公司</b>：公式和主模组完全一样（往等价交换 EMC 参考价回归 + 2% 噪声）；</li>
 *   <li><b>新上市公司</b>：往发行价回归 + 按公司体质分档的噪声——越小越凶，越小越容易退市。</li>
 * </ul>
 * 钱的进出、涨跌记录仍然只走主模组的 {@code MarketData}。
 */
public final class MarketDrift {
    private static final Random RANDOM = new Random();

    private MarketDrift() {
    }

    public static void run(MinecraftServer server) {
        if (server == null) {
            return;
        }
        MarketData data = MarketManager.data(server);
        NewsData news = null;
        try {
            news = MarketEventManager.data(server);
        } catch (RuntimeException ignored) {
            // 拿不到新闻存档（很少见）：新公司退回普通噪声，不影响本轮流波动
        }
        for (StockDefinition definition : Stocks.ALL) {
            try {
                double price = data.price(definition.id());
                if (!(price > 0.0D)) {
                    continue;
                }
                boolean flagship = Companies.flagship(definition.id());
                double noiseScale;
                double revertRate;
                double base;
                if (flagship) {
                    noiseScale = 0.02D;
                    revertRate = 0.04D;
                    base = MarketManager.anchorPrice(definition);
                } else {
                    CompanyState state = news == null ? null : news.company(definition.id());
                    noiseScale = state == null ? 0.04D : noiseScale(state.tier());
                    revertRate = 0.05D;
                    base = definition.basePrice();
                }
                double noise = RANDOM.nextGaussian() * noiseScale;
                double revert = (base / price - 1.0D) * revertRate;
                double min = flagship ? 0.8D : 0.78D;
                double max = flagship ? 1.25D : 1.28D;
                double multiplier = Math.max(min, Math.min(max, 1.0D + noise + revert));
                data.setEmcPool(definition.id(), data.emcPool(definition.id()) * multiplier);
                data.recordPrice(definition.id());
            } catch (RuntimeException ignored) {
                // 单只股票算错了就跳过，别让整轮波动全停
            }
        }
    }

    private static double noiseScale(CompanyTier tier) {
        return switch (tier) {
            case SMALL -> 0.055D;
            case MEDIUM -> 0.04D;
            case LARGE_MID -> 0.03D;
            case LARGE -> 0.022D;
            case LEADER -> 0.016D;
        };
    }
}
