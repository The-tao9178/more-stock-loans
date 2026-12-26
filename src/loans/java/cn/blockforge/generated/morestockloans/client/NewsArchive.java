package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 「我自己不看的那些旧报纸」。
 *
 * <p>报纸是全服共享的，但<strong>删报纸是每个人自己的事</strong>：你删掉的稿子，
 * 别人那份照常还在。所以这里不碰服务器存档，只在<strong>本机按玩家 UUID</strong> 存一份
 * 「我不想再看到第几号稿子」的名单：
 * <ul>
 *   <li>文件在 {@code config/more_stock_loans/hidden_news_<玩家UUID>.txt}，一行一个稿子编号；</li>
 *   <li>换小号、换存档、换服务器都不串味（同一台机器上的不同账号各有各的一份）；</li>
 *   <li>只记编号，不记内容，删掉的文件也就是几十个字节，删满 500 条自动忘掉最老的。</li>
 * </ul>
 *
 * <p>为什么不用服务器存：一个人的阅读偏好没必要让全服每个包都背着，
 * 而且写盘失败（整合包只读、权限问题）也只是这次删不掉，绝不影响游戏——所以每一步都包在 try/catch 里。
 */
public final class NewsArchive {
    /** 最多记多少条：超过就丢最老的，文件不会越攒越大。 */
    private static final int MAX_ENTRIES = 500;
    /** 目录名：和自己的 modid 一致，方便玩家自己找到、自己删。 */
    private static final String FOLDER = "config/more_stock_loans";

    /** 当前玩家对应的那份名单；换了人（UUID 变了）就重新读。 */
    private static UUID loadedFor;
    /** 有序集合：删过的编号（按删除先后，方便超了就丢最老的）。 */
    private static final Set<Long> hidden = new LinkedHashSet<>();
    /** 有没有改动还没写盘。 */
    private static boolean dirty;
    /** 玩家勾了「不再提示恢复」：删了就是删了，报纸上不再出现「恢复」按钮。 */
    private static boolean noRestore;

    private NewsArchive() {
    }

    /** 这条稿子玩家自己删掉了没有。 */
    public static boolean hidden(long itemId) {
        ensureLoaded();
        return hidden.contains(itemId);
    }

    /** 删掉自己这一份（不影响别人，也不影响服务器存档）。 */
    public static void hide(long itemId) {
        if (itemId <= 0L) {
            return;
        }
        ensureLoaded();
        if (!hidden.add(itemId)) {
            return;
        }
        trim();
        dirty = true;
        flush();
    }

    /** 把现在看到的这些全删掉（列表里的「全部删除」）。 */
    public static void hideAll(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        ensureLoaded();
        boolean changed = false;
        for (Long id : ids) {
            if (id != null && id > 0L && hidden.add(id)) {
                changed = true;
            }
        }
        if (changed) {
            trim();
            dirty = true;
            flush();
        }
    }

    /** 恢复成「一条都没删」：给自己一个后悔的机会。 */
    public static void restoreAll() {
        ensureLoaded();
        if (hidden.isEmpty()) {
            return;
        }
        hidden.clear();
        dirty = true;
        flush();
    }

    /** 删掉了几条（界面上显示用）。 */
    public static int hiddenCount() {
        ensureLoaded();
        return hidden.size();
    }

    /** 玩家是不是选了「不再提示恢复」（选了之后报纸上不再出现「恢复」按钮）。 */
    public static boolean noRestore() {
        ensureLoaded();
        return noRestore;
    }

    /** 记住「不再提示恢复」的选择并写盘。 */
    public static void setNoRestore(boolean enabled) {
        ensureLoaded();
        if (noRestore == enabled) {
            return;
        }
        noRestore = enabled;
        dirty = true;
        flush();
    }

    /** 退出世界时调用：内存里的名单清掉，下次进来按人重新读。 */
    public static void reset() {
        loadedFor = null;
        hidden.clear();
        noRestore = false;
        dirty = false;
    }

    // ------------------------------------------------------------------ 内部

    private static void trim() {
        while (hidden.size() > MAX_ENTRIES) {
            Long oldest = hidden.iterator().next();
            hidden.remove(oldest);
        }
    }

    /** 第一次用到时按当前玩家的 UUID 读一次文件。 */
    private static void ensureLoaded() {
        UUID player = currentPlayer();
        if (player == null) {
            // 还没进世界：内存里那份继续用着，只是不写盘
            return;
        }
        if (player.equals(loadedFor)) {
            return;
        }
        loadedFor = player;
        hidden.clear();
        noRestore = false;
        dirty = false;
        Path file = fileFor(player);
        if (file == null || !Files.isRegularFile(file)) {
            return;
        }
        try {
            List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
            for (String line : lines) {
                String text = line.strip();
                if (text.isEmpty() || text.startsWith("#")) {
                    continue;
                }
                if (text.startsWith("no_restore=")) {
                    // 玩家勾过「不再提示恢复」：写成 1 / true 都认
                    String value = text.substring("no_restore=".length()).strip();
                    noRestore = "1".equals(value) || "true".equalsIgnoreCase(value);
                    continue;
                }
                try {
                    long id = Long.parseLong(text);
                    if (id > 0L) {
                        hidden.add(id);
                    }
                } catch (NumberFormatException ignored) {
                    // 手改坏的一行跳过就行，不用为它报错
                }
            }
        } catch (IOException | RuntimeException exception) {
            MoreStockLoans.LOGGER.warn("[更多炒股] 读不出「我删掉的报纸」名单，这次就当没删过", exception);
        }
    }

    /** 写盘。文件很小（几十个数字），玩家每点一次删除才写一次。 */
    private static void flush() {
        if (!dirty) {
            return;
        }
        UUID player = loadedFor;
        if (player == null) {
            // 没有玩家（主菜单）就先记在内存，等进世界再写
            return;
        }
        Path file = fileFor(player);
        if (file == null) {
            return;
        }
        try {
            Files.createDirectories(file.getParent());
            List<String> lines = new ArrayList<>(hidden.size() + 3);
            lines.add("# 我在报纸上删掉的稿子编号（一行一个）。删掉这个文件 = 全部恢复。");
            lines.add("# no_restore=1 表示不再显示「恢复」按钮（删掉这一行就会回来）");
            if (noRestore) {
                lines.add("no_restore=1");
            }
            for (Long id : hidden) {
                lines.add(Long.toString(id));
            }
            Files.write(file, lines, StandardCharsets.UTF_8);
            dirty = false;
        } catch (IOException | RuntimeException exception) {
            // 写不进去最多是下次进游戏这些又冒出来，不该影响玩
            MoreStockLoans.LOGGER.warn("[更多炒股] 保存「我删掉的报纸」名单失败", exception);
            dirty = false;
        }
    }

    private static UUID currentPlayer() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.player == null) {
            return null;
        }
        try {
            return minecraft.player.getUUID();
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private static Path fileFor(UUID player) {
        try {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft == null || minecraft.gameDirectory == null) {
                return null;
            }
            return minecraft.gameDirectory.toPath().resolve(FOLDER)
                    .resolve("hidden_news_" + player.toString().replace("-", "") + ".txt");
        } catch (RuntimeException exception) {
            return null;
        }
    }

    /** 现在这份名单的副本（界面做「全部恢复」的提示用）。 */
    public static Set<Long> snapshotIds() {
        ensureLoaded();
        return new HashSet<>(hidden);
    }
}
