package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.LogoStyle;
import cn.blockforge.generated.morestockloans.net.NewsSnapshotPayload;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * 通用的「点一下弹出全部选项」选择面板：一行/多列列表 + 图标 + 滚动条。
 *
 * <p>为什么要有它：以前界面里选行业 / 选公司 / 选图标风格都是 ◀ ▶ 或翻页按钮，
 * 选项一多就得一下下按过去。现在点一次按钮弹出完整列表，鼠标滚轮上下滚动，
 * 点哪项就直接选中；点面板外面或者按 ESC 关掉。
 *
 * <p>画出来的坐标是「设计坐标」（面板自己的坐标系），调用方负责在外层做等比缩放；
 * 滚轮和点击也传设计坐标，和界面其它控件保持一致。
 */
public final class PickerPopup {
    /** 图标绘制器：由调用方决定怎么画（老公司用物品图标、新公司用代码徽标）。 */
    public interface LogoPainter {
        void draw(GuiGraphics graphics, String stockId, String symbol, String sectorId, int logoStyle,
                  int x, int y, int size);
    }

    /** 一个选项：id 回调给调用方，label 显示文字，detail 可选副标题，icon 可选图标。 */
    public record Option(String id, String label, String detail, LogoPainter logo, String stockId,
                         String symbol, String sectorId, int logoStyle, IconPainter icon, boolean selected) {
        public Option(String id, String label, boolean selected) {
            this(id, label, "", null, null, "", "", -1, null, selected);
        }

        public Option(String id, String label, String detail, boolean selected) {
            this(id, label, detail, null, null, "", "", -1, null, selected);
        }
    }

    /** 纯自绘图标（比如风格预览）。 */
    public interface IconPainter {
        void draw(GuiGraphics graphics, int x, int y, int size);
    }

    private static final int PAPER = 0xFFF7F2E4;
    private static final int PAPER_SHADE = 0xFFEDE5D2;
    private static final int INK = 0xFF23201B;
    private static final int INK_DIM = 0xFF6E6557;
    private static final int RED = 0xFFAF3024;
    private static final int HOVER = 0x22AF3024;
    private static final int SELECTED = 0x33AF3024;
    private static final int HEADER = 15;

    private final String title;
    private final List<Option> options;
    private final Consumer<String> onPick;
    private final int x;
    private final int y;
    private final int w;
    private final int h;
    private final int rowHeight;
    private final int columns;
    private final int iconSize;
    private int scroll;
    private boolean closed;

    public PickerPopup(String title, List<Option> options, int x, int y, int w, int h, int rowHeight,
                       int columns, Consumer<String> onPick) {
        this.title = title == null ? "" : title;
        this.options = options == null ? List.of() : options;
        this.onPick = onPick;
        this.x = x;
        this.y = y;
        this.w = Math.max(80, w);
        this.h = Math.max(HEADER + rowHeight, h);
        this.rowHeight = Math.max(12, rowHeight);
        int cols = Math.max(1, columns);
        this.columns = Math.min(cols, 2);
        this.iconSize = Math.min(18, Math.max(10, this.rowHeight - 6));
        // 打开时把当前选中的那一项滚到可见位置
        int selected = -1;
        for (int i = 0; i < this.options.size(); i++) {
            if (this.options.get(i).selected()) {
                selected = i;
                break;
            }
        }
        if (selected >= 0) {
            int selectedRow = selected / this.columns;
            int visible = this.visibleRows();
            if (selectedRow >= visible) {
                this.scroll = selectedRow - visible + 1;
            }
        }
        this.clampScroll();
    }

    public boolean isClosed() {
        return this.closed;
    }

    public void close() {
        this.closed = true;
    }

    private int visibleRows() {
        int body = this.h - HEADER - 4;
        return Math.max(1, body / this.rowHeight);
    }

    private int totalRows() {
        return (this.options.size() + this.columns - 1) / this.columns;
    }

    private int maxScroll() {
        return Math.max(0, this.totalRows() - this.visibleRows());
    }

    private void clampScroll() {
        this.scroll = Math.max(0, Math.min(this.scroll, this.maxScroll()));
    }

    private int cellWidth() {
        return (this.w - 8) / this.columns;
    }

    private int optionAt(double px, double py) {
        int bodyTop = this.y + HEADER;
        if (px < this.x + 2 || px > this.x + this.w - 2 || py < bodyTop || py > this.y + this.h - 2) {
            return -1;
        }
        int row = (int) ((py - bodyTop) / this.rowHeight);
        if (row < 0 || row >= this.visibleRows()) {
            return -1;
        }
        int col = (int) ((px - this.x - 4) / Math.max(1, this.cellWidth()));
        if (col < 0 || col >= this.columns) {
            return -1;
        }
        int index = (this.scroll + row) * this.columns + col;
        return index >= 0 && index < this.options.size() ? index : -1;
    }

    /**
     * 画整个弹窗（设计坐标）。
     *
     * <p><b>为什么要 flush + 抬 Z</b>（之前弹窗里能看见底下的字和图标，就是这两点造成的）：
     * <ol>
     *   <li>原版把矩形底色、文字、物品图标放在不同的绘制批次里提交。弹窗画下去的时候，
     *       前一批还可能没落地，结果底下的文字浮到弹窗上面。先 {@code flush()} 一次，
     *       把前面的东西彻底落到画面上，弹性才真的压在它们上面；</li>
     *   <li>公司徽标里的老公司走的是物品图标，原版把物品固定画在 Z=150 那一层
     *       （比所有 Z=0 的底色和文字都靠前），所以 Z=0 的底板盖不住它。这里整体抬到
     *       Z=400 —— 和原版 tooltip 同一层，才真正盖得住列表里的图标。</li>
     * </ol>
     */
    public void render(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        if (this.closed) {
            return;
        }
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 400.0F);
        try {
            this.renderPopup(graphics, font, mouseX, mouseY);
            graphics.flush();
        } finally {
            graphics.pose().popPose();
        }
    }

    /** 弹窗本体：调用前已经抬到 Z=400 那一层。 */
    private void renderPopup(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        // 阴影 + 底板 + 边框
        graphics.fill(this.x + 2, this.y + 2, this.x + this.w + 2, this.y + this.h + 2, 0x55000000);
        graphics.fill(this.x, this.y, this.x + this.w, this.y + this.h, PAPER);
        graphics.renderOutline(this.x, this.y, this.w, this.h, RED);
        // 标题栏
        graphics.fill(this.x + 1, this.y + 1, this.x + this.w - 1, this.y + HEADER - 1, PAPER_SHADE);
        graphics.fill(this.x + 1, this.y + HEADER - 1, this.x + this.w - 1, this.y + HEADER, RED);
        graphics.drawString(font, font.plainSubstrByWidth(this.title, this.w - 22), this.x + 5,
                this.y + 3, RED, false);
        graphics.drawString(font, "\u00D7", this.x + this.w - 11, this.y + 3, INK_DIM, false);

        int bodyTop = this.y + HEADER;
        int rows = this.visibleRows();
        int cellW = Math.max(1, this.cellWidth());
        int hovered = this.optionAt(mouseX, mouseY);
        int count = this.options.size();
        if (count == 0) {
            // 一条都没有（比如筛选把公司全筛掉了）：给一句提示，别让玩家对着空白框
            String empty = font.plainSubstrByWidth(text("filter.more_stock_loans.no_match"), this.w - 14);
            graphics.drawString(font, empty, this.x + 7, bodyTop + 6, INK_DIM, false);
        }
        for (int row = 0; row < rows; row++) {
            int rowY = bodyTop + row * this.rowHeight;
            for (int col = 0; col < this.columns; col++) {
                int index = (this.scroll + row) * this.columns + col;
                if (index < 0 || index >= count) {
                    continue;
                }
                Option option = this.options.get(index);
                int cellX = this.x + 4 + col * cellW;
                if (option.selected()) {
                    graphics.fill(cellX, rowY, cellX + cellW - 2, rowY + this.rowHeight - 1, SELECTED);
                }
                if (index == hovered) {
                    graphics.fill(cellX, rowY, cellX + cellW - 2, rowY + this.rowHeight - 1, HOVER);
                }
                int textX = cellX + 3;
                boolean hasIcon = option.icon() != null || option.logo() != null;
                if (hasIcon) {
                    int iconY = rowY + Math.max(0, (this.rowHeight - 1 - this.iconSize) / 2);
                    try {
                        if (option.icon() != null) {
                            option.icon().draw(graphics, cellX + 3, iconY, this.iconSize);
                        } else {
                            option.logo().draw(graphics, option.stockId(), option.symbol(),
                                    option.sectorId(), option.logoStyle(), cellX + 3, iconY,
                                    this.iconSize);
                        }
                    } catch (RuntimeException ignored) {
                        // 图标画失败也不能让整个列表消失
                    }
                    textX = cellX + this.iconSize + 6;
                }
                int maxText = (cellX + cellW - 4) - textX;
                String label = option.label() == null ? "" : option.label();
                String detail = option.detail() == null ? "" : option.detail();
                if (!detail.isEmpty() && this.rowHeight >= 22 && maxText > 24) {
                    graphics.drawString(font, font.plainSubstrByWidth(label, maxText), textX,
                            rowY + 2, INK, false);
                    graphics.drawString(font, font.plainSubstrByWidth(detail, maxText),
                            textX, rowY + 2 + font.lineHeight + 1, INK_DIM, false);
                } else {
                    int textY = rowY + Math.max(0, (this.rowHeight - 1 - font.lineHeight) / 2);
                    graphics.drawString(font, font.plainSubstrByWidth(label, Math.max(8, maxText)),
                            textX, textY, INK, false);
                }
            }
        }
        // 滚动条
        int max = this.maxScroll();
        if (max > 0) {
            int trackX = this.x + this.w - 6;
            int trackTop = bodyTop + 1;
            int trackH = this.h - HEADER - 5;
            graphics.fill(trackX, trackTop, trackX + 3, trackTop + trackH, 0x22000000);
            int thumbH = Math.max(8, trackH * rows / Math.max(1, this.totalRows()));
            int thumbY = trackTop + (trackH - thumbH) * this.scroll / max;
            graphics.fill(trackX, thumbY, trackX + 3, thumbY + thumbH, RED);
        }
    }

    /** 点击：在弹窗范围内消费掉点击；选中某项就回调并关闭。 */
    public boolean mouseClicked(double panelX, double panelY, int button) {
        if (this.closed) {
            return false;
        }
        boolean inside = panelX >= this.x && panelX <= this.x + this.w
                && panelY >= this.y && panelY <= this.y + this.h;
        if (!inside) {
            // 点外面 = 关掉弹窗（同时把这下点击吃掉，别误点到后面的按钮）
            this.closed = true;
            return true;
        }
        if (panelY < this.y + HEADER) {
            // 点标题栏上的 ×（或标题栏任意位置）也关掉
            if (panelX >= this.x + this.w - 16) {
                this.closed = true;
            }
            return true;
        }
        int index = this.optionAt(panelX, panelY);
        if (index >= 0 && button == 0) {
            Option option = this.options.get(index);
            this.closed = true;
            if (this.onPick != null) {
                this.onPick.accept(option.id());
            }
        }
        return true;
    }

    /** 滚轮：在弹窗内上下滚动列表；打开期间一律吃掉滚轮，避免背景界面跟着滚。 */
    public boolean mouseScrolled(double panelX, double panelY, double scrollY) {
        if (this.closed) {
            return false;
        }
        boolean inside = panelX >= this.x && panelX <= this.x + this.w
                && panelY >= this.y && panelY <= this.y + this.h;
        if (inside && scrollY != 0.0D) {
            this.scroll -= (int) Math.signum(scrollY) * Math.max(1, (int) Math.abs(scrollY));
            this.clampScroll();
        }
        return true;
    }

    // ------------------------------------------------------------------ 现成的选项列表

    public static String text(String key) {
        return Component.translatable(key).getString();
    }

    /** 行业列表：全部 + 市场里出现过的行业，每个行业左边放一家代表公司的徽标。 */
    public static PickerPopup sectorPicker(int x, int y, int w, int h, LogoPainter logoPainter,
                                           Consumer<String> onPick) {
        String current = MarketFilter.sector();
        List<Option> options = new ArrayList<>();
        options.add(new Option("", text("filter.more_stock_loans.sector.all"), current.isEmpty()));
        for (String id : MarketFilter.sectorOptions()) {
            if (id == null || id.isEmpty()) {
                continue;
            }
            String rep = null;
            String repSymbol = "";
            String repSector = id;
            int repStyle = -1;
            for (Companies.Info info : Companies.listed()) {
                if (info != null && id.equals(info.sectorId())) {
                    rep = info.stockId();
                    repSymbol = info.symbol();
                    repStyle = info.logoStyle();
                    break;
                }
            }
            options.add(new Option(id, text("stock.more_stock_loans.sector." + id), "",
                    logoPainter, rep, repSymbol, repSector, repStyle, null, id.equals(current)));
        }
        return new PickerPopup(text("picker.more_stock_loans.sector"), options, x, y, w, h, 20, 1, onPick);
    }

    /** 近期涨跌：全部 / 近期涨 / 近期跌。 */
    public static PickerPopup trendPicker(int x, int y, int w, int h, Consumer<String> onPick) {
        int current = MarketFilter.trend();
        List<Option> options = new ArrayList<>();
        options.add(new Option(String.valueOf(MarketFilter.TREND_ALL),
                text("filter.more_stock_loans.trend.all"), current == MarketFilter.TREND_ALL));
        options.add(new Option(String.valueOf(MarketFilter.TREND_UP),
                text("filter.more_stock_loans.trend.up"), current == MarketFilter.TREND_UP));
        options.add(new Option(String.valueOf(MarketFilter.TREND_DOWN),
                text("filter.more_stock_loans.trend.down"), current == MarketFilter.TREND_DOWN));
        return new PickerPopup(text("picker.more_stock_loans.trend"), options, x, y, w, h, 18, 1, onPick);
    }

    /** 公司列表：带徽标 + 名字 + 代码，选中项高亮。 */
    public static PickerPopup companyPicker(String title, List<NewsSnapshotPayload.CompanyView> list,
                                            String selectedId, int x, int y, int w, int h,
                                            LogoPainter logoPainter, Consumer<String> onPick) {
        List<Option> options = new ArrayList<>();
        if (list != null) {
            for (NewsSnapshotPayload.CompanyView view : list) {
                if (view == null) {
                    continue;
                }
                String name = NewsText.company(view.stockId());
                String detail = view.symbol() + " \u00B7 " + NewsText.sector(view.stockId());
                options.add(new Option(view.stockId(), name, detail, logoPainter, view.stockId(),
                        view.symbol(), view.sectorId(), view.logoStyle(), null,
                        view.stockId().equals(selectedId)));
            }
        }
        return new PickerPopup(title, options, x, y, w, h, 24, 1, onPick);
    }

    /** 某行业的全部图标风格：每项左边就是那套风格的真实预览（64 像素大预览缩小画）。 */
    public static PickerPopup stylePicker(String sectorId, int selected, int x, int y, int w, int h,
                                          Consumer<String> onPick) {
        List<Option> options = new ArrayList<>();
        int count = Math.max(1, LogoStyle.schemeCount(sectorId));
        for (int i = 0; i < count; i++) {
            final int index = i;
            LogoStyle.Scheme scheme = LogoStyle.scheme(sectorId, index);
            String palette = Component.translatable(scheme.paletteKey()).getString();
            String shape = Component.translatable(scheme.shape().langKey()).getString();
            String emblem = Component.translatable(scheme.emblem().langKey()).getString();
            String label = (index + 1) + ". " + palette + " \u00B7 " + shape;
            IconPainter icon = (graphics, ix, iy, size) ->
                    DynamicLogoRenderer.draw(graphics, "NEW", sectorId, index, ix, iy, size);
            options.add(new Option(String.valueOf(index), label, emblem, null, null, "", sectorId,
                    index, icon, index == selected));
        }
        int columns = w >= 240 ? 2 : 1;
        return new PickerPopup(text("picker.more_stock_loans.style") + " (" + count + ")", options,
                x, y, w, h, 24, columns, onPick);
    }
}
