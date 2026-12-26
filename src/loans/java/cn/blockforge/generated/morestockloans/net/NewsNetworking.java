package cn.blockforge.generated.morestockloans.net;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.morestockloans.client.NewsClientState;
import cn.blockforge.generated.morestockloans.market.CompanyState;
import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.MarketEventManager;
import cn.blockforge.generated.morestockloans.market.NewsData;
import cn.blockforge.generated.morestockloans.market.NewsItem;
import cn.blockforge.generated.morestockloans.market.StockGodActions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * 「股市热点」的网络层：客户端要一份，服务器就回一份；发了新闻就推给所有人。
 *
 * <p>推送频率跟着新闻节奏（约 75 秒一次，外加公司上市/退市），包本身只有几 KB，
 * 不随在线人数反复放大；打开报纸/手机 App 时再单独同步一次，保证点开就是最新的。
 *
 * <p>顺序：八家老公司在前（和主模组行情包的下标一一对应），新公司按上市顺序跟在后面，
 * 已退市的排在最后并标记 {@code listed = false}——老报纸里还能看到它们的名字。
 */
public final class NewsNetworking {
    private NewsNetworking() {
    }

    public static void handleAction(NewsActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            // 客户端只是「要一份报纸」：这条路走崩了也不能把人踢下线，最多是这次没刷出来
            try {
                switch (payload.action()) {
                    case NewsActionPayload.ACTION_BOARD -> BoardNetworking.sendTo(player);
                    default -> sendTo(player);
                }
            } catch (RuntimeException exception) {
                MoreStockLoans.LOGGER.error("[更多炒股] 推送报纸/行情出错", exception);
            }
        });
    }

    public static void handleSnapshot(NewsSnapshotPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            try {
                NewsClientState.update(payload);
            } catch (RuntimeException exception) {
                MoreStockLoans.LOGGER.error("[更多炒股] 更新报纸快照出错", exception);
            }
        });
    }

    /**
     * 「股神」面板的操作入口。
     *
     * <p>权限和异常都在这里兜住：验证失败只回一句提示，绝不因为一次假包或坏参数把人踢下线。
     */
    public static void handleGod(StockGodPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) {
                return;
            }
            try {
                MinecraftServer server = player.getServer();
                if (server == null) {
                    return;
                }
                if (!StockGodActions.canUse(server, player)) {
                    player.sendSystemMessage(StockGodActions.denied());
                    return;
                }
                Component feedback = StockGodActions.apply(server, payload);
                if (feedback != null) {
                    player.sendSystemMessage(feedback);
                }
            } catch (RuntimeException exception) {
                MoreStockLoans.LOGGER.error("[更多炒股] 股神面板操作出错（不影响继续玩）", exception);
            }
        });
    }

    public static void handleBoard(BoardPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            try {
                cn.blockforge.generated.morestockloans.client.BoardClientState.update(payload);
            } catch (RuntimeException exception) {
                MoreStockLoans.LOGGER.error("[更多炒股] 更新行情版报价出错", exception);
            }
        });
    }

    /**
     * 给一个玩家发一份最新报纸。
     *
     * <p><b>整个方法不允许抛异常。</b>它是在「玩家刚进世界」那一刻被调用的：
     * 这里冒出来任何异常，玩家就会被直接踢回服务器列表。
     * 所以拼包、发包统统包起来，出问题只记一行日志，下次新闻时段再补一份。
     */
    public static void sendTo(ServerPlayer player) {
        try {
            MinecraftServer server = player.getServer();
            if (server == null) {
                return;
            }
            PacketDistributor.sendToPlayer(player, snapshot(server));
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.error("[更多炒股] 给 {} 推送报纸失败（不影响他继续玩）",
                    player.getGameProfile().getName(), exception);
        }
    }

    public static void broadcast(MinecraftServer server) {
        if (server == null) {
            return;
        }
        NewsSnapshotPayload payload;
        try {
            payload = snapshot(server);
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.error("[更多炒股] 拼报纸快照失败，这一轮不推了", exception);
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            try {
                PacketDistributor.sendToPlayer(player, payload);
            } catch (RuntimeException exception) {
                MoreStockLoans.LOGGER.error("[更多炒股] 给 {} 推送报纸失败", player.getGameProfile().getName(),
                        exception);
            }
        }
    }

    /** 把服务器存档拼成客户端要的只读快照。 */
    public static NewsSnapshotPayload snapshot(MinecraftServer server) {
        NewsData data = MarketEventManager.data(server);
        long day = MarketEventManager.today(server);
        // 第一次进世界、还没来得及跑 tick 时，先补齐公司档案，别让客户端收到一份空名单
        data.ensureBase((int) day);
        boolean testMode = data.testMode();

        List<NewsSnapshotPayload.CompanyView> companies = new ArrayList<>();
        // 在交易的公司排在前面（并保持原有相对顺序），退市的排在最后：
        // 行情版下标对得上，股神列表里退市公司也不会夹在中间占着显眼位置
        List<CompanyState> ordered = new ArrayList<>(data.companies().size());
        for (CompanyState state : data.companies().values()) {
            if (state.listed()) {
                ordered.add(state);
            }
        }
        for (CompanyState state : data.companies().values()) {
            if (!state.listed()) {
                ordered.add(state);
            }
        }
        long now = server.overworld() == null ? 0L : server.overworld().getGameTime();
        for (CompanyState state : ordered) {
            int vacancySeconds = 0;
            if (state.ceoVacant() && state.ceoVacantUntil() > now) {
                vacancySeconds = (int) Math.min(Integer.MAX_VALUE,
                        Math.max(1L, (state.ceoVacantUntil() - now + 19L) / 20L));
            }
            companies.add(new NewsSnapshotPayload.CompanyView(
                    state.stockId(),
                    // 八家老公司的名字在语言文件里，传空串让客户端按 id 翻译
                    Companies.flagship(state.stockId()) ? "" : state.name(),
                    state.symbol(),
                    state.sectorId(),
                    state.listed(),
                    state.ceo(),
                    state.previousCeo(),
                    state.team(),
                    state.ceoChangedDay(),
                    state.foundedDay(),
                    state.basePrice(),
                    state.totalShares(),
                    state.itemId(),
                    state.founder(),
                    // 隐藏评级只在测试模式下才发出去：平时客户端根本拿不到这个数字
                    testMode ? state.strength() : NewsSnapshotPayload.STRENGTH_HIDDEN,
                    // 上市时抽中的图标风格下标：客户端画徽标时要用同一个
                    state.logoStyle(),
                    vacancySeconds));
            if (companies.size() >= NewsSnapshotPayload.MAX_COMPANIES) {
                break;
            }
        }

        List<NewsSnapshotPayload.ItemView> items = new ArrayList<>();
        int count = Math.min(data.items().size(), NewsSnapshotPayload.MAX_ITEMS);
        for (int i = 0; i < count; i++) {
            NewsItem item = data.items().get(i);
            items.add(new NewsSnapshotPayload.ItemView(item.id(), item.companyId(), item.eventId(),
                    item.sectorId(), (int) Math.round(item.percent() * 10000.0D), item.day(),
                    item.marketWide(), item.chainFrom(), item.ceoBefore(), item.ceoAfter(),
                    item.actor()));
        }
        int intervalSeconds = Math.max(1, MarketEventManager.intervalTicks(data) / 20);
        return new NewsSnapshotPayload((int) day, data.issue(), testMode, data.customMode(),
                intervalSeconds, companies, items);
    }
}
