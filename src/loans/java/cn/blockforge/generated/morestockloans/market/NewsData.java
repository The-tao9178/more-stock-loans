package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import cn.blockforge.generated.sharedstockexchange.market.Stocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 「股市热点」的服务器存档：全部公司档案（人事 + 挂牌资料 + 隐藏体质）+ 报纸库存 +
 * 待触发的连锁事件 + 上市/退市的节奏。
 *
 * <p>和主模组的行情存档分开存一份，互不干扰。读档时做了三层兜底：
 * <ul>
 *   <li>条数上限：新闻最多 {@link #MAX_ITEMS} 条、连锁最多 {@link #MAX_PENDING} 条，
 *       公司最多 {@link #MAX_COMPANIES} 家，坏存档塞一万条也不会把客户端/界面拖垮；</li>
 *   <li>公司 id / 事件 id 都按字符串存，认不出来就跳过，不会因为删了一条事件就读档崩溃；</li>
 *   <li>名字/文本有长度上限，异常字符也会被清掉；老版本存档缺的字段按默认值补。</li>
 * </ul>
 */
public final class NewsData extends SavedData {
    public static final String NAME = "more_stock_loans_news";
    /** 报纸最多留多少条历史：再多客户端包和界面都开始变重。 */
    public static final int MAX_ITEMS = 60;
    /** 待触发的连锁最多排多少条。 */
    public static final int MAX_PENDING = 24;
    /** 全市场公司总数上限：八家老公司 + 最多十二家新公司。 */
    public static final int MAX_COMPANIES = 20;
    /** 名字/文本的最大长度，防止坏存档把界面撑爆。 */
    private static final int MAX_NAME = 48;

    public static final SavedData.Factory<NewsData> FACTORY =
            new SavedData.Factory<>(NewsData::new, NewsData::load);

    /** 公司档案，顺序 = 挂牌顺序：八家老公司永远在最前面。 */
    private final Map<String, CompanyState> companies = new LinkedHashMap<>();
    private final List<NewsItem> items = new ArrayList<>();
    private final List<PendingChain> pending = new ArrayList<>();
    private int issue = 1;
    private long nextEventTick = -1L;
    private long nextCycleTick = -1L;
    /** 下一轮「资金流动」的时间（tick）：0 / 负数表示还没排过，由 CapitalFlow 自己初始化。 */
    private long nextFlowTick = -1L;
    /** 新公司的 id 序号：dyn_1、dyn_2……只增不减，退市后也不会复用。 */
    private int nextSerial = 1;
    /** 稿子的永久编号：只增不减，玩家删掉自己那份记录时靠它定位，不会删错。 */
    private long nextItemId = 1L;
    /**
     * 测试模式：打开后报纸和命令里会显示公司的隐藏评级，房主还能手动触发事件、上市、退市。
     * 默认关闭——普通玩家既看不到，也不知道有这回事。
     */
    private boolean testMode;

    /**
     * 事件刷新间隔（tick）：0 = 用默认的 {@link MarketEventManager#EVENT_INTERVAL_TICKS}。
     * 这是「股神」面板里玩家自己调的，调小之后新闻出得更密，方便测试。
     */
    private int eventIntervalTicks = 0;
    /**
     * 自定义模式（默认关闭，跟测试模式一起保存在存档里）：
     * 打开后可以直接在报纸界面里让某家公司退市或发生指定事件，不用每次都开面板。
     */
    private boolean customMode;

    /** 八家老公司发行价迁移到哪一版了；0 = 还没迁过（见 {@link InitialPrices#migrate}）。 */
    private int priceRevision;

    /** 等待触发的一条连锁事件。 */
    public record PendingChain(String followUpId, String companyId, long fireTick,
                               String chainFrom, int depth) {
    }

    public NewsData() {
    }

    // ------------------------------------------------------------------ 公司档案

    /**
     * 补齐八家老公司的档案。第一次开档时每家随机生成一位 CEO 和两名高管；
     * 之后读档已有的不动，所以 CEO 换人记录不会因为重启服务器被重置。
     *
     * <p>新公司不在这里建：它们的上市/退市走 {@link CompanyLifecycle}。
     */
    public void ensureBase(long day) {
        Set<String> taken = takenNames(null);
        boolean changed = false;
        for (String stockId : Companies.baseIds()) {
            if (this.companies.containsKey(stockId)) {
                // 老存档的发行价跟着新版本一起更新（只改基础价，不动经营档案）
                CompanyState existing = this.companies.get(stockId);
                Companies.Info known = Companies.base(stockId);
                if (existing != null && known != null
                        && Math.abs(existing.basePrice() - known.basePrice()) > 1.0E-6D) {
                    existing.updateBasePrice(known.basePrice());
                    changed = true;
                }
                continue;
            }
            StockDefinition definition = Stocks.byId(stockId);
            Companies.Info info = Companies.base(stockId);
            if (definition == null || info == null) {
                continue;
            }
            CompanyState state = CompanyState.flagship(definition, info.symbol(), info.sectorId(), day);
            String ceo = CeoGenerator.generate(taken);
            taken.add(ceo);
            String team = CeoGenerator.generateTeam(taken);
            for (String name : team.split("、")) {
                taken.add(name);
            }
            state.replaceCeo(ceo, day);
            state.setTeam(team);
            // 重新插到最前面：保证八家老公司在名单里排在一起
            this.companies.put(stockId, state);
            changed = true;
        }
        if (changed) {
            reorderBaseFirst();
            syncRoster();
            setDirty();
        }
    }

    /** 八家老公司排在最前，其余按上市顺序。 */
    private void reorderBaseFirst() {
        LinkedHashMap<String, CompanyState> ordered = new LinkedHashMap<>();
        for (String stockId : Companies.baseIds()) {
            CompanyState state = this.companies.get(stockId);
            if (state != null) {
                ordered.put(stockId, state);
            }
        }
        for (Map.Entry<String, CompanyState> entry : this.companies.entrySet()) {
            if (!ordered.containsKey(entry.getKey())) {
                ordered.put(entry.getKey(), entry.getValue());
            }
        }
        this.companies.clear();
        this.companies.putAll(ordered);
    }

    /** 把当前档案推给 {@link Companies}，界面和股票定义都读这一份。 */
    public void syncRoster() {
        List<Companies.Info> roster = new ArrayList<>();
        for (CompanyState state : this.companies.values()) {
            roster.add(state.info());
        }
        Companies.replaceRoster(roster);
    }

    public CompanyState company(String stockId) {
        return this.companies.get(stockId);
    }

    /**
     * 现在哪位 CEO 正在哪家公司任职：返回那家公司，没人在任返回 null。
     * 挖角 / 旧帅再就业要先确认这个人目前不在一家公司当 CEO。
     */
    public CompanyState companyByCeo(String name) {
        if (name == null || name.isBlank()) {
            return null;
        }
        for (CompanyState state : this.companies.values()) {
            if (state != null && state.listed() && name.equals(state.ceo())) {
                return state;
            }
        }
        return null;
    }

    public Map<String, CompanyState> companies() {
        return this.companies;
    }

    /** 还在交易的公司（按挂牌顺序）。 */
    public List<CompanyState> listed() {
        List<CompanyState> out = new ArrayList<>();
        for (CompanyState state : this.companies.values()) {
            if (state.listed()) {
                out.add(state);
            }
        }
        return out;
    }

    /** 还在交易、并且不是八家老公司的新公司。 */
    public List<CompanyState> listedDynamic() {
        List<CompanyState> out = new ArrayList<>();
        for (CompanyState state : this.companies.values()) {
            if (state.listed() && !Companies.flagship(state.stockId())) {
                out.add(state);
            }
        }
        return out;
    }

    public int listedCount() {
        return listed().size();
    }

    public int dynamicCount() {
        return listedDynamic().size();
    }

    public boolean hasRoom() {
        return listedCount() < MAX_COMPANIES;
    }

    /** 新公司 id：dyn_1、dyn_2…… */
    public String nextCompanyId() {
        String id;
        do {
            id = "dyn_" + this.nextSerial++;
        } while (this.companies.containsKey(id));
        return id;
    }

    /** 登记一家新公司（还没上市的话由调用方先 setListing）。 */
    public void addCompany(CompanyState state) {
        if (state == null || state.stockId().isEmpty()) {
            return;
        }
        this.companies.put(state.stockId(), state);
        syncRoster();
        setDirty();
    }

    /** 退市：保留档案（老报纸里还要显示名字），只是标成不在交易。 */
    public void markDelisted(String stockId) {
        CompanyState state = this.companies.get(stockId);
        if (state == null) {
            return;
        }
        state.delist();
        syncRoster();
        setDirty();
    }

    /** 重新上市：恢复交易状态并把名单同步给界面。 */
    public boolean relist(String stockId) {
        CompanyState state = this.companies.get(stockId);
        if (state == null || state.listed() || Companies.flagship(stockId)) {
            return false;
        }
        state.relist();
        syncRoster();
        setDirty();
        return true;
    }

    /**
     * 彻底删除一家已退市公司的全部档案：公司记录、待触发的连锁事件、相关新闻条目一起清掉，
     * 把公司名额和界面位置空出来。老公司（八家旗舰）不允许删。
     */
    public boolean removeCompany(String stockId) {
        if (stockId == null || stockId.isEmpty()) {
            return false;
        }
        CompanyState state = this.companies.get(stockId);
        if (state == null || state.listed() || Companies.flagship(stockId)) {
            return false;
        }
        this.companies.remove(stockId);
        this.pending.removeIf(chain -> stockId.equals(chain.companyId()));
        this.items.removeIf(item -> stockId.equals(item.companyId()));
        syncRoster();
        setDirty();
        return true;
    }

    public Set<String> takenNames(Set<String> extra) {
        Set<String> taken = new HashSet<>();
        if (extra != null) {
            taken.addAll(extra);
        }
        for (CompanyState state : this.companies.values()) {
            if (!state.name().isEmpty()) {
                taken.add(state.name());
            }
        }
        return taken;
    }

    public Set<String> takenSymbols() {
        Set<String> taken = new HashSet<>();
        for (CompanyState state : this.companies.values()) {
            if (state.symbol() != null) {
                taken.add(state.symbol());
            }
        }
        return taken;
    }

    // ------------------------------------------------------------------ 报纸库存

    /** 新消息插到最前面（报纸头版永远是最新的），太老的丢掉。 */
    public void addItem(NewsItem item) {
        if (item == null) {
            return;
        }
        // 编号由这里统一发：同一份存档里不会重号，玩家「删掉自己那份」才删得准
        this.items.add(0, item.withId(item.id() > 0L ? item.id() : this.nextItemId++));
        while (this.items.size() > MAX_ITEMS) {
            this.items.remove(this.items.size() - 1);
        }
        setDirty();
    }

    public List<NewsItem> items() {
        return this.items;
    }

    /** 清空全部稿子（测试模式用）。 */
    public void clearItems() {
        if (this.items.isEmpty()) {
            return;
        }
        this.items.clear();
        setDirty();
    }

    /** 测试模式开没开。 */
    public boolean testMode() {
        return this.testMode;
    }

    public void setTestMode(boolean enabled) {
        this.testMode = enabled;
        setDirty();
    }

    /** 自定义事件刷新间隔（tick）；0 表示没改过，走默认值。 */
    public int eventIntervalTicks() {
        return this.eventIntervalTicks;
    }

    public void setEventIntervalTicks(int ticks) {
        this.eventIntervalTicks = Math.max(0, ticks);
        setDirty();
    }

    /** 自定义模式开没开（只有测试模式打开时才允许打开）。 */
    public boolean customMode() {
        return this.customMode;
    }

    public void setCustomMode(boolean enabled) {
        this.customMode = enabled;
        setDirty();
    }

    public int priceRevision() {
        return this.priceRevision;
    }

    public void setPriceRevision(int revision) {
        if (revision != this.priceRevision) {
            this.priceRevision = revision;
            setDirty();
        }
    }

    /** 公司 id 列表（命令补全用）。 */
    public List<String> companyIds() {
        return new ArrayList<>(this.companies.keySet());
    }

    /** 已经出到第几期；每次触发事件 +1。 */
    public int issue() {
        return this.issue;
    }

    public int nextIssue() {
        this.issue++;
        setDirty();
        return this.issue;
    }

    // ------------------------------------------------------------------ 连锁事件

    public void scheduleChain(PendingChain chain) {
        if (chain == null) {
            return;
        }
        this.pending.add(chain);
        while (this.pending.size() > MAX_PENDING) {
            this.pending.remove(0);
        }
        setDirty();
    }

    /** 取出第一条已经到点的连锁并移除；没有到点的返回 null。 */
    public PendingChain takeDueChain(long now) {
        for (int i = 0; i < this.pending.size(); i++) {
            PendingChain chain = this.pending.get(i);
            if (chain.fireTick() <= now) {
                this.pending.remove(i);
                setDirty();
                return chain;
            }
        }
        return null;
    }

    public long nextEventTick() {
        return this.nextEventTick;
    }

    public void setNextEventTick(long tick) {
        this.nextEventTick = tick;
        setDirty();
    }

    public long nextCycleTick() {
        return this.nextCycleTick;
    }

    public long nextFlowTick() {
        return this.nextFlowTick;
    }

    public void setNextFlowTick(long tick) {
        this.nextFlowTick = tick;
        setDirty();
    }

    public void setNextCycleTick(long tick) {
        this.nextCycleTick = tick;
        setDirty();
    }

    // ------------------------------------------------------------------ 存档

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("v", 4);
        tag.putInt("issue", this.issue);
        tag.putLong("next", this.nextEventTick);
        tag.putLong("cycle", this.nextCycleTick);
        tag.putLong("flow", this.nextFlowTick);
        tag.putInt("serial", this.nextSerial);
        tag.putLong("itemSeq", this.nextItemId);
        tag.putBoolean("test", this.testMode);
        tag.putBoolean("custom", this.customMode);
        tag.putInt("interval", this.eventIntervalTicks);
        tag.putInt("priceRev", this.priceRevision);

        CompoundTag companiesTag = new CompoundTag();
        for (Map.Entry<String, CompanyState> entry : this.companies.entrySet()) {
            CompoundTag one = new CompoundTag();
            CompanyState state = entry.getValue();
            one.putString("ceo", trim(state.ceo()));
            one.putString("prev", trim(state.previousCeo()));
            one.putString("team", trim(state.team()));
            one.putLong("day", state.ceoChangedDay());
            one.putString("name", trim(state.name()));
            one.putString("sym", trim(state.symbol()));
            one.putString("sec", trim(state.sectorId()));
            one.putString("item", trim(state.itemId()));
            one.putBoolean("listed", state.listed());
            one.putLong("found", state.foundedDay());
            one.putDouble("base", state.basePrice());
            one.putLong("shares", state.totalShares());
            one.putInt("str", state.strength());
            one.putString("founder", trim(state.founder()));
            one.putInt("logo", state.logoStyle());
            one.putLong("vac", state.ceoVacantUntil());
            companiesTag.put(entry.getKey(), one);
        }
        tag.put("companies", companiesTag);

        ListTag itemList = new ListTag();
        for (NewsItem item : this.items) {
            CompoundTag one = new CompoundTag();
            one.putLong("i", item.id());
            one.putLong("t", item.tick());
            one.putInt("d", item.day());
            one.putString("c", trim(item.companyId()));
            one.putString("e", trim(item.eventId()));
            one.putDouble("p", item.percent());
            one.putBoolean("w", item.marketWide());
            one.putString("f", trim(item.chainFrom()));
            one.putString("b", trim(item.ceoBefore()));
            one.putString("a", trim(item.ceoAfter()));
            one.putString("s", trim(item.sectorId()));
            one.putString("x", trim(item.actor()));
            itemList.add(one);
        }
        tag.put("items", itemList);

        ListTag pendingList = new ListTag();
        for (PendingChain chain : this.pending) {
            CompoundTag one = new CompoundTag();
            one.putString("id", trim(chain.followUpId()));
            one.putString("c", trim(chain.companyId()));
            one.putLong("t", chain.fireTick());
            one.putString("f", trim(chain.chainFrom()));
            one.putInt("d", chain.depth());
            pendingList.add(one);
        }
        tag.put("pending", pendingList);
        return tag;
    }

    /**
     * 读档。整个方法外面包了一层 try/catch（见 {@link MarketEventManager#data}）：
     * 一份坏掉的报纸存档最多是「报纸空了」，绝不能让玩家进不了世界。
     */
    public static NewsData load(CompoundTag tag, HolderLookup.Provider registries) {
        NewsData data = new NewsData();
        data.issue = Math.max(1, tag.getInt("issue"));
        data.nextEventTick = tag.contains("next") ? tag.getLong("next") : -1L;
        data.nextCycleTick = tag.contains("cycle") ? tag.getLong("cycle") : -1L;
        data.nextFlowTick = tag.contains("flow") ? tag.getLong("flow") : -1L;
        data.nextSerial = Math.max(1, tag.getInt("serial"));
        data.nextItemId = Math.max(1L, tag.contains("itemSeq") ? tag.getLong("itemSeq") : 1L);
        data.testMode = tag.contains("test") && tag.getBoolean("test");
        data.customMode = tag.contains("custom") && tag.getBoolean("custom");
        data.eventIntervalTicks = Math.max(0, tag.getInt("interval"));
        data.priceRevision = Math.max(0, tag.getInt("priceRev"));

        CompoundTag companiesTag = tag.getCompound("companies");
        int count = 0;
        for (String stockId : companiesTag.getAllKeys()) {
            // 在交易的公司上限是 MAX_COMPANIES，但退市后保留的档案（等着被重新上市或彻底删除）
            // 也要能读回来，所以总存储上限多留 20 个位置
            if (count >= MAX_COMPANIES + 20 && !Companies.flagship(stockId)) {
                continue;
            }
            CompoundTag one = companiesTag.getCompound(stockId);
            CompanyState state = new CompanyState(stockId);
            boolean listed = !one.contains("listed") || one.getBoolean("listed");
            state.restore(trim(one.getString("ceo")), trim(one.getString("prev")),
                    trim(one.getString("team")), one.getLong("day"),
                    trim(one.getString("name")), trim(one.getString("sym")),
                    trim(one.getString("sec")), trim(one.getString("item")),
                    listed, one.getLong("found"),
                    one.contains("base") ? one.getDouble("base") : 1.0D,
                    one.contains("shares") ? one.getLong("shares") : 1000L,
                    one.contains("str") ? one.getInt("str") : 10,
                    trim(one.getString("founder")),
                    one.contains("logo") ? one.getInt("logo") : -1,
                    one.contains("vac") ? one.getLong("vac") : -1L);
            data.companies.put(stockId, state);
            count++;
        }

        ListTag itemList = tag.getList("items", Tag.TAG_COMPOUND);
        int itemCount = Math.min(itemList.size(), MAX_ITEMS);
        for (int i = 0; i < itemCount; i++) {
            CompoundTag one = itemList.getCompound(i);
            long id = one.contains("i") ? one.getLong("i") : 0L;
            // 老存档没有编号：按顺序补一个，保证「删掉自己那份」还能用
            data.items.add(new NewsItem(
                    id > 0L ? id : data.nextItemId++,
                    one.getLong("t"), one.getInt("d"), trim(one.getString("c")),
                    trim(one.getString("e")), one.getDouble("p"), one.getBoolean("w"),
                    trim(one.getString("f")), trim(one.getString("b")), trim(one.getString("a")),
                    trim(one.getString("s")), trim(one.getString("x"))));
        }

        ListTag pendingList = tag.getList("pending", Tag.TAG_COMPOUND);
        int pendingCount = Math.min(pendingList.size(), MAX_PENDING);
        for (int i = 0; i < pendingCount; i++) {
            CompoundTag one = pendingList.getCompound(i);
            data.pending.add(new PendingChain(
                    trim(one.getString("id")), trim(one.getString("c")), one.getLong("t"),
                    trim(one.getString("f")), one.getInt("d")));
        }
        data.reorderBaseFirst();
        data.syncRoster();
        return data;
    }

    /** 名字和文本都按上限截一下；NBT 里被塞了奇怪内容也不让界面崩。 */
    private static String trim(String raw) {
        if (raw == null) {
            return "";
        }
        String clean = raw.strip();
        return clean.length() > MAX_NAME ? clean.substring(0, MAX_NAME) : clean;
    }
}
