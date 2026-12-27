package cn.blockforge.generated.morestockloans.logic;

import cn.blockforge.generated.morestockloans.data.BankDefinition;
import cn.blockforge.generated.morestockloans.data.BankOverride;
import cn.blockforge.generated.morestockloans.data.BankRegistry;
import cn.blockforge.generated.morestockloans.data.BankRules;
import cn.blockforge.generated.morestockloans.data.CreditRecord;
import cn.blockforge.generated.morestockloans.data.DynamicBank;
import cn.blockforge.generated.morestockloans.data.LoanContract;
import cn.blockforge.generated.morestockloans.data.LoanData;
import cn.blockforge.generated.morestockloans.data.LoanLimits;
import cn.blockforge.generated.morestockloans.data.LoanMode;
import cn.blockforge.generated.morestockloans.data.LoanStatus;
import cn.blockforge.generated.morestockloans.data.PlayerOffer;
import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.sharedstockexchange.market.MarketFormat;
import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import cn.blockforge.generated.sharedstockexchange.market.MarketMath;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * 贷款系统的服务器端逻辑：借钱、还款、每天结算、逾期/违约惩罚、玩家之间的报价。
 *
 * <p>几个关键决定，写在这里免得以后改坏：
 * <ul>
 *   <li><b>只在游戏日变化时结算</b>：{@link #tick} 每次 tick 只做一次 long 比较，
 *       新的一天才会真正跑循环。不是每 tick 算利息，也不存在 20 次/秒的扣款。</li>
 *   <li><b>同一天只算一次</b>：{@link LoanData#lastSettledDay} 和每份合同的
 *       lastSettledDay / lastChargedDay 都在存档里。读档、重进、多人同时在线、时间跳跃，
 *       都靠这几个数兜住，不会重复计息、也不会重复扣款。</li>
 *   <li><b>到期自动扣款先利息后本金，现金不够就扣成负数</b>：这是这一版按需求改的行为——
 *       先扣手里的现金，扣到 0 以后再继续扣，余额变成负数，负数就是没还上的欠款。
 *       玩家之后赚到的 EMC（卖东西、交易所卖出）会先把负数填回 0。
 *       唯一的例外是主模组钱包写不进去（等价交换没响应）时，这次扣款取消，按逾期记录。</li>
 *   <li><b>负数只由贷款产生</b>：开服时自动关掉主模组的「买股票可以透支」负债功能，
 *       并用 {@code MarketManagerMixin} 保证关开关/玩家上线都不会把贷款扣出来的负数清零。</li>
 *   <li><b>违约只禁贷 + （可选）调主模组的强制平仓</b>：第一阶段不自动卖股票，
 *       要卖也只走主模组自己的强平逻辑，不在这里另写一套卖出代码。</li>
 * </ul>
 */
public final class LoanManager {
    /** 结清的合同在存档里保留多少游戏日（再久就清掉，控制存档大小）。 */
    private static final long SETTLED_KEEP_DAYS = 90L;

    /** 防重入：主模组强平的回调里又去调还款，别绕成套娃。 */
    private static boolean inLiquidation;

    private LoanManager() {
    }

    // ---- 基础设施 ----

    public static LoanData data(MinecraftServer server) {
        DimensionDataStorage storage = server.overworld().getDataStorage();
        LoanData loaded = storage.computeIfAbsent(LoanData.READER, LoanData::new, LoanData.NAME);
        // 强平线是「存档里的一项设置」，但主模组那边读的是一个静态值（见 LiquidationLine）：
        // 每次取存档顺手校准一次（值没变就只是一次比较），换存档、读档、单人重开都不会串。
        LiquidationLine.set(loaded.liquidationRatio());
        return loaded;
    }

    /** 现在第几个游戏日（1 天 = 24000 tick，不受睡觉影响）。 */
    public static long today(MinecraftServer server) {
        long day = server.overworld().getDayTime() / 24000L;
        return Math.max(0L, day);
    }

    private static String money(long value) {
        return MarketFormat.emc((double) value);
    }

    private static Component line(String key, ChatFormatting style, Object... args) {
        return Component.translatable(key, args).withStyle(style);
    }

    // ---- 每天结算 ----

    /**
     * 服务器 tick 调用。只有「游戏日变了」才真正结算，平时就是一次 long 比较，开销可以忽略。
     */
    public static void tick(MinecraftServer server) {
        LoanData data = data(server);
        long today = today(server);
        long lastSettled = data.lastSettledDay();
        if (today == lastSettled) {
            // 今天已经结过了：一律不重复计息、不重复扣款
            return;
        }
        if (today < lastSettled) {
            // 时间被往回拨了（换存档、/time set 到更早）：把进度对齐，但不倒扣利息，
            // 也不把这个「未来」的日子永远记着，否则以后再也不结算了
            data.setLastSettledDay(today);
            return;
        }
        data.setLastSettledDay(today);
        settleAll(server, data, today);
        // 银行也会像现实里一样倒闭、开张：每天看一眼（见 BankMarket）
        BankMarket.daily(server, data, today);
        // 信用分也每天走一格：坏信用慢慢修复、好信用慢慢衰减
        data.tickCredits(today);
        // 每天顺手清理：过期报价、很早之前就结清的合同、早就过期的禁贷记录
        data.pruneExpiredOffers(today);
        data.pruneSettled(today, SETTLED_KEEP_DAYS);
        data.pruneBans(today);
    }

    /** 把所有未结清的合同推到今天。上线、下线、时间跳跃都走这一个入口。 */
    public static void settleAll(MinecraftServer server, LoanData data, long today) {
        // 复制一份再遍历：结算过程中会结清合同、可能会加新合同，直接遍历会翻车
        for (LoanContract contract : new ArrayList<>(data.contracts())) {
            if (contract.settled()) {
                continue;
            }
            ServerPlayer online = server.getPlayerList().getPlayer(contract.borrowerId());
            try {
                settleContract(server, data, contract, today, online);
            } catch (RuntimeException exception) {
                // 一份合同算坏了不能拖累其他合同，也不能让服务器 tick 崩掉
                MoreStockLoans.LOGGER.error("[更多炒股] 结算合同 {} 出错", contract.id(), exception);
            }
        }
        pushUpdates(server, data);
    }

    /**
     * 每天结算后，把新数据推给「有贷款/报价在身上」的在线玩家。
     * 只推给相关的人，而且一天只推一次，不会占带宽。
     */
    private static void pushUpdates(MinecraftServer server, LoanData data) {
        if (server.getPlayerList().getPlayers().isEmpty()) {
            return;
        }
        java.util.Set<UUID> involved = new java.util.HashSet<>();
        for (LoanContract contract : data.contracts()) {
            if (!contract.settled()) {
                involved.add(contract.borrowerId());
                if (contract.lenderId() != null) {
                    involved.add(contract.lenderId());
                }
            }
        }
        for (PlayerOffer offer : data.offers()) {
            involved.add(offer.ownerId());
            if (offer.targetId() != null) {
                involved.add(offer.targetId());
            }
        }
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            if (involved.contains(online.getUUID())) {
                cn.blockforge.generated.morestockloans.net.LoanNetworking.sendTo(online);
                // 自动扣款可能把余额扣成负数：主模组界面上的余额也一起推新，
                // 不然要等它自己 5 秒一次的行情同步，玩家会看到「刚扣完还是旧数字」
                MarketManager.sendTo(online);
            }
        }
    }

    /** 只结算一个玩家的合同（他上线时用，代价是 O(自己的合同数)）。 */
    public static void settlePlayer(MinecraftServer server, ServerPlayer player) {
        LoanData data = data(server);
        long today = today(server);
        for (LoanContract contract : new ArrayList<>(data.contractsOf(player.getUUID()))) {
            if (contract.settled()) {
                continue;
            }
            settleContract(server, data, contract, today, player);
        }
    }

    private static void settleContract(MinecraftServer server, LoanData data, LoanContract contract,
                                       long today, ServerPlayer online) {
        // 时间被往回拨：直接把进度对齐，不倒扣利息
        if (contract.lastSettledDay() > today) {
            contract.setLastSettledDay(today);
            contract.setLastChargedDay(today);
            data.setDirty();
            return;
        }
        long days = Math.min(today - contract.lastSettledDay(), LoanLimits.MAX_ACCRUAL_DAYS);
        if (days > 0L) {
            for (long i = 0; i < days; i++) {
                contract.accrueOneDay();
            }
            contract.setLastSettledDay(today);
            data.setDirty();
        }
        if (contract.settled()) {
            return;
        }

        if (online == null) {
            // 离线玩家：利息照算（这是合同里的账，不涉及扣钱），但今天不扣款、不涨逾期天数，
            // 等他上线当天一次性补扣——离线时写钱会把账算到别人头上。
            if (contract.requiredToday(today) > 0L && contract.status() == LoanStatus.ACTIVE) {
                contract.setStatus(LoanStatus.OVERDUE);
                data.setDirty();
            }
            return;
        }

        long required = contract.requiredToday(today);
        if (required <= 0L) {
            if (contract.status() == LoanStatus.OVERDUE) {
                contract.setStatus(LoanStatus.ACTIVE);
                data.setDirty();
            }
            return;
        }
        // 同一天只自动扣一次
        if (contract.lastChargedDay() >= today) {
            return;
        }
        contract.setLastChargedDay(today);

        // 到期自动扣款：先扣现金，不够就继续扣成负数（负数就是欠款，见类注释）。
        long cashBefore = LoanCash.cash(online);
        long charged = LoanCash.takeForced(online, required);
        if (charged > 0L) {
            long used = contract.applyPayment(charged);
            if (used > 0L) {
                payLender(server, data, contract, used);
            }
            data.setDirty();
        }
        long left = contract.remaining();
        if (left <= 0L) {
            contract.refreshStatus();
            data.clearBan(contract.borrowerId());
            data.setDirty();
            notify(online, "message.more_stock_loans.chat.settled", ChatFormatting.GREEN,
                    LoanNames.of(contract.lenderName()), money(contract.principal()));
            if (charged > cashBefore) {
                // 这次把余额扣穿了：说清楚现在欠多少、是怎么来的，免得看到负数一头雾水
                notify(online, "message.more_stock_loans.chat.settled_overdraft", ChatFormatting.RED,
                        money(LoanCash.cash(online)), money(charged - cashBefore));
            }
            return;
        }

        // 今天该还的还完了：就算以前逾期过，也回到「正常」（罚息已经记在利息里，
        // 下一期照样要还，所以不会因为回到正常就白送）。
        long unpaid = Math.max(required - charged, 0L);
        if (unpaid <= 0L) {
            if (contract.status() == LoanStatus.OVERDUE) {
                contract.setStatus(LoanStatus.ACTIVE);
            }
            data.setDirty();
            return;
        }

        // 没扣完（或一分没扣到）→ 记逾期：先按「没还上的那部分」算罚息，再看要不要判违约
        long penalty = contract.applyOverdueDay(unpaid);
        // 经常拖着不还：信用分跟着掉（同一游戏日只扣一次）
        data.credit(contract.borrowerId()).onOverdue(today);
        if (contract.status() != LoanStatus.DEFAULTED) {
            contract.setStatus(LoanStatus.OVERDUE);
        }
        data.setDirty();
        if (contract.lastNoticeDay() != today) {
            contract.setLastNoticeDay(today);
            notify(online, "message.more_stock_loans.chat.overdue", ChatFormatting.RED,
                    money(charged), money(left), money(penalty));
        }
        // 高风险（日息 ≥ 2%）的贷款不等宽限期：逾期当天就把股票卖了先还贷。
        // 这是「贷款 + 强制平仓」结合起来的风险：借高利贷冲股票，套住了当天就被平。
        if (contract.riskLevel() >= LoanRisk.HIGH) {
            liquidateForDebt(server, data, contract, online, today, true);
            if (contract.settled()) {
                // 卖出来的钱刚好把这笔还清了：不算违约，也不该继续挂「逾期」的牌子
                if (!data.hasDefaulted(contract.borrowerId())) {
                    data.clearBan(contract.borrowerId());
                }
                data.setDirty();
                return;
            }
        }
        if (contract.overdueDays() > contract.graceDays()) {
            defaultContract(server, data, contract, online, today);
        }
    }

    private static void defaultContract(MinecraftServer server, LoanData data, LoanContract contract,
                                        ServerPlayer online, long today) {
        contract.setStatus(LoanStatus.DEFAULTED);
        data.ban(contract.borrowerId(), today + LoanLimits.DEFAULT_BAN_DAYS);
        data.setDirty();
        if (contract.penaltyApplied()) {
            return;
        }
        contract.markPenaltyApplied();
        // 判违约是征信上的大事：信用分一次掉一大截（每份合同只掉一次）
        data.credit(contract.borrowerId()).onDefault(today);
        data.setDirty();
        notify(online, "message.more_stock_loans.chat.defaulted", ChatFormatting.DARK_RED,
                money(contract.remaining()), LoanLimits.DEFAULT_BAN_DAYS);
        if (contract.liquidationOnDefault()) {
            // 违约惩罚：走主模组自己的强制平仓（卖持仓，我们不另写一套卖出逻辑），
            // 卖出来的钱先还这笔贷款，剩下的才留在余额里。
            liquidateForDebt(server, data, contract, online, today, false);
            if (contract.settled() && !data.hasDefaulted(contract.borrowerId())) {
                // 平仓的钱把欠款填平了：人都还清了，禁贷就没有意义
                data.clearBan(contract.borrowerId());
                data.setDirty();
            }
        }
    }

    /**
     * 逾期/违约的惩罚：强制平仓 + 卖出来的钱先还贷。
     *
     * <p>为什么两步都要做：主模组的 {@link MarketManager#liquidate} 只负责「把股票按现价卖掉，钱进余额」。
     * 钱进了余额不等于贷款还了，所以紧接着调 {@link #repayFromCash} 把能还的还掉——
     * 这才是「贷款和强制平仓结合」：借了钱冲股票，一旦还不上，股票先没，钱也先抵债。
     *
     * <p>几道闸门，避免变成每天白卖一次：
     * <ul>
     *   <li>同一份合同一天最多触发一次（{@code lastLiquidateDay}）；</li>
     *   <li>一股都没持有时直接跳过（卖不存在的股票没意义，也别发一条空消息）；</li>
     *   <li>离线玩家不碰（离线写不进钱包，卖股票会变成钱凭空消失）。</li>
     * </ul>
     */
    private static void liquidateForDebt(MinecraftServer server, LoanData data, LoanContract contract,
                                         ServerPlayer online, long today, boolean overdue) {
        if (online == null || contract.lastLiquidateDay() == today) {
            return;
        }
        double position = MarketManager.positionValue(MarketManager.data(server), online.getUUID());
        if (position <= 0.0D) {
            return;
        }
        contract.setLastLiquidateDay(today);
        data.setDirty();
        // 和主模组同一个口径算强平线：权益 < 持仓变现价值 x 10% 就该被平
        long cashBefore = LoanCash.cash(online);
        double line = MarketMath.maintenanceLine(position);
        double equity = MarketMath.equityOf((double) cashBefore, position);
        if (equity < line) {
            // 先明说「已经跌破强平线」，玩家才知道股票不是莫名其妙没的
            notify(online, "message.more_stock_loans.chat.margin_line_breached", ChatFormatting.DARK_RED,
                    money((long) equity), money((long) line), money((long) Math.max(position, 0.0D)));
        }
        Component result = MarketManager.liquidate(online, "");
        long repaid = repayFromCash(server, data, online);
        notify(online, overdue
                        ? "message.more_stock_loans.chat.liquidated_risky"
                        : "message.more_stock_loans.chat.liquidated",
                ChatFormatting.GOLD, result, money(repaid));
        // 卖出所得不够还的那部分：不再无限期挂在合同上，直接记进余额负数（欠这家银行）
        long shortfall = convertShortfall(server, data, online, contract);
        if (shortfall > 0L) {
            data.reconcileArrears(online.getUUID(), LoanCash.cash(online));
        }
        // 卖完之后的余额/持仓都变了，界面上要立刻是新数字（不用等主模组自己 5 秒一次的同步）
        MarketManager.sendTo(online);
    }

    /**
     * 把「平仓后还不上」的银行贷款都落地成余额负数，并记清欠的是哪家银行。
     *
     * <p>这一步对应现实里的「银行处置完抵押品，不足部分变成你的欠款」：
     * 合同就此结清（不再滚利息），欠款挪到余额上——账本仍然是主模组那一个，
     * 只是把「欠银行多少」单独记一份，界面能说清是哪家、聊天也会提示。
     *
     * <p>玩家之间的借贷不走这里：那是私人债务，卖股票也不代表能强制抵债，
     * 继续按合同挂着，等放贷方自己催。
     *
     * @return 这次转成余额负数的总额
     */
    private static long convertShortfall(MinecraftServer server, LoanData data, ServerPlayer player,
                                         LoanContract focus) {
        long total = 0L;
        List<LoanContract> open = new ArrayList<>();
        for (LoanContract contract : data.contractsOf(player.getUUID())) {
            if (contract.settled() || !contract.bankLoan() || contract.remaining() <= 0L) {
                continue;
            }
            // 只把「已经逾期/违约」和「这次触发强平」的合同转成余额欠款：
            // 还在正常还款期内的低息长期贷款不会被殃及，仍然是原合同、原利息。
            boolean hit = contract == focus
                    || contract.status() == LoanStatus.OVERDUE
                    || contract.status() == LoanStatus.DEFAULTED;
            if (hit) {
                open.add(contract);
            }
        }
        open.sort(Comparator
                .comparingInt(LoanContract::riskLevel).reversed()
                .thenComparingLong(LoanContract::dueDay));
        for (LoanContract contract : open) {
            long left = contract.remaining();
            if (left <= 0L) {
                continue;
            }
            long charged = LoanCash.takeForced(player, left);
            if (charged <= 0L) {
                break;
            }
            contract.applyPayment(charged);
            contract.refreshStatus();
            data.addArrears(player.getUUID(), contract.bankId(), charged);
            total = Math.min(Long.MAX_VALUE, total + charged);
            notify(player, "message.more_stock_loans.chat.liquidated_shortfall", ChatFormatting.DARK_RED,
                    money(charged), LoanNames.of(contract.lenderName()), money(LoanCash.cash(player)));
        }
        if (total > 0L) {
            data.setDirty();
            // 强制平仓后余额是负数：这种情况要禁贷并记录下来，不然等于白借
            data.ban(player.getUUID(), today(server) + LoanLimits.DEFAULT_BAN_DAYS);
        }
        return total;
    }

    /**
     * 主模组自己的「每秒巡一次保证金」把股票平掉以后，由 Mixin 调过来。
     *
     * <p>主模组那边不知道玩家欠着银行的钱，卖出所得只会躺在余额上。这里接一手：
     * 先把余额拿去还贷，还不上再走 {@link #convertShortfall} 记成欠银行的负数。
     * 用 {@code inLiquidation} 防重入，避免和 {@link #liquidateForDebt} 互相调用。
     */
    public static void afterExternalLiquidation(MinecraftServer server, ServerPlayer player) {
        if (server == null || player == null || inLiquidation) {
            return;
        }
        inLiquidation = true;
        try {
            LoanData data = data(server);
            long repaid = repayFromCash(server, data, player);
            if (repaid > 0L) {
                notify(player, "message.more_stock_loans.chat.liquidated_repaid_debt", ChatFormatting.GOLD,
                        money(repaid), money(data.debtOf(player.getUUID())));
            }
            long shortfall = convertShortfall(server, data, player, null);
            if (shortfall > 0L || repaid > 0L) {
                data.reconcileArrears(player.getUUID(), LoanCash.cash(player));
                MarketManager.sendTo(player);
            }
        } finally {
            inLiquidation = false;
        }
    }

    /**
     * 拿玩家现在手里（正数）的现金去还他所有没结清的贷款，先还最急、风险最高的那几笔。
     *
     * <p>只动正数余额：负数本身就是欠款（见 {@link LoanCash} 的说明），
     * 把负数再扣一次等于重复记债。
     *
     * @return 这次一共还掉多少 EMC
     */
    private static long repayFromCash(MinecraftServer server, LoanData data, ServerPlayer player) {
        long cash = LoanCash.cash(player);
        if (cash <= 0L) {
            return 0L;
        }
        List<LoanContract> open = new ArrayList<>();
        for (LoanContract contract : data.contractsOf(player.getUUID())) {
            if (!contract.settled()) {
                open.add(contract);
            }
        }
        // 先还风险高的，再还快到期的一批
        open.sort(Comparator
                .comparingInt(LoanContract::riskLevel).reversed()
                .thenComparingLong(LoanContract::dueDay));
        long total = 0L;
        for (LoanContract contract : open) {
            if (cash <= 0L) {
                break;
            }
            long paid = LoanCash.takeUpTo(player, Math.min(cash, contract.remaining()));
            if (paid <= 0L) {
                break;
            }
            long used = contract.applyPayment(paid);
            if (used > 0L) {
                payLender(server, data, contract, used);
                total += used;
                cash -= paid;
            }
        }
        if (total > 0L) {
            data.setDirty();
        }
        return total;
    }

    /** 借款方还的钱转给放贷方：在线直接进钱包，离线记成「应收」，上线补发。 */
    private static void payLender(MinecraftServer server, LoanData data, LoanContract contract, long amount) {
        if (amount <= 0L || contract.lenderId() == null) {
            return;
        }
        ServerPlayer lender = server.getPlayerList().getPlayer(contract.lenderId());
        if (lender != null && LoanCash.give(lender, amount)) {
            notify(lender, "message.more_stock_loans.chat.lender_received", ChatFormatting.GOLD,
                    money(amount), contract.borrowerName());
        } else {
            data.addLenderPayout(contract.lenderId(), amount);
        }
    }

    private static void notify(ServerPlayer player, String key, ChatFormatting style, Object... args) {
        // 服务端没有语言文件时 getString 会炸，这里只构造 Component，交给客户端翻译
        player.displayClientMessage(Component.translatable(key, args).withStyle(style), false);
    }

    // ---- 银行借贷 ----

    /**
     * 抵押机制开着时，这个人最多能欠多少（总额，含已经欠的）。
     *
     * <p>算法照现实里的股票质押：持仓「现在卖掉能拿回多少」× {@link LoanRules#MORTGAGE_RATIO}，
     * 再加一笔固定的小额信用（{@link LoanLimits#MORTGAGE_BASE_CREDIT}，让刚开局没股票的人也能周转一下）。
     * 只算持仓、不算现金——不然借到手的钱又能当抵押再借，杠杆会无限放大。
     */
    public static long mortgageLimit(MinecraftServer server, ServerPlayer player) {
        double position = MarketManager.positionValue(MarketManager.data(server), player.getUUID());
        // 第一档 1000 是无抵押小额信用（新玩家也能借到起步钱）；
        // 再往上才是拿持仓做抵押，这部分的「能借多少」由信用分决定：
        // 700 分约 82%，500 分只剩 59%——这就是「经常欠钱，信用额度会变低」的落点。
        double factor = creditFactor(server, player.getUUID());
        double credit = (double) LoanLimits.MORTGAGE_BASE_CREDIT
                + Math.max(position, 0.0D) * LoanRules.MORTGAGE_RATIO * factor;
        return Math.max(0L, Math.min(LoanLimits.MAX_TOTAL_DEBT, (long) Math.floor(credit)));
    }

    /** 这个人的信用分（新玩家 700）。 */
    public static int creditScore(MinecraftServer server, UUID player) {
        return data(server).creditScore(player);
    }

    /** 信用系数 0.35 ~ 1.00（乘在抵押额度上；界面和命令行都会显示）。 */
    public static double creditFactor(MinecraftServer server, UUID player) {
        return CreditRecord.factorOf(creditScore(server, player));
    }

    /** 抵押口径下「已经欠了多少」：未结清合同 + 余额上已经是负数的那部分。 */
    public static long owedForMortgage(MinecraftServer server, ServerPlayer player) {
        long debt = data(server).debtOf(player.getUUID());
        long overdraft = Math.max(-LoanCash.cash(player), 0L);
        return Math.min(Long.MAX_VALUE, debt + overdraft);
    }

    /** 现在还能借多少（界面显示用，和服务器放款时是同一套算法）。 */
    public static long availableMortgage(MinecraftServer server, ServerPlayer player) {
        return Math.max(0L, mortgageLimit(server, player) - owedForMortgage(server, player));
    }

    /**
     * 这家银行现在真正生效的规则：动态银行的生成值 + 房主/管理员改过的覆盖值。
     * 所有「借多少、多少利息、几天到期」的判断都读这里。
     * 已经倒闭的银行返回 null（不能再借新的，但老合同照常结算）。
     */
    public static BankDefinition bank(MinecraftServer server, String bankId) {
        LoanData data = data(server);
        DynamicBank dynamic = data.bank(bankId);
        if (dynamic == null) {
            // 兼容：世界还没初始化银行、或者数据包里有临时加的银行
            BankDefinition design = BankRegistry.byId(bankId);
            if (design == null) {
                return null;
            }
            return BankRules.effective(design, data.bankOverride(design.id()));
        }
        if (!dynamic.open()) {
            return null;
        }
        return BankRules.effective(dynamic.definition(), data.bankOverride(dynamic.id()));
    }

    /** 这家银行的基础规则（没叠房主覆盖值），改规则时当作「恢复默认」的目标。 */
    public static BankDefinition baseBank(MinecraftServer server, String bankId) {
        DynamicBank dynamic = data(server).bank(bankId);
        if (dynamic != null) {
            return dynamic.definition();
        }
        return BankRegistry.byId(bankId);
    }

    /** 这家银行是不是已经倒闭了（用来给玩家一句更准确的提示）。 */
    public static boolean bankClosed(MinecraftServer server, String bankId) {
        DynamicBank dynamic = data(server).bank(bankId);
        return dynamic != null && !dynamic.open();
    }

    /** 所有还在营业的银行当前生效的规则（按开业顺序）。 */
    public static List<BankDefinition> banks(MinecraftServer server) {
        LoanData data = data(server);
        List<BankDefinition> list = new ArrayList<>();
        for (DynamicBank bank : data.openBanks()) {
            list.add(BankRules.effective(bank.definition(), data.bankOverride(bank.id())));
        }
        if (list.isEmpty()) {
            // 兜底：银行还没初始化时，先按数据包让玩家能借
            for (BankDefinition design : BankRegistry.all()) {
                list.add(BankRules.effective(design, data.bankOverride(design.id())));
            }
        }
        return list;
    }

    public static Component borrow(ServerPlayer player, String bankId, long amount) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        BankDefinition bank = bank(server, bankId);
        if (bank == null) {
            return bankClosed(server, bankId)
                    ? line("message.more_stock_loans.chat.bank_closed_borrow", ChatFormatting.RED)
                    : line("message.more_stock_loans.chat.bank_unknown", ChatFormatting.RED);
        }
        LoanData data = data(server);
        long today = today(server);
        UUID id = player.getUUID();
        if (data.banUntil(id) > today) {
            return line("message.more_stock_loans.chat.blacklisted", ChatFormatting.RED,
                    data.banUntil(id) - today);
        }
        if (data.activeCount(id, null) >= LoanLimits.MAX_ACTIVE_LOANS) {
            return line("message.more_stock_loans.chat.too_many_loans", ChatFormatting.RED,
                    LoanLimits.MAX_ACTIVE_LOANS);
        }
        if (data.activeCount(id, bank.id()) >= bank.maxActive()) {
            return line("message.more_stock_loans.chat.bank_limit", ChatFormatting.RED,
                    LoanNames.of(bank.nameKey()), bank.maxActive());
        }
        if (amount <= 0L) {
            return line("message.more_stock_loans.chat.bad_amount", ChatFormatting.RED);
        }
        if (amount < bank.minAmount()) {
            // 借得比银行起借额度还少：直接说清楚，不偷偷按最低额度放一笔更大的贷
            return line("message.more_stock_loans.chat.below_min", ChatFormatting.RED,
                    LoanNames.of(bank.nameKey()), money(bank.minAmount()));
        }
        long effective = Math.min(amount, bank.maxAmount());
        if (data.debtOf(id) + effective > LoanLimits.MAX_TOTAL_DEBT) {
            return line("message.more_stock_loans.chat.debt_limit", ChatFormatting.RED,
                    money(LoanLimits.MAX_TOTAL_DEBT));
        }
        // 抵押机制（游戏规则 loanMortgage，默认开）：借钱要有抵押物，不能空手套白狼加杠杆
        if (LoanRules.mortgageEnabled(server)) {
            long limit = mortgageLimit(server, player);
            long owed = owedForMortgage(server, player);
            if (owed + effective > limit) {
                double position = MarketManager.positionValue(MarketManager.data(server), id);
                return line("message.more_stock_loans.chat.mortgage_denied", ChatFormatting.RED,
                        money(Math.max(limit - owed, 0L)),
                        money((long) Math.max(position, 0.0D)),
                        MarketFormat.percent(LoanRules.MORTGAGE_RATIO),
                        creditScore(server, id),
                        MarketFormat.percent(creditFactor(server, id)));
            }
        }
        // 先给钱，再签合同：给钱失败（等价交换写不进去）就什么都不变
        if (!LoanCash.give(player, effective)) {
            return line("message.more_stock_loans.chat.cash_write_failed", ChatFormatting.RED);
        }
        LoanContract contract = LoanContract.create(UUID.randomUUID(), LoanContract.Kind.BANK, bank.id(),
                bank.nameKey(), null, id, player.getName().getString(), effective, bank.ratePerDay(),
                bank.termDays(), bank.mode(), bank.lateRatePerDay(), bank.graceDays(),
                bank.liquidationOnDefault(), today);
        data.addContract(contract);
        data.setDirty();
        // 大额贷款有概率登上报纸（「举债入市」）；出错只记日志，绝不把借款流程弄崩
        try {
            cn.blockforge.generated.morestockloans.market.PlayerActivityNews.onLoan(server, player, effective);
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.debug("[更多炒股] 贷款新闻触发失败：{}", exception.getMessage());
        }
        Component message = line("message.more_stock_loans.chat.borrowed", ChatFormatting.GREEN,
                LoanNames.of(bank.nameKey()), money(effective), bank.termDays(),
                MarketFormat.percent(bank.ratePerDay()));
        if (contract.riskLevel() >= LoanRisk.HIGH) {
            // 高风险的钱先提醒一句：逾期当天就会被强制平仓，别等被卖了才知道
            return message.copy().append("\n").append(
                    line("message.more_stock_loans.chat.risk_warning", ChatFormatting.DARK_RED));
        }
        return message;
    }

    // ---- 还款 ----

    /** 主动还款：现金不够就还到 0 为止（绝不扣成负数）。amount <= 0 表示「能还多少还多少」。 */
    public static Component repay(ServerPlayer player, UUID contractId, long amount) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        LoanData data = data(server);
        LoanContract contract = data.contract(contractId);
        if (contract == null || !contract.borrowerId().equals(player.getUUID())) {
            return line("message.more_stock_loans.chat.not_your_loan", ChatFormatting.RED);
        }
        if (contract.settled()) {
            return line("message.more_stock_loans.chat.already_settled", ChatFormatting.GRAY);
        }
        long remaining = contract.remaining();
        long want = amount <= 0L ? remaining : Math.min(amount, remaining);
        long cash = Math.max(LoanCash.cash(player), 0L);
        long planned = Math.min(want, cash);
        if (planned <= 0L) {
            return line("message.more_stock_loans.chat.no_cash", ChatFormatting.RED, money(remaining));
        }
        long paid = LoanCash.takeUpTo(player, planned);
        if (paid <= 0L) {
            return line("message.more_stock_loans.chat.cash_write_failed", ChatFormatting.RED);
        }
        long used = contract.applyPayment(paid);
        if (used > 0L) {
            payLender(server, data, contract, used);
        }
        if (contract.settled()) {
            contract.refreshStatus();
            if (!data.hasDefaulted(player.getUUID())) {
                data.clearBan(player.getUUID());
            }
        }
        data.setDirty();
        // 余额可能因此回正：把「欠哪家银行」的记录一起对账
        data.reconcileArrears(player.getUUID(), LoanCash.cash(player));
        long left = contract.remaining();
        if (left <= 0L) {
            return line("message.more_stock_loans.chat.repaid_clear", ChatFormatting.GREEN, money(used));
        }
        return line("message.more_stock_loans.chat.repaid", ChatFormatting.GREEN, money(used), money(left));
    }

    /**
     * 提前结清：一次性把剩余本金 + 已产生的利息还掉。
     * 玩家之间协商好的「提前结清」也走这里（钱一样进放贷方钱包）。
     */
    public static Component settleEarly(ServerPlayer player, UUID contractId) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        LoanData data = data(server);
        LoanContract contract = data.contract(contractId);
        if (contract == null || !contract.borrowerId().equals(player.getUUID())) {
            return line("message.more_stock_loans.chat.not_your_loan", ChatFormatting.RED);
        }
        if (contract.settled()) {
            return line("message.more_stock_loans.chat.already_settled", ChatFormatting.GRAY);
        }
        long remaining = contract.remaining();
        if (LoanCash.cash(player) < remaining) {
            return line("message.more_stock_loans.chat.early_not_enough", ChatFormatting.RED, money(remaining));
        }
        long paid = LoanCash.takeUpTo(player, remaining);
        if (paid < remaining) {
            // 理论上不会走到这里（上面查过现金），真出现了就把已扣的钱退回去
            LoanCash.give(player, paid);
            return line("message.more_stock_loans.chat.early_not_enough", ChatFormatting.RED, money(remaining));
        }
        contract.applyPayment(paid);
        contract.refreshStatus();
        payLender(server, data, contract, paid);
        if (!data.hasDefaulted(player.getUUID())) {
            data.clearBan(player.getUUID());
        }
        data.setDirty();
        data.reconcileArrears(player.getUUID(), LoanCash.cash(player));
        return line("message.more_stock_loans.chat.early_paid", ChatFormatting.GREEN, money(paid));
    }

    // ---- 玩家之间的借贷（双向挂单） ----

    /**
     * 发布一张挂单。
     *
     * <p>两个方向共用同一套「挂单」数据（见 {@link PlayerOffer}）：
     * <ul>
     *   <li>{@code lending = true}：我是放贷方，挂「可借多少钱、要多少利息、多久」；</li>
     *   <li>{@code lending = false}：我是借款方，挂「想借多少、愿意付多少利息、想借多久」。</li>
     * </ul>
     *
     * <p>{@code targetName} 为空 = 公开挂单，谁都能接；填了就是点名发给这个玩家
     * （界面上用搜索框选中人，不用手打全名）。
     *
     * <p>挂单不占钱、不产生负债：放贷单只在成交时才从放贷方钱包扣本金，
     * 借款需求更是等放贷方点了「出借」才过钱。
     */
    public static Component createOffer(ServerPlayer actor, boolean lending, String targetName, long amount,
                                        int termDays, double dailyRate, double lateRate, int graceDays,
                                        int mode) {
        MinecraftServer server = actor.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        LoanData data = data(server);
        long today = today(server);
        String wanted = targetName == null ? "" : targetName.trim();
        ServerPlayer target = null;
        if (!wanted.isEmpty()) {
            target = server.getPlayerList().getPlayerByName(wanted);
            if (target == null) {
                return line("message.more_stock_loans.chat.borrower_missing", ChatFormatting.RED, wanted);
            }
            if (target.getUUID().equals(actor.getUUID())) {
                return line("message.more_stock_loans.chat.offer_self", ChatFormatting.RED);
            }
        }
        List<PlayerOffer> mine = data.offersOwnedBy(actor.getUUID());
        if (mine.size() >= LoanLimits.MAX_OPEN_OFFERS) {
            return line("message.more_stock_loans.chat.offer_limit", ChatFormatting.RED,
                    LoanLimits.MAX_OPEN_OFFERS);
        }
        if (target != null) {
            for (PlayerOffer offer : mine) {
                if (offer.lending() == lending && target.getUUID().equals(offer.targetId())) {
                    return line("message.more_stock_loans.chat.offer_duplicate", ChatFormatting.RED);
                }
            }
        }
        if (amount < LoanLimits.MIN_PRINCIPAL) {
            return line("message.more_stock_loans.chat.offer_below_min", ChatFormatting.RED,
                    money(LoanLimits.MIN_PRINCIPAL));
        }
        long effective = LoanLimits.clampPrincipal(amount);
        if (lending) {
            // 放贷单要真有钱：挂出去的时候先看一眼，成交时还会再查一次
            if (LoanCash.cash(actor) < effective) {
                return line("message.more_stock_loans.chat.offer_lender_cash", ChatFormatting.RED,
                        money(effective), money(Math.max(LoanCash.cash(actor), 0L)));
            }
        } else if (data.debtOf(actor.getUUID()) + effective > LoanLimits.MAX_TOTAL_DEBT) {
            return line("message.more_stock_loans.chat.debt_limit", ChatFormatting.RED,
                    money(LoanLimits.MAX_TOTAL_DEBT));
        }
        if (target == null && data.publicOfferCount() >= LoanLimits.MAX_WORLD_OFFERS) {
            return line("message.more_stock_loans.chat.offer_world_limit", ChatFormatting.RED,
                    LoanLimits.MAX_WORLD_OFFERS);
        }
        PlayerOffer offer = new PlayerOffer(UUID.randomUUID(),
                lending ? PlayerOffer.Side.LEND : PlayerOffer.Side.BORROW,
                actor.getUUID(), actor.getName().getString(),
                target == null ? null : target.getUUID(),
                target == null ? "" : target.getName().getString(),
                effective, dailyRate, termDays, LoanMode.byOrdinal(mode), lateRate, graceDays, today);
        data.addOffer(offer);
        Component term = termText(offer);
        if (target != null) {
            // 定向单：聊天里提醒对方，装了 MCphone 的话再往他手机的聊天软件里发一条
            notify(target, lending
                            ? "message.more_stock_loans.chat.offer_received"
                            : "message.more_stock_loans.chat.borrow_request_received",
                    ChatFormatting.GOLD, actor.getName(), money(effective),
                    MarketFormat.percent(offer.dailyRate()), term);
            PhoneChatBridge.send(actor, target.getUUID(), phoneText(actor, effective,
                    MarketFormat.percent(offer.dailyRate()), termString(offer), lending));
            // 对方要是正开着贷款界面，立刻把这张单推过去，不用重开
            castSnapshot(target);
        }
        Component audience = target == null
                ? Component.translatable("gui.more_stock_loans.offer.public")
                : target.getName();
        return line(lending
                        ? "message.more_stock_loans.chat.offer_created"
                        : "message.more_stock_loans.chat.borrow_request_created",
                ChatFormatting.GREEN, audience, money(effective),
                MarketFormat.percent(offer.dailyRate()), term);
    }

    /**
     * 成交一张挂单：放贷单由借款方点「接受」，借款需求由放贷方点「出借」。
     *
     * <p>两边都必须在线上（离线玩家的钱包写不进去，硬转账会让钱对不上），
     * 然后做一遍和银行借贷同样的检查：禁贷、笔数、总额、抵押额度（信用分在这里生效）。
     *
     * @param chosenTerm 挂单写着「期限面议」时，用点按钮这一方输入的天数
     */
    public static Component acceptOffer(ServerPlayer actor, UUID offerId, int chosenTerm) {
        MinecraftServer server = actor.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        LoanData data = data(server);
        long today = today(server);
        PlayerOffer offer = data.offer(offerId);
        if (offer == null) {
            return line("message.more_stock_loans.chat.offer_unknown", ChatFormatting.RED);
        }
        if (offer.expired(today)) {
            data.removeOffer(offer.id());
            return line("message.more_stock_loans.chat.offer_expired", ChatFormatting.RED);
        }
        if (offer.ownerId().equals(actor.getUUID())) {
            return line("message.more_stock_loans.chat.offer_own", ChatFormatting.RED);
        }
        if (offer.targeted() && !actor.getUUID().equals(offer.targetId())) {
            return line("message.more_stock_loans.chat.offer_not_yours", ChatFormatting.RED);
        }
        UUID lenderId;
        UUID borrowerId;
        String lenderName;
        String borrowerName;
        if (offer.lending()) {
            lenderId = offer.ownerId();
            lenderName = offer.ownerName();
            borrowerId = actor.getUUID();
            borrowerName = actor.getName().getString();
        } else {
            lenderId = actor.getUUID();
            lenderName = actor.getName().getString();
            borrowerId = offer.ownerId();
            borrowerName = offer.ownerName();
        }
        ServerPlayer lender = server.getPlayerList().getPlayer(lenderId);
        ServerPlayer borrower = server.getPlayerList().getPlayer(borrowerId);
        if (lender == null) {
            // 放贷方不在线时不能放款：离线玩家的 EMC 写不进去，硬放款会让钱对不上
            return line("message.more_stock_loans.chat.offer_lender_offline", ChatFormatting.RED);
        }
        if (borrower == null) {
            // 借款方也是一样：钱要打到他账上，人不在线就打不进去
            return line("message.more_stock_loans.chat.offer_borrower_offline", ChatFormatting.RED);
        }
        if (data.banUntil(borrowerId) > today) {
            return line("message.more_stock_loans.chat.blacklisted", ChatFormatting.RED,
                    data.banUntil(borrowerId) - today);
        }
        if (data.activeCount(borrowerId, null) >= LoanLimits.MAX_ACTIVE_LOANS) {
            return line("message.more_stock_loans.chat.too_many_loans", ChatFormatting.RED,
                    LoanLimits.MAX_ACTIVE_LOANS);
        }
        if (data.debtOf(borrowerId) + offer.principal() > LoanLimits.MAX_TOTAL_DEBT) {
            return line("message.more_stock_loans.chat.debt_limit", ChatFormatting.RED,
                    money(LoanLimits.MAX_TOTAL_DEBT));
        }
        // 玩家之间借钱也算杠杆：抵押机制开着时，同样受抵押额度 + 信用分限制，
        // 不然和银行借不到的钱，找朋友签一张单子就绕过去了。
        if (LoanRules.mortgageEnabled(server)) {
            long limit = mortgageLimit(server, borrower);
            long owed = owedForMortgage(server, borrower);
            if (owed + offer.principal() > limit) {
                return line("message.more_stock_loans.chat.mortgage_denied_credit", ChatFormatting.RED,
                        money(Math.max(limit - owed, 0L)), creditScore(server, borrowerId),
                        MarketFormat.percent(creditFactor(server, borrowerId)));
            }
        }
        if (LoanCash.cash(lender) < offer.principal()) {
            return line("message.more_stock_loans.chat.offer_lender_cash", ChatFormatting.RED,
                    money(offer.principal()), money(Math.max(LoanCash.cash(lender), 0L)));
        }
        if (!LoanCash.takeExact(lender, offer.principal())) {
            return line("message.more_stock_loans.chat.cash_write_failed", ChatFormatting.RED);
        }
        if (!LoanCash.give(borrower, offer.principal())) {
            // 借款方写不进去就把钱还给放贷方，别把钱弄丢
            LoanCash.give(lender, offer.principal());
            return line("message.more_stock_loans.chat.cash_write_failed", ChatFormatting.RED);
        }
        int term = offer.termDays() > 0
                ? offer.termDays()
                : LoanLimits.clampTermDays(chosenTerm > 0 ? chosenTerm : LoanLimits.NEGOTIATED_TERM_DAYS);
        LoanContract contract = LoanContract.create(UUID.randomUUID(), LoanContract.Kind.PLAYER, "",
                lenderName, lenderId, borrowerId, borrowerName, offer.principal(), offer.dailyRate(),
                term, offer.mode(), offer.lateRate(), offer.graceDays(), false, today);
        data.addContract(contract);
        data.removeOffer(offer.id());
        data.setDirty();
        // 玩家之间的借贷也是「大额贷款入市」，照同样的概率规则上报纸
        try {
            ServerPlayer borrowerPlayer = server.getPlayerList().getPlayer(borrowerId);
            if (borrowerPlayer != null) {
                cn.blockforge.generated.morestockloans.market.PlayerActivityNews.onLoan(server, borrowerPlayer,
                        offer.principal());
            }
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.debug("[更多炒股] 贷款新闻触发失败：{}", exception.getMessage());
        }
        Component termComponent = Component.translatable("gui.more_stock_loans.offer.term_days", term);
        if (!lender.getUUID().equals(actor.getUUID())) {
            notify(lender, "message.more_stock_loans.chat.borrow_funded_lender", ChatFormatting.GOLD,
                    money(offer.principal()), borrowerName, termComponent,
                    MarketFormat.percent(offer.dailyRate()));
        }
        if (!borrower.getUUID().equals(actor.getUUID())) {
            notify(borrower, offer.lending()
                            ? "message.more_stock_loans.chat.offer_accepted"
                            : "message.more_stock_loans.chat.borrow_funded_borrower",
                    ChatFormatting.GREEN, Component.literal(lenderName), money(offer.principal()),
                    termComponent, MarketFormat.percent(offer.dailyRate()));
        }
        // 双方界面上的挂单列表、余额都变了：各推一份新数据（谁开着界面谁立刻刷）
        castSnapshot(lender);
        castSnapshot(borrower);
        MarketManager.sendTo(borrower);
        MarketManager.sendTo(lender);
        // 点按钮的人看到的话：接受放贷单的是借款方，出借借款需求的是放贷方，两种说法不一样
        return offer.lending()
                ? line("message.more_stock_loans.chat.offer_accepted", ChatFormatting.GREEN,
                Component.literal(lenderName), money(offer.principal()), termComponent,
                MarketFormat.percent(offer.dailyRate()))
                : line("message.more_stock_loans.chat.borrow_funded_lender", ChatFormatting.GOLD,
                money(offer.principal()), Component.literal(borrowerName), termComponent,
                MarketFormat.percent(offer.dailyRate()));
    }

    /** 撤回自己的挂单，或者拒绝点名发给自己的单子。 */
    public static Component cancelOffer(ServerPlayer actor, UUID offerId) {
        MinecraftServer server = actor.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        LoanData data = data(server);
        PlayerOffer offer = data.offer(offerId);
        if (offer == null || (!offer.ownerId().equals(actor.getUUID())
                && !actor.getUUID().equals(offer.targetId()))) {
            return line("message.more_stock_loans.chat.offer_unknown", ChatFormatting.RED);
        }
        boolean rejected = !offer.ownerId().equals(actor.getUUID());
        data.removeOffer(offerId);
        if (rejected) {
            // 被点名的人拒绝了：告诉挂单的人一声，别让他一直等
            ServerPlayer owner = server.getPlayerList().getPlayer(offer.ownerId());
            if (owner != null) {
                notify(owner, "message.more_stock_loans.chat.offer_rejected", ChatFormatting.GRAY,
                        actor.getName());
                castSnapshot(owner);
            }
        }
        return line("message.more_stock_loans.chat.offer_cancelled", ChatFormatting.GRAY);
    }

    /** 给一个在线玩家推一份最新的贷款快照（窗口里挂着别人的单子时也能立刻刷新）。 */
    private static void castSnapshot(ServerPlayer player) {
        try {
            cn.blockforge.generated.morestockloans.net.LoanNetworking.sendTo(player);
        } catch (RuntimeException exception) {
            // 推不动就算了，下次打开界面自然会拿到新的，不能因为推包失败把成交弄崩
            MoreStockLoans.LOGGER.warn("[更多炒股] 推送贷款快照失败：{}", exception.toString());
        }
    }

    /** 期限的显示：填了天数就写「7 天」，没填就是「期限面议」。 */
    private static Component termText(PlayerOffer offer) {
        return offer.termFree()
                ? Component.translatable("gui.more_stock_loans.offer.term_free")
                : Component.translatable("gui.more_stock_loans.offer.term_days", offer.termDays());
    }

    /** 手机消息里用的期限文字（服务端没有语言文件，只能拼纯文本）。 */
    private static String termString(PlayerOffer offer) {
        return offer.termFree() ? "期限面议" : offer.termDays() + " 天";
    }

    /** 手机聊天软件里发的那句话。 */
    private static String phoneText(ServerPlayer from, long amount, String rateText, String term,
                                    boolean lending) {
        return "【借贷】" + from.getName().getString()
                + (lending ? " 想放贷给你 " : " 想向你借 ")
                + MarketFormat.emc((double) amount) + " EMC，"
                + (lending ? "日息 " : "愿意付日息 ")
                + rateText + "，" + term + "。打开贷款终端或手机里的「贷款」App 就能处理。";
    }

    // ---- 放贷方的收账 ----

    /**
     * 收账列表上的「催收」：给还在线的借款方发一条提醒。
     *
     * <p>只是提醒，不是强制扣款——钱怎么还由借款人那边按合同自动扣（到期扣成负数）。
     * 同一份合同一天只催一次，免得被拿来刷屏。
     */
    public static Component remind(ServerPlayer lender, UUID contractId) {
        MinecraftServer server = lender.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        LoanData data = data(server);
        LoanContract contract = data.contract(contractId);
        if (contract == null || contract.lenderId() == null
                || !contract.lenderId().equals(lender.getUUID())) {
            return line("message.more_stock_loans.chat.not_your_lending", ChatFormatting.RED);
        }
        if (contract.settled()) {
            return line("message.more_stock_loans.chat.already_settled", ChatFormatting.GRAY);
        }
        long today = today(server);
        if (contract.lastRemindDay() == today) {
            return line("message.more_stock_loans.chat.remind_cooldown", ChatFormatting.GRAY);
        }
        ServerPlayer borrower = server.getPlayerList().getPlayer(contract.borrowerId());
        if (borrower == null) {
            // 离线玩家的聊天发不出去；等他自己上线，到期结算会照常扣款
            return line("message.more_stock_loans.chat.remind_offline", ChatFormatting.RED,
                    contract.borrowerName());
        }
        contract.setLastRemindDay(today);
        data.setDirty();
        long left = contract.dueDay() - today;
        Component timing = left >= 0L
                ? Component.translatable("gui.more_stock_loans.days_left", left)
                : Component.translatable("gui.more_stock_loans.days_overdue", contract.overdueDays());
        notify(borrower, "message.more_stock_loans.chat.remind_received", ChatFormatting.GOLD,
                lender.getName().getString(), money(contract.remaining()), timing);
        return line("message.more_stock_loans.chat.remind_sent", ChatFormatting.GREEN,
                contract.borrowerName());
    }

    // ---- 管理员/房主：改还款时间 ----

    /**
     * 谁能改还款时间：
     * <ul>
     *   <li><b>服务器管理员</b>：权限等级 2 级及以上（OP、或者在服务器控制台/面板里给了管理权限）。</li>
     *   <li><b>单人存档的房主</b>：单人游戏/局域网开房的那个人。
     *       单人存档默认不开作弊，权限等级是 0，所以只靠 OP 判断会「自己反而改不了」，这里单独放行。</li>
     * </ul>
     *
     * <p>判断只在服务器这边做：客户端最多是把「管理」页签藏起来，改包也改不了别人的还款日。
     */
    public static boolean canManageRepayment(ServerPlayer player) {
        if (player == null) {
            return false;
        }
        if (player.hasPermissions(2)) {
            return true;
        }
        MinecraftServer server = player.getServer();
        return server != null && server.isSingleplayerOwner(player.getGameProfile());
    }

    /**
     * 把某份合同的还款日改成「今天 + daysFromToday 天」。
     *
     * <p>只改「到期日」和按天还的分期数，不碰本金、利息、已经还了多少：
     * 这是给管理员/房主用的「延期或提前」功能，不是重签合同。
     * 改完会立刻通知借款方和玩家放贷方，并给他们推一份新数据，双方界面马上就是新日期。
     */
    public static Component setDueDay(ServerPlayer admin, UUID contractId, long daysFromToday) {
        MinecraftServer server = admin.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        if (!canManageRepayment(admin)) {
            return line("message.more_stock_loans.chat.due_denied", ChatFormatting.RED);
        }
        LoanData data = data(server);
        LoanContract contract = data.contract(contractId);
        if (contract == null) {
            return line("message.more_stock_loans.chat.due_unknown", ChatFormatting.RED);
        }
        if (contract.settled()) {
            return line("message.more_stock_loans.chat.already_settled", ChatFormatting.GRAY);
        }
        long today = today(server);
        long days = Math.max(1L, Math.min((long) LoanLimits.ADMIN_MAX_TERM_DAYS, daysFromToday));
        long oldDue = contract.dueDay();
        if (!contract.reschedule(today + days, today)) {
            return line("message.more_stock_loans.chat.due_unchanged", ChatFormatting.GRAY,
                    dueTiming(contract.dueDay(), today));
        }
        data.setDirty();
        // 改别人合同这种操作留一条服务器日志，事后能查到是谁改的、从哪天改到哪天
        MoreStockLoans.LOGGER.info("[更多炒股] {} 把 {} 的还款日从第 {} 天改成第 {} 天",
                admin.getName().getString(), contract.borrowerName(), oldDue, contract.dueDay());
        Component newTiming = dueTiming(contract.dueDay(), today);
        Component oldTiming = dueTiming(oldDue, today);
        ServerPlayer borrower = server.getPlayerList().getPlayer(contract.borrowerId());
        if (borrower != null) {
            notify(borrower, "message.more_stock_loans.chat.due_changed_notify", ChatFormatting.GOLD,
                    admin.getName().getString(), newTiming, oldTiming, money(contract.remaining()));
            cn.blockforge.generated.morestockloans.net.LoanNetworking.sendTo(borrower);
        }
        if (contract.lenderId() != null) {
            ServerPlayer lender = server.getPlayerList().getPlayer(contract.lenderId());
            if (lender != null) {
                notify(lender, "message.more_stock_loans.chat.due_changed_lender", ChatFormatting.GOLD,
                        admin.getName().getString(), contract.borrowerName(), newTiming);
                cn.blockforge.generated.morestockloans.net.LoanNetworking.sendTo(lender);
            }
        }
        return line("message.more_stock_loans.chat.due_changed", ChatFormatting.GREEN,
                contract.borrowerName(), newTiming, oldTiming, money(contract.remaining()));
    }

    /** 把「第几天到期」说成人话：还有几天 / 已经逾期几天。 */
    private static Component dueTiming(long dueDay, long today) {
        long left = dueDay - today;
        return left >= 0L
                ? Component.translatable("gui.more_stock_loans.days_left", left)
                : Component.translatable("gui.more_stock_loans.days_overdue", -left);
    }

    // ---- 房主/管理员：改银行贷款规则 ----

    /**
     * 把一家银行的规则改成房主/管理员填的值。
     *
     * <p>本质不能变：所有数字都先过 {@link BankRules#clamp}，只能在设计值的附近挪
     * （日息/罚息/期限 0.5~2 倍，宽限 0~2 倍+1，额度 1~2 倍，日息最低 0.1%/天、期限至少 2 天）。
     * 改完只影响之后新签的贷款，已经放出去的合同仍然按签约时的参数走。
     */
    public static Component setBankRule(ServerPlayer admin, String bankId, double ratePerDay, int termDays,
                                        int graceDays, double lateRatePerDay, long maxAmount) {
        MinecraftServer server = admin.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        if (!canManageRepayment(admin)) {
            return line("message.more_stock_loans.chat.bank_rules_denied", ChatFormatting.RED);
        }
        BankDefinition design = baseBank(server, bankId);
        if (design == null || bank(server, bankId) == null) {
            return line("message.more_stock_loans.chat.bank_rules_unknown", ChatFormatting.RED);
        }
        LoanData data = data(server);
        BankOverride wanted = new BankOverride(ratePerDay, termDays, lateRatePerDay, graceDays, maxAmount);
        BankOverride applied = BankRules.clamp(design, wanted);
        data.setBankOverride(design.id(), applied);
        MoreStockLoans.LOGGER.info("[更多炒股] {} 把银行 {} 的规则改成：日息 {}，期限 {} 天，罚息 {}，宽限 {} 天，额度 {}",
                admin.getName().getString(), design.id(), applied.ratePerDay(), applied.termDays(),
                applied.lateRatePerDay(), applied.graceDays(), applied.maxAmount());
        Component message = line("message.more_stock_loans.chat.bank_rules_set", ChatFormatting.GREEN,
                LoanNames.of(design.nameKey()), MarketFormat.percent(applied.ratePerDay()),
                applied.termDays(), MarketFormat.percent(applied.lateRatePerDay()),
                applied.graceDays(), money(applied.maxAmount()));
        if (!sameRule(applied, wanted)) {
            // 有数字被夹回去了：说清楚，免得房主以为自己填的值生效了
            message = message.copy().append("\n").append(
                    line("message.more_stock_loans.chat.bank_rules_clamped", ChatFormatting.YELLOW));
        }
        pushToAll(server);
        return message;
    }

    /** 把一家银行恢复成数据包 json 里的默认规则。 */
    public static Component resetBankRule(ServerPlayer admin, String bankId) {
        MinecraftServer server = admin.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        if (!canManageRepayment(admin)) {
            return line("message.more_stock_loans.chat.bank_rules_denied", ChatFormatting.RED);
        }
        BankDefinition design = baseBank(server, bankId);
        if (design == null) {
            return line("message.more_stock_loans.chat.bank_rules_unknown", ChatFormatting.RED);
        }
        LoanData data = data(server);
        data.clearBankOverride(design.id());
        MoreStockLoans.LOGGER.info("[更多炒股] {} 把银行 {} 的规则恢复成默认值",
                admin.getName().getString(), design.id());
        pushToAll(server);
        return line("message.more_stock_loans.chat.bank_rules_reset", ChatFormatting.GREEN,
                LoanNames.of(design.nameKey()));
    }

    // ---- 房主/管理员：银行家数上限、开一家新银行、点名让某家倒闭 ----

    /**
     * 改「同时营业的银行上限」（1~10，默认 8）。
     *
     * <p>只影响之后还会不会自动开新行：<b>调低不会强制关掉已经开着的银行</b>，
     * 相当于「不再进新银行，多的你自己关」。这样不会因为一句设置就把玩家的借贷处砍掉一半。
     */
    public static Component setBankLimit(ServerPlayer admin, int limit) {
        MinecraftServer server = admin.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        if (!canManageRepayment(admin)) {
            return line("message.more_stock_loans.chat.bank_rules_denied", ChatFormatting.RED);
        }
        LoanData data = data(server);
        int applied = data.setBankLimit(limit);
        MoreStockLoans.LOGGER.info("[更多炒股] {} 把银行数量上限改成 {}（现在 {} 家在营业）",
                admin.getName().getString(), applied, data.openBanks().size());
        pushToAll(server);
        Component message = line("message.more_stock_loans.chat.bank_limit_set", ChatFormatting.GREEN,
                applied, data.openBanks().size());
        if (applied != limit) {
            message = message.copy().append("\n").append(
                    line("message.more_stock_loans.chat.bank_limit_clamped", ChatFormatting.YELLOW,
                            LoanLimits.MIN_BANK_LIMIT, LoanLimits.MAX_BANK_LIMIT));
        }
        return message;
    }

    // ---- 房主/管理员：全服强平线 ----

    /**
     * 改全服的强平线（5%~50%，默认 10%）。
     *
     * <p>强平线的意思是：玩家的「权益」（现金 + 持仓变现）跌破「持仓变现价值 × 这个比例」，
     * 主模组每秒一次的保证金巡查就会把他的股票全部按现价卖掉，卖得的钱先还贷
     * （见 {@code MarketMathMixin} 和 {@code LiquidationLine}）。
     *
     * <p>调高＝更严格：股价跌一点就卖，借钱炒股的风险更大；
     * 调低＝更宽容：留更多缓冲，但真出事时亏得更多。改完全服立刻收到一句提示，
     * 客户端界面上的「强平线」也跟着变（贷款快照里带着这个数）。
     */
    public static Component setLiquidationLine(ServerPlayer admin, int percent) {
        MinecraftServer server = admin.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        if (!canManageRepayment(admin)) {
            return line("message.more_stock_loans.chat.bank_rules_denied", ChatFormatting.RED);
        }
        LoanData data = data(server);
        double applied = data.setLiquidationRatio(percent / 100.0D);
        LiquidationLine.set(applied);
        int appliedPercent = LoanLimits.liquidationPercent(applied);
        MoreStockLoans.LOGGER.info("[更多炒股] {} 把全服强平线改成 {}%",
                admin.getName().getString(), appliedPercent);
        // 这是一条会影响所有人的规则：广播一遍，免得有人不知道自己被换了规则
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            notify(online, "message.more_stock_loans.chat.liquidation_line_changed",
                    ChatFormatting.YELLOW, admin.getName().getString(), appliedPercent);
        }
        pushToAll(server);
        Component message = line("message.more_stock_loans.chat.liquidation_line_set", ChatFormatting.GREEN,
                appliedPercent);
        if (appliedPercent != percent) {
            message = message.copy().append("\n").append(
                    line("message.more_stock_loans.chat.liquidation_line_clamped", ChatFormatting.YELLOW,
                            LoanLimits.liquidationPercent(LoanLimits.MIN_LIQUIDATION_RATIO),
                            LoanLimits.liquidationPercent(LoanLimits.MAX_LIQUIDATION_RATIO)));
        }
        return message;
    }

    /** 上一次做强平预警是哪一天 / 那一天已经提醒过的人（只在内存里，重启不影响）。 */
    private static long warnedLineDay = -1L;
    private static final java.util.Set<UUID> warnedLinePlayers = new java.util.HashSet<>();

    /**
     * 每秒看一眼：谁快到强平线了、谁已经跌破了，提前在聊天里提醒一句（同一个人一天只提醒一次）。
     *
     * <p>为什么要有它：主模组是「跌破就立刻卖」，玩家往往还没反应过来股票就没了。
     * 这一句是提前量：权益低于「强平线 × 1.25」就说一声，让玩家有机会还钱或者补仓。
     *
     * <p>性能：只算「欠着钱、还有持仓」的在线玩家，每个人数十来个股票，
     * 而且一天只提醒一次——平时这一趟几乎不花时间。强制平仓开关关掉时直接跳过。
     */
    public static void checkLiquidationWarnings(MinecraftServer server) {
        if (server == null) {
            return;
        }
        MarketData market = MarketManager.data(server);
        if (!market.liquidationEnabled()) {
            return;
        }
        long today = today(server);
        if (today != warnedLineDay) {
            warnedLineDay = today;
            warnedLinePlayers.clear();
        }
        double ratio = LiquidationLine.ratio();
        if (ratio <= 0.0D) {
            return;
        }
        int percent = LoanLimits.liquidationPercent(ratio);
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            UUID id = online.getUUID();
            if (warnedLinePlayers.contains(id)) {
                continue;
            }
            // 不欠钱的人永远不会被强平，连持仓都不用算
            long cash = LoanCash.cash(online);
            if (cash >= 0L) {
                continue;
            }
            double position = MarketManager.positionValue(market, id);
            if (position <= 0.0D) {
                continue;
            }
            double equity = MarketMath.equityOf((double) cash, position);
            double line = position * ratio;
            if (equity >= line * 1.25D) {
                continue;
            }
            warnedLinePlayers.add(id);
            if (equity < line) {
                notify(online, "message.more_stock_loans.chat.liquidation_line_below", ChatFormatting.DARK_RED,
                        money((long) equity), money((long) line), money((long) position), percent);
            } else {
                notify(online, "message.more_stock_loans.chat.liquidation_line_near", ChatFormatting.YELLOW,
                        money((long) equity), money((long) line), money((long) position), percent);
            }
        }
    }

    /**
     * 房主/管理员亲手开一家新银行：<b>每一项都由他自己填，不套用任何模板</b>
     * （名字、日息、期限、罚息、宽限、起借额度、额度上限、还款方式、违约要不要强平）。
     *
     * <p>本质不能变：日息最低 0.1%/天（不能免息）、期限至少 2 天、罚息/额度夹在系统硬上限里。
     * 名字会去掉首尾空白、最多 16 个字，并且不许和已有银行重名
     * （不然界面上两行一模一样，玩家分不清借的是哪家）。
     *
     * <p>这样开的银行会被记成「房主亲手开的」：系统每天那次随机倒闭不会碰它。
     */
    public static Component openBank(ServerPlayer admin, String rawName, double ratePerDay, int termDays,
                                     int graceDays, double lateRatePerDay, long maxAmount, long minAmount,
                                     int modeOrdinal, boolean liquidateOnDefault) {
        MinecraftServer server = admin.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        if (!canManageRepayment(admin)) {
            return line("message.more_stock_loans.chat.bank_rules_denied", ChatFormatting.RED);
        }
        String name = cleanBankName(rawName);
        if (name.isEmpty()) {
            return line("message.more_stock_loans.chat.bank_name_empty", ChatFormatting.RED);
        }
        LoanData data = data(server);
        int limit = data.bankLimit();
        if (data.openBanks().size() >= limit) {
            return line("message.more_stock_loans.chat.bank_limit_full", ChatFormatting.RED, limit);
        }
        if (data.usedBankNames().contains(name)) {
            return line("message.more_stock_loans.chat.bank_name_taken", ChatFormatting.RED, name);
        }
        double rate = Math.max(LoanLimits.MIN_BANK_DAILY_RATE, LoanLimits.clampBankRate(ratePerDay));
        double late = LoanLimits.clampLateRate(lateRatePerDay);
        int term = Math.max(LoanLimits.MIN_BANK_TERM_DAYS, LoanLimits.clampTermDays(termDays));
        int grace = LoanLimits.clampGraceDays(graceDays);
        long max = LoanLimits.clampPrincipal(maxAmount);
        long min = LoanLimits.clampPrincipal(minAmount);
        if (min > max) {
            // 起借比上限还高：两个数对调一下，不然这家银行谁也借不到
            long swap = min;
            min = max;
            max = swap;
        }
        LoanMode mode = modeOrdinal == LoanMode.DAILY.ordinal() ? LoanMode.DAILY : LoanMode.BULLET;
        long today = today(server);
        String id = data.allocateBankId();
        // 同时在贷笔数固定 2 笔：这一项对玩家来说是「同一家银行最多同时背几笔」，
        // 2 笔已经够用；真要做成 1 笔会让人没法周转，做成 6 笔又太松，所以不开放给界面。
        BankDefinition rule = new BankDefinition(id, name, rate, late, term,
                min, max, 2, grace, liquidateOnDefault, mode);
        DynamicBank bank = new DynamicBank(id, name, "manual", rule, mode, today, true);
        data.addBank(bank);
        MoreStockLoans.LOGGER.info("[更多炒股] {} 新开了一家银行「{}」：日息 {}，{} 天，罚息 {}，宽限 {} 天，"
                        + "起借 {}，额度 {}，还款方式 {}，违约强平 {}",
                admin.getName().getString(), name, rate, term, late, grace, min, max,
                mode.name(), liquidateOnDefault);
        BankMarket.broadcastOpened(server, bank);
        pushToAll(server);
        return line("message.more_stock_loans.chat.bank_opened_by_admin", ChatFormatting.GREEN,
                name, MarketFormat.percent(rate), term, MarketFormat.percent(late), grace,
                money(min), money(max),
                Component.translatable(mode == LoanMode.DAILY
                        ? "gui.more_stock_loans.mode.daily"
                        : "gui.more_stock_loans.mode.bullet"));
    }

    /**
     * 房主/管理员点名让一家银行倒闭。
     *
     * <p>和自动倒闭走同一段逻辑（{@link BankMarket#closeNow}）：全服广播，
     * 欠它钱的人会单独收到「贷款照常要还」。至少留一家，不然玩家就没地方借钱了。
     */
    public static Component closeBank(ServerPlayer admin, String bankId) {
        MinecraftServer server = admin.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        if (!canManageRepayment(admin)) {
            return line("message.more_stock_loans.chat.bank_rules_denied", ChatFormatting.RED);
        }
        LoanData data = data(server);
        DynamicBank bank = data.bank(bankId);
        if (bank == null || !bank.open()) {
            return line("message.more_stock_loans.chat.bank_close_unknown", ChatFormatting.RED);
        }
        if (data.openBanks().size() <= 1) {
            // 全服只剩这一家：关了就真没人能借钱了，拦住
            return line("message.more_stock_loans.chat.bank_close_last", ChatFormatting.RED);
        }
        BankMarket.closeNow(server, data, bank, today(server));
        MoreStockLoans.LOGGER.info("[更多炒股] {} 关停了银行「{}」", admin.getName().getString(), bank.name());
        // 这家银行的规则覆盖也没用了，顺手清掉，存档别一直挂着历史垃圾
        data.clearBankOverride(bank.id());
        pushToAll(server);
        return line("message.more_stock_loans.chat.bank_closed_by_admin", ChatFormatting.GREEN,
                LoanNames.of(bank.name()));
    }

    /** 清理房主填的银行名字：去首尾空白、压掉换行/控制字符、最多 16 个字。 */
    static String cleanBankName(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(16);
        raw.strip().codePoints()
                .filter(code -> !Character.isISOControl(code))
                .limit(16)
                .forEach(out::appendCodePoint);
        return out.toString().strip();
    }

    /** 数字被夹过没有（比较之前先抹掉浮点误差）。 */
    private static boolean sameRule(BankOverride applied, BankOverride wanted) {
        return Math.abs(applied.ratePerDay() - wanted.ratePerDay()) < 1.0E-9D
                && applied.termDays() == wanted.termDays()
                && Math.abs(applied.lateRatePerDay() - wanted.lateRatePerDay()) < 1.0E-9D
                && applied.graceDays() == wanted.graceDays()
                && applied.maxAmount() == wanted.maxAmount();
    }

    /** 规则变了：给在线玩家推一份新快照（只推有界面盯着的那几个，没开界面的下次打开自然也是新的）。 */
    private static void pushToAll(MinecraftServer server) {
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            cn.blockforge.generated.morestockloans.net.LoanNetworking.sendTo(online);
        }
    }

    // ---- 逾期惩罚的入口：主模组的强制平仓 ----

    /**
     * 强制平仓。这就是主模组设置页那个按钮背后的同一段逻辑（{@link MarketManager#liquidate}），
     * 逾期玩家可以从贷款界面直接点它，也可以去主模组的设置页点——两条入口，一套实现。
     *
     * <p>和逾期自动强平一样，卖完立刻把钱先拿去还贷：手动平仓不应该是「把股票卖了换现金留着」的漏洞。
     */
    public static Component forceLiquidate(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return line("message.more_stock_loans.chat.no_server", ChatFormatting.GRAY);
        }
        Component result = MarketManager.liquidate(player, "");
        long repaid = repayFromCash(server, data(server), player);
        return line("message.more_stock_loans.chat.liquidated_manual", ChatFormatting.GOLD,
                result, money(repaid));
    }

    /** 逾期/违约提示用的欠款统计。 */
    public static long debtOf(MinecraftServer server, UUID player) {
        return data(server).debtOf(player);
    }

    /** 他能不能再借（界面用）。 */
    public static long banDaysLeft(MinecraftServer server, UUID player) {
        long until = data(server).banUntil(player);
        long today = today(server);
        return Math.max(until - today, 0L);
    }
}
