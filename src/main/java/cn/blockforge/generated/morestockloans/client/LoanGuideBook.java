package cn.blockforge.generated.morestockloans.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/**
 * 「借钱教程书」：用原版成书界面翻看，内容和主模组的交易所手册同一个做法。
 *
 * <p>教程正文全部写在语言文件 {@code guide.more_stock_loans.page.N.title / .body} 里，
 * 这里只负责把正文按书页宽度折行、切页。以后要改教程，只动语言文件，不用碰代码。
 */
public final class LoanGuideBook {
    /** 最多找这么多段；真正有几段是从语言文件里数出来的。 */
    private static final int MAX_SECTIONS = 32;
    /** 原版书页正文宽度（像素）。 */
    private static final int PAGE_TEXT_WIDTH = 114;
    /** 一页正文最多几行（正文高 128、每行 9，留一行余量）。 */
    private static final int LINES_PER_PAGE = 13;

    private LoanGuideBook() {
    }

    /** 打开教程书（只有客户端才有界面）。 */
    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        List<Component> pages = pages(minecraft.font);
        minecraft.setScreen(new BookViewScreen(new BookViewScreen.BookAccess() {
            @Override
            public int getPageCount() {
                return pages.size();
            }

            @Override
            public FormattedText getPageRaw(int index) {
                return pages.get(index);
            }
        }));
    }

    /** 语言文件里到底写了几段：从 1 开始，断了就停。 */
    private static int sections() {
        int found = 0;
        for (int section = 1; section <= MAX_SECTIONS; section++) {
            if (!hasText(key(section, "title")) || !hasText(key(section, "body"))) {
                break;
            }
            found = section;
        }
        return found;
    }

    private static boolean hasText(String key) {
        String text = Component.translatable(key).getString();
        return !text.isEmpty() && !key.equals(text);
    }

    /**
     * 教程全文，纯文本 —— 给 MCphone 书城的「本地书」用（见 {@code LoanPhoneBooks}）。
     *
     * <p>手机书城只认 {@code mcphone/books/} 下面的 .txt 文件，不认游戏里的翻译键，
     * 所以要把同一份教程按「第 N 章」分好章再写出去：书城的目录是靠这种整行短标题切章的，
     * 不这么写，整本书在目录里只会显示成一段。章节号跟玩家选的界面语言走
     * （中文书用「第一章」，英文书用「Chapter 1」）。
     *
     * <p>内容永远以语言文件为准：{@link #sections()} 数出来几段就写几段，
     * 以后加教程只改语言文件，游戏里的书和书城里的书不会对不上。
     */
    public static String plainText() {
        StringBuilder out = new StringBuilder(4096);
        int sections = sections();
        boolean chinese = currentLanguageCode().startsWith("zh");
        for (int section = 1; section <= sections; section++) {
            String title = Component.translatable(key(section, "title")).getString();
            String body = Component.translatable(key(section, "body")).getString();
            String prefix = chinese
                    ? "第" + chineseNumber(section) + "章 "
                    : "Chapter " + section + " ";
            // 书城切章要求整行标题不超过 40 个字符，超了这一章会被当成正文吞掉。
            // 英文标题本来就长，超了就把标题截一下，别让整章掉出去
            int maxTitle = Math.max(1, 40 - prefix.length());
            if (title.length() > maxTitle) {
                title = title.substring(0, Math.max(1, maxTitle - 1)) + "\u2026";
            }
            out.append(prefix).append(title).append('\n');
            out.append('\n');
            out.append(body).append('\n');
            out.append('\n');
        }
        return out.toString();
    }

    /**
     * 玩家当前选的界面语言，形如 {@code zh_cn} / {@code en_us}。
     * 手机书城那份 txt 也按这个语言写，换语言要重写一次（见 {@code LoanPhoneBooks}）。
     */
    public static String currentLanguageCode() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getLanguageManager() == null) {
            return "";
        }
        return minecraft.getLanguageManager().getSelected();
    }

    /** 1 → 一，11 → 十一，23 → 二十三。教程段数很少，不用管「零」和百位以上。 */
    private static String chineseNumber(int value) {
        String[] digits = {"零", "一", "二", "三", "四", "五", "六", "七", "八", "九"};
        if (value < 10) {
            return digits[value];
        }
        if (value < 20) {
            return "十" + (value % 10 == 0 ? "" : digits[value % 10]);
        }
        if (value < 100) {
            return digits[value / 10] + "十" + (value % 10 == 0 ? "" : digits[value % 10]);
        }
        return Integer.toString(value);
    }

    /** 把所有段落折行、分页，装成原版书页要的格式。 */
    private static List<Component> pages(Font font) {
        List<Component> lines = new ArrayList<>();
        int sections = sections();
        for (int section = 1; section <= sections; section++) {
            if (section > 1) {
                lines.add(Component.literal(""));
            }
            lines.add(Component.translatable(key(section, "title"))
                    .withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_BLUE));
            String body = Component.translatable(key(section, "body")).getString();
            for (String paragraph : body.split("\n", -1)) {
                if (paragraph.isEmpty()) {
                    lines.add(Component.literal(""));
                    continue;
                }
                for (String piece : wrap(font, paragraph)) {
                    lines.add(Component.literal(piece));
                }
            }
        }

        List<Component> pages = new ArrayList<>();
        int cursor = 0;
        while (cursor < lines.size()) {
            while (cursor < lines.size() && lines.get(cursor).getString().isEmpty()) {
                cursor++;
            }
            if (cursor >= lines.size()) {
                break;
            }
            int end = Math.min(lines.size(), cursor + LINES_PER_PAGE);
            MutableComponent page = Component.empty();
            for (int i = cursor; i < end; i++) {
                if (i > cursor) {
                    page.append("\n");
                }
                page.append(lines.get(i));
            }
            pages.add(page);
            cursor = end;
        }
        if (pages.isEmpty()) {
            pages.add(Component.translatable("item.more_stock_loans.loan_guide"));
        }
        return pages;
    }

    /** 按书页宽度折行：中文逐字断，英文尽量在空格处断，不把一个词劈开。 */
    private static List<String> wrap(Font font, String paragraph) {
        List<String> lines = new ArrayList<>();
        String rest = paragraph;
        while (!rest.isEmpty()) {
            if (font.width(rest) <= PAGE_TEXT_WIDTH) {
                lines.add(rest);
                break;
            }
            String head = font.plainSubstrByWidth(rest, PAGE_TEXT_WIDTH);
            if (head.isEmpty()) {
                head = rest.substring(0, rest.offsetByCodePoints(0, 1));
            } else {
                int space = head.lastIndexOf(' ');
                if (space > 0) {
                    head = head.substring(0, space);
                }
            }
            lines.add(head.stripTrailing());
            int next = head.length();
            while (next < rest.length() && rest.charAt(next) == ' ') {
                next++;
            }
            rest = rest.substring(next);
        }
        return lines;
    }

    private static String key(int section, String part) {
        return "guide.more_stock_loans.page." + section + "." + part;
    }
}
