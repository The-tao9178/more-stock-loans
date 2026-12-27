package cn.blockforge.generated.morestockloans.mcphone;

import cn.blockforge.generated.morestockloans.net.ModNetworking;
import cn.blockforge.generated.morestockloans.client.NewsArchive;
import cn.blockforge.generated.morestockloans.client.NewsClientState;
import cn.blockforge.generated.morestockloans.client.NewsPhoneSwitch;
import cn.blockforge.generated.morestockloans.client.NewsText;
import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.net.NewsActionPayload;
import cn.blockforge.generated.morestockloans.net.NewsSnapshotPayload;
import cn.blockforge.generated.sharedstockexchange.client.UiTheme;
import com.november.mcphone.api.client.ui.IPhonePage;
import com.november.mcphone.api.client.ui.PhoneCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 手机里的「股市热点」页面：报头 + 快讯列表，点一条就在同一页里读全文。
 *
 * <p>和桌面版报纸用同一份数据（{@link NewsClientState}）、同一套文字规则（{@link NewsText}），
 * 所以手机上看到的 CEO、涨跌、期号和电脑上完全一样。
 *
 * <p>为什么画在手机屏幕里，而不是弹出我们自己的大界面：MCphone 的 App 就该像它自带的
 * 短信/浏览器那样留在手机里，状态栏、返回键、壁纸都还是它的。返回键的行为是：
 * 正在读文章 → 回列表；在列表 → 把返回交给手机（回主屏）。
 *
 * <p>性能：列表只画视口里的几行；正文只在「换文章 / 换语言 / 换手机宽度」时重排一次；
 * 打开页面时向服务器要一份最新稿子，平时靠服务器发新闻时推过来的快照。
 */
public final class NewspaperPhonePage implements IPhonePage {
    // ---- 和桌面版同一套报纸配色：米白纸 + 黑油墨 + 报头红 ----
    private static final int PAPER = 0xFFF7F2E4;
    private static final int PAPER_SHADE = 0xFFEDE5D2;
    private static final int INK = 0xFF23201B;
    private static final int INK_DIM = 0xFF6E6557;
    private static final int RED = 0xFFAF3024;
    private static final int RED_PALE = 0x33AF3024;
    private static final int RED_LINE = 0x66AF3024;
    /** 上涨 / 下跌色：每帧从配色表取，跟着设置页里玩家自己选的颜色走。 */
    private int upInk = 0xFF1F6B33;
    private int downInk = 0xFFA3241A;

    private static final int HEADER_H = 15;
    private static final int ROW_H = 19;
    private static final int BACK_H = 12;

    /** -1 = 快讯列表；>=0 = 正在读第几条。 */
    private int selected = -1;
    private int listScroll;
    private int articleScroll;

    // ---- 上一次渲染的屏幕区域（点击要用绝对坐标） ----
    private int originX;
    private int originY;
    private int contentWidth;
    private int contentHeight;
    private int backX;
    private int backY;
    private int backW;
    /** 报头右上角的「大屏」按钮（位置每帧算一次，点击时用）。 */
    private int bigX;
    private int bigY;
    private int bigW;
    private int bigH;
    private final int[] rowY = new int[16];
    private final int[] rowIndex = new int[16];
    private final int[] crossX = new int[16];
    private final int[] crossY = new int[16];
    private int rowCount;

    // ---- 正文缓存 ----
    private NewsSnapshotPayload cachedSnapshot;
    private int cachedSelected = -1;
    private int cachedWidth = -1;
    private String cachedLanguage = "";
    private List<String> headlineLines = List.of();
    private List<String> bodyLines = List.of();
    private String impactLine = "";
    private String categoryLine = "";
    private String bylineLine = "";
    private String ceoLine = "";
    private boolean impactBull = true;

    @Override
    public void render(PhoneCanvas canvas) {
        GuiGraphics graphics = canvas.graphics();
        Font font = canvas.font();
        UiTheme.Palette palette = UiTheme.palette();
        int x = canvas.x();
        int y = canvas.y();
        int width = canvas.width();
        int height = canvas.height();
        this.originX = x;
        this.originY = y;
        this.contentWidth = width;
        this.contentHeight = height;
        // 这一帧确实画在手机界面里：把那个 Screen 记下来，大屏上的「手机」按钮才知道该回哪儿
        NewsPhoneSwitch.remember(Minecraft.getInstance().screen);
        // 每帧取一次当前涨跌色（配色表带缓存，设置页改过颜色会自动重算）
        this.upInk = palette.up();
        this.downInk = palette.down();

        graphics.fill(x, y, x + width, y + height, PAPER);
        NewsSnapshotPayload snapshot = NewsClientState.snapshot();
        String issue = snapshot == null
                ? Component.translatable("gui.more_stock_loans.news.waiting").getString()
                : Component.translatable("gui.more_stock_loans.news.issue", snapshot.issue()).getString();
        String title = Component.translatable("gui.more_stock_loans.news.title").getString();

        // 右上角「大屏」：和手机炒股页那个大屏按钮一样，点一下换成桌面版报纸
        String labelBig = Component.translatable("gui.more_stock_loans.news.big_screen").getString();
        this.bigW = Math.max(18, font.width(labelBig) + 6);
        this.bigH = 11;
        this.bigX = x + width - 3 - this.bigW;
        this.bigY = y + 1;
        graphics.fill(this.bigX, this.bigY, this.bigX + this.bigW, this.bigY + this.bigH,
                canvas.style().buttonColor());
        graphics.renderOutline(this.bigX, this.bigY, this.bigW, this.bigH, RED_LINE);
        graphics.drawString(font, labelBig, this.bigX + (this.bigW - font.width(labelBig)) / 2,
                this.bigY + 2, RED, false);

        // 手机很窄：英文标题比中文长得多，先按剩余宽度截一下，避免和右边的期号、大屏按钮叠在一起
        int titleMax = width - font.width(issue) - this.bigW - 14;
        graphics.drawString(font, font.plainSubstrByWidth(title, Math.max(8, titleMax)),
                x + 4, y + 3, RED, false);
        graphics.drawString(font, issue, this.bigX - 4 - font.width(issue), y + 3, INK_DIM, false);
        graphics.fill(x, y + HEADER_H - 1, x + width, y + HEADER_H, RED_LINE);

        if (this.selected >= 0) {
            renderArticle(canvas, snapshot, palette);
        } else {
            renderList(canvas, snapshot, palette);
        }
    }

    private void renderList(PhoneCanvas canvas, NewsSnapshotPayload snapshot, UiTheme.Palette palette) {
        GuiGraphics graphics = canvas.graphics();
        Font font = canvas.font();
        int x = this.originX + 4;
        int y = this.originY + HEADER_H + 2;
        int width = this.contentWidth - 8;
        List<NewsSnapshotPayload.ItemView> items = visible(snapshot);
        this.rowCount = 0;
        if (items.isEmpty()) {
            graphics.drawString(font, Component.translatable("gui.more_stock_loans.news.empty").getString(),
                    x, y + 4, INK_DIM, false);
            return;
        }
        int maxRows = Math.max(1, (this.contentHeight - HEADER_H - 6) / ROW_H);
        int maxScroll = Math.max(0, items.size() - maxRows);
        this.listScroll = Math.max(0, Math.min(this.listScroll, maxScroll));
        int start = this.listScroll;
        for (int row = 0; row < maxRows; row++) {
            int index = start + row;
            if (row >= this.rowY.length) {
                break;
            }
            int rowY = y + row * ROW_H;
            if (index >= items.size()) {
                // 列表到底了：别再记这一行，否则点空白处会误开最后一条
                break;
            }
            this.rowY[row] = rowY;
            this.rowIndex[row] = index;
            this.rowCount++;
            NewsSnapshotPayload.ItemView item = items.get(index);
            int color = item.percentBp() >= 0 ? this.upInk : this.downInk;
            String company = item.marketWide()
                    ? Component.translatable("news.more_stock_loans.market").getString()
                    : NewsText.company(item.companyId());
            String percent = NewsText.percent(item.percentBp());
            graphics.drawString(font, font.plainSubstrByWidth(company, width - font.width(percent) - 4),
                    x, rowY, INK, false);
            graphics.drawString(font, percent, x + width - font.width(percent), rowY, color, false);
            String headline = NewsText.headline(item.eventId());
            graphics.drawString(font, font.plainSubstrByWidth(headline, width), x, rowY + 9, INK_DIM, false);
        }
        int maxStart = Math.max(0, items.size() - maxRows);
        if (maxStart > 0) {
            String page = (start + 1) + "-" + Math.min(items.size(), start + maxRows) + " / " + items.size();
            graphics.drawString(font, page, this.originX + this.contentWidth - 4 - font.width(page),
                    this.originY + this.contentHeight - 9, INK_DIM, false);
        }
    }

    private void renderArticle(PhoneCanvas canvas, NewsSnapshotPayload snapshot, UiTheme.Palette palette) {
        GuiGraphics graphics = canvas.graphics();
        Font font = canvas.font();
        int x = this.originX + 4;
        int width = this.contentWidth - 8;
        List<NewsSnapshotPayload.ItemView> items = visible(snapshot);
        if (items.isEmpty()) {
            this.selected = -1;
            return;
        }
        if (this.selected >= items.size()) {
            this.selected = items.size() - 1;
        }
        NewsSnapshotPayload.ItemView item = items.get(this.selected);
        this.refreshArticle(snapshot, item, width);

        // 返回条
        this.backW = font.width("<") + 8;
        this.backX = x;
        this.backY = this.originY + HEADER_H + 1;
        graphics.fill(this.backX, this.backY, this.backX + this.backW, this.backY + BACK_H, RED_PALE);
        graphics.drawString(font, "<", this.backX + 4, this.backY + 2, RED, false);

        // 正文整块（分类、标题、署名、分隔线、正文）一起滚，并且严格裁剪在返回条下面那块区域里。
        // 以前只有正文在滚、还没裁到正文起始线，手指一滑正文就糊到标题上，字叠成一团。
        int top = this.backY + BACK_H + 2;
        int bottom = this.originY + this.contentHeight - 10;
        int viewHeight = Math.max(1, bottom - top);
        int contentHeight = 10 + this.headlineLines.size() * 10 + 1 + 10 + 3
                + this.bodyLines.size() * 10;
        int maxScroll = Math.max(0, contentHeight - viewHeight);
        this.articleScroll = Math.max(0, Math.min(this.articleScroll, maxScroll));
        final int scroll = this.articleScroll;
        final int clipped = Math.max(0, viewHeight);
        canvas.clipped(x, top, width, clipped, () -> {
            int y = top - scroll;
            graphics.drawString(font, clip(font, this.categoryLine, width), x, y, INK_DIM, false);
            y += 10;
            for (String line : this.headlineLines) {
                graphics.drawString(font, clip(font, line, width), x, y, RED, false);
                y += 10;
            }
            y += 1;
            // 记者署名：手机版面窄，也保留这一行，读起来才像报纸而不是系统通知
            graphics.drawString(font, clip(font, this.bylineLine, width), x, y, RED, false);
            y += 10;
            graphics.fill(x, y, x + width, y + 1, RED_LINE);
            y += 3;
            for (String line : this.bodyLines) {
                graphics.drawString(font, line, x, y, INK, false);
                y += 10;
            }
        });
        // 底部这条股价反应固定不滚，盖在正文下面
        graphics.fill(x, this.originY + this.contentHeight - 10, x + width,
                this.originY + this.contentHeight - 9, RED_LINE);
        graphics.drawString(font, clip(font, this.impactLine, width),
                x, this.originY + this.contentHeight - 9,
                this.impactBull ? this.upInk : this.downInk, false);
    }

    private void refreshArticle(NewsSnapshotPayload snapshot, NewsSnapshotPayload.ItemView item, int width) {
        String language = NewsText.language();
        if (this.cachedSnapshot == snapshot && this.cachedSelected == this.selected
                && this.cachedWidth == width && language.equals(this.cachedLanguage)) {
            return;
        }
        this.cachedSnapshot = snapshot;
        this.cachedSelected = this.selected;
        this.cachedWidth = width;
        this.cachedLanguage = language;

        boolean sectorNews = !item.marketWide() && item.companyId().isEmpty()
                && item.sectorId() != null && !item.sectorId().isEmpty();
        String company = item.marketWide()
                ? Component.translatable("news.more_stock_loans.market").getString()
                : sectorNews ? NewsText.sectorName(item.sectorId()) : NewsText.company(item.companyId());
        String sector = sectorNews ? NewsText.sectorName(item.sectorId())
                : item.marketWide() ? "" : NewsText.sector(item.companyId());
        String genre = NewsText.genre(item.eventId());
        this.categoryLine = (genre.isEmpty() ? "" : genre + " · ")
                + (item.marketWide()
                ? Component.translatable("news.more_stock_loans.market").getString()
                : NewsText.category(item.eventId()))
                + (sector.isEmpty() ? "" : " · " + sector)
                + " · " + NewsText.day(item.day());
        String headline = item.marketWide() || sectorNews
                ? NewsText.headline(item.eventId())
                : company + "\uFF1A" + NewsText.headline(item.eventId());
        this.headlineLines = wrap(this.fontOf(), headline, width, 2);
        this.bylineLine = format(
                Component.translatable(genre.isEmpty()
                        ? "gui.more_stock_loans.news.byline"
                        : "gui.more_stock_loans.news.byline_genre").getString(),
                NewsText.reporter(item.marketWide() ? "market" : item.companyId()),
                genre.isEmpty() ? NewsText.category(item.eventId()) : genre);
        this.impactLine = NewsText.percent(item.percentBp()) + "  " + company;
        this.impactBull = item.percentBp() >= 0;

        String lead;
        if (item.marketWide()) {
            lead = format(Component.translatable("news.more_stock_loans.article.lead.market").getString(),
                    NewsText.headline(item.eventId()));
        } else if (sectorNews) {
            lead = format(Component.translatable("news.more_stock_loans.article.lead.sector").getString(),
                    sector, NewsText.headline(item.eventId()));
        } else if ("comment".equals(NewsText.genreId(item.eventId()))) {
            lead = format(Component.translatable("news.more_stock_loans.article.lead.comment").getString(),
                    company, NewsText.headline(item.eventId()));
        } else if ("flash".equals(NewsText.genreId(item.eventId()))) {
            lead = format(Component.translatable("news.more_stock_loans.article.lead.flash").getString(),
                    company, NewsText.headline(item.eventId()));
        } else {
            lead = format(Component.translatable("news.more_stock_loans.article.lead").getString(),
                    company, NewsText.symbol(item.companyId()), NewsText.headline(item.eventId()));
        }
        String detail = NewsText.detail(item.eventId());

        StringBuilder second = new StringBuilder();
        if (item.ceoAfter() != null && !item.ceoAfter().isEmpty()) {
            if (item.ceoBefore() != null && !item.ceoBefore().isEmpty()) {
                second.append(format(
                        Component.translatable("news.more_stock_loans.article.ceo_change").getString(),
                        item.ceoBefore(), item.ceoAfter())).append(' ');
            } else {
                second.append(format(
                        Component.translatable("news.more_stock_loans.article.ceo_new").getString(),
                        item.ceoAfter())).append(' ');
            }
        } else if (item.ceoBefore() != null && !item.ceoBefore().isEmpty()) {
            second.append(format(Component.translatable("news.more_stock_loans.article.ceo_gone").getString(),
                    item.ceoBefore())).append(' ');
        }
        if (item.chainFrom() != null && !item.chainFrom().isEmpty()) {
            second.append(format(Component.translatable("news.more_stock_loans.article.chain").getString(),
                    NewsText.headline(item.chainFrom()))).append(' ');
        }
        String actorLine = NewsText.actor(item.actor());
        if (!actorLine.isEmpty()) {
            second.append(actorLine).append(' ');
        }
        if (!detail.isEmpty()) {
            second.append(detail);
        }

        // 全角空格缩进 + 每段换行，读起来像报纸的排版
        StringBuilder body = new StringBuilder();
        body.append("\u3000\u3000").append(lead);
        if (!second.isEmpty()) {
            body.append("\n\u3000\u3000").append(second.toString().strip());
        }
        String quip = NewsText.quip(item.eventId());
        if (!quip.isEmpty()) {
            body.append("\n\u3000\u3000").append(quip);
        }

        NewsSnapshotPayload.CompanyView companyView = item.marketWide() ? null
                : NewsClientState.company(item.companyId());
        if (companyView != null) {
            String team = companyView.team() == null || companyView.team().isBlank()
                    ? "-" : companyView.team();
            body.append("\n\n").append(Component.translatable("gui.more_stock_loans.news.ceo").getString())
                    .append(' ').append(NewsText.ceo(companyView))
                    .append("   ").append(Component.translatable("gui.more_stock_loans.news.team").getString())
                    .append(' ').append(team);
        }
        this.bodyLines = wrap(this.fontOf(), body.toString(), width, 999);
        this.articleScroll = 0;
        // 这一期已经在手机里摊开了，图标上的小红点跟着消掉
        NewsClientState.markSeen();
    }

    private Font fontOf() {
        return Minecraft.getInstance().font;
    }

    // ------------------------------------------------------------------ 输入

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return false;
        }
        // 「大屏」按钮在报头右上角：列表页和正文页都在，先判它，别被返回条 / 列表行抢走点击
        if (this.bigH > 0 && inside(mouseX, mouseY, this.bigX, this.bigY, this.bigW, this.bigH)) {
            NewsPhoneSwitch.openBigScreen();
            return true;
        }
        if (this.selected >= 0) {
            if (inside(mouseX, mouseY, this.backX, this.backY, this.backW, BACK_H)) {
                this.selected = -1;
                this.articleScroll = 0;
                return true;
            }
            return true;
        }
        List<NewsSnapshotPayload.ItemView> items = visible(NewsClientState.snapshot());
        for (int row = 0; row < this.rowCount; row++) {
            int index = this.rowIndex[row];
            if (index < 0 || index >= items.size()) {
                continue;
            }
            // 先看是不是点在小红叉上：是就删掉自己这一份，不打开文章
            if (inside(mouseX, mouseY, this.crossX[row], this.crossY[row], 8, 10)) {
                NewsArchive.hide(items.get(index).id());
                this.rowCount = 0;
                return true;
            }
            if (inside(mouseX, mouseY, this.originX + 2, this.rowY[row], this.contentWidth - 4, ROW_H)) {
                this.selected = index;
                this.articleScroll = 0;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        return this.scroll(amount);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return this.scroll(scrollY);
    }

    private boolean scroll(double amount) {
        if (this.selected < 0) {
            NewsSnapshotPayload snapshot = NewsClientState.snapshot();
            int size = visible(snapshot).size();
            int maxRows = Math.max(1, (this.contentHeight - HEADER_H - 6) / ROW_H);
            this.listScroll = Math.max(0, Math.min(this.listScroll - (int) Math.signum(amount),
                    Math.max(0, size - maxRows)));
            return true;
        }
        this.articleScroll = Math.max(0, this.articleScroll - (int) (Math.signum(amount) * 10));
        return true;
    }

    @Override
    public boolean onBack() {
        if (this.selected >= 0) {
            this.selected = -1;
            this.articleScroll = 0;
            return true;
        }
        return false;
    }

    @Override
    public void onOpen() {
        NewsClientState.markSeen();
        this.listScroll = 0;
        this.articleScroll = 0;
        if (Minecraft.getInstance().getConnection() != null) {
            ModNetworking.sendToServer(NewsActionPayload.sync());
        }
    }

    @Override
    public boolean capturesKeyboard() {
        // 这一页没有输入框，返回 false 玩家才能用背包键关掉手机
        return false;
    }

    /** 玩家自己删掉的稿子不显示；别人删不删跟这里无关。 */
    private static List<NewsSnapshotPayload.ItemView> visible(NewsSnapshotPayload snapshot) {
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

    private static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseY >= y && mouseX < x + width && mouseY < y + height;
    }

    /** 手机一行放不下时截断并补省略号：比硬切掉半个字好看。 */
    private static String clip(Font font, String text, int width) {
        if (text == null || text.isEmpty() || width <= 0) {
            return "";
        }
        if (font.width(text) <= width) {
            return text;
        }
        String cut = font.plainSubstrByWidth(text, Math.max(0, width - font.width("\u2026")));
        return cut + "\u2026";
    }

    /** 按像素宽度折行（和桌面版报纸同一个算法，手机宽度窄，所以单独按当前宽度排）。 */
    private static List<String> wrap(Font font, String text, int width, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty() || width <= 0) {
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
