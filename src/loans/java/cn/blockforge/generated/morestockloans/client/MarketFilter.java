package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.market.Companies;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 行情列表的筛选条件：行业 + 近期涨跌 + 名字关键字。
 *
 * <p>交易终端、报纸行情版、股神面板共用同一套判定规则，只是界面各画各的按钮。
 * 条件是全局存的（客户端内存里），从交易终端切到报纸再切回来不会丢；
 * 退出世界时由 {@code NewsClientEvents} 一起清掉。
 *
 * <p>三个条件之间是「并且」关系：都为空 / 全部时等同于没筛选。
 */
public final class MarketFilter {
    /** 涨跌筛选：全部 / 近期涨 / 近期跌。 */
    public static final int TREND_ALL = 0;
    public static final int TREND_UP = 1;
    public static final int TREND_DOWN = 2;
    /** 「近期」的门槛：|涨跌幅| 小于它按「平」算，免得 0.3% 的抖动也分到涨或跌里。 */
    private static final double TREND_DEADBAND = 0.005D;
    /** 名字关键字最长多少字。 */
    private static final int MAX_QUERY = 16;

    private static volatile String sector = "";
    private static volatile int trend = TREND_ALL;
    private static volatile String query = "";

    private MarketFilter() {
    }

    public static String sector() {
        return sector;
    }

    public static int trend() {
        return trend;
    }

    public static String query() {
        return query;
    }

    public static void setSector(String value) {
        sector = value == null ? "" : value;
    }

    public static void setQuery(String value) {
        String clean = value == null ? "" : value.strip();
        if (clean.length() > MAX_QUERY) {
            clean = clean.substring(0, MAX_QUERY);
        }
        query = clean;
    }

    public static void setTrend(int value) {
        trend = value == TREND_UP || value == TREND_DOWN ? value : TREND_ALL;
    }

    public static void cycleTrend() {
        trend = switch (trend) {
            case TREND_ALL -> TREND_UP;
            case TREND_UP -> TREND_DOWN;
            default -> TREND_ALL;
        };
    }

    /** 在「全部 + 市场里出现过的行业」之间循环切换。{@code delta} 为 -1 往前、1 往后。 */
    public static void cycleSector(int delta) {
        List<String> options = sectorOptions();
        if (options.isEmpty()) {
            sector = "";
            return;
        }
        int current = options.indexOf(sector);
        if (current < 0) {
            current = 0;
        }
        int next = Math.floorMod(current + (delta >= 0 ? 1 : -1), options.size());
        sector = options.get(next);
    }

    /** 可选的行业：空串（全部）打头，后面是当前市场里真有公司的行业。 */
    public static List<String> sectorOptions() {
        List<String> out = new ArrayList<>();
        out.add("");
        for (Companies.Info info : Companies.all()) {
            if (info == null || !info.listed()) {
                continue;
            }
            String id = info.sectorId();
            if (id != null && !id.isEmpty() && !out.contains(id)) {
                out.add(id);
            }
        }
        return out;
    }

    public static void reset() {
        sector = "";
        trend = TREND_ALL;
        query = "";
    }

    /** 三个条件都是默认值 = 没在筛选。 */
    public static boolean isDefault() {
        return sector.isEmpty() && trend == TREND_ALL && query.isEmpty();
    }

    /**
     * 当前筛选条件的一串签名（行业 + 涨跌 + 关键字）。
     *
     * <p>交易界面重建控件时会拿它和上次套用的比一比：签名没变就别重新装筛选，
     * 装筛选会重建行顺序并把页码带回第一页。
     */
    public static String signature() {
        return sector + "|" + trend + "|" + query;
    }

    /**
     * 这家公司是否满足当前的筛选条件。
     *
     * @param name         公司显示名（当前语言）
     * @param sectorId     行业 id
     * @param recentChange 近期涨跌幅（0.06 = 涨 6%）
     */
    public static boolean matches(String name, String symbol, String sectorId, double recentChange) {
        String wanted = sector;
        if (!wanted.isEmpty() && !wanted.equals(sectorId == null ? "" : sectorId)) {
            return false;
        }
        int wantedTrend = trend;
        if (wantedTrend == TREND_UP && !(recentChange > TREND_DEADBAND)) {
            return false;
        }
        if (wantedTrend == TREND_DOWN && !(recentChange < -TREND_DEADBAND)) {
            return false;
        }
        String text = query;
        if (!text.isEmpty()) {
            String needle = text.toLowerCase(Locale.ROOT);
            boolean hit = (name != null && name.toLowerCase(Locale.ROOT).contains(needle))
                    || (symbol != null && symbol.toLowerCase(Locale.ROOT).contains(needle));
            if (!hit) {
                return false;
            }
        }
        return true;
    }

    /** 按股票 id 判一遍（名字、行业、近期涨跌都从现有数据里取）。 */
    public static boolean matchesStock(String stockId) {
        if (stockId == null || stockId.isEmpty()) {
            return true;
        }
        if (isDefault()) {
            return true;
        }
        return matches(NewsText.company(stockId), Companies.symbolOf(stockId),
                Companies.sectorId(stockId), RecentTrend.recent(stockId));
    }

    /** 行业按钮上的字：全部 / 煤矿…… */
    public static String sectorLabel() {
        String current = sector;
        return current.isEmpty()
                ? Component.translatable("filter.more_stock_loans.sector.all").getString()
                : Component.translatable("stock.more_stock_loans.sector." + current).getString();
    }

    /** 涨跌按钮上的字：全部 / 近期涨 / 近期跌。 */
    public static String trendLabel() {
        return switch (trend) {
            case TREND_UP -> Component.translatable("filter.more_stock_loans.trend.up").getString();
            case TREND_DOWN -> Component.translatable("filter.more_stock_loans.trend.down").getString();
            default -> Component.translatable("filter.more_stock_loans.trend.all").getString();
        };
    }
}
