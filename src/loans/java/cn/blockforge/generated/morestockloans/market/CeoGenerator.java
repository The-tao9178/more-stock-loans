package cn.blockforge.generated.morestockloans.market;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * CEO / 高管名字生成器。
 *
 * <p>和上传的方案一样：两池字随机组合，生成「姓 + 名」的中文名字，偶尔掺一个英文名，
 * 让董事会看起来更像现实公司。生成的规则有两条：
 * <ol>
 *   <li><b>不重名</b>：传进来的 {@code taken} 里已经有的名字会重新抽，最多试 200 次；</li>
 *   <li><b>不撞现实名人</b>：池子里全是普通字组合，不用任何真实企业家姓名。</li>
 * </ol>
 * 只做纯字符串，不依赖 Minecraft，方便单独核对。
 */
public final class CeoGenerator {
    private static final String[] SURNAMES = {
            "赵", "钱", "孙", "李", "周", "吴", "郑", "王", "冯", "陈", "褚", "卫",
            "蒋", "沈", "韩", "杨", "朱", "秦", "尤", "许", "何", "吕", "施", "张",
            "孔", "曹", "严", "华", "金", "魏", "陶", "姜", "戚", "谢", "邹", "喻"
    };

    private static final String[] GIVEN = {
            "子墨", "思远", "文博", "书航", "知远", "承宇", "予安", "景行", "亦辰", "清和",
            "明轩", "嘉树", "弘毅", "若川", "星野", "望舒", "远舟", "松言", "立诚", "和光",
            "雅宁", "静姝", "清越", "语桐", "婉清", "含章", "映雪", "书瑶", "云舒", "若谷",
            "启明", "致远", "怀瑾", "行知", "时雨", "长风", "少卿", "仲山", "元朗", "青岚"
    };

    /** 少量英文名，让「跨国上市公司」的感觉更真；都是常见名 + 虚构姓氏组合。 */
    private static final String[][] ENGLISH = {
            {"Arthur", "Hale"}, {"Elena", "Vance"}, {"Marcus", "Reed"}, {"Nora", "Bishop"},
            {"Victor", "Kane"}, {"Clara", "Stone"}, {"Edwin", "Frost"}, {"Iris", "Monroe"}
    };

    private static final Random RANDOM = new Random();

    private CeoGenerator() {
    }

    /** 生成一个不在 {@code taken} 里的 CEO 名字。 */
    public static String generate(Set<String> taken) {
        Set<String> used = taken == null ? Set.of() : taken;
        for (int attempt = 0; attempt < 200; attempt++) {
            String candidate = roll();
            if (!candidate.isEmpty() && !used.contains(candidate)) {
                return candidate;
            }
        }
        // 池子用完了（几乎不可能）：加一个序号，保证还是唯一的
        String base = roll();
        int suffix = 2;
        while (used.contains(base + suffix)) {
            suffix++;
        }
        return base + suffix;
    }

    private static String roll() {
        // 大约 20% 抽英文名：中文玩家的董事会里偶尔出现一个外籍高管，挺像真实公告
        if (RANDOM.nextInt(5) == 0) {
            String[] pair = ENGLISH[RANDOM.nextInt(ENGLISH.length)];
            return pair[0] + " " + pair[1];
        }
        String surname = SURNAMES[RANDOM.nextInt(SURNAMES.length)];
        String given = GIVEN[RANDOM.nextInt(GIVEN.length)];
        return surname + given;
    }

    /**
     * 生成 2 个高管名字，用「、」连起来。
     * 不和 CEO 重名，也不和别的公司现有名字重名（由调用方传 taken）。
     */
    public static String generateTeam(Set<String> taken) {
        Set<String> used = new HashSet<>(taken == null ? Set.of() : taken);
        String first = generate(used);
        used.add(first);
        String second = generate(used);
        return first + "、" + second;
    }
}
