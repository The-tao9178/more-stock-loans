package cn.blockforge.generated.morestockloans.logic;

import cn.blockforge.generated.morestockloans.data.BankDefinition;
import cn.blockforge.generated.morestockloans.data.BankRegistry;
import cn.blockforge.generated.morestockloans.data.DynamicBank;
import cn.blockforge.generated.morestockloans.data.LoanContract;
import cn.blockforge.generated.morestockloans.data.LoanData;
import cn.blockforge.generated.morestockloans.data.LoanLimits;
import cn.blockforge.generated.sharedstockexchange.market.MarketFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * 银行市场：开局该有哪几家、每天哪家可能倒闭、倒闭以后什么时候开新的。
 *
 * <p>现实里银行不是永远在的：经营不善会挤兑、会倒闭，过一阵又有新的银行开张。
 * 这里给「更多炒股」补上这条生命周期：
 * <ul>
 *   <li><b>开局</b>：数据包里的经典银行（乡村互助社、城市商业银行、快闪钱庄）全部在场，
 *       再随机开 2 家，一共 5 家；</li>
 *   <li><b>上限</b>：最多 {@code 存档里设的银行上限} 家同时营业（默认 8、房主能调到 10），
 *       太少就补，不会出现满屏银行；</li>
 *   <li><b>倒闭</b>：每家每天约 {@link #CLOSE_CHANCE} 的概率关门，但至少留 {@link #MIN_BANKS} 家，
 *       免得玩家借不到钱；倒闭会全服广播，欠它钱的人会收到「贷款照常要还」的提醒。
 *       <b>房主亲手开的银行不参与随机倒闭、也不参与随机调利率</b>，那几个数字是他自己填的，
 *       只有房主自己点名才能关停；</li>
 *   <li><b>新生</b>：倒闭/关掉以后隔一天起，每天有机会开一家新银行，名字和规则从
 *       {@link BankCatalog} 的几个库里抽，不与现有或倒闭过的银行重名。</li>
 * </ul>
 *
 * <p>倒闭的银行只是「不再放新的贷款」，已经签出去的合同照常计息、扣款、强平——
 * 现实里银行破产，你的房贷也还是要还的。
 */
public final class BankMarket {
    /** 至少保留几家在营业（别的都倒了也留这几家，不然玩家没地方借钱）。 */
    public static final int MIN_BANKS = 3;
    /** 开局一共几家（数据包里的经典银行 + 随机的）。 */
    public static final int START_BANKS = 5;
    /** 每家银行每天倒闭的概率（8 家全在的话，大约 4.8%/天）。 */
    private static final double CLOSE_CHANCE = 0.006D;
    /** 每天开一家新银行的概率（还有名额的时候）。 */
    private static final double OPEN_CHANCE = 0.22D;
    /** 每天有一家银行调整利率（促销降息 / 缺钱加息）的概率。 */
    private static final double RATE_EVENT_CHANCE = 0.12D;
    /** 倒闭/开业之后至少隔几天才会再有动作。 */
    private static final long EVENT_COOLDOWN_DAYS = 1L;
    /** 倒闭的银行记录保留多少天（只用来避免重名和查旧合同，太老就清掉）。 */
    private static final long CLOSED_KEEP_DAYS = 60L;
    /** 银行记录（在营 + 倒闭）最多存几条，防止存档无限长。 */
    private static final int MAX_BANK_RECORDS = 40;

    private BankMarket() {
    }

    /**
     * 这个存档「最少保留几家银行」。
     *
     * <p>正常是 {@link #MIN_BANKS} 家；房主把上限调到比 3 还低（1 家或 2 家）时，保底家数也跟着降，
     * 否则两条规则会互相打架（一边说有上限 1 家、一边强制补到 3 家）。
     */
    public static int floor(LoanData data) {
        return Math.max(1, Math.min(MIN_BANKS, data.bankLimit()));
    }

    /** 还没初始化过就初始化：经典银行就位，再随机补到开局家数。 */
    public static void ensure(MinecraftServer server, LoanData data, long today) {
        if (!data.banks().isEmpty()) {
            return;
        }
        // 数据包里的经典银行：id 沿用模板 id，老存档里的合同（bankId = "village" 之类）还能对上
        for (BankDefinition design : BankRegistry.all()) {
            data.addBank(new DynamicBank(design.id(), design.nameKey(), design.id(), design,
                    design.mode(), today));
        }
        Random random = new Random(today * 1_000_003L + 17L);
        int start = Math.min(START_BANKS, data.bankLimit());
        int guard = 0;
        while (data.openBanks().size() < start && guard++ < start * 2) {
            DynamicBank bank = BankCatalog.create(data.allocateBankId(), today, random, data.usedBankNames());
            data.addBank(bank);
        }
        data.setDirty();
    }

    /** 每天结算时调用一次：倒闭、开新银行、清理老记录。 */
    public static void daily(MinecraftServer server, LoanData data, long today) {
        ensure(server, data, today);
        int limit = data.bankLimit();
        Random random = new Random(today * 7_919L + data.banks().size() * 31L + 3L);
        // 1) 倒闭：至少留 floor 家；房主亲手开的银行不碰
        int openCount = data.openBanks().size();
        int minOpen = floor(data);
        for (DynamicBank bank : new ArrayList<>(data.openBanks())) {
            if (openCount <= minOpen) {
                break;
            }
            if (bank.manual() || random.nextDouble() >= CLOSE_CHANCE) {
                continue;
            }
            closeNow(server, data, bank, today);
            openCount--;
        }
        // 2) 新银行：名额没满、隔了一天、并且掷骰子中了（或者低于最低家数就强制补）
        boolean room = openCount < limit;
        boolean cooled = data.lastBankEventDay() == Long.MIN_VALUE
                || today - data.lastBankEventDay() >= EVENT_COOLDOWN_DAYS;
        boolean forced = openCount < minOpen;
        if (room && (forced || (cooled && random.nextDouble() < OPEN_CHANCE))) {
            DynamicBank bank = BankCatalog.create(data.allocateBankId(), today, random, data.usedBankNames());
            data.addBank(bank);
            openCount++;
            data.setLastBankEventDay(today);
            broadcast(server, "message.more_stock_loans.chat.bank_opened", ChatFormatting.GREEN,
                    LoanNames.of(bank.name()));
        }
        // 3) 利率事件：某家银行缺钱加息，或者搞促销降息（真实银行也会这么干）。
        //    房主亲手开的银行不参与：那几个数字是他自己填的，不该第二天自己变
        if (openCount > 0 && random.nextDouble() < RATE_EVENT_CHANCE) {
            List<DynamicBank> auto = new ArrayList<>();
            for (DynamicBank candidate : data.openBanks()) {
                if (!candidate.manual()) {
                    auto.add(candidate);
                }
            }
            if (!auto.isEmpty()) {
                DynamicBank bank = auto.get(random.nextInt(auto.size()));
                double before = bank.definition().ratePerDay();
                boolean up = random.nextBoolean();
                double after = LoanLimits.clampBankRate(before * (up ? 1.15D : 0.85D));
                if (Math.abs(after - before) > 1.0E-9D) {
                    bank.adjustRate(after);
                    data.setDirty();
                    broadcast(server, up
                                    ? "message.more_stock_loans.chat.bank_rate_up"
                                    : "message.more_stock_loans.chat.bank_rate_down",
                            up ? ChatFormatting.RED : ChatFormatting.GREEN,
                            LoanNames.of(bank.name()), MarketFormat.percent(after));
                }
            }
        }
        // 4) 清理：倒闭太久的记录
        data.pruneClosedBanks(today, CLOSED_KEEP_DAYS, MAX_BANK_RECORDS);
    }

    /** 新银行开张的全服广播（自动开行和房主手动开行走同一条提示）。 */
    public static void broadcastOpened(MinecraftServer server, DynamicBank bank) {
        if (bank == null) {
            return;
        }
        broadcast(server, "message.more_stock_loans.chat.bank_opened", ChatFormatting.GREEN,
                LoanNames.of(bank.name()));
    }

    /**
     * 让一家银行当场倒闭：记账 + 全服广播 + 提醒欠它钱的人。
     *
     * <p>「每天随机倒闭」和「房主/管理员点名关停」走的是同一段逻辑，
     * 免得两边提示不一样、或者有一边忘了提醒借款人。
     */
    public static void closeNow(MinecraftServer server, LoanData data, DynamicBank bank, long today) {
        if (bank == null || !bank.open()) {
            return;
        }
        bank.close(today);
        data.setLastBankEventDay(today);
        data.setDirty();
        broadcast(server, "message.more_stock_loans.chat.bank_closed", ChatFormatting.DARK_RED,
                LoanNames.of(bank.name()));
        warnBorrowers(server, data, bank);
    }

    /** 银行倒闭时，欠它钱的人会被提醒一句：合同还在，别以为不用还了。 */
    private static void warnBorrowers(MinecraftServer server, LoanData data, DynamicBank bank) {
        for (LoanContract contract : data.contracts()) {
            if (contract.settled() || !bank.id().equals(contract.bankId())) {
                continue;
            }
            ServerPlayer player = server.getPlayerList().getPlayer(contract.borrowerId());
            if (player != null) {
                player.displayClientMessage(Component.translatable(
                                "message.more_stock_loans.chat.bank_closed_borrower",
                                LoanNames.of(bank.name()),
                                MarketFormat.emc((double) contract.remaining()))
                        .withStyle(ChatFormatting.RED), false);
            }
        }
    }

    private static void broadcast(MinecraftServer server, String key, ChatFormatting style, Object... args) {
        Component message = Component.translatable(key, args).withStyle(style);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.displayClientMessage(message, false);
        }
    }
}
