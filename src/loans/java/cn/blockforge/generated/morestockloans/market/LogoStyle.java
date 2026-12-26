package cn.blockforge.generated.morestockloans.market;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * 新上市公司的「图标风格库」：每家公司在上市那一刻摸一次奖，抽中哪套风格就跟着它一辈子。
 *
 * <p>风格由三部分组成：<b>配色</b>（底色 / 边框色 / 主图色，每套 8 组）、
 * <b>形状</b>（圆角方、六边形、盾牌、齿轮、票券、叶片……）和 <b>徽记</b>
 * （芯片、齿轮、麦穗、闪电、DNA、飞机、购物车……）。
 * 参考用户上传的风格表，把 15 个行业大类（科技、工业、金融、传媒、农业、物流、
 * 能源，加上医药、零售、航空、教育、新能源、餐饮、通信、汽车）全部接进来；
 * 每个大类里把配色 × 形状做交叉组合，保证同一行业内不会出现两套完全一样的风格。
 *
 * <p>抽奖结果是一个小整数（本行业池里的下标），跟着公司档案存在服务器存档里、
 * 也随报纸快照发给客户端，所以同一个代码在任何存档、任何机器上画出来的是同一个徽标，
 * 不会每帧变一个样，也不会因为重开游戏换了张脸。
 *
 * <p>老存档里没有这个字段的公司，用 {@link #stableIndex} 按股票代码算一个固定下标——
 * 同一家公司永远落到同一套风格，不用改存档也不会闪来闪去。
 * 前四套保留最早那批老公司的经典配色和形状，旧下标画出来还是熟悉的样子。
 */
public final class LogoStyle {
    /** 外框形状。 */
    public enum Shape {
        ROUNDED,
        CIRCLE,
        CIRCLE_BADGE,
        DOUBLE_RING,
        HEXAGON,
        OCTAGON,
        SHIELD,
        DIAMOND,
        DOUBLE_DIAMOND,
        SLANT,
        DOUBLE_FRAME,
        TRIANGLE,
        CAPSULE,
        CUT_RECT,
        CLOUD,
        SQUARE,
        TRAPEZOID,
        INV_TRAPEZOID,
        SWALLOWTAIL,
        ARCH,
        STEP,
        BOOKMARK,
        TICKET,
        ROUNDED_DIAMOND,
        QUATREFOIL,
        LEAF,
        DROP,
        TAG,
        ARROW,
        GEAR,
        STAR,
        CROSS,
        FAN,
        BOOK,
        WING,
        WAVE,
        SUN,
        CAR_SHIELD,
        MINER_BADGE,
        PENTAGON,
        APPLE,
        BAG,
        CHIP_SQUARE,
        LEAF_SHIELD;

        private final String key = "logo.more_stock_loans.shape." + name().toLowerCase(Locale.ROOT);

        public String langKey() {
            return this.key;
        }
    }

    /** 徽记（图标主体）。 */
    public enum Emblem {
        CHIP,
        LINE,
        NODES,
        SIGNAL,
        DATA,
        RACK,
        CODE,
        DRONE,
        ANTENNA,
        RAM,
        GEAR,
        ANVIL,
        BRICKS,
        CRANE,
        HELMET,
        WRENCH,
        BEAM,
        HOOK,
        ROLLER,
        RULER,
        CHART,
        CURRENCY,
        BUILDING,
        SCALE,
        KEY,
        COINS,
        SAFE,
        CANDLE,
        GLOBE,
        SCROLL,
        STAR,
        PLAY,
        FILM,
        MIC,
        APERTURE,
        CLAPPER,
        TOWER,
        HEADPHONE,
        SPOTLIGHT,
        SPEECH,
        LEAF,
        WHEAT,
        BARN,
        DROPLET,
        BOWL,
        FRUIT,
        SPROUT,
        BARREL,
        NET,
        HIVE,
        ARROW,
        CRATE,
        TRUCK,
        COMPASS,
        ROUTE,
        ANCHOR,
        CONTAINER,
        TIRE,
        SIGNPOST,
        PACKAGE,
        LIGHTNING,
        CRYSTAL,
        FLAME,
        PICKAXE,
        COAL,
        DERRICK,
        MINECART,
        ORE,
        TANK,
        VOLT,
        DNA,
        PILL,
        FLASK,
        MED_CROSS,
        MICROSCOPE,
        HEARTBEAT,
        VENTILATOR,
        CART,
        BAG,
        BARCODE,
        DISCOUNT,
        PLANE,
        ROCKET,
        RADAR,
        PROPELLER,
        WINGMARK,
        BOOK,
        CAP,
        PEN,
        ATOM,
        SOLAR,
        WINDMILL,
        RECYCLE,
        BATTERY,
        WATERLOOP,
        GLASS,
        SUITCASE,
        PLATE,
        UMBRELLA,
        SATELLITE,
        WAFER,
        FIBER,
        SIM,
        CAR,
        ROBOTARM,
        PISTON;

        private final String key = "logo.more_stock_loans.emblem." + name().toLowerCase(Locale.ROOT);

        public String langKey() {
            return this.key;
        }
    }

    /**
     * 一套完整风格：五种颜色 + 形状 + 徽记 + 配色名称（UI 上给玩家看名字用）。
     *
     * @param dark       底板暗部
     * @param main       底板主色
     * @param light      高光
     * @param outline    外描边
     * @param accent     徽记亮色
     * @param paletteKey 配色名称的语言键
     */
    public record Scheme(int dark, int main, int light, int outline, int accent,
                         Shape shape, Emblem emblem, String paletteKey) {
    }

    /** 一组配色：参考表里给出的「底 / 框 / 主图」。 */
    private record Palette(String key, int bg, int frame, int main) {
    }

    /** 一个大类的全部素材。 */
    private record Category(Palette[] palettes, Shape[] shapes, Emblem[] emblems, Scheme[] legacy) {
    }

    /** 行业 → 风格池的对应关系。 */
    private static final Map<String, String> CATEGORY = new LinkedHashMap<>();

    /** 每个大类的素材表（键是大类名）。 */
    private static final Map<String, Category> DEFS = new LinkedHashMap<>();

    /** 每个大类最终可抽到的风格池。 */
    private static final Map<String, Scheme[]> POOLS = new LinkedHashMap<>();

    static {

        CATEGORY.put("tech", "tech");
        CATEGORY.put("chip", "telecom");
        CATEGORY.put("medical", "medical");
        CATEGORY.put("cement", "industry");
        CATEGORY.put("textile", "industry");
        CATEGORY.put("realestate", "finance");
        CATEGORY.put("media", "media");
        CATEGORY.put("entertainment", "media");
        CATEGORY.put("food", "agri");
        CATEGORY.put("logistics", "logistics");
        CATEGORY.put("coal", "energy");
        CATEGORY.put("energy", "energy");
        CATEGORY.put("retail", "retail");
        CATEGORY.put("aviation", "aviation");
        CATEGORY.put("education", "education");
        CATEGORY.put("greenenergy", "greenenergy");
        CATEGORY.put("dining", "dining");
        CATEGORY.put("auto", "auto");

        DEFS.put("tech", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.tech.1", 0x001b1035, 0x0000f0ff, 0x00ff3cac),
                        new Palette("logo.more_stock_loans.palette.tech.2", 0x000b3d91, 0x00e6f1ff, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.tech.3", 0x00061a10, 0x0039ff14, 0x009cff57),
                        new Palette("logo.more_stock_loans.palette.tech.4", 0x0006283d, 0x0047b5ff, 0x00dff6ff),
                        new Palette("logo.more_stock_loans.palette.tech.5", 0x001c1c1e, 0x00ff453a, 0x00d1d1d6),
                        new Palette("logo.more_stock_loans.palette.tech.6", 0x00082032, 0x002c74b3, 0x00e8f9fd),
                        new Palette("logo.more_stock_loans.palette.tech.7", 0x00120a2a, 0x007b2cbf, 0x00e0aaff),
                        new Palette("logo.more_stock_loans.palette.tech.8", 0x0005201c, 0x0000e5a8, 0x00b8fff0),
                        new Palette("logo.more_stock_loans.palette.tech.9", 0x0020103a, 0x009d4edd, 0x00f0abfc),
                        new Palette("logo.more_stock_loans.palette.tech.10", 0x000b2e3a, 0x0022d3ee, 0x00fde047),
                        new Palette("logo.more_stock_loans.palette.tech.11", 0x001a0f0c, 0x00ff6b35, 0x00ffd166),
                        new Palette("logo.more_stock_loans.palette.tech.12", 0x000a1f1a, 0x00a3e635, 0x00ecfccb),
                        new Palette("logo.more_stock_loans.palette.tech.13", 0x001b2233, 0x006478ff, 0x00c7d2fe),
                        new Palette("logo.more_stock_loans.palette.tech.14", 0x00200c1a, 0x00ff4d8d, 0x00ffe4ef),
                },
                new Shape[]{Shape.HEXAGON, Shape.SLANT, Shape.ROUNDED, Shape.OCTAGON, Shape.CUT_RECT, Shape.CLOUD, Shape.DOUBLE_DIAMOND, Shape.CAPSULE, Shape.TRAPEZOID, Shape.STAR, Shape.PENTAGON, Shape.WAVE},
                new Emblem[]{Emblem.CHIP, Emblem.NODES, Emblem.LINE, Emblem.SIGNAL, Emblem.DATA, Emblem.RACK, Emblem.CODE, Emblem.DRONE, Emblem.ANTENNA, Emblem.RAM},
                new Scheme[]{
                        new Scheme(0xff16324a, 0xff1f6fa8, 0xff3fe0ff, 0xff0a1a28, 0xffb14cff, Shape.HEXAGON, Emblem.CHIP, "logo.more_stock_loans.palette.tech.1"),
                        new Scheme(0xff1b2e5a, 0xff2f6feb, 0xff9cc4ff, 0xff0b1733, 0xffffffff, Shape.ROUNDED, Emblem.LINE, "logo.more_stock_loans.palette.tech.2"),
                        new Scheme(0xff0e2418, 0xff17603a, 0xff5cff9e, 0xff04120a, 0xff7cff6b, Shape.ROUNDED, Emblem.NODES, "logo.more_stock_loans.palette.tech.3"),
                        new Scheme(0xff2a1440, 0xff6a2fa8, 0xff3fe0ff, 0xff12061f, 0xffff5ce1, Shape.DIAMOND, Emblem.NODES, "logo.more_stock_loans.palette.tech.7"),
                }));
        DEFS.put("industry", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.industry.1", 0x003b2416, 0x00d97706, 0x00fbbf24),
                        new Palette("logo.more_stock_loans.palette.industry.2", 0x002b2f33, 0x009ca3af, 0x00facc15),
                        new Palette("logo.more_stock_loans.palette.industry.3", 0x00171717, 0x00f97316, 0x00fdba74),
                        new Palette("logo.more_stock_loans.palette.industry.4", 0x00374151, 0x0093c5fd, 0x00e5e7eb),
                        new Palette("logo.more_stock_loans.palette.industry.5", 0x00241b10, 0x00b87333, 0x00f2c078),
                        new Palette("logo.more_stock_loans.palette.industry.6", 0x0010232b, 0x002e6f7e, 0x00a8dadc),
                        new Palette("logo.more_stock_loans.palette.industry.7", 0x002b0f0f, 0x00b91c1c, 0x00fca5a5),
                        new Palette("logo.more_stock_loans.palette.industry.8", 0x001e2022, 0x00b0b7bd, 0x00f1f5f9),
                        new Palette("logo.more_stock_loans.palette.industry.9", 0x00301a0a, 0x00f59e0b, 0x00fef3c7),
                        new Palette("logo.more_stock_loans.palette.industry.10", 0x0016171f, 0x0094a3b8, 0x00e2e8f0),
                        new Palette("logo.more_stock_loans.palette.industry.11", 0x002a1414, 0x00ef4444, 0x00fecaca),
                        new Palette("logo.more_stock_loans.palette.industry.12", 0x0017281c, 0x004ade80, 0x00dcfce7),
                        new Palette("logo.more_stock_loans.palette.industry.13", 0x00231c0d, 0x00c9a227, 0x00fef9c3),
                        new Palette("logo.more_stock_loans.palette.industry.14", 0x00191c26, 0x006b8cff, 0x00e0e7ff),
                },
                new Shape[]{Shape.SHIELD, Shape.GEAR, Shape.SQUARE, Shape.TRAPEZOID, Shape.SWALLOWTAIL, Shape.ARCH, Shape.STEP, Shape.INV_TRAPEZOID, Shape.OCTAGON, Shape.PENTAGON, Shape.CUT_RECT, Shape.TRIANGLE},
                new Emblem[]{Emblem.GEAR, Emblem.ANVIL, Emblem.BRICKS, Emblem.CRANE, Emblem.HELMET, Emblem.WRENCH, Emblem.BEAM, Emblem.HOOK, Emblem.ROLLER, Emblem.RULER},
                new Scheme[]{
                        new Scheme(0xff3a1b12, 0xff9e3a1e, 0xfff0a040, 0xff1e0b06, 0xffffd23f, Shape.SHIELD, Emblem.GEAR, "logo.more_stock_loans.palette.industry.1"),
                        new Scheme(0xff2b2f36, 0xff6b7480, 0xffd8e0e8, 0xff14171b, 0xffffc400, Shape.SLANT, Emblem.ANVIL, "logo.more_stock_loans.palette.industry.2"),
                        new Scheme(0xff1a1512, 0xff4a2e1a, 0xffff8a2b, 0xff080504, 0xffffb347, Shape.DOUBLE_FRAME, Emblem.BRICKS, "logo.more_stock_loans.palette.industry.3"),
                        new Scheme(0xff20313a, 0xff3c6b7a, 0xff9fe1f0, 0xff0c161b, 0xfff2f2f2, Shape.HEXAGON, Emblem.GEAR, "logo.more_stock_loans.palette.industry.6"),
                }));
        DEFS.put("finance", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.finance.1", 0x0014110f, 0x00d4af37, 0x00ffd700),
                        new Palette("logo.more_stock_loans.palette.finance.2", 0x00062c21, 0x00d4af37, 0x00f5e6a8),
                        new Palette("logo.more_stock_loans.palette.finance.3", 0x003b0d16, 0x00e0b84c, 0x00ffe08a),
                        new Palette("logo.more_stock_loans.palette.finance.4", 0x000f172a, 0x00cbd5e1, 0x00f8fafc),
                        new Palette("logo.more_stock_loans.palette.finance.5", 0x002a2118, 0x00c9a227, 0x00f8e7b0),
                        new Palette("logo.more_stock_loans.palette.finance.6", 0x0013261f, 0x006b8e23, 0x00d9e8c4),
                        new Palette("logo.more_stock_loans.palette.finance.7", 0x002e0d0d, 0x00d97706, 0x00fee2e2),
                        new Palette("logo.more_stock_loans.palette.finance.8", 0x00161b22, 0x008fa3b8, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.finance.9", 0x00150f0a, 0x00b8860b, 0x00ffe8a3),
                        new Palette("logo.more_stock_loans.palette.finance.10", 0x000b2320, 0x0014b8a6, 0x00ccfbf1),
                        new Palette("logo.more_stock_loans.palette.finance.11", 0x0021111a, 0x00be185d, 0x00fbcfe8),
                        new Palette("logo.more_stock_loans.palette.finance.12", 0x000f1a2b, 0x003b82f6, 0x00dbeafe),
                        new Palette("logo.more_stock_loans.palette.finance.13", 0x001d1d1d, 0x00d4d4d4, 0x00fafafa),
                        new Palette("logo.more_stock_loans.palette.finance.14", 0x0021180a, 0x00d97706, 0x00fde68a),
                },
                new Shape[]{Shape.DIAMOND, Shape.DOUBLE_FRAME, Shape.SHIELD, Shape.CIRCLE_BADGE, Shape.BOOKMARK, Shape.PENTAGON, Shape.TRIANGLE, Shape.DOUBLE_RING, Shape.OCTAGON, Shape.CAPSULE, Shape.CUT_RECT, Shape.ARCH},
                new Emblem[]{Emblem.CHART, Emblem.CURRENCY, Emblem.BUILDING, Emblem.SCALE, Emblem.KEY, Emblem.COINS, Emblem.SAFE, Emblem.CANDLE, Emblem.GLOBE, Emblem.SCROLL},
                new Scheme[]{
                        new Scheme(0xff1a1710, 0xff3a2f14, 0xfff0d46a, 0xff080604, 0xffffd700, Shape.DIAMOND, Emblem.CHART, "logo.more_stock_loans.palette.finance.1"),
                        new Scheme(0xff0f2a22, 0xff1c5c48, 0xff8fe3c2, 0xff05110d, 0xffe8c766, Shape.SHIELD, Emblem.CURRENCY, "logo.more_stock_loans.palette.finance.2"),
                        new Scheme(0xff3a1016, 0xff7a1f2b, 0xffe88a96, 0xff1a0508, 0xffffd46a, Shape.DOUBLE_FRAME, Emblem.BUILDING, "logo.more_stock_loans.palette.finance.3"),
                        new Scheme(0xff141e24, 0xff2a4a57, 0xffffe9a8, 0xff070b0e, 0xffffc857, Shape.HEXAGON, Emblem.BUILDING, "logo.more_stock_loans.palette.finance.4"),
                }));
        DEFS.put("media", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.media.1", 0x0024102e, 0x00ff4fd8, 0x0035f2df),
                        new Palette("logo.more_stock_loans.palette.media.2", 0x002a0f0f, 0x00ffd400, 0x00ff3b3b),
                        new Palette("logo.more_stock_loans.palette.media.3", 0x00111111, 0x00f5f5f5, 0x00d4d4d4),
                        new Palette("logo.more_stock_loans.palette.media.4", 0x001e1233, 0x00c084fc, 0x00fde68a),
                        new Palette("logo.more_stock_loans.palette.media.5", 0x001a0b2e, 0x0000e5ff, 0x00ff71ce),
                        new Palette("logo.more_stock_loans.palette.media.6", 0x00120607, 0x00dc2626, 0x00e5e5e5),
                        new Palette("logo.more_stock_loans.palette.media.7", 0x000a140a, 0x0022c55e, 0x00bef264),
                        new Palette("logo.more_stock_loans.palette.media.8", 0x001f1f1f, 0x00a3a3a3, 0x00fafafa),
                        new Palette("logo.more_stock_loans.palette.media.9", 0x00180a1f, 0x00e879f9, 0x00fae8ff),
                        new Palette("logo.more_stock_loans.palette.media.10", 0x00211005, 0x00fb923c, 0x00ffedd5),
                        new Palette("logo.more_stock_loans.palette.media.11", 0x000a1d2a, 0x0038bdf8, 0x00e0f2fe),
                        new Palette("logo.more_stock_loans.palette.media.12", 0x001d0b14, 0x00f43f5e, 0x00ffe4e6),
                        new Palette("logo.more_stock_loans.palette.media.13", 0x000b1f16, 0x0022c55e, 0x00dcfce7),
                        new Palette("logo.more_stock_loans.palette.media.14", 0x001c142b, 0x00a78bfa, 0x00ede9fe),
                },
                new Shape[]{Shape.CIRCLE_BADGE, Shape.STAR, Shape.ROUNDED, Shape.DIAMOND, Shape.TICKET, Shape.ROUNDED_DIAMOND, Shape.QUATREFOIL, Shape.ARCH, Shape.CAPSULE, Shape.SWALLOWTAIL, Shape.PENTAGON, Shape.SUN},
                new Emblem[]{Emblem.PLAY, Emblem.STAR, Emblem.FILM, Emblem.MIC, Emblem.APERTURE, Emblem.CLAPPER, Emblem.TOWER, Emblem.HEADPHONE, Emblem.SPOTLIGHT, Emblem.SPEECH},
                new Scheme[]{
                        new Scheme(0xff24102e, 0xff7a1f8c, 0xffff6bd6, 0xff100616, 0xff3ff2e0, Shape.CIRCLE, Emblem.STAR, "logo.more_stock_loans.palette.media.1"),
                        new Scheme(0xff3a2204, 0xffd99a00, 0xfffff27a, 0xff1e1102, 0xffe63946, Shape.CIRCLE, Emblem.PLAY, "logo.more_stock_loans.palette.media.2"),
                        new Scheme(0xff151515, 0xff3a3a3a, 0xfff2f2f2, 0xff000000, 0xffffffff, Shape.ROUNDED, Emblem.FILM, "logo.more_stock_loans.palette.media.3"),
                        new Scheme(0xff1a0f2e, 0xff4a2a8c, 0xff7af2ff, 0xff0a0616, 0xffff8adf, Shape.DIAMOND, Emblem.PLAY, "logo.more_stock_loans.palette.media.5"),
                }));
        DEFS.put("agri", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.agri.1", 0x001f2a12, 0x0084cc16, 0x00fde047),
                        new Palette("logo.more_stock_loans.palette.agri.2", 0x002b1d12, 0x00a16207, 0x0086efac),
                        new Palette("logo.more_stock_loans.palette.agri.3", 0x002a1f0f, 0x00eab308, 0x00fef3c7),
                        new Palette("logo.more_stock_loans.palette.agri.4", 0x00102a24, 0x0034d399, 0x00d1fae5),
                        new Palette("logo.more_stock_loans.palette.agri.5", 0x002a130a, 0x00ea580c, 0x00fed7aa),
                        new Palette("logo.more_stock_loans.palette.agri.6", 0x001c120c, 0x008b5e3c, 0x00e7cba9),
                        new Palette("logo.more_stock_loans.palette.agri.7", 0x000f2420, 0x005eead4, 0x00f0fdfa),
                        new Palette("logo.more_stock_loans.palette.agri.8", 0x001b1226, 0x00a855f7, 0x0086efac),
                        new Palette("logo.more_stock_loans.palette.agri.9", 0x001b2b0e, 0x0065a30d, 0x00d9f99d),
                        new Palette("logo.more_stock_loans.palette.agri.10", 0x002a1a0c, 0x00d97706, 0x00fed7aa),
                        new Palette("logo.more_stock_loans.palette.agri.11", 0x000e2a1e, 0x0010b981, 0x00d1fae5),
                        new Palette("logo.more_stock_loans.palette.agri.12", 0x00260f0f, 0x00dc2626, 0x00fee2e2),
                        new Palette("logo.more_stock_loans.palette.agri.13", 0x00182a33, 0x0038bdf8, 0x00e0f2fe),
                        new Palette("logo.more_stock_loans.palette.agri.14", 0x00241618, 0x00e879f9, 0x00fae8ff),
                },
                new Shape[]{Shape.CIRCLE, Shape.ROUNDED, Shape.DROP, Shape.HEXAGON, Shape.APPLE, Shape.LEAF, Shape.ARCH, Shape.SHIELD, Shape.ROUNDED_DIAMOND, Shape.TAG, Shape.BOOKMARK, Shape.TICKET},
                new Emblem[]{Emblem.WHEAT, Emblem.LEAF, Emblem.BARN, Emblem.DROPLET, Emblem.BOWL, Emblem.FRUIT, Emblem.SPROUT, Emblem.BARREL, Emblem.NET, Emblem.HIVE},
                new Scheme[]{
                        new Scheme(0xff1c2e12, 0xff3e7a2e, 0xffb8e986, 0xff0b1406, 0xffe0a82e, Shape.ROUNDED, Emblem.LEAF, "logo.more_stock_loans.palette.agri.1"),
                        new Scheme(0xff2e1e10, 0xff6b4a22, 0xffd6b073, 0xff140c05, 0xff8fbf5a, Shape.CIRCLE, Emblem.WHEAT, "logo.more_stock_loans.palette.agri.2"),
                        new Scheme(0xff3a2a08, 0xff9a7a16, 0xfff2de8a, 0xff1a1203, 0xffffe066, Shape.DOUBLE_FRAME, Emblem.WHEAT, "logo.more_stock_loans.palette.agri.3"),
                        new Scheme(0xff12301e, 0xff2e7a4e, 0xff8cf2b4, 0xff06150c, 0xff9fe8ff, Shape.ROUNDED, Emblem.DROPLET, "logo.more_stock_loans.palette.agri.4"),
                }));
        DEFS.put("logistics", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.logistics.1", 0x000b2545, 0x0038bdf8, 0x00fb923c),
                        new Palette("logo.more_stock_loans.palette.logistics.2", 0x001f2937, 0x00e5e7eb, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.logistics.3", 0x001b143a, 0x00a78bfa, 0x00facc15),
                        new Palette("logo.more_stock_loans.palette.logistics.4", 0x00171717, 0x00facc15, 0x00fde047),
                        new Palette("logo.more_stock_loans.palette.logistics.5", 0x000a2230, 0x000ea5e9, 0x00e0f2fe),
                        new Palette("logo.more_stock_loans.palette.logistics.6", 0x0016222a, 0x0067e8f9, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.logistics.7", 0x00211a16, 0x00a8a29e, 0x00e7e5e4),
                        new Palette("logo.more_stock_loans.palette.logistics.8", 0x002a0a0a, 0x00ef4444, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.logistics.9", 0x000a1c33, 0x000ea5e9, 0x00e0f2fe),
                        new Palette("logo.more_stock_loans.palette.logistics.10", 0x001c1508, 0x00f59e0b, 0x00fef3c7),
                        new Palette("logo.more_stock_loans.palette.logistics.11", 0x00161616, 0x00a3a3a3, 0x00fafafa),
                        new Palette("logo.more_stock_loans.palette.logistics.12", 0x000f2318, 0x0022c55e, 0x00dcfce7),
                        new Palette("logo.more_stock_loans.palette.logistics.13", 0x00220e0a, 0x00f97316, 0x00ffedd5),
                        new Palette("logo.more_stock_loans.palette.logistics.14", 0x00170f2b, 0x00818cf8, 0x00e0e7ff),
                },
                new Shape[]{Shape.ARROW, Shape.HEXAGON, Shape.CAPSULE, Shape.TRIANGLE, Shape.TAG, Shape.SLANT, Shape.CUT_RECT, Shape.DOUBLE_FRAME, Shape.STEP, Shape.ARCH, Shape.SWALLOWTAIL, Shape.BOOKMARK},
                new Emblem[]{Emblem.ARROW, Emblem.CRATE, Emblem.TRUCK, Emblem.COMPASS, Emblem.ROUTE, Emblem.ANCHOR, Emblem.CONTAINER, Emblem.TIRE, Emblem.SIGNPOST, Emblem.PACKAGE},
                new Scheme[]{
                        new Scheme(0xff10233a, 0xff1f5a9e, 0xff6fb6ff, 0xff06121e, 0xffff8a2b, Shape.SLANT, Emblem.ARROW, "logo.more_stock_loans.palette.logistics.1"),
                        new Scheme(0xff23272b, 0xff6b7278, 0xffedf2f5, 0xff0d0f11, 0xffffffff, Shape.HEXAGON, Emblem.CRATE, "logo.more_stock_loans.palette.logistics.2"),
                        new Scheme(0xff1a1233, 0xff4a2a9e, 0xffb89cff, 0xff0a0618, 0xffffd23f, Shape.DIAMOND, Emblem.ROUTE, "logo.more_stock_loans.palette.logistics.3"),
                        new Scheme(0xff0e2a2e, 0xff1f7a84, 0xff7fe8f0, 0xff041213, 0xffffa53f, Shape.ROUNDED, Emblem.CRATE, "logo.more_stock_loans.palette.logistics.5"),
                }));
        DEFS.put("energy", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.energy.1", 0x00141414, 0x00facc15, 0x00fde047),
                        new Palette("logo.more_stock_loans.palette.energy.2", 0x001a0a0a, 0x00ef4444, 0x00fb923c),
                        new Palette("logo.more_stock_loans.palette.energy.3", 0x000a1931, 0x003b82f6, 0x0093c5fd),
                        new Palette("logo.more_stock_loans.palette.energy.4", 0x001e1b2e, 0x00c084fc, 0x00facc15),
                        new Palette("logo.more_stock_loans.palette.energy.5", 0x00151c17, 0x0065a30d, 0x00d9f99d),
                        new Palette("logo.more_stock_loans.palette.energy.6", 0x00220e0a, 0x00f97316, 0x00fed7aa),
                        new Palette("logo.more_stock_loans.palette.energy.7", 0x00120e1a, 0x007c3aed, 0x00ddd6fe),
                        new Palette("logo.more_stock_loans.palette.energy.8", 0x00101820, 0x0022d3ee, 0x00fde047),
                        new Palette("logo.more_stock_loans.palette.energy.9", 0x001b1408, 0x00eab308, 0x00fef9c3),
                        new Palette("logo.more_stock_loans.palette.energy.10", 0x00200c0c, 0x00dc2626, 0x00fee2e2),
                        new Palette("logo.more_stock_loans.palette.energy.11", 0x000a1720, 0x000ea5e9, 0x00bae6fd),
                        new Palette("logo.more_stock_loans.palette.energy.12", 0x00181a0f, 0x0084cc16, 0x00ecfccb),
                        new Palette("logo.more_stock_loans.palette.energy.13", 0x001c1226, 0x00a855f7, 0x00ede9fe),
                        new Palette("logo.more_stock_loans.palette.energy.14", 0x00241c0c, 0x00f59e0b, 0x00fde68a),
                },
                new Shape[]{Shape.TRIANGLE, Shape.SHIELD, Shape.MINER_BADGE, Shape.HEXAGON, Shape.ARCH, Shape.SLANT, Shape.PENTAGON, Shape.DOUBLE_FRAME, Shape.GEAR, Shape.OCTAGON, Shape.CUT_RECT, Shape.DROP},
                new Emblem[]{Emblem.LIGHTNING, Emblem.CRYSTAL, Emblem.FLAME, Emblem.PICKAXE, Emblem.COAL, Emblem.DERRICK, Emblem.MINECART, Emblem.ORE, Emblem.TANK, Emblem.VOLT},
                new Scheme[]{
                        new Scheme(0xff15140a, 0xff4a3a00, 0xffffe14d, 0xff060600, 0xffffc400, Shape.TRIANGLE, Emblem.LIGHTNING, "logo.more_stock_loans.palette.energy.1"),
                        new Scheme(0xff2a0a05, 0xff8a1f0a, 0xffff8a3f, 0xff120301, 0xffffc24d, Shape.SHIELD, Emblem.FLAME, "logo.more_stock_loans.palette.energy.2"),
                        new Scheme(0xff0a1733, 0xff1a3a8a, 0xff5c9cff, 0xff040a18, 0xff7af2ff, Shape.HEXAGON, Emblem.CRYSTAL, "logo.more_stock_loans.palette.energy.3"),
                        new Scheme(0xff1a1a0a, 0xff6b5a00, 0xfffff27a, 0xff080800, 0xffffd700, Shape.DOUBLE_FRAME, Emblem.LIGHTNING, "logo.more_stock_loans.palette.energy.8"),
                }));
        DEFS.put("medical", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.medical.1", 0x000b2a2f, 0x002dd4bf, 0x00ecfeff),
                        new Palette("logo.more_stock_loans.palette.medical.2", 0x002a0f14, 0x00fb7185, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.medical.3", 0x000c1f2e, 0x0038bdf8, 0x00a7f3d0),
                        new Palette("logo.more_stock_loans.palette.medical.4", 0x001b1029, 0x00a78bfa, 0x00f3e8ff),
                        new Palette("logo.more_stock_loans.palette.medical.5", 0x002a1410, 0x00fb923c, 0x00fff7ed),
                        new Palette("logo.more_stock_loans.palette.medical.6", 0x000a2030, 0x0038bdf8, 0x00f0f9ff),
                        new Palette("logo.more_stock_loans.palette.medical.7", 0x00161033, 0x00818cf8, 0x00e9d5ff),
                        new Palette("logo.more_stock_loans.palette.medical.8", 0x000f2620, 0x0034d399, 0x00ecfdf5),
                        new Palette("logo.more_stock_loans.palette.medical.9", 0x000b2422, 0x0014b8a6, 0x00ccfbf1),
                        new Palette("logo.more_stock_loans.palette.medical.10", 0x00210e17, 0x00e11d48, 0x00ffe4e6),
                        new Palette("logo.more_stock_loans.palette.medical.11", 0x000d1c2e, 0x003b82f6, 0x00dbeafe),
                        new Palette("logo.more_stock_loans.palette.medical.12", 0x001b1226, 0x00a855f7, 0x00f3e8ff),
                        new Palette("logo.more_stock_loans.palette.medical.13", 0x00122818, 0x0022c55e, 0x00dcfce7),
                        new Palette("logo.more_stock_loans.palette.medical.14", 0x00241b0a, 0x00f59e0b, 0x00fef3c7),
                },
                new Shape[]{Shape.CAPSULE, Shape.ROUNDED, Shape.CROSS, Shape.DROP, Shape.HEXAGON, Shape.SHIELD, Shape.CIRCLE, Shape.OCTAGON, Shape.PENTAGON, Shape.ARCH, Shape.CUT_RECT, Shape.STAR},
                new Emblem[]{Emblem.DNA, Emblem.PILL, Emblem.FLASK, Emblem.MED_CROSS, Emblem.MICROSCOPE, Emblem.BATTERY, Emblem.DROPLET, Emblem.HEARTBEAT, Emblem.VENTILATOR, Emblem.ATOM},
                new Scheme[0]));
        DEFS.put("retail", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.retail.1", 0x002b1208, 0x00fb923c, 0x00ffedd5),
                        new Palette("logo.more_stock_loans.palette.retail.2", 0x001b1230, 0x00c084fc, 0x00fde68a),
                        new Palette("logo.more_stock_loans.palette.retail.3", 0x00171717, 0x00fde047, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.retail.4", 0x000f2417, 0x004ade80, 0x00fca5a5),
                        new Palette("logo.more_stock_loans.palette.retail.5", 0x001b1026, 0x00f472b6, 0x00fde68a),
                        new Palette("logo.more_stock_loans.palette.retail.6", 0x000b1d33, 0x003b82f6, 0x00fb923c),
                        new Palette("logo.more_stock_loans.palette.retail.7", 0x002a2118, 0x00c9a227, 0x00fef3c7),
                        new Palette("logo.more_stock_loans.palette.retail.8", 0x00151515, 0x00e5e5e5, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.retail.9", 0x00210f0a, 0x00f97316, 0x00ffedd5),
                        new Palette("logo.more_stock_loans.palette.retail.10", 0x001b0c2a, 0x00a855f7, 0x00f3e8ff),
                        new Palette("logo.more_stock_loans.palette.retail.11", 0x00200a14, 0x00ec4899, 0x00fce7f3),
                        new Palette("logo.more_stock_loans.palette.retail.12", 0x000a2420, 0x0014b8a6, 0x00ccfbf1),
                        new Palette("logo.more_stock_loans.palette.retail.13", 0x001a1a0a, 0x00eab308, 0x00fef9c3),
                        new Palette("logo.more_stock_loans.palette.retail.14", 0x000b1a2b, 0x003b82f6, 0x00dbeafe),
                },
                new Shape[]{Shape.BAG, Shape.TAG, Shape.ROUNDED, Shape.SWALLOWTAIL, Shape.SQUARE, Shape.CIRCLE, Shape.HEXAGON, Shape.CUT_RECT, Shape.BOOKMARK, Shape.TICKET, Shape.ARCH, Shape.STAR},
                new Emblem[]{Emblem.CART, Emblem.BAG, Emblem.BARCODE, Emblem.DISCOUNT, Emblem.PACKAGE, Emblem.COINS, Emblem.TRUCK, Emblem.STAR, Emblem.KEY, Emblem.CHART},
                new Scheme[0]));
        DEFS.put("aviation", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.aviation.1", 0x000a1626, 0x0060a5fa, 0x00e2e8f0),
                        new Palette("logo.more_stock_loans.palette.aviation.2", 0x0014171a, 0x0064748b, 0x00f8fafc),
                        new Palette("logo.more_stock_loans.palette.aviation.3", 0x00260a0a, 0x00f87171, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.aviation.4", 0x0006140a, 0x004ade80, 0x00dcfce7),
                        new Palette("logo.more_stock_loans.palette.aviation.5", 0x00071e2b, 0x0006b6d4, 0x00e0f7fa),
                        new Palette("logo.more_stock_loans.palette.aviation.6", 0x001b2025, 0x0094a3b8, 0x00f8fafc),
                        new Palette("logo.more_stock_loans.palette.aviation.7", 0x00141414, 0x00facc15, 0x00f5f5f5),
                        new Palette("logo.more_stock_loans.palette.aviation.8", 0x0012102a, 0x008b5cf6, 0x00e9d5ff),
                        new Palette("logo.more_stock_loans.palette.aviation.9", 0x000a1a2b, 0x0060a5fa, 0x00dbeafe),
                        new Palette("logo.more_stock_loans.palette.aviation.10", 0x001c1c1c, 0x00e5e7eb, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.aviation.11", 0x002b1210, 0x00f97316, 0x00ffedd5),
                        new Palette("logo.more_stock_loans.palette.aviation.12", 0x000f1f16, 0x0022c55e, 0x00dcfce7),
                        new Palette("logo.more_stock_loans.palette.aviation.13", 0x001b1226, 0x00a855f7, 0x00ede9fe),
                        new Palette("logo.more_stock_loans.palette.aviation.14", 0x00201216, 0x00f43f5e, 0x00ffe4e6),
                },
                new Shape[]{Shape.WING, Shape.SHIELD, Shape.HEXAGON, Shape.TRIANGLE, Shape.SLANT, Shape.DIAMOND, Shape.OCTAGON, Shape.CAPSULE, Shape.ARROW, Shape.ROUNDED, Shape.STAR, Shape.ARCH},
                new Emblem[]{Emblem.PLANE, Emblem.ROCKET, Emblem.RADAR, Emblem.PROPELLER, Emblem.WINGMARK, Emblem.SATELLITE, Emblem.COMPASS, Emblem.LIGHTNING, Emblem.CRYSTAL, Emblem.TANK},
                new Scheme[0]));
        DEFS.put("education", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.education.1", 0x000f1a33, 0x00eab308, 0x00fef9c3),
                        new Palette("logo.more_stock_loans.palette.education.2", 0x0010241b, 0x0086efac, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.education.3", 0x00241a10, 0x00d6a756, 0x00fff7e6),
                        new Palette("logo.more_stock_loans.palette.education.4", 0x00161b26, 0x0094a3b8, 0x00e0f2fe),
                        new Palette("logo.more_stock_loans.palette.education.5", 0x002e0d0d, 0x00e0b84c, 0x00fee2e2),
                        new Palette("logo.more_stock_loans.palette.education.6", 0x000b1f3a, 0x0038bdf8, 0x00f0f9ff),
                        new Palette("logo.more_stock_loans.palette.education.7", 0x0010241b, 0x00d6a756, 0x00fff7e6),
                        new Palette("logo.more_stock_loans.palette.education.8", 0x0014210f, 0x00f97316, 0x00bbf7d0),
                        new Palette("logo.more_stock_loans.palette.education.9", 0x000f1c33, 0x003b82f6, 0x00dbeafe),
                        new Palette("logo.more_stock_loans.palette.education.10", 0x00241a0c, 0x00d97706, 0x00fef3c7),
                        new Palette("logo.more_stock_loans.palette.education.11", 0x00102a1e, 0x0010b981, 0x00d1fae5),
                        new Palette("logo.more_stock_loans.palette.education.12", 0x001b132e, 0x008b5cf6, 0x00ede9fe),
                        new Palette("logo.more_stock_loans.palette.education.13", 0x00260f14, 0x00e11d48, 0x00ffe4e6),
                        new Palette("logo.more_stock_loans.palette.education.14", 0x001c1c0e, 0x00eab308, 0x00fef9c3),
                },
                new Shape[]{Shape.BOOK, Shape.SHIELD, Shape.ROUNDED, Shape.ARCH, Shape.SQUARE, Shape.HEXAGON, Shape.CIRCLE, Shape.CUT_RECT, Shape.BOOKMARK, Shape.PENTAGON, Shape.ROUNDED_DIAMOND, Shape.STEP},
                new Emblem[]{Emblem.BOOK, Emblem.MICROSCOPE, Emblem.CAP, Emblem.PEN, Emblem.ATOM, Emblem.GLOBE, Emblem.SCROLL, Emblem.CHART, Emblem.STAR, Emblem.FLASK},
                new Scheme[0]));
        DEFS.put("greenenergy", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.greenenergy.1", 0x000b1f33, 0x0038bdf8, 0x00facc15),
                        new Palette("logo.more_stock_loans.palette.greenenergy.2", 0x00102a2a, 0x0099f6e4, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.greenenergy.3", 0x000e2414, 0x0022c55e, 0x00f0fdf4),
                        new Palette("logo.more_stock_loans.palette.greenenergy.4", 0x001a102e, 0x00c084fc, 0x0067e8f9),
                        new Palette("logo.more_stock_loans.palette.greenenergy.5", 0x001a102e, 0x00c084fc, 0x00faf5ff),
                        new Palette("logo.more_stock_loans.palette.greenenergy.6", 0x000c2117, 0x0022c55e, 0x00dcfce7),
                        new Palette("logo.more_stock_loans.palette.greenenergy.7", 0x00071e2b, 0x000ea5e9, 0x00e0f2fe),
                        new Palette("logo.more_stock_loans.palette.greenenergy.8", 0x00241008, 0x00fb923c, 0x00ffedd5),
                        new Palette("logo.more_stock_loans.palette.greenenergy.9", 0x000f2a1c, 0x0022c55e, 0x00dcfce7),
                        new Palette("logo.more_stock_loans.palette.greenenergy.10", 0x000a1f33, 0x000ea5e9, 0x00bae6fd),
                        new Palette("logo.more_stock_loans.palette.greenenergy.11", 0x002a200a, 0x00facc15, 0x00fef9c3),
                        new Palette("logo.more_stock_loans.palette.greenenergy.12", 0x001c1226, 0x00a855f7, 0x00ede9fe),
                        new Palette("logo.more_stock_loans.palette.greenenergy.13", 0x000e2422, 0x0014b8a6, 0x00ccfbf1),
                        new Palette("logo.more_stock_loans.palette.greenenergy.14", 0x0024120c, 0x00f97316, 0x00ffedd5),
                },
                new Shape[]{Shape.LEAF_SHIELD, Shape.HEXAGON, Shape.SUN, Shape.ROUNDED_DIAMOND, Shape.ROUNDED, Shape.CIRCLE, Shape.SHIELD, Shape.LEAF, Shape.DROP, Shape.STAR, Shape.ARCH, Shape.TRAPEZOID},
                new Emblem[]{Emblem.SOLAR, Emblem.WINDMILL, Emblem.RECYCLE, Emblem.BATTERY, Emblem.WATERLOOP, Emblem.LEAF, Emblem.DROPLET, Emblem.FLAME, Emblem.LIGHTNING, Emblem.SPROUT},
                new Scheme[0]));
        DEFS.put("dining", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.dining.1", 0x002a0a0a, 0x00f97316, 0x00fde68a),
                        new Palette("logo.more_stock_loans.palette.dining.2", 0x00082633, 0x0022d3ee, 0x00fde047),
                        new Palette("logo.more_stock_loans.palette.dining.3", 0x0014110f, 0x00d4af37, 0x00fff8dc),
                        new Palette("logo.more_stock_loans.palette.dining.4", 0x001f120a, 0x00fb923c, 0x0067e8f9),
                        new Palette("logo.more_stock_loans.palette.dining.5", 0x00241710, 0x00b87333, 0x00fef3c7),
                        new Palette("logo.more_stock_loans.palette.dining.6", 0x00122419, 0x0084cc16, 0x00f0fdf4),
                        new Palette("logo.more_stock_loans.palette.dining.7", 0x002a1018, 0x00fb7185, 0x00fff1f2),
                        new Palette("logo.more_stock_loans.palette.dining.8", 0x001b1026, 0x00a855f7, 0x00fde047),
                        new Palette("logo.more_stock_loans.palette.dining.9", 0x00240f0c, 0x00ef4444, 0x00fee2e2),
                        new Palette("logo.more_stock_loans.palette.dining.10", 0x0024160a, 0x00f59e0b, 0x00fef3c7),
                        new Palette("logo.more_stock_loans.palette.dining.11", 0x000f2418, 0x0022c55e, 0x00dcfce7),
                        new Palette("logo.more_stock_loans.palette.dining.12", 0x000b1d2e, 0x0038bdf8, 0x00e0f2fe),
                        new Palette("logo.more_stock_loans.palette.dining.13", 0x001f1026, 0x00c084fc, 0x00f3e8ff),
                        new Palette("logo.more_stock_loans.palette.dining.14", 0x00241a14, 0x00b87333, 0x00fef3c7),
                },
                new Shape[]{Shape.CIRCLE_BADGE, Shape.TAG, Shape.ARCH, Shape.FAN, Shape.ROUNDED, Shape.HEXAGON, Shape.DIAMOND, Shape.STAR, Shape.ROUNDED_DIAMOND, Shape.SWALLOWTAIL, Shape.PENTAGON, Shape.BOOKMARK},
                new Emblem[]{Emblem.GLASS, Emblem.SUITCASE, Emblem.COMPASS, Emblem.PLATE, Emblem.UMBRELLA, Emblem.BOWL, Emblem.FRUIT, Emblem.FLAME, Emblem.SPROUT, Emblem.BARREL},
                new Scheme[0]));
        DEFS.put("telecom", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.telecom.1", 0x000d1326, 0x00818cf8, 0x00e0e7ff),
                        new Palette("logo.more_stock_loans.palette.telecom.2", 0x00171a1f, 0x00cbd5e1, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.telecom.3", 0x0008140c, 0x0022c55e, 0x00bbf7d0),
                        new Palette("logo.more_stock_loans.palette.telecom.4", 0x001e1026, 0x00f472b6, 0x00fdba74),
                        new Palette("logo.more_stock_loans.palette.telecom.5", 0x000a1931, 0x003b82f6, 0x00facc15),
                        new Palette("logo.more_stock_loans.palette.telecom.6", 0x00160f2e, 0x00a78bfa, 0x00f5f3ff),
                        new Palette("logo.more_stock_loans.palette.telecom.7", 0x00161616, 0x00f97316, 0x00fed7aa),
                        new Palette("logo.more_stock_loans.palette.telecom.8", 0x00101b22, 0x0022d3ee, 0x00f1f5f9),
                        new Palette("logo.more_stock_loans.palette.telecom.9", 0x000c1526, 0x006366f1, 0x00e0e7ff),
                        new Palette("logo.more_stock_loans.palette.telecom.10", 0x000f2420, 0x0014b8a6, 0x00ccfbf1),
                        new Palette("logo.more_stock_loans.palette.telecom.11", 0x0020140a, 0x00f97316, 0x00ffedd5),
                        new Palette("logo.more_stock_loans.palette.telecom.12", 0x001c1026, 0x00d946ef, 0x00fae8ff),
                        new Palette("logo.more_stock_loans.palette.telecom.13", 0x00101f12, 0x0022c55e, 0x00dcfce7),
                        new Palette("logo.more_stock_loans.palette.telecom.14", 0x001f1f24, 0x00cbd5e1, 0x00ffffff),
                },
                new Shape[]{Shape.WAVE, Shape.CHIP_SQUARE, Shape.HEXAGON, Shape.SLANT, Shape.OCTAGON, Shape.SQUARE, Shape.CIRCLE, Shape.DIAMOND, Shape.CAPSULE, Shape.CUT_RECT, Shape.STAR, Shape.ARCH},
                new Emblem[]{Emblem.SATELLITE, Emblem.TOWER, Emblem.WAFER, Emblem.FIBER, Emblem.SIM, Emblem.CHIP, Emblem.ANTENNA, Emblem.SIGNAL, Emblem.LIGHTNING, Emblem.DATA},
                new Scheme[0]));
        DEFS.put("auto", new Category(
                new Palette[]{
                        new Palette("logo.more_stock_loans.palette.auto.1", 0x001a0a0a, 0x00dc2626, 0x00f5f5f5),
                        new Palette("logo.more_stock_loans.palette.auto.2", 0x00171717, 0x00facc15, 0x00e5e7eb),
                        new Palette("logo.more_stock_loans.palette.auto.3", 0x000a2229, 0x002dd4bf, 0x00ffffff),
                        new Palette("logo.more_stock_loans.palette.auto.4", 0x000b1d33, 0x003b82f6, 0x00fb923c),
                        new Palette("logo.more_stock_loans.palette.auto.5", 0x001a2214, 0x0084cc16, 0x00e5e7eb),
                        new Palette("logo.more_stock_loans.palette.auto.6", 0x00171717, 0x00f97316, 0x00fdba74),
                        new Palette("logo.more_stock_loans.palette.auto.7", 0x000e1a26, 0x0060a5fa, 0x00f8fafc),
                        new Palette("logo.more_stock_loans.palette.auto.8", 0x002a0d14, 0x00ef4444, 0x00fee2e2),
                        new Palette("logo.more_stock_loans.palette.auto.9", 0x00241010, 0x00ef4444, 0x00fee2e2),
                        new Palette("logo.more_stock_loans.palette.auto.10", 0x000f1a26, 0x003b82f6, 0x00dbeafe),
                        new Palette("logo.more_stock_loans.palette.auto.11", 0x00231c0a, 0x00f59e0b, 0x00fef3c7),
                        new Palette("logo.more_stock_loans.palette.auto.12", 0x00101f18, 0x0022c55e, 0x00dcfce7),
                        new Palette("logo.more_stock_loans.palette.auto.13", 0x001b1b1f, 0x00a1a1aa, 0x00f4f4f5),
                        new Palette("logo.more_stock_loans.palette.auto.14", 0x001f1220, 0x00c084fc, 0x00f3e8ff),
                },
                new Shape[]{Shape.GEAR, Shape.HEXAGON, Shape.CAR_SHIELD, Shape.TRAPEZOID, Shape.ROUNDED, Shape.PENTAGON, Shape.SLANT, Shape.SHIELD, Shape.TRIANGLE, Shape.OCTAGON, Shape.CUT_RECT, Shape.ARROW},
                new Emblem[]{Emblem.CAR, Emblem.WRENCH, Emblem.ROBOTARM, Emblem.TIRE, Emblem.PISTON, Emblem.GEAR, Emblem.LIGHTNING, Emblem.BATTERY, Emblem.BEAM, Emblem.ROLLER},
                new Scheme[0]));

        for (Map.Entry<String, Category> entry : DEFS.entrySet()) {
            POOLS.put(entry.getKey(), buildPool(entry.getValue()));
        }
    }

    private LogoStyle() {
    }

    /**
     * 把一个大类的配色、形状、徽记铺成风格池：老的四套排最前（老存档下标不变），
     * 后面每套「配色 + 形状」配一个轮转到的徽记，并且跳过和老风格完全重复的组合。
     */
    private static Scheme[] buildPool(Category def) {
        List<Scheme> list = new ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (Scheme legacy : def.legacy()) {
            list.add(legacy);
            seen.add(legacy.paletteKey() + '|' + legacy.shape() + '|' + legacy.emblem());
        }
        Palette[] palettes = def.palettes();
        Shape[] shapes = def.shapes();
        Emblem[] emblems = def.emblems();
        if (palettes == null || shapes == null || emblems == null || emblems.length == 0) {
            return list.toArray(new Scheme[0]);
        }
        int counter = 0;
        for (Palette palette : palettes) {
            if (palette == null) {
                continue;
            }
            for (Shape shape : shapes) {
                if (shape == null) {
                    continue;
                }
                Emblem emblem = emblems[Math.floorMod(counter++, emblems.length)];
                String signature = palette.key() + '|' + shape + '|' + emblem;
                if (!seen.add(signature)) {
                    continue;
                }
                list.add(toScheme(palette, shape, emblem));
            }
        }
        return list.toArray(new Scheme[0]);
    }

    /** 用参考表里的「底 / 框 / 主图」三色生成一套完整配色。 */
    private static Scheme toScheme(Palette palette, Shape shape, Emblem emblem) {
        int dark = shade(palette.bg(), 0.50F);
        int main = mix(palette.bg(), palette.frame(), 0.22F);
        int light = mix(palette.frame(), 0xFFFFFFFF, 0.55F);
        int outline = palette.frame();
        int accent = palette.main();
        return new Scheme(dark, main, light, outline, accent, shape, emblem, palette.key());
    }

    private static String categoryOf(String sectorId) {
        if (sectorId == null) {
            return "industry";
        }
        String key = sectorId.toLowerCase(Locale.ROOT);
        String category = CATEGORY.get(key);
        if (category != null) {
            return category;
        }
        // 没登记的新行业按大类名字直接认，实在不认识就归到工业池
        return POOLS.containsKey(key) ? key : "industry";
    }

    /** 这个行业池里有几套风格。 */
    public static int schemeCount(String sectorId) {
        Scheme[] pool = POOLS.get(categoryOf(sectorId));
        return pool == null ? 0 : pool.length;
    }

    /** 取一套风格：下标越界/负数自动夹回合法范围，永远不返回 null。 */
    public static Scheme scheme(String sectorId, int index) {
        Scheme[] pool = POOLS.get(categoryOf(sectorId));
        if (pool == null || pool.length == 0) {
            return POOLS.get("industry")[0];
        }
        return pool[Math.floorMod(index, pool.length)];
    }

    /** 上市时摸一次奖：在行业池里随机抽一套。 */
    public static int roll(String sectorId, Random random) {
        int count = schemeCount(sectorId);
        if (count <= 0) {
            return 0;
        }
        Random source = random == null ? new Random() : random;
        return source.nextInt(count);
    }

    /**
     * 老存档（没有存下标）用的固定下标：只按股票代码算，同一家永远同一套风格，
     * 不依赖随机数、不依赖机器，也不会每帧变。
     */
    public static int stableIndex(String stockId, String sectorId) {
        int count = schemeCount(sectorId);
        if (count <= 0) {
            return 0;
        }
        String seed = stockId == null ? "" : stockId;
        return Math.floorMod(seed.hashCode(), count);
    }

    private static int shade(int color, float factor) {
        return mix(color, 0xFF000000, 1.0F - Math.max(0.0F, Math.min(1.0F, factor)));
    }

    private static int mix(int from, int to, float ratio) {
        float t = Math.max(0.0F, Math.min(1.0F, ratio));
        int a = (int) (((from >>> 24) & 0xFF) * (1.0F - t) + ((to >>> 24) & 0xFF) * t);
        int r = (int) (((from >>> 16) & 0xFF) * (1.0F - t) + ((to >>> 16) & 0xFF) * t);
        int g = (int) (((from >>> 8) & 0xFF) * (1.0F - t) + ((to >>> 8) & 0xFF) * t);
        int b = (int) ((from & 0xFF) * (1.0F - t) + (to & 0xFF) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
