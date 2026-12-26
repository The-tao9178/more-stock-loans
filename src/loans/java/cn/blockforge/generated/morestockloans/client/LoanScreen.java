package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.data.LoanLimits;
import cn.blockforge.generated.morestockloans.data.LoanMode;
import cn.blockforge.generated.morestockloans.logic.LoanNames;
import cn.blockforge.generated.morestockloans.logic.LoanRisk;
import cn.blockforge.generated.morestockloans.net.LoanActionPayload;
import cn.blockforge.generated.morestockloans.net.LoanSnapshotPayload;
import cn.blockforge.generated.sharedstockexchange.client.UiPanelScreen;
import cn.blockforge.generated.sharedstockexchange.market.MarketFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * 贷款系统界面（工作台合出来的「贷款终端」右键打开）。
 *
 * <p>整块界面按 420×262 的设计尺寸摆，再由 {@link UiPanelScreen} 统一缩放居中，
 * 所以窗口小也不会被切掉、大窗口也不会糊。
 *
 * <p>页签：银行借贷 / 我的贷款 / 玩家借贷（双向挂单 + 搜人）/ 收账（放贷方）/ 管理 / 银行规则。
 * 这里一个数字都不算：现金、欠款、利率、状态全部来自服务器推来的 {@link LoanSnapshotPayload}，
 * 按钮只负责发请求，服务器验证完再推新快照回来。
 *
 * <p>性能：所有要显示的文字都在 {@link #rebuildRows()} 里拼好存成 {@link Line}，
 * 每帧只做「画字」；只有快照真的变了（{@link LoanClientState#revision()} 变了）或者切页签时才重拼。
 * 以前每帧都翻译 + 格式化十几次，打开界面会明显掉帧。
 */
public class LoanScreen extends UiPanelScreen {
    private static final int PANEL_W = 420;
    private static final int PANEL_H = 262;
    private static final int ROW_START = 62;
    private static final int ROW_HEIGHT = 22;
    private static final int MAX_ROWS = 6;
    /** 银行最多 10 家（房主能把上限调到 10），家数多的时候行高自动压缩，全部排得下。 */
    private static final int BANK_MAX_ROWS = 10;
    private static final int BANK_ROW_HEIGHT = 18;
    /** 超过 8 家时用的紧凑行高：10 家也能排在「借款金额」那一行上面。 */
    private static final int BANK_ROW_HEIGHT_TIGHT = 15;

    /** 「玩家借贷」页签：市场挂单最多显示几条、每行多高。 */
    private static final int OFFER_MAX_ROWS = 4;
    private static final int OFFER_ROW_START = 94;
    private static final int OFFER_ROW_STEP = 18;
    /** 搜索框右边最多排几个「在线玩家」按钮（点一下就是点名发给 TA）。 */
    private static final int SEARCH_RESULTS = 3;

    private static final int TAB_BANK = 0;
    private static final int TAB_MINE = 1;
    private static final int TAB_PLAYER = 2;
    private static final int TAB_LENDING = 3;
    /** 管理员/房主专用：改任何一笔贷款的还款时间。没权限的人看不到这个页签。 */
    private static final int TAB_ADMIN = 4;
    /** 管理员/房主专用：改银行贷款规则（有边界，改不出「免息贷款」）。 */
    private static final int TAB_RULES = 5;

    /** 六个页签平分一行：每个 62 宽、间隔 4，从 x=9 排到 x=401。 */
    private static final int TAB_WIDTH = 62;
    private static final int TAB_STEP = 66;
    private static final int TAB_START_X = 9;
    /**
     * 「银行规则」页的银行列表：2 列 × 5 行 = 最多 10 家（正好是上限能调到的最大值）。
     * 一列放不下 10 家，两列才不会把下面的输入框挤掉。
     */
    private static final int RULE_LIST_COLUMNS = 2;
    private static final int RULE_LIST_ROWS = 5;
    private static final int RULE_MAX_BANKS = RULE_LIST_COLUMNS * RULE_LIST_ROWS;
    private static final int RULE_LIST_X = 8;
    /** 列表第一行的 y：从页签（34~52）下面留一点空开始，不压页签也不压下面的输入框。 */
    private static final int RULE_LIST_Y = 62;
    private static final int RULE_LIST_STEP = 12;
    private static final int RULE_LIST_COL_STEP = 202;
    /** 「管理」页一次最多显示几笔（最急的排前面）。 */
    private static final int ADMIN_MAX_ROWS = 6;

    private static final int COLOR_PANEL = 0xF01A1E24;
    private static final int COLOR_BORDER = 0xFF3A4148;
    private static final int COLOR_TITLE = 0xFFFFE082;
    private static final int COLOR_TEXT = 0xFFE6E6E6;
    private static final int COLOR_DIM = 0xFF9AA0A6;
    private static final int COLOR_GOLD = 0xFFFFC857;
    private static final int COLOR_RED = 0xFFFF6B6B;

    /** 一行要画的字（在 rebuildRows 里拼好、按宽度截断好，render 里直接画）。 */
    private record Line(String text, int x, int y, int color) {
    }

    private int tab;
    private String titleText = "";
    private List<Line> lines = List.of();

    private EditBox bankAmountBox;
    /** 玩家借贷页签的「搜玩家」框：不用打全名，打几个字就能在右边列表里点人。 */
    private EditBox offerSearchBox;
    private EditBox offerAmountBox;
    private EditBox offerTermBox;
    private EditBox offerRateBox;
    private EditBox offerLateBox;
    private EditBox offerGraceBox;
    private Button forceLiquidateButton;
    private Button offerModeButton;
    /** 「我放贷 / 我借款」：同一个表单两个方向。 */
    private Button offerSideButton;
    private Button offerPublishButton;
    private boolean offerDailyMode;
    /** true = 挂放贷单（我有钱可借），false = 挂借款需求（我想借钱）。 */
    private boolean offerSideLending = true;
    /** 搜索框里点中的定向对象；null = 公开挂单。 */
    private UUID offerTargetId;
    private String offerTargetName = "";
    /** 「管理」页签按钮：只有管理员/房主才显示。 */
    private Button adminTabButton;
    /** 管理页里「还款日 = 今天 + N 天」的 N。 */
    private EditBox adminDaysBox;

    /** 「银行规则」页签：只有管理员/房主才显示。 */
    private Button rulesTabButton;
    private EditBox ruleRateBox;
    private EditBox ruleTermBox;
    private EditBox ruleLateBox;
    private EditBox ruleGraceBox;
    private EditBox ruleAmountBox;
    private Button ruleApplyButton;
    private Button ruleResetButton;
    /** 银行数量上限（1~10）的输入框。 */
    private EditBox ruleLimitBox;
    private Button ruleLimitButton;
    /** 全服强平线（5%~50%）的输入框和按钮。 */
    private EditBox ruleLineBox;
    private Button ruleLineButton;

    /**
     * 「开一家新银行」的表单：每一项都自己填，<b>不再拿哪家银行当模板</b>。
     * 名字、日息、期限、罚息、宽限、起借、额度上限 + 两个开关（还款方式 / 违约强平）。
     */
    private EditBox createNameBox;
    private EditBox createRateBox;
    private EditBox createTermBox;
    private EditBox createLateBox;
    private EditBox createGraceBox;
    private EditBox createMinBox;
    private EditBox createMaxBox;
    private Button createModeButton;
    private Button createLiquidateButton;
    private Button createButton;
    /** true = 按天还，false = 到期一次还清。 */
    private boolean createDailyMode;
    /** 这家新银行判违约时要不要强平。 */
    private boolean createLiquidateOnDefault;
    /** 刚点过「开一家新银行」：填的名字，以及点下去那一刻的银行家数（开成了才清空名字）。 */
    private String pendingBankName = "";
    private int pendingBankCount = -1;

    /** 让选中的银行倒闭：第一次点变成「再点一次确认」，防止误伤。 */
    private Button ruleCloseButton;
    private String closeConfirmId = "";
    /** 银行规则页里选中的是第几家银行（-1 = 还没选）。 */
    private int selectedBank = -1;
    /** 上一次把哪家银行的规则填进输入框，用来判断「换了一家，要重新填」。 */
    private int filledBank = -1;

    private final List<AbstractWidget> rowWidgets = new ArrayList<>();
    private long builtRevision = Long.MIN_VALUE;
    private int builtTab = -1;
    /** 有没有跟服务器说过「我开着贷款界面」：说过就要在关掉时撤销一次，别让服务器白推。 */
    private boolean announcedOpen;

    public LoanScreen() {
        super(Component.translatable("gui.more_stock_loans.title"));
    }

    /** 打开界面。要最新数据、以及「我开着界面」这件事，由 {@link #init()} 里的一个包一起办。 */
    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getConnection() == null) {
            return;
        }
        minecraft.setScreen(new LoanScreen());
    }

    @Override
    protected void init() {
        super.init();
        // 告诉服务器「我开着贷款界面」：它会回一份最新快照，
        // 之后别人发布/撤回/成交挂单时也会顺手推给我——两个人同时开着，一个人发布另一个马上能看到
        this.announceOpen();
        this.applyDesignSize(PANEL_W, PANEL_H);
        this.rowWidgets.clear();
        this.builtTab = -1;

        // 六个页签平分一行；「管理」「银行规则」两个先建出来，等快照回来知道有没有权限再决定显不显示
        this.addRenderableWidget(Button.builder(Component.translatable("gui.more_stock_loans.tab.bank"),
                        button -> this.switchTab(TAB_BANK))
                .bounds(this.tabX(0), 34, TAB_WIDTH, 18).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.more_stock_loans.tab.mine"),
                        button -> this.switchTab(TAB_MINE))
                .bounds(this.tabX(1), 34, TAB_WIDTH, 18).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.more_stock_loans.tab.player"),
                        button -> this.switchTab(TAB_PLAYER))
                .bounds(this.tabX(2), 34, TAB_WIDTH, 18).build());
        this.addRenderableWidget(Button.builder(Component.translatable("gui.more_stock_loans.tab.lending"),
                        button -> this.switchTab(TAB_LENDING))
                .bounds(this.tabX(3), 34, TAB_WIDTH, 18).build());
        this.adminTabButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.more_stock_loans.tab.admin"),
                        button -> this.switchTab(TAB_ADMIN))
                .bounds(this.tabX(4), 34, TAB_WIDTH, 18).build());
        this.adminTabButton.visible = false;
        this.adminTabButton.active = false;

        this.rulesTabButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.more_stock_loans.tab.rules"),
                        button -> this.switchTab(TAB_RULES))
                .bounds(this.tabX(5), 34, TAB_WIDTH, 18).build());
        this.rulesTabButton.visible = false;
        this.rulesTabButton.active = false;

        this.forceLiquidateButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.more_stock_loans.force_liquidate"),
                        button -> PacketDistributor.sendToServer(LoanActionPayload.simple(
                                LoanActionPayload.ACTION_FORCE_LIQUIDATE)))
                .bounds(300, 226, 112, 18).build());
        this.forceLiquidateButton.visible = false;
        this.forceLiquidateButton.active = false;

        this.bankAmountBox = new EditBox(this.font, 112, 224, 90, 16,
                Component.translatable("gui.more_stock_loans.amount"));
        this.bankAmountBox.setMaxLength(12);
        this.bankAmountBox.setValue("1000");
        this.bankAmountBox.setFilter(text -> text.isEmpty() || text.matches("\\d{1,12}"));
        this.addRenderableWidget(this.bankAmountBox);

        // 玩家借贷页签：搜索框 + 市场挂单列表 + 一张「放贷/借款」共用的表单
        this.offerSearchBox = new EditBox(this.font, 8, 62, 118, 16,
                Component.translatable("gui.more_stock_loans.offer.search"));
        this.offerSearchBox.setMaxLength(16);
        this.offerSearchBox.setFilter(text -> text.matches("[A-Za-z0-9_]*"));
        // 每打一个字就重算右边的「在线玩家」按钮，不用点别的
        this.offerSearchBox.setResponder(text -> this.rebuildRows());
        this.addRenderableWidget(this.offerSearchBox);

        this.offerAmountBox = this.offerBox(8, 180, 60, "gui.more_stock_loans.amount");
        this.offerTermBox = this.offerBox(74, 180, 36, "gui.more_stock_loans.offer.term_hint");
        this.offerRateBox = this.offerBox(116, 180, 36, "gui.more_stock_loans.rate");
        this.offerLateBox = this.offerBox(158, 180, 36, "gui.more_stock_loans.late");
        this.offerGraceBox = this.offerBox(200, 180, 36, "gui.more_stock_loans.grace");
        // 金额/天数/宽限只要整数：带小数点会让下面的 parse 掉进默认值，白白填错
        this.offerAmountBox.setFilter(text -> text.matches("\\d{0,12}"));
        this.offerTermBox.setFilter(text -> text.matches("\\d{0,3}"));
        this.offerGraceBox.setFilter(text -> text.matches("\\d{0,2}"));

        this.adminDaysBox = new EditBox(this.font, 112, 210, 48, 16,
                Component.translatable("gui.more_stock_loans.admin.days"));
        this.adminDaysBox.setMaxLength(4);
        this.adminDaysBox.setValue("30");
        this.adminDaysBox.setFilter(text -> text.isEmpty() || text.matches("\\d{1,4}"));
        this.adminDaysBox.setVisible(false);
        this.addRenderableWidget(this.adminDaysBox);

        // 「银行规则」页签的输入框：日息%、天数、罚息%、宽限天数、额度上限
        this.ruleRateBox = this.ruleBox(52, 136, 46, "gui.more_stock_loans.rules.rate");
        this.ruleTermBox = this.ruleBox(140, 136, 38, "gui.more_stock_loans.rules.term");
        this.ruleLateBox = this.ruleBox(230, 136, 46, "gui.more_stock_loans.rules.late");
        this.ruleGraceBox = this.ruleBox(318, 136, 36, "gui.more_stock_loans.rules.grace");
        this.ruleAmountBox = this.ruleBox(48, 156, 72, "gui.more_stock_loans.rules.amount");
        this.ruleApplyButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.more_stock_loans.rules.apply"),
                        button -> this.applySelectedBank())
                .bounds(124, 155, 48, 18).build());
        this.ruleResetButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.more_stock_loans.rules.reset"),
                        button -> this.resetSelectedBank())
                .bounds(176, 155, 68, 18).build());
        // 「让这家倒闭」：第一次点只记下「要关的是哪家」，再点一次才真发出去
        this.ruleCloseButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.more_stock_loans.rules.close"),
                        button -> this.closeSelectedBank())
                .bounds(340, 122, 72, 12).build());
        // 银行数量上限（默认 8、最多 10），改完点右边的按钮
        this.ruleLimitBox = this.ruleBox(270, 156, 26, "gui.more_stock_loans.rules.limit");
        this.ruleLimitBox.setMaxLength(2);
        this.ruleLimitBox.setFilter(text -> text.matches("\\d{0,2}"));
        this.ruleLimitButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.more_stock_loans.rules.limit_apply"),
                        button -> this.applyBankLimit())
                .bounds(300, 155, 80, 18).build());
        // 全服强平线：权益跌破「持仓变现价值 × 这个百分比」就强制平仓
        this.ruleLineBox = this.ruleBox(55, 176, 34, "gui.more_stock_loans.rules.line_hint");
        this.ruleLineBox.setMaxLength(2);
        this.ruleLineBox.setFilter(text -> text.matches("\\d{0,2}"));
        this.ruleLineButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.more_stock_loans.rules.line_apply"),
                        button -> this.applyLiquidationLine())
                .bounds(93, 175, 72, 18).build());

        // 「开一家新银行」：这里的每一项都要自己填，不再从哪家银行抄模板
        this.createNameBox = this.createBox(26, 204, 74, "gui.more_stock_loans.rules.create_hint", 16,
                text -> text.codePoints().noneMatch(Character::isISOControl));
        this.createRateBox = this.createBox(131, 204, 30, "gui.more_stock_loans.rules.rate", 6,
                text -> text.matches("\\d*[.]?\\d*"));
        this.createTermBox = this.createBox(183, 204, 24, "gui.more_stock_loans.rules.term", 4,
                text -> text.matches("\\d{0,4}"));
        this.createLateBox = this.createBox(238, 204, 30, "gui.more_stock_loans.rules.late", 6,
                text -> text.matches("\\d*[.]?\\d*"));
        this.createGraceBox = this.createBox(290, 204, 24, "gui.more_stock_loans.rules.grace", 2,
                text -> text.matches("\\d{0,2}"));
        this.createMinBox = this.createBox(336, 204, 50, "gui.more_stock_loans.rules.create_min", 7,
                text -> text.matches("\\d{0,7}"));
        this.createMaxBox = this.createBox(26, 220, 64, "gui.more_stock_loans.rules.amount", 7,
                text -> text.matches("\\d{0,7}"));
        this.createModeButton = this.addRenderableWidget(Button.builder(this.createModeLabel(),
                        button -> {
                            this.createDailyMode = !this.createDailyMode;
                            button.setMessage(this.createModeLabel());
                        })
                .bounds(96, 220, 94, 16).build());
        this.createLiquidateButton = this.addRenderableWidget(Button.builder(this.createLiquidateLabel(),
                        button -> {
                            this.createLiquidateOnDefault = !this.createLiquidateOnDefault;
                            button.setMessage(this.createLiquidateLabel());
                        })
                .bounds(194, 220, 92, 16).build());
        this.createButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("gui.more_stock_loans.rules.create"),
                        button -> this.createBank())
                .bounds(290, 220, 122, 16).build());
        // 默认值：开一家「日息 1%、14 天、到期还」的普通银行；想改成什么样由房主自己动手
        this.createRateBox.setValue("1");
        this.createTermBox.setValue("14");
        this.createLateBox.setValue("2");
        this.createGraceBox.setValue("2");
        this.createMinBox.setValue(Long.toString(LoanLimits.MIN_PRINCIPAL));
        this.createMaxBox.setValue("20000");

        for (AbstractWidget widget : List.<AbstractWidget>of(this.ruleApplyButton, this.ruleResetButton,
                this.ruleCloseButton, this.ruleLimitBox, this.ruleLimitButton, this.ruleLineBox,
                this.ruleLineButton, this.createNameBox, this.createRateBox, this.createTermBox,
                this.createLateBox, this.createGraceBox, this.createMinBox, this.createMaxBox,
                this.createModeButton, this.createLiquidateButton, this.createButton)) {
            widget.visible = false;
            widget.active = false;
        }

        this.offerAmountBox.setValue("1000");
        this.offerTermBox.setValue("7");
        this.offerRateBox.setValue("1");
        this.offerLateBox.setValue("2");
        this.offerGraceBox.setValue("2");

        // 「我放贷 / 我借款」：切换这一单是放贷单还是借款需求
        this.offerSideButton = this.addRenderableWidget(Button.builder(this.sideLabel(),
                        button -> {
                            this.offerSideLending = !this.offerSideLending;
                            button.setMessage(this.sideLabel());
                            this.rebuildRows();
                        })
                .bounds(242, 180, 80, 16).build());

        // 玩家自定义「还款方式」：到期一次还清 / 每天还一点
        this.offerModeButton = this.addRenderableWidget(Button.builder(this.modeLabel(),
                        button -> {
                            this.offerDailyMode = !this.offerDailyMode;
                            button.setMessage(this.modeLabel());
                        })
                .bounds(326, 180, 86, 16).build());

        // 发布：没点人名 = 公开挂单；点了人名 = 只发给 TA
        this.offerPublishButton = this.addRenderableWidget(Button.builder(this.publishLabel(),
                        button -> this.publishOffer())
                .bounds(8, 198, 150, 18).build());

        this.rebuildRows();
    }

    /** 银行规则用的输入框：只收数字和小数点，默认隐藏。 */
    private EditBox ruleBox(int x, int y, int width, String hintKey) {
        EditBox box = new EditBox(this.font, x, y, width, 16, Component.translatable(hintKey));
        box.setMaxLength(10);
        box.setFilter(text -> text.matches("\\d*[.]?\\d*"));
        box.setVisible(false);
        this.addRenderableWidget(box);
        return box;
    }

    /**
     * 「开一家新银行」表单里的一个输入框（矮一点，一行要塞好几个）。
     * 和上面那个 ruleBox 的区别只有高度、长度和各自的过滤规则（名字要收中文，数字框只收数字）。
     */
    private EditBox createBox(int x, int y, int width, String hintKey, int maxLength,
                              java.util.function.Predicate<String> filter) {
        EditBox box = new EditBox(this.font, x, y, width, 14, Component.translatable(hintKey));
        box.setMaxLength(maxLength);
        box.setFilter(filter);
        box.setVisible(false);
        this.addRenderableWidget(box);
        return box;
    }

    /** 新银行的还款方式按钮文字。 */
    private Component createModeLabel() {
        return Component.translatable("gui.more_stock_loans.rules.create_mode",
                Component.translatable(this.createDailyMode
                        ? "gui.more_stock_loans.mode.daily"
                        : "gui.more_stock_loans.mode.bullet"));
    }

    /** 新银行「违约要不要强平」按钮文字。 */
    private Component createLiquidateLabel() {
        return Component.translatable(this.createLiquidateOnDefault
                ? "gui.more_stock_loans.rules.create_liq_on"
                : "gui.more_stock_loans.rules.create_liq_off");
    }

    private EditBox offerBox(int x, int y, int width, String hintKey) {
        EditBox box = new EditBox(this.font, x, y, width, 16, Component.translatable(hintKey));
        box.setMaxLength(32);
        box.setFilter(text -> text.matches("\\d*[.]?\\d*"));
        this.addRenderableWidget(box);
        return box;
    }

    private Component modeLabel() {
        return Component.translatable("gui.more_stock_loans.offer.mode",
                Component.translatable(this.offerDailyMode
                        ? "gui.more_stock_loans.mode.daily"
                        : "gui.more_stock_loans.mode.bullet"));
    }

    private void switchTab(int next) {
        this.tab = next;
        // 换页签就把「再点一次确认倒闭」忘了，免得下次回来手一滑点掉一家银行
        this.closeConfirmId = "";
        this.setFocused(null);
        this.rebuildRows();
    }

    /** 第 index 个页签的横坐标。 */
    private int tabX(int index) {
        return TAB_START_X + index * TAB_STEP;
    }

    private static long parse(EditBox box, long fallback) {
        if (box == null) {
            return fallback;
        }
        try {
            return Long.parseLong(box.getValue().trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private static double parseDouble(EditBox box, double fallback) {
        if (box == null) {
            return fallback;
        }
        try {
            return Double.parseDouble(box.getValue().trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    private Component sideLabel() {
        return Component.translatable(this.offerSideLending
                ? "gui.more_stock_loans.offer.side_lend"
                : "gui.more_stock_loans.offer.side_borrow");
    }

    private Component publishLabel() {
        return this.offerTargetId == null
                ? Component.translatable(this.offerSideLending
                ? "gui.more_stock_loans.offer.publish_lend"
                : "gui.more_stock_loans.offer.publish_borrow")
                : Component.translatable("gui.more_stock_loans.offer.publish_target", this.offerTargetName);
    }

    /** 输入框里的天数：0（或空）= 期限面议。 */
    private int termValue() {
        return (int) Math.max(0L, Math.min(LoanLimits.MAX_TERM_DAYS, parse(this.offerTermBox, 0L)));
    }

    /** 发布挂单：点过人名就定向发给 TA，没点就是公开挂单。 */
    private void publishOffer() {
        long amount = parse(this.offerAmountBox, 1000L);
        int term = this.termValue();
        double ratePercent = Math.max(0.0D, Math.min(2.0D, parseDouble(this.offerRateBox, 1.0D)));
        double latePercent = Math.max(0.0D, Math.min(5.0D, parseDouble(this.offerLateBox, 2.0D)));
        int grace = (int) Math.max(0L, Math.min(30L, parse(this.offerGraceBox, 2L)));
        PacketDistributor.sendToServer(LoanActionPayload.offer(
                this.offerTargetId == null ? "" : this.offerTargetName,
                amount, term, grace, ratePercent / 100.0D, latePercent / 100.0D,
                this.offerDailyMode ? 1 : 0,
                this.offerSideLending ? 0 : LoanActionPayload.FLAG_BORROW_REQUEST));
    }

    /** 点人名：选中 = 只发给 TA；再点一次取消，回到公开挂单。 */
    private void pickTarget(UUID id, String name) {
        if (id != null && id.equals(this.offerTargetId)) {
            this.offerTargetId = null;
            this.offerTargetName = "";
        } else {
            this.offerTargetId = id;
            this.offerTargetName = name == null ? "" : name;
        }
        this.setFocused(null);
        this.rebuildRows();
    }

    /** 成交一张挂单：放贷单是「接受」，借款需求是「出借」。 */
    private void dealOffer(LoanSnapshotPayload.OfferView offer) {
        PacketDistributor.sendToServer(LoanActionPayload.accept(offer.id(), this.termValue()));
    }

    /**
     * 告诉服务器「我开着贷款界面」，顺便要一份最新快照。
     *
     * <p>只发一次：{@code init()} 在窗口大小变化时还会被调一遍，重复发没有意义
     * （服务器那边是个集合，重复登记不会重复推，但没必要多发包）。
     */
    private void announceOpen() {
        if (this.announcedOpen || Minecraft.getInstance().getConnection() == null) {
            return;
        }
        this.announcedOpen = true;
        PacketDistributor.sendToServer(LoanActionPayload.simple(LoanActionPayload.ACTION_SCREEN_OPEN));
    }

    /**
     * 关掉界面（按 Esc、开了别的界面、退出世界都会走到这里）：
     * 撤销「我开着界面」的登记，服务器就不会继续给我推实时刷新了。
     */
    @Override
    public void removed() {
        super.removed();
        if (!this.announcedOpen) {
            return;
        }
        this.announcedOpen = false;
        // 断线时连接已经没了，这时候发包会抛异常，得先看一眼
        if (Minecraft.getInstance().getConnection() != null) {
            PacketDistributor.sendToServer(LoanActionPayload.simple(LoanActionPayload.ACTION_SCREEN_CLOSE));
        }
    }

    /** 页签或数据变了才重建按钮行和文字（不是每帧重建，免得点着点着按钮跑掉，也省掉每帧的格式化）。 */
    private void rebuildRows() {
        for (AbstractWidget widget : this.rowWidgets) {
            this.removeWidget(widget);
        }
        this.rowWidgets.clear();

        LoanSnapshotPayload current = LoanClientState.snapshot();
        // 上一次建的银行到底开成了没有：开成了才清空「名字」框，被打回就把名字留着让人改
        this.settlePendingBank(current);
        boolean canManage = current != null && current.canManage();
        if (this.adminTabButton != null) {
            this.adminTabButton.visible = canManage;
            this.adminTabButton.active = canManage;
        }
        if (this.rulesTabButton != null) {
            this.rulesTabButton.visible = canManage;
            this.rulesTabButton.active = canManage;
        }
        if ((this.tab == TAB_ADMIN || this.tab == TAB_RULES) && !canManage) {
            // 权限没了（比如被撤了 OP）就别停在这两个页签上
            this.tab = TAB_BANK;
        }
        boolean bank = this.tab == TAB_BANK;
        boolean player = this.tab == TAB_PLAYER;
        boolean admin = this.tab == TAB_ADMIN;
        boolean rules = this.tab == TAB_RULES;
        if (this.offerModeButton != null) {
            this.offerModeButton.visible = player;
        }
        if (this.offerSideButton != null) {
            this.offerSideButton.visible = player;
        }
        if (this.offerPublishButton != null) {
            this.offerPublishButton.visible = player;
            this.offerPublishButton.setMessage(this.publishLabel());
        }
        if (this.offerSearchBox != null) {
            this.offerSearchBox.setVisible(player);
            if (!player && this.getFocused() == this.offerSearchBox) {
                this.setFocused(null);
            }
        }
        if (this.adminDaysBox != null) {
            this.adminDaysBox.setVisible(admin);
            if (!admin && this.getFocused() == this.adminDaysBox) {
                this.setFocused(null);
            }
        }
        // 银行规则页的输入框：上面这一圈的 active 一定要跟着恢复，
        // 否则输入框「看得见、点得到位置，但怎么点都聚焦不上」——这就是之前「新银行名字 / 上限打不了字」的坑。
        for (EditBox box : List.of(this.ruleRateBox, this.ruleTermBox, this.ruleLateBox,
                this.ruleGraceBox, this.ruleAmountBox)) {
            this.showOnTab(box, rules);
        }
        this.showOnTab(this.ruleLimitBox, rules);
        this.showOnTab(this.ruleLineBox, rules);
        for (EditBox box : List.of(this.createNameBox, this.createRateBox, this.createTermBox,
                this.createLateBox, this.createGraceBox, this.createMinBox, this.createMaxBox)) {
            this.showOnTab(box, rules);
        }
        this.showOnTab(this.ruleApplyButton, rules);
        this.showOnTab(this.ruleResetButton, rules);
        this.showOnTab(this.ruleLimitButton, rules);
        this.showOnTab(this.ruleLineButton, rules);
        this.showOnTab(this.createModeButton, rules);
        this.showOnTab(this.createLiquidateButton, rules);
        // 开新银行不再需要先选中一家当模板：只要有权限、点得到就能开（名额/重名由服务器查）
        this.showOnTab(this.createButton, rules);
        if (this.createModeButton != null) {
            this.createModeButton.setMessage(this.createModeLabel());
        }
        if (this.createLiquidateButton != null) {
            this.createLiquidateButton.setMessage(this.createLiquidateLabel());
        }
        boolean hasBanks = current != null && !current.banks().isEmpty();
        if (this.ruleCloseButton != null) {
            this.ruleCloseButton.visible = rules && hasBanks;
            this.ruleCloseButton.active = rules && hasBanks;
            // 选了另一家银行就退回「让这家倒闭」，不会拿着上一家的确认状态误关一家
            LoanSnapshotPayload.BankView chosen = this.selectedBankView();
            boolean confirming = chosen != null && chosen.id().equals(this.closeConfirmId);
            this.ruleCloseButton.setMessage(Component.translatable(confirming
                    ? "gui.more_stock_loans.rules.close_confirm"
                    : "gui.more_stock_loans.rules.close"));
        }
        if (this.forceLiquidateButton != null) {
            this.forceLiquidateButton.visible = false;
            this.forceLiquidateButton.active = false;
        }
        if (this.bankAmountBox != null) {
            this.bankAmountBox.setVisible(bank);
        }
        for (EditBox box : List.of(this.offerAmountBox, this.offerTermBox,
                this.offerRateBox, this.offerLateBox, this.offerGraceBox)) {
            if (box != null) {
                box.setVisible(player);
            }
        }

        List<Line> out = new ArrayList<>();
        this.titleText = Component.translatable("gui.more_stock_loans.title").getString();
        LoanSnapshotPayload snapshot = current;
        if (snapshot == null) {
            out.add(this.line(Component.translatable("gui.more_stock_loans.waiting").getString(),
                    8, ROW_START + 8, COLOR_DIM, 400));
        } else {
            this.buildHeader(out, snapshot);
            if (this.tab == TAB_BANK) {
                this.buildBankRows(snapshot, out);
            } else if (this.tab == TAB_MINE) {
                this.buildContractRows(snapshot, out);
            } else if (this.tab == TAB_PLAYER) {
                this.buildOfferRows(snapshot, out);
            } else if (this.tab == TAB_ADMIN) {
                this.buildAdminRows(snapshot, out);
            } else if (this.tab == TAB_RULES) {
                this.buildRulesRows(snapshot, out);
            } else {
                this.buildLendingRows(snapshot, out);
            }
        }
        this.lines = out;
        this.builtRevision = LoanClientState.revision();
        this.builtTab = this.tab;
    }

    /**
     * 顶部固定区：现金 / 欠款、抵押额度（或「抵押已关闭」）、强平线、禁贷提示、欠哪家银行。
     *
     * <p>抵押额度是服务器算好一起推下来的（{@code mortgageLimit}），客户端只负责显示，
     * 改包也借不到超过抵押的钱。
     */
    private void buildHeader(List<Line> out, LoanSnapshotPayload snapshot) {
        out.add(this.line(LoanBalanceText.balanceLine(snapshot.cash(), snapshot.debt()).getString(),
                8, 20, COLOR_GOLD, 190));
        // 右边一半：抵押机制开着就写能借多少，关了就写「已关闭」，再顺带标强平线
        Component credit = snapshot.mortgageEnabled()
                ? Component.translatable("gui.more_stock_loans.header_mortgage",
                MarketFormat.emc((double) snapshot.mortgageLimit()),
                MarketFormat.emc(Math.max(snapshot.positionValue(), 0.0D)))
                : Component.translatable("gui.more_stock_loans.header_mortgage_off");
        // 强平线：数字直接用服务器推下来的比例算，客户端的 10% 只是默认值，不能写死在这里；
        // 权益已经跌破时多一句红字，玩家至少知道自己为什么马上要没股票了
        double positionValue = Math.max(snapshot.positionValue(), 0.0D);
        boolean risky = false;
        if (positionValue > 0.0D && (snapshot.debt() > 0L || snapshot.cash() < 0L)) {
            double line = positionValue * (snapshot.liquidationPercent() / 100.0D);
            double equity = (double) snapshot.cash() + positionValue;
            credit = credit.copy().append(Component.translatable("gui.more_stock_loans.header_margin",
                    MarketFormat.emc(line), snapshot.liquidationPercent()));
            risky = equity < line;
            if (risky) {
                credit = credit.copy().append(
                        Component.translatable("gui.more_stock_loans.header_margin_risk"));
            }
        }
        out.add(this.line(credit.getString(), 202, 20,
                risky ? COLOR_RED : snapshot.mortgageEnabled() ? COLOR_TEXT : COLOR_GOLD, 210));
        // 信用分：所有页签都能看到。逾期/违约会把它拉低，抵押额度就跟着缩水
        out.add(this.line(Component.translatable("gui.more_stock_loans.header_credit",
                        snapshot.creditScore(), snapshot.creditFactorPercent()).getString(),
                300, 8, snapshot.creditScore() < 550 ? COLOR_RED : COLOR_GOLD, 112));
        if (snapshot.banDaysLeft() > 0L) {
            out.add(this.line(Component.translatable("gui.more_stock_loans.banned",
                    snapshot.banDaysLeft()).getString(), 64, 8, COLOR_RED, 230));
        }
        // 平仓后仍然欠着银行的钱（余额负数的一部分）：写清是哪家、多少
        if (snapshot.arrearsTotal() > 0L) {
            StringBuilder names = new StringBuilder();
            for (LoanSnapshotPayload.ArrearView arrear : snapshot.arrears()) {
                if (names.length() > 0) {
                    names.append("、");
                }
                names.append(LoanNames.of(arrear.bankName()).getString())
                        .append(' ')
                        .append(MarketFormat.emc((double) arrear.amount()));
            }
            out.add(this.line(Component.translatable("gui.more_stock_loans.arrears_line",
                    MarketFormat.emc((double) snapshot.arrearsTotal()), names.toString()).getString(),
                    8, 52, COLOR_RED, 404));
        }
    }

    private void buildBankRows(LoanSnapshotPayload snapshot, List<Line> out) {
        List<LoanSnapshotPayload.BankView> banks = snapshot.banks();
        if (banks.isEmpty()) {
            out.add(this.line(Component.translatable("gui.more_stock_loans.no_banks").getString(),
                    8, ROW_START + 8, COLOR_RED, 400));
        } else {
            int shown = Math.min(banks.size(), BANK_MAX_ROWS);
            // 银行上限能调到 10 家：家数一多就把行高压缩，最后一家也不会跑到「借款金额」那行上
            int step = shown <= 8 ? BANK_ROW_HEIGHT : BANK_ROW_HEIGHT_TIGHT;
            int buttonHeight = showButtonHeight(step);
            for (int i = 0; i < shown; i++) {
                LoanSnapshotPayload.BankView bank = banks.get(i);
                int y = ROW_START + i * step;
                String more = Component.translatable(bank.mode() == 1
                        ? "gui.more_stock_loans.mode.daily"
                        : "gui.more_stock_loans.mode.bullet").getString();
                int risk = LoanRisk.level(bank.ratePerDay());
                String line = Component.translatable("gui.more_stock_loans.bank.row",
                        riskLabel(risk), LoanNames.of(bank.nameKey()),
                        MarketFormat.percent(bank.ratePerDay()),
                        bank.termDays(), MarketFormat.emc((double) bank.minAmount()),
                        MarketFormat.emc((double) bank.maxAmount()), bank.active(), bank.maxActive(),
                        more).getString();
                // 高风险那几家标红：借之前就知道「逾期当天会被强平」
                out.add(this.line(line, 8, y + 4, risk >= LoanRisk.HIGH ? COLOR_RED : COLOR_TEXT, 316));
                Button borrow = Button.builder(Component.translatable("gui.more_stock_loans.bank.borrow"),
                                button -> this.borrow(bank))
                        .bounds(328, y, 84, buttonHeight).build();
                this.addRowWidget(borrow);
            }
        }
        out.add(this.line(Component.translatable("gui.more_stock_loans.amount").getString(),
                8, 228, COLOR_DIM, 100));
        out.add(this.line(Component.translatable("gui.more_stock_loans.bank.amount_hint").getString(),
                208, 228, COLOR_DIM, 200));
        out.add(this.line(Component.translatable("gui.more_stock_loans.hint").getString(),
                8, 248, COLOR_DIM, 404));
    }

    /** 行高压到 15 像素时按钮跟着矮一点，不然上下两行的按钮会叠在一起。 */
    private static int showButtonHeight(int rowHeight) {
        return Math.min(16, Math.max(11, rowHeight - 1));
    }

    private void buildContractRows(LoanSnapshotPayload snapshot, List<Line> out) {
        List<LoanSnapshotPayload.ContractView> contracts = snapshot.contracts();
        boolean overdue = false;
        if (contracts.isEmpty()) {
            out.add(this.line(Component.translatable("gui.more_stock_loans.no_loans").getString(),
                    8, ROW_START + 8, COLOR_DIM, 400));
        } else {
            for (int i = 0; i < Math.min(contracts.size(), MAX_ROWS); i++) {
                LoanSnapshotPayload.ContractView contract = contracts.get(i);
                int y = ROW_START + i * ROW_HEIGHT;
                String status = switch (contract.status()) {
                    case 1 -> Component.translatable("gui.more_stock_loans.status.overdue").getString();
                    case 2 -> Component.translatable("gui.more_stock_loans.status.defaulted").getString();
                    case 3 -> Component.translatable("gui.more_stock_loans.status.settled").getString();
                    default -> Component.translatable("gui.more_stock_loans.status.active").getString();
                };
                String timing = contract.daysToDue() >= 0L
                        ? Component.translatable("gui.more_stock_loans.days_left", contract.daysToDue()).getString()
                        : Component.translatable("gui.more_stock_loans.days_overdue",
                        contract.overdueDays()).getString();
                String line = Component.translatable("gui.more_stock_loans.contract.row",
                        LoanNames.of(contract.lenderName()), MarketFormat.emc((double) contract.principal()),
                        MarketFormat.emc((double) contract.remaining()),
                        MarketFormat.emc((double) contract.interest()),
                        MarketFormat.percent(contract.ratePerDay()), timing, status).getString();
                int color = contract.status() == 1 || contract.status() == 2 ? COLOR_RED
                        : contract.status() == 3 ? COLOR_DIM : COLOR_TEXT;
                out.add(this.line(line, 8, y + 5, color, 270));
                if (contract.status() == 1 || contract.status() == 2) {
                    overdue = true;
                }
                if (contract.status() != 3) {
                    // 已结清的合同只显示、不给按钮，省得点错
                    Button repay = Button.builder(Component.translatable("gui.more_stock_loans.contract.repay"),
                                    button -> PacketDistributor.sendToServer(LoanActionPayload.of(
                                            LoanActionPayload.ACTION_REPAY, contract.id(), 0L)))
                            .bounds(282, y, 62, 18).build();
                    Button settle = Button.builder(Component.translatable("gui.more_stock_loans.contract.settle"),
                                    button -> PacketDistributor.sendToServer(LoanActionPayload.of(
                                            LoanActionPayload.ACTION_SETTLE_EARLY, contract.id(), 0L)))
                            .bounds(348, y, 64, 18).build();
                    this.addRowWidget(repay);
                    this.addRowWidget(settle);
                }
            }
        }
        if (this.forceLiquidateButton != null) {
            this.forceLiquidateButton.visible = overdue;
            this.forceLiquidateButton.active = overdue;
        }
        out.add(this.line(Component.translatable("gui.more_stock_loans.contract.hint").getString(),
                8, 248, COLOR_DIM, 404));
    }

    /**
     * 「玩家借贷」页签：上面是市场挂单（放贷单 + 借款需求），下面是发布表单。
     *
     * <p>搜索框里打几个字，右边就只剩名字里带这几个字的在线玩家；点一个名字就是
     * 「定向发给 TA」，再点一次取消、回到公开挂单——这样就不用背别人的完整 ID 了。
     */
    private void buildOfferRows(LoanSnapshotPayload snapshot, List<Line> out) {
        List<PlayerInfo> matches = this.searchMatches();
        this.buildSearchButtons(matches);
        String query = this.offerSearchBox == null ? "" : this.offerSearchBox.getValue().trim();
        Component market;
        if (this.offerTargetId != null) {
            // 选中了人：把「这一单只发给谁」写在标题上，免得以为发到市场上了
            market = Component.translatable("gui.more_stock_loans.offer.market_target",
                    snapshot.offers().size(), this.offerTargetName);
        } else if (query.isEmpty()) {
            market = Component.translatable("gui.more_stock_loans.offer.market", snapshot.offers().size());
        } else {
            market = Component.translatable("gui.more_stock_loans.offer.market_search",
                    snapshot.offers().size(), matches.size());
        }
        out.add(this.line(market.getString(), 8, 80,
                this.offerTargetId != null ? COLOR_GOLD : COLOR_DIM, 404));

        List<LoanSnapshotPayload.OfferView> offers = snapshot.offers();
        if (offers.isEmpty()) {
            out.add(this.line(Component.translatable("gui.more_stock_loans.offer.none").getString(),
                    8, OFFER_ROW_START + 2, COLOR_DIM, 300));
        } else {
            int shown = Math.min(offers.size(), OFFER_MAX_ROWS);
            for (int i = 0; i < shown; i++) {
                LoanSnapshotPayload.OfferView offer = offers.get(i);
                int y = OFFER_ROW_START + i * OFFER_ROW_STEP;
                String side = Component.translatable(offer.lending()
                        ? "gui.more_stock_loans.offer.side.lend"
                        : "gui.more_stock_loans.offer.side.borrow").getString();
                String who;
                if (offer.mine()) {
                    who = Component.translatable("gui.more_stock_loans.offer.mine").getString()
                            + (offer.targeted() ? " → " + offer.targetName() : "");
                } else if (offer.incoming()) {
                    who = Component.translatable("gui.more_stock_loans.offer.to_you",
                            offer.ownerName()).getString();
                } else {
                    who = offer.ownerName();
                }
                String term = offer.termDays() > 0
                        ? Component.translatable("gui.more_stock_loans.offer.term_days", offer.termDays()).getString()
                        : Component.translatable("gui.more_stock_loans.offer.term_free").getString();
                String expiry = Component.translatable("gui.more_stock_loans.offer.expires_in",
                        offer.daysLeft()).getString();
                String text = Component.translatable("gui.more_stock_loans.offer.row", side, who,
                        MarketFormat.emc((double) offer.principal()),
                        MarketFormat.percent(offer.ratePerDay()), term, expiry).getString();
                int color = offer.mine() ? COLOR_DIM : offer.incoming() ? COLOR_GOLD : COLOR_TEXT;
                out.add(this.line(text, 8, y + 5, color, 256));
                if (offer.mine()) {
                    Button cancel = Button.builder(Component.translatable("gui.more_stock_loans.offer.cancel"),
                                    button -> PacketDistributor.sendToServer(LoanActionPayload.of(
                                            LoanActionPayload.ACTION_OFFER_CANCEL, offer.id(), 0L)))
                            .bounds(340, y, 64, 18).build();
                    this.addRowWidget(cancel);
                } else if (offer.incoming() || !offer.targeted()) {
                    // 公开单谁都能接；点名发给我的当然也能接
                    Button deal = Button.builder(Component.translatable(offer.lending()
                                    ? "gui.more_stock_loans.offer.accept"
                                    : "gui.more_stock_loans.offer.fund"),
                                    button -> this.dealOffer(offer))
                            .bounds(270, y, 64, 18).build();
                    this.addRowWidget(deal);
                    if (offer.incoming()) {
                        Button reject = Button.builder(Component.translatable("gui.more_stock_loans.offer.reject"),
                                        button -> PacketDistributor.sendToServer(LoanActionPayload.of(
                                                LoanActionPayload.ACTION_OFFER_CANCEL, offer.id(), 0L)))
                                .bounds(340, y, 64, 18).build();
                        this.addRowWidget(reject);
                    }
                }
            }
        }

        // 表单：一行五个输入框 + 两个开关，下面一个发布按钮
        out.add(this.line(Component.translatable("gui.more_stock_loans.amount").getString(),
                8, 170, COLOR_DIM, 58));
        out.add(this.line(Component.translatable("gui.more_stock_loans.offer.term_hint").getString(),
                74, 170, COLOR_DIM, 36));
        out.add(this.line(Component.translatable("gui.more_stock_loans.rate").getString(),
                116, 170, COLOR_DIM, 38));
        out.add(this.line(Component.translatable("gui.more_stock_loans.late").getString(),
                158, 170, COLOR_DIM, 38));
        out.add(this.line(Component.translatable("gui.more_stock_loans.grace").getString(),
                200, 170, COLOR_DIM, 36));
        out.add(this.line(Component.translatable("gui.more_stock_loans.offer.form_hint").getString(),
                166, 202, COLOR_DIM, 246));
        out.add(this.line(Component.translatable("gui.more_stock_loans.offer.hint").getString(),
                8, 222, COLOR_DIM, 404));
        out.add(this.line(Component.translatable("gui.more_stock_loans.offer.hint2").getString(),
                8, 236, COLOR_DIM, 404));
        out.add(this.line(Component.translatable("gui.more_stock_loans.offer.hint3").getString(),
                8, 250, COLOR_DIM, 404));
    }

    /** 搜索框过滤后的在线玩家（不含自己），最多取几个按钮的位置。 */
    private List<PlayerInfo> searchMatches() {
        List<PlayerInfo> all = new ArrayList<>();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getConnection() == null || minecraft.player == null) {
            return all;
        }
        String query = this.offerSearchBox == null
                ? "" : this.offerSearchBox.getValue().trim().toLowerCase(Locale.ROOT);
        for (PlayerInfo info : minecraft.getConnection().getOnlinePlayers()) {
            String name = info.getProfile().getName();
            if (name == null || info.getProfile().getId().equals(minecraft.player.getUUID())) {
                continue;
            }
            if (!query.isEmpty() && !name.toLowerCase(Locale.ROOT).contains(query)) {
                continue;
            }
            all.add(info);
        }
        all.sort((a, b) -> String.CASE_INSENSITIVE_ORDER.compare(
                a.getProfile().getName(), b.getProfile().getName()));
        return all;
    }

    /** 搜索框右边那排「点一下就点名」的玩家按钮。 */
    private void buildSearchButtons(List<PlayerInfo> matches) {
        int shown = Math.min(matches.size(), SEARCH_RESULTS);
        for (int i = 0; i < shown; i++) {
            PlayerInfo info = matches.get(i);
            UUID id = info.getProfile().getId();
            String name = info.getProfile().getName();
            boolean picked = id.equals(this.offerTargetId);
            // 名字太长就按按钮宽度截一下，别让字溢出按钮外面
            String label = this.font.plainSubstrByWidth((picked ? "✓" : "") + name, 80);
            Button button = Button.builder(Component.literal(label),
                            b -> this.pickTarget(id, name))
                    .bounds(130 + i * 88, 62, 86, 16).build();
            this.addRowWidget(button);
        }
    }

    /** 收账：我作为放贷方放出去的合同，可以看还欠多少、点「催收」提醒对方。 */
    private void buildLendingRows(LoanSnapshotPayload snapshot, List<Line> out) {
        long pending = snapshot.pendingPayout();
        int startY = ROW_START;
        if (pending > 0L) {
            out.add(this.line(Component.translatable("gui.more_stock_loans.lending.pending",
                    MarketFormat.emc((double) pending)).getString(), 8, ROW_START, COLOR_GOLD, 400));
            startY = ROW_START + 22;
        }
        List<LoanSnapshotPayload.LenderView> lending = snapshot.lending();
        if (lending.isEmpty()) {
            out.add(this.line(Component.translatable("gui.more_stock_loans.lending.none").getString(),
                    8, startY + 8, COLOR_DIM, 400));
        } else {
            int maxRows = (248 - startY) / ROW_HEIGHT;
            int shown = Math.min(lending.size(), Math.min(MAX_ROWS, maxRows));
            for (int i = 0; i < shown; i++) {
                LoanSnapshotPayload.LenderView view = lending.get(i);
                int y = startY + i * ROW_HEIGHT;
                String status = switch (view.status()) {
                    case 1 -> Component.translatable("gui.more_stock_loans.status.overdue").getString();
                    case 2 -> Component.translatable("gui.more_stock_loans.status.defaulted").getString();
                    case 3 -> Component.translatable("gui.more_stock_loans.status.settled").getString();
                    default -> Component.translatable("gui.more_stock_loans.status.active").getString();
                };
                String timing = view.daysToDue() >= 0L
                        ? Component.translatable("gui.more_stock_loans.days_left", view.daysToDue()).getString()
                        : Component.translatable("gui.more_stock_loans.days_overdue",
                        view.overdueDays()).getString();
                String line = Component.translatable("gui.more_stock_loans.lending.row",
                        view.borrowerName(), MarketFormat.emc((double) view.principal()),
                        MarketFormat.emc((double) view.remaining()), MarketFormat.emc((double) view.paid()),
                        timing, status).getString();
                int color = view.status() == 1 || view.status() == 2 ? COLOR_RED
                        : view.status() == 3 ? COLOR_DIM : COLOR_TEXT;
                out.add(this.line(line, 8, y + 5, color, 330));
                if (view.status() != 3) {
                    Button remind = Button.builder(Component.translatable("gui.more_stock_loans.lending.remind"),
                                    button -> PacketDistributor.sendToServer(LoanActionPayload.of(
                                            LoanActionPayload.ACTION_REMIND, view.id(), 0L)))
                            .bounds(344, y, 68, 18).build();
                    this.addRowWidget(remind);
                }
            }
        }
        out.add(this.line(Component.translatable("gui.more_stock_loans.lending.hint").getString(),
                8, 248, COLOR_DIM, 404));
    }

    /**
     * 管理（管理员/房主专用）：列出全服还没结清的贷款，把任意一笔的还款日改成「今天 + N 天」。
     *
     * <p>列表按到期日从急到缓排，只显示最急的 6 笔；真正生效与否由服务器再查一次权限，
     * 客户端这边只是把「怎么点」摆出来。
     */
    private void buildAdminRows(LoanSnapshotPayload snapshot, List<Line> out) {
        List<LoanSnapshotPayload.AdminView> contracts = snapshot.admin();
        if (!contracts.isEmpty()) {
            out.add(this.line(Component.translatable("gui.more_stock_loans.admin.count",
                    contracts.size()).getString(), 8, 194, COLOR_DIM, 400));
        }
        if (contracts.isEmpty()) {
            out.add(this.line(Component.translatable("gui.more_stock_loans.admin.none").getString(),
                    8, ROW_START + 8, COLOR_DIM, 400));
        } else {
            for (int i = 0; i < Math.min(contracts.size(), ADMIN_MAX_ROWS); i++) {
                LoanSnapshotPayload.AdminView view = contracts.get(i);
                int y = ROW_START + i * ROW_HEIGHT;
                String timing = view.daysToDue() >= 0L
                        ? Component.translatable("gui.more_stock_loans.days_left", view.daysToDue()).getString()
                        : Component.translatable("gui.more_stock_loans.days_overdue",
                        view.overdueDays()).getString();
                String text = Component.translatable("gui.more_stock_loans.admin.row",
                        LoanNames.of(view.lenderName()), view.borrowerName(),
                        MarketFormat.emc((double) view.principal()),
                        MarketFormat.emc((double) view.remaining()), timing).getString();
                int color = view.status() == 1 || view.status() == 2 ? COLOR_RED : COLOR_TEXT;
                out.add(this.line(text, 8, y + 5, color, 330));
                Button apply = Button.builder(Component.translatable("gui.more_stock_loans.admin.apply"),
                                button -> this.applyDue(view))
                        .bounds(344, y, 68, 18).build();
                this.addRowWidget(apply);
            }
        }
        out.add(this.line(Component.translatable("gui.more_stock_loans.admin.days_line").getString(),
                8, 214, COLOR_DIM, 100));
        out.add(this.line(Component.translatable("gui.more_stock_loans.admin.days_unit").getString(),
                166, 214, COLOR_DIM, 30));
        out.add(this.line(Component.translatable("gui.more_stock_loans.admin.hint1").getString(),
                8, 232, COLOR_DIM, 404));
        out.add(this.line(Component.translatable("gui.more_stock_loans.admin.hint2").getString(),
                8, 248, COLOR_DIM, 404));
    }

    /** 风险等级的显示文字。 */
    private static String riskLabel(int level) {
        return Component.translatable(level >= LoanRisk.HIGH
                ? "gui.more_stock_loans.risk.high"
                : level >= LoanRisk.MID
                ? "gui.more_stock_loans.risk.mid"
                : "gui.more_stock_loans.risk.low").getString();
    }

    /**
     * 「银行规则」页签（管理员/房主）。这一页分成五块：
     *
     * <ol>
     *   <li><b>银行列表</b>（两列五行，最多 10 家）：点「选中」把这家银行的规则填进下面的输入框；</li>
     *   <li><b>改选中银行的规则</b>：日息 / 天数 / 罚息 / 宽限 / 额度 +「应用 / 恢复默认」；</li>
     *   <li><b>银行家数上限</b>：1~10，调低不会关掉已经开着的银行；</li>
     *   <li><b>全服强平线</b>：5%~50%，权益跌破持仓的这个比例就强制平仓；</li>
     *   <li><b>开一家新银行</b>：名字、日息、天数、罚息、宽限、起借、额度、还款方式、违约强平，
     *       全由房主自己填——<b>不再拿哪家银行当模板</b>。</li>
     * </ol>
     *
     * <p>这里一个数都不算：填进去的是快照里「现在生效」的值，改完服务器会推一份新快照回来，
     * 输入框里的数字跟着变成真正生效的值——房主一眼就知道自己填的有没有被夹。
     */
    private void buildRulesRows(LoanSnapshotPayload snapshot, List<Line> out) {
        List<LoanSnapshotPayload.BankView> banks = snapshot.banks();
        int limit = snapshot.bankLimit();
        // 「现在几家在营业 / 上限几家」放在「已选」那一行的右边，不单占一行
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.count",
                        banks.size(), limit).getString(),
                232, 124, COLOR_GOLD, 96));
        if (banks.isEmpty()) {
            this.selectedBank = -1;
            this.filledBank = -1;
            out.add(this.line(Component.translatable("gui.more_stock_loans.no_banks").getString(),
                    8, RULE_LIST_Y + 8, COLOR_RED, 400));
        } else {
            if (this.selectedBank < 0 || this.selectedBank >= Math.min(banks.size(), RULE_MAX_BANKS)) {
                this.selectedBank = 0;
                this.filledBank = -1;
            }
            // 2 列 × 5 行：10 家也全列得出来，每行右边一个「选中」
            int shown = Math.min(banks.size(), RULE_MAX_BANKS);
            for (int i = 0; i < shown; i++) {
                LoanSnapshotPayload.BankView bank = banks.get(i);
                int x = RULE_LIST_X + (i / RULE_LIST_ROWS) * RULE_LIST_COL_STEP;
                int y = RULE_LIST_Y + (i % RULE_LIST_ROWS) * RULE_LIST_STEP;
                // 两列一行只有 128 像素，写不下完整的六项：这里只留「名字 + 日息 + 天数」，
                // 罚息/宽限/额度这些选中之后在下面的输入框里都是全的（点一下「选中」就能看）
                String text = Component.translatable("gui.more_stock_loans.rules.row",
                        LoanNames.of(bank.nameKey()), MarketFormat.percent(bank.ratePerDay()),
                        bank.termDays()).getString();
                boolean chosen = i == this.selectedBank;
                out.add(this.line((chosen ? "> " : "  ") + text, x, y + 1,
                        chosen ? COLOR_GOLD : COLOR_TEXT, 128));
                final int index = i;
                Button pick = Button.builder(
                                Component.translatable("gui.more_stock_loans.rules.pick"),
                                button -> this.selectBank(index))
                        .bounds(x + 132, y, 52, 11).build();
                this.addRowWidget(pick);
            }
            LoanSnapshotPayload.BankView chosen = banks.get(this.selectedBank);
            out.add(this.line(Component.translatable("gui.more_stock_loans.rules.selected",
                            LoanNames.of(chosen.nameKey())).getString(),
                    8, 124, COLOR_GOLD, 220));
            out.add(this.line(Component.translatable("gui.more_stock_loans.rules.rate").getString(),
                    8, 140, COLOR_DIM, 44));
            out.add(this.line(Component.translatable("gui.more_stock_loans.rules.term").getString(),
                    106, 140, COLOR_DIM, 34));
            out.add(this.line(Component.translatable("gui.more_stock_loans.rules.late").getString(),
                    186, 140, COLOR_DIM, 44));
            out.add(this.line(Component.translatable("gui.more_stock_loans.rules.grace").getString(),
                    284, 140, COLOR_DIM, 34));
            out.add(this.line(Component.translatable("gui.more_stock_loans.rules.amount").getString(),
                    8, 160, COLOR_DIM, 40));
            this.syncRuleBoxes(banks);
        }
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.limit").getString(),
                250, 160, COLOR_DIM, 20));
        this.syncLimitBox(snapshot);

        // 全服强平线：改的是「权益跌破持仓的百分之几就强平」，不是某一家银行的规则
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.line_label").getString(),
                8, 180, COLOR_DIM, 47));
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.line_hint",
                        LoanLimits.liquidationPercent(LoanLimits.DEFAULT_LIQUIDATION_RATIO)).getString(),
                169, 180, COLOR_DIM, 240));
        this.syncLineBox(snapshot);

        // 开一家新银行：全套规则自己填
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.create_title").getString(),
                8, 196, COLOR_GOLD, 404));
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.name").getString(),
                8, 208, COLOR_DIM, 18));
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.rate").getString(),
                104, 208, COLOR_DIM, 27));
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.term").getString(),
                165, 208, COLOR_DIM, 18));
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.late").getString(),
                211, 208, COLOR_DIM, 27));
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.grace").getString(),
                272, 208, COLOR_DIM, 18));
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.create_min").getString(),
                318, 208, COLOR_DIM, 18));
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.create_cap").getString(),
                8, 224, COLOR_DIM, 18));

        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.hint1").getString(),
                8, 240, COLOR_DIM, 404));
        out.add(this.line(Component.translatable("gui.more_stock_loans.rules.hint2").getString(),
                8, 250, COLOR_DIM, 404));
    }

    /** 上限输入框：没人打字时跟着服务器推下来的值走（改完失败也不会显示成假的数）。 */
    private void syncLimitBox(LoanSnapshotPayload snapshot) {
        if (this.ruleLimitBox == null || this.ruleLimitBox.isFocused()) {
            return;
        }
        String value = Integer.toString(snapshot.bankLimit());
        if (!value.equals(this.ruleLimitBox.getValue())) {
            this.ruleLimitBox.setValue(value);
        }
    }

    /** 强平线输入框：同一套规矩——没在打字就跟着服务器的值走。 */
    private void syncLineBox(LoanSnapshotPayload snapshot) {
        if (this.ruleLineBox == null || this.ruleLineBox.isFocused()) {
            return;
        }
        String value = Integer.toString(snapshot.liquidationPercent());
        if (!value.equals(this.ruleLineBox.getValue())) {
            this.ruleLineBox.setValue(value);
        }
    }

    /** 点某家银行的「选中」：换一家改，输入框立刻填成这家的规则。 */
    private void selectBank(int index) {
        this.selectedBank = index;
        this.filledBank = -1;
        this.closeConfirmId = "";
        this.setFocused(null);
        this.rebuildRows();
    }

    /** 把选中银行的规则填进输入框（换银行时强制填；同一家就只在没人打字时更新）。 */
    private void syncRuleBoxes(List<LoanSnapshotPayload.BankView> banks) {
        if (this.selectedBank < 0 || this.selectedBank >= banks.size()) {
            return;
        }
        LoanSnapshotPayload.BankView bank = banks.get(this.selectedBank);
        boolean force = this.filledBank != this.selectedBank;
        this.filledBank = this.selectedBank;
        setRuleValue(this.ruleRateBox, force, number(bank.ratePerDay() * 100.0D));
        setRuleValue(this.ruleTermBox, force, Integer.toString(bank.termDays()));
        setRuleValue(this.ruleLateBox, force, number(bank.lateRatePerDay() * 100.0D));
        setRuleValue(this.ruleGraceBox, force, Integer.toString(bank.graceDays()));
        setRuleValue(this.ruleAmountBox, force, Long.toString(bank.maxAmount()));
    }

    private static void setRuleValue(EditBox box, boolean force, String value) {
        if (box == null) {
            return;
        }
        if (!force && box.isFocused()) {
            // 正在打字就别抢：等他自己点「应用」，服务器推回来的新值再显示
            return;
        }
        if (force || !value.equals(box.getValue())) {
            box.setValue(value);
        }
    }

    /** 小数显示：整数不带小数点，其余最多两位（0.82% 不会变成 0.8200000001）。 */
    private static String number(double value) {
        double rounded = Math.rint(value * 100.0D) / 100.0D;
        if (Math.abs(rounded - Math.rint(rounded)) < 1.0E-9D) {
            return Long.toString((long) Math.rint(rounded));
        }
        String text = String.format(Locale.ROOT, "%.2f", rounded);
        while (text.endsWith("0")) {
            text = text.substring(0, text.length() - 1);
        }
        return text.endsWith(".") ? text.substring(0, text.length() - 1) : text;
    }

    /** 「应用」：把输入框里的数发给服务器（服务器会再夹一遍范围）。 */
    private void applySelectedBank() {
        LoanSnapshotPayload.BankView bank = this.selectedBankView();
        if (bank == null) {
            return;
        }
        long maxAmount = Math.max(1L, parse(this.ruleAmountBox, bank.maxAmount()));
        long term = Math.max(1L, Math.min(4000L, parse(this.ruleTermBox, bank.termDays())));
        long grace = Math.max(0L, Math.min(60L, parse(this.ruleGraceBox, bank.graceDays())));
        double ratePercent = Math.max(0.0D,
                Math.min(100.0D, parseDouble(this.ruleRateBox, bank.ratePerDay() * 100.0D)));
        double latePercent = Math.max(0.0D,
                Math.min(100.0D, parseDouble(this.ruleLateBox, bank.lateRatePerDay() * 100.0D)));
        PacketDistributor.sendToServer(new LoanActionPayload(LoanActionPayload.ACTION_SET_BANK,
                bank.id(), maxAmount, (int) term, (int) grace,
                ratePercent / 100.0D, latePercent / 100.0D, 0, 0, 0L));
    }

    /** 「恢复默认」：把这家银行改回数据包里的原始规则。 */
    private void resetSelectedBank() {
        LoanSnapshotPayload.BankView bank = this.selectedBankView();
        if (bank == null) {
            return;
        }
        this.filledBank = -1;
        PacketDistributor.sendToServer(new LoanActionPayload(LoanActionPayload.ACTION_RESET_BANK,
                bank.id(), 0L, 0, 0, 0.0D, 0.0D, 0, 0, 0L));
    }

    /**
     * 「设为上限」：把输入框里的家数发给服务器（1~10，服务器会再夹一遍）。
     *
     * <p>调低不会关掉任何已经开着的银行，只是不再自动开新的——界面上会写明现在有几家。
     */
    private void applyBankLimit() {
        long limit = Math.max(1L, Math.min(LoanLimits.MAX_BANK_LIMIT, parse(this.ruleLimitBox, 8L)));
        PacketDistributor.sendToServer(LoanActionPayload.bankLimit((int) limit));
    }

    /**
     * 「设为强平线」：把输入框里的百分比发给服务器（5~50，服务器会再夹一遍）。
     *
     * <p>改的是全服的线：权益跌破「持仓变现价值 × 这个比例」的人会被强制平仓。
     */
    private void applyLiquidationLine() {
        long percent = Math.max(Math.round(LoanLimits.MIN_LIQUIDATION_RATIO * 100.0D),
                Math.min(Math.round(LoanLimits.MAX_LIQUIDATION_RATIO * 100.0D),
                        parse(this.ruleLineBox, 10L)));
        PacketDistributor.sendToServer(LoanActionPayload.liquidationLine((int) percent));
    }

    /**
     * 「开一家新银行」：<b>每一项都取这个表单自己的输入框</b>，跟上面选中的是哪家银行没有关系
     * （之前是拿选中那家的规则当模板，房主想开一家完全不同的银行就得先改一家，很别扭）。
     *
     * <p>服务器还会再查一遍：重名、名额、日息最低 0.1%/天、期限至少 2 天、额度夹在硬上限里，
     * 不合格会在聊天栏说清楚。
     */
    private void createBank() {
        String name = this.createNameBox == null ? "" : this.createNameBox.getValue().trim();
        long maxAmount = Math.max(1L, parse(this.createMaxBox, 20_000L));
        long minAmount = Math.max(1L, parse(this.createMinBox, LoanLimits.MIN_PRINCIPAL));
        long term = Math.max(1L, Math.min(4000L, parse(this.createTermBox, 14L)));
        long grace = Math.max(0L, Math.min(60L, parse(this.createGraceBox, 2L)));
        double ratePercent = Math.max(0.0D, Math.min(100.0D, parseDouble(this.createRateBox, 1.0D)));
        double latePercent = Math.max(0.0D, Math.min(100.0D, parseDouble(this.createLateBox, 2.0D)));
        PacketDistributor.sendToServer(LoanActionPayload.openBank(name, maxAmount, minAmount, (int) term,
                (int) grace, ratePercent / 100.0D, latePercent / 100.0D,
                this.createDailyMode ? LoanMode.DAILY.ordinal() : LoanMode.BULLET.ordinal(),
                this.createLiquidateOnDefault));
        // 名字先留着，等服务器真把银行开出来再清（见 rebuildRows）：
        // 因为重名 / 名额满了被打回的时候名字还在，房主改一下就能再发，不用重新打一遍中文名
        this.pendingBankName = name;
        this.pendingBankCount = LoanClientState.snapshot() == null
                ? -1
                : LoanClientState.snapshot().banks().size();
    }

    /**
     * 上一次点「开一家新银行」时填的名字 / 当时的银行家数。
     *
     * <p>用来判断「这一家到底开成了没有」，两个条件都要满足才算开成：
     * <ol>
     *   <li>快照里的银行家数变多了（被重名、名额满打回时家数不变）；</li>
     *   <li>多出来的里面确实有一家叫这个名字（系统每天自动开行也会让家数 +1，不能算在头上）。</li>
     * </ol>
     * 开成才把名字框清空；被打回时名字留着，房主改一下就能再发，不用重打一遍中文名。
     */
    private void settlePendingBank(LoanSnapshotPayload current) {
        if (this.pendingBankCount < 0 || current == null) {
            return;
        }
        if (current.banks().size() <= this.pendingBankCount) {
            return;
        }
        boolean opened = false;
        for (LoanSnapshotPayload.BankView bank : current.banks()) {
            if (this.pendingBankName.equals(bank.nameKey())) {
                // 重名的银行本来就在列表里：家数变多 + 名字对上，说明这次真的开出来了
                opened = true;
                break;
            }
        }
        if (!opened) {
            return;
        }
        if (this.createNameBox != null && this.createNameBox.getValue().trim().equals(this.pendingBankName)) {
            this.createNameBox.setValue("");
        }
        this.pendingBankCount = -1;
        this.pendingBankName = "";
    }

    /**
     * 「让这家倒闭」：第一次点只是变成「再点一次确认」，第二次才真发出去。
     * 真倒闭由服务器执行（它还要检查「不能把最后一家关掉」）。
     */
    private void closeSelectedBank() {
        LoanSnapshotPayload.BankView bank = this.selectedBankView();
        if (bank == null) {
            return;
        }
        if (!bank.id().equals(this.closeConfirmId)) {
            this.closeConfirmId = bank.id();
            this.rebuildRows();
            return;
        }
        this.closeConfirmId = "";
        this.filledBank = -1;
        PacketDistributor.sendToServer(LoanActionPayload.closeBank(bank.id()));
    }

    private LoanSnapshotPayload.BankView selectedBankView() {
        LoanSnapshotPayload snapshot = LoanClientState.snapshot();
        if (snapshot == null) {
            return null;
        }
        List<LoanSnapshotPayload.BankView> banks = snapshot.banks();
        if (this.selectedBank < 0 || this.selectedBank >= banks.size()) {
            return null;
        }
        return banks.get(this.selectedBank);
    }

    /** 把这一行合同的还款日改成「今天 + 输入框里的天数」。 */
    private void applyDue(LoanSnapshotPayload.AdminView view) {
        long days = Math.max(1L, Math.min(3650L, parse(this.adminDaysBox, 30L)));
        PacketDistributor.sendToServer(LoanActionPayload.of(
                LoanActionPayload.ACTION_SET_DUE, view.id(), days));
    }

    /** 在构建时就把字截断到宽度内：每帧只画，不再重复截字符串。 */
    private Line line(String text, int x, int y, int color, int maxWidth) {
        return new Line(this.font.plainSubstrByWidth(text, maxWidth), x, y, color);
    }

    private void addRowWidget(AbstractWidget widget) {
        this.rowWidgets.add(widget);
        this.addRenderableWidget(widget);
    }

    /**
     * 让一个控件跟着页签「显示 + 可用」。
     *
     * <p>关键在 {@code active}：输入框如果只设 visible、active 一直是 false，
     * 它是画得出来的，但 {@code AbstractWidget#mouseClicked} 在 active=false 时直接返回，
     * 点上去不会聚焦——表现就是「这个框怎么点都打不了字」。
     * 之前「新银行名字」「银行上限」两个框就是这样被 initial 时的 active=false 焊死了。
     */
    private void showOnTab(AbstractWidget widget, boolean on) {
        if (widget == null) {
            return;
        }
        widget.visible = on;
        widget.active = on;
        if (!on && this.getFocused() == widget) {
            this.setFocused(null);
        }
    }

    private void borrow(LoanSnapshotPayload.BankView bank) {
        long amount = parse(this.bankAmountBox, bank.minAmount());
        long clamped = Math.max(bank.minAmount(), Math.min(bank.maxAmount(), amount));
        PacketDistributor.sendToServer(LoanActionPayload.of(LoanActionPayload.ACTION_BANK_BORROW,
                bank.id(), clamped));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (LoanClientState.revision() != this.builtRevision || this.tab != this.builtTab) {
            this.rebuildRows();
        }
        int panelMouseX = this.panelMouseX(mouseX);
        int panelMouseY = this.panelMouseY(mouseY);

        this.pushPanel(graphics);
        graphics.fill(0, 0, PANEL_W, PANEL_H, COLOR_PANEL);
        graphics.renderOutline(0, 0, PANEL_W, PANEL_H, COLOR_BORDER);

        graphics.drawString(this.font, this.titleText, 8, 8, COLOR_TITLE, false);
        for (Line line : this.lines) {
            graphics.drawString(this.font, line.text(), line.x(), line.y(), line.color(), false);
        }
        this.renderWidgets(graphics, panelMouseX, panelMouseY, partialTick);
        this.popPanel(graphics);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
