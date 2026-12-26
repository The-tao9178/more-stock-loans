package cn.blockforge.generated.morestockloans.net;

import cn.blockforge.generated.morestockloans.client.LoanClientState;
import cn.blockforge.generated.morestockloans.data.BankDefinition;
import cn.blockforge.generated.morestockloans.data.LoanContract;
import cn.blockforge.generated.morestockloans.data.LoanData;
import cn.blockforge.generated.morestockloans.data.LoanLimits;
import cn.blockforge.generated.morestockloans.data.PlayerOffer;
import cn.blockforge.generated.morestockloans.logic.LoanManager;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 贷款系统的网络层：一个「请求」包 + 一个「快照」包。
 *
 * <p>快照什么时候推：
 * <ul>
 *   <li>自己打开界面 / 做了一次操作：立刻回一份；</li>
 *   <li><b>别人改了挂单</b>：这一层会记着「谁正开着贷款界面」，只给这些人补推一份，
 *       所以两个人同时开着界面时，一个人发布，另一个人半秒内就能看到，不用重开。
 *       推送由 {@link #pushOffersIfChanged(MinecraftServer)} 在服务器 tick 里统一做，
 *       而且同一个版本的挂单只推一次、最快 0.5 秒一轮，不会因为有人刷屏变成每 tick 发包。</li>
 * </ul>
 *
 * <p>没开界面的人一个包都不收；关掉界面（或掉线）就从名单里摘掉。
 */
public final class LoanNetworking {
    /** 正开着贷款界面的玩家。用并发集合是因为网络回调和服务器 tick 都可能碰它。 */
    private static final Set<UUID> viewers = ConcurrentHashMap.newKeySet();
    /** 上一次把这些玩家的界面刷到「第几版挂单」；-1 表示还没推过。 */
    private static long pushedOfferVersion = -1L;
    /** 两次推送之间至少隔几个 tick（10 tick = 0.5 秒）：够快，又不会一坨包同时发出去。 */
    private static final int PUSH_COOLDOWN_TICKS = 10;
    /** 冷却还剩几个 tick。 */
    private static int pushCooldown;

    private LoanNetworking() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        // 版本号跟着「包里的字段」走：这一版报纸快照多了自定义模式开关和事件刷新间隔，
        // 主/客版本不一致时让 NeoForge 直接判定不兼容（客户端连不上），
        // 而不是解包解一半崩掉。
        PayloadRegistrar registrar = event.registrar("12");
        registrar.playToServer(LoanActionPayload.TYPE, LoanActionPayload.STREAM_CODEC, LoanNetworking::handleAction);
        registrar.playToClient(LoanSnapshotPayload.TYPE, LoanSnapshotPayload.STREAM_CODEC, LoanNetworking::handleSnapshot);
        // 「股市热点」报纸/手机 App 的同步包：和贷款包同一套协议版本，少一个注册器
        registrar.playToServer(NewsActionPayload.TYPE, NewsActionPayload.STREAM_CODEC, NewsNetworking::handleAction);
        registrar.playToClient(NewsSnapshotPayload.TYPE, NewsSnapshotPayload.STREAM_CODEC, NewsNetworking::handleSnapshot);
        // 报纸「行情版」的报价表：打开那一页才拉，关掉就停
        registrar.playToClient(BoardPayload.TYPE, BoardPayload.STREAM_CODEC, NewsNetworking::handleBoard);
        // 「股神」面板（测试模式）里的操作：改刷新间隔、触发事件、上市/退市、改评级……
        registrar.playToServer(StockGodPayload.TYPE, StockGodPayload.STREAM_CODEC, NewsNetworking::handleGod);
    }

    private static void handleSnapshot(LoanSnapshotPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> LoanClientState.update(payload));
    }

    private static void handleAction(LoanActionPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || player.getServer() == null) {
                return;
            }
            MinecraftServer server = player.getServer();
            Component feedback = null;
            switch (payload.action()) {
                case LoanActionPayload.ACTION_SYNC -> {
                    // 只刷新界面，不用回话
                }
                case LoanActionPayload.ACTION_BANK_BORROW ->
                        feedback = LoanManager.borrow(player, payload.target(), payload.amount());
                case LoanActionPayload.ACTION_REPAY ->
                        feedback = LoanManager.repay(player, uuid(payload.target()), payload.amount());
                case LoanActionPayload.ACTION_SETTLE_EARLY ->
                        feedback = LoanManager.settleEarly(player, uuid(payload.target()));
                case LoanActionPayload.ACTION_OFFER_CREATE ->
                        feedback = LoanManager.createOffer(player,
                                payload.flag() != LoanActionPayload.FLAG_BORROW_REQUEST,
                                payload.target(), payload.amount(), payload.termDays(), payload.rate(),
                                payload.lateRate(), payload.graceDays(), payload.mode());
                case LoanActionPayload.ACTION_OFFER_ACCEPT ->
                        feedback = LoanManager.acceptOffer(player, uuid(payload.target()), payload.termDays());
                case LoanActionPayload.ACTION_OFFER_CANCEL ->
                        feedback = LoanManager.cancelOffer(player, uuid(payload.target()));
                case LoanActionPayload.ACTION_FORCE_LIQUIDATE -> {
                    feedback = LoanManager.forceLiquidate(player);
                    // 主模组那边的余额/持仓也变了，顺手推一份新行情给所有人
                    MarketManager.broadcast(server);
                }
                case LoanActionPayload.ACTION_REMIND ->
                        feedback = LoanManager.remind(player, uuid(payload.target()));
                case LoanActionPayload.ACTION_SET_DUE ->
                        feedback = LoanManager.setDueDay(player, uuid(payload.target()), payload.amount());
                case LoanActionPayload.ACTION_SET_BANK ->
                        feedback = LoanManager.setBankRule(player, payload.target(), payload.rate(),
                                payload.termDays(), payload.graceDays(), payload.lateRate(),
                                payload.amount());
                case LoanActionPayload.ACTION_RESET_BANK ->
                        feedback = LoanManager.resetBankRule(player, payload.target());
                case LoanActionPayload.ACTION_OPEN_BANK ->
                        feedback = LoanManager.openBank(player, payload.target(), payload.rate(),
                                payload.termDays(), payload.graceDays(), payload.lateRate(),
                                payload.amount(), payload.minAmount(), payload.mode(),
                                (payload.flag() & LoanActionPayload.FLAG_BANK_LIQUIDATE_ON_DEFAULT) != 0);
                case LoanActionPayload.ACTION_CLOSE_BANK ->
                        feedback = LoanManager.closeBank(player, payload.target());
                case LoanActionPayload.ACTION_SET_BANK_LIMIT ->
                        feedback = LoanManager.setBankLimit(player, (int) payload.amount());
                case LoanActionPayload.ACTION_SET_LIQUIDATION_LINE ->
                        feedback = LoanManager.setLiquidationLine(player, (int) payload.amount());
                case LoanActionPayload.ACTION_SCREEN_OPEN -> registerViewer(player);
                case LoanActionPayload.ACTION_SCREEN_CLOSE -> unregisterViewer(player.getUUID());
                default -> {
                    // 未知动作直接忽略
                }
            }
            if (feedback != null) {
                player.displayClientMessage(feedback, false);
            }
            // 关界面不用再回一份快照（人已经走了，省一个包）
            if (payload.action() != LoanActionPayload.ACTION_SCREEN_CLOSE) {
                sendTo(player);
            }
            // 借款成功后主模组界面上的余额也变了，让他看到的就是新数字
            if (payload.action() == LoanActionPayload.ACTION_BANK_BORROW
                    || payload.action() == LoanActionPayload.ACTION_REPAY
                    || payload.action() == LoanActionPayload.ACTION_SETTLE_EARLY) {
                MarketManager.sendTo(player);
            }
        });
    }

    private static UUID uuid(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    /** 把当前玩家的贷款快照推给他。 */
    public static void sendTo(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        PacketDistributor.sendToPlayer(player, snapshot(server, player));
    }

    // ---- 实时刷新：只给「正开着贷款界面」的人补推 ----

    /** 客户端打开贷款界面：登记成实时刷新的目标（重复登记没关系，是个集合）。 */
    public static void registerViewer(ServerPlayer player) {
        viewers.add(player.getUUID());
    }

    /** 客户端关掉贷款界面：不再给这个人推。 */
    public static void unregisterViewer(UUID playerId) {
        if (playerId != null) {
            viewers.remove(playerId);
        }
    }

    /**
     * 服务器开/停时清空名单：换存档、单人世界重开以后，上一局留下的 UUID 都不作数了，
     * 不清的话每次都会去查一遍已经不在的玩家。
     */
    public static void resetViewers() {
        viewers.clear();
        pushedOfferVersion = -1L;
        pushCooldown = 0;
    }

    /**
     * 服务器每 tick 调一次：挂单列表变了、而且有人在看界面，就给这些人补推一份新快照。
     *
     * <p>几点考虑：
     * <ul>
     *   <li>没人在看界面时直接返回，连存档都不读，平时开销是零；</li>
     *   <li>版本号相同就什么都不做——同一个变化只推一次，不会每 tick 重复发；</li>
     *   <li>最快 0.5 秒一轮（{@link #PUSH_COOLDOWN_TICKS}）：几个人同时发布时会把变化并成一次推送，
     *       而不是一人一份连发好几轮。做操作的那个人本来就会立刻收到自己的快照，不受这个限制。</li>
     * </ul>
     */
    public static void pushOffersIfChanged(MinecraftServer server) {
        if (viewers.isEmpty()) {
            return;
        }
        if (pushCooldown > 0) {
            pushCooldown--;
            return;
        }
        long version = LoanManager.data(server).offerVersion();
        if (version == pushedOfferVersion) {
            return;
        }
        pushedOfferVersion = version;
        pushCooldown = PUSH_COOLDOWN_TICKS;
        for (UUID id : new ArrayList<>(viewers)) {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player == null) {
                // 已经掉线了：顺手摘掉，名单不会越攒越大
                viewers.remove(id);
                continue;
            }
            PacketDistributor.sendToPlayer(player, snapshot(server, player));
        }
    }

    public static LoanSnapshotPayload snapshot(MinecraftServer server, ServerPlayer viewer) {
        LoanData data = LoanManager.data(server);
        long today = LoanManager.today(server);
        UUID id = viewer.getUUID();

        // 银行行用「现在生效」的规则（房主改过就是改完的），不是数据包里的原始值
        List<LoanSnapshotPayload.BankView> banks = new ArrayList<>();
        for (BankDefinition bank : LoanManager.banks(server)) {
            banks.add(new LoanSnapshotPayload.BankView(bank.id(), bank.nameKey(), bank.ratePerDay(),
                    bank.termDays(), bank.minAmount(), bank.maxAmount(),
                    data.activeCount(id, bank.id()), bank.maxActive(), bank.mode().ordinal(),
                    bank.lateRatePerDay(), bank.graceDays()));
        }

        List<LoanSnapshotPayload.ContractView> contracts = new ArrayList<>();
        for (LoanContract contract : data.contractsOf(id)) {
            contracts.add(new LoanSnapshotPayload.ContractView(contract.id().toString(),
                    contract.lenderName(), contract.principal(), contract.remaining(),
                    contract.interestLeft(), contract.dailyRate(), contract.status().ordinal(),
                    contract.dueDay() - today, contract.overdueDays(), contract.mode().ordinal()));
        }
        // 未结清的排前面，剩下的按到期日
        contracts.sort(Comparator
                .comparingInt((LoanSnapshotPayload.ContractView view) -> view.status() == 3 ? 1 : 0)
                .thenComparingLong(LoanSnapshotPayload.ContractView::daysToDue));

        List<LoanSnapshotPayload.OfferView> offers = new ArrayList<>();
        for (PlayerOffer offer : data.offersFor(id)) {
            if (offer.expired(today)) {
                continue;
            }
            offers.add(new LoanSnapshotPayload.OfferView(offer.id().toString(), offer.ownerName(),
                    offer.principal(), offer.dailyRate(), offer.termDays(), offer.lending(),
                    offer.ownerId().equals(id), offer.targeted(), offer.incomingFor(id),
                    offer.expiresDay() - today, offer.targetName()));
        }
        // 排序：点名给我的排最前，其次是公开单，最后是我自己挂的；同组里金额大的先看
        offers.sort(Comparator
                .comparingInt((LoanSnapshotPayload.OfferView view) -> view.incoming() ? 0 : view.mine() ? 2 : 1)
                .thenComparing(Comparator.comparingLong(LoanSnapshotPayload.OfferView::principal).reversed()));

        // 收账：我作为放贷方放出去的合同。未结清的排前面，再按到期日排。
        List<LoanSnapshotPayload.LenderView> lending = new ArrayList<>();
        for (LoanContract contract : data.contractsToLender(id)) {
            lending.add(new LoanSnapshotPayload.LenderView(contract.id().toString(),
                    contract.borrowerName(), contract.principal(), contract.remaining(),
                    contract.interestLeft(), contract.dailyRate(), contract.status().ordinal(),
                    contract.dueDay() - today, contract.overdueDays(), contract.paidTotal()));
        }
        lending.sort(Comparator
                .comparingInt((LoanSnapshotPayload.LenderView view) -> view.status() == 3 ? 1 : 0)
                .thenComparingLong(LoanSnapshotPayload.LenderView::daysToDue));

        // 管理页签：只有管理员/房主才收「全服未结清合同」这份列表（别人拿到也没用，还多占带宽）
        boolean canManage = LoanManager.canManageRepayment(viewer);
        List<LoanSnapshotPayload.AdminView> admin = new ArrayList<>();
        if (canManage) {
            for (LoanContract contract : data.activeContracts()) {
                admin.add(new LoanSnapshotPayload.AdminView(contract.id().toString(),
                        contract.borrowerName(), contract.lenderName(), contract.principal(),
                        contract.remaining(), contract.status().ordinal(),
                        contract.dueDay() - today, contract.overdueDays()));
            }
            // 快到期的排前面：管理员打开就能看到最该处理的几笔
            admin.sort(Comparator.comparingLong(LoanSnapshotPayload.AdminView::daysToDue));
        }

        long cash = MarketManager.balance(server, viewer);
        // 抵押与强平相关的数字：界面上要能直接看到「能借多少」「离强平线还有多远」
        boolean mortgage = cn.blockforge.generated.morestockloans.logic.LoanRules.mortgageEnabled(server);
        long mortgageLimit = LoanManager.availableMortgage(server, viewer);
        double position = MarketManager.positionValue(MarketManager.data(server), id);
        long arrearsTotal = data.totalArrears(id);
        List<LoanSnapshotPayload.ArrearView> arrears = new ArrayList<>();
        for (java.util.Map.Entry<String, Long> entry : data.arrearsOf(id).entrySet()) {
            cn.blockforge.generated.morestockloans.data.DynamicBank bank = data.bank(entry.getKey());
            String name = bank == null ? entry.getKey() : bank.name();
            arrears.add(new LoanSnapshotPayload.ArrearView(name, entry.getValue()));
        }
        return new LoanSnapshotPayload(cash, data.debtOf(id), LoanManager.banDaysLeft(server, id),
                data.lenderPayout(id), canManage, mortgage, mortgageLimit, position,
                LoanManager.creditScore(server, id),
                (int) Math.round(LoanManager.creditFactor(server, id) * 100.0D),
                arrearsTotal, arrears, banks, contracts, offers, lending, admin, data.bankLimit(),
                LoanLimits.liquidationPercent(data.liquidationRatio()));
    }
}
