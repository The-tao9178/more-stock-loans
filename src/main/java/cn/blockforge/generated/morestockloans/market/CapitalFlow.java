package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.sharedstockexchange.market.MarketData;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 「资金循序渐进」：让行情不是只有随机噪声，而是有一点点追涨杀跌的逻辑。
 *
 * <p>规则（每 45 秒左右跑一次，每次都很轻）：
 * <ol>
 *   <li><b>资金看上近期涨得快的</b>：最近这段走势涨得越多，被资金买入的概率越高，
 *       池子小幅推高，个别时候还会发一条「主力资金流入」的稿子；</li>
 *   <li><b>资金抛弃跌得狠的</b>：对称地，近期大跌的会被抽走一部分资金，偶尔发「资金撤离」；</li>
 *   <li><b>但不是盲目跟风</b>：涨得太夸张时会招来「某某学者把暴涨当泡沫」的稿子（利空），
 *       资金追得太猛时行业巨头会出来「不看好」（利空），跌过头时反而会有「逆势抄底」
 *       （利好）。所以「看到涨就无脑追」会被这些限制条件教育。</li>
 * </ol>
 *
 * <p>人物名字（基金 / 学者）从语言文件里按股票 id 稳定挑一个，同一家公司每次都是同一位，
 * 看着像真有这么个人，也不会每帧换名字。
 *
 * <p>性能：每次只遍历当前在交易的公司（最多 20 家），每家算一次走势窗口、最多改两个数字，
 * 事件还有冷却，不会刷屏。
 */
public final class CapitalFlow {
    /** 多久跑一次资金流（tick）。 */
    private static final int PERIOD_TICKS = 900;
    private static final int JITTER_TICKS = 300;
    /** 「近期」看走势最后多少个采样点。 */
    private static final int WINDOW = 20;
    /** 涨跌幅超过这个数才算「明显在涨 / 明显在跌」。 */
    private static final double CHASE_THRESHOLD = 0.06D;
    /** 涨跌幅超过这个数会被说成「暴涨 / 暴跌」，开始出现泡沫论 / 抄底论。 */
    private static final double EXTREME_THRESHOLD = 0.20D;
    /** 同一条事件在单只股票上的冷却（tick）：钱、泡沫、抄底别连着刷屏。 */
    private static final long EVENT_COOLDOWN_TICKS = 6_000L;
    private static final int FUND_VOICES = 4;
    private static final int SCHOLAR_VOICES = 4;
    private static final int ANALYST_VOICES = 4;

    private static final Random RANDOM = new Random();
    /** 冷却表：键 = 事件 id + 股票 id。 */
    private static final Map<String, Long> LAST_EVENT = new ConcurrentHashMap<>();
    /**
     * 泡沫论 / 巨头看空之后的「打脸观察名单」：
     * 记下当时是谁说的、说的时候股价多少。之后行情继续涨到位就发一条打脸新闻；
     * 真跌下去了就把记录撤掉（预测应验，不算打脸）。
     */
    private static final Map<String, BubbleWatch> BUBBLE_WATCH = new ConcurrentHashMap<>();
    /** 打脸观察：多少 tick 后才开始判（约 60 秒），窗口最长 20 分钟。 */
    private static final long BUBBLE_MIN_AGE = 1_200L;
    private static final long BUBBLE_MAX_AGE = 24_000L;
    /** 涨价超过这个比例才算「继续上涨、打脸」，说的是泡沫的（an_01）门槛更高。 */
    private static final double SLAP_GAIN_SCHOLAR = 1.10D;
    private static final double SLAP_GAIN_GIANT = 1.08D;

    private record BubbleWatch(long tick, double price, String eventId, String actor) {
    }

    private CapitalFlow() {
    }

    /** 记下一次看空 / 泡沫论，之后按行情走向判断会不会被打脸。 */
    public static void watchBubble(String stockId, long now, double price, String eventId, String actor) {
        if (stockId == null || stockId.isEmpty() || !(price > 0.0D)) {
            return;
        }
        if (!"an_01".equals(eventId) && !"an_02".equals(eventId)) {
            return;
        }
        if (BUBBLE_WATCH.size() > 64) {
            BUBBLE_WATCH.clear();
        }
        String who = actor == null || actor.isBlank()
                ? ("an_01".equals(eventId) ? scholarVoice(stockId) : giantVoice(stockId))
                : actor;
        BUBBLE_WATCH.put(stockId, new BubbleWatch(now, price, eventId, who));
    }

    /** 服务器 tick 调用：没到点直接返回，几乎零开销。 */
    public static boolean tick(MinecraftServer server, NewsData data, long now, int day) {
        if (server == null || data == null) {
            return false;
        }
        if (data.nextFlowTick() < 0L) {
            data.setNextFlowTick(now + PERIOD_TICKS);
            return false;
        }
        if (now < data.nextFlowTick()) {
            return false;
        }
        data.setNextFlowTick(now + PERIOD_TICKS + RANDOM.nextInt(JITTER_TICKS));
        MarketData market = MarketManager.data(server);
        boolean fired = false;
        for (CompanyState state : data.listed()) {
            try {
                fired |= step(server, data, market, state, now, day);
            } catch (RuntimeException exception) {
                // 单只股票算错只丢它自己这一步，不打断整轮
                cn.blockforge.generated.morestockloans.MoreStockLoans.LOGGER.debug(
                        "[更多炒股] 资金流动跳过 {}：{}", state.stockId(), exception.getMessage());
            }
        }
        return fired;
    }

    /** 一家公司的资金动作。返回 true 表示这一步发出了一条新闻。 */
    private static boolean step(MinecraftServer server, NewsData data, MarketData market,
                               CompanyState state, long now, int day) {
        if (!state.listed()) {
            return false;
        }
        String stockId = state.stockId();
        double pool = market.emcPool(stockId);
        if (!(pool > 0.0D)) {
            return false;
        }
        double momentum = momentum(market, stockId);
        boolean fired = false;

        // 之前有人喊过泡沫 / 看空：行情继续涨到位就发「打脸」新闻
        fired |= checkBubble(server, data, market, state, now, day);

        if (momentum > CHASE_THRESHOLD) {
            // 资金追涨：涨得越快，越可能有资金进来（但不会无脑）
            double chance = Math.min(0.62D, 0.16D + momentum * 1.15D);
            if (RANDOM.nextDouble() < chance) {
                double lift = Math.min(0.030D, 0.004D + momentum * 0.055D);
                push(market, stockId, pool * (1.0D + lift));
                if (RANDOM.nextDouble() < 0.34D && ready("cap_in", stockId, now)) {
                    fired |= MarketEventManager.publishActor(server, data, "cap_in", state,
                            fundVoice(stockId), 0.55D, now, day);
                }
            }
            // 涨得太夸张：学者出来说泡沫、或者行业巨头公开不看好
            if (momentum > EXTREME_THRESHOLD
                    && ready("an_01", stockId, now) && RANDOM.nextDouble() < 0.55D) {
                String voice = scholarVoice(stockId);
                if (MarketEventManager.publishActor(server, data, "an_01", state, voice, 1.0D, now, day)) {
                    fired = true;
                    watchBubble(stockId, now, market.price(stockId), "an_01", voice);
                }
            } else if (momentum > EXTREME_THRESHOLD * 0.7D
                    && ready("an_02", stockId, now) && RANDOM.nextDouble() < 0.25D) {
                String voice = giantVoice(stockId);
                if (MarketEventManager.publishActor(server, data, "an_02", state, voice, 1.0D, now, day)) {
                    fired = true;
                    watchBubble(stockId, now, market.price(stockId), "an_02", voice);
                }
            }
            // 「报喜」这边也要有声音：温和上涨时券商上调评级 / 机构看多；
            // 涨得猛但公司体质够硬的，也有学者出来反驳泡沫论。
            if (momentum <= EXTREME_THRESHOLD
                    && ready("an_04", stockId, now) && RANDOM.nextDouble() < 0.32D) {
                fired |= MarketEventManager.publishActor(server, data, "an_04", state,
                        analystVoice(stockId), 0.75D, now, day);
            }
            if (momentum > CHASE_THRESHOLD * 1.4
                    && ready("an_06", stockId, now) && RANDOM.nextDouble() < 0.20D) {
                fired |= MarketEventManager.publishActor(server, data, "an_06", state,
                        analystVoice(stockId), 0.65D, now, day);
            }
            if (momentum > EXTREME_THRESHOLD && state.strength() >= 40
                    && ready("an_05", stockId, now) && RANDOM.nextDouble() < 0.25D) {
                fired |= MarketEventManager.publishActor(server, data, "an_05", state,
                        scholarVoice(stockId), 0.85D, now, day);
            }
        } else if (momentum < -CHASE_THRESHOLD) {
            // 资金撤离：跌得越狠，越可能被抽走（恐慌盘）
            double drop = -momentum;
            double chance = Math.min(0.58D, 0.15D + drop * 1.05D);
            if (RANDOM.nextDouble() < chance) {
                double cut = Math.min(0.026D, 0.004D + drop * 0.05D);
                push(market, stockId, pool * (1.0D - cut));
                if (RANDOM.nextDouble() < 0.30D && ready("cap_out", stockId, now)) {
                    fired |= MarketEventManager.publishActor(server, data, "cap_out", state,
                            fundVoice(stockId), 0.55D, now, day);
                }
            }
            // 跌过头：会有逆势资金来抄底（给玩家一个「跌多了可能反弹」的锚）
            if (drop > EXTREME_THRESHOLD && ready("an_03", stockId, now)
                    && RANDOM.nextDouble() < 0.45D) {
                fired |= MarketEventManager.publishActor(server, data, "an_03", state,
                        fundVoice(stockId), 1.0D, now, day);
            }
        }
        return fired;
    }

    /** 打脸判定：等待一段时间后看股价是否继续上涨；上涨够多就发打脸新闻，跌了就撤掉观察。 */
    private static boolean checkBubble(MinecraftServer server, NewsData data, MarketData market,
                                       CompanyState state, long now, int day) {
        if (BUBBLE_WATCH.isEmpty()) {
            return false;
        }
        String stockId = state.stockId();
        BubbleWatch watch = BUBBLE_WATCH.get(stockId);
        if (watch == null) {
            return false;
        }
        long age = now - watch.tick();
        if (age > BUBBLE_MAX_AGE) {
            BUBBLE_WATCH.remove(stockId);
            return false;
        }
        if (age < BUBBLE_MIN_AGE) {
            return false;
        }
        double price = market.price(stockId);
        if (!(price > 0.0D)) {
            return false;
        }
        boolean scholar = "an_01".equals(watch.eventId());
        double gain = scholar ? SLAP_GAIN_SCHOLAR : SLAP_GAIN_GIANT;
        if (price >= watch.price() * gain) {
            BUBBLE_WATCH.remove(stockId);
            String eventId = scholar ? "an_07" : "an_08";
            if (!ready(eventId, stockId, now)) {
                return false;
            }
            return MarketEventManager.publishActor(server, data, eventId, state, watch.actor(),
                    0.85D, now, day);
        }
        if (price < watch.price() * 0.95D) {
            // 真的跌下来了：预测应验，不再打脸
            BUBBLE_WATCH.remove(stockId);
        }
        return false;
    }

    /** 最近这一小段的涨跌幅；走势不够长时返回 0（不参与判断）。 */
    private static double momentum(MarketData market, String stockId) {
        float[] history = market.historyArray(stockId);
        if (history == null || history.length <= WINDOW) {
            return 0.0D;
        }
        float last = history[history.length - 1];
        float earlier = history[history.length - 1 - WINDOW];
        if (!(earlier > 0.0F) || !(last > 0.0F)) {
            return 0.0D;
        }
        return (double) last / (double) earlier - 1.0D;
    }

    private static void push(MarketData market, String stockId, double next) {
        if (!Double.isFinite(next) || next <= 1.0E-6D) {
            return;
        }
        market.setEmcPool(stockId, next);
        market.recordPrice(stockId);
    }

    /** 冷却判断：到点就把这次记下来。 */
    private static boolean ready(String eventId, String stockId, long now) {
        if (LAST_EVENT.size() > 256) {
            LAST_EVENT.clear();
        }
        String key = eventId + "|" + stockId;
        Long last = LAST_EVENT.get(key);
        if (last != null && now - last < EVENT_COOLDOWN_TICKS) {
            return false;
        }
        LAST_EVENT.put(key, now);
        return true;
    }

    /** 退出世界 / 换存档时把冷却清掉，免得上一局的时间戳压住新一局。 */
    public static void reset() {
        LAST_EVENT.clear();
        BUBBLE_WATCH.clear();
    }

    // ------------------------------------------------------------------ 新闻里的人物

    private static String fundVoice(String stockId) {
        return voice("news.more_stock_loans.fund.", FUND_VOICES, stockId, 0);
    }

    private static String scholarVoice(String stockId) {
        return voice("news.more_stock_loans.scholar.", SCHOLAR_VOICES, stockId, 7);
    }

    private static String giantVoice(String stockId) {
        return voice("news.more_stock_loans.giant.", FUND_VOICES, stockId, 13);
    }

    private static String analystVoice(String stockId) {
        return voice("news.more_stock_loans.analyst.", ANALYST_VOICES, stockId, 19);
    }

    private static String voice(String prefix, int count, String stockId, int salt) {
        int index = Math.floorMod((stockId == null ? 0 : stockId.hashCode()) + salt, count);
        String key = prefix + (index + 1);
        String text = Component.translatable(key).getString();
        return text.equals(key) ? "" : text;
    }
}
