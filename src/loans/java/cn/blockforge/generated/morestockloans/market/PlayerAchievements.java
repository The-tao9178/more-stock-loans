package cn.blockforge.generated.morestockloans.market;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 买光股份的隐藏成就（原版成就/进度系统）。
 *
 * <p>成就本体写在数据包 {@code data/more_stock_loans/advancement/} 里，用
 * {@code minecraft:impossible} 触发器 + {@code hidden: true}，所以正常玩的时候在成就列表里
 * 看不到它——只有真的做到了才会弹提示、进成就页。
 *
 * <p>为什么要兜一层：数据包万一没被加载（比如整合包把数据过滤掉了、或者别的数据包覆盖了），
 * 成就对象就取不到。这时候不能报错也不能静默——照样发一条全服公告、用内存里的集合保证
 * 每个存档每个玩家只播报一次，玩家体验不受影响。奖励和新闻则完全不依赖成就系统。
 */
public final class PlayerAchievements {
    /** 买下某家公司的全部股份。 */
    public static final String ALL_SHARES = "all_shares";
    /** 买光全市场所有上市公司的股份。 */
    public static final String ALL_MARKET = "all_market";

    private static final Set<String> FALLBACK_AWARDED = ConcurrentHashMap.newKeySet();

    private PlayerAchievements() {
    }

    /**
     * 给玩家发一个隐藏成就。
     *
     * @return true 表示这次是第一次拿到（调用方可以借此决定要不要播报 / 写新闻）
     */
    public static boolean award(MinecraftServer server, ServerPlayer player, String id, String chatKey) {
        if (server == null || player == null || id == null || id.isEmpty()) {
            return false;
        }
        boolean first = false;
        try {
            AdvancementHolder holder = server.getAdvancements().get(
                    ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MOD_ID, id));
            if (holder != null) {
                first = player.getAdvancements().award(holder, "unlocked");
            } else {
                first = FALLBACK_AWARDED.add(player.getUUID() + "|" + id);
            }
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.debug("[更多炒股] 发放成就 {} 跳过：{}", id, exception.getMessage());
            first = FALLBACK_AWARDED.add(player.getUUID() + "|" + id);
        }
        if (first) {
            try {
                Component name = player.getName();
                Component message = Component.translatable(chatKey, name)
                        .withStyle(ChatFormatting.GOLD);
                server.getPlayerList().broadcastSystemMessage(message, false);
                player.getAdvancements().flushDirty(player);
            } catch (RuntimeException exception) {
                MoreStockLoans.LOGGER.debug("[更多炒股] 播报成就 {} 跳过：{}", id, exception.getMessage());
            }
        }
        return first;
    }

    /** 换存档 / 退出时清掉兜底集合，免得下一个存档同 UUID 的玩家领不到播报。 */
    public static void reset() {
        FALLBACK_AWARDED.clear();
    }
}
