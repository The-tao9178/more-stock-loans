package cn.blockforge.generated.morestockloans.market;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * 事件池：上传的事件表（45 条）+ 板块新闻 + 新增事件 + 「事件之间先后关系」的连锁表。
 *
 * <p>权重直接用表里的概率数字（3%、4%、6%……），总和不必等于 100，抽的时候按总权重算区间。
 * 抽签时会先判断「这条事件现在能不能发生」：板块新闻得先有那个行业的公司，
 * 挖角得先有同行业的对手，自立门户得还有人当 CEO、市场里也还有空位。
 * 所以不会出现「煤矿公司去挖纺织厂的 CEO」这种新闻。
 *
 * <p>连锁表解决「一件事不会孤立发生」的问题：比如明星 CEO 离职之后，过一两个周期
 * 容易跟一条「新任 CEO 缺乏经验」；新品首日卖爆，容易跟一条「产能不足、二手溢价」。
 * 连锁事件照样走统一的触发入口，照样上报纸，只是多一个「追踪报道」标记。
 */
public final class MarketEvents {
    private static final List<MarketEvent> ALL = new ArrayList<>();
    private static final Map<String, MarketEvent> BY_ID = new LinkedHashMap<>();
    private static final List<Chain> CHAINS = new ArrayList<>();

    private MarketEvents() {
    }

    /** 一条连锁关系：触发事件发生后，隔几个周期按概率再抽一条后续事件。 */
    public record Chain(String triggerId, String followUpId, int minDelayCycles, int maxDelayCycles,
                        double chance) {
    }

    /** 常规事件：默认体裁按分类来。 */
    private static void add(String id, MarketEvent.Category category, MarketEvent.Direction direction,
                            MarketEvent.Magnitude magnitude, int weight, boolean marketWide) {
        add(id, category, direction, magnitude, weight, marketWide, "", false,
                MarketEvent.Special.NONE, genreFor(category));
    }

    /** 板块新闻：只跟某个行业有关。{@code sectorWide} = 整个板块一起动。 */
    private static void sector(String id, MarketEvent.Category category, MarketEvent.Direction direction,
                               MarketEvent.Magnitude magnitude, int weight, String sectorId, boolean sectorWide) {
        add(id, category, direction, magnitude, weight, false, sectorId, sectorWide,
                MarketEvent.Special.NONE, MarketEvent.Genre.FLASH);
    }

    /** 需要额外动作的事件（挖角、自立门户、收购退市……）。 */
    private static void special(String id, MarketEvent.Category category, MarketEvent.Direction direction,
                                MarketEvent.Magnitude magnitude, int weight, MarketEvent.Special special,
                                MarketEvent.Genre genre) {
        add(id, category, direction, magnitude, weight, false, "", false, special, genre);
    }

    /** 只由系统生成的新闻（上市、退市），权重 0：永远不会被随机抽中。 */
    private static void system(String id, MarketEvent.Direction direction, MarketEvent.Magnitude magnitude,
                               MarketEvent.Category category) {
        add(id, category, direction, magnitude, 0, false, "", false, MarketEvent.Special.NONE,
                MarketEvent.Genre.FLASH);
    }

    private static void add(String id, MarketEvent.Category category, MarketEvent.Direction direction,
                            MarketEvent.Magnitude magnitude, int weight, boolean marketWide,
                            String sectorId, boolean sectorWide, MarketEvent.Special special,
                            MarketEvent.Genre genre) {
        MarketEvent event = new MarketEvent(id, category, direction, magnitude, weight, marketWide,
                sectorId, sectorWide, special, genre);
        ALL.add(event);
        BY_ID.put(id, event);
    }

    private static MarketEvent.Genre genreFor(MarketEvent.Category category) {
        return switch (category) {
            case HR -> MarketEvent.Genre.FEATURE;
            case PRODUCT, FINANCE -> MarketEvent.Genre.REPORT;
            case PR -> MarketEvent.Genre.COMMENT;
            case FUN -> MarketEvent.Genre.BRIEF;
            case SECTOR, LISTING -> MarketEvent.Genre.FLASH;
        };
    }

    private static void chain(String triggerId, String followUpId, int minDelay, int maxDelay, double chance) {
        CHAINS.add(new Chain(triggerId, followUpId, minDelay, maxDelay, chance));
    }

    static {
        // ------------------------------------------------------------------ 人事与内部变动
        add("hr_01", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 3, false);
        // 挖角：只能从同行业的对手那里挖，见 MarketEventManager 的 POACH 处理
        special("hr_02", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 4,
                MarketEvent.Special.POACH, MarketEvent.Genre.FEATURE);
        add("hr_03", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 6, false);
        add("hr_04", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);
        add("hr_05", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 5, false);
        add("hr_06", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);
        add("hr_07", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 5, false);
        add("hr_08", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("hr_09", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 4, false);
        add("hr_10", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);

        // ------------------------------------------------------------------ 产品与业务线
        add("pd_11", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 3, false);
        add("pd_12", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.LARGE, 4, false);
        add("pd_13", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 5, false);
        add("pd_14", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.LARGE, 3, false);
        add("pd_15", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 4, false);
        add("pd_16", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pd_17", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.LARGE, 4, false);
        add("pd_18", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 6, false);
        add("pd_19", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 5, false);
        add("pd_20", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 4, false);

        // ------------------------------------------------------------------ 财务与资本运作
        add("fi_21", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.LARGE, 4, false);
        add("fi_22", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);
        add("fi_23", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 4, false);
        add("fi_24", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 3, false);
        // 被巨头溢价收购：对新公司是真的私有化退市，对八家老公司只当一条大新闻
        special("fi_25", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.HUGE, 1,
                MarketEvent.Special.BUYOUT, MarketEvent.Genre.REPORT);
        special("fi_26", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.HUGE, 1,
                MarketEvent.Special.DELIST_RISK, MarketEvent.Genre.REPORT);
        add("fi_27", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 5, false);
        add("fi_28", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 4, false);
        add("fi_29", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fi_30", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 4, false);

        // ------------------------------------------------------------------ 公关、竞争与外部环境
        add("pr_31", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 3, false);
        add("pr_32", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 4, false);
        add("pr_33", MarketEvent.Category.PR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.LARGE, 2, false);
        add("pr_34", MarketEvent.Category.PR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.LARGE, 3, true);
        add("pr_35", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);
        add("pr_36", MarketEvent.Category.PR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 5, false);
        add("pr_37", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pr_38", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);
        add("pr_39", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.HUGE, 1, true);
        add("pr_40", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);

        // ------------------------------------------------------------------ Minecraft / 玄学
        add("fn_41", MarketEvent.Category.FUN, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 5, false);
        add("fn_42", MarketEvent.Category.FUN, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 4, false);
        add("fn_43", MarketEvent.Category.FUN, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, false);
        add("fn_44", MarketEvent.Category.FUN, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fn_45", MarketEvent.Category.FUN, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 1, false);

        // ------------------------------------------------------------------ 新增：人事 / 产品 / 财务 / 公关（延续事件表的路子）
        special("hr_11", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2,
                MarketEvent.Special.SPINOFF, MarketEvent.Genre.FEATURE);
        add("hr_12", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 4, false);
        add("hr_13", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, false);
        add("hr_14", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 4, false);
        add("hr_15", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, false);
        add("pd_21", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 4, false);
        add("pd_22", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pd_23", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, false);
        add("pd_24", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fi_31", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("fi_32", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fi_33", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pr_41", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, false);
        add("pr_42", MarketEvent.Category.PR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 2, false);
        add("pr_43", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, false);
        add("fn_46", MarketEvent.Category.FUN, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 4, false);
        add("fn_47", MarketEvent.Category.FUN, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("fn_48", MarketEvent.Category.FUN, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 2, false);

        // ------------------------------------------------------------------ 新增：CEO 空档期 / 回归 / 更多真实事件
        special("hr_16", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.LARGE, 2,
                MarketEvent.Special.RETURN_CEO, MarketEvent.Genre.FEATURE);
        system("hr_17", MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, MarketEvent.Category.HR);
        special("hr_18", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3,
                MarketEvent.Special.VACANCY, MarketEvent.Genre.COMMENT);
        add("hr_19", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("hr_20", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, false);
        add("pd_25", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pd_26", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pd_27", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pd_28", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);
        add("pd_29", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.LARGE, 2, false);
        add("fi_35", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("fi_36", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);
        add("fi_37", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fi_38", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);
        add("fi_39", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fi_40", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.HUGE, 1, false);
        add("fi_41", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("pr_44", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, false);
        add("pr_45", MarketEvent.Category.PR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("pr_46", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pr_47", MarketEvent.Category.PR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 2, false);
        add("pr_48", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fn_49", MarketEvent.Category.FUN, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("fn_50", MarketEvent.Category.FUN, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 2, false);

        // ------------------------------------------------------------------ 板块新闻：只影响同一个行业的公司
        sector("sec_01", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "coal", true);
        sector("sec_02", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "textile", true);
        sector("sec_03", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "media", true);
        sector("sec_04", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "realestate", true);
        sector("sec_05", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "tech", true);
        sector("sec_06", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "cement", true);
        sector("sec_07", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 4, "food", true);
        sector("sec_08", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "logistics", true);
        sector("sec_09", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "energy", true);
        sector("sec_10", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "medical", true);
        sector("sec_11", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.LARGE, 3, "chip", true);
        sector("sec_12", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "entertainment", true);

        sector("sec_13", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "retail", true);
        sector("sec_14", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "retail", true);
        sector("sec_15", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "aviation", true);
        sector("sec_16", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "aviation", true);
        sector("sec_17", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, "education", true);
        sector("sec_18", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "greenenergy", true);
        sector("sec_19", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "dining", true);
        sector("sec_20", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "auto", true);
        sector("sec_21", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "auto", true);

        // ------------------------------------------------------------------ 系统新闻：上市 / 退市（不进随机池）
        system("life_ipo", MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, MarketEvent.Category.LISTING);
        system("life_spinoff", MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, MarketEvent.Category.LISTING);
        system("life_delist", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.HUGE, MarketEvent.Category.LISTING);
        // 不是「跌到退市」，而是公司自己撑不下去了：清算离场，股东只能按清算价拿回一部分
        system("life_bankrupt", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.HUGE, MarketEvent.Category.LISTING);
        system("life_buyout", MarketEvent.Direction.BULL, MarketEvent.Magnitude.LARGE, MarketEvent.Category.LISTING);
        // 被同行业对手挖走高管的那一方：只在 POACH 事件里配套生成
        system("hr_victim", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, MarketEvent.Category.HR);
        // 业绩预警：小公司撑不住之前，先有一条「利润可能不及预期」的稿子
        system("fi_34", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, MarketEvent.Category.FINANCE);
        // 重新上市：已退市公司整改后重新挂牌（股神面板或事件触发）
        add("life_relist", MarketEvent.Category.LISTING, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 0,
                false, "", false, MarketEvent.Special.RELIST, MarketEvent.Genre.FLASH);

        // ------------------------------------------------------------------ 新增：旧帅再就业 / 更多现实事件 / 专家看多
        // 被顶替的旧 CEO 被同行业（实在没有就跨行业）的其它公司挖走，重新出山
        special("hr_23", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3,
                MarketEvent.Special.POACH_FORMER, MarketEvent.Genre.FEATURE);
        add("hr_24", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 4, false);
        add("pd_32", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pd_33", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fi_44", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fi_45", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pr_51", MarketEvent.Category.PR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pr_52", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, false);
        add("fn_53", MarketEvent.Category.FUN, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("fn_54", MarketEvent.Category.FUN, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 2, false);
        sector("sec_26", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3,
                "greenenergy", true);
        sector("sec_27", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3,
                "energy", true);
        // 专家/机构也会「报喜」：权重 0，由资金流动和连锁触发（不会和随机池抢概率）
        add("an_04", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 0,
                false, "", false, MarketEvent.Special.NONE, MarketEvent.Genre.COMMENT);
        add("an_05", MarketEvent.Category.PR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 0,
                false, "", false, MarketEvent.Special.NONE, MarketEvent.Genre.COMMENT);
        add("an_06", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 0,
                false, "", false, MarketEvent.Special.NONE, MarketEvent.Genre.COMMENT);
        // 旧 CEO 转投对手后，旧东家的连带新闻（POACH_FORMER 与玩家手动挖人时配套生成）
        system("hr_ex", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, MarketEvent.Category.HR);

        // ------------------------------------------------------------------ 新增：更多现实向随机/板块事件
        add("hr_25", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("hr_26", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("hr_27", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pd_34", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pd_35", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.LARGE, 2, false);
        add("pd_36", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);
        add("pd_37", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 4, false);
        add("fi_46", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fi_47", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fi_48", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 4, false);
        add("fi_49", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);
        add("pr_53", MarketEvent.Category.PR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pr_54", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pr_55", MarketEvent.Category.PR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 4, false);
        add("pr_56", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, 2, false);
        add("fn_55", MarketEvent.Category.FUN, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("fn_56", MarketEvent.Category.FUN, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 2, false);
        sector("sec_28", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "chip", true);
        sector("sec_29", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "greenenergy", true);
        sector("sec_30", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, "education", true);
        sector("sec_31", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "medical", true);
        sector("sec_32", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "auto", true);
        sector("sec_33", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "logistics", true);
        sector("sec_34", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, "dining", true);
        sector("sec_35", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "realestate", true);

        // ------------------------------------------------------------------ 新增：玩家里程碑 / 打脸事件（权重 0，由玩家行为或市场走势触发）
        // 玩家成为第一大股东后一次性清仓
        system("pl_03", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.LARGE, MarketEvent.Category.FINANCE);
        // 玩家大额贷款入市
        system("pl_04", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, MarketEvent.Category.FINANCE);
        // 玩家举牌成为第一大股东
        system("pl_05", MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, MarketEvent.Category.FINANCE);
        // 玩家买下某家公司全部股份（隐藏成就）
        system("pl_06", MarketEvent.Direction.BULL, MarketEvent.Magnitude.HUGE, MarketEvent.Category.FINANCE);
        // 玩家买光全市场所有公司（超级隐藏成就）
        system("pl_07", MarketEvent.Direction.BULL, MarketEvent.Magnitude.HUGE, MarketEvent.Category.FINANCE);
        // 玩家清空全部持仓离场
        system("pl_08", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, MarketEvent.Category.FINANCE);
        // 专家 / 巨头看空泡沫后，行情继续上涨 → 打脸
        system("an_07", MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, MarketEvent.Category.PR);
        system("an_08", MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, MarketEvent.Category.PR);

        // ------------------------------------------------------------------ 前后逻辑（连锁）
        chain("hr_01", "hr_18", 1, 3, 0.55D);   // 明星 CEO 走了 → 空缺期市场议论
        chain("hr_02", "pr_31", 2, 4, 0.35D);   // 挖了对手高管 → 对手反击
        chain("hr_04", "pd_13", 2, 4, 0.40D);   // 技术团队跳槽 → 供应链/交付出问题
        chain("pd_11", "pr_40", 3, 5, 0.25D);   // 安全漏洞 → 源码泄露
        chain("pd_12", "pd_17", 1, 3, 0.55D);   // 新品卖爆 → 产能不足、二手溢价
        chain("pd_13", "fi_24", 2, 4, 0.35D);   // 供应链断裂 → 现金流吃紧
        chain("pd_14", "pd_19", 2, 3, 0.30D);   // 技术突破 → 拿国际大奖
        chain("fi_21", "fi_27", 1, 3, 0.40D);   // 财报超预期 → 拆股高送转
        chain("fi_22", "fi_26", 2, 5, 0.25D);   // 被做空 → 审计拒绝意见
        chain("fi_24", "fi_30", 2, 4, 0.40D);   // 现金流枯竭 → 变卖资产
        chain("pr_31", "hr_04", 2, 4, 0.30D);   // 对手颠覆性产品 → 核心团队被挖
        chain("pr_32", "fi_24", 2, 4, 0.30D);   // 价格战 → 现金流吃紧
        chain("pr_33", "pr_35", 2, 4, 0.35D);   // 恶意收购成功 → 反垄断调查
        chain("fn_41", "pd_17", 2, 3, 0.25D);   // 挖到钻石矿脉 → 产能/热度飙升

        // 新增事件的连锁：让新事件也接进原来那张网
        chain("hr_01", "hr_20", 2, 5, 0.25D);   // CEO 走了 → 元老也陆续退休
        chain("hr_10", "hr_18", 1, 3, 0.35D);   // 董事会内斗 → 空缺期市场议论
        chain("pd_22", "fi_24", 2, 4, 0.35D);   // 供应商跑路 → 现金流吃紧
        chain("pd_21", "pr_36", 1, 3, 0.30D);   // 包装被骂山寨 → 反而成了梗
        chain("pd_24", "pd_13", 2, 4, 0.30D);   // 老产品停产 → 供应链重排
        chain("fi_32", "pr_43", 1, 3, 0.35D);   // 拖欠货款 → 客服电话被打爆
        chain("fi_33", "pr_31", 2, 4, 0.25D);   // 大股东减持 → 对手趁虚而入
        chain("pr_41", "hr_10", 2, 4, 0.25D);   // 老板打瞌睡 → 董事会内斗
        chain("pr_42", "pd_19", 2, 3, 0.30D);   // 写进教科书 → 品牌形象提升
        chain("fn_47", "pd_12", 2, 3, 0.25D);   // 食堂走红 → 新品首发顺带卖爆
        chain("hr_14", "hr_05", 2, 4, 0.30D);   // 普调工资 → 基层福利好评
        // 空档期 / 回归 / 新增真实事件的连锁
        chain("hr_16", "pd_26", 1, 3, 0.35D);   // 老将回归 → 订单回流
        chain("hr_19", "pr_45", 2, 4, 0.30D);   // 天价薪酬 → 品牌曝光
        chain("hr_20", "hr_13", 2, 4, 0.35D);   // 元老退休 → 内部晋升争议
        chain("pd_27", "pd_26", 1, 3, 0.35D);   // 技术突破 → 订单回流
        chain("pd_28", "fi_36", 2, 4, 0.30D);   // 重大事故 → 资金链吃紧
        chain("pd_29", "pr_47", 1, 3, 0.30D);   // 新品发布 → 媒体正面报道
        chain("fi_35", "fi_39", 2, 4, 0.30D);   // 可转债 → 战略投资
        chain("fi_36", "fi_26", 2, 5, 0.35D);   // 资金链吃紧 → 审计警告
        chain("fi_39", "pd_27", 2, 4, 0.30D);   // 战略投资 → 研发突破
        chain("fi_40", "fi_38", 2, 4, 0.25D);   // 商誉减值 → 监管立案
        chain("pr_46", "pr_35", 2, 4, 0.30D);   // 环保不达标 → 罚单
        chain("pr_48", "pr_35", 2, 4, 0.30D);   // 数据泄露 → 罚单
        chain("fn_49", "pr_47", 2, 3, 0.25D);   // 趣味新闻走红 → 品牌曝光

        // ------------------------------------------------------------------ 新增：玩家活动 / 资金动向 / 市场情绪
        // 这几条都是「由系统在特定条件下发稿」的事件（权重 0，不会被随机抽到），
        // 但它们在股神面板的事件列表里照样能看到、也能手动触发来检查效果。
        system("pl_01", MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, MarketEvent.Category.FINANCE);
        system("pl_02", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, MarketEvent.Category.FINANCE);
        system("cap_in", MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, MarketEvent.Category.FINANCE);
        system("cap_out", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, MarketEvent.Category.FINANCE);
        system("an_01", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, MarketEvent.Category.PR);
        system("an_02", MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, MarketEvent.Category.PR);
        system("an_03", MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, MarketEvent.Category.FINANCE);

        // ------------------------------------------------------------------ 新增：随机事件池（延续事件表的写法，不与旧事件重复）
        add("hr_21", MarketEvent.Category.HR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 4, false);
        add("hr_22", MarketEvent.Category.HR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pd_30", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 4, false);
        add("pd_31", MarketEvent.Category.PRODUCT, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 4, false);
        add("fi_42", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("fi_43", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, false);
        add("pr_49", MarketEvent.Category.PR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("pr_50", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, false);
        add("fn_51", MarketEvent.Category.FUN, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("fn_52", MarketEvent.Category.FUN, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 2, false);
        sector("sec_22", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, "dining", true);
        sector("sec_23", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, "medical", true);
        sector("sec_24", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, "education", true);
        sector("sec_25", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "logistics", true);

        // 新事件的连锁：和前文接上，不另起一套
        chain("hr_21", "fi_42", 1, 3, 0.30D);   // 引入外部董事 → 产业基金增持
        chain("hr_22", "hr_18", 1, 3, 0.35D);   // 管理层分歧 → CEO 位子悬空
        chain("pd_30", "pd_26", 1, 3, 0.35D);   // 进入大客户供应链 → 追加订单
        chain("pd_31", "fi_34", 2, 4, 0.30D);   // 交付延期 → 业绩预警
        chain("fi_42", "pr_49", 1, 3, 0.30D);   // 基金增持 → 关注度上升
        chain("fi_43", "pr_44", 1, 3, 0.35D);   // 商票逾期 → 客服被问爆
        chain("pr_50", "pr_44", 1, 3, 0.35D);   // 直播口误 → 热搜
        chain("fn_51", "pr_47", 1, 3, 0.30D);   // 巨型标志走红 → 媒体正面报道
        chain("fn_52", "pr_45", 1, 3, 0.30D);   // 年会抽奖 → 好感度回升
        chain("sec_22", "fi_34", 2, 4, 0.30D);  // 食材涨价 → 业绩预警
        chain("sec_25", "fi_21", 2, 4, 0.25D);  // 物流走强 → 财报超预期
        // 资金 / 情绪这条线：追涨 → 有人说泡沫 → 资金撤退，方便玩家顺着节奏做
        chain("pl_01", "an_01", 1, 2, 0.35D);   // 玩家举牌 → 学者出来说泡沫
        chain("an_01", "cap_out", 1, 2, 0.40D); // 泡沫论一出 → 资金撤离
        chain("cap_in", "an_02", 1, 2, 0.20D);  // 资金追涨 → 行业巨头泼冷水
        chain("an_02", "cap_out", 1, 3, 0.30D);
        chain("an_03", "cap_in", 1, 2, 0.35D);  // 逆势抄底 → 跟风盘进场

        // ------------------------------------------------------------------ 旧帅再就业 / 玩家换 CEO 的联动
        chain("hr_01", "hr_23", 2, 4, 0.45D);   // 明星 CEO 被顶替 → 被别家公司挖走
        chain("hr_06", "hr_23", 2, 4, 0.45D);   // 高管被带走调查 → 旧 CEO 另寻高就
        chain("hr_10", "hr_23", 2, 4, 0.40D);   // 董事会内斗 → 被换掉的旧 CEO 被挖走
        chain("hr_02", "hr_23", 2, 4, 0.30D);   // 从别家挖来 CEO → 自家被换下的旧 CEO 也被挖走
        chain("hr_16", "hr_23", 2, 4, 0.30D);   // 老 CEO 回归 → 被顶替的那位被别家请走
        chain("hr_23", "pr_31", 2, 4, 0.30D);   // 旧帅带新东家打旧主 → 对手反击
        chain("hr_23", "pd_30", 1, 3, 0.30D);   // 旧帅的人脉带来源源订单
        chain("hr_23", "an_04", 1, 2, 0.30D);   // 券商跟进上调评级
        chain("hr_ex", "cap_out", 1, 2, 0.25D); // 旧东家被看空 → 资金撤离
        chain("hr_24", "fi_41", 1, 3, 0.30D);   // 股权激励 → 回购增持稳股价
        chain("hr_24", "hr_09", 1, 3, 0.25D);   // 绑定核心团队 → 技术大奖

        // ------------------------------------------------------------------ 新增事件 / 专家看多的接续
        chain("pd_32", "pd_26", 1, 3, 0.40D);
        chain("pd_32", "an_04", 1, 2, 0.35D);
        chain("pd_33", "fi_34", 1, 3, 0.35D);
        chain("pd_33", "pr_44", 1, 3, 0.35D);
        chain("fi_44", "fi_41", 1, 3, 0.30D);
        chain("fi_44", "pd_27", 1, 3, 0.25D);
        chain("fi_45", "fi_36", 1, 3, 0.35D);
        chain("fi_45", "fi_24", 2, 4, 0.25D);
        chain("pr_51", "pr_47", 1, 3, 0.30D);
        chain("pr_51", "an_04", 1, 2, 0.35D);
        chain("pr_52", "pr_44", 1, 3, 0.40D);
        chain("pr_52", "fi_34", 2, 4, 0.25D);
        chain("fn_53", "pr_49", 1, 3, 0.35D);
        chain("fn_54", "pd_18", 1, 3, 0.30D);
        chain("sec_26", "fi_21", 2, 4, 0.30D);
        chain("sec_27", "fi_34", 2, 4, 0.30D);
        chain("an_01", "an_05", 1, 2, 0.35D);   // 泡沫论之后，也有学者出来反驳
        chain("an_04", "cap_in", 1, 2, 0.30D);
        chain("an_05", "cap_in", 1, 2, 0.30D);
        chain("an_06", "cap_in", 1, 2, 0.35D);

        // ------------------------------------------------------------------ 把之前没有后续的事件也接进连锁网
        chain("hr_03", "hr_22", 1, 3, 0.35D);
        chain("hr_05", "hr_14", 1, 3, 0.30D);
        chain("hr_06", "hr_18", 1, 3, 0.45D);
        chain("hr_07", "fi_21", 1, 3, 0.30D);
        chain("hr_07", "hr_15", 1, 3, 0.25D);
        chain("hr_08", "pr_37", 1, 3, 0.35D);
        chain("hr_09", "pd_27", 1, 3, 0.40D);
        chain("hr_11", "pr_31", 2, 4, 0.30D);
        chain("hr_12", "pd_17", 1, 3, 0.35D);
        chain("hr_13", "pr_36", 1, 3, 0.30D);
        chain("hr_15", "pr_44", 1, 3, 0.35D);
        chain("hr_18", "hr_23", 1, 3, 0.30D);
        chain("pd_15", "fi_34", 1, 3, 0.35D);
        chain("pd_16", "pr_35", 2, 4, 0.35D);
        chain("pd_17", "pd_26", 1, 3, 0.35D);
        chain("pd_18", "pr_44", 1, 3, 0.35D);
        chain("pd_19", "pr_47", 1, 3, 0.35D);
        chain("pd_20", "pd_29", 1, 3, 0.35D);
        chain("pd_23", "pr_44", 1, 3, 0.35D);
        chain("pd_25", "pr_43", 1, 3, 0.30D);
        chain("pd_26", "pd_30", 1, 3, 0.30D);
        chain("fi_23", "fi_39", 1, 3, 0.35D);
        chain("fi_25", "pr_35", 2, 4, 0.40D);
        chain("fi_26", "fi_38", 1, 3, 0.40D);
        chain("fi_27", "cap_in", 1, 3, 0.35D);
        chain("fi_28", "cap_out", 1, 3, 0.40D);
        chain("fi_29", "fi_41", 1, 3, 0.30D);
        chain("fi_30", "fi_24", 1, 3, 0.35D);
        chain("fi_31", "fi_41", 1, 3, 0.25D);
        chain("fi_37", "fi_41", 1, 3, 0.30D);
        chain("fi_38", "fi_40", 2, 4, 0.30D);
        chain("fi_41", "fi_42", 1, 3, 0.30D);
        chain("pr_34", "cap_in", 1, 3, 0.35D);
        chain("pr_35", "fi_26", 2, 4, 0.35D);
        chain("pr_36", "pr_49", 1, 3, 0.35D);
        chain("pr_37", "pr_44", 1, 3, 0.35D);
        chain("pr_38", "pd_13", 1, 3, 0.35D);
        chain("pr_39", "cap_out", 1, 3, 0.45D);
        chain("pr_40", "fi_26", 2, 4, 0.30D);
        chain("pr_43", "pr_44", 1, 3, 0.35D);
        chain("pr_44", "pr_50", 1, 3, 0.25D);
        chain("pr_45", "pr_42", 1, 3, 0.25D);
        chain("pr_47", "an_04", 1, 2, 0.35D);
        chain("pr_49", "an_04", 1, 2, 0.35D);
        chain("fn_42", "pd_18", 1, 3, 0.25D);
        chain("fn_43", "pr_44", 1, 3, 0.30D);
        chain("fn_44", "fi_21", 1, 3, 0.30D);
        chain("fn_45", "pd_28", 1, 3, 0.25D);
        chain("fn_46", "pr_49", 1, 3, 0.35D);
        chain("fn_48", "fn_50", 1, 3, 0.35D);
        chain("fn_50", "fn_51", 1, 3, 0.25D);

        // ------------------------------------------------------------------ 板块事件的联动
        chain("sec_01", "fi_21", 2, 4, 0.30D);
        chain("sec_02", "fi_34", 2, 4, 0.30D);
        chain("sec_03", "hr_07", 2, 4, 0.30D);
        chain("sec_04", "pd_29", 2, 4, 0.30D);
        chain("sec_05", "fi_36", 2, 4, 0.25D);
        chain("sec_06", "pd_26", 2, 4, 0.30D);
        chain("sec_07", "fi_21", 2, 4, 0.25D);
        chain("sec_08", "fi_21", 2, 4, 0.25D);
        chain("sec_09", "fi_34", 2, 4, 0.25D);
        chain("sec_10", "fi_34", 2, 4, 0.30D);
        chain("sec_11", "pd_17", 2, 4, 0.35D);
        chain("sec_12", "pr_49", 2, 4, 0.30D);
        chain("sec_13", "pd_29", 2, 4, 0.30D);
        chain("sec_14", "pr_32", 2, 4, 0.30D);
        chain("sec_15", "fi_21", 2, 4, 0.30D);
        chain("sec_16", "fi_34", 2, 4, 0.30D);
        chain("sec_17", "pr_47", 2, 4, 0.25D);
        chain("sec_18", "pd_29", 2, 4, 0.30D);
        chain("sec_19", "pd_26", 2, 4, 0.25D);
        chain("sec_20", "fi_21", 2, 4, 0.30D);
        chain("sec_21", "pr_32", 2, 4, 0.30D);
        chain("sec_23", "pd_29", 2, 4, 0.30D);
        chain("sec_24", "fi_34", 2, 4, 0.25D);
        chain("cap_out", "an_03", 1, 2, 0.30D);
        chain("fi_34", "fi_32", 1, 3, 0.35D);
        chain("pl_02", "cap_out", 1, 2, 0.35D);
        chain("hr_17", "hr_21", 2, 4, 0.30D);

        // ------------------------------------------------------------------ 新增事件 / 玩家活动 / 打脸线的连锁
        chain("hr_25", "pd_37", 1, 3, 0.35D);
        chain("hr_25", "an_04", 1, 2, 0.30D);
        chain("hr_26", "hr_18", 1, 3, 0.40D);
        chain("hr_27", "fi_46", 1, 3, 0.30D);
        chain("hr_27", "pr_53", 1, 3, 0.25D);
        chain("pd_34", "cap_in", 1, 3, 0.35D);
        chain("pd_34", "an_04", 1, 2, 0.30D);
        chain("pd_35", "fi_46", 1, 3, 0.30D);
        chain("pd_36", "fi_49", 1, 3, 0.40D);
        chain("pd_36", "pr_54", 1, 3, 0.35D);
        chain("pd_37", "pd_34", 1, 3, 0.35D);
        chain("fi_46", "cap_in", 1, 3, 0.35D);
        chain("fi_47", "fi_49", 1, 3, 0.35D);
        chain("fi_48", "fi_39", 1, 3, 0.30D);
        chain("fi_49", "fi_26", 1, 3, 0.35D);
        chain("pr_53", "pr_49", 1, 3, 0.30D);
        chain("pr_54", "fi_34", 1, 3, 0.35D);
        chain("pr_55", "pr_49", 1, 3, 0.35D);
        chain("pr_56", "fi_26", 1, 3, 0.35D);
        chain("pr_56", "pr_35", 1, 3, 0.30D);
        chain("fn_55", "pr_49", 1, 3, 0.35D);
        chain("fn_56", "fn_53", 1, 3, 0.30D);
        chain("sec_28", "pd_35", 2, 4, 0.30D);
        chain("sec_29", "fi_34", 2, 4, 0.30D);
        chain("sec_30", "pr_49", 2, 4, 0.25D);
        chain("sec_31", "fi_34", 2, 4, 0.30D);
        chain("sec_32", "pd_34", 2, 4, 0.30D);
        chain("sec_33", "fi_34", 2, 4, 0.30D);
        chain("sec_34", "pd_37", 2, 4, 0.30D);
        chain("sec_35", "fi_47", 2, 4, 0.30D);
        // 玩家活动：举牌之后容易引出泡沫之争，清仓之后资金撤离
        chain("pl_05", "an_01", 1, 2, 0.35D);
        chain("pl_05", "cap_in", 1, 2, 0.30D);
        chain("pl_03", "cap_out", 1, 2, 0.40D);
        chain("pl_03", "pl_02", 1, 2, 0.30D);
        chain("pl_04", "an_02", 1, 2, 0.30D);
        chain("pl_04", "pl_01", 1, 2, 0.30D);
        chain("pl_06", "pr_49", 1, 2, 0.40D);
        chain("pl_06", "an_01", 1, 3, 0.35D);
        chain("pl_07", "pr_49", 1, 2, 0.45D);
        chain("pl_07", "pl_06", 1, 2, 0.30D);
        chain("pl_08", "cap_out", 1, 2, 0.40D);
        // 「打脸」不按概率乱出：只有 CapitalFlow 的泡沫观察确认行情真的继续涨了才会发 an_07 / an_08
        chain("an_07", "cap_in", 1, 2, 0.40D);
        chain("an_07", "an_04", 1, 2, 0.30D);
        chain("an_08", "cap_in", 1, 2, 0.30D);

        // ------------------------------------------------------------------ 新增：行业向的板块新闻（每条都配了对应的画面）
        // 以前板块新闻基本靠「木箱 / 工厂 / 人群」三张图轮着用，
        // 这一批按各自的行业画：纺织木箱、粮食麦穗、影视胶片、医药药丸……
        sector("sec_36", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "textile", true);
        sector("sec_37", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, "food", true);
        sector("sec_38", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "media", true);
        sector("sec_39", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "entertainment", true);
        sector("sec_40", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "medical", true);
        sector("sec_41", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, "education", true);
        sector("sec_42", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "dining", true);
        sector("sec_43", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "realestate", true);
        sector("sec_44", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "auto", true);
        sector("sec_45", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "aviation", true);
        sector("sec_46", MarketEvent.Category.SECTOR, MarketEvent.Direction.BULL, MarketEvent.Magnitude.MEDIUM, 3, "chip", true);
        sector("sec_47", MarketEvent.Category.SECTOR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 3, "coal", true);

        // ------------------------------------------------------------------ 新增：财务 / 公关 / 趣味
        add("fi_50", MarketEvent.Category.FINANCE, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);
        add("fi_51", MarketEvent.Category.FINANCE, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.MEDIUM, 2, false);
        add("pr_57", MarketEvent.Category.PR, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 3, false);
        add("fn_57", MarketEvent.Category.FUN, MarketEvent.Direction.BEAR, MarketEvent.Magnitude.SMALL, 2, false);
        add("fn_58", MarketEvent.Category.FUN, MarketEvent.Direction.BULL, MarketEvent.Magnitude.SMALL, 3, false);

        // ------------------------------------------------------------------ 新增事件接进连锁网（含「板块 → 个股 → 再连锁」的接力）
        chain("sec_36", "fi_21", 2, 4, 0.30D);   // 纺织出口回暖 → 财报超预期
        chain("sec_36", "hr_05", 1, 3, 0.25D);   // 工厂赶货 → 普调工资
        chain("sec_37", "fi_34", 2, 4, 0.30D);   // 原料涨价 → 业绩预警
        chain("sec_37", "pr_32", 1, 3, 0.25D);   // 成本上升 → 价格战
        chain("sec_38", "pr_49", 1, 3, 0.30D);   // 收视夺冠 → 关注度上升
        chain("sec_38", "fi_21", 2, 4, 0.25D);
        chain("sec_38", "sec_12", 2, 4, 0.20D);  // 节目火了 → 影视板块跟着热
        chain("sec_39", "fi_34", 2, 4, 0.30D);   // 影院淡季 → 业绩预警
        chain("sec_39", "fi_32", 1, 3, 0.25D);   // 淡季没收成 → 拖欠货款
        chain("sec_40", "pd_26", 1, 3, 0.35D);   // 新药获批 → 追加订单
        chain("sec_40", "an_04", 1, 2, 0.30D);   // 券商上调评级
        chain("sec_40", "sec_31", 2, 4, 0.20D);  // 新药获批 → 医疗板块利空消息
        chain("sec_41", "pr_49", 1, 3, 0.25D);   // 报名爆满 → 关注度上升
        chain("sec_41", "sec_30", 2, 4, 0.20D);  // 教育板块再起一波
        chain("sec_42", "pd_34", 1, 3, 0.30D);   // 门店排队 → 开新店
        chain("sec_42", "pr_47", 1, 3, 0.25D);   // 门口长队 → 媒体正面报道
        chain("sec_43", "fi_41", 1, 3, 0.30D);   // 开盘售罄 → 回购增持
        chain("sec_43", "sec_04", 2, 4, 0.20D);  // 地产板块继续回暖
        chain("sec_44", "pd_26", 1, 3, 0.35D);   // 新车型爆单 → 追加订单
        chain("sec_44", "hr_05", 1, 3, 0.20D);   // 加线赶工 → 普调工资
        chain("sec_45", "fi_21", 2, 4, 0.25D);   // 客座率走高 → 财报超预期
        chain("sec_45", "sec_15", 2, 4, 0.20D);  // 航空板块再起一波
        chain("sec_46", "pd_35", 1, 3, 0.30D);   // 芯片送样 → 大单
        chain("sec_46", "an_04", 1, 2, 0.30D);
        chain("sec_47", "fi_34", 1, 3, 0.35D);   // 矿区起火 → 业绩预警
        chain("sec_47", "pr_46", 1, 3, 0.30D);   // 起火停产 → 环保整改
        chain("fi_50", "fi_41", 1, 3, 0.30D);    // 低息授信 → 回购增持
        chain("fi_50", "pd_29", 1, 3, 0.25D);    // 有资金了 → 新品发布
        chain("fi_51", "fi_49", 1, 3, 0.35D);    // 资金被挪用 → 问询函
        chain("fi_51", "fi_26", 2, 4, 0.30D);    // → 审计拒绝意见（两步接力）
        chain("pr_57", "pr_44", 1, 3, 0.35D);    // 违章被拍 → 客服被问爆
        chain("pr_57", "fi_34", 2, 4, 0.20D);
        chain("fn_57", "fi_21", 1, 3, 0.25D);    // 电费翻倍 → 财报不及预期
        chain("fn_57", "pd_18", 1, 3, 0.30D);    // 服务器被占 → 业务卡顿
        chain("fn_58", "pr_47", 1, 3, 0.30D);    // 保安救人 → 媒体正面报道
        chain("fn_58", "an_04", 1, 2, 0.25D);

        // ------------------------------------------------------------------ 再补一层：把老事件之间更容易发生的接力也连上
        chain("pd_12", "fi_21", 1, 3, 0.35D);    // 新品卖爆 → 财报超预期
        chain("pd_29", "fi_21", 2, 4, 0.30D);
        chain("pd_29", "an_04", 1, 2, 0.30D);
        chain("hr_07", "pr_47", 1, 3, 0.25D);
        chain("hr_27", "pr_47", 1, 3, 0.25D);
        chain("fn_49", "pd_34", 1, 3, 0.30D);    // 吉祥物走红 → 顺势开新店
        chain("pr_47", "sec_03", 2, 4, 0.20D);   // 正面报道 → 传媒板块
        chain("pr_49", "cap_in", 1, 3, 0.35D);
        chain("pr_49", "pr_53", 2, 4, 0.20D);
        chain("fi_21", "an_04", 1, 2, 0.35D);
        chain("fi_21", "cap_in", 1, 3, 0.30D);
        chain("fi_41", "an_04", 1, 2, 0.30D);
        chain("pd_17", "fi_34", 2, 4, 0.20D);
        // 板块之间的接力：行业新闻之后，同一条产业链上的行业跟着出新闻
        chain("sec_01", "sec_47", 1, 3, 0.20D);  // 煤炭板块 → 矿区事故
        chain("sec_02", "sec_36", 1, 3, 0.25D);  // 纺织板块 → 出口回暖
        chain("sec_07", "sec_37", 1, 3, 0.25D);  // 食品板块 → 收成不好
        chain("sec_10", "sec_40", 1, 3, 0.25D);  // 医疗板块 → 新药获批
        chain("sec_11", "sec_46", 1, 3, 0.25D);  // 芯片板块 → 新芯片流片
        chain("sec_12", "sec_38", 1, 3, 0.25D);  // 影视板块 → 收视夺冠
        chain("sec_15", "sec_45", 1, 3, 0.25D);  // 航空板块 → 新航线
        chain("sec_17", "sec_41", 1, 3, 0.25D);  // 教育板块 → 报名爆满
        chain("sec_18", "sec_46", 2, 4, 0.20D);  // 绿电板块 → 芯片扩产
        chain("sec_19", "sec_42", 1, 3, 0.25D);  // 餐饮板块 → 招牌菜上榜
        chain("sec_20", "sec_44", 1, 3, 0.25D);  // 汽车板块 → 新车型爆单
        chain("sec_04", "sec_43", 1, 3, 0.25D);  // 地产板块 → 新盘售罄
        chain("sec_28", "sec_46", 1, 3, 0.25D);  // 芯片利好 → 新芯片流片
    }

    public static List<MarketEvent> all() {
        return List.copyOf(ALL);
    }

    public static MarketEvent byId(String id) {
        return id == null ? null : BY_ID.get(id);
    }

    /** 全部事件 id（测试模式的命令补全用）。 */
    public static List<String> ids() {
        return List.copyOf(BY_ID.keySet());
    }

    /** 所有可能被随机抽中的事件权重之和（系统新闻权重是 0，不算）。 */
    public static int totalWeight() {
        int total = 0;
        for (MarketEvent event : ALL) {
            total += Math.max(0, event.weight());
        }
        return total;
    }

    /**
     * 按权重抽一条「现在能发生」的事件：{@code eligible} 不通过的直接跳过，
     * 不会为了凑数硬发一条不符合条件的新闻。
     */
    public static MarketEvent pick(java.util.Random random, Predicate<MarketEvent> eligible) {
        int total = 0;
        for (MarketEvent event : ALL) {
            if (event.weight() > 0 && eligible.test(event)) {
                total += event.weight();
            }
        }
        if (total <= 0) {
            return null;
        }
        int roll = random.nextInt(total);
        for (MarketEvent event : ALL) {
            if (event.weight() <= 0 || !eligible.test(event)) {
                continue;
            }
            roll -= event.weight();
            if (roll < 0) {
                return event;
            }
        }
        return null;
    }

    /** 某条事件的全部后续事件（可能没有）。 */
    public static List<Chain> chainsFrom(String eventId) {
        List<Chain> out = new ArrayList<>(2);
        for (Chain chain : CHAINS) {
            if (chain.triggerId().equals(eventId)) {
                out.add(chain);
            }
        }
        return out;
    }

    public static List<Chain> chains() {
        return List.copyOf(CHAINS);
    }
}
