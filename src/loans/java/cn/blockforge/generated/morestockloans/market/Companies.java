package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import cn.blockforge.generated.sharedstockexchange.market.Stocks;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 交易所里所有公司的「挂牌资料」门面：静态的八家老公司 + 服务器运行时上市的新公司。
 *
 * <p>主模组原来直接拿物品名当公司名（铁、铜、红石……），看起来像在买卖矿石，
 * 不像公司。这里给每只股票配一家现实产业里的公司：煤矿、织布厂、自媒体公司、
 * 房地产、数字科技……名字和代码都是虚构的，故意避开现实中的企业名，免得撞到真公司。
 *
 * <p><b>八家老公司</b>的名字和行业写在语言文件里（可以跟着切换语言），图标是专门画的；
 * <b>新上市的公司</b>名字由服务器随机生成，图标是界面上用代码现画的（见
 * {@code DynamicLogoRenderer}），所以这里只存名字字符串，不走语言键。
 *
 * <p>名单本身由服务器维护：服务器每次上市/退市都会把它同步给客户端（见
 * {@code NewsSnapshotPayload}）。没收到名单时，客户端手里就是默认的八家，
 * 界面不会空着，也不会因为「认不出某只股票」而崩掉。
 */
public final class Companies {
    /** 一家公司的公开资料。{@code name} 为空串表示「名字在语言文件里」。 */
    public record Info(String stockId, String name, String symbol, String sectorId,
                       boolean listed, boolean flagship, double basePrice, long totalShares, String itemId,
                       int logoStyle) {

        /** 用于图标、详情页的股票定义（和主模组同一个 record，字段含义一致）。 */
        public StockDefinition definition() {
            return new StockDefinition(this.stockId, this.itemId, this.basePrice, this.totalShares);
        }
    }

    /** 八家老公司：id → 行业。顺序就是交易所里主板的前八行。 */
    private static final Map<String, String> BASE_SECTORS = new LinkedHashMap<>();
    /** 老公司的股票代码，写死，方便玩家记。 */
    private static final Map<String, String> BASE_SYMBOLS = new LinkedHashMap<>();
    private static final Map<String, Info> BASE = new LinkedHashMap<>();
    /** 当前全服名单（服务器上是存档里的，客户端上是服务器同步过来的）。 */
    private static final Map<String, Info> CURRENT = Collections.synchronizedMap(new LinkedHashMap<>());

    static {
        // 顺序和主模组的 8 只股票一一对应：煤矿、织布厂、自媒体、房地产、数字科技、水泥、粮油、物流
        BASE_SECTORS.put("iron", "coal");
        BASE_SECTORS.put("copper", "textile");
        BASE_SECTORS.put("redstone", "media");
        BASE_SECTORS.put("lapis", "realestate");
        BASE_SECTORS.put("gold", "tech");
        BASE_SECTORS.put("diamond", "cement");
        BASE_SECTORS.put("emerald", "food");
        BASE_SECTORS.put("ender_pearl", "logistics");

        BASE_SYMBOLS.put("iron", "TSM");
        BASE_SYMBOLS.put("copper", "JYZ");
        BASE_SYMBOLS.put("redstone", "XHZ");
        BASE_SYMBOLS.put("lapis", "ATF");
        BASE_SYMBOLS.put("gold", "YZK");
        BASE_SYMBOLS.put("diamond", "PSS");
        BASE_SYMBOLS.put("emerald", "KHL");
        BASE_SYMBOLS.put("ender_pearl", "SJL");

        // 先碰一下 Stocks.ALL，保证主模组静态初始化已经跑完（Mixin 会在那一刻把 8 家老公司
        // 的原始定义抄进 StockRoster）。这里不要调 Stocks 的方法：那些方法里注入了对本类的
        // 调用，会在本类还没初始化完时绕回来。
        Stocks.ALL.size();
        List<StockDefinition> baseDefinitions = StockRoster.baseDefinitions();
        if (baseDefinitions.isEmpty()) {
            // Mixin 没生效时的兜底：直接用主模组原本的静态表
            baseDefinitions = Stocks.ALL;
        }
        for (StockDefinition definition : baseDefinitions) {
            String sector = BASE_SECTORS.get(definition.id());
            if (sector == null) {
                continue;
            }
            BASE.put(definition.id(), new Info(definition.id(), "", BASE_SYMBOLS.get(definition.id()),
                    sector, true, true, definition.basePrice(), definition.totalShares(),
                    definition.itemId(), -1));
        }
        CURRENT.putAll(BASE);
    }

    private Companies() {
    }

    /** 八家老公司的 id（顺序固定）。 */
    public static List<String> baseIds() {
        return List.copyOf(BASE.keySet());
    }

    /** 八家老公司的原始资料；不是老公司返回 null。 */
    public static Info base(String stockId) {
        return stockId == null ? null : BASE.get(stockId);
    }

    public static boolean flagship(String stockId) {
        return stockId != null && BASE.containsKey(stockId);
    }

    /**
     * 用服务器同步来的名单整体替换。{@code roster} 里必须包含八家老公司（服务器会保证），
     * 万一没带全，老公司会从 {@link #BASE} 补回来，界面不会突然少几家。
     */
    public static void replaceRoster(List<Info> roster) {
        synchronized (CURRENT) {
            CURRENT.clear();
            CURRENT.putAll(BASE);
            if (roster == null) {
                return;
            }
            for (Info info : roster) {
                if (info == null || info.stockId() == null || info.stockId().isEmpty()) {
                    continue;
                }
                Info base = BASE.get(info.stockId());
                // 老公司的名字、图标永远用主模组的，不被同步数据覆盖
                CURRENT.put(info.stockId(), base != null ? base : info);
            }
        }
        // 名单变了：同步给股票总表（全量 / 主界面窗口都从它读）
        StockRoster.sync();
    }

    /** 恢复成只有八家老公司（换存档、断线时用）。 */
    public static void resetRoster() {
        synchronized (CURRENT) {
            CURRENT.clear();
            CURRENT.putAll(BASE);
        }
        StockRoster.sync();
    }

    /** 当前名单（上市顺序：八家老公司在最前面，后面按上市时间）。 */
    public static List<Info> all() {
        synchronized (CURRENT) {
            return List.copyOf(CURRENT.values());
        }
    }

    /** 当前还在交易的公司。 */
    public static List<Info> listed() {
        List<Info> out = new ArrayList<>();
        synchronized (CURRENT) {
            for (Info info : CURRENT.values()) {
                if (info.listed()) {
                    out.add(info);
                }
            }
        }
        return out;
    }

    public static boolean known(String stockId) {
        return stockId != null && CURRENT.containsKey(stockId);
    }

    public static Info info(String stockId) {
        return stockId == null ? null : CURRENT.get(stockId);
    }

    /** 新公司的股票 id 形如 {@code dyn_1}：只认这个前缀去服务器存档里补查，老公司不走冤枉路。 */
    public static boolean isDynamicId(String stockId) {
        return stockId != null && stockId.startsWith("dyn_");
    }

    /**
     * 查一家公司：先看手里这份名单，查不到再回服务器存档里补一次。
     *
     * <p><b>为什么需要这一步</b>：交易时主模组会先问「这只股票是什么」（{@code Stocks.byId}），
     * 它只认我们这份名单。名单是服务器同步过来的，正常情况都在；但只要有一次没同步上
     * （换存档、刚上市那一瞬间、单人存档里客户端把静态名单清过一次），
     * 买单就会被判成「没有这只股票：dyn_1」——玩家看到的就是「新公司的股票买不了」。
     *
     * <p>这里兜住这种情况：名单里没有、但 id 是新公司，就去服务器存档里现查，
     * 查到顺手补进名单。客户端上拿不到服务器（专有服务器里客户端没有它），
     * 直接返回 null，行为和以前完全一样。
     */
    public static Info resolve(String stockId) {
        if (stockId == null || stockId.isEmpty()) {
            return null;
        }
        Info info = CURRENT.get(stockId);
        if (info != null) {
            return info;
        }
        if (!isDynamicId(stockId)) {
            return null;
        }
        Info fromServer = serverInfo(stockId);
        if (fromServer != null) {
            CURRENT.put(stockId, fromServer);
        }
        return fromServer;
    }

    /** 去服务器存档里查一家新公司；拿不到服务器（客户端）或存档坏了就返回 null。 */
    private static Info serverInfo(String stockId) {
        try {
            net.minecraft.server.MinecraftServer server =
                    net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server == null) {
                return null;
            }
            CompanyState state = MarketEventManager.data(server).company(stockId);
            return state == null ? null : state.info();
        } catch (RuntimeException | LinkageError exception) {
            // 服务器还没起来、存档读不出来：退回「不认识这只股票」，和以前一样，不往上抛
            return null;
        }
    }

    public static String symbolOf(String stockId) {
        Info info = info(stockId);
        return info == null || info.symbol() == null || info.symbol().isEmpty() ? "???" : info.symbol();
    }

    public static String sectorId(String stockId) {
        Info info = info(stockId);
        return info == null ? "" : info.sectorId();
    }

    /** 这家公司抽中的图标风格下标；不认识或老公司返回 -1（画的时候按代码算固定风格）。 */
    public static int logoStyle(String stockId) {
        Info info = info(stockId);
        return info == null ? -1 : info.logoStyle();
    }

    /**
     * 这家公司在语言文件里的名字键；新公司直接返回它的名字（没有对应语言键时，
     * Minecraft 会把键原样显示出来，正好就是公司名）；不认识的返回 null，
     * 让 Mixin 退回主模组原来的键（以后主模组加股票也不会显示成空名字）。
     */
    public static String nameKey(String stockId) {
        if (stockId == null) {
            return null;
        }
        Info info = CURRENT.get(stockId);
        if (info == null) {
            return null;
        }
        if (info.flagship()) {
            return "stock.more_stock_loans." + stockId;
        }
        return info.name() == null || info.name().isEmpty() ? null : info.name();
    }

    /** 行业名字的语言键（煤矿 / 织布厂 / 自媒体公司……）。 */
    public static String sectorKey(String stockId) {
        Info info = info(stockId);
        return info == null ? null : sectorNameKey(info.sectorId());
    }

    public static String sectorNameKey(String sectorId) {
        return sectorId == null || sectorId.isEmpty() ? null : "stock.more_stock_loans.sector." + sectorId;
    }

    /** 全部行业 id（给新公司随机抽行业用）。 */
    public static List<String> sectorIds() {
        return List.of("coal", "textile", "media", "realestate", "tech", "cement",
                "food", "logistics", "energy", "medical", "chip", "entertainment",
                "retail", "aviation", "education", "greenenergy", "dining", "auto");
    }
}
