package cn.blockforge.generated.morestockloans.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.ArrayList;
import java.util.List;

/**
 * 「股神模式教程书」：用原版成书界面翻看，讲清楚测试模式和股神面板怎么用。
 *
 * <p>和「借钱教程书」（{@link LoanGuideBook}）同一套做法：正文写在语言文件
 * {@code guide.more_stock_loans.god.page.N.title / .body} 里，这里只负责折行、切页。
 * 以后要改教程只动语言文件，不用碰代码。
 *
 * <p>这本书在创造模式物品栏里能拿到，股神面板的「设置」页里也有一个按钮直接翻开，
 * 不用退出面板去找书。
 */
public final class StockGodGuideBook {
    private static final int MAX_SECTIONS = 24;
    private static final int LINES_PER_PAGE = 13;
    private static final int PAGE_TEXT_WIDTH = 114;

    private StockGodGuideBook() {
    }

    public static void open() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.player == null) {
            return;
        }
        try {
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
        } catch (RuntimeException exception) {
            // 书打不开也不该把客户端带崩：它只是个说明文档
            cn.blockforge.generated.morestockloans.MoreStockLoans.LOGGER
                    .warn("[更多炒股] 打开股神模式教程书失败", exception);
        }
    }

    private static String key(int section, String field) {
        return "guide.more_stock_loans.god.page." + section + "." + field;
    }

    private static boolean hasText(String key) {
        String text = Component.translatable(key).getString();
        return !text.isEmpty() && !key.equals(text);
    }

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

    private static List<Component> pages(Font font) {
        List<Component> lines = new ArrayList<>();
        int sections = sections();
        for (int section = 1; section <= sections; section++) {
            if (section > 1) {
                lines.add(Component.literal(""));
            }
            lines.add(Component.translatable(key(section, "title"))
                    .withStyle(ChatFormatting.BOLD, ChatFormatting.DARK_RED));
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
            pages.add(Component.translatable("god.more_stock_loans.guide_fallback"));
        }
        return pages;
    }

    /** 按书页宽度折行（和「借钱教程书」同一套做法，英文优先在空格处断开）。 */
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
}
