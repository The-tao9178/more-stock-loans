package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.CompanyTier;
import cn.blockforge.generated.morestockloans.market.LogoStyle;
import cn.blockforge.generated.morestockloans.market.MarketEvent;
import cn.blockforge.generated.morestockloans.market.MarketEvents;
import cn.blockforge.generated.morestockloans.market.NewsData;
import cn.blockforge.generated.morestockloans.net.NewsSnapshotPayload;
import cn.blockforge.generated.morestockloans.net.StockGodPayload;
import cn.blockforge.generated.sharedstockexchange.client.UiPanelScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 「股神」面板：把测试模式（{@code /stocktest}）那套能力全部搬到界面上。
 *
 * <p>为什么要有它：命令得背 id、还得先 {@code list} 才知道现在有哪些公司、事件长什么样。
 * 这里四个页签直接点：
 * <ul>
 *   <li><b>公司</b>：全部公司（徽标、名字、代码、行业、隐藏评级/实力），选中后可以改评级、换 CEO、
 *       按最后价退市或者破产清算；八家老公司会告诉你不能退市；</li>
 *   <li><b>事件</b>：按分类翻事件，右边看完整标题，选定目标公司（或自动挑）直接触发；</li>
 *   <li><b>新公司</b>：选行业、选（或随机）图标风格，看得到实时预览，一键上市；</li>
 *   <li><b>设置</b>：改事件刷新间隔（秒）、马上抽一轮、清空报纸、开关自定义模式、
 *       关闭测试模式、打开股神模式教程书。</li>
 * </ul>
 *
 * <p>这个界面<b>只有服务器开着测试模式时才会出现</b>（报纸右上角的「股神」按钮），
 * 而且每一个操作到服务器那边还要再查一次「是不是 OP 2 级 / 单人房主」——客户端改不了权限。
 *
 * <p>和报纸界面一样，一块 420×262 的设计尺寸由 {@link UiPanelScreen} 统一缩放居中。
 */
public class StockGodScreen extends UiPanelScreen {
    private static final int WIDTH = 420;
    private static final int HEIGHT = 262;

    private static final int TAB_COMPANY = 0;
    private static final int TAB_EVENT = 1;
    private static final int TAB_IPO = 2;
    private static final int TAB_SETTINGS = 3;

    // ---- 配色：和报纸同一套纸面红黑，打开时不显得跳 ----
    private static final int PAPER = 0xFFF7F2E4;
    private static final int PAPER_SHADE = 0xFFEDE5D2;
    private static final int INK = 0xFF23201B;
    private static final int INK_DIM = 0xFF6E6557;
    private static final int RED = 0xFFAF3024;
    private static final int RED_PALE = 0x33AF3024;
    private static final int GREEN = 0xFF1F6B33;

    private static final int COMPANY_ROWS = 10;
    private static final int COMPANY_ROW_H = 17;
    /** 公司列表起始 y（上面依次是标题分隔线 / 筛选栏 / 计数行）。 */
    private static final int COMPANY_LIST_Y = 70;
    /**
     * 事件页左栏的排版（都在 x=8~250 这一段里，绝不跨到右栏去）：
     * 44 计数行 → 54 起两行分类按钮 → 88 起事件列表（10 行 × 15 = 150，到 238 收住）。
     *
     * <p>以前分类按钮是一整排 8 个、从 x=8 一直排到 406，最后三个直接压在右栏的
     * 「事件简介 / 目标公司」上面；计数行又画在 y=30，正好被页签按钮盖住 —— 那就是
     * 「按钮挡住背后文字」的来历。现在按钮排两行、每行 4 个，各行都在自己的栏里。
     */
    private static final int EVENT_LIST_Y = 88;
    private static final int EVENT_ROWS = 10;
    private static final int EVENT_ROW_H = 15;
    /** 分类按钮：每行 4 个，宽 58、高 14，两行分别落在 y=54 / y=70。 */
    private static final int CATEGORY_COLS = 4;
    private static final int CATEGORY_W = 58;
    private static final int CATEGORY_H = 14;
    private static final int CATEGORY_GAP = 2;
    private static final int CATEGORY_Y = 54;

    private int tab = TAB_COMPANY;
    /** 当前选中的公司（公司页、事件页的目标都读它）；空串表示还没有。 */
    private String selectedCompany = "";
    /** 事件页：选中的事件 id；空串表示还没选。 */
    private String selectedEvent = "";
    /** 事件页的分类下标：0 = 全部，1..7 = MarketEvent.Category 的顺序。 */
    private int eventCategory;
    private int companyScroll;
    private int eventScroll;
    /** 新公司页选中的行业与风格下标（-2 = 随机摸奖）。 */
    private String ipoSector = "coal";
    private int ipoStyle = -2;
    /** 退市 / 破产 / 删除的「再点一次确认」：记下公司 id 和动作种类。 */
    private String confirmId = "";
    private String confirmKind = "";
    /** 上一次把哪家公司填进输入框，换公司时才覆盖玩家输入的内容。 */
    private String filledFor = "";
    /** 风格搜索框里的关键字（数字 = 第几套；文字 = 按配色/形状/徽记名字查）。 */
    private String styleQuery = "";
    /** 搜索框下面的提示：找到了 / 没找到。 */
    private String styleNote = "";
    /** 每个行业上次选中的风格：换回来的时候不用从第一套一个个点过去。 */
    private static final java.util.Map<String, Integer> LAST_STYLE = new java.util.HashMap<>();
    /** 摆控件时往搜索框里填东西，不算玩家在搜。 */
    private boolean building;
    /** 当前打开的弹出选择面板（行业 / 涨跌 / 公司 / 图标风格）；null = 没开。 */
    private PickerPopup picker;

    // ---- 固定按钮 ----
    private Button tabCompany;
    private Button tabEvent;
    private Button tabIpo;
    private Button tabSettings;
    private final List<Button> categoryButtons = new ArrayList<>();
    private final List<Button> sectorButtons = new ArrayList<>();
    private EditBox strengthBox;
    private Button applyStrengthButton;
    private EditBox ceoBox;
    private Button applyCeoButton;
    private Button delistButton;
    private Button bankruptButton;
    private Button relistButton;
    private Button deleteButton;
    private Button triggerButton;
    private Button targetAutoButton;
    private Button targetSectorButton;
    private Button targetPickButton;
    private EditBox targetSearchBox;
    private Button companySectorButton;
    private Button companyTrendButton;
    private Button companyResetButton;
    private EditBox companySearchBox;
    private EditBox styleSearchBox;
    private Button styleJumpButton;
    private Button stylePickButton;
    private Button styleRandomButton;
    private Button ipoButton;
    private EditBox intervalBox;
    private Button intervalApplyButton;
    private Button randomButton;
    private Button clearButton;
    private Button customModeButton;
    private Button testOffButton;
    private Button guideButton;
    /** 动态行按钮（公司行、事件行），每次重建都先清掉。 */
    private final List<AbstractWidget> rowWidgets = new ArrayList<>();

    private long builtRevision = Long.MIN_VALUE;
    private int builtTab = -1;
    private int builtScroll = -1;
    private int builtCategory = -1;
    private String builtEvent = "";
    private String builtCompany = "";
    private int builtIpoStyle = -2;
    private String builtIpoSector = "";
    private String builtFilter = "";

    public StockGodScreen() {
        super(Component.translatable("god.more_stock_loans.title"));
    }

    public static void open() {
        openTab(TAB_COMPANY, "");
    }

    /** 自定义模式下点了「事件」：直接跳到事件页，并把这件公司当成目标。 */
    public static void openEventsFor(String companyId) {
        openTab(TAB_EVENT, companyId == null ? "" : companyId);
    }

    private static void openTab(int tab, String companyId) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getConnection() == null) {
            return;
        }
        if (!NewsClientState.testMode()) {
            // 测试模式没开就没有面板：服务器那边也会拒绝所有操作
            return;
        }
        try {
            StockGodScreen screen = new StockGodScreen();
            screen.tab = tab;
            screen.selectedCompany = companyId;
            minecraft.setScreen(screen);
        } catch (RuntimeException exception) {
            cn.blockforge.generated.morestockloans.MoreStockLoans.LOGGER
                    .warn("[更多炒股] 打开股神面板失败", exception);
        }
    }

    @Override
    protected void init() {
        this.applyDesignSize(WIDTH, HEIGHT);
        // 摆控件的这段时间里，往输入框填初始值不算「玩家在搜」，
        // 否则 setValue 会触发 responder，在 init 中途就 rebuild 一次，控件会乱
        this.building = true;
        this.rowWidgets.clear();
        // 打开面板就默认选中第一家公司，右边的详情不用先点一下才出来
        if (this.selectedCompany == null || this.selectedCompany.isEmpty()) {
            List<NewsSnapshotPayload.CompanyView> list = this.companies();
            if (!list.isEmpty()) {
                this.selectedCompany = list.get(0).stockId();
            }
        }

        this.tabCompany = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.tab.company"),
                        button -> this.switchTab(TAB_COMPANY))
                .bounds(8, 22, 96, 16).build());
        this.tabEvent = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.tab.event"),
                        button -> this.switchTab(TAB_EVENT))
                .bounds(108, 22, 96, 16).build());
        this.tabIpo = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.tab.ipo"),
                        button -> this.switchTab(TAB_IPO))
                .bounds(208, 22, 96, 16).build());
        this.tabSettings = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.tab.settings"),
                        button -> this.switchTab(TAB_SETTINGS))
                .bounds(308, 22, 96, 16).build());

        // ---- 事件页：8 个分类小按钮，排两行四列，全部待在左栏里 ----
        this.categoryButtons.clear();
        for (int i = 0; i < 8; i++) {
            final int index = i;
            String label = i == 0
                    ? Component.translatable("god.more_stock_loans.event.cat.all").getString()
                    : Component.translatable(MarketEvent.Category.values()[i - 1].langKey()).getString();
            int col = i % CATEGORY_COLS;
            int row = i / CATEGORY_COLS;
            Button button = this.addRenderableWidget(Button.builder(Component.literal(label),
                            b -> {
                                this.eventCategory = index;
                                this.eventScroll = 0;
                                this.rebuild();
                            })
                    .bounds(8 + col * (CATEGORY_W + CATEGORY_GAP),
                            CATEGORY_Y + row * (CATEGORY_H + CATEGORY_GAP),
                            CATEGORY_W, CATEGORY_H).build());
            this.categoryButtons.add(button);
        }
        // 事件页右栏：目标公司筛选 + 翻页 + 自动 + 触发
        this.targetSectorButton = this.addRenderableWidget(Button.builder(
                        Component.literal(MarketFilter.sectorLabel()),
                        button -> {
                            this.picker = PickerPopup.sectorPicker(92, 44, 232, 200, this::drawCompanyLogo, id -> {
                                MarketFilter.setSector(id);
                                this.dropStaleTarget();
                                this.rebuild();
                            });
                        })
                .bounds(258, 168, 62, 14).build());
        this.targetSearchBox = new EditBox(this.font, 324, 168, 88, 14,
                Component.translatable("filter.more_stock_loans.search"));
        this.targetSearchBox.setMaxLength(16);
        this.targetSearchBox.setValue(MarketFilter.query());
        this.targetSearchBox.setResponder(text -> {
            if (this.building) {
                return;
            }
            String before = MarketFilter.query();
            MarketFilter.setQuery(text);
            if (!MarketFilter.query().equals(before)) {
                this.rebuild();
            }
        });
        this.addRenderableWidget(this.targetSearchBox);
        // 目标公司：点一下弹出完整候选列表（带徽标 + 名字，可滚轮），不再一页页翻
        this.targetPickButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.event.target_pick_button"),
                        button -> this.openTargetPicker())
                .bounds(258, 184, 100, 14).build());
        this.targetAutoButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.event.target_auto"),
                        button -> {
                            this.selectedCompany = "";
                            this.filledFor = "";
                            this.rebuild();
                        })
                .bounds(362, 184, 50, 14).build());
        this.triggerButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.event.trigger"),
                        button -> this.triggerEvent())
                .bounds(258, 204, 154, 18).build());

        // ---- 公司页筛选栏：行业 / 近期涨跌 / 清空 / 名字搜索（和交易终端同一套条件）----
        this.companySectorButton = this.addRenderableWidget(Button.builder(
                        Component.literal(MarketFilter.sectorLabel()),
                        button -> {
                            this.picker = PickerPopup.sectorPicker(8, 60, 232, 190, this::drawCompanyLogo, id -> {
                                MarketFilter.setSector(id);
                                this.companyScroll = 0;
                                this.rebuild();
                            });
                        })
                .bounds(8, 42, 60, 16).build());
        this.companyTrendButton = this.addRenderableWidget(Button.builder(
                        Component.literal(MarketFilter.trendLabel()),
                        button -> {
                            this.picker = PickerPopup.trendPicker(72, 60, 132, 76, id -> {
                                try {
                                    MarketFilter.setTrend(Integer.parseInt(id));
                                } catch (NumberFormatException ignored) {
                                    MarketFilter.setTrend(MarketFilter.TREND_ALL);
                                }
                                this.companyScroll = 0;
                                this.rebuild();
                            });
                        })
                .bounds(72, 42, 52, 16).build());
        this.companyResetButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("filter.more_stock_loans.reset"),
                        button -> {
                            MarketFilter.reset();
                            this.companyScroll = 0;
                            this.rebuild();
                        })
                .bounds(128, 42, 28, 16).build());
        this.companySearchBox = new EditBox(this.font, 160, 42, 84, 16,
                Component.translatable("filter.more_stock_loans.search"));
        this.companySearchBox.setMaxLength(16);
        this.companySearchBox.setValue(MarketFilter.query());
        this.companySearchBox.setResponder(text -> {
            if (this.building) {
                return;
            }
            String before = MarketFilter.query();
            MarketFilter.setQuery(text);
            if (!MarketFilter.query().equals(before)) {
                this.companyScroll = 0;
                this.rebuild();
            }
        });
        this.addRenderableWidget(this.companySearchBox);

        // ---- 公司页控件 ----
        this.strengthBox = new EditBox(this.font, 268, 146, 34, 14,
                Component.translatable("god.more_stock_loans.strength_hint"));
        this.strengthBox.setMaxLength(3);
        this.strengthBox.setFilter(text -> text.matches("\\d{0,3}"));
        this.addRenderableWidget(this.strengthBox);
        this.applyStrengthButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.apply_strength"),
                        button -> this.applyStrength())
                .bounds(304, 144, 56, 16).build());

        this.ceoBox = new EditBox(this.font, 268, 170, 74, 14,
                Component.translatable("god.more_stock_loans.ceo_hint"));
        this.ceoBox.setMaxLength(24);
        this.ceoBox.setFilter(text -> text.codePoints().noneMatch(Character::isISOControl));
        this.addRenderableWidget(this.ceoBox);
        this.applyCeoButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.apply_ceo"),
                        button -> this.applyCeo())
                .bounds(346, 168, 64, 16).build());

        this.delistButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.delist"),
                        button -> this.requestDelist(false))
                .bounds(252, 198, 78, 16).build());
        this.bankruptButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.bankrupt"),
                        button -> this.requestDelist(true))
                .bounds(332, 198, 78, 16).build());
        this.relistButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.relist"),
                        button -> this.requestRelist())
                .bounds(252, 198, 78, 16).build());
        this.deleteButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.delete"),
                        button -> this.requestDelete())
                .bounds(332, 198, 78, 16).build());

        // ---- 新公司页控件：18 个行业按 6×3 排 ----
        this.sectorButtons.clear();
        List<String> sectors = Companies.sectorIds();
        for (int i = 0; i < sectors.size(); i++) {
            final String sector = sectors.get(i);
            String label = Component.translatable("stock.more_stock_loans.sector." + sector).getString();
            Button button = this.addRenderableWidget(Button.builder(Component.literal(label),
                            b -> {
                                // 换行业：把这个行业上次选中的那套风格找回来，不用从第一套重新点
                                Integer remembered = LAST_STYLE.get(sector);
                                this.ipoSector = sector;
                                this.ipoStyle = remembered == null ? -2 : remembered;
                                this.styleNote = "";
                                if (this.styleSearchBox != null) {
                                    this.building = true;
                                    this.styleSearchBox.setValue("");
                                    this.building = false;
                                }
                                this.styleQuery = "";
                                this.rebuild();
                            })
                    .bounds(8 + (i % 6) * 67, 58 + (i / 6) * 18, 64, 16).build());
            this.sectorButtons.add(button);
        }
        // 图标风格：点一下弹出本行业全部风格（带真实预览图标 + 名字，可滚轮），不再一个个点箭头
        this.stylePickButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.ipo.pick_style"),
                        button -> this.openStylePicker())
                .bounds(112, 178, 110, 16).build());
        this.styleRandomButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.ipo.random"),
                        button -> {
                            this.ipoStyle = -2;
                            this.rebuild();
                        })
                .bounds(226, 178, 82, 16).build());
        // 风格搜索：输入数字 = 第几套；输入文字 = 按配色/形状/徽记的名字查
        this.styleSearchBox = new EditBox(this.font, 112, 158, 168, 16,
                Component.translatable("god.more_stock_loans.ipo.search_hint"));
        this.styleSearchBox.setMaxLength(24);
        this.styleSearchBox.setValue(this.styleQuery);
        this.styleSearchBox.setResponder(text -> {
            if (this.building) {
                return;
            }
            this.styleQuery = text;
            this.applyStyleQuery(text);
        });
        this.addRenderableWidget(this.styleSearchBox);
        this.styleJumpButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.ipo.search_button"),
                        button -> this.applyStyleQuery(this.styleSearchBox.getValue()))
                .bounds(284, 158, 52, 16).build());
        this.ipoButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.ipo.create"),
                        button -> this.createCompany())
                .bounds(112, 204, 296, 20).build());

        // ---- 设置页控件 ----
        this.intervalBox = new EditBox(this.font, 210, 52, 56, 16,
                Component.translatable("god.more_stock_loans.settings.interval"));
        this.intervalBox.setMaxLength(4);
        this.intervalBox.setFilter(text -> text.matches("\\d{0,4}"));
        this.addRenderableWidget(this.intervalBox);
        this.intervalApplyButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.settings.apply"),
                        button -> this.applyInterval())
                .bounds(270, 51, 52, 18).build());
        this.randomButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.settings.random"),
                        button -> PacketDistributor.sendToServer(
                                StockGodPayload.simple(StockGodPayload.ACTION_RANDOM)))
                .bounds(12, 84, 130, 18).build());
        this.clearButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.settings.clear"),
                        button -> PacketDistributor.sendToServer(
                                StockGodPayload.simple(StockGodPayload.ACTION_CLEAR_NEWS)))
                .bounds(148, 84, 120, 18).build());
        this.customModeButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.settings.custom",
                                Component.translatable("god.more_stock_loans.settings.off")),
                        button -> PacketDistributor.sendToServer(StockGodPayload.of(
                                StockGodPayload.ACTION_SET_CUSTOM_MODE, "",
                                NewsClientState.customMode() ? 0 : 1)))
                .bounds(12, 112, 170, 18).build());
        this.testOffButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.settings.test_off"),
                        button -> {
                            PacketDistributor.sendToServer(StockGodPayload.of(
                                    StockGodPayload.ACTION_SET_TEST_MODE, "", 0));
                            // 关掉测试模式就没有面板了：直接退回上一屏
                            Minecraft.getInstance().setScreen(null);
                        })
                .bounds(12, 160, 180, 18).build());
        this.guideButton = this.addRenderableWidget(Button.builder(
                        Component.translatable("god.more_stock_loans.settings.guide"),
                        button -> StockGodGuideBook.open())
                .bounds(12, 186, 180, 18).build());

        this.rebuild();
    }

    private void switchTab(int next) {
        this.tab = next;
        this.confirmId = "";
        this.confirmKind = "";
        this.setFocused(null);
        this.rebuild();
    }

    // ------------------------------------------------------------------ 数据读取

    private static NewsSnapshotPayload snapshot() {
        return NewsClientState.snapshot();
    }

    private List<NewsSnapshotPayload.CompanyView> companies() {
        NewsSnapshotPayload current = snapshot();
        return current == null ? List.of() : current.companies();
    }

    private NewsSnapshotPayload.CompanyView selectedView() {
        if (this.selectedCompany == null || this.selectedCompany.isEmpty()) {
            return null;
        }
        NewsSnapshotPayload current = snapshot();
        return current == null ? null : current.companyOf(this.selectedCompany);
    }

    /** 当前分类下的事件列表（按事件表的顺序）。 */
    private List<MarketEvent> filteredEvents() {
        List<MarketEvent> all = MarketEvents.all();
        if (this.eventCategory <= 0) {
            return all;
        }
        MarketEvent.Category category = MarketEvent.Category.values()[this.eventCategory - 1];
        List<MarketEvent> out = new ArrayList<>();
        for (MarketEvent event : all) {
            if (event.category() == category) {
                out.add(event);
            }
        }
        return out;
    }

    private static String companyName(String stockId) {
        return NewsText.company(stockId);
    }

    // ------------------------------------------------------------------ 重建控件

    /**
     * 数据和选中项变了才重建（按钮的显隐、文字、动态行都归这里）。
     * 每帧只是画字，不再反复 new 组件，点着点着按钮也不会跑位。
     */
    private void rebuild() {
        for (AbstractWidget widget : this.rowWidgets) {
            this.removeWidget(widget);
        }
        this.rowWidgets.clear();

        NewsSnapshotPayload current = snapshot();
        this.builtRevision = NewsClientState.revision();
        this.builtTab = this.tab;
        this.builtScroll = this.tab == TAB_COMPANY ? this.companyScroll : this.eventScroll;
        this.builtCategory = this.eventCategory;
        this.builtEvent = this.selectedEvent;
        this.builtIpoStyle = this.ipoStyle;
        this.builtIpoSector = this.ipoSector;
        this.builtFilter = MarketFilter.sector() + "|" + MarketFilter.trend() + "|" + MarketFilter.query();

        boolean company = this.tab == TAB_COMPANY;
        boolean event = this.tab == TAB_EVENT;
        boolean ipo = this.tab == TAB_IPO;
        boolean settings = this.tab == TAB_SETTINGS;

        // 「选中的公司」在公司页和事件页是两种东西：
        //   公司页 = 右边详情看哪一家（没选就落到筛选后列表的第一家，总不能空白）；
        //   事件页 = 这次事件要套在哪一家上，空串就是「自动挑一家」。
        // 以前不管在哪一页、有没有筛选，这里一律把它顶成全部公司的第一家（就是铁山煤矿），
        // 于是「自动挑一家」点了立刻又变回煤矿，筛选换成房地产也没用 —— 现在分开处理。
        List<NewsSnapshotPayload.CompanyView> everyCompany =
                current == null ? List.of() : current.companies();
        if (company) {
            List<NewsSnapshotPayload.CompanyView> visible = this.filteredCompanies(current);
            boolean stillVisible = false;
            if (this.selectedCompany != null && !this.selectedCompany.isEmpty()) {
                for (NewsSnapshotPayload.CompanyView view : visible) {
                    if (this.selectedCompany.equals(view.stockId())) {
                        stillVisible = true;
                        break;
                    }
                }
            }
            if (!stillVisible) {
                if (!visible.isEmpty()) {
                    this.selectedCompany = visible.get(0).stockId();
                    this.filledFor = "";
                } else if (this.selectedCompany == null || this.selectedCompany.isEmpty()
                        || (current != null && current.companyOf(this.selectedCompany) == null)) {
                    // 一家都筛不出来（或者原来那家被删了）：列表空着没关系，详情仍尽量有内容
                    this.selectedCompany = everyCompany.isEmpty() ? "" : everyCompany.get(0).stockId();
                    this.filledFor = "";
                }
            }
        }
        // 选中的那家已经不在报纸快照里了（被退市删除）：不管在哪一页都退回「没选」
        if (current != null && this.selectedCompany != null && !this.selectedCompany.isEmpty()
                && current.companyOf(this.selectedCompany) == null) {
            this.selectedCompany = "";
            this.filledFor = "";
            this.confirmId = "";
            this.confirmKind = "";
        }
        if (event) {
            // 换了事件 / 换了行业筛选之后，原来挑的那家可能已经不适用了
            this.dropStaleTarget();
        }
        this.builtCompany = this.selectedCompany;

        this.tabCompany.active = !company;
        this.tabEvent.active = !event;
        this.tabIpo.active = !ipo;
        this.tabSettings.active = !settings;

        for (Button button : this.categoryButtons) {
            show(button, event);
        }
        show(this.triggerButton, event);
        show(this.targetPickButton, event);
        show(this.targetAutoButton, event);
        show(this.targetSectorButton, event);
        show(this.targetSearchBox, event);
        show(this.companySectorButton, company);
        show(this.companyTrendButton, company);
        show(this.companyResetButton, company);
        show(this.companySearchBox, company);
        show(this.styleSearchBox, ipo);
        show(this.styleJumpButton, ipo);
        if (event) {
            if (this.targetSectorButton != null) {
                this.targetSectorButton.setMessage(Component.literal(MarketFilter.sectorLabel()));
            }
            this.building = true;
            if (this.targetSearchBox != null && !this.targetSearchBox.getValue().equals(MarketFilter.query())) {
                this.targetSearchBox.setValue(MarketFilter.query());
            }
            this.building = false;
        }
        if (company) {
            if (this.companySectorButton != null) {
                this.companySectorButton.setMessage(Component.literal(MarketFilter.sectorLabel()));
            }
            if (this.companyTrendButton != null) {
                this.companyTrendButton.setMessage(Component.literal(MarketFilter.trendLabel()));
            }
            this.building = true;
            if (this.companySearchBox != null
                    && !this.companySearchBox.getValue().equals(MarketFilter.query())) {
                this.companySearchBox.setValue(MarketFilter.query());
            }
            this.building = false;
        }

        boolean hasCompany = this.selectedView() != null;
        show(this.strengthBox, company && hasCompany);
        show(this.applyStrengthButton, company && hasCompany);
        show(this.ceoBox, company && hasCompany);
        show(this.applyCeoButton, company && hasCompany);
        // 八家老公司不能退市：按钮直接置灰，省得点了才被告知
        boolean canDelist = company && hasCompany
                && !Companies.flagship(this.selectedCompany)
                && this.selectedView().listed();
        show(this.delistButton, canDelist);
        show(this.bankruptButton, canDelist);
        // 退市公司：可以重新上市，或者彻底删除把名额和位置空出来（八家老公司不参与）
        boolean canManageDelisted = company && hasCompany
                && !Companies.flagship(this.selectedCompany)
                && !this.selectedView().listed();
        show(this.relistButton, canManageDelisted);
        show(this.deleteButton, canManageDelisted);
        if (this.delistButton != null) {
            boolean sameCompany = this.selectedCompany.equals(this.confirmId);
            this.delistButton.setMessage(Component.translatable(
                    canDelist && sameCompany && "delist".equals(this.confirmKind)
                            ? "god.more_stock_loans.delist_confirm" : "god.more_stock_loans.delist"));
            this.bankruptButton.setMessage(Component.translatable(
                    canDelist && sameCompany && "bankrupt".equals(this.confirmKind)
                            ? "god.more_stock_loans.bankrupt_confirm" : "god.more_stock_loans.bankrupt"));
            if (this.relistButton != null) {
                this.relistButton.setMessage(Component.translatable("god.more_stock_loans.relist"));
            }
            if (this.deleteButton != null) {
                this.deleteButton.setMessage(Component.translatable(
                        canManageDelisted && sameCompany && "delete".equals(this.confirmKind)
                                ? "god.more_stock_loans.delete_confirm" : "god.more_stock_loans.delete"));
            }
        }

        for (Button button : this.sectorButtons) {
            show(button, ipo);
        }
        show(this.stylePickButton, ipo);
        show(this.styleRandomButton, ipo);
        show(this.ipoButton, ipo);
        if (this.ipoButton != null) {
            boolean full = current != null && current.listedCompanies().size() >= NewsData.MAX_COMPANIES;
            this.ipoButton.active = ipo && !full;
        }

        show(this.intervalBox, settings);
        show(this.intervalApplyButton, settings);
        show(this.randomButton, settings);
        show(this.clearButton, settings);
        show(this.customModeButton, settings);
        show(this.testOffButton, settings);
        show(this.guideButton, settings);
        if (settings && this.intervalBox != null) {
            // 输入框跟着服务器快照走：刚打开时填一次；之后每次服务器推来新快照也同步一次，
            // 但两次快照之间不抢玩家正在打的字
            if (!this.intervalFilled || this.intervalFilledRevision != NewsClientState.revision()) {
                this.intervalBox.setValue(Integer.toString(
                        current == null ? 75 : current.eventIntervalSeconds()));
                this.intervalFilled = true;
            }
            this.intervalFilledRevision = NewsClientState.revision();
        } else {
            this.intervalFilled = false;
        }
        if (event) {
            boolean autoTarget = this.selectedTarget() == null;
            if (this.targetAutoButton != null) {
                this.targetAutoButton.setMessage(Component.translatable(
                        autoTarget
                                ? "god.more_stock_loans.event.target_auto_on"
                                : "god.more_stock_loans.event.target_auto"));
            }
            if (this.targetPickButton != null) {
                int count = this.targetCandidates().size();
                String chosen = autoTarget
                        ? Component.translatable("god.more_stock_loans.event.target_pick_button").getString()
                        : companyName(this.selectedCompany);
                this.targetPickButton.setMessage(Component.literal(
                        this.font.plainSubstrByWidth(chosen + " (" + count + ")", 94)));
            }
        }
        if (ipo && this.stylePickButton != null) {
            this.stylePickButton.setMessage(Component.literal(
                    Component.translatable("god.more_stock_loans.ipo.pick_style").getString()
                            + " (" + Math.max(1, LogoStyle.schemeCount(this.ipoSector)) + ")"));
        }

        // 选了另一家公司：把它的实力和 CEO 填进输入框（玩家自己打的字不覆盖）
        if (hasCompany) {
            NewsSnapshotPayload.CompanyView view = this.selectedView();
            if (!this.selectedCompany.equals(this.filledFor)) {
                this.filledFor = this.selectedCompany;
                int strength = view.strength() < 0 ? 10 : view.strength();
                if (this.strengthBox != null) {
                    this.strengthBox.setValue(Integer.toString(strength));
                }
                if (this.ceoBox != null) {
                    this.ceoBox.setValue(view.ceo() == null ? "" : view.ceo());
                }
            }
        }

        // 分类按钮里选中的那个标出来
        for (int i = 0; i < this.categoryButtons.size(); i++) {
            Button button = this.categoryButtons.get(i);
            Component base = Component.literal(i == 0
                    ? Component.translatable("god.more_stock_loans.event.cat.all").getString()
                    : Component.translatable(MarketEvent.Category.values()[i - 1].langKey()).getString());
            button.setMessage(i == this.eventCategory
                    ? base.copy().withStyle(ChatFormatting.DARK_RED) : base);
        }

        if (company) {
            buildCompanyRows(current);
        } else if (event) {
            buildEventRows(current);
        }
        this.building = false;
    }

    private boolean intervalFilled;
    private long intervalFilledRevision = Long.MIN_VALUE;

    /** 界面每帧检查一次：数据/选中变了就重建一次。 */
    private void syncIfDirty() {
        int scroll = this.tab == TAB_COMPANY ? this.companyScroll : this.eventScroll;
        if (NewsClientState.revision() != this.builtRevision
                || this.tab != this.builtTab
                || scroll != this.builtScroll
                || this.eventCategory != this.builtCategory
                || !this.selectedEvent.equals(this.builtEvent)
                || !this.selectedCompany.equals(this.builtCompany)
                || this.ipoStyle != this.builtIpoStyle
                || !this.ipoSector.equals(this.builtIpoSector)
                || !this.builtFilter.equals(MarketFilter.sector() + "|" + MarketFilter.trend()
                + "|" + MarketFilter.query())) {
            this.rebuild();
        }
    }

    /** 公司页当前看到的公司：按行业 / 近期涨跌 / 名字筛选过（条件为空时就是全部）。 */
    private List<NewsSnapshotPayload.CompanyView> filteredCompanies(NewsSnapshotPayload current) {
        List<NewsSnapshotPayload.CompanyView> all = current == null ? List.of() : current.companies();
        if (MarketFilter.isDefault()) {
            return all;
        }
        List<NewsSnapshotPayload.CompanyView> out = new ArrayList<>(all.size());
        for (NewsSnapshotPayload.CompanyView view : all) {
            if (view == null) {
                continue;
            }
            if (MarketFilter.matches(companyName(view.stockId()), view.symbol(), view.sectorId(),
                    RecentTrend.recent(view.stockId()))) {
                out.add(view);
            }
        }
        return out;
    }

    private void buildCompanyRows(NewsSnapshotPayload current) {
        List<NewsSnapshotPayload.CompanyView> list = this.filteredCompanies(current);
        if (list.isEmpty()) {
            return;
        }
        int maxScroll = Math.max(0, list.size() - COMPANY_ROWS);
        this.companyScroll = Math.max(0, Math.min(this.companyScroll, maxScroll));
        int start = this.companyScroll;
        for (int row = 0; row < COMPANY_ROWS; row++) {
            int index = start + row;
            if (index >= list.size()) {
                break;
            }
            NewsSnapshotPayload.CompanyView view = list.get(index);
            String name = companyName(view.stockId());
            String tier = view.strength() < 0 ? "" : " \u00B7 "
                    + Component.translatable(tierKey(tierOf(view))).getString() + " " + view.strength();
            final String stockId = view.stockId();
            String vacantMark = view.listed() && (view.ceo() == null || view.ceo().isBlank())
                    ? " \u00B7 CEO" + Component.translatable("news.more_stock_loans.ceo_vacant_short").getString()
                    : "";
            String text = (stockId.equals(this.selectedCompany) ? "\u25B6 " : "") + name
                    + "  " + view.symbol()
                    + " \u00B7 " + NewsText.sector(stockId)
                    + (view.listed() ? vacantMark : " \u00B7 " + Component.translatable(
                    "god.more_stock_loans.unlisted").getString())
                    + tier;
            String clipped = this.font.plainSubstrByWidth(text, 232);
            Button button = Button.builder(Component.literal(clipped), b -> {
                        this.selectedCompany = stockId;
                        this.confirmId = "";
                        this.confirmKind = "";
                        this.filledFor = "";
                        this.rebuild();
                    })
                    .bounds(8, COMPANY_LIST_Y + row * COMPANY_ROW_H, 236, COMPANY_ROW_H - 2).build();
            if (stockId.equals(this.selectedCompany)) {
                button.setMessage(Component.literal(clipped).withStyle(ChatFormatting.YELLOW));
            }
            this.rowWidgets.add(button);
            this.addRenderableWidget(button);
        }
    }

    private void buildEventRows(NewsSnapshotPayload current) {
        List<MarketEvent> events = this.filteredEvents();
        if (events.isEmpty()) {
            return;
        }
        int maxScroll = Math.max(0, events.size() - EVENT_ROWS);
        this.eventScroll = Math.max(0, Math.min(this.eventScroll, maxScroll));
        int start = this.eventScroll;
        for (int row = 0; row < EVENT_ROWS; row++) {
            int index = start + row;
            if (index >= events.size()) {
                break;
            }
            MarketEvent event = events.get(index);
            String headline = NewsText.headline(event.id());
            String text = (event.id().equals(this.selectedEvent) ? "\u25B6 " : "") + event.id() + "  "
                    + this.font.plainSubstrByWidth(headline, 180);
            final String eventId = event.id();
            Button button = Button.builder(Component.literal(text), b -> {
                        this.selectedEvent = eventId;
                        // 换了事件：目标候选列表从头看，之前选的公司如果不适用就退回「自动」
                                this.dropStaleTarget();
                        this.rebuild();
                    })
                    .bounds(8, EVENT_LIST_Y + row * EVENT_ROW_H, 242, EVENT_ROW_H - 1).build();
            if (eventId.equals(this.selectedEvent)) {
                button.setMessage(Component.literal(text).withStyle(ChatFormatting.YELLOW));
            }
            this.rowWidgets.add(button);
            this.addRenderableWidget(button);
        }
    }

    /** 选中的目标公司不在当前候选里（换了事件 / 换了行业 / 换了涨跌筛选）→ 退回「自动挑一家」。 */
    private void dropStaleTarget() {
        if (this.selectedCompany == null || this.selectedCompany.isEmpty()) {
            return;
        }
        MarketEvent event = MarketEvents.byId(this.selectedEvent);
        if (event != null && event.marketWide()) {
            return;
        }
        for (NewsSnapshotPayload.CompanyView view : this.targetCandidates()) {
            if (this.selectedCompany.equals(view.stockId())) {
                return;
            }
        }
        this.selectedCompany = "";
        this.filledFor = "";
    }

    /**
     * 事件页「当前真正会用到的目标」：选中的那家必须还在候选里，否则当作「自动挑一家」。
     * 界面上画卡片、按钮文字、发出去的包里都用它，三处永远不会对不上。
     */
    private NewsSnapshotPayload.CompanyView selectedTarget() {
        if (this.selectedCompany == null || this.selectedCompany.isEmpty()) {
            return null;
        }
        NewsSnapshotPayload snap = snapshot();
        if (snap == null) {
            return null;
        }
        for (NewsSnapshotPayload.CompanyView view : this.targetCandidates()) {
            if (this.selectedCompany.equals(view.stockId())) {
                return view;
            }
        }
        return null;
    }

    /** 风格搜索：输入数字 = 第几套；输入文字 = 按配色 / 形状 / 徽记的名字查。 */
    private void applyStyleQuery(String raw) {
        String query = raw == null ? "" : raw.strip();
        this.styleNote = "";
        if (query.isEmpty()) {
            return;
        }
        int count = Math.max(1, LogoStyle.schemeCount(this.ipoSector));
        boolean digits = true;
        for (int i = 0; i < query.length(); i++) {
            if (!Character.isDigit(query.charAt(i))) {
                digits = false;
                break;
            }
        }
        if (digits) {
            try {
                int number = Integer.parseInt(query);
                if (number >= 1 && number <= count) {
                    this.ipoStyle = number - 1;
                    LAST_STYLE.put(this.ipoSector, this.ipoStyle);
                    this.styleNote = Component.translatable("god.more_stock_loans.ipo.search_number",
                            number, count).getString();
                } else {
                    this.styleNote = Component.translatable("god.more_stock_loans.ipo.search_out",
                            count).getString();
                }
            } catch (NumberFormatException exception) {
                this.styleNote = Component.translatable("god.more_stock_loans.ipo.search_out", count).getString();
            }
            this.rebuild();
            return;
        }
        String needle = query.toLowerCase(Locale.ROOT);
        for (int i = 0; i < count; i++) {
            LogoStyle.Scheme scheme = LogoStyle.scheme(this.ipoSector, i);
            String palette = Component.translatable(scheme.paletteKey()).getString();
            String shape = Component.translatable(scheme.shape().langKey()).getString();
            String emblem = Component.translatable(scheme.emblem().langKey()).getString();
            String haystack = (palette + " " + shape + " " + emblem).toLowerCase(Locale.ROOT);
            if (haystack.contains(needle)) {
                this.ipoStyle = i;
                LAST_STYLE.put(this.ipoSector, this.ipoStyle);
                this.styleNote = Component.translatable("god.more_stock_loans.ipo.search_found",
                        i + 1, count).getString();
                this.rebuild();
                return;
            }
        }
        this.styleNote = Component.translatable("god.more_stock_loans.ipo.search_none", query).getString();
        this.rebuild();
    }

    /** 画公司图标：八家老公司用专门画的物品图标，新公司用代码现画的徽标（和报纸里同一套）。 */
    private void drawCompanyLogo(GuiGraphics graphics, String stockId, String symbol, String sectorId,
                                 int styleIndex, int x, int y, int size) {
        try {
            var stack = CompanyIcons.of(stockId);
            if (!stack.isEmpty()) {
                if (size == 16) {
                    graphics.renderItem(stack, x, y);
                } else {
                    graphics.pose().pushPose();
                    try {
                        float scale = size / 16.0F;
                        graphics.pose().translate(x, y, 0.0F);
                        graphics.pose().scale(scale, scale, 1.0F);
                        graphics.renderItem(stack, 0, 0);
                    } finally {
                        graphics.pose().popPose();
                    }
                }
                return;
            }
        } catch (RuntimeException ignored) {
            // 物品图标取不到就走现画的徽标，别让一行图标把整个面板带崩
        }
        DynamicLogoRenderer.draw(graphics, symbol, sectorId, styleIndex, x, y, size);
    }

    private static CompanyTier tierOf(NewsSnapshotPayload.CompanyView view) {
        int strength = Math.max(0, view.strength());
        return Companies.flagship(view.stockId())
                ? CompanyTier.forFlagship(strength) : CompanyTier.of(strength);
    }

    private static String tierKey(CompanyTier tier) {
        return "tier.more_stock_loans." + tier.name().toLowerCase(Locale.ROOT);
    }

    // ------------------------------------------------------------------ 操作

    private void applyStrength() {
        if (this.selectedCompany.isEmpty()) {
            return;
        }
        int value;
        try {
            value = Integer.parseInt(this.strengthBox.getValue().trim());
        } catch (NumberFormatException exception) {
            return;
        }
        PacketDistributor.sendToServer(StockGodPayload.of(
                StockGodPayload.ACTION_SET_STRENGTH, this.selectedCompany, value));
    }

    private void applyCeo() {
        if (this.selectedCompany.isEmpty()) {
            return;
        }
        PacketDistributor.sendToServer(StockGodPayload.ceo(
                this.selectedCompany, this.ceoBox.getValue().trim()));
    }

    /** 退市 / 破产都要点两次：第一次只是记下「要动的是哪家、哪种」，再点一次才发出去。 */
    private void requestDelist(boolean bankrupt) {
        if (this.selectedCompany.isEmpty()) {
            return;
        }
        String kind = bankrupt ? "bankrupt" : "delist";
        if (this.selectedCompany.equals(this.confirmId) && kind.equals(this.confirmKind)) {
            PacketDistributor.sendToServer(StockGodPayload.of(
                    bankrupt ? StockGodPayload.ACTION_BANKRUPT : StockGodPayload.ACTION_DELIST,
                    this.selectedCompany));
            this.confirmId = "";
            this.confirmKind = "";
        } else {
            this.confirmId = this.selectedCompany;
            this.confirmKind = kind;
        }
        this.rebuild();
    }

    private void requestRelist() {
        if (this.selectedCompany.isEmpty()) {
            return;
        }
        PacketDistributor.sendToServer(StockGodPayload.of(
                StockGodPayload.ACTION_RELIST, this.selectedCompany));
        this.confirmId = "";
        this.confirmKind = "";
        this.rebuild();
    }

    /** 彻底删除也要点两次，防止手滑删掉想留着重新上市的公司。 */
    private void requestDelete() {
        if (this.selectedCompany.isEmpty()) {
            return;
        }
        if (this.selectedCompany.equals(this.confirmId) && "delete".equals(this.confirmKind)) {
            PacketDistributor.sendToServer(StockGodPayload.of(
                    StockGodPayload.ACTION_DELETE_COMPANY, this.selectedCompany));
            this.confirmId = "";
            this.confirmKind = "";
        } else {
            this.confirmId = this.selectedCompany;
            this.confirmKind = "delete";
        }
        this.rebuild();
    }

    /** 事件目标候选：按当前事件筛掉不可能生效的公司（比如退市公司只适合重新上市事件）。 */
    private List<NewsSnapshotPayload.CompanyView> targetCandidates() {
        List<NewsSnapshotPayload.CompanyView> all = this.companies();
        MarketEvent event = MarketEvents.byId(this.selectedEvent);
        if (event == null) {
            List<NewsSnapshotPayload.CompanyView> listed = new ArrayList<>();
            for (NewsSnapshotPayload.CompanyView view : all) {
                if (!view.listed()) {
                    continue;
                }
                // 还没选事件时同样认行业 / 涨跌 / 名字筛选，不然筛了房地产还列着煤矿
                if (!MarketFilter.isDefault() && !MarketFilter.matches(companyName(view.stockId()),
                        view.symbol(), view.sectorId(), RecentTrend.recent(view.stockId()))) {
                    continue;
                }
                listed.add(view);
            }
            return listed;
        }
        // 全市场事件一次动所有公司，不需要挑目标
        if (event.marketWide()) {
            return List.of();
        }
        List<NewsSnapshotPayload.CompanyView> out = new ArrayList<>();
        for (NewsSnapshotPayload.CompanyView view : all) {
            boolean ok = switch (event.special()) {
                case RELIST -> !view.listed() && !Companies.flagship(view.stockId());
                case VACANCY -> view.listed() && (view.ceo() == null || view.ceo().isBlank());
                case RETURN_CEO -> view.listed() && view.ceo() != null && !view.ceo().isBlank()
                        && view.prevCeo() != null && !view.prevCeo().isBlank()
                        && !view.prevCeo().equals(view.ceo());
                case BUYOUT, DELIST_RISK -> view.listed() && !Companies.flagship(view.stockId());
                case POACH, SPINOFF -> view.listed() && view.ceo() != null && !view.ceo().isBlank();
                case POACH_FORMER -> view.listed() && view.prevCeo() != null && !view.prevCeo().isBlank()
                        && !view.prevCeo().equals(view.ceo());
                default -> view.listed();
            };
            // 板块事件只能落在那个行业的公司上
            if (ok && event.sectorBound() && !event.sector().equals(view.sectorId())) {
                ok = false;
            }
            // 筛选条件（行业 / 近期涨跌 / 名字）同样作用在候选列表上
            if (ok && !MarketFilter.isDefault()
                    && !MarketFilter.matches(companyName(view.stockId()), view.symbol(), view.sectorId(),
                    RecentTrend.recent(view.stockId()))) {
                ok = false;
            }
            if (ok) {
                out.add(view);
            }
        }
        return out;
    }

    private void triggerEvent() {
        if (this.selectedEvent.isEmpty()) {
            return;
        }
        // 只发送「还在候选里」的那家；候选里已经没有它就发空串，让服务器自己挑一家
        NewsSnapshotPayload.CompanyView target = this.selectedTarget();
        PacketDistributor.sendToServer(StockGodPayload.event(
                this.selectedEvent, target == null ? "" : target.stockId()));
    }

    /** 弹出「目标公司」完整列表：带徽标 + 名字，可滚轮，点一下选中。 */
    private void openTargetPicker() {
        MarketEvent event = MarketEvents.byId(this.selectedEvent);
        if (event != null && event.marketWide()) {
            return;
        }
        this.picker = PickerPopup.companyPicker(
                Component.translatable("picker.more_stock_loans.company").getString(),
                this.targetCandidates(), this.selectedCompany, 196, 46, 216, 200,
                this::drawCompanyLogo, id -> {
                    this.selectedCompany = id;
                    this.filledFor = "";
                    this.rebuild();
                });
    }

    /** 弹出「图标风格」完整列表：本行业全部风格带真实预览，可滚轮，点一下选中。 */
    private void openStylePicker() {
        int count = Math.max(1, LogoStyle.schemeCount(this.ipoSector));
        int selected = this.ipoStyle < 0 ? -1 : Math.floorMod(this.ipoStyle, count);
        this.picker = PickerPopup.stylePicker(this.ipoSector, selected, 66, 54, 302, 192, id -> {
            try {
                this.ipoStyle = Integer.parseInt(id);
            } catch (NumberFormatException ignored) {
                this.ipoStyle = -2;
            }
            if (this.ipoStyle >= 0) {
                LAST_STYLE.put(this.ipoSector, this.ipoStyle);
            }
            this.styleNote = "";
            this.rebuild();
        });
    }

    private void createCompany() {
        if (this.ipoStyle >= 0) {
            LAST_STYLE.put(this.ipoSector, this.ipoStyle);
        }
        PacketDistributor.sendToServer(StockGodPayload.of(StockGodPayload.ACTION_IPO,
                this.ipoSector, this.ipoStyle < 0 ? -1 : this.ipoStyle));
    }

    private void applyInterval() {
        int seconds;
        try {
            seconds = Integer.parseInt(this.intervalBox.getValue().trim());
        } catch (NumberFormatException exception) {
            return;
        }
        PacketDistributor.sendToServer(StockGodPayload.of(
                StockGodPayload.ACTION_SET_INTERVAL, "", seconds));
        this.rebuild();
    }

    // ------------------------------------------------------------------ 渲染

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.syncIfDirty();
        int panelMouseX = this.panelMouseX(mouseX);
        int panelMouseY = this.panelMouseY(mouseY);
        NewsSnapshotPayload current = snapshot();

        graphics.fill(0, 0, this.width, this.height, 0x99000000);
        this.pushPanel(graphics);
        try {
            graphics.fill(0, 0, WIDTH, HEIGHT, PAPER);
            graphics.renderOutline(0, 0, WIDTH, HEIGHT, INK);
            graphics.fill(0, 0, WIDTH, 3, RED);
            graphics.drawString(this.font, Component.translatable("god.more_stock_loans.title").getString(),
                    8, 8, RED, false);
            String status = current == null ? ""
                    : Component.translatable("god.more_stock_loans.settings.status",
                    current.issue(), current.items().size(), current.companies().size()).getString();
            graphics.drawString(this.font, status, WIDTH - 10 - this.font.width(status), 8, INK_DIM, false);
            graphics.fill(8, 40, WIDTH - 8, 41, 0x66AF3024);

            switch (this.tab) {
                case TAB_COMPANY -> this.renderCompanyTab(graphics, current);
                case TAB_EVENT -> this.renderEventTab(graphics);
                case TAB_IPO -> this.renderIpoTab(graphics, current);
                default -> this.renderSettingsTab(graphics, current);
            }
            String footer = Component.translatable("god.more_stock_loans.footer").getString();
            this.drawClipped(graphics, footer, 8, HEIGHT - 10, INK_DIM, WIDTH - 16);
            // 先把上面这些底色和文字落到画面上，再画按钮和输入框：
            // 原版的矩形底色、文字、按钮贴图分在不同批次里提交，不先落地的话，
            // 后画的按钮盖不住先画的字，字会从按钮上/按钮缝里透出来。
            graphics.flush();
            this.renderWidgets(graphics, panelMouseX, panelMouseY, partialTick);
            graphics.flush();
            if (this.picker != null) {
                if (this.picker.isClosed()) {
                    this.picker = null;
                } else {
                    this.picker.render(graphics, this.font, panelMouseX, panelMouseY);
                }
            }
        } finally {
            this.popPanel(graphics);
        }
    }

    private void renderCompanyTab(GuiGraphics graphics, NewsSnapshotPayload current) {
        List<NewsSnapshotPayload.CompanyView> all = current == null ? List.of() : current.companies();
        List<NewsSnapshotPayload.CompanyView> list = this.filteredCompanies(current);
        String header = MarketFilter.isDefault()
                ? Component.translatable("god.more_stock_loans.company_header", all.size()).getString()
                : Component.translatable("god.more_stock_loans.company_header_filtered",
                list.size(), all.size()).getString();
        graphics.drawString(this.font, header, 8, 60, INK_DIM, false);
        if (all.isEmpty()) {
            this.drawClipped(graphics, Component.translatable("god.more_stock_loans.no_company").getString(),
                    8, COMPANY_LIST_Y + 4, INK_DIM, WIDTH - 16);
            return;
        }
        if (list.isEmpty()) {
            this.drawClipped(graphics, Component.translatable("filter.more_stock_loans.no_match").getString(),
                    8, COMPANY_LIST_Y + 4, INK_DIM, 240);
            return;
        }
        int maxScroll = Math.max(0, list.size() - COMPANY_ROWS);
        if (maxScroll > 0) {
            String page = (this.companyScroll + 1) + "-"
                    + Math.min(list.size(), this.companyScroll + COMPANY_ROWS) + " / " + list.size();
            graphics.drawString(this.font, page, 250 - this.font.width(page), 60, INK_DIM, false);
        }
        NewsSnapshotPayload.CompanyView view = this.selectedView();
        if (view == null) {
            return;
        }
        // 右侧详情
        int x = 252;
        int w = WIDTH - 8 - x;
        graphics.fill(x, 42, x + w, 43, 0x66AF3024);
        this.drawCompanyLogo(graphics, view.stockId(), view.symbol(), view.sectorId(),
                view.logoStyle(), x + 2, 48, 32);
        this.drawClipped(graphics, companyName(view.stockId()), x + 38, 50, INK, w - 40);
        this.drawClipped(graphics, view.symbol() + " \u00B7 " + NewsText.sector(view.stockId()),
                x + 38, 60, INK_DIM, w - 40);
        String listed = Component.translatable(view.listed()
                ? "god.more_stock_loans.listed" : "god.more_stock_loans.unlisted").getString();
        this.drawClipped(graphics, Component.translatable(
                        "god.more_stock_loans.company.detail_listed", listed).getString(),
                x + 38, 70, view.listed() ? GREEN : RED, w - 40);

        CompanyTier tier = tierOf(view);
        String tierText = Component.translatable("god.more_stock_loans.company.detail_tier",
                Component.translatable(tierKey(tier)), view.strength() < 0 ? "-" : view.strength()).getString();
        graphics.drawString(this.font, tierText, x, 90, RED, false);
        this.drawClipped(graphics, Component.translatable("god.more_stock_loans.company.detail_ceo",
                        NewsText.ceo(view)).getString(),
                x, 104, view.ceo().isEmpty() ? RED : INK, w);
        this.drawClipped(graphics, Component.translatable("god.more_stock_loans.company.detail_team",
                        view.team().isEmpty() ? "-" : view.team()).getString(),
                x, 116, INK_DIM, w);
        String hintKey = Companies.flagship(view.stockId())
                ? "god.more_stock_loans.flagship_hint"
                : view.listed() ? "god.more_stock_loans.delist_hint" : "god.more_stock_loans.delisted_hint";
        int hintY = 216;
        for (String line : wrap(this.font, Component.translatable(hintKey).getString(), w, 3)) {
            graphics.drawString(this.font, line, x, hintY, INK_DIM, false);
            hintY += 10;
        }
    }

    private void renderEventTab(GuiGraphics graphics) {
        List<MarketEvent> events = this.filteredEvents();
        // 计数行放在 y=44（页签下面、分类按钮上面那一条），以前画在 y=30，
        // 正好被「公司 / 事件 / 新公司 / 设置」这四个页签按钮压住，字从按钮缝里漏出来
        String count = Component.translatable("god.more_stock_loans.event.count",
                events.size(), MarketEvents.all().size()).getString();
        graphics.drawString(this.font, count, 8, 44, INK_DIM, false);
        if (events.isEmpty()) {
            this.drawClipped(graphics, Component.translatable("god.more_stock_loans.event.empty").getString(),
                    8, EVENT_LIST_Y + 4, INK_DIM, 240);
            return;
        }
        int maxScroll = Math.max(0, events.size() - EVENT_ROWS);
        if (maxScroll > 0) {
            String page = (this.eventScroll + 1) + "-"
                    + Math.min(events.size(), this.eventScroll + EVENT_ROWS) + " / " + events.size();
            graphics.drawString(this.font, page, 246 - this.font.width(page), 44, INK_DIM, false);
        }
        MarketEvent event = MarketEvents.byId(this.selectedEvent);
        int x = 258;
        int w = WIDTH - 8 - x;
        graphics.fill(x, 42, x + w, 43, 0x66AF3024);
        if (event == null) {
            this.drawClipped(graphics, Component.translatable("god.more_stock_loans.event.pick").getString(),
                    x, 56, INK_DIM, w);
            return;
        }
        String meta = event.id() + "  \u00B7  "
                + Component.translatable(event.category().langKey()).getString() + " \u00B7 "
                + Component.translatable(event.genre().langKey()).getString() + " \u00B7 "
                + Component.translatable(event.direction() == MarketEvent.Direction.BULL
                ? "god.more_stock_loans.direction.bull" : "god.more_stock_loans.direction.bear").getString();
        this.drawClipped(graphics, meta, x, 48, INK_DIM, w);
        int y = 60;
        for (String line : wrap(this.font, NewsText.headline(event.id()), w, 2)) {
            graphics.drawString(this.font, line, x, y, INK, false);
            y += 10;
        }
        String hintKey = null;
        if (event.marketWide()) {
            hintKey = "god.more_stock_loans.event.hint.market";
        } else if (event.sectorBound()) {
            hintKey = "god.more_stock_loans.event.hint.sector";
        } else if (event.special() != MarketEvent.Special.NONE) {
            hintKey = switch (event.special()) {
                case RETURN_CEO -> "god.more_stock_loans.event.hint.return";
                case VACANCY -> "god.more_stock_loans.event.hint.vacancy";
                case RELIST -> "god.more_stock_loans.event.hint.relist";
                case POACH_FORMER -> "god.more_stock_loans.event.hint.former_poach";
                default -> "god.more_stock_loans.event.hint.special";
            };
        }
        int hintY = 82;
        if (hintKey != null) {
            for (String line : wrap(this.font, Component.translatable(hintKey).getString(), w, 2)) {
                graphics.drawString(this.font, line, x, hintY, RED, false);
                hintY += 10;
            }
        }

        // 目标公司：当前选中的画成一张卡片（图标 + 名字 + 代码），点上面「选择公司」弹完整列表
        List<NewsSnapshotPayload.CompanyView> candidates = this.targetCandidates();
        if (!event.marketWide()) {
            String label = candidates.isEmpty()
                    ? Component.translatable("god.more_stock_loans.event.target_none").getString()
                    : Component.translatable("god.more_stock_loans.event.target_pick",
                    candidates.size()).getString();
            this.drawClipped(graphics, label, x, 112, INK_DIM, w);
            // 只认「还在当前候选里」的那一家：换了行业 / 换了事件之后，卡片不会还挂着一家煤矿
            NewsSnapshotPayload.CompanyView selected = this.selectedTarget();
            graphics.fill(x, 124, x + w, 160, PAPER_SHADE);
            graphics.renderOutline(x, 124, w, 36, 0x66AF3024);
            if (selected != null) {
                this.drawCompanyLogo(graphics, selected.stockId(), selected.symbol(),
                        selected.sectorId(), selected.logoStyle(), x + 4, 131, 22);
                this.drawClipped(graphics, companyName(selected.stockId()), x + 30, 130, INK, w - 34);
                this.drawClipped(graphics, selected.symbol() + " \u00B7 "
                        + NewsText.sector(selected.stockId()), x + 30, 141, INK_DIM, w - 34);
            } else {
                this.drawClipped(graphics, Component.translatable(
                        "god.more_stock_loans.event.target_auto").getString(), x + 6, 138, INK_DIM, w - 12);
            }
            String current = selected == null
                    ? Component.translatable("god.more_stock_loans.event.target_auto").getString()
                    : companyName(selected.stockId());
            this.drawClipped(graphics, Component.translatable(
                            "god.more_stock_loans.event.target", current).getString(),
                    x, 225, INK_DIM, w);
        }
    }

    private void renderIpoTab(GuiGraphics graphics, NewsSnapshotPayload current) {
        int listedCount = current == null ? 0 : current.listedCompanies().size();
        String room = Component.translatable("god.more_stock_loans.ipo.room",
                listedCount, NewsData.MAX_COMPANIES).getString();
        graphics.drawString(this.font, room, 10, 44, INK_DIM, false);
        String sectorName = Component.translatable(
                "stock.more_stock_loans.sector." + this.ipoSector).getString();
        this.drawClipped(graphics, Component.translatable(
                        "god.more_stock_loans.ipo.selected", sectorName).getString(),
                210, 44, RED, WIDTH - 10 - 210);

        // 预览：风格下标固定到这套，画一个 64 像素的大徽标（大预览里徽记自动放大）
        int count = Math.max(1, LogoStyle.schemeCount(this.ipoSector));
        int previewIndex = this.ipoStyle < 0 ? 0 : Math.floorMod(this.ipoStyle, count);
        graphics.renderOutline(30, 132, 72, 72, 0x66AF3024);
        DynamicLogoRenderer.draw(graphics, "NEW", this.ipoSector, previewIndex, 34, 136, 64);

        boolean random = this.ipoStyle < 0;
        String counter;
        if (random) {
            counter = Component.translatable("god.more_stock_loans.ipo.style_random_name", count).getString();
        } else {
            counter = Component.translatable("god.more_stock_loans.ipo.style_one",
                    previewIndex + 1, count).getString();
        }
        graphics.drawString(this.font, counter, 112, 114, INK_DIM, false);

        String styleName;
        if (random) {
            styleName = Component.translatable("god.more_stock_loans.ipo.style_random_hint").getString();
        } else {
            LogoStyle.Scheme scheme = LogoStyle.scheme(this.ipoSector, previewIndex);
            String palette = Component.translatable(scheme.paletteKey()).getString();
            String shape = Component.translatable(scheme.shape().langKey()).getString();
            String emblem = Component.translatable(scheme.emblem().langKey()).getString();
            styleName = Component.translatable("god.more_stock_loans.ipo.style_name",
                    palette + " \u00B7 " + shape + " \u00B7 " + emblem).getString();
        }
        int nameY = 128;
        for (String line : wrap(this.font, styleName, 296, 2)) {
            graphics.drawString(this.font, line, 112, nameY, INK, false);
            nameY += 10;
        }

        if (!this.styleNote.isEmpty()) {
            this.drawClipped(graphics, this.styleNote, 112, 148, RED, 230);
        }
        int hintY = 230;
        for (String line : wrap(this.font,
                Component.translatable("god.more_stock_loans.ipo.hint").getString(), 296, 2)) {
            graphics.drawString(this.font, line, 112, hintY, INK_DIM, false);
            hintY += 10;
        }
    }

    private void renderSettingsTab(GuiGraphics graphics, NewsSnapshotPayload current) {
        graphics.drawString(this.font,
                Component.translatable("god.more_stock_loans.settings.interval").getString(),
                12, 56, INK, false);
        int seconds = current == null ? 75 : current.eventIntervalSeconds();
        String now = Component.translatable("god.more_stock_loans.settings.interval_now", seconds).getString();
        this.drawClipped(graphics, now, 12, 70, INK_DIM, 396);

        String custom = Component.translatable(NewsClientState.customMode()
                ? "god.more_stock_loans.settings.on" : "god.more_stock_loans.settings.off").getString();
        if (this.customModeButton != null) {
            Component label = Component.translatable("god.more_stock_loans.settings.custom", custom);
            if (!this.customModeButton.getMessage().equals(label)) {
                this.customModeButton.setMessage(label);
            }
        }
        int hintY = 138;
        for (String line : wrap(this.font,
                Component.translatable("god.more_stock_loans.settings.custom_hint").getString(), 396, 3)) {
            graphics.drawString(this.font, line, 12, hintY, INK_DIM, false);
            hintY += 10;
        }
        int x = 204;
        int w = WIDTH - 12 - x;
        this.drawClipped(graphics, Component.translatable("god.more_stock_loans.settings.status2",
                current == null ? 0 : current.issue(),
                current == null ? 0 : current.items().size(),
                current == null ? 0 : current.companies().size()).getString(), x, 164, INK_DIM, w);
        int tipY = 180;
        for (String line : wrap(this.font,
                Component.translatable("god.more_stock_loans.settings.tip").getString(), w, 4)) {
            graphics.drawString(this.font, line, x, tipY, INK_DIM, false);
            tipY += 10;
        }
    }

    // ------------------------------------------------------------------ 输入

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (this.picker != null) {
            boolean consumed = this.picker.mouseClicked(this.toPanelX(mouseX), this.toPanelY(mouseY), button);
            if (this.picker.isClosed()) {
                this.picker = null;
            }
            if (consumed) {
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.picker != null && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            this.picker.close();
            this.picker = null;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.picker != null) {
            this.picker.mouseScrolled(this.toPanelX(mouseX), this.toPanelY(mouseY), scrollY);
            if (this.picker.isClosed()) {
                this.picker = null;
            }
            return true;
        }
        int delta = (int) Math.signum(scrollY);
        if (delta == 0) {
            return false;
        }
        if (this.tab == TAB_COMPANY) {
            int max = Math.max(0, this.filteredCompanies(snapshot()).size() - COMPANY_ROWS);
            this.companyScroll = Math.max(0, Math.min(this.companyScroll - delta, max));
            return true;
        }
        if (this.tab == TAB_EVENT) {
            int max = Math.max(0, this.filteredEvents().size() - EVENT_ROWS);
            this.eventScroll = Math.max(0, Math.min(this.eventScroll - delta, max));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        // 按 ESC 退出股神面板：回到报纸，而不是直接掉回游戏（报纸里可能正看到一半）
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.getConnection() != null) {
                NewspaperScreen.open();
                return;
            }
        } catch (RuntimeException ignored) {
            // 回不去就按默认关掉，不影响游戏
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ------------------------------------------------------------------ 工具

    private static void show(AbstractWidget widget, boolean on) {
        if (widget == null) {
            return;
        }
        widget.visible = on;
        widget.active = on;
    }

    /** 按像素宽度折行，最多 maxLines 行。 */
    private static List<String> wrap(Font font, String text, int width, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty() || width <= 0 || maxLines <= 0) {
            return lines;
        }
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isEmpty()) {
                lines.add("");
                continue;
            }
            StringBuilder line = new StringBuilder();
            for (int i = 0; i < paragraph.length(); i++) {
                char c = paragraph.charAt(i);
                line.append(c);
                if (font.width(line.toString()) > width && line.length() > 1) {
                    line.setLength(line.length() - 1);
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(c);
                }
                if (lines.size() >= maxLines) {
                    return lines;
                }
            }
            if (line.length() > 0) {
                lines.add(line.toString());
            }
            if (lines.size() >= maxLines) {
                return lines;
            }
        }
        return lines;
    }
}
