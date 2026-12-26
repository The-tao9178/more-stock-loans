package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.market.LogoStyle;
import net.minecraft.client.gui.GuiGraphics;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * 新上市公司的图标：不打图片、不占资源包，直接在界面上用代码画出来。
 *
 * <p>现在的画法分两层：
 * <ol>
 *   <li><b>风格系统</b>（{@link LogoStyle}）：每家公司在上市那一刻摸一次奖，抽中一套「配色 +
 *       形状 + 徽记」，存在公司档案里不再变化。画的时候先按形状铺出带渐变、高光、阴影和
 *       1~2 像素外描边的底板，再把行业徽记（芯片、齿轮、麦穗、闪电……）画在正中间当主体；</li>
 *   <li><b>原生成方案</b>（{@link #drawLegacy}）：最早那套「圆角方块 + 几何图案」保底，
 *       风格库万一没取到就直接画回几何图案。</li>
 * </ol>
 *
 * <p>图标上<b>不再写公司代码/首字母</b>：右下角挂两个字母看着像没加载完的占位图，
 * 现在只留形状 + 徽记本身。
 *
 * <p>为什么不用图片：公司是随机生成、随时上市退市的，不可能为每家准备一张图；
 * 而随机抽图又会让「重开一局图标全变」。用代码画，同一个代码在任何存档、任何机器上
 * 都是同一个徽标，还省掉一堆贴图。
 *
 * <p>所有绘制都在 {@code size × size} 的方框里；不碰字体，也不抛异常。
 */
public final class DynamicLogoRenderer {
    /** 徽记位图：8×8 像素画，'#' 用徽记亮色，'o' 用高光色，'.' 空白。 */
    private static final Map<LogoStyle.Emblem, String[]> EMBLEMS = buildEmblems();

    private DynamicLogoRenderer() {
    }

    /**
     * 旧调用的入口：没传风格下标时按股票代码算一个固定下标（同一家永远同一套风格）。
     */
    public static void draw(GuiGraphics graphics, String symbol, String sectorId, int x, int y, int size) {
        draw(graphics, symbol, sectorId, -1, x, y, size);
    }

    /**
     * 在 {@code (x, y)} 画一个 {@code size × size} 的公司徽标。
     *
     * @param symbol     股票代码（只用来给老存档算一个固定风格，不再画到图标上）
     * @param sectorId   行业：决定用哪个风格池
     * @param styleIndex 上市时抽中的风格下标；小于 0 表示老存档没存，按代码算一个固定的
     */
    public static void draw(GuiGraphics graphics, String symbol, String sectorId, int styleIndex,
                            int x, int y, int size) {
        if (graphics == null || size < 6) {
            return;
        }
        String code = (symbol == null ? "" : symbol).toUpperCase(Locale.ROOT);
        try {
            int index = styleIndex >= 0
                    ? styleIndex
                    : LogoStyle.stableIndex(code.isEmpty() ? (sectorId == null ? "zz" : sectorId) : code,
                            sectorId);
            LogoStyle.Scheme scheme = LogoStyle.scheme(sectorId, index);
            drawStyled(graphics, scheme, x, y, size);
        } catch (RuntimeException exception) {
            // 风格系统出点什么问题也绝不空着或崩界面：退回最早那套画法
            drawLegacy(graphics, symbol, sectorId, x, y, size);
        }
    }

    // ------------------------------------------------------------------ 风格系统

    private static void drawStyled(GuiGraphics graphics, LogoStyle.Scheme scheme,
                                   int x, int y, int size) {
        int outlineWidth = size >= 24 ? 2 : 1;
        int topColor = blend(scheme.main(), scheme.light(), 0.22F);
        int bottomColor = blend(scheme.main(), scheme.dark(), 0.55F);
        // 底板花纹：同一套配色 + 形状按稳定哈希挑一种底纹，让「后面的形状」不那么单调
        // （共 8 种：纯渐变 / 斜纹 / 圆点 / 横带 / 棋盘 / 斜切角 / 竖纹 / 圆环）
        int motif = Math.floorMod(scheme.paletteKey().hashCode() * 31 + scheme.shape().ordinal(), 8);

        // 1. 底板：逐行画出形状（外描边 + 渐变 + 左上高光 / 右下阴影 + 底纹）
        int[] span = new int[2];
        for (int dy = 0; dy < size; dy++) {
            if (!rowSpan(scheme.shape(), dy, size, span)) {
                continue;
            }
            int left = x + span[0];
            int right = x + span[1];
            float t = (float) dy / (float) Math.max(1, size - 1);
            int rowColor = blend(topColor, bottomColor, t);

            boolean edgeRow = dy < outlineWidth || dy >= size - outlineWidth;
            if (edgeRow) {
                // 最上 / 最下一行就是描边
                graphics.fill(left, y + dy, right, y + dy + 1, scheme.outline());
                continue;
            }
            int innerLeft = left + outlineWidth;
            int innerRight = right - outlineWidth;
            if (innerRight <= innerLeft) {
                graphics.fill(left, y + dy, right, y + dy + 1, scheme.outline());
                continue;
            }
            // 左右两条竖描边
            graphics.fill(left, y + dy, innerLeft, y + dy + 1, scheme.outline());
            graphics.fill(innerRight, y + dy, right, y + dy + 1, scheme.outline());
            // 底板主色
            graphics.fill(innerLeft, y + dy, innerRight, y + dy + 1, rowColor);
            // 底纹：只在够大的图标上画，小图标保持干净
            if (motif != 0 && size >= 14 && innerRight - innerLeft >= 4) {
                int patternColor = blend(rowColor, scheme.accent(), 0.20F);
                for (int px = innerLeft; px < innerRight; px++) {
                    if (motifAt(motif, px - x, dy, size)) {
                        graphics.fill(px, y + dy, px + 1, y + dy + 1, patternColor);
                    }
                }
            }
            // 左上一道高光、右下一道阴影，做出立体感
            if (innerRight - innerLeft >= 4) {
                graphics.fill(innerLeft, y + dy, innerLeft + 1, y + dy + 1,
                        blend(rowColor, scheme.light(), 0.45F));
                graphics.fill(innerRight - 1, y + dy, innerRight, y + dy + 1,
                        blend(rowColor, 0xFF000000, 0.35F));
            }
        }

        // 双层边框：里面再描一圈细亮边
        if ((scheme.shape() == LogoStyle.Shape.DOUBLE_FRAME
                || scheme.shape() == LogoStyle.Shape.DOUBLE_RING) && size >= 14) {
            int inset = outlineWidth + 2;
            if (size - inset * 2 >= 4) {
                graphics.renderOutline(x + inset, y + inset, size - inset * 2, size - inset * 2,
                        blend(scheme.light(), scheme.main(), 0.25F));
            }
        }

        if (size < 12) {
            // 太小的图标塞不下徽记：只保留底板，勉强放一个点
            if (size >= 8) {
                graphics.fill(x + size / 2 - 1, y + size / 2 - 1, x + size / 2 + 1, y + size / 2 + 1,
                        scheme.accent());
            }
            return;
        }

        // 2. 徽记（图标主体，占中间大半）
        drawEmblem(graphics, scheme, x, y, size);
    }

    /** 底纹判定：{@code dx}/{@code dy} 是相对图标左上角的像素坐标。8 种花纹各不相同。 */
    private static boolean motifAt(int motif, int dx, int dy, int size) {
        switch (motif) {
            case 1 -> {
                return (dx + dy) % 8 < 2;
            }
            case 2 -> {
                return dx % 6 == 3 && dy % 6 == 3;
            }
            case 3 -> {
                int band = Math.max(2, size / 6);
                return Math.abs(dy - size / 2) <= band / 2;
            }
            case 4 -> {
                return ((dx / 4) + (dy / 4)) % 2 == 0;
            }
            case 5 -> {
                return dx + dy < size * 2 / 5;
            }
            case 6 -> {
                return dx % 7 < 2;
            }
            case 7 -> {
                double cx = dx + 0.5D - size * 0.5D;
                double cy = dy + 0.5D - size * 0.5D;
                double dist = Math.sqrt(cx * cx + cy * cy);
                double r = size * 0.31D;
                return dist >= r - size * 0.05D && dist <= r + size * 0.05D;
            }
            default -> {
                return false;
            }
        }
    }

    /**
     * 某一行的形状左右边界（相对图标左上角，左闭右开），写进调用方给的 {@code out[0..1]}，
     * 返回这一行在不在形状里。每帧要画好几个徽标，这里不新建数组省点垃圾。
     * 形状都是凸的，所以每一行就是一个连续的区间。
     */
    private static boolean rowSpan(LogoStyle.Shape shape, int dy, int size, int[] out) {
        double ny = ((dy + 0.5D) / (double) size) * 2.0D - 1.0D;
        int first = -1;
        int last = -1;
        for (int dx = 0; dx < size; dx++) {
            double nx = ((dx + 0.5D) / (double) size) * 2.0D - 1.0D;
            if (inside(shape, nx, ny)) {
                if (first < 0) {
                    first = dx;
                }
                last = dx;
            }
        }
        if (first < 0) {
            return false;
        }
        out[0] = first;
        out[1] = last + 1;
        return true;
    }

    private static boolean inside(LogoStyle.Shape shape, double nx, double ny) {
        double ax = Math.abs(nx);
        double ay = Math.abs(ny);
        switch (shape) {
            case ROUNDED, DOUBLE_FRAME -> {
                // 圆角方：四角切圆
                double r = 0.52D;
                if (ax <= 1.0D - r || ay <= 1.0D - r) {
                    return ax <= 1.0D && ay <= 1.0D;
                }
                double cx = ax - (1.0D - r);
                double cy = ay - (1.0D - r);
                return cx * cx + cy * cy <= r * r;
            }
            case CIRCLE, CIRCLE_BADGE, DOUBLE_RING, SUN -> {
                double r = shape == LogoStyle.Shape.SUN ? 0.88D : 1.0D;
                return ax * ax + ay * ay <= r * r;
            }
            case HEXAGON -> {
                // 上下削角的六边形
                return ax <= 1.0D && ax * 0.55D + ay <= 1.0D;
            }
            case OCTAGON, CHIP_SQUARE -> {
                // 四角削平的八边形
                return ax <= 1.0D && ay <= 1.0D && ax + ay <= 1.55D;
            }
            case SHIELD -> {
                // 盾牌：上面方、下面收成尖
                if (ay > 1.0D) {
                    return false;
                }
                double taper = Math.pow(Math.max(0.0D, ny), 1.8D) * 0.92D;
                return ax <= 1.0D - taper;
            }
            case CAR_SHIELD -> {
                // 车标盾：上沿削两个角，下沿收尖
                if (ay > 1.0D) {
                    return false;
                }
                double taper = Math.pow(Math.max(0.0D, ny), 1.6D) * 0.85D;
                double topCut = Math.max(0.0D, -ny - 0.35D) * 0.55D;
                return ax <= 1.0D - taper - topCut;
            }
            case MINER_BADGE -> {
                // 矿工徽章：圆角八边形
                return ax <= 1.0D && ay <= 1.0D && ax * ax + ay * ay <= 1.32D;
            }
            case DIAMOND -> {
                return ax + ay <= 1.05D;
            }
            case DOUBLE_DIAMOND -> {
                // 双菱形：把四个尖角稍微削圆
                return ax + ay <= 1.05D && ax * ax + ay * ay <= 1.05D;
            }
            case ROUNDED_DIAMOND -> {
                return ax + ay <= 1.05D && ax * ax + ay * ay <= 0.98D;
            }
            case SLANT -> {
                // 斜切块：左右边斜着切
                return ax <= 0.95D && Math.abs(nx - ny * 0.28D) <= 0.78D;
            }
            case TRIANGLE -> {
                // 三角警示框：上面尖、下面宽
                return ny >= -1.0D && ny <= 1.0D && ax <= Math.min(1.0D, (ny + 1.0D) * 0.55D);
            }
            case CAPSULE -> {
                // 胶囊形：竖着的圆角长条
                if (ay > 1.0D || ax > 0.82D) {
                    return false;
                }
                if (ay <= 0.48D || ax <= 0.27D) {
                    return true;
                }
                double dx = ax - 0.27D;
                double dy = ay - 0.48D;
                return dx * dx + dy * dy <= 0.55D * 0.55D;
            }
            case CUT_RECT -> {
                // 切角矩形
                return ax <= 1.0D && ay <= 1.0D && ax + ay <= 1.72D;
            }
            case CLOUD -> {
                // 云形框：三个圆叠出云朵轮廓
                if (ay > 0.68D || ax > 1.0D) {
                    return false;
                }
                if (ay > 0.08D && ax <= 0.85D) {
                    return true;
                }
                return (ax - 0.40D) * (ax - 0.40D) + (ay - 0.05D) * (ay - 0.05D) <= 0.36D
                        || (ax + 0.40D) * (ax + 0.40D) + (ay - 0.05D) * (ay - 0.05D) <= 0.36D
                        || ax * ax + (ay + 0.30D) * (ay + 0.30D) <= 0.42D;
            }
            case SQUARE -> {
                return ax <= 1.0D && ay <= 1.0D;
            }
            case TRAPEZOID -> {
                // 上窄下宽
                double half = 0.58D + 0.42D * Math.max(0.0D, Math.min(1.0D, (ny + 1.0D) * 0.5D));
                return ay <= 1.0D && ax <= half;
            }
            case INV_TRAPEZOID -> {
                // 上宽下窄
                double half = 1.0D - 0.42D * Math.max(0.0D, Math.min(1.0D, (ny + 1.0D) * 0.5D));
                return ay <= 1.0D && ax <= half;
            }
            case SWALLOWTAIL -> {
                // 燕尾形：下沿两侧向内收
                return ay <= 1.0D && ax <= 1.0D - Math.max(0.0D, ny - 0.15D) * 0.62D;
            }
            case ARCH -> {
                // 拱门形：上半圆 + 下半直边
                if (ay > 1.0D) {
                    return false;
                }
                if (ny < 0.0D) {
                    return ax * ax + ny * ny <= 1.0D;
                }
                return ax <= 1.0D;
            }
            case STEP -> {
                // 阶梯形：越往下越宽
                double half = 0.68D + 0.16D * Math.floor((ny + 1.0D) / 0.5D) * 0.5D;
                return ay <= 1.0D && ax <= Math.min(1.0D, half);
            }
            case BOOKMARK -> {
                // 书签形：下沿内收
                return ay <= 1.0D && ax <= 1.0D - Math.max(0.0D, ny) * 0.36D;
            }
            case TICKET -> {
                // 票券形：横向宽票，四角削一点
                return ax <= 1.0D && ay <= 0.88D && ax + ay * 0.25D <= 1.12D;
            }
            case QUATREFOIL, APPLE -> {
                // 四叶框 / 苹果轮廓：圆润的团形，四角稍收
                return ax <= 1.0D && ay <= 1.0D && ax + ay <= 1.55D && ax * ax + ay * ay <= 1.15D;
            }
            case LEAF, LEAF_SHIELD -> {
                // 叶片形：上下收尖、侧边圆弧
                return ax * ax * 1.35D + ay * ay <= 1.0D && ax + ay * 0.55D <= 0.98D;
            }
            case DROP -> {
                // 水滴形：上面尖、下面圆
                if (ay > 1.0D) {
                    return false;
                }
                if (ny < 0.0D) {
                    return ax <= (ny + 1.0D) * 0.58D;
                }
                return ax * ax + (ny - 0.25D) * (ny - 0.25D) <= 0.75D * 0.75D;
            }
            case TAG -> {
                // 吊牌形：上边削出斜角
                return ax <= 1.0D && ay <= 1.0D && (ny > -0.35D || ax + (-ny - 0.35D) <= 1.0D);
            }
            case FAN -> {
                // 扇形：上宽下窄
                return ay <= 1.0D && ax <= 1.0D - Math.max(0.0D, ny) * 0.58D;
            }
            case BOOK -> {
                // 书本矩形：略微横宽
                return ax <= 1.0D && ay <= 0.92D;
            }
            case WING -> {
                // 机翼梯形：左上到右下
                return ax <= 1.0D && ay <= 1.0D && ny <= 0.65D + nx * 0.55D;
            }
            case WAVE -> {
                // 方波框：顶部窄一点
                return ay <= 1.0D && ax <= (ny < -0.35D ? 0.76D : 1.0D);
            }
            case PENTAGON -> {
                // 圆角五边形：上面收成屋顶
                if (ay > 1.0D) {
                    return false;
                }
                if (ny < -0.55D) {
                    return ax <= Math.min(1.0D, (ny + 1.35D) * 1.15D);
                }
                return ax <= 1.0D;
            }
            case BAG -> {
                // 购物袋：下宽上略窄
                return ay <= 1.0D && ax <= 0.86D + Math.max(0.0D, ny) * 0.14D;
            }
            case CROSS -> {
                // 十字框：横竖两臂
                return ay <= 0.34D || ax <= 0.34D;
            }
            case ARROW -> {
                // 箭头块：左边是箭杆，右边收成箭头
                double leftBound = ay > 0.55D ? 0.2D : -1.0D;
                double rightBound = 0.2D + 0.8D * Math.max(0.0D, 1.0D - ay);
                return ay <= 1.0D && nx >= leftBound && nx <= rightBound;
            }
            case GEAR -> {
                // 齿轮轮廓块：圆盘加四个方齿
                return ax * ax + ay * ay <= 0.78D * 0.78D
                        || ((ay <= 0.25D && ax <= 1.0D) || (ax <= 0.25D && ay <= 1.0D));
            }
            case STAR -> {
                // 星形边框：四个尖角
                return Math.sqrt(ax) + Math.sqrt(ay) <= 1.05D;
            }
            default -> {
                return ax <= 1.0D && ay <= 1.0D;
            }
        }
    }

    /** 画行业徽记：先画一层右下偏移的暗影，再画亮色主体，保证小尺寸下也看得清。 */
    private static void drawEmblem(GuiGraphics graphics, LogoStyle.Scheme scheme, int x, int y, int size) {
        String[] bitmap = EMBLEMS.get(scheme.emblem());
        if (bitmap == null) {
            return;
        }
        // 大预览（64px）时把徽记放大到 5 倍，小图标仍用 1~3 倍，避免糊成一团或小得看不见
        int scale = size >= 48 ? 5 : size >= 36 ? 4 : size >= 26 ? 3 : size >= 20 ? 2 : 1;
        scale = Math.max(1, Math.min(6, Math.min(scale, (size - 4) / 8)));
        int drawn = 8 * scale;
        int originX = x + (size - drawn) / 2;
        int originY = y + (size - drawn) / 2;
        // 上面窄的形状（盾牌、三角、水滴、拱门、叶片、五边形等）把徽记整体往下挪一点
        if (scheme.shape() == LogoStyle.Shape.TRIANGLE || scheme.shape() == LogoStyle.Shape.SHIELD
                || scheme.shape() == LogoStyle.Shape.CAR_SHIELD || scheme.shape() == LogoStyle.Shape.DROP
                || scheme.shape() == LogoStyle.Shape.ARCH || scheme.shape() == LogoStyle.Shape.LEAF
                || scheme.shape() == LogoStyle.Shape.LEAF_SHIELD || scheme.shape() == LogoStyle.Shape.PENTAGON
                || scheme.shape() == LogoStyle.Shape.WING || scheme.shape() == LogoStyle.Shape.TRAPEZOID) {
            originY += Math.max(1, scale);
        }
        // 暗影
        drawBitmap(graphics, bitmap, originX + scale, originY + scale, scale,
                withAlpha(scheme.outline(), 0xB0), withAlpha(scheme.outline(), 0xB0), true);
        // 主体
        drawBitmap(graphics, bitmap, originX, originY, scale, scheme.accent(), scheme.light(), false);
    }

    /**
     * 把 8×8 位图按 scale 放大画出来。
     *
     * @param shadowOnly true 时所有非空白格子都画成同一种暗影色
     */
    private static void drawBitmap(GuiGraphics graphics, String[] bitmap, int originX, int originY,
                                   int scale, int accent, int highlight, boolean shadowOnly) {
        for (int row = 0; row < bitmap.length && row < 8; row++) {
            String line = bitmap[row];
            int col = 0;
            while (col < line.length() && col < 8) {
                char cell = line.charAt(col);
                if (cell == '.') {
                    col++;
                    continue;
                }
                // 同一行里连续一样的格子合成一次 fill
                int runStart = col;
                col++;
                while (col < line.length() && col < 8 && line.charAt(col) == cell) {
                    col++;
                }
                int color = shadowOnly ? accent : (cell == 'o' ? highlight : accent);
                graphics.fill(originX + runStart * scale, originY + row * scale,
                        originX + col * scale, originY + (row + 1) * scale, color);
            }
        }
    }

    // ------------------------------------------------------------------ 风格库位图

    private static Map<LogoStyle.Emblem, String[]> buildEmblems() {
        Map<LogoStyle.Emblem, String[]> map = new EnumMap<>(LogoStyle.Emblem.class);
        map.put(LogoStyle.Emblem.CHIP, new String[]{
                "..#..#..",
                ".######.",
                "##....##",
                ".#.##.#.",
                ".#.##.#.",
                "##....##",
                ".######.",
                "..#..#.."});
        map.put(LogoStyle.Emblem.LINE, new String[]{
                "........",
                "......oo",
                ".....#..",
                "....#...",
                "..#.....",
                ".#......",
                ".#.....#",
                "........"});
        map.put(LogoStyle.Emblem.NODES, new String[]{
                "........",
                ".#....#.",
                "..#..#..",
                "...##...",
                "...##...",
                "..#..#..",
                ".#....#.",
                "........"});
        map.put(LogoStyle.Emblem.SIGNAL, new String[]{
                "........",
                ".#...#..",
                "..#.#...",
                "...##...",
                "..####..",
                ".#....#.",
                "........",
                "........"});
        map.put(LogoStyle.Emblem.DATA, new String[]{
                "........",
                ".######.",
                ".#....#.",
                ".#.##.#.",
                ".#.##.#.",
                ".#....#.",
                ".######.",
                "........"});
        map.put(LogoStyle.Emblem.RACK, new String[]{
                "........",
                ".######.",
                ".#.##.#.",
                ".#.##.#.",
                ".#.##.#.",
                ".#.##.#.",
                ".######.",
                "........"});
        map.put(LogoStyle.Emblem.CODE, new String[]{
                "........",
                "..##.##.",
                ".#....#.",
                ".#......",
                ".#......",
                ".#....#.",
                "..##.##.",
                "........"});
        map.put(LogoStyle.Emblem.DRONE, new String[]{
                "...#....",
                ".#...#..",
                "...##...",
                "..####..",
                ".#.##.#.",
                "........",
                ".#....#.",
                "........"});
        map.put(LogoStyle.Emblem.ANTENNA, new String[]{
                "...#....",
                "..#.#...",
                "...#....",
                ".#.#.#..",
                "...#....",
                "..#.#...",
                "..#.#...",
                "........"});
        map.put(LogoStyle.Emblem.RAM, new String[]{
                "........",
                ".#.#.#.#",
                ".######.",
                ".#....#.",
                ".#....#.",
                ".######.",
                ".#.#.#.#",
                "........"});
        map.put(LogoStyle.Emblem.GEAR, new String[]{
                "..#..#..",
                ".######.",
                "##.##.##",
                ".#....#.",
                ".#....#.",
                "##.##.##",
                ".######.",
                "..#..#.."});
        map.put(LogoStyle.Emblem.ANVIL, new String[]{
                "........",
                "########",
                ".######.",
                "..####..",
                "...##...",
                "...##...",
                "..####..",
                "........"});
        map.put(LogoStyle.Emblem.BRICKS, new String[]{
                "........",
                "###.###.",
                "###.###.",
                "........",
                "#.###.##",
                "#.###.##",
                "........",
                "........"});
        map.put(LogoStyle.Emblem.CRANE, new String[]{
                "...###..",
                "......#.",
                "......#.",
                ".....##.",
                "....#...",
                "...#....",
                "########",
                "........"});
        map.put(LogoStyle.Emblem.HELMET, new String[]{
                "........",
                "..####..",
                ".######.",
                ".#....#.",
                ".#....#.",
                ".#....#.",
                "#......#",
                "........"});
        map.put(LogoStyle.Emblem.WRENCH, new String[]{
                "........",
                "..###...",
                ".#...#..",
                "..#.....",
                "...#....",
                "..#.#..#",
                ".#...#..",
                "........"});
        map.put(LogoStyle.Emblem.BEAM, new String[]{
                "........",
                "########",
                ".#....#.",
                "..#..#..",
                "...#....",
                "..#..#..",
                ".#....#.",
                "........"});
        map.put(LogoStyle.Emblem.HOOK, new String[]{
                ".....##.",
                ".......#",
                ".......#",
                ".....#.#",
                "....#...",
                "....#...",
                "....#...",
                ".####..."});
        map.put(LogoStyle.Emblem.ROLLER, new String[]{
                "........",
                "..####..",
                "..#..#..",
                "..#..#..",
                "..####..",
                "....#...",
                ".#..#...",
                "..##...."});
        map.put(LogoStyle.Emblem.RULER, new String[]{
                "........",
                "#######.",
                "#.#.#.#.",
                "#.#.#.#.",
                "#.#.#.#.",
                "#.#.#.#.",
                "#######.",
                "........"});
        map.put(LogoStyle.Emblem.CHART, new String[]{
                "........",
                "......#.",
                "......#.",
                "...#..#.",
                "...#..#.",
                ".#.#..#.",
                ".#.#..#.",
                "........"});
        map.put(LogoStyle.Emblem.CURRENCY, new String[]{
                "..#...#.",
                "...#.#..",
                "..###...",
                "...#....",
                "...#....",
                "...#....",
                "...o....",
                "........"});
        map.put(LogoStyle.Emblem.BUILDING, new String[]{
                "...#....",
                "..###...",
                "..#.#...",
                ".#.#.#..",
                ".#.#.#..",
                "#..#..#.",
                "#..#..#.",
                "........"});
        map.put(LogoStyle.Emblem.SCALE, new String[]{
                "...#....",
                ".......#",
                ".#####..",
                ".#...#..",
                "#..#..#.",
                "...#....",
                "...#....",
                "..#.#..."});
        map.put(LogoStyle.Emblem.KEY, new String[]{
                "........",
                "..###...",
                ".#...#..",
                "..#.....",
                "...#....",
                "....###.",
                "....#.#.",
                "....###."});
        map.put(LogoStyle.Emblem.COINS, new String[]{
                "........",
                "..###...",
                ".#...#..",
                "..###...",
                ".#...#..",
                "..###...",
                ".#...#..",
                "........"});
        map.put(LogoStyle.Emblem.SAFE, new String[]{
                "........",
                ".#####..",
                ".#...#..",
                ".#.#.#..",
                ".#...#..",
                ".#.#.#..",
                ".#####..",
                "........"});
        map.put(LogoStyle.Emblem.CANDLE, new String[]{
                "...#....",
                "...#....",
                "..###...",
                "..#.#...",
                "..#.#...",
                "..###...",
                "...#....",
                "........"});
        map.put(LogoStyle.Emblem.GLOBE, new String[]{
                "........",
                "..###...",
                ".#...#..",
                ".#.#.#..",
                ".#...#..",
                "..#.#...",
                "...###..",
                "........"});
        map.put(LogoStyle.Emblem.SCROLL, new String[]{
                "........",
                ".######.",
                ".#....#.",
                ".#....#.",
                ".#....#.",
                ".#....#.",
                ".######.",
                "........"});
        map.put(LogoStyle.Emblem.STAR, new String[]{
                "...##...",
                "...##...",
                ".######.",
                "..####..",
                "..####..",
                ".##..##.",
                "........",
                "........"});
        map.put(LogoStyle.Emblem.PLAY, new String[]{
                "........",
                ".##.....",
                ".####...",
                ".######.",
                ".######.",
                ".####...",
                ".##.....",
                "........"});
        map.put(LogoStyle.Emblem.FILM, new String[]{
                "#.#.#.#.",
                "........",
                "########",
                "#......#",
                "#.#..#.#",
                "#......#",
                "########",
                "#.#.#.#."});
        map.put(LogoStyle.Emblem.MIC, new String[]{
                "........",
                "..###...",
                "..###...",
                "..###...",
                "...###..",
                "....###.",
                ".....#..",
                "........"});
        map.put(LogoStyle.Emblem.APERTURE, new String[]{
                "........",
                "..####..",
                ".#....#.",
                ".#.##.#.",
                ".#.##.#.",
                ".#....#.",
                "..####..",
                "........"});
        map.put(LogoStyle.Emblem.CLAPPER, new String[]{
                "........",
                "###.#.#.",
                ".#.#.#.#",
                ".#.#.#..",
                ".#.#.#.#",
                ".#.#.#..",
                "........",
                "........"});
        map.put(LogoStyle.Emblem.TOWER, new String[]{
                "..#..#..",
                "..#..#..",
                "..#..#..",
                ".#.##.#.",
                "...#....",
                "...#....",
                "...#....",
                "........"});
        map.put(LogoStyle.Emblem.HEADPHONE, new String[]{
                "........",
                "..####..",
                ".#....#.",
                ".#....#.",
                "#......#",
                "#......#",
                "........",
                "........"});
        map.put(LogoStyle.Emblem.SPOTLIGHT, new String[]{
                "........",
                "...###..",
                ".....#..",
                "....#...",
                "...#....",
                "..#.....",
                ".####...",
                "..##...."});
        map.put(LogoStyle.Emblem.SPEECH, new String[]{
                "........",
                ".######.",
                ".#....#.",
                ".#.#..#.",
                ".#....#.",
                ".#....#.",
                ".######.",
                "........"});
        map.put(LogoStyle.Emblem.LEAF, new String[]{
                "........",
                ".....##.",
                "...####.",
                "..#.##..",
                ".#.##...",
                ".##.....",
                ".#......",
                "........"});
        map.put(LogoStyle.Emblem.WHEAT, new String[]{
                "...#....",
                "..#.#...",
                "...#.#..",
                "..#.#...",
                ".#.#....",
                "..#.....",
                ".#......",
                "........"});
        map.put(LogoStyle.Emblem.BARN, new String[]{
                "........",
                "..####..",
                ".######.",
                ".#....#.",
                ".#....#.",
                ".######.",
                ".#....#.",
                "........"});
        map.put(LogoStyle.Emblem.DROPLET, new String[]{
                "...#....",
                "...#....",
                "..###...",
                ".#####..",
                ".#####..",
                ".#####..",
                "..###...",
                "........"});
        map.put(LogoStyle.Emblem.BOWL, new String[]{
                "........",
                ".######.",
                ".#.##.#.",
                ".#....#.",
                ".#....#.",
                "..####..",
                "...##...",
                "........"});
        map.put(LogoStyle.Emblem.FRUIT, new String[]{
                "....##..",
                "...####.",
                "..######",
                "..######",
                "..######",
                "...####.",
                "....##..",
                "........"});
        map.put(LogoStyle.Emblem.SPROUT, new String[]{
                "...#....",
                "....#...",
                "....##..",
                "..###...",
                "...#....",
                "...#....",
                "...#....",
                "........"});
        map.put(LogoStyle.Emblem.BARREL, new String[]{
                "........",
                ".#####..",
                ".#.#.#..",
                ".#.#.#..",
                ".#####..",
                ".#.#.#..",
                ".#.#.#..",
                "........"});
        map.put(LogoStyle.Emblem.NET, new String[]{
                "........",
                "#.#.#.#.",
                ".#.#.#.#",
                "#.#.#.#.",
                ".#.#.#.#",
                "#.#.#.#.",
                "........",
                "........"});
        map.put(LogoStyle.Emblem.HIVE, new String[]{
                "........",
                "..##....",
                ".####...",
                ".#..#...",
                ".####...",
                ".#..#...",
                "..##....",
                "........"});
        map.put(LogoStyle.Emblem.ARROW, new String[]{
                "........",
                ".....#..",
                "......#.",
                "########",
                "########",
                "......#.",
                ".....#..",
                "........"});
        map.put(LogoStyle.Emblem.CRATE, new String[]{
                "........",
                "########",
                "#......#",
                "#.#..#.#",
                "#......#",
                "#.#..#.#",
                "########",
                "........"});
        map.put(LogoStyle.Emblem.TRUCK, new String[]{
                "........",
                ".####...",
                ".#..#...",
                ".#..####",
                ".#..#..#",
                ".#######",
                "..#...#.",
                "........"});
        map.put(LogoStyle.Emblem.COMPASS, new String[]{
                "........",
                "..###...",
                ".#...#..",
                ".#.#.#..",
                ".#.#.#..",
                ".#...#..",
                "..###...",
                "........"});
        map.put(LogoStyle.Emblem.ROUTE, new String[]{
                ".#......",
                ".##.....",
                "..##....",
                "...##...",
                "....##..",
                ".....##.",
                "......##",
                "........"});
        map.put(LogoStyle.Emblem.ANCHOR, new String[]{
                "..####..",
                "....#...",
                ".#..#.#.",
                ".#..#.#.",
                ".#..#.#.",
                "..#.#...",
                "...###..",
                "........"});
        map.put(LogoStyle.Emblem.CONTAINER, new String[]{
                "........",
                "#######.",
                "#.....#.",
                "#.#.#.#.",
                "#.....#.",
                "#.#.#.#.",
                "#######.",
                "........"});
        map.put(LogoStyle.Emblem.TIRE, new String[]{
                "........",
                "..###...",
                ".#...#..",
                ".#.#.#..",
                ".#.#.#..",
                ".#...#..",
                "..###...",
                "........"});
        map.put(LogoStyle.Emblem.SIGNPOST, new String[]{
                "........",
                "#######.",
                "...#....",
                "...#....",
                ".#...#..",
                ".#...#..",
                "...#....",
                "...#...."});
        map.put(LogoStyle.Emblem.PACKAGE, new String[]{
                "........",
                "#######.",
                "#..#..#.",
                ".#.#.#..",
                "..#.#...",
                ".#.#.#..",
                "#######.",
                "........"});
        map.put(LogoStyle.Emblem.LIGHTNING, new String[]{
                "....##..",
                "...##...",
                "..##....",
                ".######.",
                ".....##.",
                "....##..",
                "...##...",
                "........"});
        map.put(LogoStyle.Emblem.CRYSTAL, new String[]{
                "...#....",
                "..###...",
                ".#.#.#..",
                ".#.#.#..",
                "..###...",
                "...#....",
                "........",
                "........"});
        map.put(LogoStyle.Emblem.FLAME, new String[]{
                "...#....",
                "..##....",
                "..###...",
                ".##.##..",
                ".##.##..",
                "..###...",
                "...#....",
                "........"});
        map.put(LogoStyle.Emblem.PICKAXE, new String[]{
                "........",
                ".###...#",
                ".#..#..#",
                "......#.",
                ".....#..",
                "....#...",
                "...#....",
                "..#....."});
        map.put(LogoStyle.Emblem.COAL, new String[]{
                "........",
                ".#####..",
                ".#.##.#.",
                ".#...##.",
                ".#.##.#.",
                ".#####..",
                "........",
                "........"});
        map.put(LogoStyle.Emblem.DERRICK, new String[]{
                "....#...",
                "....#...",
                "...#.#..",
                "...#.#..",
                "..#...#.",
                "..#...#.",
                ".#.....#",
                "........"});
        map.put(LogoStyle.Emblem.MINECART, new String[]{
                "........",
                ".#####..",
                ".#...#..",
                ".#...#..",
                ".#######",
                "..#.#...",
                ".#...#..",
                "........"});
        map.put(LogoStyle.Emblem.ORE, new String[]{
                "........",
                "..##....",
                ".####...",
                ".#..#.#.",
                ".#.#.#..",
                "..####..",
                "...##...",
                "........"});
        map.put(LogoStyle.Emblem.TANK, new String[]{
                "........",
                "..##....",
                "..##....",
                "..##....",
                "..##....",
                ".#####..",
                ".#...#..",
                "........"});
        map.put(LogoStyle.Emblem.VOLT, new String[]{
                ".....#..",
                "....#...",
                "...#....",
                "..####..",
                "....#...",
                "...#....",
                "..#.....",
                "........"});
        map.put(LogoStyle.Emblem.DNA, new String[]{
                "........",
                ".#...#..",
                "..#.#...",
                "...#....",
                "...#....",
                "..#.#...",
                ".#...#..",
                "........"});
        map.put(LogoStyle.Emblem.PILL, new String[]{
                "........",
                "..###...",
                ".#...#..",
                ".#...#..",
                "..#####.",
                "...####.",
                "....###.",
                "........"});
        map.put(LogoStyle.Emblem.FLASK, new String[]{
                "...#....",
                "...#....",
                "..#.#...",
                "..#.#...",
                ".#...#..",
                ".#####..",
                ".#####..",
                "........"});
        map.put(LogoStyle.Emblem.MED_CROSS, new String[]{
                "........",
                "...#....",
                "...#....",
                ".#####..",
                ".#####..",
                "...#....",
                "...#....",
                "........"});
        map.put(LogoStyle.Emblem.MICROSCOPE, new String[]{
                "........",
                "..###...",
                "...#....",
                "...#....",
                "..#.....",
                ".#...#..",
                ".####...",
                "....#..."});
        map.put(LogoStyle.Emblem.HEARTBEAT, new String[]{
                "........",
                ".#...#..",
                ".#...#..",
                ".#.#.#..",
                "..#.#...",
                "..#.#...",
                "...#....",
                "........"});
        map.put(LogoStyle.Emblem.VENTILATOR, new String[]{
                "........",
                ".####...",
                ".#.....#",
                ".#......",
                ".#..#...",
                "..##....",
                "..#.#...",
                "........"});
        map.put(LogoStyle.Emblem.CART, new String[]{
                "........",
                ".####...",
                ".#..#...",
                ".#..#...",
                ".#..#...",
                ".#.#.#..",
                ".###.##.",
                "........"});
        map.put(LogoStyle.Emblem.BAG, new String[]{
                "........",
                "..###...",
                ".#...#..",
                ".#...#..",
                ".#...#..",
                ".#...#..",
                "..###...",
                "........"});
        map.put(LogoStyle.Emblem.BARCODE, new String[]{
                "........",
                "#.#.##.#",
                ".#.#..#.",
                "#.#.#.#.",
                ".#.#.#..",
                "#.##.#.#",
                "........",
                "........"});
        map.put(LogoStyle.Emblem.DISCOUNT, new String[]{
                "........",
                "...###..",
                "..#...#.",
                "..#.....",
                "...###..",
                ".....#..",
                "...#....",
                "........"});
        map.put(LogoStyle.Emblem.PLANE, new String[]{
                "...#....",
                "...#.#..",
                "#..#..#.",
                ".######.",
                "..####..",
                "...#....",
                "........",
                "........"});
        map.put(LogoStyle.Emblem.ROCKET, new String[]{
                "..###...",
                "..#.#...",
                "..#.#...",
                "..###...",
                "..#.#...",
                "..###...",
                "...#....",
                "........"});
        map.put(LogoStyle.Emblem.RADAR, new String[]{
                "........",
                ".####...",
                ".#..#...",
                ".#..#...",
                ".#...#..",
                "..####..",
                "....##..",
                "........"});
        map.put(LogoStyle.Emblem.PROPELLER, new String[]{
                "........",
                ".#..#.#.",
                "..####..",
                "..#..#..",
                "..#..#..",
                "..####..",
                ".#.#..#.",
                "........"});
        map.put(LogoStyle.Emblem.WINGMARK, new String[]{
                "........",
                ".###....",
                ".#..#...",
                ".#..#...",
                ".#..#...",
                ".#...#..",
                "#######.",
                "........"});
        map.put(LogoStyle.Emblem.BOOK, new String[]{
                "........",
                "#######.",
                "#.....#.",
                "#..#..#.",
                "#.....#.",
                "#..#..#.",
                "#######.",
                "........"});
        map.put(LogoStyle.Emblem.CAP, new String[]{
                "........",
                ".#####..",
                "#.....#.",
                ".##.##..",
                "...#....",
                "...#....",
                "..###...",
                "........"});
        map.put(LogoStyle.Emblem.PEN, new String[]{
                "........",
                "..###...",
                ".#...#..",
                ".#...#..",
                "..#.....",
                "...#....",
                "....#...",
                "........"});
        map.put(LogoStyle.Emblem.ATOM, new String[]{
                "........",
                ".#.#.#..",
                "..#.#...",
                "...#....",
                "...#....",
                "..#.#...",
                ".#.#.#..",
                "........"});
        map.put(LogoStyle.Emblem.SOLAR, new String[]{
                "........",
                "#######.",
                "#.#.#.#.",
                "#.#.#.#.",
                "#######.",
                "...#....",
                "..#.....",
                "........"});
        map.put(LogoStyle.Emblem.WINDMILL, new String[]{
                "........",
                "...#....",
                ".#.#.#..",
                "..#.#...",
                ".#.#.#..",
                "...#....",
                "...#....",
                "........"});
        map.put(LogoStyle.Emblem.RECYCLE, new String[]{
                "........",
                "..###...",
                ".#...#..",
                "...#....",
                "..#.#...",
                ".#...#..",
                "#######.",
                "........"});
        map.put(LogoStyle.Emblem.BATTERY, new String[]{
                "........",
                ".#####..",
                ".#...#..",
                ".#...#..",
                ".#...#..",
                ".#...#..",
                ".#####..",
                "........"});
        map.put(LogoStyle.Emblem.WATERLOOP, new String[]{
                "........",
                "..###...",
                ".#...#..",
                ".#.#....",
                ".#..#...",
                ".#...#..",
                "..###...",
                "........"});
        map.put(LogoStyle.Emblem.GLASS, new String[]{
                "........",
                ".#...#..",
                ".#...#..",
                "..#.#...",
                "..#.#...",
                "...###..",
                "...###..",
                "........"});
        map.put(LogoStyle.Emblem.SUITCASE, new String[]{
                "........",
                ".......#",
                "#......#",
                ".######.",
                ".#....#.",
                ".#.##.#.",
                ".######.",
                "........"});
        map.put(LogoStyle.Emblem.PLATE, new String[]{
                "........",
                ".#####..",
                "#......#",
                "#......#",
                ".#....#.",
                "..####..",
                "........",
                "........"});
        map.put(LogoStyle.Emblem.UMBRELLA, new String[]{
                "........",
                "..###...",
                ".#...#..",
                ".#.#.#..",
                "#..#..#.",
                "...#....",
                "...#....",
                "........"});
        map.put(LogoStyle.Emblem.SATELLITE, new String[]{
                "........",
                ".####...",
                ".#..#.#.",
                ".#..#...",
                ".####...",
                "..#.....",
                ".#......",
                "........"});
        map.put(LogoStyle.Emblem.WAFER, new String[]{
                "........",
                "..###...",
                ".#...#..",
                ".#.#.#..",
                ".#.#.#..",
                ".#...#..",
                "..###...",
                "........"});
        map.put(LogoStyle.Emblem.FIBER, new String[]{
                "........",
                ".#.....#",
                "..#...#.",
                "...#.#..",
                "...#....",
                "..#.....",
                ".#......",
                "........"});
        map.put(LogoStyle.Emblem.SIM, new String[]{
                "........",
                "#######.",
                "#.....#.",
                "#.#.#.#.",
                "#.....#.",
                "#######.",
                "....#...",
                "........"});
        map.put(LogoStyle.Emblem.CAR, new String[]{
                "........",
                "..#.....",
                ".####...",
                ".#..#.#.",
                ".#..#.#.",
                ".####.#.",
                "..#...#.",
                "........"});
        map.put(LogoStyle.Emblem.ROBOTARM, new String[]{
                "........",
                ".###....",
                ".#..#...",
                ".#.#....",
                "..#.....",
                "..#.....",
                "..###...",
                "........"});
        map.put(LogoStyle.Emblem.PISTON, new String[]{
                "........",
                ".#####..",
                ".#...#..",
                ".#...#..",
                ".#####..",
                "..#.....",
                "..#.....",
                "........"});
        return map;
    }

    // ------------------------------------------------------------------ 原生成方案（保留）

    /** 最早那套画法：圆角方块 + 几何图案 + 大字母；风格库取不到时兜底用。 */
    private static void drawLegacy(GuiGraphics graphics, String symbol, String sectorId, int x, int y, int size) {
        if (graphics == null || size < 6) {
            return;
        }
        String code = (symbol == null ? "" : symbol).toUpperCase(Locale.ROOT);
        String seed = code.isEmpty() ? (sectorId == null ? "zz" : sectorId) : code;
        int hash = Math.abs(seed.hashCode());
        int[] colors = legacyPalette(sectorId);
        legacyPlate(graphics, x, y, size, colors, hash);
        legacyPattern(graphics, x, y, size, colors, hash);
    }

    private static final int[] TECH_BLUE = {0xFF1B3B6F, 0xFF2F6FEB, 0xFF5AA0FF};
    private static final int[] ENERGY_GREEN = {0xFF12503A, 0xFF2E9E5B, 0xFF63D68A};
    private static final int[] FINANCE_GOLD = {0xFF4A3A0C, 0xFFC9A227, 0xFFF0D46A};
    private static final int[] MEDIA_PURPLE = {0xFF3A1F52, 0xFF8E5BC8, 0xFFC79BF0};
    private static final int[] FOOD_RED = {0xFF5A1B1B, 0xFFC24B3F, 0xFFF08A7A};
    private static final int[] STEEL_GRAY = {0xFF2B2F36, 0xFF6B7480, 0xFFAFBAC7};

    private static int[] legacyPalette(String sectorId) {
        if (sectorId == null) {
            return STEEL_GRAY;
        }
        return switch (sectorId) {
            case "tech", "chip" -> TECH_BLUE;
            case "energy", "coal", "cement" -> ENERGY_GREEN;
            case "realestate", "finance" -> FINANCE_GOLD;
            case "media", "entertainment" -> MEDIA_PURPLE;
            case "food", "medical" -> FOOD_RED;
            default -> STEEL_GRAY;
        };
    }

    private static void legacyPlate(GuiGraphics graphics, int x, int y, int size, int[] colors, int hash) {
        int dark = colors[0];
        int main = colors[1];
        int light = colors[2];
        int corner = Math.max(1, size / 8);
        for (int dy = 0; dy < size; dy++) {
            int inset = (dy < corner || dy >= size - corner) ? corner : 0;
            int rowColor = blend(main, dark, (float) dy / (float) Math.max(1, size - 1));
            graphics.fill(x + inset, y + dy, x + size - inset, y + dy + 1, rowColor);
        }
        graphics.fill(x + corner, y, x + size - corner, y + 1, light);
        graphics.fill(x, y + corner, x + 1, y + size - corner, light);
        graphics.renderOutline(x, y, size, size, 0x66000000);
        if ((hash & 1) == 0) {
            for (int i = 0; i < size / 2; i++) {
                int px = x + (size / 2) + i;
                int py = y + i;
                if (px < x + size - corner && py < y + size) {
                    graphics.fill(px, py, px + 1, py + 1, withAlpha(light, 0x55));
                }
            }
        }
    }

    private static void legacyPattern(GuiGraphics graphics, int x, int y, int size, int[] colors, int hash) {
        int ink = withAlpha(colors[2], 0xCC);
        int inset = Math.max(2, size / 6);
        int left = x + inset;
        int top = y + inset;
        int box = size - inset * 2;
        if (box <= 2) {
            return;
        }
        switch (hash % 4) {
            case 0 -> {
                int steps = 4;
                int previousY = top + box * 3 / 4;
                for (int i = 1; i <= steps; i++) {
                    int px = left + box * i / steps;
                    int py = top + box * (3 - i) / 4;
                    drawLine(graphics, left + box * (i - 1) / steps, previousY, px, py, ink);
                    previousY = py;
                }
            }
            case 1 -> {
                int barWidth = Math.max(1, box / 5);
                for (int i = 0; i < 3; i++) {
                    int height = Math.max(1, box * (i + 1) / 4);
                    int px = left + i * (barWidth * 2);
                    graphics.fill(px, top + box - height, px + barWidth, top + box, ink);
                }
            }
            case 2 -> drawRing(graphics, left + box / 2, top + box / 2, box / 2, ink);
            default -> {
                int cx = left + box / 2;
                int cy = top + box / 2;
                int radius = Math.max(1, box / 2);
                for (int i = 0; i <= radius; i++) {
                    graphics.fill(cx - i, cy - (radius - i), cx + i + 1, cy - (radius - i) + 1, ink);
                    graphics.fill(cx - i, cy + (radius - i), cx + i + 1, cy + (radius - i) + 1, ink);
                }
            }
        }
    }

    private static void drawLine(GuiGraphics graphics, int x0, int y0, int x1, int y1, int color) {
        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int error = dx + dy;
        int guard = 0;
        int cx = x0;
        int cy = y0;
        while (guard++ < 64) {
            graphics.fill(cx, cy, cx + 1, cy + 1, color);
            if (cx == x1 && cy == y1) {
                return;
            }
            int twice = error * 2;
            if (twice >= dy) {
                error += dy;
                cx += sx;
            }
            if (twice <= dx) {
                error += dx;
                cy += sy;
            }
        }
    }

    private static void drawRing(GuiGraphics graphics, int cx, int cy, int radius, int color) {
        if (radius <= 0) {
            return;
        }
        for (int dy = -radius; dy <= radius; dy++) {
            int span = (int) Math.sqrt(Math.max(0, radius * radius - dy * dy));
            int inner = Math.max(0, span - 1);
            if (inner > 0) {
                graphics.fill(cx - span, cy + dy, cx - inner + 1, cy + dy + 1, color);
                graphics.fill(cx + inner, cy + dy, cx + span + 1, cy + dy + 1, color);
            } else {
                graphics.fill(cx - span, cy + dy, cx + span + 1, cy + dy + 1, color);
            }
        }
    }

    // ------------------------------------------------------------------ 工具

    private static int blend(int from, int to, float ratio) {
        float t = Math.max(0.0F, Math.min(1.0F, ratio));
        int a = (int) (((from >>> 24) & 0xFF) * (1.0F - t) + ((to >>> 24) & 0xFF) * t);
        int r = (int) (((from >>> 16) & 0xFF) * (1.0F - t) + ((to >>> 16) & 0xFF) * t);
        int g = (int) (((from >>> 8) & 0xFF) * (1.0F - t) + ((to >>> 8) & 0xFF) * t);
        int b = (int) ((from & 0xFF) * (1.0F - t) + (to & 0xFF) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int withAlpha(int color, int alpha) {
        return (color & 0x00FFFFFF) | (alpha << 24);
    }
}
