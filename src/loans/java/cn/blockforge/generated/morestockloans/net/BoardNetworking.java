package cn.blockforge.generated.morestockloans.net;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.morestockloans.market.CompanyLifecycle;
import cn.blockforge.generated.morestockloans.market.CompanyState;
import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.MarketEventManager;
import cn.blockforge.generated.morestockloans.market.NewsData;
import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 「行情版」的报价：玩家点开报纸的行情那一页时，服务器现场拼一份给他。
 *
 * <p>不常驻推送：界面开着的时候客户端每 2 秒问一次，关掉就安静了。
 * 20 家公司一行 6 个数字，包也就一两 KB。
 */
public final class BoardNetworking {
    private BoardNetworking() {
    }

    public static void sendTo(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        PacketDistributor.sendToPlayer(player, snapshot(server, player));
    }

    public static BoardPayload snapshot(MinecraftServer server, ServerPlayer viewer) {
        NewsData data = MarketEventManager.data(server);
        // 第一次打开行情版的玩家可能比服务器 tick 还早：先把八家老公司的档案补上
        data.ensureBase((int) MarketEventManager.today(server));
        // 名单跟着这次请求同步一次：刚上市的公司立刻能在这里看到、也能直接下单
        data.syncRoster();
        // 体检一次行情池子：池子丢了会显示 0 元、点买入只会说「盘面不够」，
        // 玩家看到的就是「这家新公司的股票买不了」
        try {
            CompanyLifecycle.ensurePools(server);
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.error("[更多炒股] 行情版体检行情池子出错（报价照常显示）", exception);
        }
        MarketData market = MarketManager.data(server);
        UUID viewerId = viewer.getUUID();
        long balance = MarketManager.balance(server, viewer);

        List<BoardPayload.Row> rows = new ArrayList<>();
        for (CompanyState state : data.listed()) {
            String stockId = state.stockId();
            double price = market.price(stockId);
            double reference;
            Companies.Info info = Companies.resolve(stockId);
            StockDefinition definition = info == null ? null : info.definition();
            if (Companies.flagship(stockId) && definition != null) {
                // 八家老公司跟主模组用同一个锚定价，行情版和主界面上的数字对得上
                reference = MarketManager.anchorPrice(definition);
            } else {
                reference = state.basePrice();
            }
            rows.add(new BoardPayload.Row(stockId, price, reference,
                    market.holding(viewerId, stockId), market.avgCost(viewerId, stockId), state.sectorId()));
            if (rows.size() >= BoardPayload.MAX_ROWS) {
                break;
            }
        }
        return new BoardPayload((int) MarketEventManager.today(server), balance, rows);
    }
}
