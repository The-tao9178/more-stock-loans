package cn.blockforge.generated.morestockloans;

import cn.blockforge.generated.morestockloans.data.BankRegistry;
import cn.blockforge.generated.morestockloans.data.LoanData;
import cn.blockforge.generated.morestockloans.data.LoanLimits;
import cn.blockforge.generated.morestockloans.logic.BankMarket;
import cn.blockforge.generated.morestockloans.logic.LiquidationLine;
import cn.blockforge.generated.morestockloans.logic.LoanCash;
import cn.blockforge.generated.morestockloans.logic.LoanManager;
import cn.blockforge.generated.morestockloans.logic.LoanRules;
import cn.blockforge.generated.morestockloans.market.CompanyLifecycle;
import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.MarketEventManager;
import cn.blockforge.generated.morestockloans.market.NewsData;
import cn.blockforge.generated.morestockloans.net.LoanNetworking;
import cn.blockforge.generated.morestockloans.net.NewsNetworking;
import cn.blockforge.generated.sharedstockexchange.market.MarketFormat;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import cn.blockforge.generated.sharedstockexchange.market.MarketMath;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.AddReloadListenerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.TickEvent;

/**
 * 服务器端事件：载入银行配置、每天结算一次、玩家上线时补算并补发应收的还款。
 *
 * <p>tick 里只调用 {@link LoanManager#tick}，那里面第一行就是「今天算过了吗」的 long 比较；
 * 而且这里自己降到每秒看一次（游戏日以 24000 tick 为单位，晚 1 秒结算没有任何区别），
 * 所以挂 ServerTickEvent 不会带来可察觉的开销。
 *
 * <p>开服时还会顺手把主模组的「负债开关」关掉（见 {@code MarketManagerMixin}）：
 * 装了贷款附属以后，欠钱只应该来自贷款到期扣款，不允许再靠买股票透支刷出负数。
 * 那个 Mixin 同时保证关开关时不清零——否则贷款扣出来的欠款会被主模组当成历史透支抹掉。
 */
@Mod.EventBusSubscriber(modid = MoreStockLoans.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LoanServerEvents {
    /** 每 20 tick（1 秒）才做一次「今天结算了吗」的检查，而不是每秒 20 次。 */
    private static int tickGate;

    private LoanServerEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        // 实时刷新挂单：每 tick 只看一个版本号，没人开着界面时连读都不读，开销可以忽略
        try {
            LoanNetworking.pushOffersIfChanged(event.getServer());
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.error("[更多炒股] 推送挂单刷新出错", exception);
        }
        if ((tickGate++ & 19) != 0) {
            return;
        }
        try {
            LoanManager.tick(event.getServer());
        } catch (RuntimeException exception) {
            // 结算出问题也不能把整个服务器 tick 带崩：记一笔，等下一天再试
            MoreStockLoans.LOGGER.error("[更多炒股] 每日结算出错", exception);
        }
        try {
            // 强平预警：快到强平线/已经跌破的人提前收到一句提醒（同一个人一天只有一次）
            LoanManager.checkLiquidationWarnings(event.getServer());
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.error("[更多炒股] 强平预警检查出错", exception);
        }
        try {
            // 事件股价：到点了就抽新闻、改价、换 CEO、全服公告。
            // 返回 true 说明这一轮真发新闻了：主模组行情和报纸都要马上推给所有玩家
            if (MarketEventManager.tick(event.getServer())) {
                MarketManager.broadcast(event.getServer());
                NewsNetworking.broadcast(event.getServer());
            }
        } catch (RuntimeException exception) {
            // 新闻系统只是锦上添花，出问题记一笔，下一轮继续，绝不带崩服务器
            MoreStockLoans.LOGGER.error("[更多炒股] 事件股价/新闻出错", exception);
        }
    }

    /** 服务器停了：把「正在看界面的人」名单清掉，下一局从干净状态开始。 */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LoanNetworking.resetViewers();
        // 公司名单和「波动/分红计时」都是静态的，退出世界要清掉，免得带进下一个存档
        CompanyLifecycle.reset();
        Companies.resetRoster();
        // 资金流动 / 玩家活动新闻的冷却表也是静态的，一起清掉
        cn.blockforge.generated.morestockloans.market.CapitalFlow.reset();
        cn.blockforge.generated.morestockloans.market.PlayerActivityNews.reset();
    }

    /** 银行规则是数据包驱动的，进服（以及 /reload）时重新读一遍。 */
    @SubscribeEvent
    public static void onReload(AddReloadListenerEvent event) {
        event.addListener(new BankRegistry());
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        // 换存档 / 单人世界重开时，上一局「正在看界面的人」名单已经不作数了
        LoanNetworking.resetViewers();
        LoanData data = LoanManager.data(server);
        // 自动关掉主模组「买股票可以透支变负」的负债功能：欠债统一由贷款系统产生。
        // 这个调用被附属自己的 Mixin 接管：只改开关，不清零（贷款扣出来的负数要留着）。
        MarketManager.disableDebt(server);
        // 顺手自检一下 Mixin 到底织上没有：再尝试打开一次，Mixin 生效的话这个调用会被拦下来。
        // 开服这一刻还没有玩家在线，就算 Mixin 没生效、开关被真的打开，也立刻关回去，不会有人被清账。
        MarketManager.enableDebt(server);
        if (MarketManager.debtAllowed(server)) {
            MarketManager.disableDebt(server);
            MoreStockLoans.LOGGER.warn("[更多炒股] 负债开关的接管 Mixin 没生效（主模组版本对不上？）："
                    + "已改回关闭状态，但玩家上线时主模组仍可能把贷款扣出来的负数清零。");
        }
        // 银行市场先初始化：经典银行就位 + 随机补到开局家数（名字不重复）
        BankMarket.ensure(server, data, LoanManager.today(server));
        // 报纸/事件系统先落地一次：补齐八家老公司的 CEO 和「上一任 CEO」，把名单推给 Companies，
        // 这样玩家进服时公司档案不是空的，第一份报纸也有名字可写；新公司由 CompanyLifecycle 慢慢生。
        try {
            NewsData news = MarketEventManager.data(server);
            news.ensureBase((int) LoanManager.today(server));
            news.syncRoster();
            // 老存档里八家老公司还是主模组那套「粮油 16384、煤矿 256」的发行价：
            // 做一次一次性迁移（只动没人持仓的公司，有人持仓的交给行情慢慢回归新参考价）
            cn.blockforge.generated.morestockloans.market.InitialPrices.migrate(server, news);
            MoreStockLoans.LOGGER.info("[更多炒股] 股市热点已就绪：{} 家公司（新公司 {} 家），{} 条新闻，下一期第 {} 期",
                    news.companies().size(), news.dynamicCount(), news.items().size(), news.nextIssue());
            // 读档之后体检一遍新公司的行情池子：池子丢了的按发行价重建，
            // 否则那家公司会显示成 0 元、点了买入只说「盘面不够」——玩家眼里就是「买不了」
            int repaired = CompanyLifecycle.ensurePools(server);
            if (repaired > 0) {
                MoreStockLoans.LOGGER.warn("[更多炒股] 有 {} 家公司的行情池子不见了，已按发行价重建", repaired);
            }
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.error("[更多炒股] 初始化股市热点出错", exception);
        }
        // 强平线的 Mixin 也自检一下：主模组哪天改了方法名，Inject 会悄悄地不生效（defaultRequire=0），
        // 房主改强平线就成了「改了但没作用」。这里用一个探针比例算一次，日志里能一眼看到。
        checkLiquidationLineMixin();
        MoreStockLoans.LOGGER.info("[更多炒股] 银行 {} 家（最多 {}），合同 {} 份，游戏日 {}，强平线 {}%，"
                        + "规则：禁用退款={}，抵押机制={}",
                data.openBanks().size(), data.bankLimit(), data.contracts().size(),
                LoanManager.today(server), LoanLimits.liquidationPercent(data.liquidationRatio()),
                LoanRules.refundDisabled(server), LoanRules.mortgageEnabled(server));
        if (!LoanRules.registered()) {
            MoreStockLoans.LOGGER.warn("[更多炒股] 两条游戏规则没注册上（loanDisableRefund / loanMortgage），"
                    + "改规则会按默认值运行。");
        }
    }

    /**
     * 自检「强平线」那个 Mixin 有没有织上：临时把比例设成 30%，用主模组的
     * {@code MarketMath.maintenanceLine(1000)} 算一次——生效的话应该正好是 300。
     *
     * <p>为什么能这么测：Mixin 是在 {@code maintenanceLine} 方法头上直接换返回值，
     * 没织上的话它还是主模组写死的 10%（100）。开服这一刻界面还没打开，
     * 临时改一下比例、马上改回去，玩家看不到。
     */
    private static void checkLiquidationLineMixin() {
        double previous = LiquidationLine.ratio();
        try {
            LiquidationLine.set(0.3D);
            double probe = MarketMath.maintenanceLine(1000.0D);
            if (Math.abs(probe - 300.0D) > 0.5D) {
                MoreStockLoans.LOGGER.warn("[更多炒股] 强平线 Mixin 没生效（主模组版本对不上？）："
                        + "房主改强平线不会起作用，强平仍按主模组写死的 10% 执行。");
            }
        } catch (RuntimeException exception) {
            // 自检失败不能拦着开服
            MoreStockLoans.LOGGER.warn("[更多炒股] 强平线自检出错：{}", exception.toString());
        } finally {
            LiquidationLine.set(previous);
        }
    }

    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        MinecraftServer server = player.getServer();
        if (server == null) {
            return;
        }
        // ★ 这里是整个模组唯一「一抛异常就把玩家踢回服务器列表」的地方。
        // 以前整段是裸奔的：只要下面任何一步（结算、对账、拼行情包、拼报纸包）出一点问题，
        // 玩家就是「一进世界就被弹到服务器列表」，而且日志里只有一句 exception，看不出是谁。
        // 现在每步各自兜住、各自记名：出问题只影响那一步（比如这一局少一次补扣），
        // 玩家照常进世界，日志里直接写着是哪一步出的事。
        guard("补算离线期间的贷款", () -> LoanManager.settlePlayer(server, player));
        guard("核对欠款记录", () -> {
            LoanData joined = LoanManager.data(server);
            joined.reconcileArrears(player.getUUID(), LoanCash.cash(player));
        });
        // 补扣时可能触发了强制平仓（高风险贷款逾期），主模组界面上的余额/持仓要马上跟着变
        guard("推送主模组行情", () -> MarketManager.sendTo(player));
        // 放贷方离线时攒下的还款，上线补发
        guard("补发放贷方收款", () -> {
            LoanData data = LoanManager.data(server);
            long payout = data.takeLenderPayout(player.getUUID());
            if (payout > 0L && LoanCash.give(player, payout)) {
                player.displayClientMessage(Component.translatable("message.more_stock_loans.chat.payout",
                        MarketFormat.emc((double) payout))
                        .withStyle(ChatFormatting.GOLD), false);
            } else if (payout > 0L) {
                // 写不进去就还记在账上，下次上线再发，绝不吞掉
                data.addLenderPayout(player.getUUID(), payout);
            }
        });
        guard("推送贷款界面", () -> LoanNetworking.sendTo(player));
        // 报纸/手机新闻 App：进服先给一份最新稿子，打开时就不用等
        guard("推送报纸", () -> NewsNetworking.sendTo(player));
    }

    /**
     * 跑一步「进世界时要做的杂事」，出错只记日志、不往上抛。
     *
     * <p>为什么这么写：进世界的回调里抛异常 = 玩家被踢下线。这些事全都是「锦上添花」
     * （补算利息、补发钱、推界面数据），一件没做成也不该让人进不去世界。
     */
    private static void guard(String what, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.error("[更多炒股] 进世界时「{}」出错（这一步跳过，玩家照常玩）", what, exception);
        }
    }

    /**
     * 玩家下线：从「正在看界面的人」里摘掉。
     *
     * <p>不摘也不会出错（推送前会查一次人还在不在，不在就顺手删），
     * 但直接删掉能少一次无用的查表，名单也不会因为反复上下线越攒越多。
     */
    @SubscribeEvent
    public static void onPlayerLeave(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LoanNetworking.unregisterViewer(player.getUUID());
        }
    }
}
