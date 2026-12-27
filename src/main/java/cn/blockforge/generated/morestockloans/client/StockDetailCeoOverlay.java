package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.net.NewsSnapshotPayload;
import cn.blockforge.generated.sharedstockexchange.client.UiTheme;
import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import cn.blockforge.generated.sharedstockexchange.market.Stocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * 在股票详情页的标题行补一句「CEO 某某」。
 *
 * <p>主模组的详情页没有给 CEO 留位置，又不好改它源码，所以这里在它整页画完之后
 * 叠一行小字：公司名右边、价格左边的那块空白，正好放得下。
 *
 * <p>设计坐标要跟主模组的两套排版对齐（宽版 400×260 / 小窗版 300×236），
 * 所以这里把「选哪套排版、缩放多少、居中偏移多少」按同样的公式算一遍。
 * 万一主模组以后改了尺寸，最多是这一行字位置偏一点，不会崩溃——
 * 整个绘制包在 try/catch 里，并且只读客户端快照。
 */
public final class StockDetailCeoOverlay {
    private static final int WIDE_WIDTH = 400;
    private static final int WIDE_HEIGHT = 260;
    private static final int WIDE_NAME_X = 28;
    private static final int WIDE_NAME_Y = 8;
    private static final int WIDE_PRICE_X = 200;
    private static final int TIGHT_WIDTH = 300;
    private static final int TIGHT_HEIGHT = 236;
    private static final int TIGHT_NAME_X = 26;
    private static final int TIGHT_NAME_Y = 6;
    private static final int TIGHT_PRICE_X = 168;

    private StockDetailCeoOverlay() {
    }

    /** 由 Mixin 在 {@code StockDetailScreen.render} 的末尾调用。 */
    public static void draw(Screen screen, int index, GuiGraphics graphics) {
        try {
            if (screen == null || index < 0 || index >= Stocks.ALL.size()) {
                return;
            }
            StockDefinition definition = Stocks.ALL.get(index);
            NewsSnapshotPayload.CompanyView company = NewsClientState.company(definition.id());
            if (company == null) {
                return;
            }
            boolean tight = tightScale(screen.width, screen.height) > wideScale(screen.width, screen.height) + 0.02F;
            int designWidth = tight ? TIGHT_WIDTH : WIDE_WIDTH;
            int designHeight = tight ? TIGHT_HEIGHT : WIDE_HEIGHT;
            int nameX = tight ? TIGHT_NAME_X : WIDE_NAME_X;
            int nameY = tight ? TIGHT_NAME_Y : WIDE_NAME_Y;
            int priceX = tight ? TIGHT_PRICE_X : WIDE_PRICE_X;

            float scale = fitScale(screen.width, screen.height, designWidth, designHeight);
            int offsetX = Math.round(((float) screen.width - (float) designWidth * scale) * 0.5F);
            int offsetY = Math.round(((float) screen.height - (float) designHeight * scale) * 0.5F);

            Font font = Minecraft.getInstance().font;
            String companyName = Component.translatable(Stocks.nameKey(definition.id())).getString();
            String label = "CEO " + NewsText.ceo(company);
            int textX = nameX + font.width(companyName) + 8;
            int maxWidth = priceX - 6 - textX;
            if (maxWidth < 26) {
                return;
            }
            if (font.width(label) > maxWidth) {
                label = font.plainSubstrByWidth(label, Math.max(1, maxWidth - 4)) + "\u2026";
            }
            int color = company.ceo() == null || company.ceo().isBlank()
                    ? UiTheme.palette().warn() : UiTheme.palette().dim();

            graphics.pose().pushPose();
            try {
                graphics.pose().translate((float) offsetX, (float) offsetY, 0.0F);
                graphics.pose().scale(scale, scale, 1.0F);
                graphics.drawString(font, label, textX, nameY, color, false);
            } finally {
                // 就算 drawString 抛异常也要把矩阵弹回去，否则整帧的后续渲染都会错位
                graphics.pose().popPose();
            }
        } catch (Throwable ignored) {
            // 这一行只是锦上添花：算错位置、数据没到，都别影响详情页本身
        }
    }

    private static float wideScale(int width, int height) {
        return fitScale(width, height, WIDE_WIDTH, WIDE_HEIGHT);
    }

    private static float tightScale(int width, int height) {
        return fitScale(width, height, TIGHT_WIDTH, TIGHT_HEIGHT);
    }

    private static float fitScale(int screenWidth, int screenHeight, int designWidth, int designHeight) {
        float fitX = ((float) screenWidth - 4.0F) / (float) designWidth;
        float fitY = ((float) screenHeight - 4.0F) / (float) designHeight;
        return Math.max(0.35F, Math.min(1.0F, Math.min(fitX, fitY)));
    }
}
