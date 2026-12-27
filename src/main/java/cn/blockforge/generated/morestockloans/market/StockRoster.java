package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.List;

/**
 * 股票名单的「总调度」。
 *
 * <p>主模组原先只有 8 家写死的公司（{@code Stocks.ALL}）。我们想让新上市的公司也出现在
 * 主模组的交易界面里，所以通过 Mixin 把那个 {@code ALL} 字段换成了这里的
 * {@link #viewList()}——一份「窗口列表」：
 * <ul>
 *   <li>服务器、详情页、手机界面等地方（窗口没打开时）：看到的是完整名单 =
 *       8 家老公司 + 当前在交易的新公司；</li>
 *   <li>主模组交易界面打开期间（窗口打开时）：只露出最多 8 行（一页），
 *       翻页就是挪这里的 {@link #offset}。主模组的排版本来就是 8 行，这样一行都不用改。</li>
 * </ul>
 *
 * <p>名单的来源是服务器存档里的公司表（客户端的则是服务器同步过来的那份），
 * 由 {@link Companies#replaceRoster} 触发 {@link #sync()} 更新。
 * 读取用的是不可变列表的整体替换（volatile），不会出现「翻页翻到一半名单换了」的错乱。
 */
public final class StockRoster {
    /** 主模组交易界面一屏能放的股票行数。 */
    public static final int PAGE_SIZE = 8;

    /** 8 家老公司的原始定义（在 Mixin 接管 ALL 之前先抄一份，避免循环依赖）。 */
    private static volatile List<StockDefinition> base = List.of();

    /** 当前完整名单：老公司在最前，新公司按上市顺序跟在后面。 */
    private static volatile List<StockDefinition> current = List.of();

    /** 主界面窗口正在翻到第几页（从 0 开始，按股票数偏移量存）。 */
    private static volatile int offset;

    /** 主模组交易界面是否正开着（只有开着的时候才按 8 行一页裁剪）。 */
    private static volatile boolean windowed;

    /**
     * 窗口是哪个线程在用的。
     *
     * <p>单人游戏里客户端和集成服务器在同一个 JVM，共用同一份静态字段。
     * 如果只存一个 boolean，客户端打开交易界面翻到第 2 页，集成服务器那边循环
     * {@code Stocks.ALL} 也会只看到当前这一页——波动、分红、行情快照全乱套。
     * 所以窗口状态绑定到「客户端渲染线程」：服务器线程读到的永远是完整名单。
     */
    private static volatile Thread windowThread;

    /** 名单版本号：每次增删公司 +1，客户端行情投影靠它判断缓存是否过期。 */
    private static volatile long generation;

    /**
     * 交易界面上的筛选条件（行业 / 近期涨跌 / 名字）。{@code null} = 不筛选。
     * 只有主界面开着（{@link #windowed()}）时才生效，所以手机界面、详情页永远看完整名单。
     */
    private static volatile java.util.function.Predicate<StockDefinition> filter;

    /**
     * 当前筛选后还剩哪些行：元素是「完整名单里的下标」，按原顺序排列。
     * 没筛选时就是 0..n-1。{@link #viewSize()} / {@link #viewGet(int)} 都按它取，
     * 行情快照投影（{@code MarketSnapshotProjection}）也读它，保证行与价格一一对上。
     */
    private static volatile int[] viewOrder = new int[0];

    private static final List<StockDefinition> VIEW = new AbstractList<>() {
        @Override
        public StockDefinition get(int index) {
            return viewGet(index);
        }

        @Override
        public int size() {
            return viewSize();
        }
    };

    private StockRoster() {
    }

    /** 由 {@code StocksMixin} 在主模组股票表初始化完的那一刻调用。 */
    public static void install(List<StockDefinition> original) {
        if (original == null || original.isEmpty()) {
            return;
        }
        // 八家老公司的发行价按行业规模重新平衡（不改主模组源码，只换这份显示/交易定义）
        List<StockDefinition> copy = InitialPrices.balance(original);
        base = copy;
        current = copy;
        offset = 0;
        rebuildOrder();
        generation = generation + 1L;
    }

    /** 替换进 {@code Stocks.ALL} 的列表对象（永远只有这一个实例）。 */
    public static List<StockDefinition> viewList() {
        return VIEW;
    }

    /** 8 家老公司的定义；{@link Companies} 静态初始化用它，不再依赖会被替换的 ALL。 */
    public static List<StockDefinition> baseDefinitions() {
        return base;
    }

    public static List<StockDefinition> currentDefinitions() {
        return current;
    }

    /** 服务器 / 客户端名单变了之后调用：把完整名单重建成「老公司 + 新公司」。 */
    public static void sync() {
        List<StockDefinition> next = new ArrayList<>(base);
        for (Companies.Info info : Companies.listed()) {
            if (info == null || info.flagship()) {
                continue;
            }
            next.add(info.definition());
        }
        List<StockDefinition> previous = current;
        if (sameStocks(previous, next)) {
            return;
        }
        List<StockDefinition> immutable = List.copyOf(next);
        current = immutable;
        rebuildOrder();
        offset = clampOffset(offset, viewOrder.length);
        generation = generation + 1L;
    }

    /**
     * 换一套筛选条件（{@code null} = 不筛选）。只在主界面窗口里生效，
     * 换完页码回到第一页、名单版本号 +1（行情快照投影会跟着重新切）。
     */
    public static void setFilter(java.util.function.Predicate<StockDefinition> next) {
        filter = next;
        rebuildOrder();
        offset = 0;
        generation = generation + 1L;
    }

    /**
     * 套用同一套筛选条件，但保留当前页码（只把页码夹回有效范围）。
     *
     * <p>交易界面每次重建控件都会再调一次 init——如果这里像 {@link #setFilter} 那样把 offset
     * 归零，点「下一页」后立刻重建又会被拽回第一页，表现就是「翻不动页」。
     * 只有在玩家真的改了筛选条件时才该回到第一页。
     */
    public static void setFilterPreservingPage(java.util.function.Predicate<StockDefinition> next) {
        filter = next;
        rebuildOrder();
        offset = clampOffset(offset, viewOrder.length);
        generation = generation + 1L;
    }

    /**
     * 现在有没有在按条件筛选。
     *
     * <p>只有「主界面开着、而且就在当前这个线程」才算数：服务器线程、手机页面、详情页
     * 这些地方永远看完整名单（不然筛选一开，服务端的行情循环会照着被筛短的下标去跑，
     * 既会漏掉公司，也会把同一家算好几遍）。
     */
    public static boolean filtered() {
        return filter != null && windowed();
    }

    /** 按当前筛选条件重建「可见行 → 完整名单下标」的对照表。 */
    private static void rebuildOrder() {
        List<StockDefinition> list = current;
        java.util.function.Predicate<StockDefinition> test = filter;
        if (test == null) {
            int[] all = new int[list.size()];
            for (int i = 0; i < all.length; i++) {
                all[i] = i;
            }
            viewOrder = all;
            return;
        }
        int[] buffer = new int[list.size()];
        int count = 0;
        for (int i = 0; i < list.size(); i++) {
            StockDefinition definition = list.get(i);
            if (definition == null) {
                continue;
            }
            boolean keep;
            try {
                keep = test.test(definition);
            } catch (RuntimeException exception) {
                // 筛选条件里出点什么错，就当这一行不满足，别把整个列表弄崩
                keep = false;
            }
            if (keep) {
                buffer[count++] = i;
            }
        }
        viewOrder = java.util.Arrays.copyOf(buffer, count);
    }

    private static boolean sameStocks(List<StockDefinition> a, List<StockDefinition> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!a.get(i).id().equals(b.get(i).id())) {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ 读数 / 翻页

    public static long generation() {
        return generation;
    }

    public static int totalSize() {
        if (!windowed()) {
            return current.size();
        }
        return visibleCount();
    }

    /** 筛选后还剩多少家。没开窗口（服务器 / 手机 / 详情页）时永远等于完整名单家数。 */
    public static int visibleCount() {
        if (!windowed()) {
            return current.size();
        }
        int[] order = viewOrder;
        if (order.length == current.size()) {
            return current.size();
        }
        return order.length;
    }

    /** 当前窗口/列表里第 {@code index} 行对应完整名单的第几号（快照投影、详情页要用）。 */
    public static int globalIndexAt(int index) {
        List<StockDefinition> list = current;
        if (list.isEmpty()) {
            return 0;
        }
        int[] order = viewOrder;
        if (!windowed()) {
            // 没开窗口看到的就是完整名单本身，下标一一对应（筛选只在窗口里才生效）
            return Math.max(0, Math.min(index, list.size() - 1));
        }
        int off = offset();
        int position = off + index;
        if (position < 0) {
            position = 0;
        }
        if (position >= order.length) {
            // 名单正好在这一帧变了：宁可显示最后一家，也别越界
            position = order.length - 1;
        }
        if (position < 0) {
            return 0;
        }
        return order[position];
    }

    public static int pageCount() {
        return Math.max(1, (totalSize() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    public static int offset() {
        int safe = clampOffset(offset, totalSize());
        if (safe != offset) {
            offset = safe;
        }
        return safe;
    }

    public static void setOffset(int value) {
        offset = clampOffset(value, totalSize());
    }

    /** 翻 delta 页；返回翻页后页码有没有变。 */
    public static boolean shiftPage(int delta) {
        int before = offset();
        setOffset(before + delta * PAGE_SIZE);
        return offset() != before;
    }

    public static int pageIndex() {
        return offset() / PAGE_SIZE + 1;
    }

    public static void setWindowed(boolean value) {
        if (value) {
            windowThread = Thread.currentThread();
            windowed = true;
        } else {
            windowed = false;
            windowThread = null;
            // 离开交易界面就把筛选条件清掉：下一次打开界面时由界面按 MarketFilter 重新套一遍，
            // 这样其它界面（手机、详情页、服务端）绝对不会拿到被筛短的名单
            if (filter != null) {
                filter = null;
                rebuildOrder();
            }
        }
    }

    /** 当前线程看到的股票表是不是按页裁剪的窗口（服务器线程永远是 false）。 */
    public static boolean windowed() {
        return windowed && windowThread == Thread.currentThread();
    }

    public static int viewSize() {
        List<StockDefinition> list = current;
        int[] order = viewOrder;
        if (!windowed()) {
            return list.size();
        }
        int off = offset();
        return Math.max(0, Math.min(PAGE_SIZE, order.length - off));
    }

    public static StockDefinition viewGet(int index) {
        List<StockDefinition> list = current;
        if (list.isEmpty()) {
            throw new IndexOutOfBoundsException("stock roster is empty");
        }
        int[] order = viewOrder;
        if (!windowed()) {
            // 没开窗口：完整名单，直接按下标取（筛选条件只在交易界面里生效）
            return list.get(Math.max(0, Math.min(index, list.size() - 1)));
        }
        int position = offset() + index;
        if (position < 0) {
            position = 0;
        }
        if (position >= order.length) {
            // 单人游戏里集成服务器和客户端共用名单：正好在渲染这一帧公司退市 / 上市时，
            // 下标可能差一格。宁可这一帧先显示首 / 尾那家，也不让界面崩掉。
            position = order.length - 1;
        }
        if (position < 0) {
            return list.get(0);
        }
        return list.get(order[position]);
    }

    private static int clampOffset(int value, int size) {
        // 最后一页允许只放几家（比如 10 家时第二页从第 8 家开始，只剩 2 行）
        int max = size <= PAGE_SIZE ? 0 : ((size - 1) / PAGE_SIZE) * PAGE_SIZE;
        if (value > max) {
            value = max;
        }
        // 对齐到页
        value = value / PAGE_SIZE * PAGE_SIZE;
        if (value < 0) {
            value = 0;
        }
        return value;
    }
}
