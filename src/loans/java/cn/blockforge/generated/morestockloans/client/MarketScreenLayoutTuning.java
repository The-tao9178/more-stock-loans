package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.sharedstockexchange.client.MarketScreen;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 交易界面「紧凑排版」的尺寸微调（不改主模组源码，运行时改它算出来的布局对象）。
 *
 * <p>主模组的紧凑排版原本是 300×240，列宽是按老的四字公司名留的：
 * 名称列只有 44 像素，五、六个字的名字会直接压到右边「价格」列上；
 * 底部又被附属模组加的筛选栏 / 新股行情 / 翻页占满，按钮宽度不足，
 * 文字被截成「行业…」「涨…」「…」。
 *
 * <p>这里把紧凑排版放大到 320×260，重新分配列宽和底部两行按钮的位置，
 * 把「手机界面」按钮挪到右下角，宽版里也顺手把「手机界面」按钮挪开，
 * 不跟筛选栏的搜索框叠在一起。宽高变了以后由 {@link PanelMetrics} 让底座重算缩放。
 *
 * <p>全部走反射读 / 改主模组私有字段，找不到字段就抛异常，调用方会兜住，
 * 最差只是退回主模组原来的排版，不影响界面能打开。
 */
public final class MarketScreenLayoutTuning {
    /** 紧凑排版调整后的设计尺寸。 */
    public static final int COMPACT_WIDTH = 320;
    public static final int COMPACT_HEIGHT = 260;

    private static final Map<String, Field> FIELDS = new ConcurrentHashMap<>();

    private MarketScreenLayoutTuning() {
    }

    private static Field field(Class<?> type, String name) {
        String key = type.getName() + "#" + name;
        Field field = FIELDS.get(key);
        if (field == null) {
            try {
                field = type.getDeclaredField(name);
                field.setAccessible(true);
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("找不到字段 " + key, exception);
            }
            FIELDS.put(key, field);
        }
        return field;
    }

    private static int getInt(Object target, String name) {
        try {
            return field(target.getClass(), name).getInt(target);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static boolean getBoolean(Object target, String name) {
        try {
            return field(target.getClass(), name).getBoolean(target);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void set(Object target, String name, int value) {
        try {
            field(target.getClass(), name).setInt(target, value);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** 当前界面拿着的那个布局对象（{@code MarketScreen.layout}）。 */
    public static Object layoutOf(Object screen) {
        try {
            return field(MarketScreen.class, "layout").get(screen);
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /**
     * 调整布局。紧凑排版返回新的设计尺寸 {宽, 高}，让调用方重算缩放；
     * 不用重算时（宽版只挪了个按钮位置）返回 null。
     */
    public static int[] tune(Object screen) {
        Object layout = layoutOf(screen);
        if (layout == null) {
            return null;
        }
        if (getBoolean(layout, "compact")) {
            tuneCompact(layout);
            return new int[]{COMPACT_WIDTH, COMPACT_HEIGHT};
        }
        // 宽版：把「手机界面」按钮挪到最底一行翻页控件右边，别和筛选栏的搜索框叠在一起
        set(layout, "phoneX", 180);
        set(layout, "phoneY", 286);
        set(layout, "phoneWidth", 60);
        set(layout, "phoneHeight", 14);
        return null;
    }

    /**
     * 紧凑排版：320×260。
     * 列宽：名称 56、价格 32、涨跌 52、持有 26、盈亏 62，买卖按钮靠右；
     * 底部两行：上面筛选栏，下面「新股行情 + ◀ 页数 ▶」，右下角留给「手机界面」。
     */
    private static void tuneCompact(Object layout) {
        set(layout, "width", COMPACT_WIDTH);
        set(layout, "height", COMPACT_HEIGHT);

        // 标题行：标题 + 模式 + 设置 + 领分红 + 完成（整体靠右对齐）
        set(layout, "titleX", 6);
        set(layout, "titleY", 4);
        set(layout, "modeX", 76);
        set(layout, "modeY", 4);
        set(layout, "modeMaxWidth", 63);
        set(layout, "settingsX", 140);
        set(layout, "settingsY", 2);
        set(layout, "settingsWidth", 34);
        set(layout, "claimX", 196);
        set(layout, "claimY", 2);
        set(layout, "claimWidth", 56);
        set(layout, "claimHeight", 16);
        set(layout, "doneX", 256);
        set(layout, "doneY", 2);
        set(layout, "doneWidth", 56);
        set(layout, "doneHeight", 16);
        set(layout, "statusX", -1);
        set(layout, "statusY", 0);
        set(layout, "statusWidth", 0);

        // 数量行
        set(layout, "qtyLabelX", 6);
        set(layout, "qtyLabelY", 25);
        set(layout, "qtyBoxX", 26);
        set(layout, "qtyBoxY", 21);
        set(layout, "qtyBoxWidth", 40);
        set(layout, "quickX", 70);
        set(layout, "quickY", 21);
        set(layout, "quickWidth", 28);
        set(layout, "quickStep", 32);
        set(layout, "clearX", 226);
        set(layout, "clearY", 21);
        set(layout, "clearWidth", 86);
        set(layout, "clearHeight", 16);

        // 表格列：名称列留 58 像素（6 个汉字 54 像素也能放下），后面各列依次让出一点
        set(layout, "headerY", 42);
        set(layout, "rowStart", 52);
        set(layout, "colName", 24);
        set(layout, "colPrice", 82);
        set(layout, "colChange", 116);
        set(layout, "colCap", -1);
        set(layout, "colHeld", 170);
        set(layout, "colPnl", 198);
        set(layout, "colSpark", -1);
        set(layout, "sparkWidth", 0);
        set(layout, "buyX", 262);
        set(layout, "buyWidth", 24);
        set(layout, "rowRight", 314);

        // 余额 / 预览两行
        set(layout, "balanceY", 200);
        set(layout, "previewY", 211);
        set(layout, "footerTextY", -1);

        // 「手机界面」按钮挪到右下角（底部第二行右侧）
        set(layout, "phoneX", 246);
        set(layout, "phoneY", 240);
        set(layout, "phoneWidth", 60);
        set(layout, "phoneHeight", 16);
    }

    /**
     * 各列文字最多能占多少像素（列起点到下个列起点，留 2 像素缝）。
     * 返回 {名称, 价格, 涨跌, 市值, 持有, 盈亏}；紧凑排版没有「市值」列，市值那一项是 0。
     */
    public static int[] rowWidths(Object screen) {
        Object layout = layoutOf(screen);
        if (layout == null) {
            return null;
        }
        int colName = getInt(layout, "colName");
        int colPrice = getInt(layout, "colPrice");
        int colChange = getInt(layout, "colChange");
        int colCap = getInt(layout, "colCap");
        int colHeld = getInt(layout, "colHeld");
        int colPnl = getInt(layout, "colPnl");
        int colSpark = getInt(layout, "colSpark");
        int buyX = getInt(layout, "buyX");
        int nameWidth = colPrice - colName - 2;
        int priceWidth = colChange - colPrice - 2;
        int changeWidth = (colCap > 0 ? colCap : colHeld) - colChange - 2;
        int capWidth = colCap > 0 ? colHeld - colCap - 2 : 0;
        int heldWidth = colPnl - colHeld - 2;
        int pnlWidth = (colSpark > 0 ? colSpark : buyX) - colPnl - 2;
        return new int[]{nameWidth, priceWidth, changeWidth, capWidth, heldWidth, pnlWidth};
    }
}
