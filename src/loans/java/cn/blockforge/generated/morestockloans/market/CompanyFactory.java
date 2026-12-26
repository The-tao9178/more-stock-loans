package cn.blockforge.generated.morestockloans.market;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * 新公司的「注册处」：随机生成名字、股票代码、行业、发行价和总股本。
 *
 * <p>名字 = 字号 + 行业后缀（比如「远山」+「煤业」= 远山煤业），字号池全是普通词组合，
 * 不碰现实里的企业名。行业决定它对标哪个物品（只影响主模组界面上「对标 EMC」的参考价），
 * 也决定它以后会撞上哪些「板块新闻」。
 *
 * <p>如果是某家公司的 CEO/项目总监自己出来单干（见 {@link CompanyLifecycle}），
 * 新公司会被安排在他原来的行业里，名字也用他的姓——这样几轮之后，同一个行业里会攒下
 * 两三家互相挖人的对手，事件联动才有戏。
 */
public final class CompanyFactory {
    private static final Random RANDOM = new Random();

    /** 一个行业：后缀、对标物品、发行价系数。 */
    private record Sector(String suffix, String itemId, double priceFactor) {
    }

    private static final Map<String, Sector> SECTORS = new LinkedHashMap<>();

    static {
        SECTORS.put("coal", new Sector("煤业", "minecraft:coal", 1.0D));
        SECTORS.put("textile", new Sector("纺织", "minecraft:white_wool", 0.85D));
        SECTORS.put("media", new Sector("传媒", "minecraft:paper", 1.20D));
        SECTORS.put("realestate", new Sector("置业", "minecraft:bricks", 1.40D));
        SECTORS.put("tech", new Sector("科技", "minecraft:redstone", 1.50D));
        SECTORS.put("cement", new Sector("建材", "minecraft:stone", 0.90D));
        SECTORS.put("food", new Sector("食品", "minecraft:bread", 0.75D));
        SECTORS.put("logistics", new Sector("物流", "minecraft:chest", 0.80D));
        SECTORS.put("energy", new Sector("能源", "minecraft:glowstone", 1.30D));
        SECTORS.put("medical", new Sector("医药", "minecraft:honey_bottle", 1.60D));
        SECTORS.put("chip", new Sector("半导体", "minecraft:amethyst_shard", 1.80D));
        SECTORS.put("entertainment", new Sector("娱乐", "minecraft:jukebox", 1.10D));
        SECTORS.put("retail", new Sector("零售", "minecraft:emerald", 1.05D));
        SECTORS.put("aviation", new Sector("航空", "minecraft:firework_rocket", 1.35D));
        SECTORS.put("education", new Sector("教育", "minecraft:book", 1.00D));
        SECTORS.put("greenenergy", new Sector("新能源", "minecraft:glowstone_dust", 1.45D));
        SECTORS.put("dining", new Sector("餐饮", "minecraft:cake", 0.95D));
        SECTORS.put("auto", new Sector("汽车", "minecraft:iron_ingot", 1.25D));
    }

    /** 字号池：两三个字的普通词，拼上行业后缀都像一家正经公司，又不会撞到现实品牌。 */
    private static final String[] PREFIXES = {
            "远山", "恒川", "金鼎", "云帆", "青禾", "星野", "泰和", "鼎盛", "万川", "安澜",
            "明远", "瑞泽", "博源", "华拓", "启程", "正弘", "广厦", "长天", "盛元", "嘉合",
            "新岸", "远航", "和光", "一帆", "沧海", "望岳", "凌云", "鼎新", "同辉", "益丰",
            "厚德", "知行", "北岭", "南浦", "东篱", "西畴", "春山", "秋水", "石桥", "白鹭"
    };

    private CompanyFactory() {
    }

    public static String sectorItemId(String sectorId) {
        Sector sector = SECTORS.get(sectorId);
        return sector == null ? "minecraft:paper" : sector.itemId();
    }

    public static String sectorSuffix(String sectorId) {
        Sector sector = SECTORS.get(sectorId);
        return sector == null ? "实业" : sector.suffix();
    }

    /**
     * 生成一家新公司（还没上市、也没建资金池，调用方拿去走上市流程）。
     *
     * @param takenNames   已经用掉的公司名，避免重名
     * @param takenSymbols 已经用掉的股票代码
     * @param sectorId     指定行业（空串表示随机）
     * @param founder      创办人（空串表示跟人无关，就是正常新设公司）
     */
    public static CompanyState create(String stockId, Set<String> takenNames, Set<String> takenSymbols,
                                      String sectorId, String founder, long day) {
        String sector = sectorId == null || !SECTORS.containsKey(sectorId)
                ? Companies.sectorIds().get(RANDOM.nextInt(Companies.sectorIds().size()))
                : sectorId;
        String name = pickName(takenNames, sector, founder);
        String symbol = pickSymbol(takenSymbols);
        Sector data = SECTORS.get(sector);
        double basePrice = Math.round((18.0D + RANDOM.nextDouble() * 34.0D) * data.priceFactor() * 100.0D) / 100.0D;
        long totalShares = 400L + RANDOM.nextInt(800);

        CompanyState state = new CompanyState(stockId);
        state.setListing(name, symbol, sector, data.itemId(), basePrice, totalShares, day,
                founder == null ? "" : founder);
        // 刚成立的公司是小公司：实力值随机一点，但都落在「小」这一档
        state.addStrength(2 + RANDOM.nextInt(14));
        // 图标风格摸奖：在所属行业的风格池里随机抽一套，抽完存档固定
        state.setLogoStyle(LogoStyle.roll(sector, RANDOM));
        return state;
    }

    private static String pickName(Set<String> taken, String sector, String founder) {
        String suffix = sectorSuffix(sector);
        if (founder != null && !founder.isBlank() && !founder.contains(" ")) {
            // 中文名：取姓做字号，比如「赵氏传媒」——一看就知道是谁出来单干的
            String surname = founder.substring(0, 1);
            String candidate = surname + "氏" + suffix;
            if (taken == null || !taken.contains(candidate)) {
                return candidate;
            }
        }
        for (int attempt = 0; attempt < 60; attempt++) {
            String candidate = PREFIXES[RANDOM.nextInt(PREFIXES.length)] + suffix;
            if (taken == null || !taken.contains(candidate)) {
                return candidate;
            }
        }
        // 字号池撞完了（真的不可能）：加个数字兜底，保证还是唯一的
        String base = PREFIXES[RANDOM.nextInt(PREFIXES.length)] + suffix;
        int suffixIndex = 2;
        while (taken != null && taken.contains(base + suffixIndex)) {
            suffixIndex++;
        }
        return base + suffixIndex;
    }

    private static String pickSymbol(Set<String> taken) {
        for (int attempt = 0; attempt < 200; attempt++) {
            StringBuilder builder = new StringBuilder(3);
            for (int i = 0; i < 3; i++) {
                builder.append((char) ('A' + RANDOM.nextInt(26)));
            }
            String candidate = builder.toString();
            if (taken == null || !taken.contains(candidate)) {
                return candidate;
            }
        }
        return "X" + Math.abs(RANDOM.nextInt(99));
    }

    /** 抽一个随机行业（新公司正常上市时用）。 */
    public static String randomSector() {
        List<String> ids = Companies.sectorIds();
        return ids.get(RANDOM.nextInt(ids.size()));
    }
}
