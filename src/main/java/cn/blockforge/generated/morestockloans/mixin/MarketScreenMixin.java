package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.morestockloans.client.DynamicLogoRenderer;
import cn.blockforge.generated.morestockloans.client.LoanBalanceText;
import cn.blockforge.generated.morestockloans.client.LoanClientState;
import cn.blockforge.generated.morestockloans.client.MarketFilter;
import cn.blockforge.generated.morestockloans.client.MarketScreenLayoutTuning;
import cn.blockforge.generated.morestockloans.client.MarketScreenPaging;
import cn.blockforge.generated.morestockloans.client.MarketSnapshotProjection;
import cn.blockforge.generated.morestockloans.client.NewspaperScreen;
import cn.blockforge.generated.morestockloans.client.CompanyIcons;
import cn.blockforge.generated.morestockloans.client.PanelMetrics;
import cn.blockforge.generated.morestockloans.client.PickerPopup;
import cn.blockforge.generated.morestockloans.client.ScreenWidgetAccess;
import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.StockRoster;
import cn.blockforge.generated.sharedstockexchange.client.MarketScreen;
import cn.blockforge.generated.sharedstockexchange.client.StockDetailScreen;
import cn.blockforge.generated.sharedstockexchange.client.StockIcons;
import cn.blockforge.generated.sharedstockexchange.market.MarketFormat;
import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import cn.blockforge.generated.sharedstockexchange.net.MarketSnapshotPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 在主模组的交易界面上做三件事，全部走 Mixin，不碰主模组源码：
 *
 * <ol>
 *   <li><b>把「还欠多少」挂到余额那一行后面</b>：贷款数据变了就作废主界面的文字缓存，
 *       重算后在余额后面追加同一个 {@link LoanBalanceText} 规则的后缀；</li>
 *   <li><b>让新上市公司直接出现在原交易界面里，放不下就翻页</b>：界面打开期间
 *       {@link StockRoster} 会把股票表裁成 8 行一页（主界面本来就是 8 行的排版），
 *       这里在底部加一页「◀ 1/2 ▶」的翻页按钮，鼠标滚轮也能翻；翻到哪一页，
 *       行情快照就跟着切到哪一段（见 {@link MarketSnapshotProjection}）；
 *       点进详情页时把「第几页的第几行」换算成完整名单里的下标。</li>
 *   <li><b>新公司的图标照旧画成代码徽标</b>：主模组画行首图标时拦一下，
 *       新公司直接用 {@link DynamicLogoRenderer} 画，八家老公司保持原样。</li>
 * </ol>
 *
 * <p>注意：主界面文字缓存命中时会直接 return，RETURN 处的注入仍然会跑，
 * 所以用 {@code moreStockLoans$decorated} 记住「这次重算出来的那一个对象已经补过后缀了」，
 * 只在数字真的变了（revision 变了 / 翻页了）时才重算并重新装饰，不每帧叠字符串。
 * <p>注入名说明：1.20.1 正式客户端里原版方法名会被混淆成 {@code m_xxxx_}（如界面初始化 {@code m_7856_}、
 * 渲染 {@code m_88315_}），所以涉及原版覆写的方法直接写正式名，并标 {@code remap = false}。
 */
@Mixin(MarketScreen.class)
public abstract class MarketScreenMixin implements MarketScreenPaging {
    @Shadow(remap = false)
    private Component balanceLine;

    @Shadow(remap = false)
    private MarketSnapshotPayload textFor;

    @Shadow(remap = false)
    private String[] nameText;

    @Shadow(remap = false)
    private String[] priceText;

    @Shadow(remap = false)
    private String[] changeText;

    @Shadow(remap = false)
    private String[] capText;

    @Shadow(remap = false)
    private String[] heldText;

    @Shadow(remap = false)
    private String[] pnlText;

    @Unique
    private long moreStockLoans$lastRevision = Long.MIN_VALUE;

    @Unique
    private Component moreStockLoans$decorated;

    @Unique
    private Button moreStockLoans$prevPage;

    @Unique
    private Button moreStockLoans$nextPage;

    @Unique
    private Button moreStockLoans$pageLabel;

    @Unique
    private int moreStockLoans$lastPageIndex = -1;

    @Unique
    private int moreStockLoans$lastPageCount = -1;

    @Unique
    private boolean moreStockLoans$pendingRebuild;

    @Unique
    private int moreStockLoans$lastWindowSize = -1;

    @Unique
    private static StockDefinition moreStockLoans$drawingStock;

    // ---- 筛选栏（行业 / 近期涨跌 / 名字搜索）----
    @Unique
    private Button moreStockLoans$sectorPrev;

    @Unique
    private Button moreStockLoans$sectorLabel;

    @Unique
    private Button moreStockLoans$sectorNext;

    @Unique
    private Button moreStockLoans$trendButton;

    @Unique
    private Button moreStockLoans$resetButton;

    @Unique
    private EditBox moreStockLoans$searchBox;

    /** 正在 init 里摆控件：这时候把关键字填进输入框不算「玩家改了筛选」，别触发重建。 */
    @Unique
    private boolean moreStockLoans$buildingControls;

    /** 上次套用过的那一套筛选条件签名；签名没变时重建控件不会再重装筛选（页码就不会被归零）。 */
    @Unique
    private String moreStockLoans$filterSignature = "";

    /** 当前打开的筛选弹出选择面板（行业 / 涨跌）；null = 没开。 */
    @Unique
    private PickerPopup moreStockLoans$picker;

    /** 最近一次排版用的设计尺寸，弹出面板定位用。 */
    @Unique
    private int moreStockLoans$designWidth = 424;

    @Unique
    private int moreStockLoans$designHeight = 302;

    // ------------------------------------------------------------------ 翻页与窗口

    @Inject(method = "m_7856_()V", at = @At("HEAD"), remap = false)
    private void moreStockLoans$openWindow(CallbackInfo callback) {
        // 打开交易界面：从现在起股票表按 8 行一页裁剪
        StockRoster.setWindowed(true);
        // 把客户端记住的筛选条件套回去（换页 / 重开界面后还保持玩家刚才选的筛选）。
        // 注意：翻页后界面会重建控件再进一次 init，签名没变时绝不能重装筛选——
        // 重装会把页码 offset 归零，表现就是「点了下一页又跳回第一页」。
        String signature = MarketFilter.signature();
        java.util.function.Predicate<StockDefinition> wanted = MarketFilter.isDefault()
                ? null : definition -> MarketFilter.matchesStock(definition.id());
        if (!signature.equals(this.moreStockLoans$filterSignature)) {
            this.moreStockLoans$filterSignature = signature;
            StockRoster.setFilter(wanted);
        } else if (MarketFilter.isDefault() ? StockRoster.filtered() : !StockRoster.filtered()) {
            // 离开界面时筛选被清掉了，回到交易界面重新套上同一套条件，页码尽量保留
            StockRoster.setFilterPreservingPage(wanted);
        }
        this.moreStockLoans$lastWindowSize = StockRoster.viewSize();
    }

    /**
     * 主模组 init 里挑好排版、定完设计尺寸以后，立刻微调紧凑排版的尺寸：
     * 300×240 → 320×260，名称列从 44 像素放宽到 58 像素，底部两行按钮也摆得开。
     * 设计尺寸变了要重算缩放，所以调 {@link PanelMetrics#moreStockLoans$applyDesignSize}。
     */
    @Inject(method = "m_7856_()V", at = @At(value = "INVOKE",
            target = "Lcn/blockforge/generated/sharedstockexchange/client/MarketScreen;applyDesignSize(II)V",
            shift = At.Shift.AFTER), remap = false)
    private void moreStockLoans$tuneLayout(CallbackInfo callback) {
        try {
            int[] size = MarketScreenLayoutTuning.tune(this);
            if (size != null) {
                ((PanelMetrics) (Object) this).moreStockLoans$applyDesignSize(size[0], size[1]);
            }
            // 排版尺寸可能变了（窗口缩放）：让下面按新列宽重新裁一次表格文字
            this.textFor = null;
        } catch (RuntimeException exception) {
            // 拿不到主模组的布局就保持原样，绝不让界面打不开
            MoreStockLoans.LOGGER.warn("[更多炒股] 交易界面紧凑排版调整失败（退回主模组默认排版）", exception);
        }
    }

    @Inject(method = "m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("HEAD"), remap = false)
    private void moreStockLoans$beforeRender(GuiGraphics graphics, int mouseX, int mouseY,
                                             float partialTick, CallbackInfo callback) {
        // 兜底：万一 removed 没被调到（比如别的模组直接切界面），这里再确认一次
        StockRoster.setWindowed(true);
        this.moreStockLoans$maybeRebuild();
        this.moreStockLoans$syncPager();
    }

    /**
     * 翻页后、或者界面开着的时候公司增减导致当前页行数变了，
     * 就让主界面按当前这一页重建行按钮（否则多出来的空行按钮还留在界面上）。
     */
    @Unique
    private void moreStockLoans$maybeRebuild() {
        int windowSize = StockRoster.viewSize();
        boolean need = this.moreStockLoans$pendingRebuild || windowSize != this.moreStockLoans$lastWindowSize;
        if (!need) {
            return;
        }
        this.moreStockLoans$pendingRebuild = false;
        this.moreStockLoans$lastWindowSize = windowSize;
        try {
            ScreenWidgetAccess.rebuild(this);
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.warn("[更多炒股] 交易界面翻页重建控件失败（不影响翻页数据）", exception);
        }
    }

    @Inject(method = "m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V", at = @At("TAIL"), remap = false)
    private void moreStockLoans$afterRender(GuiGraphics graphics, int mouseX, int mouseY,
                                            float partialTick, CallbackInfo callback) {
        this.moreStockLoans$syncPager();
        if (this.moreStockLoans$picker != null) {
            if (this.moreStockLoans$picker.isClosed()) {
                this.moreStockLoans$picker = null;
            } else {
                try {
                    Minecraft minecraft = Minecraft.getInstance();
                    int sw = minecraft.getWindow().getGuiScaledWidth();
                    int sh = minecraft.getWindow().getGuiScaledHeight();
                    float scale = this.moreStockLoans$scale(sw, sh);
                    int ox = Math.round(((float) sw - (float) this.moreStockLoans$liveDesignWidth() * scale) * 0.5F);
                    int oy = Math.round(((float) sh - (float) this.moreStockLoans$liveDesignHeight() * scale) * 0.5F);
                    graphics.pose().pushPose();
                    try {
                        graphics.pose().translate((float) ox, (float) oy, 0.0F);
                        graphics.pose().scale(scale, scale, 1.0F);
                        int pmx = (int) Math.floor((mouseX - (double) ox) / (double) scale);
                        int pmy = (int) Math.floor((mouseY - (double) oy) / (double) scale);
                        this.moreStockLoans$picker.render(graphics, minecraft.font, pmx, pmy);
                    } finally {
                        graphics.pose().popPose();
                    }
                } catch (RuntimeException ignored) {
                    // 画不出来就关掉，不影响交易界面
                    this.moreStockLoans$picker = null;
                }
            }
        }
    }

    @Unique
    private int moreStockLoans$liveDesignWidth() {
        try {
            int w = ((PanelMetrics) (Object) this).moreStockLoans$designWidth();
            if (w > 0) {
                return w;
            }
        } catch (RuntimeException ignored) {
            // 拿不到就退回上次记下的值
        }
        return this.moreStockLoans$designWidth;
    }

    @Unique
    private int moreStockLoans$liveDesignHeight() {
        try {
            int h = ((PanelMetrics) (Object) this).moreStockLoans$designHeight();
            if (h > 0) {
                return h;
            }
        } catch (RuntimeException ignored) {
            // 拿不到就退回上次记下的值
        }
        return this.moreStockLoans$designHeight;
    }

    @Unique
    private float moreStockLoans$scale(int screenWidth, int screenHeight) {
        float fitX = ((float) screenWidth - 4.0F) / (float) Math.max(1, this.moreStockLoans$liveDesignWidth());
        float fitY = ((float) screenHeight - 4.0F) / (float) Math.max(1, this.moreStockLoans$liveDesignHeight());
        return Math.max(0.35F, Math.min(1.0F, Math.min(fitX, fitY)));
    }

    /** 屏幕坐标 → 设计坐标：和界面底座的换算保持一致。 */
    @Unique
    private double[] moreStockLoans$toPanel(double screenX, double screenY) {
        Minecraft minecraft = Minecraft.getInstance();
        int sw = minecraft.getWindow().getGuiScaledWidth();
        int sh = minecraft.getWindow().getGuiScaledHeight();
        float scale = this.moreStockLoans$scale(sw, sh);
        int ox = Math.round(((float) sw - (float) this.moreStockLoans$liveDesignWidth() * scale) * 0.5F);
        int oy = Math.round(((float) sh - (float) this.moreStockLoans$liveDesignHeight() * scale) * 0.5F);
        return new double[]{(screenX - (double) ox) / (double) scale, (screenY - (double) oy) / (double) scale};
    }

    @Override
    public boolean moreStockLoans$popupClick(double screenX, double screenY, int button) {
        if (this.moreStockLoans$picker == null) {
            return false;
        }
        try {
            double[] p = this.moreStockLoans$toPanel(screenX, screenY);
            this.moreStockLoans$picker.mouseClicked(p[0], p[1], button);
        } finally {
            if (this.moreStockLoans$picker.isClosed()) {
                this.moreStockLoans$picker = null;
            }
        }
        return true;
    }

    @Override
    public boolean moreStockLoans$popupScroll(double screenX, double screenY, double scrollY) {
        if (this.moreStockLoans$picker == null) {
            return false;
        }
        try {
            double[] p = this.moreStockLoans$toPanel(screenX, screenY);
            this.moreStockLoans$picker.mouseScrolled(p[0], p[1], scrollY);
        } finally {
            if (this.moreStockLoans$picker.isClosed()) {
                this.moreStockLoans$picker = null;
            }
        }
        return true;
    }

    /**
     * 鼠标滚轮翻页：滚轮往上翻上一页，往下翻下一页。
     * 只有一页的时候不吞事件，保持原来的行为。
     *
     * <p>由 {@code UiPanelScreenScrollMixin} 在界面底座的滚轮入口调用（原因见
     * {@link MarketScreenPaging}）。
     */
    @Override
    public boolean moreStockLoans$scrollPage(double scrollY) {
        if (scrollY == 0.0D || StockRoster.pageCount() <= 1) {
            return false;
        }
        return this.moreStockLoans$turn(scrollY > 0.0D ? -1 : 1);
    }

    @Unique
    private boolean moreStockLoans$turn(int delta) {
        if (!StockRoster.shiftPage(delta)) {
            return false;
        }
        // 强制主界面重算名字、价格、持仓文字；下一帧开头重建行按钮
        this.textFor = null;
        this.moreStockLoans$pendingRebuild = true;
        return true;
    }

    @Unique
    private void moreStockLoans$syncPager() {
        Button prev = this.moreStockLoans$prevPage;
        Button next = this.moreStockLoans$nextPage;
        Button label = this.moreStockLoans$pageLabel;
        if (prev == null || next == null || label == null) {
            return;
        }
        int count = StockRoster.pageCount();
        int index = StockRoster.pageIndex();
        // 页数始终显示（只有一页时显示 1/1、箭头置灰）：玩家能一眼看到当前在第几页，
        // 不会再出现「页数不见了」的情况；只有一页时也翻不动，不会误触。
        boolean show = true;
        if (prev.visible != show) {
            prev.visible = true;
            next.visible = true;
            label.visible = true;
        }
        prev.active = StockRoster.offset() > 0;
        next.active = StockRoster.offset() + StockRoster.PAGE_SIZE < StockRoster.totalSize();
        if (index != this.moreStockLoans$lastPageIndex || count != this.moreStockLoans$lastPageCount) {
            this.moreStockLoans$lastPageIndex = index;
            this.moreStockLoans$lastPageCount = count;
            label.setMessage(Component.literal(index + "/" + count));
        }
    }

    // ------------------------------------------------------------------ 文字缓存 / 余额

    @Inject(method = "refreshText", at = @At("HEAD"), remap = false)
    private void moreStockLoans$invalidate(MarketSnapshotPayload snapshot, CallbackInfo callback) {
        long revision = LoanClientState.revision();
        if (revision != this.moreStockLoans$lastRevision) {
            this.moreStockLoans$lastRevision = revision;
            // 让主界面认为「快照换了」，下面就会重新拼余额文字（只在新数据到达时做一次）
            this.textFor = null;
        }
    }

    @Inject(method = "refreshText", at = @At("RETURN"), remap = false)
    private void moreStockLoans$appendDebt(MarketSnapshotPayload snapshot, CallbackInfo callback) {
        if (this.balanceLine == null || this.balanceLine == this.moreStockLoans$decorated) {
            // 这一行的对象已经是「补过后缀」的那个：每帧都走到这里时直接跳过，不做任何分配
            return;
        }
        // 每列文字按列宽截一下：名字再长也不会压到价格列上，数字再大也不会串列
        this.moreStockLoans$trimRowTexts();
        // 交易界面开着时，主界面只看到当前这一页的 8 行，它算出来的「持仓市值」只是这 8 行的。
        // 余额那行必须显示全部持仓，所以这里用完整快照重算一次（只在文字重算时做，不是每帧）
        if (snapshot != null && StockRoster.windowed()) {
            MarketSnapshotPayload full = MarketSnapshotProjection.lastFull();
            if (full != null) {
                double totalValue = full.positionValue();
                this.balanceLine = Component.translatable(
                        full.projectE()
                                ? "gui.shared_stock_exchange.balance_emc"
                                : "gui.shared_stock_exchange.balance_test",
                        MarketFormat.emc(full.balance()),
                        MarketFormat.emc(totalValue),
                        MarketFormat.emc(full.balance() + totalValue));
            }
        }
        long cash = snapshot == null ? 0L : snapshot.balance();
        this.balanceLine = LoanBalanceText.decorate(this.balanceLine, cash, LoanClientState.debt());
        this.moreStockLoans$decorated = this.balanceLine;
    }

    /**
     * 表格里每一列的文字都按当前列宽裁一次（只截太长的那几个，放得下的原样保留）。
     * 这样紧凑排版里公司名再长也不会盖到「价格」上，盈亏数字再大也不会撞到买卖按钮。
     */
    @Unique
    private void moreStockLoans$trimRowTexts() {
        int[] widths;
        try {
            widths = MarketScreenLayoutTuning.rowWidths(this);
        } catch (RuntimeException exception) {
            return;
        }
        if (widths == null || this.nameText == null) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int count = this.nameText.length;
        for (int i = 0; i < count; i++) {
            if (i < this.priceText.length) {
                this.nameText[i] = moreStockLoans$fit(font, this.nameText[i], widths[0]);
                this.priceText[i] = moreStockLoans$fit(font, this.priceText[i], widths[1]);
            }
            if (i < this.changeText.length) {
                this.changeText[i] = moreStockLoans$fit(font, this.changeText[i], widths[2]);
            }
            if (widths[3] > 0 && i < this.capText.length) {
                this.capText[i] = moreStockLoans$fit(font, this.capText[i], widths[3]);
            }
            if (i < this.heldText.length) {
                this.heldText[i] = moreStockLoans$fit(font, this.heldText[i], widths[4]);
            }
            if (i < this.pnlText.length) {
                this.pnlText[i] = moreStockLoans$fit(font, this.pnlText[i], widths[5]);
            }
        }
    }

    /** 放得下就原样返回；放不下就用省略号截断。 */
    @Unique
    private static String moreStockLoans$fit(Font font, String text, int maxWidth) {
        if (text == null || maxWidth <= 0 || font.width(text) <= maxWidth) {
            return text;
        }
        String ellipsis = "\u2026";
        int ellipsisWidth = font.width(ellipsis);
        if (maxWidth <= ellipsisWidth) {
            return font.plainSubstrByWidth(text, maxWidth);
        }
        return font.plainSubstrByWidth(text, maxWidth - ellipsisWidth) + ellipsis;
    }

    // ------------------------------------------------------------------ 详情页下标换算

    @Inject(method = "openDetail", at = @At("HEAD"), cancellable = true, remap = false)
    private void moreStockLoans$openDetail(int index, CallbackInfo callback) {
        int offset = StockRoster.offset();
        if (offset <= 0 && !StockRoster.filtered()) {
            // 第一页且没筛选：下标和完整名单一致，不用换算
            return;
        }
        int global = StockRoster.globalIndexAt(index);
        if (global < 0 || global >= StockRoster.currentDefinitions().size()) {
            return;
        }
        callback.cancel();
        Minecraft.getInstance().setScreen(new StockDetailScreen(global));
    }

    // ------------------------------------------------------------------ 行首图标

    @Redirect(method = "m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
            at = @At(value = "INVOKE",
                    target = "Lcn/blockforge/generated/sharedstockexchange/client/MarketScreen;icon(Lcn/blockforge/generated/sharedstockexchange/market/StockDefinition;)Lnet/minecraft/world/item/ItemStack;"),
            remap = false)
    private ItemStack moreStockLoans$rememberStock(StockDefinition definition) {
        moreStockLoans$drawingStock = definition;
        return StockIcons.of(definition);
    }

    @Redirect(method = "m_88315_(Lnet/minecraft/client/gui/GuiGraphics;IIF)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;m_280480_(Lnet/minecraft/world/item/ItemStack;II)V"),
            remap = false)
    private void moreStockLoans$drawRowIcon(GuiGraphics graphics, ItemStack stack, int x, int y) {
        StockDefinition definition = moreStockLoans$drawingStock;
        if (definition != null && !Companies.flagship(definition.id())) {
            DynamicLogoRenderer.draw(graphics, Companies.symbolOf(definition.id()),
                    Companies.sectorId(definition.id()), Companies.logoStyle(definition.id()), x, y, 16);
            return;
        }
        graphics.renderItem(stack, x, y);
    }

    // ------------------------------------------------------------------ 翻页按钮

    /**
     * 在交易所主界面底部加翻页按钮和「新股行情」入口。
     *
     * <p>主模组按窗口大小在「宽 424×302」「窄 300×240」之间切换；窄版被
     * {@link MarketScreenLayoutTuning} 放大成 320×260 并重新摆过位置，所以两套排版都放得下。
     * 宽版下面一行是「新股行情 + 翻页」，窄版同样排一行（y = 高 - 20），都在左侧，
     * 不盖住右侧的按钮。只有一家公司时页数显示 1/1、箭头置灰。
     */
    @Inject(method = "m_7856_()V", at = @At("TAIL"), remap = false)
    private void moreStockLoans$addBottomControls(CallbackInfo callback) {
        try {
            int designHeight = ((PanelMetrics) (Object) this).moreStockLoans$designHeight();
            int designWidth = ((PanelMetrics) (Object) this).moreStockLoans$designWidth();
            this.moreStockLoans$designHeight = designHeight;
            this.moreStockLoans$designWidth = designWidth;
            boolean wide = designHeight >= 300;
            // 紧凑排版正常已经被放大成 320×260；万一没调上（字段没找到）就退回原来的窄版位置，不跑到面板外
            boolean roomyCompact = !wide && designWidth >= MarketScreenLayoutTuning.COMPACT_WIDTH;
            this.moreStockLoans$buildingControls = true;
            this.moreStockLoans$addFilterRow(wide, roomyCompact, designHeight);

            Button button;
            int pagerX;
            int y;
            int height;
            if (wide) {
                // 宽版：上面一行筛选，下面一行「新股行情 + 翻页」
                y = designHeight - 16;
                height = 14;
                button = Button.builder(
                                Component.translatable("gui.more_stock_loans.new_stock.entry"),
                                pressed -> NewspaperScreen.openBoard())
                        .bounds(8, y, 88, height).build();
                pagerX = 8 + 88 + 4;
            } else if (roomyCompact) {
                // 紧凑版（320×260）：底部第二行，入口保持完整四个字，翻页控件紧挨在右边
                y = designHeight - 20;
                height = 16;
                button = Button.builder(
                                Component.translatable("gui.more_stock_loans.new_stock.entry"),
                                pressed -> NewspaperScreen.openBoard())
                        .bounds(6, y, 88, height).build();
                pagerX = 6 + 88 + 4;
            } else {
                // 兜底：还是原来的 300×240 紧凑版，位置照旧
                y = designHeight - 18;
                height = 16;
                button = Button.builder(
                                Component.translatable("gui.more_stock_loans.new_stock.entry"),
                                pressed -> NewspaperScreen.openBoard())
                        .bounds(200, y, 42, 14).build();
                pagerX = 246;
            }
            ScreenWidgetAccess.add(this, button);

            // 翻页控件：◀ 当前页/总页数 ▶
            int arrowW = wide ? 18 : roomyCompact ? 14 : 12;
            int labelW = wide ? 34 : roomyCompact ? 28 : 20;
            int gap = 2;
            this.moreStockLoans$prevPage = Button.builder(Component.literal("\u25C0"),
                    pressed -> this.moreStockLoans$turn(-1))
                    .bounds(pagerX, y, arrowW, height).build();
            this.moreStockLoans$pageLabel = Button.builder(Component.literal("1/1"), pressed -> {
                    })
                    .bounds(pagerX + arrowW + gap, y, labelW, height).build();
            this.moreStockLoans$pageLabel.active = false;
            this.moreStockLoans$nextPage = Button.builder(Component.literal("\u25B6"),
                    pressed -> this.moreStockLoans$turn(1))
                    .bounds(pagerX + arrowW + gap + labelW + gap, y, arrowW, height).build();
            this.moreStockLoans$lastPageIndex = -1;
            this.moreStockLoans$lastPageCount = -1;
            this.moreStockLoans$lastWindowSize = StockRoster.viewSize();
            this.moreStockLoans$pendingRebuild = false;
            ScreenWidgetAccess.add(this, this.moreStockLoans$prevPage);
            ScreenWidgetAccess.add(this, this.moreStockLoans$pageLabel);
            ScreenWidgetAccess.add(this, this.moreStockLoans$nextPage);
            this.moreStockLoans$syncPager();
            this.moreStockLoans$buildingControls = false;
        } catch (RuntimeException exception) {
            this.moreStockLoans$buildingControls = false;
            // 加不上最差就是少一个入口，绝不能让交易所界面打不开
            MoreStockLoans.LOGGER.warn("[更多炒股] 交易所界面上的「新股行情」入口没加上（原有功能不受影响）",
                    exception);
        }
    }

    /**
     * 筛选栏：行业「◀ 行业：全部 ▶」、近期涨跌、重置、名字搜索框。
     *
     * <p>宽版摆在新股行情上面那行（y = 高 - 34）；紧凑版（320×260）摆在 y = 高 - 38，
     * 按钮宽度按面板宽度重新分配，行业和涨跌两个按钮都能完整显示文字，不会再被截成「行业…」。
     * 输入框每敲一个字就重算筛选，但只在内容真的变了的时候才重建控件，不会打转。
     */
    @Unique
    private void moreStockLoans$addFilterRow(boolean wide, boolean roomyCompact, int designHeight) {
        if (!wide && !roomyCompact) {
            // 兜底：原来的 300×240 紧凑版，行业和涨跌各一个循环按钮，搜索框放右边
            int oldY = designHeight - 18;
            this.moreStockLoans$sectorLabel = Button.builder(
                            Component.literal(MarketFilter.sectorLabel()),
                            pressed -> this.moreStockLoans$openSectorPicker(70))
                    .bounds(70, oldY, 40, 14).build();
            ScreenWidgetAccess.add(this, this.moreStockLoans$sectorLabel);
            this.moreStockLoans$trendButton = Button.builder(
                            Component.literal(MarketFilter.trendLabel()),
                            pressed -> this.moreStockLoans$openTrendPicker(112))
                    .bounds(112, oldY, 30, 14).build();
            ScreenWidgetAccess.add(this, this.moreStockLoans$trendButton);
            this.moreStockLoans$resetButton = null;
            this.moreStockLoans$sectorPrev = null;
            this.moreStockLoans$sectorNext = null;
            this.moreStockLoans$searchBox = new EditBox(Minecraft.getInstance().font,
                    144, oldY, 52, 14, Component.translatable("filter.more_stock_loans.search"));
            this.moreStockLoans$bindSearchBox();
            return;
        }
        int y = wide ? designHeight - 34 : designHeight - 38;
        int h = 16;
        int x = wide ? 8 : 6;
        // 两套排版共用同一组相对偏移，只是紧凑版的按钮略宽一点、搜索框窄一点
        int labelWidth = wide ? 52 : 54;
        int nextOff = wide ? 70 : 72;
        int trendOff = wide ? 88 : 90;
        int trendWidth = wide ? 50 : 54;
        int resetOff = wide ? 140 : 148;
        int resetWidth = wide ? 26 : 30;
        int searchOff = wide ? 168 : 182;
        int searchWidth = wide ? 116 : 124;
        this.moreStockLoans$sectorPrev = Button.builder(Component.literal("\u25C0"),
                        pressed -> this.moreStockLoans$cycleSector(-1))
                .bounds(x, y, 14, h).build();
        this.moreStockLoans$sectorLabel = Button.builder(
                        Component.literal(MarketFilter.sectorLabel()),
                        pressed -> this.moreStockLoans$openSectorPicker(x))
                .bounds(x + 16, y, labelWidth, h).build();
        this.moreStockLoans$sectorNext = Button.builder(Component.literal("\u25B6"),
                        pressed -> this.moreStockLoans$cycleSector(1))
                .bounds(x + nextOff, y, 14, h).build();
        ScreenWidgetAccess.add(this, this.moreStockLoans$sectorPrev);
        ScreenWidgetAccess.add(this, this.moreStockLoans$sectorLabel);
        ScreenWidgetAccess.add(this, this.moreStockLoans$sectorNext);
        this.moreStockLoans$trendButton = Button.builder(
                        Component.literal(MarketFilter.trendLabel()),
                        pressed -> this.moreStockLoans$openTrendPicker(x + trendOff))
                .bounds(x + trendOff, y, trendWidth, h).build();
        ScreenWidgetAccess.add(this, this.moreStockLoans$trendButton);
        this.moreStockLoans$resetButton = Button.builder(
                        Component.translatable("filter.more_stock_loans.reset"),
                        pressed -> this.moreStockLoans$resetFilter())
                .bounds(x + resetOff, y, resetWidth, h).build();
        ScreenWidgetAccess.add(this, this.moreStockLoans$resetButton);
        this.moreStockLoans$searchBox = new EditBox(Minecraft.getInstance().font,
                x + searchOff, y, searchWidth, h, Component.translatable("filter.more_stock_loans.search"));
        this.moreStockLoans$bindSearchBox();
    }

    /** 搜索框共用的一套绑定：字数上限、当前关键字、输入回调，最后挂到界面上。 */
    @Unique
    private void moreStockLoans$bindSearchBox() {
        this.moreStockLoans$searchBox.setMaxLength(16);
        this.moreStockLoans$searchBox.setValue(MarketFilter.query());
        this.moreStockLoans$searchBox.setResponder(text -> {
            if (this.moreStockLoans$buildingControls) {
                return;
            }
            String before = MarketFilter.query();
            MarketFilter.setQuery(text);
            if (!MarketFilter.query().equals(before)) {
                this.moreStockLoans$applyFilter();
            }
        });
        ScreenWidgetAccess.add(this, this.moreStockLoans$searchBox);
    }

    @Unique
    private void moreStockLoans$cycleSector(int delta) {
        MarketFilter.cycleSector(delta);
        this.moreStockLoans$applyFilter();
    }

    /** 打开「行业」弹出列表：全部行业带名字和代表公司徽标，可滚轮，点一下立刻生效。 */
    @Unique
    private void moreStockLoans$openSectorPicker(int anchorX) {
        try {
            int h = Math.min(210, Math.max(80, this.moreStockLoans$designHeight - 70));
            int w = Math.min(236, Math.max(160, this.moreStockLoans$designWidth - 16));
            int x = Math.max(4, Math.min(anchorX, this.moreStockLoans$designWidth - w - 4));
            int y = Math.max(4, this.moreStockLoans$designHeight - 42 - h);
            this.moreStockLoans$picker = PickerPopup.sectorPicker(x, y, w, h,
                    this::moreStockLoans$drawPickerLogo, id -> {
                        MarketFilter.setSector(id);
                        this.moreStockLoans$applyFilter();
                    });
        } catch (RuntimeException exception) {
            this.moreStockLoans$picker = null;
        }
    }

    /** 打开「近期涨跌」弹出列表。 */
    @Unique
    private void moreStockLoans$openTrendPicker(int anchorX) {
        try {
            int w = Math.min(150, Math.max(120, this.moreStockLoans$designWidth - 16));
            int h = 78;
            int x = Math.max(4, Math.min(anchorX, this.moreStockLoans$designWidth - w - 4));
            int y = Math.max(4, this.moreStockLoans$designHeight - 42 - h);
            this.moreStockLoans$picker = PickerPopup.trendPicker(x, y, w, h, id -> {
                try {
                    MarketFilter.setTrend(Integer.parseInt(id));
                } catch (NumberFormatException ignored) {
                    MarketFilter.setTrend(MarketFilter.TREND_ALL);
                }
                this.moreStockLoans$applyFilter();
            });
        } catch (RuntimeException exception) {
            this.moreStockLoans$picker = null;
        }
    }

    /** 弹出列表里的公司徽标：老公司用物品图标，新公司用代码徽标。 */
    @Unique
    private void moreStockLoans$drawPickerLogo(GuiGraphics graphics, String stockId, String symbol,
                                               String sectorId, int logoStyle, int x, int y, int size) {
        if (graphics == null || stockId == null || stockId.isEmpty() || size < 6) {
            return;
        }
        try {
            ItemStack stack = CompanyIcons.of(stockId);
            if (!stack.isEmpty()) {
                if (size == 16) {
                    graphics.renderItem(stack, x, y);
                } else {
                    graphics.pose().pushPose();
                    try {
                        float scale = size / 16.0F;
                        graphics.pose().translate((float) x, (float) y, 0.0F);
                        graphics.pose().scale(scale, scale, 1.0F);
                        graphics.renderItem(stack, 0, 0);
                    } finally {
                        graphics.pose().popPose();
                    }
                }
                return;
            }
            String sym = symbol == null || symbol.isEmpty() ? Companies.symbolOf(stockId) : symbol;
            String sector = sectorId == null || sectorId.isEmpty() ? Companies.sectorId(stockId) : sectorId;
            DynamicLogoRenderer.draw(graphics, sym, sector, logoStyle, x, y, size);
        } catch (RuntimeException ignored) {
            // 图标画不出来也不影响选项列表
        }
    }

    @Unique
    private void moreStockLoans$cycleTrend() {
        MarketFilter.cycleTrend();
        this.moreStockLoans$applyFilter();
    }

    @Unique
    private void moreStockLoans$resetFilter() {
        MarketFilter.reset();
        this.moreStockLoans$applyFilter();
    }

    /**
     * 筛选条件变了：换掉 {@link StockRoster} 的过滤规则，清掉主界面的文字缓存，
     * 让下一帧按新名单重建行按钮（行数会和筛选前不一样）。
     */
    @Unique
    private void moreStockLoans$applyFilter() {
        StockRoster.setFilter(MarketFilter.isDefault()
                ? null : definition -> MarketFilter.matchesStock(definition.id()));
        this.moreStockLoans$filterSignature = MarketFilter.signature();
        this.textFor = null;
        this.moreStockLoans$pendingRebuild = true;
        this.moreStockLoans$lastWindowSize = -1;
        Button label = this.moreStockLoans$sectorLabel;
        if (label != null) {
            label.setMessage(Component.literal(MarketFilter.sectorLabel()));
        }
        Button trend = this.moreStockLoans$trendButton;
        if (trend != null) {
            trend.setMessage(Component.literal(MarketFilter.trendLabel()));
        }
        this.moreStockLoans$syncPager();
    }
}
