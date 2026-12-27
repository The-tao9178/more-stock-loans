package cn.blockforge.generated.morestockloans.logic;

import cn.blockforge.generated.morestockloans.data.BankDefinition;
import cn.blockforge.generated.morestockloans.data.BankRegistry;
import cn.blockforge.generated.morestockloans.data.DynamicBank;
import cn.blockforge.generated.morestockloans.data.LoanLimits;
import cn.blockforge.generated.morestockloans.data.LoanMode;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * 银行的「名字库 + 规则库」，新银行就是从这里抽出来的。
 *
 * <p>现实里的银行又多又杂：老字号钱庄、城市商业银行、村镇信用社、高息典当行……
 * 这一版把「名字」和「规则」分开存成几套库，开一家新银行时各抽一样再叠一点随机扰动，
 * 所以两家银行不会同名、也不会参数一模一样：
 * <ul>
 *   <li><b>名字库（4 套）</b>：老字号、地名、现代金融、市井小铺。每套取一个字根，
 *       再接一个机构词（银行/钱庄/票号/信用合作社…），生成「福源钱庄」「北岸信用社」这种。</li>
 *   <li><b>规则库</b>：数据包里的银行模板（{@code data/…/loans/banks/*.json}）全都算数，
 *       再加上内置的 6 套风格（高利快还、低息长期、典当、信用社…），随机抽一套，
 *       利率、期限、额度再各抖 ±20% 左右。</li>
 * </ul>
 *
 * <p>名字会不会重复：生成时会拿「当前所有银行 + 已经用过并倒闭的银行」的名字去重，
 * 组合有几百种，实在抽不出新的才会在后面加编号，绝不会出现两家「福源钱庄」。
 */
public final class BankCatalog {
    /** 数据库一：老字号商号。 */
    private static final String[] OLD_NAMES = {
            "福源", "德盛", "聚丰", "恒昌", "同裕", "永和", "汇通", "瑞丰",
            "广济", "天成", "庆丰", "协和", "景泰", "泰昌", "裕民", "长顺"
    };
    /** 数据库二：地名词。 */
    private static final String[] PLACE_NAMES = {
            "青石", "北岸", "南巷", "东湖", "西岭", "望江", "落霞", "长风",
            "白鹿", "青岚", "暮云", "白石", "沙洲", "远山", "寒水", "孤舟"
    };
    /** 数据库三：现代金融味。 */
    private static final String[] MODERN_NAMES = {
            "极光", "银河", "星港", "晨星", "银杉", "青松", "蓝湾", "赤松",
            "浮云", "金穗", "云杉", "曙光", "银湾", "天衡", "磐石", "远帆"
    };
    /** 数据库四：市井小铺。 */
    private static final String[] STREET_NAMES = {
            "老街", "码头", "桥头", "集市", "河湾", "驿站", "胡同", "巷口",
            "村口", "铁匠铺", "面包房", "三岔路"
    };
    /** 机构词：决定这家银行「听起来是干什么的」。 */
    private static final String[] ORGS = {
            "银行", "钱庄", "票号", "信用合作社", "信贷社", "储蓄所", "典当行", "放贷行"
    };

    private BankCatalog() {
    }

    /** 规则库：数据包模板 + 内置风格（数据包里的排前面，房主自己加的银行风格更容易被抽到）。 */
    public static List<BankDefinition> templates() {
        List<BankDefinition> list = new ArrayList<>(BankRegistry.all());
        list.addAll(BUILTIN);
        return list;
    }

    /** 内置的 6 套风格：没有数据包也能开出花样不同的银行。 */
    private static final List<BankDefinition> BUILTIN = List.of(
            template("builtin:fast", 0.03D, 0.05D, 7, 100L, 6_000L, 1, 1, true, LoanMode.BULLET),
            template("builtin:mid", 0.012D, 0.025D, 21, 300L, 25_000L, 2, 2, false, LoanMode.DAILY),
            template("builtin:long", 0.0035D, 0.01D, 90, 200L, 40_000L, 1, 7, false, LoanMode.BULLET),
            template("builtin:guild", 0.006D, 0.015D, 45, 500L, 60_000L, 3, 5, false, LoanMode.DAILY),
            template("builtin:pawn", 0.018D, 0.04D, 14, 100L, 8_000L, 2, 2, true, LoanMode.BULLET),
            template("builtin:coop", 0.009D, 0.02D, 30, 200L, 15_000L, 2, 4, false, LoanMode.DAILY)
    );

    private static BankDefinition template(String id, double rate, double late, int term, long min, long max,
                                           int maxActive, int grace, boolean liquidation, LoanMode mode) {
        return new BankDefinition(id, id, rate, late, term, min, max, maxActive, grace, liquidation, mode);
    }

    /**
     * 抽一家新银行。
     *
     * @param id        世界存档里分配的稳定 id（"b1"、"b2"……）
     * @param today     今天第几个游戏日
     * @param random    随机源（由调用方决定种子，测试时可以固定）
     * @param usedNames 已经用过的名字（含正在营业和已经倒闭的）
     */
    public static DynamicBank create(String id, long today, Random random, Set<String> usedNames) {
        List<BankDefinition> templates = templates();
        BankDefinition base = templates.get(random.nextInt(templates.size()));
        // 每家银行的口味都不一样：在模板基础上抖 ±20% 左右，凑不出两家参数完全相同的
        double rate = LoanLimits.clampBankRate(base.ratePerDay() * (0.78D + random.nextDouble() * 0.44D));
        double late = LoanLimits.clampLateRate(base.lateRatePerDay() * (0.8D + random.nextDouble() * 0.4D));
        int term = LoanLimits.clampTermDays((int) Math.round(base.termDays() * (0.75D + random.nextDouble() * 0.5D)));
        long max = Math.max(base.minAmount(), Math.round(base.maxAmount() * (0.8D + random.nextDouble() * 0.4D)));
        max = Math.min(max, LoanLimits.MAX_PRINCIPAL);
        LoanMode mode = base.mode();
        String name = randomName(random, usedNames);
        BankDefinition rule = new BankDefinition(id, name, rate, late, term, base.minAmount(), max,
                base.maxActive(), base.graceDays(), base.liquidationOnDefault(), mode);
        return new DynamicBank(id, name, base.id(), rule, mode, today);
    }

    /** 从名字池里抽一个没被用过的名字；组合用完了才加编号兜底。 */
    public static String randomName(Random random, Set<String> usedNames) {
        String[][] pools = {OLD_NAMES, PLACE_NAMES, MODERN_NAMES, STREET_NAMES};
        for (int attempt = 0; attempt < 80; attempt++) {
            String[] pool = pools[random.nextInt(pools.length)];
            String candidate = pool[random.nextInt(pool.length)] + ORGS[random.nextInt(ORGS.length)];
            if (!usedNames.contains(candidate)) {
                return candidate;
            }
        }
        // 几百种组合都被占满了（基本不可能）：加一个编号，仍然保证不重名
        String fallback = PLACE_NAMES[random.nextInt(PLACE_NAMES.length)]
                + ORGS[random.nextInt(ORGS.length)];
        int suffix = 2;
        String candidate = fallback;
        while (usedNames.contains(candidate)) {
            candidate = fallback + " " + suffix;
            suffix++;
        }
        return candidate;
    }
}
