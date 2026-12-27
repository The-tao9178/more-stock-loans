package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.MarketEvent;
import cn.blockforge.generated.morestockloans.market.MarketEvents;
import cn.blockforge.generated.morestockloans.market.MarketEventManager;
import cn.blockforge.generated.morestockloans.net.NewsSnapshotPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * 把「事件 id / 公司 id」翻译成玩家能看的文字。
 *
 * <p>报纸、手机 App、股票详情页都用这一份规则，不会一处显示公司名、一处显示铁/铜。
 * 每次取翻译都会查一次语言表（Minecraft 的翻译表本身有缓存），换界面语言会立刻跟着变。
 */
public final class NewsText {
    private NewsText() {
    }

    /** 公司名（已经按当前语言翻译好）。 */
    public static String company(String stockId) {
        if (stockId == null || stockId.isEmpty()) {
            return Component.translatable("news.more_stock_loans.market").getString();
        }
        if (!Companies.known(stockId)) {
            // 公司档案被彻底删除后，旧报纸里只剩这条新闻记录：给个柔和的占位名，不显示内部 id
            return Component.translatable("news.more_stock_loans.deleted_company").getString();
        }
        String key = Companies.nameKey(stockId);
        return key == null ? stockId : Component.translatable(key).getString();
    }

    public static String symbol(String stockId) {
        return Companies.symbolOf(stockId);
    }

    /** 公司所在行业（煤矿 / 织布厂 / 自媒体公司……）；不认识的 id 返回空串。 */
    public static String sector(String stockId) {
        String key = Companies.sectorKey(stockId);
        return key == null ? "" : Component.translatable(key).getString();
    }

    /**
     * 报道这条新闻的记者。按公司 id 固定选一个，所以同一家公司每次翻开报纸
     * 都是同一位记者署名，不会每帧换人（也方便缓存）。
     */
    public static String reporter(String stockId) {
        int index = Math.floorMod(stockId == null ? 0 : stockId.hashCode(), REPORTER_COUNT);
        return Component.translatable("news.more_stock_loans.reporter." + index).getString();
    }

    /** 本期责任编辑；按期号轮换，同一期怎么翻都是同一个人。 */
    public static String editor(int issue) {
        int index = Math.floorMod(issue, EDITOR_COUNT);
        return Component.translatable("news.more_stock_loans.editor." + index).getString();
    }

    private static final int REPORTER_COUNT = 5;
    private static final int EDITOR_COUNT = 3;

    /** 事件正文（当前语言）。 */
    public static String headline(String eventId) {
        if (eventId == null || eventId.isEmpty()) {
            return "";
        }
        return Component.translatable(MarketEventManager.eventTextKey(eventId)).getString();
    }

    /** 报道体裁（快讯 / 消息 / 通讯 / 评论 / 简讯）；认不出的事件返回空串。 */
    public static String genre(String eventId) {
        MarketEvent event = MarketEvents.byId(eventId);
        return event == null ? "" : Component.translatable(event.genre().langKey()).getString();
    }

    /** 体裁的内部 id（flash / report / feature / comment / brief），排版分支用。 */
    public static String genreId(String eventId) {
        MarketEvent event = MarketEvents.byId(eventId);
        return event == null ? "" : event.genre().name().toLowerCase(java.util.Locale.ROOT);
    }

    /**
     * 正文细节：这条新闻具体是怎么发生的（一到两句）。
     *
     * <p>不是每条事件都写了细节（上市公告这种本来就没细节），取不到就返回空串，
     * 界面自动少写一段，绝不会把语言键原样印在报纸上。
     */
    public static String detail(String eventId) {
        return optional("news.more_stock_loans.detail." + eventId);
    }

    /** 收尾那句话：写得像记者的冷幽默，不是系统的「分析师认为」。取不到返回空串。 */
    public static String quip(String eventId) {
        return optional("news.more_stock_loans.quip." + eventId);
    }

    /** 语言文件里没有这个键时，Minecraft 会把键原样返回：这里认出来当「没有」。 */
    private static String optional(String key) {
        if (key == null || key.isEmpty()) {
            return "";
        }
        String text = Component.translatable(key).getString();
        return text.equals(key) ? "" : text;
    }

    /**
     * 「当事人：XXX」那一句。玩家大额买卖、资金进出、学者/巨头表态这些新闻会带当事人；
     * 普通随机事件没有当事人，返回空串（报纸自动少写一段，不会印出空标签）。
     */
    public static String actor(String actor) {
        if (actor == null || actor.isBlank()) {
            return "";
        }
        return Component.translatable("news.more_stock_loans.actor.line", actor).getString();
    }

    /** 板块名（煤炭 / 纺织 / 传媒……）；空 id 返回空串。 */
    public static String sectorName(String sectorId) {
        if (sectorId == null || sectorId.isEmpty()) {
            return "";
        }
        return Component.translatable("stock.more_stock_loans.sector." + sectorId).getString();
    }

    /**
     * 金额：和主模组的行情界面一样取整显示，省得一行里挤一串小数。
     *
     * <p>数字大到离谱时（股神面板把公司强度拉满，股价能到几十亿）整串印出来会把
     * 旁边的价格、涨跌幅、市值全挤到一起叠成一团，所以超过一万就缩写成
     * 「12.3万 / 6.00亿」（英文界面用 K / M / B）；小数目照旧带千位逗号。
     */
    public static String emc(double value) {
        if (!Double.isFinite(value)) {
            return "-";
        }
        double abs = Math.abs(value);
        if (zhNumbers()) {
            if (abs >= 1.0E8D) {
                return trimZeros(value / 1.0E8D, 2) + "\u4EBF";
            }
            if (abs >= 1.0E4D) {
                return trimZeros(value / 1.0E4D, 1) + "\u4E07";
            }
            return String.format(Locale.ROOT, "%,d", Math.round(value));
        }
        if (abs >= 1.0E9D) {
            return trimZeros(value / 1.0E9D, 2) + "B";
        }
        if (abs >= 1.0E6D) {
            return trimZeros(value / 1.0E6D, 2) + "M";
        }
        if (abs >= 1.0E4D) {
            return trimZeros(value / 1.0E3D, 1) + "K";
        }
        return String.format(Locale.ROOT, "%,d", Math.round(value));
    }

    /** 当前界面是不是中文（中文用「万 / 亿」，别的语言用 K / M / B）。 */
    private static boolean zhNumbers() {
        String lang = language();
        return lang != null && lang.toLowerCase(Locale.ROOT).startsWith("zh");
    }

    /** 缩写用的数字：四舍五入到指定位数，末尾多余的 0 和小数点去掉（6.00 → 6）。 */
    private static String trimZeros(double value, int decimals) {
        String text = String.format(Locale.ROOT, decimals == 2 ? "%.2f" : "%.1f", value);
        int end = text.length();
        while (end > 0 && text.charAt(end - 1) == '0') {
            end--;
        }
        if (end > 0 && text.charAt(end - 1) == '.') {
            end--;
        }
        return text.substring(0, end);
    }

    /** 相对参考价（锚定价 / 发行价）的涨跌基点：+600 = 涨 6%。 */
    public static int changeBasisPoints(cn.blockforge.generated.morestockloans.net.BoardPayload.Row row) {
        if (row == null || row.reference() <= 0.0D) {
            return 0;
        }
        double ratio = row.price() / row.reference() - 1.0D;
        // 先夹再转 int：Math.round 回来的是 long，股价翻了几万倍时直接 (int) 会截断成乱七八糟的数
        long basisPoints = Math.round(ratio * 10000.0D);
        return (int) Math.max(-1_000_000_000L, Math.min(1_000_000_000L, basisPoints));
    }

    /** 分类名（人事 / 产品 / 财务……）。 */
    public static String category(String eventId) {
        MarketEvent event = MarketEvents.byId(eventId);
        return event == null ? "" : Component.translatable(event.category().langKey()).getString();
    }

    /** CEO 名字；空串显示「空缺」。 */
    public static String ceo(String name) {
        return name == null || name.isBlank()
                ? Component.translatable("news.more_stock_loans.ceo_vacant_short").getString()
                : name;
    }

    /** 公司快照里的 CEO 行：空档期时带上「大约 X 分钟后上任」的倒计时文案。 */
    public static String ceo(cn.blockforge.generated.morestockloans.net.NewsSnapshotPayload.CompanyView company) {
        if (company == null) {
            return ceo("");
        }
        if (company.ceo() != null && !company.ceo().isBlank()) {
            return company.ceo();
        }
        int seconds = company.ceoVacancySeconds();
        if (seconds > 0) {
            int minutes = Math.max(1, (seconds + 59) / 60);
            return Component.translatable("news.more_stock_loans.ceo_vacant_eta", minutes).getString();
        }
        return ceo(company.ceo());
    }

    /** 百分比：0.06 → ▲ +6.0% / ▼ -6.0%，颜色由调用方按正负给。 */
    public static String percent(int basisPoints) {
        String arrow = basisPoints >= 0 ? "\u25B2 +" : "\u25BC ";
        return arrow + percentMagnitude(Math.abs(basisPoints) / 100.0D) + "%";
    }

    /** 不带箭头的百分比：6.0%（正文里用，前面已经写了「上涨 / 下跌」）。 */
    public static String percentAbs(int basisPoints) {
        return percentMagnitude(Math.abs(basisPoints) / 100.0D) + "%";
    }

    /**
     * 百分比数字本体。涨到一万 % 以上（股神面板调高强度就会出现）就缩写成
     * 「1756万%」（英文界面 17.6M%），不然一串数字会把旁边的价格列顶掉。
     */
    private static String percentMagnitude(double percent) {
        if (percent >= 1.0E4D) {
            if (zhNumbers()) {
                return percent >= 1.0E8D
                        ? trimZeros(percent / 1.0E8D, 2) + "\u4EBF"
                        : trimZeros(percent / 1.0E4D, 1) + "\u4E07";
            }
            return percent >= 1.0E6D
                    ? trimZeros(percent / 1.0E6D, 2) + "M"
                    : trimZeros(percent / 1.0E3D, 1) + "K";
        }
        return String.format(Locale.ROOT, "%.1f", percent);
    }

    /** 「游戏日 N」这种日期。 */
    public static String day(int day) {
        return Component.translatable("news.more_stock_loans.date", day).getString();
    }

    /** 当前界面语言，换语言时让界面重算缓存。 */
    public static String language() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getLanguageManager() == null) {
            return "";
        }
        return minecraft.getLanguageManager().getSelected();
    }
}
