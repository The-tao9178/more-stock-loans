package cn.blockforge.generated.morestockloans.data;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 貸款系統的世界存檔（跟着交易所存档一样放在世界存档里，服务器重启不丢）。
 *
 * <p>这里存的全是「合同和进度」，一条现金都没有：
 * 钱在主模组那本账上，这里删了也不会凭空多钱、少了也不会把钱弄丢。
 *
 * <p>并发方面：NeoForge 的服务器 tick 是单线程的，所有结算都发生在主线程上，
 * 而「上次结算到第几天」这两个字段（{@link #lastSettledDay} 和每份合同的 lastSettledDay）
 * 保证读档/重进/多人同时在线时，同一天不会被算两次。
 */
public final class LoanData extends SavedData {
    public static final String NAME = "more_stock_loans";
    public static final SavedData.Factory<LoanData> FACTORY = new SavedData.Factory<>(LoanData::new, LoanData::load);

    private final List<LoanContract> contracts = new ArrayList<>();
    private final List<PlayerOffer> offers = new ArrayList<>();
    /** 放贷方离线时该收的还款，等上线补发（这是「应收」，不是负债）。 */
    private final Map<UUID, Long> lenderPayouts = new HashMap<>();
    /** 违约后禁止再贷的截止日：玩家 UUID -> 第几天之后才能再借。 */
    private final Map<UUID, Long> banUntil = new HashMap<>();
    /**
     * 房主/管理员改过的银行规则：银行 id -> 覆盖值。
     * 没在这里的银行就用数据包 json 里的默认值（见 {@link BankRegistry}）。
     */
    private final Map<String, BankOverride> bankOverrides = new HashMap<>();
    /**
     * 这一局现在有哪些银行（含已经倒闭的，用于「名字不重复」和「老合同能查到名字」）。
     * 从数据包的银行模板随机生成，见 {@link cn.blockforge.generated.morestockloans.logic.BankMarket}。
     */
    private final List<DynamicBank> banks = new ArrayList<>();
    /** 下一个新银行的编号（"b1"、"b2"……）。 */
    private long nextBankSeq = 1L;
    /** 最近一次「银行开业/倒闭」是哪一天：新银行不会当天开、隔天就倒。 */
    private long lastBankEventDay = Long.MIN_VALUE;
    /**
     * 房主/管理员设的「同时营业的银行上限」（1~10，默认 8）。
     * 只限制「自动开新行」；调低不会强制关掉已经开着的银行。
     */
    private int bankLimit = LoanLimits.DEFAULT_BANK_LIMIT;
    /**
     * 房主/管理员设的强平线（维持保证金比例，5%~50%，默认 10%）。
     * 权益跌破「持仓变现价值 × 这个比例」就会被强制平仓，见 {@code logic.LiquidationLine}。
     */
    private double liquidationRatio = LoanLimits.DEFAULT_LIQUIDATION_RATIO;
    /**
     * 强制平仓后「卖光股票还不够还」的那部分欠款归谁：
     * 玩家 -> 银行 id -> 金额。这只是「归属记录」，真正的负债仍然是余额上的负数，
     * 账本还是主模组那一个（这一条和整个模组的规矩一致）。
     */
    private final Map<UUID, Map<String, Long>> arrears = new HashMap<>();
    /** 每个玩家的信用记录（只记「靠不靠谱」，不记钱）。 */
    private final Map<UUID, CreditRecord> credits = new HashMap<>();
    /** 全局结算到第几天了，纯粹用来跳过「同一游戏日内」的重复 tick。 */
    private long lastSettledDay = -1L;
    /**
     * 「挂单列表改过几次」的计数，只活在内存里（不存盘、不参与结算）。
     *
     * <p>用途只有一个：服务器 tick 里拿它跟「上次推给别人的版本」比一下，
     * 变了才给开着贷款界面的人推新快照——既不用轮询，也不用在每处改挂单的代码里
     * 各写一遍「记得通知别人」。所有增删都在下面几个方法里，所以不会漏。
     */
    private long offerVersion;

    public LoanData() {
    }

    public static LoanData load(CompoundTag tag, HolderLookup.Provider registries) {
        LoanData data = new LoanData();
        data.lastSettledDay = tag.contains("day") ? tag.getLong("day") : -1L;
        ListTag contractList = tag.getList("contracts", Tag.TAG_COMPOUND);
        for (int i = 0; i < contractList.size(); i++) {
            LoanContract contract = LoanContract.load(contractList.getCompound(i));
            if (contract != null) {
                data.contracts.add(contract);
            }
        }
        ListTag offerList = tag.getList("offers", Tag.TAG_COMPOUND);
        for (int i = 0; i < offerList.size(); i++) {
            PlayerOffer offer = PlayerOffer.load(offerList.getCompound(i));
            if (offer != null) {
                data.offers.add(offer);
            }
        }
        readLongMap(tag.getCompound("payouts"), data.lenderPayouts, 1L);
        readLongMap(tag.getCompound("ban"), data.banUntil, -1L);
        CompoundTag rules = tag.getCompound("bankRules");
        for (String key : rules.getAllKeys()) {
            if (rules.get(key) instanceof CompoundTag rule) {
                data.bankOverrides.put(key, BankOverride.load(rule));
            }
        }
        data.nextBankSeq = Math.max(1L, tag.getLong("bankSeq"));
        if (tag.contains("bankEventDay")) {
            data.lastBankEventDay = tag.getLong("bankEventDay");
        }
        if (tag.contains("bankLimit")) {
            // 老存档没有这一项：用默认的 8 家，不用改存档
            data.bankLimit = LoanLimits.clampBankLimit(tag.getInt("bankLimit"));
        }
        if (tag.contains("liqRatio")) {
            // 老存档没有这一项：用默认的 10%（和主模组原来的线一样）
            data.liquidationRatio = LoanLimits.clampLiquidationRatio(tag.getDouble("liqRatio"));
        }
        ListTag bankList = tag.getList("banks", Tag.TAG_COMPOUND);
        for (int i = 0; i < bankList.size(); i++) {
            DynamicBank bank = DynamicBank.load(bankList.getCompound(i));
            if (bank != null) {
                data.banks.add(bank);
            }
        }
        CompoundTag arrearsTag = tag.getCompound("arrears");
        for (String key : arrearsTag.getAllKeys()) {
            CompoundTag perPlayer = arrearsTag.getCompound(key);
            Map<String, Long> owed = new HashMap<>();
            for (String bankId : perPlayer.getAllKeys()) {
                long amount = perPlayer.getLong(bankId);
                if (amount > 0L) {
                    owed.put(bankId, amount);
                }
            }
            if (owed.isEmpty()) {
                continue;
            }
            try {
                data.arrears.put(UUID.fromString(key), owed);
            } catch (IllegalArgumentException ignored) {
                // 坏 key 直接跳过
            }
        }
        CompoundTag creditTag = tag.getCompound("credit");
        for (String key : creditTag.getAllKeys()) {
            if (!(creditTag.get(key) instanceof CompoundTag record)) {
                continue;
            }
            try {
                data.credits.put(UUID.fromString(key), CreditRecord.load(record));
            } catch (IllegalArgumentException ignored) {
                // 坏 key 直接跳过
            }
        }
        return data;
    }

    private static void readLongMap(CompoundTag tag, Map<UUID, Long> target, long minimum) {
        for (String key : tag.getAllKeys()) {
            long value = tag.getLong(key);
            if (value < minimum) {
                continue;
            }
            try {
                target.put(UUID.fromString(key), value);
            } catch (IllegalArgumentException ignored) {
                // 坏 key 直接跳过
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("day", this.lastSettledDay);
        ListTag contractList = new ListTag();
        for (LoanContract contract : this.contracts) {
            contractList.add(contract.save());
        }
        tag.put("contracts", contractList);
        ListTag offerList = new ListTag();
        for (PlayerOffer offer : this.offers) {
            offerList.add(offer.save());
        }
        tag.put("offers", offerList);
        CompoundTag payouts = new CompoundTag();
        for (Map.Entry<UUID, Long> entry : this.lenderPayouts.entrySet()) {
            if (entry.getValue() > 0L) {
                payouts.putLong(entry.getKey().toString(), entry.getValue());
            }
        }
        tag.put("payouts", payouts);
        CompoundTag ban = new CompoundTag();
        for (Map.Entry<UUID, Long> entry : this.banUntil.entrySet()) {
            ban.putLong(entry.getKey().toString(), entry.getValue());
        }
        tag.put("ban", ban);
        CompoundTag rules = new CompoundTag();
        for (Map.Entry<String, BankOverride> entry : this.bankOverrides.entrySet()) {
            rules.put(entry.getKey(), entry.getValue().save());
        }
        tag.put("bankRules", rules);
        tag.putLong("bankSeq", this.nextBankSeq);
        tag.putLong("bankEventDay", this.lastBankEventDay);
        tag.putInt("bankLimit", this.bankLimit);
        tag.putDouble("liqRatio", this.liquidationRatio);
        ListTag bankList = new ListTag();
        for (DynamicBank bank : this.banks) {
            bankList.add(bank.save());
        }
        tag.put("banks", bankList);
        CompoundTag arrearsTag = new CompoundTag();
        for (Map.Entry<UUID, Map<String, Long>> entry : this.arrears.entrySet()) {
            CompoundTag perPlayer = new CompoundTag();
            for (Map.Entry<String, Long> owed : entry.getValue().entrySet()) {
                if (owed.getValue() > 0L) {
                    perPlayer.putLong(owed.getKey(), owed.getValue());
                }
            }
            if (!perPlayer.isEmpty()) {
                arrearsTag.put(entry.getKey().toString(), perPlayer);
            }
        }
        tag.put("arrears", arrearsTag);
        CompoundTag creditTag = new CompoundTag();
        for (Map.Entry<UUID, CreditRecord> entry : this.credits.entrySet()) {
            creditTag.put(entry.getKey().toString(), entry.getValue().save());
        }
        tag.put("credit", creditTag);
        return tag;
    }

    public long lastSettledDay() {
        return this.lastSettledDay;
    }

    public void setLastSettledDay(long day) {
        if (this.lastSettledDay != day) {
            this.lastSettledDay = day;
            this.setDirty();
        }
    }

    public List<LoanContract> contracts() {
        return this.contracts;
    }

    /** 某个玩家作为借款方的所有合同（含已结清，界面上按状态区分）。 */
    public List<LoanContract> contractsOf(UUID borrower) {
        List<LoanContract> list = new ArrayList<>();
        for (LoanContract contract : this.contracts) {
            if (contract.borrowerId().equals(borrower)) {
                list.add(contract);
            }
        }
        return list;
    }

    /** 还没结清的所有合同（管理员改还款时间、界面统计用）。 */
    public List<LoanContract> activeContracts() {
        List<LoanContract> list = new ArrayList<>();
        for (LoanContract contract : this.contracts) {
            if (!contract.settled()) {
                list.add(contract);
            }
        }
        return list;
    }

    /** 某个玩家作为放贷方的所有合同（收账列表用；银行贷的 lenderId 是 null，不会出现在这里）。 */
    public List<LoanContract> contractsToLender(UUID lender) {
        List<LoanContract> list = new ArrayList<>();
        if (lender == null) {
            return list;
        }
        for (LoanContract contract : this.contracts) {
            if (lender.equals(contract.lenderId())) {
                list.add(contract);
            }
        }
        return list;
    }

    /** 还没结清、也还没违约的合同（用来算能不能再借）。 */
    public int activeCount(UUID borrower, String bankId) {
        int count = 0;
        for (LoanContract contract : this.contracts) {
            if (!contract.borrowerId().equals(borrower) || contract.settled()) {
                continue;
            }
            if (bankId == null || bankId.equals(contract.bankId())) {
                count++;
            }
        }
        return count;
    }

    /** 这个人现在总共还欠多少（所有未结清合同的本金 + 利息）。 */
    public long debtOf(UUID borrower) {
        long total = 0L;
        for (LoanContract contract : this.contracts) {
            if (contract.borrowerId().equals(borrower) && !contract.settled()) {
                total = Math.min(Long.MAX_VALUE, total + contract.remaining());
            }
        }
        return total;
    }

    public boolean hasDefaulted(UUID borrower) {
        for (LoanContract contract : this.contracts) {
            if (contract.borrowerId().equals(borrower) && contract.status() == LoanStatus.DEFAULTED) {
                return true;
            }
        }
        return false;
    }

    public void addContract(LoanContract contract) {
        this.contracts.add(contract);
        this.setDirty();
    }

    public LoanContract contract(UUID id) {
        if (id == null) {
            return null;
        }
        for (LoanContract contract : this.contracts) {
            if (contract.id().equals(id)) {
                return contract;
            }
        }
        return null;
    }

    // ---- 玩家报价 ----

    public List<PlayerOffer> offers() {
        return this.offers;
    }

    /** 这个人自己挂出去的单子（放贷单 + 借款需求，不含过期）。 */
    public List<PlayerOffer> offersOwnedBy(UUID owner) {
        List<PlayerOffer> list = new ArrayList<>();
        if (owner == null) {
            return list;
        }
        for (PlayerOffer offer : this.offers) {
            if (owner.equals(offer.ownerId())) {
                list.add(offer);
            }
        }
        return list;
    }

    /** 这个人能看到的挂单：所有公开单 + 自己挂的 + 点名发给自己的。 */
    public List<PlayerOffer> offersFor(UUID viewer) {
        List<PlayerOffer> list = new ArrayList<>();
        for (PlayerOffer offer : this.offers) {
            if (offer.visibleTo(viewer)) {
                list.add(offer);
            }
        }
        return list;
    }

    /** 全服公开挂单有多少条（用来限制刷屏）。 */
    public int publicOfferCount() {
        int count = 0;
        for (PlayerOffer offer : this.offers) {
            if (!offer.targeted()) {
                count++;
            }
        }
        return count;
    }

    public PlayerOffer offer(UUID id) {
        if (id == null) {
            return null;
        }
        for (PlayerOffer offer : this.offers) {
            if (offer.id().equals(id)) {
                return offer;
            }
        }
        return null;
    }

    /** 挂单列表改过几次（每次增删都会 +1，见字段注释）。 */
    public long offerVersion() {
        return this.offerVersion;
    }

    public void addOffer(PlayerOffer offer) {
        this.offers.add(offer);
        this.offerVersion++;
        this.setDirty();
    }

    public boolean removeOffer(UUID id) {
        boolean removed = this.offers.removeIf(offer -> offer.id().equals(id));
        if (removed) {
            this.offerVersion++;
            this.setDirty();
        }
        return removed;
    }

    /** 清掉过期报价，返回清掉几条。 */
    public int pruneExpiredOffers(long today) {
        int before = this.offers.size();
        this.offers.removeIf(offer -> offer.expired(today));
        int removed = before - this.offers.size();
        if (removed > 0) {
            this.offerVersion++;
            this.setDirty();
        }
        return removed;
    }

    /**
     * 清掉很早就结清的合同记录，免得存档里的合同列表无限长（每份合同每天都要被遍历一次）。
     * 只删「结清超过 90 个游戏日」的，最近三个月的还款记录还留着，玩家翻得到。
     */
    public int pruneSettled(long today, long keepDays) {
        int before = this.contracts.size();
        this.contracts.removeIf(contract -> contract.settled()
                && today - contract.dueDay() > keepDays
                && contract.borrowerId() != null);
        int removed = before - this.contracts.size();
        if (removed > 0) {
            this.setDirty();
        }
        return removed;
    }

    /** 把早就过期的「禁贷」记录删掉，别让这张表一直长。 */
    public int pruneBans(long today) {
        int before = this.banUntil.size();
        this.banUntil.entrySet().removeIf(entry -> entry.getValue() < today - 1L);
        int removed = before - this.banUntil.size();
        if (removed > 0) {
            this.setDirty();
        }
        return removed;
    }

    // ---- 放贷方的应收 / 违约禁贷 ----

    public long lenderPayout(UUID lender) {
        return this.lenderPayouts.getOrDefault(lender, 0L);
    }

    public void addLenderPayout(UUID lender, long amount) {
        if (amount <= 0L) {
            return;
        }
        this.lenderPayouts.merge(lender, amount, Long::sum);
        this.setDirty();
    }

    public long takeLenderPayout(UUID lender) {
        Long amount = this.lenderPayouts.remove(lender);
        if (amount == null || amount <= 0L) {
            return 0L;
        }
        this.setDirty();
        return amount;
    }

    public long banUntil(UUID player) {
        return this.banUntil.getOrDefault(player, -1L);
    }

    // ---- 房主/管理员改过的银行规则 ----

    /** 这家银行被改过的规则；没改过返回 null（表示用 json 默认值）。 */
    public BankOverride bankOverride(String bankId) {
        return bankId == null ? null : this.bankOverrides.get(bankId);
    }

    public void setBankOverride(String bankId, BankOverride override) {
        if (bankId == null || override == null) {
            return;
        }
        this.bankOverrides.put(bankId, override);
        this.setDirty();
    }

    /** 恢复成数据包里的默认规则，返回原来有没有改过。 */
    public boolean clearBankOverride(String bankId) {
        if (bankId == null || this.bankOverrides.remove(bankId) == null) {
            return false;
        }
        this.setDirty();
        return true;
    }

    public void ban(UUID player, long untilDay) {
        long current = banUntil(player);
        if (untilDay > current) {
            this.banUntil.put(player, untilDay);
            this.setDirty();
        }
    }

    public void clearBan(UUID player) {
        if (this.banUntil.remove(player) != null) {
            this.setDirty();
        }
    }

    // ---- 银行：开业、倒闭、名字 ----

    /** 这一局的所有银行（含已经倒闭的）。 */
    public List<DynamicBank> banks() {
        return this.banks;
    }

    /** 还在营业的银行（按开业顺序）。 */
    public List<DynamicBank> openBanks() {
        List<DynamicBank> list = new ArrayList<>();
        for (DynamicBank bank : this.banks) {
            if (bank.open()) {
                list.add(bank);
            }
        }
        return list;
    }

    public DynamicBank bank(String bankId) {
        if (bankId == null) {
            return null;
        }
        for (DynamicBank bank : this.banks) {
            if (bank.id().equals(bankId)) {
                return bank;
            }
        }
        return null;
    }

    public void addBank(DynamicBank bank) {
        if (bank == null || bank(bank.id()) != null) {
            return;
        }
        this.banks.add(bank);
        this.setDirty();
    }

    /** 下一个新银行的 id（"b1"、"b2"……），调用后记得存档。 */
    public String allocateBankId() {
        long seq = this.nextBankSeq;
        this.nextBankSeq = seq + 1L;
        this.setDirty();
        return "b" + seq;
    }

    public long lastBankEventDay() {
        return this.lastBankEventDay;
    }

    /** 现在这个世界的银行家数上限（1~10）。 */
    public int bankLimit() {
        return this.bankLimit;
    }

    /** 现在这个世界的强平线比例（0.05~0.5，默认 0.1）。 */
    public double liquidationRatio() {
        return this.liquidationRatio;
    }

    /** 设强平线比例，返回真正生效的值（超出 5%~50% 的会被夹回去）。 */
    public double setLiquidationRatio(double ratio) {
        double applied = LoanLimits.clampLiquidationRatio(ratio);
        if (Math.abs(this.liquidationRatio - applied) > 1.0E-9D) {
            this.liquidationRatio = applied;
            this.setDirty();
        }
        return applied;
    }

    /** 设上限，返回真正生效的值（超出范围的会被夹回去）。 */
    public int setBankLimit(int limit) {
        int applied = LoanLimits.clampBankLimit(limit);
        if (this.bankLimit != applied) {
            this.bankLimit = applied;
            this.setDirty();
        }
        return applied;
    }

    public void setLastBankEventDay(long day) {
        if (this.lastBankEventDay != day) {
            this.lastBankEventDay = day;
            this.setDirty();
        }
    }

    /** 所有用过的银行名字（在营 + 倒闭），新银行取名字时用来避免重名。 */
    public java.util.Set<String> usedBankNames() {
        java.util.Set<String> names = new java.util.HashSet<>();
        for (DynamicBank bank : this.banks) {
            names.add(bank.name());
        }
        return names;
    }

    /** 把倒闭很久的银行记录清掉，别让存档一直长（名字历史也跟着清，重名概率极小）。 */
    public int pruneClosedBanks(long today, long keepDays, int maxRecords) {
        int before = this.banks.size();
        this.banks.removeIf(bank -> !bank.open() && today - bank.closedDay() > keepDays);
        while (this.banks.size() > maxRecords) {
            int oldest = -1;
            long oldestDay = Long.MAX_VALUE;
            for (int i = 0; i < this.banks.size(); i++) {
                DynamicBank bank = this.banks.get(i);
                if (!bank.open() && bank.closedDay() < oldestDay) {
                    oldestDay = bank.closedDay();
                    oldest = i;
                }
            }
            if (oldest < 0) {
                break;
            }
            this.banks.remove(oldest);
        }
        int removed = before - this.banks.size();
        if (removed > 0) {
            this.setDirty();
        }
        return removed;
    }

    // ---- 信用分 ----

    /** 这个人的信用记录；第一次用到时按「新玩家 700 分」建一份。 */
    public CreditRecord credit(UUID player) {
        if (player == null) {
            // 不该发生；真发生了给一份临时记录，别让调用方 NPE
            return new CreditRecord();
        }
        CreditRecord record = this.credits.get(player);
        if (record == null) {
            record = new CreditRecord();
            this.credits.put(player, record);
            this.setDirty();
        }
        return record;
    }

    /** 只读分数：没有记录就是新玩家的 700 分（不创建记录，不会因为看一眼就写盘）。 */
    public int creditScore(UUID player) {
        CreditRecord record = player == null ? null : this.credits.get(player);
        return record == null ? CreditRecord.BASE_SCORE : record.score();
    }

    /** 读信用记录本身（可能没建过，返回 null）。命令行的信用报告用它。 */
    public CreditRecord creditOrNull(UUID player) {
        return player == null ? null : this.credits.get(player);
    }

    /** 每天让所有信用记录走一格（坏信用慢慢修复、好信用慢慢衰减）。 */
    public void tickCredits(long today) {
        boolean changed = false;
        for (CreditRecord record : this.credits.values()) {
            if (record.daily(today)) {
                changed = true;
            }
        }
        if (changed) {
            this.setDirty();
        }
    }

    // ---- 强制平仓后的欠款归属（欠哪家银行） ----

    /** 这个人在各家银行名下的「平仓后仍欠」记录；没有就是空表。 */
    public Map<String, Long> arrearsOf(UUID player) {
        Map<String, Long> owed = this.arrears.get(player);
        return owed == null ? Map.of() : java.util.Collections.unmodifiableMap(owed);
    }

    public long totalArrears(UUID player) {
        long total = 0L;
        for (long amount : arrearsOf(player).values()) {
            total = Math.min(Long.MAX_VALUE, total + amount);
        }
        return total;
    }

    public void addArrears(UUID player, String bankId, long amount) {
        if (player == null || bankId == null || amount <= 0L) {
            return;
        }
        Map<String, Long> owed = this.arrears.computeIfAbsent(player, key -> new HashMap<>());
        owed.merge(bankId, amount, (a, b) -> Math.min(Long.MAX_VALUE, a + b));
        this.setDirty();
    }

    /** 余额回正以后，把「欠哪家银行」的记录清掉（真正的钱在主模组那本账上，这里只是归属）。 */
    public void clearArrears(UUID player) {
        if (this.arrears.remove(player) != null) {
            this.setDirty();
        }
    }

    /**
     * 让归属记录和余额保持一致：余额不再是负数（赚回来填平了）就清空记录；
     * 仍然欠着但记录比实际欠款多，就按比例缩小到实际欠款。
     */
    public void reconcileArrears(UUID player, long cash) {
        Map<String, Long> owed = this.arrears.get(player);
        if (owed == null || owed.isEmpty()) {
            return;
        }
        if (cash >= 0L) {
            clearArrears(player);
            return;
        }
        long limit = -cash;
        long total = totalArrears(player);
        if (total <= limit) {
            return;
        }
        // 按比例缩：欠 100 里记了 120，就都打八三折
        Map<String, Long> scaled = new HashMap<>();
        long allocated = 0L;
        for (Map.Entry<String, Long> entry : owed.entrySet()) {
            long amount = (long) Math.floor((double) entry.getValue() * (double) limit / (double) total);
            if (amount > 0L) {
                scaled.put(entry.getKey(), amount);
                allocated += amount;
            }
        }
        if (scaled.isEmpty()) {
            clearArrears(player);
            return;
        }
        this.arrears.put(player, scaled);
        this.setDirty();
    }
}
