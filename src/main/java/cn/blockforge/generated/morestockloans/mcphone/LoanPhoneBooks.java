package cn.blockforge.generated.morestockloans.mcphone;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.morestockloans.client.LoanGuideBook;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 把「借钱教程书」放进 MCphone 的「阅读 / 书城」里，跟手机上的贷款 App 配套。
 *
 * <p>为什么写文件、而不是去注册一个书源：MCphone 的书源名单是它自己写死的，
 * 没有对外的注册口；但它自带一个「本地书」书源，会扫游戏目录下的 {@code mcphone/books/}，
 * 里面的 .txt 就是我们书架上的书。所以我们往那个目录写一份教程，
 * 玩家在书城里就能点开看——翻页、目录、进度、收藏用的都是 MCphone 自己的阅读器。
 *
 * <p>这样做的好处跟主模组的交易所手册一样：<b>不碰 MCphone 的任何内部类，也不 Mixin 它</b>，
 * 它升级改名最多让书城看不到这本书，绝不会因此进不了游戏；
 * 玩家还能自己删掉、复制，或者带到别的整合包里。
 *
 * <p>为什么不在手机主屏再放一个「借钱教程」App：书城本来就是这个模组里的书架，
 * 多一个同名 App 反而让玩家分不清该点哪个（还多占一格主屏）。所以只保留书城这一条路，
 * 把「书一定进得去、一定是最新的」这件事做扎实：
 * <ol>
 *   <li><b>正文只有一个来源</b>：{@link LoanGuideBook#plainText()} 是从语言文件现场拼的，
 *       书城里的 txt 只是它的「导出快照」，模组更新了教程，下次进世界就会重写；</li>
 *   <li><b>每次进世界都比一次内容</b>：内容没变就一个字节都不写，变了才覆盖——
 *       所以不会出现「手机里还是旧版本」；</li>
 *   <li><b>换界面语言会重写</b>：书名和章节号都跟着语言走，换语言后会自动重写一份，
 *       同时把别的语言那份删掉，书架上不会挂着两本、其中一本是旧语言的；</li>
 *   <li><b>书名不跟别人撞</b>：文件名取的是自己的语言键，和主模组的「交易所手册」是两个名字，
 *       两本书在书架上并排出现，不会互相覆盖。</li>
 * </ol>
 *
 * <p>写盘只在内容真的变了的时候发生，平时进游戏一次磁盘写入都没有；而且等到进世界 5 秒后才写，
 * 避开刚进世界最卡的那一下。整个导出过程包在 try/catch 里：目录不可写也不会影响游戏。
 */
@Mod.EventBusSubscriber(modid = MoreStockLoans.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class LoanPhoneBooks {
    /** MCphone 的 modid，同时也是它书城目录的第一层。 */
    private static final String MCPHONE_MODID = "mcphone";
    /** 书城把本地书放在 {@code <游戏目录>/mcphone/books/} 下。 */
    private static final String BOOKS_DIR = "books";
    /** 进世界后等这么多 tick 再写，错开「刚进世界」那段最忙的时候（单位：客户端 tick）。 */
    private static final int EXPORT_DELAY_TICKS = 100;
    /** 多久检查一次界面语言有没有被玩家换掉（200 tick = 10 秒，只是读一个字符串）。 */
    private static final int LANGUAGE_CHECK_TICKS = 200;
    /** 发现换了语言后，再等这么多 tick 才写：连着切几次语言时不会一直写盘。 */
    private static final int LANGUAGE_SWITCH_DELAY_TICKS = 20;
    /**
     * 这本书在我们所有语言里的文件名（语言文件里 {@code book.more_stock_loans.guide_file} 的各语言值）。
     * 换语言时用来把旧语言那份删掉；以后加了新语言，这里补一行就行。
     */
    private static final String[] KNOWN_FILE_NAMES = {"借钱教程书", "Borrowing Guide"};

    /** 还剩多少 tick 才导出；-1 表示没有排队。 */
    private static int pendingTicks = -1;
    /** 上次「试过导出」时的界面语言：变了就再写一次。 */
    private static String exportedLanguage = "";
    /** 语言检查的节流计数。 */
    private static int languageCheckTicks;
    /** 现在是不是在某个世界里（在主菜单不写盘）。 */
    private static boolean inWorld;
    /**
     * 「书城目录里真的有这本书」的缓存。
     * 物品说明每一帧都会问一次（鼠标悬停时 tooltip 是每帧重建的），
     * 不能每帧去硬盘 stat 一次；进/出世界和每次导出时校准一次就够了。
     */
    private static Boolean bookExists;

    private LoanPhoneBooks() {
    }

    /** 玩家登录时排一次导出，但不立刻写盘（刚进世界本来就在忙）。 */
    @SubscribeEvent
    public static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        inWorld = true;
        pendingTicks = EXPORT_DELAY_TICKS;
        // 换了世界/换了语言，旧的「有没有这本书」的结论作废，等这次导出写完再校准
        bookExists = null;
    }

    /** 到点了导出一次；另外顺手看着界面语言，玩家中途换了语言就再写一份。 */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (!inWorld) {
            return;
        }
        // 这是每 tick 都跑的客户端回调：这里冒一个没接住的异常，客户端就是直接崩到崩溃界面，
        // 玩家看到的就是「一进世界就被弹出去」。所以整段兜住，出错只记日志、收工不再重试。
        try {
            tick();
        } catch (RuntimeException exception) {
            pendingTicks = -1;
            languageCheckTicks = 0;
            MoreStockLoans.LOGGER.warn("[更多炒股] 书城导出出错（这次跳过，不影响游戏）", exception);
        }
    }

    private static void tick() {
        if (pendingTicks >= 0) {
            if (pendingTicks > 0) {
                pendingTicks--;
                return;
            }
            pendingTicks = -1;
            if (Minecraft.getInstance().player != null) {
                exportGuide();
            }
            return;
        }
        if (++languageCheckTicks < LANGUAGE_CHECK_TICKS) {
            return;
        }
        languageCheckTicks = 0;
        if (!LoanGuideBook.currentLanguageCode().equals(exportedLanguage)) {
            // 换了界面语言：书名、章节号都要跟着变，稍等一下再重写
            pendingTicks = LANGUAGE_SWITCH_DELAY_TICKS;
        }
    }

    /** 退出世界时把没做完的排队取消，免得人在主菜单了还去写书城目录。 */
    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        inWorld = false;
        pendingTicks = -1;
        languageCheckTicks = 0;
        bookExists = null;
    }

    /**
     * 把教程写进书城目录。可以反复调用：内容没变就不写盘。
     *
     * <p>全程包在 try/catch 里：书城是锦上添花，目录不可写（只读整合包、权限问题）
     * 也只是看不到这本书，绝不该让玩家进不了游戏。
     */
    public static void exportGuide() {
        if (!ModList.get().isLoaded(MCPHONE_MODID)) {
            return;
        }
        String language = LoanGuideBook.currentLanguageCode();
        try {
            exportInner();
        } catch (Throwable throwable) {
            MoreStockLoans.LOGGER.warn("[更多炒股] 往 MCphone 书城写借钱教程书失败，这次先跳过", throwable);
        } finally {
            // 不管成功与否都记下「这个语言试过了」：写不进去时不会每 10 秒重试一次刷日志
            exportedLanguage = language;
        }
    }

    private static void exportInner() throws Exception {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.gameDirectory == null) {
            return;
        }
        // 书名跟着界面语言走：中文玩家的书架上是「借钱教程书」，英文的是英文名
        String fileName = bookFileName();
        if (fileName.isBlank()) {
            return;
        }
        String content = LoanGuideBook.plainText();
        if (content.isBlank()) {
            return;
        }
        Path directory = booksDirectory(minecraft);
        Files.createDirectories(directory);
        Path target = directory.resolve(fileName + ".txt");

        // 内容一样就什么都不做：平时进游戏这一次连写盘都没有
        boolean unchanged = false;
        if (Files.isRegularFile(target)) {
            try {
                unchanged = content.equals(Files.readString(target, StandardCharsets.UTF_8));
            } catch (Exception ignored) {
                // 读不出来（编码被改过、文件被锁）就当它不一样，直接覆盖一次
            }
        }
        if (!unchanged) {
            Files.writeString(target, content, StandardCharsets.UTF_8);
            MoreStockLoans.LOGGER.info("[更多炒股] 已把借钱教程书放进 MCphone 书城：{}", target);
        }
        // 书已经就位，再收拾旧语言那一份（顺序很重要：先确保新书写好，再删旧的）
        deleteOtherLanguages(directory, fileName);
        // 走到这里说明这次导出成功了，物品说明那边不用再自己去硬盘问一遍
        bookExists = Boolean.TRUE;
    }

    /** 换了界面语言时，把别语言那份同名教程删掉，书架上不会挂着两本（其中一本还是旧内容）。 */
    private static void deleteOtherLanguages(Path directory, String keepFileName) {
        for (String other : KNOWN_FILE_NAMES) {
            if (other == null || other.isBlank() || other.equals(keepFileName)) {
                continue;
            }
            Path stale = directory.resolve(safeFileName(other) + ".txt");
            try {
                if (Files.deleteIfExists(stale)) {
                    MoreStockLoans.LOGGER.info("[更多炒股] 换了界面语言，已删掉旧语言的教程书：{}", stale);
                }
            } catch (Exception exception) {
                // 删不掉（被别的程序占用之类）也没关系：最多书架上多出一本旧语言的
                MoreStockLoans.LOGGER.warn("[更多炒股] 删不掉旧语言的教程书 {}：{}", stale, exception.toString());
            }
        }
    }

    /**
     * 手机书城目录里现在有没有这本书（物品说明用）。
     *
     * <p>没写成功就别在物品说明里乱承诺「手机上也有」——那样玩家会翻半天书城找不到。
     * 只在客户端调用；任何异常都当成「没有」，绝不让一个提示把物品栏搞崩。
     *
     * <p>结果会缓存到本次进世界结束：物品说明每帧都会重建，不能每帧查一次硬盘。
     */
    public static boolean bookFileExists() {
        Boolean cached = bookExists;
        if (cached != null) {
            return cached;
        }
        boolean exists;
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null || minecraft.gameDirectory == null) {
                return false;
            }
            String fileName = bookFileName();
            exists = !fileName.isBlank()
                    && Files.isRegularFile(booksDirectory(minecraft).resolve(fileName + ".txt"));
        } catch (Throwable throwable) {
            exists = false;
        }
        bookExists = exists;
        return exists;
    }

    /** 书城目录：{@code <游戏目录>/mcphone/books}。 */
    private static Path booksDirectory(Minecraft minecraft) {
        return minecraft.gameDirectory.toPath().resolve(MCPHONE_MODID).resolve(BOOKS_DIR);
    }

    /** 当前语言下的书名（同时当文件名用，去掉文件名里不能用的字符）。 */
    private static String bookFileName() {
        return safeFileName(Component.translatable("book.more_stock_loans.guide_file").getString());
    }

    /** 书名里的 {@code \\ / : * ? " < > |} 在 Windows 上是非法文件名字符，换成下划线。 */
    private static String safeFileName(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(raw.length());
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            out.append("\\/:*?\"<>|".indexOf(c) >= 0 || Character.isISOControl(c) ? '_' : c);
        }
        return out.toString().strip();
    }
}
