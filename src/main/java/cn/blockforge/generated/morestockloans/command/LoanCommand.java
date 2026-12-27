package cn.blockforge.generated.morestockloans.command;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.morestockloans.data.DynamicBank;
import cn.blockforge.generated.morestockloans.data.LoanData;
import cn.blockforge.generated.morestockloans.logic.BankMarket;
import cn.blockforge.generated.morestockloans.logic.LoanManager;
import cn.blockforge.generated.morestockloans.logic.LoanRules;
import cn.blockforge.generated.sharedstockexchange.market.MarketFormat;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.RegisterCommandsEvent;

import java.util.List;

/**
 * {@code /loans} 命令：两条游戏规则的「人话版」开关，外加查看银行。
 *
 * <p>游戏自带的 {@code /gamerule loanDisableRefund true} 已经能改这两条规则，
 * 但新手可能记不住规则名，所以这里再包一层：
 * <pre>
 *   /loans rules                     看两条规则现在是开还是关
 *   /loans rules refund on|off       删掉/恢复未成年退款
 *   /loans rules mortgage on|off     开/关贷款抵押机制
 *   /loans banks                     看现在在营业的银行（倒闭的不列）
 *   /loans credit                    看自己的信用分、信用系数、现在还能借多少
 * </pre>
 *
 * <p>权限和主模组的 {@code /stock interval} 一致：管理员（OP 2 级）或单人存档房主。
 * 和游戏规则本身一样，改了立刻生效，不用重启。
 */
@Mod.EventBusSubscriber(modid = MoreStockLoans.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class LoanCommand {
    private LoanCommand() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("loans")
                .executes(context -> rules(context.getSource()))
                .then(Commands.literal("rules")
                        .executes(context -> rules(context.getSource()))
                        .then(Commands.literal("refund")
                                .executes(context -> rules(context.getSource()))
                                .then(Commands.literal("on").executes(context -> setRefund(context.getSource(), true)))
                                .then(Commands.literal("off").executes(context -> setRefund(context.getSource(), false))))
                        .then(Commands.literal("mortgage")
                                .executes(context -> rules(context.getSource()))
                                .then(Commands.literal("on").executes(context -> setMortgage(context.getSource(), true)))
                                .then(Commands.literal("off").executes(context -> setMortgage(context.getSource(), false)))))
                .then(Commands.literal("banks").executes(context -> banks(context.getSource())))
                .then(Commands.literal("credit").executes(context -> credit(context.getSource()))));
        // 两个规则的缩写也认一下，免得每次都要敲 rules
        addAlias(dispatcher, "loanrules");
    }

    private static void addAlias(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
        LiteralArgumentBuilder<CommandSourceStack> alias = Commands.literal(name)
                .executes(context -> rules(context.getSource()));
        dispatcher.register(alias);
    }

    private static int rules(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        boolean refundOff = LoanRules.refundDisabled(server);
        boolean mortgage = LoanRules.mortgageEnabled(server);
        source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.rules_command.title")
                .withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.rules_command.refund",
                        onOff(refundOff))
                .withStyle(refundOff ? ChatFormatting.RED : ChatFormatting.GREEN), false);
        source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.rules_command.mortgage",
                        onOff(mortgage), MarketFormat.percent(LoanRules.MORTGAGE_RATIO))
                .withStyle(mortgage ? ChatFormatting.GREEN : ChatFormatting.YELLOW), false);
        source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.rules_command.vanilla_hint")
                .withStyle(ChatFormatting.DARK_GRAY), false);
        return 1;
    }

    private static int setRefund(CommandSourceStack source, boolean disabled) {
        if (!allowed(source)) {
            source.sendFailure(Component.translatable("message.more_stock_loans.chat.rules_denied"));
            return 0;
        }
        boolean now = LoanRules.set(source.getServer(), LoanRules.DISABLE_REFUND, disabled);
        source.sendSuccess(() -> Component.translatable(
                        now ? "gui.more_stock_loans.rules_command.refund_off" : "gui.more_stock_loans.rules_command.refund_on")
                .withStyle(now ? ChatFormatting.RED : ChatFormatting.GREEN), true);
        return 1;
    }

    private static int setMortgage(CommandSourceStack source, boolean enabled) {
        if (!allowed(source)) {
            source.sendFailure(Component.translatable("message.more_stock_loans.chat.rules_denied"));
            return 0;
        }
        boolean now = LoanRules.set(source.getServer(), LoanRules.MORTGAGE, enabled);
        source.sendSuccess(() -> Component.translatable(
                        now ? "gui.more_stock_loans.rules_command.mortgage_on" : "gui.more_stock_loans.rules_command.mortgage_off")
                .withStyle(now ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
        return 1;
    }

    /** 「我的信用报告」：分数、系数、当前能借多少、逾期/违约记录。 */
    private static int credit(CommandSourceStack source) {
        net.minecraft.server.level.ServerPlayer player = source.getPlayer();
        MinecraftServer server = source.getServer();
        if (player == null || server == null) {
            source.sendFailure(Component.translatable("message.more_stock_loans.chat.credit_console"));
            return 0;
        }
        java.util.UUID id = player.getUUID();
        LoanData data = LoanManager.data(server);
        int score = LoanManager.creditScore(server, id);
        double factor = LoanManager.creditFactor(server, id);
        long limit = LoanManager.mortgageLimit(server, player);
        long owed = LoanManager.owedForMortgage(server, player);
        cn.blockforge.generated.morestockloans.data.CreditRecord record =
                data.creditOrNull(id);
        int overdue = record == null ? 0 : record.overdueDays();
        int defaults = record == null ? 0 : record.defaults();
        source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.credit.title")
                .withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.credit.score",
                        score, grade(score))
                .withStyle(score >= 700 ? ChatFormatting.GREEN
                        : score >= 550 ? ChatFormatting.YELLOW : ChatFormatting.RED), false);
        if (LoanRules.mortgageEnabled(server)) {
            source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.credit.limit",
                    MarketFormat.emc((double) Math.max(0L, limit - owed)),
                    MarketFormat.percent(factor)), false);
        } else {
            source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.credit.limit_off",
                    MarketFormat.percent(factor)), false);
        }
        source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.credit.history",
                overdue, defaults).withStyle(ChatFormatting.GRAY), false);
        source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.credit.hint")
                .withStyle(ChatFormatting.DARK_GRAY), false);
        return 1;
    }

    /** 分数 → 「极好 / 良好 / 一般 / 较差 / 很差」。 */
    private static Component grade(int score) {
        int grade = score >= 780 ? 4 : score >= 700 ? 3 : score >= 620 ? 2 : score >= 550 ? 1 : 0;
        return Component.translatable("gui.more_stock_loans.credit.grade." + grade);
    }

    private static int banks(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        LoanData data = LoanManager.data(server);
        BankMarket.ensure(server, data, LoanManager.today(server));
        List<DynamicBank> open = data.openBanks();
        int limit = data.bankLimit();
        source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.rules_command.banks_title",
                open.size(), limit).withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.rules_command.banks_hint",
                        limit, cn.blockforge.generated.morestockloans.data.LoanLimits.MAX_BANK_LIMIT)
                .withStyle(ChatFormatting.DARK_GRAY), false);
        for (DynamicBank bank : open) {
            source.sendSuccess(() -> Component.translatable("gui.more_stock_loans.bank.row_short",
                            Component.translatable(bank.name()),
                            MarketFormat.percent(bank.definition().ratePerDay()),
                            bank.definition().termDays(),
                            MarketFormat.emc((double) bank.definition().maxAmount()))
                    .withStyle(bank.definition().ratePerDay() >= 0.02D ? ChatFormatting.RED : ChatFormatting.GRAY), false);
        }
        return open.size();
    }

    private static boolean allowed(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        return source.hasPermission(2) || (server != null && server.isSingleplayer());
    }

    private static Component onOff(boolean value) {
        return Component.translatable(value
                ? "gui.more_stock_loans.rules_command.on"
                : "gui.more_stock_loans.rules_command.off");
    }
}
