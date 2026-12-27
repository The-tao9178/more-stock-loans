package cn.blockforge.generated.morestockloans.command;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.morestockloans.market.CompanyFactory;
import cn.blockforge.generated.morestockloans.market.CompanyLifecycle;
import cn.blockforge.generated.morestockloans.market.CompanyState;
import cn.blockforge.generated.morestockloans.market.CompanyTier;
import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.MarketEventManager;
import cn.blockforge.generated.morestockloans.market.MarketEvents;
import cn.blockforge.generated.morestockloans.market.NewsData;
import cn.blockforge.generated.morestockloans.net.NewsNetworking;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.RegisterCommandsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 测试模式命令 {@code /stocktest}：给房主把「事件股价」的每个零件单独拎出来按一遍。
 *
 * <p>为什么要有它：新闻是每 75 秒抽一次的，公司上市/退市是每 10 分钟碰一次概率的，
 * 想验证「挖角之后 CEO 空缺 + 股价下跌 + 报纸上多一条追踪」这种联动，
 * 正常玩要等半小时还不一定抽得到。这里可以：
 * <pre>
 *   /stocktest on|off              打开/关闭测试模式（打开后报纸上会显示隐藏评级）
 *   /stocktest status              看一眼现在的状态
 *   /stocktest event 事件id [公司]  立刻演一条指定的事件（连锁、公告、报纸全都照常）
 *   /stocktest random              立刻抽一轮新闻（等于把下一期提前）
 *   /stocktest ipo [行业]          立刻放一家新公司上市
 *   /stocktest delist 公司         让一家新公司当场退市（按最后价格清偿）
 *   /stocktest bankrupt 公司       让一家新公司清算离场（股东只拿回六成）
 *   /stocktest list                列出全部公司：代码、行业、CEO、隐藏评级、实力值
 *   /stocktest setstr 公司 0-100   直接改公司的隐藏实力值（看评级怎么升降）
 *   /stocktest setceo 公司 名字    直接换 CEO
 *   /stocktest clear               清空报纸库存
 * </pre>
 *
 * <p>权限和主模组的 {@code /stock interval} 一样：2 级管理员。单人存档要开作弊才用得了，
 * 这是原版对命令的限制，不是模组加的。
 *
 * <p>测试模式本身是存档里的一个开关（跟着世界保存），关掉之后报纸就不再显示评级，
 * 客户端也收不到任何「隐藏数字」——普通玩家永远不知道有这回事。
 */
@Mod.EventBusSubscriber(modid = MoreStockLoans.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class StockTestCommand {
    private StockTestCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("stocktest")
                .requires(source -> source.hasPermission(2))
                .executes(context -> status(context.getSource()))
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
                .then(Commands.literal("on").executes(context -> setMode(context.getSource(), true)))
                .then(Commands.literal("off").executes(context -> setMode(context.getSource(), false)))
                .then(Commands.literal("random").executes(context -> random(context.getSource())))
                .then(Commands.literal("clear").executes(context -> clear(context.getSource())))
                .then(Commands.literal("list").executes(context -> list(context.getSource())))
                .then(Commands.literal("ipo")
                        .executes(context -> ipo(context.getSource(), ""))
                        .then(Commands.argument("sector", StringArgumentType.word())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggest(Companies.sectorIds(), builder))
                                .executes(context -> ipo(context.getSource(),
                                        StringArgumentType.getString(context, "sector")))))
                .then(Commands.literal("event")
                        .then(Commands.argument("event", StringArgumentType.word())
                                .suggests((context, builder) ->
                                        SharedSuggestionProvider.suggest(MarketEvents.ids(), builder))
                                .executes(context -> event(context.getSource(),
                                        StringArgumentType.getString(context, "event"), ""))
                                .then(Commands.argument("company", StringArgumentType.word())
                                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                                companyIds(context.getSource()), builder))
                                        .executes(context -> event(context.getSource(),
                                                StringArgumentType.getString(context, "event"),
                                                StringArgumentType.getString(context, "company"))))))
                .then(Commands.literal("delist")
                        .then(Commands.argument("company", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        companyIds(context.getSource()), builder))
                                .executes(context -> delist(context.getSource(),
                                        StringArgumentType.getString(context, "company"), "life_delist", 1.0D))))
                .then(Commands.literal("bankrupt")
                        .then(Commands.argument("company", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        companyIds(context.getSource()), builder))
                                .executes(context -> delist(context.getSource(),
                                        StringArgumentType.getString(context, "company"), "life_bankrupt", 0.6D))))
                .then(Commands.literal("setstr")
                        .then(Commands.argument("company", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        companyIds(context.getSource()), builder))
                                .then(Commands.argument("value", IntegerArgumentType.integer(0, 100))
                                        .executes(context -> setStrength(context.getSource(),
                                                StringArgumentType.getString(context, "company"),
                                                IntegerArgumentType.getInteger(context, "value"))))))
                .then(Commands.literal("setceo")
                        .then(Commands.argument("company", StringArgumentType.word())
                                .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                        companyIds(context.getSource()), builder))
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(context -> setCeo(context.getSource(),
                                                StringArgumentType.getString(context, "company"),
                                                StringArgumentType.getString(context, "name")))))));
    }

    // ------------------------------------------------------------------ 各条子命令

    private static int status(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        NewsData data = MarketEventManager.data(server);
        info(source, "测试模式：" + (data.testMode() ? "已打开（报纸上会显示隐藏评级）" : "关闭"));
        info(source, "公司 " + data.companies().size() + " 家（其中新公司 " + data.dynamicCount()
                + " 家，上限 " + NewsData.MAX_COMPANIES + "），报纸 " + data.items().size()
                + " 条，当前第 " + data.issue() + " 期");
        info(source, "用法：/stocktest on|off|event <事件id> [公司]|random|ipo [行业]|delist <公司>"
                + "|bankrupt <公司>|list|setstr <公司> <0-100>|setceo <公司> <名字>|clear");
        info(source, "提示：公司 id 就是 /stocktest list 里第一列那个（老公司是 iron、copper……）");
        return 1;
    }

    private static int setMode(CommandSourceStack source, boolean enabled) {
        NewsData data = MarketEventManager.data(source.getServer());
        data.setTestMode(enabled);
        if (!enabled) {
            // 测试模式关了，自定义模式也一起关掉，免得下次再开时悄悄带着上次的开关
            data.setCustomMode(false);
        }
        // 立刻把「棋盘」重推一遍：客户端要马上知道评级能不能看
        NewsNetworking.broadcast(source.getServer());
        info(source, enabled
                ? "测试模式已打开：报纸的「公司档案」里会多出隐藏评级栏，右上角出现「股神」面板入口，"
                + "/stocktest 的特殊命令也照常能用。"
                : "测试模式已关闭：评级重新藏起来，客户端也收不到这个数字了。");
        return 1;
    }

    private static int event(CommandSourceStack source, String eventId, String companyId) {
        MinecraftServer server = source.getServer();
        if (MarketEvents.byId(eventId) == null) {
            fail(source, "没有叫「" + eventId + "」的事件。用 Tab 补全可以看全部事件 id。");
            return 0;
        }
        boolean fired = MarketEventManager.force(server, eventId, companyId);
        if (!fired) {
            fail(source, "这条事件现在发生不了（比如挖角需要同行业对手、自立门户需要空位、"
                    + "公司 id 对不上）。换一条，或者先 /stocktest list 看看现在的公司。");
            return 0;
        }
        MarketManager.broadcast(server);
        NewsNetworking.broadcast(server);
        info(source, "已触发 " + eventId + "：股价、CEO、公告、报纸都按正常流程走了一遍。");
        return 1;
    }

    private static int random(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        boolean fired = MarketEventManager.forceCycle(server);
        if (!fired) {
            fail(source, "这一轮什么也没抽到（随机事件也可能什么都不发生）。再来一次试试。");
            return 0;
        }
        MarketManager.broadcast(server);
        NewsNetworking.broadcast(server);
        info(source, "已经跑完一轮新闻时段，可以打开报纸看看。");
        return 1;
    }

    private static int ipo(CommandSourceStack source, String sector) {
        MinecraftServer server = source.getServer();
        NewsData data = MarketEventManager.data(server);
        int day = (int) MarketEventManager.today(server);
        long now = server.overworld().getGameTime();
        String chosen = sector == null || sector.isBlank() ? CompanyFactory.randomSector() : sector;
        CompanyState created = CompanyLifecycle.ipo(server, data, day, now, chosen, "", "life_ipo");
        if (created == null) {
            fail(source, "市场满了（上限 " + NewsData.MAX_COMPANIES + " 家），先 /stocktest delist 掉一家再上市。");
            return 0;
        }
        data.nextIssue();
        MarketManager.broadcast(server);
        NewsNetworking.broadcast(server);
        info(source, "新公司上市：" + created.name() + "（id=" + created.stockId() + "，代码 "
                + created.symbol() + "，行业 " + created.sectorId() + "）");
        return 1;
    }

    private static int delist(CommandSourceStack source, String companyId, String eventId, double multiplier) {
        MinecraftServer server = source.getServer();
        NewsData data = MarketEventManager.data(server);
        CompanyState state = data.company(companyId);
        if (state == null) {
            fail(source, "没有 id 是「" + companyId + "」的公司。/stocktest list 可以看全部 id。");
            return 0;
        }
        if (Companies.flagship(companyId)) {
            fail(source, "八家老公司是交易所的底盘，不会退市（这是设计，不是 bug）。"
                    + "先用 /stocktest ipo 建一家新公司再试。");
            return 0;
        }
        int day = (int) MarketEventManager.today(server);
        long now = server.overworld().getGameTime();
        double price = MarketManager.data(server).price(companyId);
        double ratio = state.basePrice() > 0.0D ? price / state.basePrice() - 1.0D : 0.0D;
        boolean done = CompanyLifecycle.delist(server, data, state, eventId, multiplier, ratio, now, day);
        if (!done) {
            fail(source, "这家公司已经退市了。");
            return 0;
        }
        data.nextIssue();
        MarketManager.broadcast(server);
        NewsNetworking.broadcast(server);
        info(source, "已退市：" + (state.name().isEmpty() ? companyId : state.name())
                + (multiplier < 1.0D ? "（清算离场，股东按清算价拿回六成）" : "（按最后价格清偿）"));
        return 1;
    }

    private static int list(CommandSourceStack source) {
        NewsData data = MarketEventManager.data(source.getServer());
        info(source, "共 " + data.companies().size() + " 家：");
        for (CompanyState state : data.companies().values()) {
            CompanyTier tier = state.tier();
            String line = state.stockId() + "  " + state.symbol() + "  "
                    + (Companies.flagship(state.stockId()) ? "【老牌】" : "") + displayName(state)
                    + "  行业=" + state.sectorId()
                    + "  CEO=" + (state.ceo().isEmpty() ? "空缺" : state.ceo())
                    + "  评级=" + Component.translatable(tierKey(tier)).getString()
                    + "  实力=" + state.strength()
                    + (state.listed() ? "" : "  (已退市)");
            source.sendSuccess(() -> Component.literal(line).withStyle(state.listed()
                    ? ChatFormatting.GRAY : ChatFormatting.DARK_GRAY), false);
        }
        return 1;
    }

    private static int setStrength(CommandSourceStack source, String companyId, int value) {
        NewsData data = MarketEventManager.data(source.getServer());
        CompanyState state = data.company(companyId);
        if (state == null) {
            fail(source, "没有 id 是「" + companyId + "」的公司。");
            return 0;
        }
        state.restore(state.ceo(), state.previousCeo(), state.team(), state.ceoChangedDay(),
                state.name(), state.symbol(), state.sectorId(), state.itemId(), state.listed(),
                state.foundedDay(), state.basePrice(), state.totalShares(), value, state.founder(),
                state.logoStyle());
        data.setDirty();
        NewsNetworking.broadcast(source.getServer());
        CompanyTier tier = state.tier();
        info(source, displayName(state) + " 的实力值改成 " + value + "，现在是「"
                + Component.translatable(tierKey(tier)).getString() + "」档。");
        return 1;
    }

    private static int setCeo(CommandSourceStack source, String companyId, String name) {
        NewsData data = MarketEventManager.data(source.getServer());
        CompanyState state = data.company(companyId);
        if (state == null) {
            fail(source, "没有 id 是「" + companyId + "」的公司。");
            return 0;
        }
        int day = (int) MarketEventManager.today(source.getServer());
        state.replaceCeo(name.length() > 24 ? name.substring(0, 24) : name, day);
        data.setDirty();
        NewsNetworking.broadcast(source.getServer());
        info(source, displayName(state) + " 的 CEO 换成了 " + name + "。");
        return 1;
    }

    private static int clear(CommandSourceStack source) {
        NewsData data = MarketEventManager.data(source.getServer());
        int removed = data.items().size();
        data.clearItems();
        NewsNetworking.broadcast(source.getServer());
        info(source, "已清空报纸库存（" + removed + " 条），下一期从空白开始。");
        return 1;
    }

    // ------------------------------------------------------------------ 工具

    private static List<String> companyIds(CommandSourceStack source) {
        try {
            return MarketEventManager.data(source.getServer()).companyIds();
        } catch (RuntimeException exception) {
            return new ArrayList<>();
        }
    }

    private static String displayName(CompanyState state) {
        if (Companies.flagship(state.stockId())) {
            return Component.translatable("stock.more_stock_loans." + state.stockId()).getString();
        }
        return state.name().isEmpty() ? state.stockId() : state.name();
    }

    private static String tierKey(CompanyTier tier) {
        return "tier.more_stock_loans." + tier.name().toLowerCase(Locale.ROOT);
    }

    private static void info(CommandSourceStack source, String message) {
        source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.AQUA), false);
    }

    private static void fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message).withStyle(ChatFormatting.RED));
    }
}
