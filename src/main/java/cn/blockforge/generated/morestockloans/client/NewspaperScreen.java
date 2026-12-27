package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.net.ModNetworking;
import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.CompanyTier;
import cn.blockforge.generated.morestockloans.net.BoardPayload;
import cn.blockforge.generated.morestockloans.net.NewsActionPayload;
import cn.blockforge.generated.morestockloans.net.NewsSnapshotPayload;
import cn.blockforge.generated.morestockloans.net.StockGodPayload;
import cn.blockforge.generated.sharedstockexchange.client.UiPanelScreen;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import cn.blockforge.generated.sharedstockexchange.net.MarketActionPayload;
import cn.blockforge.generated.sharedstockexchange.net.MarketNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 「股市热点报纸」：一张红白两色的真报纸，外加一版能直接下单的行情。
 *
 * <p>版面照真报纸来做，而不是「深色系统面板」：
 * <ul>
 *   <li><b>纸</b>是米白的（{@code PAPER}），油墨是黑的，报头、分隔线、小标签是红的；</li>
 *   <li><b>报头</b>：放大的报名压在红条下面，右边是期号和游戏日，下面一行是天气/零售价/主编；</li>
 *   <li><b>头版</b>：先标题、再署名、然后是<strong>配图</strong>（{@link NewsIllustration} 现场画的新闻照片），
 *       最后是正文和股价反应——字在上、图在下，和真报纸的头版一个层次；</li>
 *   <li><b>今日快讯</b>：右栏一列，每条后面带一个小红叉，<strong>点一下就只删你自己那份</strong>，
 *       别人、服务器存档都不受影响；删多了还能一键恢复；</li>
 *   <li><b>公司档案</b>：全部公司的徽标、代码、行业、CEO、高管；房主开了测试模式还会多一栏隐藏评级；</li>
 *   <li><b>行情版</b>：左边报价（最多 20 家），右边下单，走的是主模组原来的交易包。</li>
 * </ul>
 *
 * <p>性能：文字（标题、正文、行、报价）只在「换了新闻 / 换了语言 / 换了选中」时重算一次，
 * 渲染时只画字符串；列表只画视口里的行；行情只在打开行情版时每 2 秒拉一次，切走就停。
 */
public class NewspaperScreen extends UiPanelScreen {
    private static final int WIDTH = 420;
    private static final int HEIGHT = 288;
    private static final int ROW_HEIGHT = 19;
    private static final int ROWS = 9;
    private static final int TAB_FRONT = 0;
    private static final int TAB_COMPANY = 1;
    private static final int TAB_BOARD = 2;
    /** 头版标题放大倍数：真报纸的标题就该比正文粗大。 */
    private static final float HEADLINE_SCALE = 1.3F;
    /** 公司档案一屏能放几行（20 行放不下，所以可以滚）。 */
    private static final int COMPANY_ROWS = 9;
    private static final int COMPANY_ROW_HEIGHT = 20;
    /** 行情版一屏能放几行。 */
    private static final int BOARD_ROWS = 11;
    private static final int BOARD_ROW_HEIGHT = 16;
    /** 列表里涨跌幅那一列最多占多宽：再宽的涨跌幅也不会把左边的价格顶掉。 */
    private static final int CHANGE_COL_WIDTH = 72;
    /** 行情多久拉一次（毫秒）：2 秒够快，又不至于每秒一个包。 */
    private static final long BOARD_REFRESH_MS = 2000L;
    /** 下单数量快捷选项。 */
    private static final int[] QTY_CHOICES = {1, 10, 100, 1000};

    // ---- 报纸配色：一张纸，一支黑笔，一支红笔 ----
    /** 纸白（带一点米黄，纯白看着像表格不像报纸）。 */
    private static final int PAPER = 0xFFF7F2E4;
    /** 稍微深一点的纸色：小标签、悬停行用。 */
    private static final int PAPER_SHADE = 0xFFEDE5D2;
    /** 油墨黑。 */
    private static final int INK = 0xFF23201B;
    /** 淡墨（日期、说明、页脚）。 */
    private static final int INK_DIM = 0xFF6E6557;
    /** 报头红。 */
    private static final int RED = 0xFFAF3024;
    /** 淡红（悬停、浅标签底）。 */
    private static final int RED_PALE = 0x33AF3024;
    /** 红线。 */
    private static final int RED_LINE = 0x66AF3024;
    /** 纸面分隔线。 */
    private static final int RULE = 0x33000000;
    /**
     * 上涨 / 下跌在纸面上的颜色。
     *
     * <p>以前这里是写死的绿红；现在每帧从配色表（{@link NewsColors}）取一次，
     * 玩家在设置里改了上涨 / 下跌色，报纸上的涨跌数字、箭头、下单按钮就跟着一起变。
     */
    private int upInk = 0xFF1F6B33;
    private int downInk = 0xFFA3241A;

    private int tab = TAB_FRONT;
    private int selected;
    private int scroll;
    private int companyScroll;
    private int boardScroll;
    /** 行情版 / 公司档案页顶上的筛选栏命中区（没画出来时宽度为 0）。 */
    /** 三个页签排完之后的右边界（筛选栏的起点，避免压到页签上）。 */
    private int tabsEndX = 165;
    private int filterSectorX;
    private int filterSectorW;
    private int filterTrendX;
    private int filterTrendW;
    private int filterResetX;
    private int filterResetW;
    private int filterSearchX;
    private int filterSearchW;
    private int filterY;
    private int filterH;
    /** 是否正在往搜索框里打字（点了搜索框才打开，避免手滑就把列表筛空）。 */
    private boolean filterTyping;
    /** 当前打开的弹出选择面板（行业 / 涨跌）；null = 没开。 */
    private PickerPopup picker;
    private int boardSelected;
    private int qty = 10;
    private long lastBoardRequest;
    /** 上次因为「报价里出现了名单上没有的公司」去补要报纸的时间（毫秒）。 */
    private long lastRosterRequest;

    // ---- 文字缓存 ----
    private NewsSnapshotPayload cachedSnapshot;
    private String cachedLanguage = "";
    private int cachedSelected = -1;
    private NewsSnapshotPayload rowSnapshot;
    private String[] rowCompany = new String[0];
    private String[] rowHeadline = new String[0];
    private String[] rowMeta = new String[0];
    private int[] rowPercent = new int[0];
    private boolean[] rowBull = new boolean[0];
    private long[] rowId = new long[0];
    private List<String> headlineLines = List.of();
    private List<String> bodyLines = List.of();
    private String captionLine = "";
    private String stampLine = "";
    private String imageEventId = "";
    private String imageSectorId = "";
    private String categoryLine = "";
    private String bylineLine = "";
    private String impactLine = "";
    private boolean impactBull = true;
    private String ceoLine = "";
    private String pageEditorLine = "";
    private List<String> boardNewsLines = List.of();
    private int boardNewsIndex = -1;

    // ---- 固定文字（报头、标签、提示），换语言时刷新 ----
    private String labelsLanguage = "";
    private String title = "";
    private String subtitle = "";
    private String labelIssue = "";
    private String labelDate = "";
    private String labelWeather = "";
    private String labelRetail = "";
    private String labelEditor = "";
    private String labelFront = "";
    private String labelCompany = "";
    private String labelBoard = "";
    private String labelToday = "";
    private String labelEmpty = "";
    private String labelWaiting = "";
    private String labelFooter = "";
    private String labelCompanyFooter = "";
    private String labelBoardFooter = "";
    private String labelImpact = "";
    private String labelCeo = "";
    private String labelTeam = "";
    private String labelChanged = "";
    private String labelChain = "";
    private String labelChainLine = "";
    private String labelCeoNew = "";
    private String labelCeoChange = "";
    private String labelCeoGone = "";
    private String labelCeoQuiet = "";
    private String labelMarketWide = "";
    private String labelCompanyHeader = "";
    private String labelByline = "";
    private String labelBylineGenre = "";
    private String labelPageEditor = "";
    private String labelDisclaimer = "";
    private String labelLead = "";
    private String labelLeadMarket = "";
    private String labelLeadSector = "";
    private String labelLeadComment = "";
    private String labelLeadFlash = "";
    private String labelBoardHeader = "";
    private String labelBoardRef = "";
    private String labelBoardHold = "";
    private String labelBoardCost = "";
    private String labelBoardValue = "";
    private String labelBoardCash = "";
    private String labelBoardAfford = "";
    private String labelBuy = "";
    private String labelSell = "";
    private String labelSellAll = "";
    private String labelQty = "";
    private String labelBoardTip = "";
    private String labelFilterReset = "";
    private String labelFilterSearch = "";
    private String labelBoardEmpty = "";
    private String labelBoardLatest = "";
    private String labelUnlisted = "";
    private String labelDeleteAll = "";
    private String labelRestore = "";
    private String labelNoRestore = "";
    private String labelTestMode = "";
    private String labelGod = "";
    private String labelCustomEvent = "";
    private String labelCustomDelist = "";
    private String labelCustomDelistConfirm = "";
    private String labelCompanyFooterCustom = "";
    private String labelTier = "";
    private String labelStrength = "";
    private String labelStampExclusive = "";
    private String labelStampChain = "";
    private String labelToPhone = "";

    // ---- 点击区域（设计坐标），渲染时算好，点击时用 ----
    private int frontTabX;
    private int frontTabW;
    private int companyTabX;
    private int companyTabW;
    private int boardTabX;
    private int boardTabW;
    private int tabY;
    private int tabH;
    private final int[] newsRowY = new int[ROWS];
    private final int[] newsRowIndex = new int[ROWS];
    private final int[] companyRowY = new int[COMPANY_ROWS];
    private final int[] companyRowIndex = new int[COMPANY_ROWS];
    private final int[] boardRowY = new int[BOARD_ROWS];
    private final int[] boardRowIndex = new int[BOARD_ROWS];
    private final int[] qtyX = new int[QTY_CHOICES.length];
    private final int[] qtyW = new int[QTY_CHOICES.length];
    private int qtyY;
    private int buyX;
    private int buyY;
    private int buyW;
    private int buyH;
    private int sellX;
    private int sellY;
    private int deleteAllX;
    private int deleteAllY;
    private int deleteAllW;
    private int restoreX;
    private int restoreY;
    private int restoreW;
    private int noRestoreX;
    private int noRestoreY;
    private int noRestoreW;
    private int newsListX;
    private int newsListW;
    /** 报头右上角「股神」按钮（只在测试模式下画；w=0 表示这次没画）。 */
    private int godBtnX;
    private int godBtnY;
    private int godBtnW;
    private int godBtnH;
    /** 标签页右边的「手机」按钮（只有装了手机模组、并且从手机报纸进来过才画；w=0 表示没画）。 */
    private int phoneChipX;
    private int phoneChipY;
    private int phoneChipW;
    private int phoneChipH;
    /** 自定义模式下公司档案每行的「事件」「倒闭」两个小按钮的列位置。 */
    private static final int ACTION_BTN_W = 26;
    private static final int ACTION_EVENT_X = WIDTH - 10 - ACTION_BTN_W * 2 - 2;
    private static final int ACTION_DELIST_X = WIDTH - 10 - ACTION_BTN_W;
    /** 点了一次「倒闭」还没确认的那家公司（再点一次才真的发出去）。 */
    private String delistConfirmId = "";

    public NewspaperScreen() {
        super(Component.translatable("gui.more_stock_loans.news.title"));
    }

    /** 打开报纸并顺手向服务器要一份最新稿子。 */
    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getConnection() == null) {
            return;
        }
        try {
            minecraft.setScreen(new NewspaperScreen());
        } catch (RuntimeException exception) {
            // 报纸开不出来最多是这次没打开，不该把客户端带崩
            cn.blockforge.generated.morestockloans.MoreStockLoans.LOGGER
                    .warn("[更多炒股] 打开报纸界面失败", exception);
        }
    }

    /**
     * 直接打开「行情版」，并选中第一家新上市公司。
     *
     * <p>交易所主界面上的「新股行情」按钮走这里：主模组那张表只有它自己的八只股票，
     * 新公司只能在行情版交易，玩家不该为了买新股自己去翻报纸找入口。
     */
    public static void openBoard() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getConnection() == null) {
            return;
        }
        try {
            NewspaperScreen screen = new NewspaperScreen();
            screen.tab = TAB_BOARD;
            screen.boardSelected = firstDynamicIndex();
            screen.boardScroll = Math.max(0, Math.min(screen.boardSelected - 3,
                    Math.max(0, Companies.listed().size() - BOARD_ROWS)));
            screen.boardNewsLines = List.of();
            screen.boardNewsIndex = -1;
            minecraft.setScreen(screen);
        } catch (RuntimeException exception) {
            cn.blockforge.generated.morestockloans.MoreStockLoans.LOGGER
                    .warn("[更多炒股] 打开行情版失败", exception);
        }
    }

    /** 行情版里第一家新上市公司所在的行；没有新公司就回到第一行。 */
    private static int firstDynamicIndex() {
        List<Companies.Info> listed = Companies.listed();
        for (int i = 0; i < listed.size(); i++) {
            if (!listed.get(i).flagship()) {
                return i;
            }
        }
        return 0;
    }

    @Override
    protected void init() {
        this.applyDesignSize(WIDTH, HEIGHT);
        ModNetworking.sendToServer(NewsActionPayload.sync());
        NewsClientState.markSeen();
        this.refreshLabels();
        if (this.tab == TAB_BOARD) {
            // 一进来就在行情页：马上要一份报价，别让玩家看着空行等两秒
            this.lastBoardRequest = 0L;
            ModNetworking.sendToServer(NewsActionPayload.board());
        }
    }

    // ------------------------------------------------------------------ 渲染

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int panelMouseX = this.panelMouseX(mouseX);
        int panelMouseY = this.panelMouseY(mouseY);
        // 每帧取一次当前涨跌色（配色表本身带缓存，改设置时会失效重算，这里只是读两个字段）
        this.upInk = NewsColors.up();
        this.downInk = NewsColors.down();
        NewsSnapshotPayload snapshot = NewsClientState.snapshot();

        String language = NewsText.language();
        if (!language.equals(this.labelsLanguage)) {
            this.refreshLabels();
        }
        if (this.tab == TAB_BOARD) {
            this.pollBoard();
        }

        // 整张纸：外面压一层暗，纸上再画报纸
        graphics.fill(0, 0, this.width, this.height, 0x99000000);
        this.pushPanel(graphics);
        try {
            graphics.fill(0, 0, WIDTH, HEIGHT, PAPER);
            graphics.renderOutline(0, 0, WIDTH, HEIGHT, INK);
            this.drawMasthead(graphics, snapshot, panelMouseX, panelMouseY);
            this.drawTabs(graphics, panelMouseX, panelMouseY);
            this.drawFilterBar(graphics, panelMouseX, panelMouseY);
            if (this.tab == TAB_BOARD) {
                this.renderBoard(graphics, snapshot, panelMouseX, panelMouseY);
            } else if (this.tab == TAB_COMPANY) {
                this.renderCompanies(graphics, snapshot, panelMouseX, panelMouseY);
            } else {
                this.renderFront(graphics, snapshot, panelMouseX, panelMouseY);
            }
            String footer = switch (this.tab) {
                case TAB_COMPANY -> NewsClientState.customMode()
                        ? this.labelCompanyFooterCustom : this.labelCompanyFooter;
                case TAB_BOARD -> this.labelBoardFooter;
                default -> this.labelFooter;
            };
            this.drawClipped(graphics, footer, 10, HEIGHT - 10, INK_DIM, WIDTH - 20);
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

    /** 弹出列表里画公司徽标的适配器（老公司物品图标 / 新公司代码徽标都走同一套）。 */
    private void drawPickerLogo(GuiGraphics graphics, String stockId, String symbol, String sectorId,
                                int logoStyle, int x, int y, int size) {
        if (stockId == null || stockId.isEmpty()) {
            return;
        }
        this.drawLogo(graphics, stockId, x, y, size);
    }

    /** 报头：红条 + 大报名 + 期号日期 + 一条红色双线（测试模式下右上角多一个「股神」按钮）。 */
    private void drawMasthead(GuiGraphics graphics, NewsSnapshotPayload snapshot, int mouseX, int mouseY) {
        graphics.fill(0, 0, WIDTH, 4, RED);

        graphics.pose().pushPose();
        try {
            graphics.pose().translate(12.0F, 8.0F, 0.0F);
            graphics.pose().scale(1.9F, 1.9F, 1.0F);
            graphics.drawString(this.font, this.title, 0, 0, RED, false);
        } finally {
            graphics.pose().popPose();
        }

        int rightEdge = WIDTH - 10;
        // 测试模式才有的「股神」面板入口：钉在报头右上角，不挡期号（期号那一行往左让）
        int textEdge = rightEdge;
        this.godBtnW = 0;
        if (NewsClientState.testMode()) {
            this.godBtnW = this.font.width(this.labelGod) + 12;
            this.godBtnH = 13;
            this.godBtnX = rightEdge - this.godBtnW;
            this.godBtnY = 5;
            boolean hover = mouseX >= this.godBtnX && mouseX <= this.godBtnX + this.godBtnW
                    && mouseY >= this.godBtnY && mouseY <= this.godBtnY + this.godBtnH;
            graphics.fill(this.godBtnX, this.godBtnY, this.godBtnX + this.godBtnW,
                    this.godBtnY + this.godBtnH, hover ? 0xFFCB4A3C : RED);
            graphics.renderOutline(this.godBtnX, this.godBtnY, this.godBtnW, this.godBtnH, 0xFF7A1F18);
            graphics.drawString(this.font, this.labelGod, this.godBtnX + 6, this.godBtnY + 3, PAPER, false);
            textEdge = this.godBtnX - 6;
        }
        String issue = snapshot == null ? this.labelWaiting : format(this.labelIssue, snapshot.issue());
        graphics.drawString(this.font, issue, textEdge - this.font.width(issue), 8, INK, false);
        String date = snapshot == null ? this.labelWaiting
                : format(this.labelDate, snapshot.day()) + "  " + this.labelWeather;
        graphics.drawString(this.font, date, textEdge - this.font.width(date), 19, INK_DIM, false);
        String retail = this.labelRetail + "  \u00B7  " + this.labelEditor;
        graphics.drawString(this.font, retail, textEdge - this.font.width(retail), 30, INK_DIM, false);

        // 红色双线：粗一条、细一条，真报纸的报头都这么压
        graphics.fill(10, 38, rightEdge, 40, RED);
        graphics.fill(10, 42, rightEdge, 43, RED_LINE);

        // 出版信息 + （测试模式下）红色小标签
        int infoY = 46;
        graphics.drawString(this.font, this.subtitle, 12, infoY, INK_DIM, false);
        if (NewsClientState.testMode()) {
            int tagW = this.font.width(this.labelTestMode) + 8;
            graphics.fill(rightEdge - tagW, infoY - 1, rightEdge, infoY + 9, RED);
            graphics.drawString(this.font, this.labelTestMode, rightEdge - tagW + 4, infoY, PAPER, false);
        }
    }

    private void drawTabs(GuiGraphics graphics, int mouseX, int mouseY) {
        this.frontTabW = this.font.width(this.labelFront) + 16;
        this.companyTabW = this.font.width(this.labelCompany) + 16;
        this.boardTabW = this.font.width(this.labelBoard) + 16;
        this.tabY = 57;
        this.tabH = 13;
        this.frontTabX = 10;
        this.companyTabX = this.frontTabX + this.frontTabW + 3;
        this.boardTabX = this.companyTabX + this.companyTabW + 3;
        drawTab(graphics, this.font, this.frontTabX, this.tabY, this.frontTabW, this.tabH, this.labelFront,
                this.tab == TAB_FRONT, mouseX, mouseY);
        drawTab(graphics, this.font, this.companyTabX, this.tabY, this.companyTabW, this.tabH,
                this.labelCompany, this.tab == TAB_COMPANY, mouseX, mouseY);
        drawTab(graphics, this.font, this.boardTabX, this.tabY, this.boardTabW, this.tabH, this.labelBoard,
                this.tab == TAB_BOARD, mouseX, mouseY);
        // 从手机报纸切过来的才画「手机」按钮：没装手机模组 / 不是从手机进来的时候，
        // 这一块空着，界面和以前一模一样（这就是「不加手机 mod 就没有转小屏选项」）
        if (NewsPhoneSwitch.canReturnToPhone()) {
            this.phoneChipW = this.font.width(this.labelToPhone) + 12;
            this.phoneChipH = this.tabH;
            this.phoneChipX = WIDTH - 10 - this.phoneChipW;
            this.phoneChipY = this.tabY;
            boolean hover = mouseX >= this.phoneChipX && mouseX <= this.phoneChipX + this.phoneChipW
                    && mouseY >= this.phoneChipY && mouseY <= this.phoneChipY + this.phoneChipH;
            graphics.fill(this.phoneChipX, this.phoneChipY, this.phoneChipX + this.phoneChipW,
                    this.phoneChipY + this.phoneChipH, hover ? 0xFFCB4A3C : RED);
            graphics.renderOutline(this.phoneChipX, this.phoneChipY, this.phoneChipW, this.phoneChipH,
                    0xFF7A1F18);
            graphics.drawString(this.font, this.labelToPhone,
                    this.phoneChipX + 6, this.phoneChipY + 3, PAPER, false);
        } else {
            this.phoneChipW = 0;
        }
        graphics.fill(10, 71, WIDTH - 10, 72, RULE);
        // 页签占了多宽：后面的筛选栏从这里往右排，不会被页签压住
        this.tabsEndX = this.boardTabX + this.boardTabW + 4;
    }

    /** 一个标签页：选中是红底白字，没选中是黑字。 */
    private static void drawTab(GuiGraphics graphics, Font font, int x, int y, int w, int h, String text,
                                boolean active, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        int color;
        if (active) {
            graphics.fill(x, y, x + w, y + h, RED);
            color = PAPER;
        } else if (hovered) {
            graphics.fill(x, y, x + w, y + h, RED_PALE);
            color = INK;
        } else {
            color = INK_DIM;
        }
        graphics.drawString(font, text, x + (w - font.width(text)) / 2, y + 3, color, false);
    }

    /** 画一家公司的图标：老公司用专门画的物品图标，新公司用代码现画的徽标。 */
    private void drawLogo(GuiGraphics graphics, String stockId, int x, int y, int size) {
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
        DynamicLogoRenderer.draw(graphics, Companies.symbolOf(stockId), Companies.sectorId(stockId),
                Companies.logoStyle(stockId), x, y, size);
    }

    // ------------------------------------------------------------------ 头版

    /**
     * 行情版 / 公司档案页的筛选栏：行业、近期涨跌、重置、名字搜索。
     *
     * <p>放在页签那一行的右边（那一行本来空着一大截），不占列表的地方，
     * 主模组的界面尺寸一点没动。条件没设时按钮是浅底，设上了会变红，一眼能看出在筛什么。
     */
    private void drawFilterBar(GuiGraphics graphics, int mouseX, int mouseY) {
        this.filterSectorW = 0;
        this.filterTrendW = 0;
        this.filterResetW = 0;
        this.filterSearchW = 0;
        if (this.tab != TAB_BOARD && this.tab != TAB_COMPANY) {
            this.filterTyping = false;
            return;
        }
        int h = this.tabH;
        int y = this.tabY;
        this.filterY = y;
        this.filterH = h;
        int right = NewsPhoneSwitch.canReturnToPhone() && this.phoneChipW > 0
                ? this.phoneChipX - 4 : WIDTH - 10;
        String sector = MarketFilter.sectorLabel();
        String trend = MarketFilter.trendLabel();
        int sectorW = this.font.width(sector) + 10;
        int trendW = this.font.width(trend) + 10;
        int resetW = this.font.width(this.labelFilterReset) + 8;
        int searchW = 76;
        // 页签右边剩下的地方才归筛选栏用：宽度按剩余空间分配，
        // 英文 / 手机按钮 / 长行业名挤在一起时，宁可把字截断，也不会冲出纸面或压住页签
        int left = Math.max(12, this.tabsEndX + 4);
        int avail = Math.max(60, right - left);
        int fixed = sectorW + 2 + trendW + 2 + resetW + 3;
        if (fixed + searchW > avail) {
            searchW = Math.max(34, avail - fixed);
        }
        if (fixed + searchW > avail) {
            int over = fixed + searchW - avail;
            int cutSector = Math.min(over / 2, Math.max(0, sectorW - 34));
            sectorW -= cutSector;
            over -= cutSector;
            int cutTrend = Math.min(over, Math.max(0, trendW - 34));
            trendW -= cutTrend;
        }
        int total = sectorW + 2 + trendW + 2 + resetW + 3 + searchW;
        int x = Math.max(left, right - total);

        boolean sectorOn = MarketFilter.sector() != null && !MarketFilter.sector().isEmpty();
        boolean trendOn = MarketFilter.trend() != MarketFilter.TREND_ALL;
        this.filterSectorX = x;
        this.filterSectorW = sectorW;
        drawChip(graphics, this.font, x, y, sectorW, h, sector, sectorOn,
                mouseX >= x && mouseX <= x + sectorW && mouseY >= y && mouseY <= y + h);
        x += sectorW + 2;
        this.filterTrendX = x;
        this.filterTrendW = trendW;
        drawChip(graphics, this.font, x, y, trendW, h, trend, trendOn,
                mouseX >= x && mouseX <= x + trendW && mouseY >= y && mouseY <= y + h);
        x += trendW + 2;
        this.filterResetX = x;
        this.filterResetW = resetW;
        drawChip(graphics, this.font, x, y, resetW, h, this.labelFilterReset, false,
                mouseX >= x && mouseX <= x + resetW && mouseY >= y && mouseY <= y + h);
        x += resetW + 3;
        this.filterSearchX = x;
        this.filterSearchW = searchW;
        boolean hover = mouseX >= x && mouseX <= x + searchW && mouseY >= y && mouseY <= y + h;
        graphics.fill(x, y, x + searchW, y + h, this.filterTyping ? PAPER : PAPER_SHADE);
        graphics.renderOutline(x, y, searchW, h, this.filterTyping || hover ? RED : RED_LINE);
        String query = MarketFilter.query();
        if (query.isEmpty()) {
            this.drawClipped(graphics, this.labelFilterSearch, x + 3, y + 3, INK_DIM, searchW - 6);
        } else {
            String shown = this.font.width(query) > searchW - 6
                    ? query.substring(Math.max(0, query.length() - 8)) : query;
            this.drawClipped(graphics, shown + (this.filterTyping ? "_" : ""), x + 3, y + 3, INK,
                    searchW - 6);
        }
    }

    /** 点了筛选栏：行业 / 涨跌 / 重置 / 搜索框。返回有没有吃掉这次点击。 */
    private boolean clickFilter(double panelX, double panelY) {
        if (this.filterSectorW <= 0 || panelY < this.filterY || panelY > this.filterY + this.filterH) {
            return false;
        }
        int x = (int) panelX;
        if (x >= this.filterSectorX && x <= this.filterSectorX + this.filterSectorW) {
            this.filterTyping = false;
            this.picker = PickerPopup.sectorPicker(60, this.filterY + this.filterH + 2, 220, 200,
                    this::drawPickerLogo, id -> {
                        MarketFilter.setSector(id);
                        this.resetBoardFilters();
                    });
            return true;
        }
        if (x >= this.filterTrendX && x <= this.filterTrendX + this.filterTrendW) {
            this.filterTyping = false;
            this.picker = PickerPopup.trendPicker(110, this.filterY + this.filterH + 2, 150, 78, id -> {
                try {
                    MarketFilter.setTrend(Integer.parseInt(id));
                } catch (NumberFormatException ignored) {
                    MarketFilter.setTrend(MarketFilter.TREND_ALL);
                }
                this.resetBoardFilters();
            });
            return true;
        }
        if (x >= this.filterResetX && x <= this.filterResetX + this.filterResetW) {
            MarketFilter.reset();
            this.filterTyping = false;
            this.resetBoardFilters();
            return true;
        }
        if (x >= this.filterSearchX && x <= this.filterSearchX + this.filterSearchW) {
            this.filterTyping = true;
            return true;
        }
        return false;
    }

    /** 换了筛选条件：列表回到第一页，选中的行也跟着收回来。 */
    private void resetBoardFilters() {
        this.boardScroll = 0;
        this.boardSelected = 0;
        this.companyScroll = 0;
        this.scroll = 0;
        if (this.tab == TAB_BOARD) {
            this.lastBoardRequest = 0L;
        }
    }

    private void renderFront(GuiGraphics graphics, NewsSnapshotPayload snapshot, int mouseX, int mouseY) {
        int leftX = 10;
        int leftWidth = 246;
        int rightX = 266;
        int rightWidth = WIDTH - 10 - rightX;

        List<NewsSnapshotPayload.ItemView> items = visibleItems(snapshot);
        if (items.isEmpty()) {
            graphics.drawString(this.font, snapshot == null ? this.labelWaiting : this.labelEmpty,
                    leftX, 84, INK_DIM, false);
            this.drawLatestList(graphics, snapshot, items, rightX, rightWidth, mouseX, mouseY);
            return;
        }
        int index = clampSelected(items.size());
        NewsSnapshotPayload.ItemView item = items.get(index);
        this.refreshArticle(snapshot, item, index);

        // 红色小标签：体裁 · 分类 · 公司 · 日期
        int chipWidth = Math.min(leftWidth, this.font.width(this.categoryLine) + 10);
        graphics.fill(leftX, 74, leftX + chipWidth, 84, RED_PALE);
        this.drawClipped(graphics, this.categoryLine, leftX + 4, 76, RED, chipWidth - 8);

        boolean companyArticle = !item.marketWide() && !isSectorItem(item);
        int headlineX = companyArticle ? leftX + 20 : leftX;
        int headlineWidth = companyArticle ? leftWidth - 20 : leftWidth;
        if (companyArticle) {
            this.drawLogo(graphics, item.companyId(), leftX, 87, 16);
        }

        // 标题（放大），最多两行
        int headlineY = 87;
        graphics.pose().pushPose();
        try {
            graphics.pose().translate((float) headlineX, (float) headlineY, 0.0F);
            graphics.pose().scale(HEADLINE_SCALE, HEADLINE_SCALE, 1.0F);
            int lineY = 0;
            for (String line : this.headlineLines) {
                graphics.drawString(this.font, line, 0, lineY, INK, false);
                lineY += 10;
            }
        } finally {
            graphics.pose().popPose();
        }

        int y = headlineY + this.headlineLines.size() * 13 + 1;
        this.drawClipped(graphics, this.bylineLine, leftX, y, RED, leftWidth);
        y += 11;

        // 配图：字在上面，图在下面，和真报纸的头版一个层次
        int imageHeight = 48;
        if (y + imageHeight + 32 <= 250) {
            NewsIllustration.draw(graphics, this.font, leftX, y, leftWidth, imageHeight,
                    this.imageEventId, this.imageSectorId, this.captionLine, this.stampLine);
            // 图下面已经有一条红色说明条（画在图里），就不用再补一行「本报资料图」了
            y += imageHeight + 3;
        }

        for (String line : this.bodyLines) {
            if (y > 250) {
                break;
            }
            graphics.drawString(this.font, line, leftX, y, INK, false);
            y += 10;
        }

        // 版面底部：股价反应、CEO 现状
        graphics.fill(leftX, 252, leftX + leftWidth, 253, RED);
        graphics.fill(leftX, 255, leftX + leftWidth, 256, RED_LINE);
        graphics.drawString(this.font, this.font.plainSubstrByWidth(this.impactLine, leftWidth), leftX, 258,
                this.impactBull ? this.upInk : this.downInk, false);
        this.drawClipped(graphics, this.ceoLine + "    " + this.pageEditorLine, leftX, 269, INK_DIM, leftWidth);

        this.drawLatestList(graphics, snapshot, items, rightX, rightWidth, mouseX, mouseY);
    }

    /**
     * 右栏「今日快讯」：每条右边一个小红叉，点一下就只删自己那份。
     *
     * <p>栏头还有「全删」和「恢复」两个小按钮：「全删」把当前列表全划掉，
     * 「恢复」把删掉的都放回来（只在删过东西时才出现）。
     */
    private void drawLatestList(GuiGraphics graphics, NewsSnapshotPayload snapshot,
                                List<NewsSnapshotPayload.ItemView> items, int x, int width,
                                int mouseX, int mouseY) {
        this.newsListX = x;
        this.newsListW = width;
        graphics.fill(x, 74, x + width, 85, RED);
        graphics.drawString(this.font, this.labelToday, x + 4, 77, PAPER, false);

        // 栏头右边的「全删」按钮
        this.deleteAllW = this.font.width(this.labelDeleteAll) + 8;
        this.deleteAllX = x + width - this.deleteAllW - 3;
        this.deleteAllY = 76;
        boolean deleteHover = mouseX >= this.deleteAllX && mouseX <= this.deleteAllX + this.deleteAllW
                && mouseY >= this.deleteAllY && mouseY <= this.deleteAllY + 8;
        graphics.fill(this.deleteAllX, this.deleteAllY, this.deleteAllX + this.deleteAllW,
                this.deleteAllY + 8, deleteHover ? 0xFFE8C7C1 : 0xFFD9BDB8);
        this.drawClipped(graphics, this.labelDeleteAll, this.deleteAllX + 4, this.deleteAllY, RED,
                this.deleteAllW - 6);

        if (items.isEmpty()) {
            graphics.drawString(this.font, this.labelEmpty, x, 90, INK_DIM, false);
            this.restoreW = 0;
            return;
        }
        this.refreshRows(snapshot, items);
        int selectedIndex = clampSelected(items.size());
        int start = clampScroll(items.size());
        for (int row = 0; row < ROWS; row++) {
            int index = start + row;
            int rowY = 88 + row * ROW_HEIGHT;
            this.newsRowY[row] = rowY;
            this.newsRowIndex[row] = index;
            if (index >= items.size()) {
                continue;
            }
            boolean hovered = mouseX >= x && mouseX <= x + width
                    && mouseY >= rowY && mouseY <= rowY + ROW_HEIGHT - 1;
            if (index == selectedIndex) {
                graphics.fill(x - 3, rowY - 1, x + width, rowY + ROW_HEIGHT - 2, RED_PALE);
            } else if (hovered) {
                graphics.fill(x - 3, rowY - 1, x + width, rowY + ROW_HEIGHT - 2, PAPER_SHADE);
            }
            // 小红叉：一直画着，让玩家一眼知道这里能点
            int crossX = x + width - 8;
            int crossY = rowY + 6;
            int crossColor = hovered ? RED : 0xFFC08C85;
            for (int i = 0; i < 6; i++) {
                graphics.fill(crossX + i, crossY + i, crossX + i + 1, crossY + i + 1, crossColor);
                graphics.fill(crossX + 5 - i, crossY + i, crossX + 6 - i, crossY + i + 1, crossColor);
            }

            int percentW = this.font.width(NewsText.percent(this.rowPercent[row]));
            int textRight = x + width - 11;
            int color = this.rowBull[row] ? this.upInk : this.downInk;
            graphics.drawString(this.font, NewsText.percent(this.rowPercent[row]),
                    textRight - percentW, rowY, color, false);
            this.drawClipped(graphics, this.rowHeadline[row], x, rowY, INK,
                    textRight - percentW - x - 3);
            this.drawClipped(graphics, this.rowMeta[row], x, rowY + 9, INK_DIM, textRight - x - 1);
        }
        int maxStart = Math.max(0, items.size() - ROWS);
        if (maxStart > 0) {
            String page = (start + 1) + "-" + Math.min(items.size(), start + ROWS) + " / " + items.size();
            graphics.drawString(this.font, page, x + width - this.font.width(page),
                    88 + ROWS * ROW_HEIGHT - 3, INK_DIM, false);
        }

        // 删过东西才出现「恢复」；顺便告诉玩家自己删了几条。
        // 玩家点过「不再提示」之后，这里什么都不画（删了就是删了）。
        int hidden = NewsArchive.hiddenCount();
        this.noRestoreW = 0;
        if (hidden > 0 && !NewsArchive.noRestore()) {
            String text = format(this.labelRestore, hidden);
            this.restoreW = this.font.width(text) + 10;
            this.restoreX = x;
            this.restoreY = 264;
            boolean hover = mouseX >= this.restoreX && mouseX <= this.restoreX + this.restoreW
                    && mouseY >= this.restoreY && mouseY <= this.restoreY + 10;
            graphics.fill(this.restoreX, this.restoreY, this.restoreX + this.restoreW,
                    this.restoreY + 10, hover ? RED_PALE : PAPER_SHADE);
            graphics.renderOutline(this.restoreX, this.restoreY, this.restoreW, 10, RED_LINE);
            this.drawClipped(graphics, text, this.restoreX + 4, this.restoreY + 1, RED, this.restoreW - 6);

            // 旁边一个更小的「不再提示」：点了以后这段按钮永远消失
            int hintW = this.font.width(this.labelNoRestore) + 8;
            int hintX = this.restoreX + this.restoreW + 4;
            if (hintX + hintW <= x + width) {
                this.noRestoreX = hintX;
                this.noRestoreY = 264;
                this.noRestoreW = hintW;
                boolean hintHover = mouseX >= hintX && mouseX <= hintX + hintW
                        && mouseY >= this.noRestoreY && mouseY <= this.noRestoreY + 10;
                graphics.fill(hintX, this.noRestoreY, hintX + hintW, this.noRestoreY + 10,
                        hintHover ? RED_PALE : PAPER_SHADE);
                graphics.renderOutline(hintX, this.noRestoreY, hintW, 10, RED_LINE);
                this.drawClipped(graphics, this.labelNoRestore, hintX + 4, this.noRestoreY + 1,
                        INK_DIM, hintW - 6);
            }
        } else {
            this.restoreW = 0;
        }
    }

    // ------------------------------------------------------------------ 公司档案

    private void renderCompanies(GuiGraphics graphics, NewsSnapshotPayload snapshot, int mouseX, int mouseY) {
        List<Companies.Info> profiles = filteredAll();
        String header = format(this.labelCompanyHeader, profiles.size());
        graphics.fill(10, 75, WIDTH - 10, 86, RED_PALE);
        graphics.drawString(this.font, header, 12, 77, RED, false);
        boolean testMode = NewsClientState.testMode();
        boolean custom = NewsClientState.customMode();
        if (testMode) {
            int width = this.font.width(this.labelStrength);
            int right = custom ? ACTION_EVENT_X - 4 : WIDTH - 12;
            graphics.drawString(this.font, this.labelStrength, right - width, 77, RED, false);
        }

        int start = clampCompanyScroll(profiles.size());
        for (int row = 0; row < COMPANY_ROWS; row++) {
            int index = start + row;
            int rowY = 89 + row * COMPANY_ROW_HEIGHT;
            this.companyRowY[row] = rowY;
            this.companyRowIndex[row] = index;
            if (index >= profiles.size()) {
                continue;
            }
            Companies.Info profile = profiles.get(index);
            boolean hovered = mouseX >= 8 && mouseX <= WIDTH - 8
                    && mouseY >= rowY - 1 && mouseY <= rowY + COMPANY_ROW_HEIGHT - 2;
            if (row % 2 == 1) {
                graphics.fill(8, rowY - 1, WIDTH - 8, rowY + COMPANY_ROW_HEIGHT - 2, 0x14000000);
            }
            if (hovered) {
                graphics.fill(8, rowY - 1, WIDTH - 8, rowY + COMPANY_ROW_HEIGHT - 2, PAPER_SHADE);
            }
            this.drawLogo(graphics, profile.stockId(), 10, rowY + 2, 16);
            this.drawClipped(graphics, NewsText.company(profile.stockId()), 30, rowY + 1,
                    profile.listed() ? INK : INK_DIM, 94);
            String sub = profile.symbol() + " \u00B7 " + NewsText.sector(profile.stockId());
            if (!profile.listed()) {
                sub = sub + " \u00B7 " + this.labelUnlisted;
            }
            this.drawClipped(graphics, sub, 30, rowY + 10, INK_DIM, 92);

            int direction = newsDirection(snapshot, profile.stockId());
            if (direction != 0) {
                graphics.drawString(this.font, direction > 0 ? "\u25B2" : "\u25BC", 126, rowY + 5,
                        direction > 0 ? this.upInk : this.downInk, false);
            }

            NewsSnapshotPayload.CompanyView company = snapshot == null ? null
                    : snapshot.companyOf(profile.stockId());
            String ceo = company == null ? "-" : NewsText.ceo(company);
            boolean vacant = company != null && (company.ceo() == null || company.ceo().isBlank());
            this.drawClipped(graphics, this.labelCeo + " " + ceo, 140, rowY + 1,
                    vacant ? RED : INK, 100);
            String team = company == null || company.team().isBlank() ? "-" : company.team();
            this.drawClipped(graphics, this.labelTeam + " " + team, 140, rowY + 10, INK_DIM, 140);

            // 隐藏评级只在测试模式下才画（平时服务器根本不发这个数字过来）
            int strength = company == null ? NewsSnapshotPayload.STRENGTH_HIDDEN : company.strength();
            int tierRight = custom ? ACTION_EVENT_X - 4 : WIDTH - 12;
            if (testMode && strength >= 0) {
                CompanyTier tier = Companies.flagship(profile.stockId())
                        ? CompanyTier.forFlagship(strength) : CompanyTier.of(strength);
                String tierText = Component.translatable(tierLangKey(tier)).getString() + " " + strength;
                int tierW = this.font.width(tierText) + 8;
                graphics.fill(tierRight - tierW, rowY + 1, tierRight, rowY + 11, RED_PALE);
                this.drawClipped(graphics, tierText, tierRight - tierW + 4, rowY + 2, RED, tierW - 6);
            } else if (company != null) {
                // 自定义模式下这一行右边被「事件 / 倒闭」两个小按钮占着，
                // 这两列文字只能画到按钮左边，不然会钻到按钮底下
                int colRight = custom ? ACTION_EVENT_X - 4 : WIDTH - 12;
                this.drawClipped(graphics, this.labelChanged + " " + company.changedDay(), 290, rowY + 1,
                        INK_DIM, Math.max(20, colRight - 290));
                if (company.prevCeo() != null && !company.prevCeo().isBlank()) {
                    this.drawClipped(graphics, "\u2190 " + company.prevCeo(), 290, rowY + 10,
                            INK_DIM, Math.max(20, colRight - 290));
                }
            }

            // 自定义模式：每行右边多两个小按钮，点了直接让这家公司发生事件 / 退市
            if (custom) {
                boolean eventHover = mouseX >= ACTION_EVENT_X && mouseX <= ACTION_EVENT_X + ACTION_BTN_W
                        && mouseY >= rowY + 3 && mouseY <= rowY + 15;
                drawMiniButton(graphics, this.font, ACTION_EVENT_X, rowY + 3, ACTION_BTN_W, 12,
                        this.labelCustomEvent, eventHover);
                if (!profile.flagship()) {
                    boolean confirming = profile.stockId().equals(this.delistConfirmId);
                    boolean delistHover = mouseX >= ACTION_DELIST_X
                            && mouseX <= ACTION_DELIST_X + ACTION_BTN_W
                            && mouseY >= rowY + 3 && mouseY <= rowY + 15;
                    drawMiniButton(graphics, this.font, ACTION_DELIST_X, rowY + 3, ACTION_BTN_W, 12,
                            confirming ? this.labelCustomDelistConfirm : this.labelCustomDelist,
                            delistHover || confirming);
                }
            }
        }
        int maxStart = Math.max(0, profiles.size() - COMPANY_ROWS);
        if (maxStart > 0) {
            String page = (start + 1) + "-" + Math.min(profiles.size(), start + COMPANY_ROWS)
                    + " / " + profiles.size();
            // 页码放在页脚上面那一条（270）：以前画在 279，和页脚那行字正好叠在一起
            graphics.drawString(this.font, page, WIDTH - 10 - this.font.width(page), 270, INK_DIM, false);
        }
    }

    private static String tierLangKey(CompanyTier tier) {
        return "tier.more_stock_loans." + tier.name().toLowerCase(Locale.ROOT);
    }

    private static int newsDirection(NewsSnapshotPayload snapshot, String stockId) {
        if (snapshot == null) {
            return 0;
        }
        int index = snapshot.latestIndexOf(stockId);
        if (index < 0) {
            return 0;
        }
        return snapshot.items().get(index).percentBp() >= 0 ? 1 : -1;
    }

    // ------------------------------------------------------------------ 行情版

    /** 行情版当前看到的公司：按筛选栏的条件过一遍（条件为空 = 全部在交易的）。 */
    private static List<Companies.Info> boardListed() {
        List<Companies.Info> listed = Companies.listed();
        if (MarketFilter.isDefault()) {
            return listed;
        }
        List<Companies.Info> out = new ArrayList<>(listed.size());
        for (Companies.Info info : listed) {
            if (MarketFilter.matches(NewsText.company(info.stockId()), info.symbol(), info.sectorId(),
                    RecentTrend.recent(info.stockId()))) {
                out.add(info);
            }
        }
        return out;
    }

    /** 公司档案页当前看到的公司（含已退市）：同样受筛选栏影响。 */
    private static List<Companies.Info> filteredAll() {
        List<Companies.Info> all = Companies.all();
        if (MarketFilter.isDefault()) {
            return all;
        }
        List<Companies.Info> out = new ArrayList<>(all.size());
        for (Companies.Info info : all) {
            if (MarketFilter.matches(NewsText.company(info.stockId()), info.symbol(), info.sectorId(),
                    RecentTrend.recent(info.stockId()))) {
                out.add(info);
            }
        }
        return out;
    }

    private void renderBoard(GuiGraphics graphics, NewsSnapshotPayload snapshot, int mouseX, int mouseY) {
        List<Companies.Info> listed = boardListed();
        BoardPayload board = BoardClientState.payload();
        int leftX = 10;
        int listWidth = 236;

        graphics.fill(leftX, 75, leftX + listWidth, 86, RED);
        String boardTitle = format(this.labelBoardHeader, listed.size());
        graphics.drawString(this.font, boardTitle, leftX + 4, 77, PAPER, false);
        String cashText = this.labelBoardCash + " " + NewsText.emc(board == null ? 0L : board.balance());
        // 标题和右边的「可用」挤在同一条红底上：给现金留出标题之外的地方，多了就截断
        int cashRoom = listWidth - 10 - this.font.width(boardTitle) - 4;
        if (cashRoom > 30) {
            this.drawClippedRight(graphics, cashText, leftX + listWidth - 6, 77, PAPER, cashRoom);
        }

        if (listed.isEmpty() && !MarketFilter.isDefault()) {
            this.drawClipped(graphics,
                    Component.translatable("filter.more_stock_loans.no_match").getString(),
                    leftX + 2, 92, INK_DIM, listWidth - 4);
            this.renderTradePanel(graphics, board, listed, 0, mouseX, mouseY);
            return;
        }
        int start = clampBoardScroll(listed.size());
        int selectedIndex = clampBoardSelected(listed.size());
        for (int row = 0; row < BOARD_ROWS; row++) {
            int index = start + row;
            int rowY = 89 + row * BOARD_ROW_HEIGHT;
            this.boardRowY[row] = rowY;
            this.boardRowIndex[row] = index;
            if (index >= listed.size()) {
                continue;
            }
            Companies.Info info = listed.get(index);
            String stockId = info.stockId();
            BoardPayload.Row quote = board == null ? null : board.rowOf(stockId);
            boolean hovered = mouseX >= leftX - 2 && mouseX <= leftX + listWidth
                    && mouseY >= rowY - 1 && mouseY <= rowY + BOARD_ROW_HEIGHT - 2;
            if (index == selectedIndex) {
                graphics.fill(leftX - 2, rowY - 1, leftX + listWidth, rowY + BOARD_ROW_HEIGHT - 2, RED_PALE);
            } else if (hovered) {
                graphics.fill(leftX - 2, rowY - 1, leftX + listWidth, rowY + BOARD_ROW_HEIGHT - 2, PAPER_SHADE);
            }
            this.drawLogo(graphics, stockId, leftX, rowY, 16);
            this.drawClipped(graphics, NewsText.company(stockId), leftX + 20, rowY + 1, INK, 96);
            String sub = info.symbol() + " \u00B7 " + NewsText.sector(stockId);
            this.drawClipped(graphics, sub, leftX + 20, rowY + 9, INK_DIM, 96);

            // 右半截分两列：涨跌幅贴在右边，价格右对齐在它左边。
            // 以前两串都往同一个位置画，股价一高（比如股神面板调出来的几十亿）
            // 就会叠成一团看不清；现在各自有宽度上限，永远压不到一起。
            int right = leftX + listWidth - 3;
            int changeBp = quote == null ? 0 : NewsText.changeBasisPoints(quote);
            String change = quote == null ? "-" : NewsText.percent(changeBp);
            String changeText = this.font.plainSubstrByWidth(change, CHANGE_COL_WIDTH);
            int changeW = this.font.width(changeText);
            int changeX = right - changeW;
            int color = quote == null ? INK_DIM : changeBp >= 0 ? this.upInk : this.downInk;
            graphics.drawString(this.font, changeText, changeX, rowY + 1, color, false);

            String price = quote == null ? "-" : NewsText.emc(quote.price());
            int priceRoom = changeX - 3 - (leftX + 124);
            if (priceRoom > 0) {
                this.drawClippedRight(graphics, price, changeX - 3, rowY + 1, INK, priceRoom);
            }
            if (quote != null && quote.held() > 0L) {
                String hold = format(this.labelBoardHold, quote.held());
                this.drawClippedRight(graphics, hold, right, rowY + 9, INK_DIM, right - (leftX + 124));
            }
        }
        int maxStart = Math.max(0, listed.size() - BOARD_ROWS);
        if (maxStart > 0) {
            String page = (start + 1) + "-" + Math.min(listed.size(), start + BOARD_ROWS) + " / " + listed.size();
            graphics.drawString(this.font, page, leftX + listWidth - this.font.width(page), 270, INK_DIM, false);
        }

        this.renderTradePanel(graphics, board, listed, selectedIndex, mouseX, mouseY);
    }

    /**
     * 右对齐画一行字，最多占 maxWidth 宽：超出就截断。
     *
     * <p>右半边的金额、涨跌幅都靠它画：以前直接 {@code drawString} 往右对齐，
     * 数字一大就从右边一路顶到左边那列去，两串字就叠在一起了。
     */
    private void drawClippedRight(GuiGraphics graphics, String text, int rightX, int y, int color, int maxWidth) {
        if (text == null || maxWidth <= 0) {
            return;
        }
        String clipped = this.font.plainSubstrByWidth(text, maxWidth);
        if (clipped.isEmpty()) {
            return;
        }
        graphics.drawString(this.font, clipped, rightX - this.font.width(clipped), y, color, false);
    }

    private void renderTradePanel(GuiGraphics graphics, BoardPayload board, List<Companies.Info> listed,
                                  int index, int mouseX, int mouseY) {
        int x = 252;
        int width = WIDTH - 10 - x;
        if (listed.isEmpty()) {
            graphics.drawString(this.font, this.labelBoardEmpty, x, 90, INK_DIM, false);
            return;
        }
        Companies.Info info = listed.get(Math.min(index, listed.size() - 1));
        String stockId = info.stockId();
        BoardPayload.Row quote = board == null ? null : board.rowOf(stockId);

        graphics.fill(x, 75, x + width, 76, RED);
        this.drawClipped(graphics, NewsText.company(stockId), x, 79, INK, width);
        this.drawClipped(graphics, info.symbol() + " \u00B7 " + NewsText.sector(stockId), x, 90, INK_DIM, width);

        // 现价 + 涨跌（相对锚定价 / 发行价）
        String price = quote == null ? "-" : NewsText.emc(quote.price());
        int changeBp = quote == null ? 0 : NewsText.changeBasisPoints(quote);
        String change = quote == null ? "-" : NewsText.percent(changeBp);
        String changeText = this.font.plainSubstrByWidth(change, CHANGE_COL_WIDTH);
        int changeW = this.font.width(changeText);
        int changeX = x + width - changeW;
        if (quote != null) {
            graphics.drawString(this.font, changeText, changeX, 105,
                    changeBp >= 0 ? this.upInk : this.downInk, false);
        }
        // 放大显示的现价：涨跌幅占掉右边之后还剩多少地方就缩到多小，
        // 再放不下就把现价也截断，绝不会盖到右边的涨跌幅上
        int priceRoom = Math.max(24, changeX - 6 - x);
        String priceText = price;
        float scale = 1.35F;
        int naturalW = this.font.width(priceText);
        if (naturalW * scale > priceRoom) {
            scale = Math.max(1.0F, priceRoom / (float) naturalW);
            if (naturalW * scale > priceRoom) {
                priceText = this.font.plainSubstrByWidth(priceText, Math.max(1, (int) (priceRoom / scale)));
            }
        }
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(x, 103.0F, 0.0F);
            graphics.pose().scale(scale, scale, 1.0F);
            graphics.drawString(this.font, priceText, 0, 0, INK, false);
        } finally {
            graphics.pose().popPose();
        }

        String ref = this.labelBoardRef + " " + (quote == null ? "-" : NewsText.emc(quote.reference()));
        this.drawClipped(graphics, ref, x, 118, INK_DIM, width);

        long held = quote == null ? 0L : quote.held();
        this.drawClipped(graphics, format(this.labelBoardHold, held), x, 129,
                held > 0L ? INK : INK_DIM, width);
        if (held > 0L && quote != null) {
            String cost = format(this.labelBoardCost, NewsText.emc(quote.avgCost()));
            String value = format(this.labelBoardValue, NewsText.emc(quote.price() * (double) held));
            // 成本在左、市值在右：先量好右边市值占多宽，左边成本只剩那么点地方，多了就截断
            String valueText = this.font.plainSubstrByWidth(value, Math.max(24, width - 30));
            int valueW = this.font.width(valueText);
            graphics.drawString(this.font, valueText, x + width - valueW, 140, INK, false);
            this.drawClipped(graphics, cost, x, 140, INK_DIM, Math.max(0, width - valueW - 4));
        }

        String cash = this.labelBoardCash + " " + NewsText.emc(board == null ? 0L : board.balance());
        int afford = affordableShares(quote, board == null ? 0L : board.balance());
        if (afford > 0) {
            String affordText = format(this.labelBoardAfford, afford);
            String affordClip = this.font.plainSubstrByWidth(affordText, Math.max(24, width / 2));
            int affordW = this.font.width(affordClip);
            graphics.drawString(this.font, affordClip, x + width - affordW, 152, INK_DIM, false);
            this.drawClipped(graphics, cash, x, 152, RED, Math.max(0, width - affordW - 4));
        } else {
            this.drawClipped(graphics, cash, x, 152, RED, width);
        }

        // 数量快捷选项
        this.qtyY = 174;
        graphics.drawString(this.font, this.labelQty, x, 164, INK_DIM, false);
        int chipX = x + this.font.width(this.labelQty) + 6;
        for (int i = 0; i < QTY_CHOICES.length; i++) {
            String text = String.valueOf(QTY_CHOICES[i]);
            int chipWidth = this.font.width(text) + 10;
            this.qtyX[i] = chipX;
            this.qtyW[i] = chipWidth;
            boolean active = this.qty == QTY_CHOICES[i];
            boolean hovered = mouseX >= chipX && mouseX <= chipX + chipWidth
                    && mouseY >= this.qtyY && mouseY <= this.qtyY + 11;
            if (active) {
                graphics.fill(chipX, this.qtyY, chipX + chipWidth, this.qtyY + 11, RED);
            } else {
                graphics.fill(chipX, this.qtyY, chipX + chipWidth, this.qtyY + 11,
                        hovered ? RED_PALE : PAPER_SHADE);
                graphics.renderOutline(chipX, this.qtyY, chipWidth, 11, RED_LINE);
            }
            graphics.drawString(this.font, text, chipX + 5, this.qtyY + 2, active ? PAPER : INK, false);
            chipX += chipWidth + 4;
        }

        // 买入 / 卖出
        this.buyY = 190;
        this.buyH = 14;
        this.buyW = 72;
        this.buyX = x;
        this.sellX = x + this.buyW + 6;
        this.sellY = this.buyY;
        drawAction(graphics, this.font, this.buyX, this.buyY, this.buyW, this.buyH, this.labelBuy,
                this.upInk, mouseX, mouseY);
        drawAction(graphics, this.font, this.sellX, this.sellY, this.buyW, this.buyH, this.labelSell,
                this.downInk, mouseX, mouseY);
        drawAction(graphics, this.font, x, 209, width, 13, this.labelSellAll, this.downInk, mouseX, mouseY);

        this.drawClipped(graphics, this.labelBoardTip, x, 226, INK_DIM, width);

        // 选中这家公司最近一条新闻的标题，最多两行
        if (this.boardNewsLines.isEmpty() || this.boardNewsIndex != index) {
            this.refreshBoardNews(stockId, index);
        }
        int newsY = 238;
        graphics.drawString(this.font, this.labelBoardLatest, x, newsY, RED, false);
        int lineY = newsY + 10;
        for (String line : this.boardNewsLines) {
            if (lineY > 268) {
                break;
            }
            this.drawClipped(graphics, line, x, lineY, INK, width);
            lineY += 9;
        }
    }

    private static void drawAction(GuiGraphics graphics, Font font, int x, int y, int w, int h,
                                   String text, int accent, int mouseX, int mouseY) {
        boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
        graphics.fill(x, y, x + w, y + h, hovered ? accent : PAPER_SHADE);
        graphics.renderOutline(x, y, w, h, accent);
        // 按钮文字太长就截断再居中，别让字跑出按钮框压到旁边的按钮上
        String label = font.plainSubstrByWidth(text, Math.max(0, w - 4));
        graphics.drawString(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2,
                hovered ? PAPER : accent, false);
    }

    private void refreshBoardNews(String stockId, int index) {
        List<String> lines = new ArrayList<>(2);
        NewsSnapshotPayload snapshot = NewsClientState.snapshot();
        if (snapshot != null) {
            int newsIndex = snapshot.latestIndexOf(stockId);
            if (newsIndex >= 0) {
                NewsSnapshotPayload.ItemView item = snapshot.items().get(newsIndex);
                lines.addAll(wrap(this.font, NewsText.headline(item.eventId()), 156, 2));
            }
        }
        if (lines.isEmpty()) {
            lines = List.of(this.labelEmpty);
        }
        this.boardNewsLines = lines;
        this.boardNewsIndex = index;
    }

    private void pollBoard() {
        long now = System.currentTimeMillis();
        if (now - this.lastBoardRequest < BOARD_REFRESH_MS) {
            return;
        }
        this.lastBoardRequest = now;
        ModNetworking.sendToServer(NewsActionPayload.board());
        // 报价里出现了名单上没有的公司（刚上市、名单晚了一步）：顺手补要一份报纸。
        // 公司名单跟着报纸一起下来，这一行才有名字、代码，才能正常选中下单。
        // 5 秒最多补要一次，名单真的坏了也不会变成每秒一个包。
        if (now - this.lastRosterRequest > 5000L) {
            BoardPayload board = BoardClientState.payload();
            if (board != null) {
                for (BoardPayload.Row row : board.rows()) {
                    if (!Companies.known(row.stockId())) {
                        this.lastRosterRequest = now;
                        ModNetworking.sendToServer(NewsActionPayload.sync());
                        break;
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ 文字缓存

    /** 玩家自己删掉的稿子不显示；别人删不删跟这里无关。 */
    private static List<NewsSnapshotPayload.ItemView> visibleItems(NewsSnapshotPayload snapshot) {
        if (snapshot == null) {
            return List.of();
        }
        List<NewsSnapshotPayload.ItemView> all = snapshot.items();
        List<NewsSnapshotPayload.ItemView> out = new ArrayList<>(all.size());
        for (NewsSnapshotPayload.ItemView item : all) {
            if (!NewsArchive.hidden(item.id())) {
                out.add(item);
            }
        }
        return out;
    }

    private void refreshRows(NewsSnapshotPayload snapshot, List<NewsSnapshotPayload.ItemView> items) {
        if (this.rowSnapshot == snapshot && this.rowCompany.length == items.size()) {
            return;
        }
        this.rowSnapshot = snapshot;
        if (this.rowCompany.length != items.size()) {
            this.rowCompany = new String[items.size()];
            this.rowHeadline = new String[items.size()];
            this.rowMeta = new String[items.size()];
            this.rowPercent = new int[items.size()];
            this.rowBull = new boolean[items.size()];
            this.rowId = new long[items.size()];
        }
        for (int i = 0; i < items.size(); i++) {
            NewsSnapshotPayload.ItemView item = items.get(i);
            this.rowId[i] = item.id();
            this.rowCompany[i] = this.companyLabel(item);
            this.rowHeadline[i] = NewsText.headline(item.eventId());
            this.rowPercent[i] = item.percentBp();
            this.rowBull[i] = item.percentBp() >= 0;
            String meta = this.rowCompany[i] + " \u00B7 " + NewsText.day(item.day());
            if (item.chainFrom() != null && !item.chainFrom().isEmpty()) {
                meta = meta + " \u00B7 " + this.labelChain;
            }
            this.rowMeta[i] = meta;
        }
    }

    /**
     * 正文三段：导语（发生了什么）、细节（怎么发生的）、收尾（一句冷静的玩笑）。
     * 没有细节/玩笑的事件（比如上市公告）自动只写导语，不会显示语言键。
     */
    private void refreshArticle(NewsSnapshotPayload snapshot, NewsSnapshotPayload.ItemView item, int index) {
        String language = NewsText.language();
        if (this.cachedSnapshot == snapshot && this.cachedSelected == index
                && language.equals(this.cachedLanguage)) {
            return;
        }
        this.cachedSnapshot = snapshot;
        this.cachedSelected = index;
        this.cachedLanguage = language;
        this.imageEventId = item.eventId();
        this.imageSectorId = item.sectorId();
        // 这一期已经摊开在眼前了：手机图标上的小红点也跟着消掉
        NewsClientState.markSeen();

        boolean sectorNews = isSectorItem(item);
        String company = this.companyLabel(item);
        String symbol = item.companyId().isEmpty() ? "" : NewsText.symbol(item.companyId());
        String sector = NewsText.sectorName(item.sectorId());
        String category = NewsText.category(item.eventId());
        String genre = NewsText.genre(item.eventId());
        String day = NewsText.day(item.day());

        StringBuilder chip = new StringBuilder();
        if (!genre.isEmpty()) {
            chip.append(genre).append(" \u00B7 ");
        }
        chip.append(category);
        if (!company.isEmpty()) {
            chip.append(" \u00B7 ").append(company);
        }
        if (!sector.isEmpty()) {
            chip.append(" \u00B7 ").append(sector);
        }
        chip.append(" \u00B7 ").append(day);
        this.categoryLine = chip.toString();

        String headline = item.marketWide()
                ? NewsText.headline(item.eventId())
                : company + "\uFF1A" + NewsText.headline(item.eventId());
        boolean companyArticle = !item.marketWide() && !sectorNews;
        int headlineWidth = companyArticle ? 226 : 246;
        this.headlineLines = wrap(this.font, headline, (int) (headlineWidth / HEADLINE_SCALE), 2);

        String reporter = NewsText.reporter(item.marketWide() ? "market" : item.companyId());
        String byline = genre.isEmpty() ? this.labelByline : this.labelBylineGenre;
        this.bylineLine = format(byline, reporter, genre.isEmpty() ? category : genre);
        this.pageEditorLine = format(this.labelPageEditor, NewsText.editor(snapshot.issue()));

        this.impactBull = item.percentBp() >= 0;
        this.impactLine = this.labelImpact + " " + NewsText.percent(item.percentBp())
                + (symbol.isEmpty() ? "" : "  \u00B7  " + symbol);

        // 配图的说明和章
        NewsSnapshotPayload.CompanyView companyView = item.marketWide() || sectorNews ? null
                : NewsClientState.company(item.companyId());
        if (item.marketWide()) {
            this.imageSectorId = "";
            this.captionLine = this.labelMarketWide;
        } else if (sectorNews) {
            this.captionLine = sector.isEmpty() ? this.labelMarketWide : sector;
        } else {
            this.captionLine = NewsIllustration.caption(item.companyId(),
                    companyView == null ? "" : companyView.ceo(), company);
        }
        this.stampLine = item.chainFrom() != null && !item.chainFrom().isEmpty()
                ? this.labelStampChain : this.labelStampExclusive;

        // 第一段：导语。板块新闻写「整个板块」，公司新闻写公司名
        String lead;
        if (item.marketWide()) {
            lead = format(this.labelLeadMarket, NewsText.headline(item.eventId()));
        } else if (sectorNews) {
            lead = format(this.labelLeadSector, sector, NewsText.headline(item.eventId()));
        } else if ("comment".equals(NewsText.genreId(item.eventId()))) {
            lead = format(this.labelLeadComment, company, NewsText.headline(item.eventId()));
        } else if ("flash".equals(NewsText.genreId(item.eventId()))) {
            lead = format(this.labelLeadFlash, company, NewsText.headline(item.eventId()));
        } else {
            lead = format(this.labelLead, company, symbol, NewsText.headline(item.eventId()));
        }
        String detail = NewsText.detail(item.eventId());

        // 第二段：人事 / 连锁 / 事实
        StringBuilder second = new StringBuilder();
        if (item.ceoAfter() != null && !item.ceoAfter().isEmpty()) {
            if (item.ceoBefore() != null && !item.ceoBefore().isEmpty()) {
                second.append(format(this.labelCeoChange, item.ceoBefore(), item.ceoAfter())).append(' ');
            } else {
                second.append(format(this.labelCeoNew, item.ceoAfter())).append(' ');
            }
        } else if (item.ceoBefore() != null && !item.ceoBefore().isEmpty()) {
            second.append(format(this.labelCeoGone, item.ceoBefore())).append(' ');
        }
        if (item.chainFrom() != null && !item.chainFrom().isEmpty()) {
            second.append(format(this.labelChainLine, NewsText.headline(item.chainFrom()))).append(' ');
        }
        // 当事人：玩家名 / 学者名 / 机构名（没有就空串，不加这一句）
        String actorLine = NewsText.actor(item.actor());
        if (!actorLine.isEmpty()) {
            second.append(actorLine).append(' ');
        }
        if (!detail.isEmpty()) {
            second.append(detail);
        }
        if (companyView != null && item.ceoAfter() != null && item.ceoAfter().isEmpty()
                && companyView.ceo() != null && !companyView.ceo().isBlank()
                && Math.floorMod(item.eventId().hashCode(), 2) == 0) {
            second.append(' ').append(format(this.labelCeoQuiet, companyView.ceo()));
        }

        // 第三段：收尾。写得像记者最后那半句，不是系统补的「分析师认为」
        String quip = NewsText.quip(item.eventId());
        StringBuilder body = new StringBuilder();
        body.append("\u3000\u3000").append(lead);
        if (!second.isEmpty()) {
            body.append("\n\u3000\u3000").append(second.toString().strip());
        }
        if (!quip.isEmpty()) {
            body.append("\n\u3000\u3000").append(quip);
        }
        this.bodyLines = wrap(this.font, body.toString(), 246, 9);

        this.ceoLine = companyView == null ? ""
                : this.labelCeo + " " + NewsText.ceo(companyView)
                + "    " + this.labelTeam + " " + (companyView.team().isBlank() ? "-" : companyView.team());
    }

    private String companyLabel(NewsSnapshotPayload.ItemView item) {
        if (item.marketWide()) {
            return this.labelMarketWide;
        }
        if (isSectorItem(item)) {
            return NewsText.sectorName(item.sectorId());
        }
        return NewsText.company(item.companyId());
    }

    private static boolean isSectorItem(NewsSnapshotPayload.ItemView item) {
        return !item.marketWide() && item.companyId().isEmpty()
                && item.sectorId() != null && !item.sectorId().isEmpty();
    }

    /** 固定文字只在第一次画 / 换语言时翻译一次，之后每帧直接画字符串。 */
    private void refreshLabels() {
        this.labelsLanguage = NewsText.language();
        this.title = text("gui.more_stock_loans.news.title", "股市热点");
        this.subtitle = text("gui.more_stock_loans.news.subtitle", "第 1 版");
        this.labelIssue = text("gui.more_stock_loans.news.issue", "第 %d 期");
        this.labelDate = text("gui.more_stock_loans.news.date", "游戏日 %d");
        this.labelWeather = text("gui.more_stock_loans.news.weather", "晴");
        this.labelRetail = text("gui.more_stock_loans.news.retail", "零售价 1 EMC");
        this.labelEditor = text("gui.more_stock_loans.news.editor", "编辑部");
        this.labelFront = text("gui.more_stock_loans.news.tab.front", "头版");
        this.labelCompany = text("gui.more_stock_loans.news.tab.company", "公司档案");
        this.labelBoard = text("gui.more_stock_loans.news.tab.board", "行情版");
        this.labelToday = text("gui.more_stock_loans.news.today", "今日快讯");
        this.labelEmpty = text("gui.more_stock_loans.news.empty", "今天还没有新闻。");
        this.labelWaiting = text("gui.more_stock_loans.news.waiting", "等待送报……");
        this.labelFooter = text("gui.more_stock_loans.news.footer", "");
        this.labelCompanyFooter = text("gui.more_stock_loans.news.footer_company", "");
        this.labelBoardFooter = text("gui.more_stock_loans.news.footer_board", "");
        this.labelImpact = text("gui.more_stock_loans.news.impact", "股价");
        this.labelCeo = text("gui.more_stock_loans.news.ceo", "CEO");
        this.labelTeam = text("gui.more_stock_loans.news.team", "高管");
        this.labelChanged = text("gui.more_stock_loans.news.changed", "上任日");
        this.labelChain = text("gui.more_stock_loans.news.chain", "追踪");
        this.labelChainLine = text("news.more_stock_loans.article.chain", "");
        this.labelCeoNew = text("news.more_stock_loans.article.ceo_new", "");
        this.labelCeoChange = text("news.more_stock_loans.article.ceo_change", "");
        this.labelCeoGone = text("news.more_stock_loans.article.ceo_gone", "");
        this.labelCeoQuiet = text("news.more_stock_loans.article.ceo_quiet", "");
        this.labelMarketWide = text("news.more_stock_loans.market", "全市场");
        this.labelCompanyHeader = text("gui.more_stock_loans.news.company_header", "全部公司 %d 家");
        this.labelByline = text("gui.more_stock_loans.news.byline", "本报记者 %s");
        this.labelBylineGenre = text("gui.more_stock_loans.news.byline_genre", "本报记者 %s 发自 %s");
        this.labelPageEditor = text("gui.more_stock_loans.news.page_editor", "责任编辑 %s");
        this.labelDisclaimer = text("gui.more_stock_loans.news.disclaimer", "");
        this.labelLead = text("news.more_stock_loans.article.lead", "");
        this.labelLeadMarket = text("news.more_stock_loans.article.lead.market", "");
        this.labelLeadSector = text("news.more_stock_loans.article.lead.sector", "");
        this.labelLeadComment = text("news.more_stock_loans.article.lead.comment", "");
        this.labelLeadFlash = text("news.more_stock_loans.article.lead.flash", "");
        this.labelBoardHeader = text("gui.more_stock_loans.news.board_header", "行情 %d 家");
        this.labelBoardRef = text("gui.more_stock_loans.news.board.ref", "参考价");
        this.labelBoardHold = text("gui.more_stock_loans.news.board.hold", "持仓 %d");
        this.labelBoardCost = text("gui.more_stock_loans.news.board.cost", "成本 %s");
        this.labelBoardValue = text("gui.more_stock_loans.news.board.value", "现值 %s");
        this.labelBoardCash = text("gui.more_stock_loans.news.board.cash", "现金");
        this.labelBoardAfford = text("gui.more_stock_loans.news.board.afford", "最多 %s 股");
        this.labelBuy = text("gui.more_stock_loans.news.board.buy", "买入");
        this.labelSell = text("gui.more_stock_loans.news.board.sell", "卖出");
        this.labelSellAll = text("gui.more_stock_loans.news.board.sell_all", "全部卖出");
        this.labelQty = text("gui.more_stock_loans.news.board.qty", "数量");
        this.labelFilterReset = text("filter.more_stock_loans.reset", "重置");
        this.labelFilterSearch = text("filter.more_stock_loans.search", "搜名字");
        this.labelBoardTip = text("gui.more_stock_loans.news.board.tip", "");
        this.labelBoardEmpty = text("gui.more_stock_loans.news.board.empty", "还没有报价");
        this.labelBoardLatest = text("gui.more_stock_loans.news.board.latest", "最近消息");
        this.labelUnlisted = text("gui.more_stock_loans.news.board.unlisted", "已退市");
        this.labelDeleteAll = text("gui.more_stock_loans.news.delete_all", "全删");
        this.labelRestore = text("gui.more_stock_loans.news.restore", "恢复 %d 条");
        this.labelNoRestore = text("gui.more_stock_loans.news.no_restore", "不再提示");
        this.labelTestMode = text("gui.more_stock_loans.news.test_mode", "测试模式");
        this.labelGod = text("gui.more_stock_loans.news.god", "股神");
        this.labelCustomEvent = text("gui.more_stock_loans.news.custom_event", "事件");
        this.labelCustomDelist = text("gui.more_stock_loans.news.custom_delist", "倒闭");
        this.labelCustomDelistConfirm = text("gui.more_stock_loans.news.custom_delist_confirm", "确认");
        this.labelCompanyFooterCustom = text("gui.more_stock_loans.news.footer_company_custom", "");
        this.labelTier = text("gui.more_stock_loans.news.tier", "评级");
        this.labelStrength = text("gui.more_stock_loans.news.strength_header", "隐藏评级（测试模式）");
        this.labelStampExclusive = text("gui.more_stock_loans.news.stamp.exclusive", "独家");
        this.labelStampChain = text("gui.more_stock_loans.news.stamp.chain", "追踪");
        this.labelToPhone = text("gui.more_stock_loans.news.to_phone", "手机");
        // 换语言时正文缓存也要作废
        this.cachedLanguage = "";
        this.cachedSelected = -1;
        this.rowSnapshot = null;
    }

    private static String text(String key, String fallback) {
        String value = Component.translatable(key).getString();
        return value.equals(key) ? fallback : value;
    }

    // ------------------------------------------------------------------ 交互

    @Override
    protected boolean onPanelClicked(double panelX, double panelY, int button) {
        if (this.picker != null) {
            this.picker.mouseClicked(panelX, panelY, button);
            if (this.picker.isClosed()) {
                this.picker = null;
            }
            return true;
        }
        if (button != 0) {
            return false;
        }
        // 报头右上角的「股神」面板（只有测试模式下才画出来）
        if (this.godBtnW > 0 && panelX >= this.godBtnX && panelX <= this.godBtnX + this.godBtnW
                && panelY >= this.godBtnY && panelY <= this.godBtnY + this.godBtnH) {
            StockGodScreen.open();
            return true;
        }
        // 行情版 / 公司档案页的筛选栏
        if (this.clickFilter(panelX, panelY)) {
            return true;
        }
        // 标签页右边的「手机」按钮：切回手机里的报纸页
        if (this.phoneChipW > 0 && panelX >= this.phoneChipX && panelX <= this.phoneChipX + this.phoneChipW
                && panelY >= this.phoneChipY && panelY <= this.phoneChipY + this.phoneChipH) {
            NewsPhoneSwitch.returnToPhone();
            return true;
        }
        if (panelY >= this.tabY && panelY <= this.tabY + this.tabH) {
            if (panelX >= this.frontTabX && panelX <= this.frontTabX + this.frontTabW) {
                this.tab = TAB_FRONT;
                this.delistConfirmId = "";
                return true;
            }
            if (panelX >= this.companyTabX && panelX <= this.companyTabX + this.companyTabW) {
                this.tab = TAB_COMPANY;
                this.delistConfirmId = "";
                return true;
            }
            if (panelX >= this.boardTabX && panelX <= this.boardTabX + this.boardTabW) {
                this.tab = TAB_BOARD;
                this.delistConfirmId = "";
                this.lastBoardRequest = 0L;
                ModNetworking.sendToServer(NewsActionPayload.board());
                return true;
            }
        }
        return switch (this.tab) {
            case TAB_COMPANY -> this.clickCompany(panelX, panelY);
            case TAB_BOARD -> this.clickBoard(panelX, panelY);
            default -> this.clickFront(panelX, panelY);
        };
    }

    private boolean clickFront(double panelX, double panelY) {
        int x = (int) panelX;
        int y = (int) panelY;
        List<NewsSnapshotPayload.ItemView> items = visibleItems(NewsClientState.snapshot());

        // 栏头的「全删」：只删自己那份
        if (this.deleteAllW > 0 && x >= this.deleteAllX && x <= this.deleteAllX + this.deleteAllW
                && y >= this.deleteAllY && y <= this.deleteAllY + 8) {
            List<Long> ids = new ArrayList<>(items.size());
            for (NewsSnapshotPayload.ItemView item : items) {
                ids.add(item.id());
            }
            NewsArchive.hideAll(ids);
            this.selected = 0;
            this.scroll = 0;
            this.rowSnapshot = null;
            return true;
        }
        // 「恢复」
        if (this.restoreW > 0 && x >= this.restoreX && x <= this.restoreX + this.restoreW
                && y >= this.restoreY && y <= this.restoreY + 10) {
            NewsArchive.restoreAll();
            this.rowSnapshot = null;
            return true;
        }
        // 「不再提示」：记住选择，以后删了就不再出现恢复按钮
        if (this.noRestoreW > 0 && x >= this.noRestoreX && x <= this.noRestoreX + this.noRestoreW
                && y >= this.noRestoreY && y <= this.noRestoreY + 10) {
            NewsArchive.setNoRestore(true);
            return true;
        }
        int row = hitNewsRow(x, y);
        if (row < 0) {
            return false;
        }
        int index = this.newsRowIndex[row];
        if (index < 0 || index >= items.size()) {
            return false;
        }
        // 点到小红叉：删掉这一条（只影响自己）
        int crossX = this.newsListX + this.newsListW - 8;
        if (x >= crossX - 2 && x <= crossX + 8) {
            NewsArchive.hide(items.get(index).id());
            this.rowSnapshot = null;
            this.selected = Math.min(this.selected, Math.max(0, items.size() - 2));
            return true;
        }
        this.selected = index;
        return true;
    }

    private boolean clickCompany(double panelX, double panelY) {
        int row = hitCompanyRow((int) panelX, (int) panelY);
        if (row < 0) {
            this.delistConfirmId = "";
            return false;
        }
        int index = this.companyRowIndex[row];
        List<Companies.Info> profiles = Companies.all();
        NewsSnapshotPayload snapshot = NewsClientState.snapshot();
        if (index < 0 || index >= profiles.size() || snapshot == null) {
            return false;
        }
        String stockId = profiles.get(index).stockId();
        // 自定义模式的两个小按钮：先判它们，别当成「点了一家公司」
        if (NewsClientState.customMode()) {
            int x = (int) panelX;
            if (x >= ACTION_EVENT_X && x <= ACTION_EVENT_X + ACTION_BTN_W) {
                this.delistConfirmId = "";
                StockGodScreen.openEventsFor(stockId);
                return true;
            }
            if (x >= ACTION_DELIST_X && x <= ACTION_DELIST_X + ACTION_BTN_W) {
                if (profiles.get(index).flagship()) {
                    return true;
                }
                if (stockId.equals(this.delistConfirmId)) {
                    this.delistConfirmId = "";
                    ModNetworking.sendToServer(
                            StockGodPayload.of(StockGodPayload.ACTION_DELIST, stockId));
                } else {
                    this.delistConfirmId = stockId;
                }
                return true;
            }
            this.delistConfirmId = "";
        }
        int newsIndex = snapshot.latestIndexOf(stockId);
        if (newsIndex >= 0) {
            List<NewsSnapshotPayload.ItemView> items = visibleItems(snapshot);
            long wanted = snapshot.items().get(newsIndex).id();
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i).id() == wanted) {
                    this.selected = i;
                    this.tab = TAB_FRONT;
                    this.scroll = Math.max(0, Math.min(i, items.size() - ROWS));
                    return true;
                }
            }
        }
        // 没有新闻也能看行情：直接跳到行情版选中这家（按当前筛选后的列表算下标）
        int listedIndex = boardListed().indexOf(profiles.get(index));
        if (listedIndex >= 0) {
            this.boardSelected = listedIndex;
            this.tab = TAB_BOARD;
            this.lastBoardRequest = 0L;
            ModNetworking.sendToServer(NewsActionPayload.board());
        }
        return true;
    }

    private boolean clickBoard(double panelX, double panelY) {
        int x = (int) panelX;
        int y = (int) panelY;
        List<Companies.Info> listed = boardListed();
        if (listed.isEmpty()) {
            return false;
        }
        int row = hitBoardRow(x, y);
        if (row >= 0) {
            int index = this.boardRowIndex[row];
            if (index >= 0 && index < listed.size()) {
                this.boardSelected = index;
                this.boardNewsLines = List.of();
                this.boardNewsIndex = -1;
                return true;
            }
            return false;
        }
        if (x < 252 || x > WIDTH - 10) {
            return false;
        }
        for (int i = 0; i < QTY_CHOICES.length; i++) {
            if (x >= this.qtyX[i] && x <= this.qtyX[i] + this.qtyW[i]
                    && y >= this.qtyY && y <= this.qtyY + 11) {
                this.qty = QTY_CHOICES[i];
                return true;
            }
        }
        int index = Math.min(this.boardSelected, listed.size() - 1);
        String stockId = listed.get(index).stockId();
        if (y >= this.buyY && y <= this.buyY + this.buyH) {
            if (x >= this.buyX && x <= this.buyX + this.buyW) {
                this.trade(stockId, MarketActionPayload.ACTION_BUY, this.buyShares(stockId));
                return true;
            }
            if (x >= this.sellX && x <= this.sellX + this.buyW) {
                this.trade(stockId, MarketActionPayload.ACTION_SELL, this.qty);
                return true;
            }
        }
        if (y >= 209 && y <= 222 && x >= 252) {
            // 「全部卖出」按持仓股数走普通卖单：主模组的「清仓」只认它自己那八只股票，
            // 新公司的 id 传进去会得到「没有可清仓的股票」，所以这里自己算股数。
            BoardPayload.Row quote = BoardClientState.row(stockId);
            long held = quote == null ? 0L : quote.held();
            if (held <= 0L) {
                return true;
            }
            this.trade(stockId, MarketActionPayload.ACTION_SELL,
                    (int) Math.min(held, (long) MarketManager.MAX_SHARES_PER_TRADE));
            return true;
        }
        return false;
    }

    private void trade(String stockId, int action, int shares) {
        if (stockId == null || stockId.isEmpty()) {
            return;
        }
        MarketNetworking.sendToServer(new MarketActionPayload(action, stockId, Math.max(0, shares)));
        this.lastBoardRequest = 0L;
    }

    /**
     * 现金大概够买多少股。
     *
     * <p>行情版只拿得到「现价」，拿不到资金池和股份池，所以这里按现价 + 3% 余量（手续费 1%、
     * 外加越买越贵）估一个偏保守的数字。估不准也没关系：真正的成交判断一直在服务器上，
     * 这里只用来提示玩家、以及在明显买不起时把数量往下调一点。
     */
    private static int affordableShares(BoardPayload.Row quote, long cash) {
        if (quote == null || !(quote.price() > 0.0D) || cash <= 0L) {
            return 0;
        }
        double perShare = quote.price() * 1.03D;
        long shares = (long) Math.floor((double) cash / perShare);
        if (shares <= 0L) {
            return 0;
        }
        return (int) Math.min(shares, (long) MarketManager.MAX_SHARES_PER_TRADE);
    }

    /**
     * 买入股数：选的数量明显买不起时，按「现金够买多少」下单，并告诉玩家一声。
     *
     * <p>以前是原样把选的数量发出去，服务器回一句「EMC 不足」就什么也没发生，
     * 看着就像「点了买没反应」。现在至少能买到手里钱够的那部分，不会白点。
     */
    private int buyShares(String stockId) {
        int wanted = Math.max(1, this.qty);
        int afford = affordableShares(BoardClientState.row(stockId), BoardClientState.balance());
        if (afford <= 0 || wanted <= afford) {
            return wanted;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.player.displayClientMessage(Component.translatable(
                    "gui.more_stock_loans.news.board.afford_note", wanted, afford), false);
        }
        return afford;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (this.picker != null && keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            this.picker.close();
            this.picker = null;
            return true;
        }
        if (this.filterTyping && (this.tab == TAB_BOARD || this.tab == TAB_COMPANY)) {
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_BACKSPACE
                    || keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_DELETE) {
                String query = MarketFilter.query();
                if (!query.isEmpty()) {
                    MarketFilter.setQuery(query.substring(0, query.length() - 1));
                    this.resetBoardFilters();
                }
                return true;
            }
            if (keyCode == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                this.filterTyping = false;
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (this.filterTyping && (this.tab == TAB_BOARD || this.tab == TAB_COMPANY)
                && codePoint >= 32 && codePoint != 127) {
            String query = MarketFilter.query();
            if (query.length() < 16) {
                MarketFilter.setQuery(query + codePoint);
                this.resetBoardFilters();
            }
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollY) {
        if (this.picker != null) {
            this.picker.mouseScrolled(this.toPanelX(mouseX), this.toPanelY(mouseY), scrollY);
            if (this.picker.isClosed()) {
                this.picker = null;
            }
            return true;
        }
        int delta = (int) Math.signum(scrollY);
        switch (this.tab) {
            case TAB_FRONT -> {
                int size = visibleItems(NewsClientState.snapshot()).size();
                this.scroll = Math.max(0, Math.min(this.scroll - delta, Math.max(0, size - ROWS)));
                return true;
            }
            case TAB_COMPANY -> {
                int size = filteredAll().size();
                this.companyScroll = Math.max(0, Math.min(this.companyScroll - delta,
                        Math.max(0, size - COMPANY_ROWS)));
                return true;
            }
            case TAB_BOARD -> {
                int size = boardListed().size();
                this.boardScroll = Math.max(0, Math.min(this.boardScroll - delta,
                        Math.max(0, size - BOARD_ROWS)));
                return true;
            }
            default -> {
                return super.mouseScrolled(mouseX, mouseY, scrollY);
            }
        }
    }

    private int hitNewsRow(int x, int y) {
        if (this.tab != TAB_FRONT || x < this.newsListX - 3 || x > WIDTH - 10) {
            return -1;
        }
        for (int row = 0; row < ROWS; row++) {
            if (y >= this.newsRowY[row] && y <= this.newsRowY[row] + ROW_HEIGHT - 1) {
                return row;
            }
        }
        return -1;
    }

    private int hitCompanyRow(int x, int y) {
        if (this.tab != TAB_COMPANY || x < 8 || x > WIDTH - 8) {
            return -1;
        }
        for (int row = 0; row < COMPANY_ROWS; row++) {
            if (y >= this.companyRowY[row] && y <= this.companyRowY[row] + COMPANY_ROW_HEIGHT - 2) {
                return row;
            }
        }
        return -1;
    }

    private int hitBoardRow(int x, int y) {
        if (this.tab != TAB_BOARD || x < 8 || x > 248) {
            return -1;
        }
        for (int row = 0; row < BOARD_ROWS; row++) {
            if (y >= this.boardRowY[row] && y <= this.boardRowY[row] + BOARD_ROW_HEIGHT - 2) {
                return row;
            }
        }
        return -1;
    }

    private int clampSelected(int size) {
        if (size <= 0) {
            return 0;
        }
        if (this.selected < 0) {
            this.selected = 0;
        } else if (this.selected >= size) {
            this.selected = size - 1;
        }
        return this.selected;
    }

    private int clampScroll(int size) {
        int max = Math.max(0, size - ROWS);
        if (this.scroll < 0) {
            this.scroll = 0;
        } else if (this.scroll > max) {
            this.scroll = max;
        }
        return this.scroll;
    }

    private int clampCompanyScroll(int size) {
        int max = Math.max(0, size - COMPANY_ROWS);
        if (this.companyScroll < 0) {
            this.companyScroll = 0;
        } else if (this.companyScroll > max) {
            this.companyScroll = max;
        }
        return this.companyScroll;
    }

    private int clampBoardScroll(int size) {
        int max = Math.max(0, size - BOARD_ROWS);
        if (this.boardScroll < 0) {
            this.boardScroll = 0;
        } else if (this.boardScroll > max) {
            this.boardScroll = max;
        }
        return this.boardScroll;
    }

    private int clampBoardSelected(int size) {
        if (size <= 0) {
            this.boardSelected = 0;
            return 0;
        }
        if (this.boardSelected < 0) {
            this.boardSelected = 0;
        } else if (this.boardSelected >= size) {
            this.boardSelected = size - 1;
        }
        return this.boardSelected;
    }

    /** 筛选栏上的小胶囊：条件生效时红底白字，平时浅底红字。 */
    private static void drawChip(GuiGraphics graphics, Font font, int x, int y, int w, int h,
                                 String text, boolean active, boolean hover) {
        if (text == null || text.isEmpty() || w <= 0) {
            return;
        }
        if (active) {
            graphics.fill(x, y, x + w, y + h, hover ? 0xFFCB4A3C : RED);
        } else {
            graphics.fill(x, y, x + w, y + h, hover ? RED_PALE : PAPER_SHADE);
            graphics.renderOutline(x, y, w, h, RED_LINE);
        }
        String shown = font.width(text) > w - 4 ? font.plainSubstrByWidth(text, w - 6) : text;
        graphics.drawString(font, shown, x + Math.max(2, (w - font.width(shown)) / 2), y + 3,
                active ? PAPER : RED, false);
    }

    /** 公司档案行里的小按钮：选中/悬停时红底白字，平时浅底红字。 */
    private static void drawMiniButton(GuiGraphics graphics, Font font, int x, int y, int w, int h,
                                       String text, boolean highlight) {
        if (text == null || text.isEmpty()) {
            return;
        }
        if (highlight) {
            graphics.fill(x, y, x + w, y + h, RED);
        } else {
            graphics.fill(x, y, x + w, y + h, PAPER_SHADE);
            graphics.renderOutline(x, y, w, h, RED_LINE);
        }
        graphics.drawString(font, text, x + Math.max(1, (w - font.width(text)) / 2), y + 2,
                highlight ? PAPER : RED, false);
    }

    /** 按像素宽度折行，最多 maxLines 行；超出的直接截掉（报纸版面有限）。 */
    private static List<String> wrap(Font font, String text, int width, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty() || maxLines <= 0) {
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

    /** 翻译文本自己也可能被资源包改坏：格式化失败就退回原文，绝不让报纸界面崩掉。 */
    private static String format(String pattern, Object... args) {
        try {
            return String.format(pattern, args);
        } catch (RuntimeException exception) {
            return pattern;
        }
    }
}
