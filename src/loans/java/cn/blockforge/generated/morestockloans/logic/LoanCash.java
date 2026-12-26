package cn.blockforge.generated.morestockloans.logic;

import cn.blockforge.generated.sharedstockexchange.compat.ProjectEmcBridge;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * 贷款系统跟「钱」之间的唯一入口。
 *
 * <p>这里一个字段都没有，全是调用主模组的公开方法：
 * <ul>
 *   <li>余额：{@link MarketManager#balance}（等价交换的 EMC，没装等价交换时是主模组自带的测试钱包）；</li>
 *   <li>写钱：等价交换接通时走 {@link ProjectEmcBridge#setEmc}，否则写主模组的测试钱包。</li>
 * </ul>
 *
 * <p>所以贷款从来没有自己的现金账户：扣的钱就是玩家面板里那个 EMC，借到的钱也直接进那里。
 * 两种扣法分得很清楚：玩家主动还款用 {@link #takeUpTo}（最多扣到 0，没钱就是没钱）；
 * 到期自动扣款用 {@link #takeForced}（现金不够会继续扣成负数，负数就是欠款）。
 * 装了这个附属以后主模组的「买股票可以透支」已经被关掉，所以余额上的负数只可能来自贷款。
 */
public final class LoanCash {
    private LoanCash() {
    }

    /** 玩家现在手里能动的现金（可能是负数：负数就是还没还上的贷款欠款）。 */
    public static long cash(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return 0L;
        }
        return MarketManager.balance(server, player);
    }

    /**
     * 最多扣 {@code want}，但绝不让余额变成负数。
     * 返回真正扣掉的钱（可能小于 want，甚至是 0）。
     * 只用在「玩家主动还款」这种动作上——主动还款没钱就是没钱，不会把人扣成负债。
     */
    public static long takeUpTo(ServerPlayer player, long want) {
        if (want <= 0L) {
            return 0L;
        }
        long cash = cash(player);
        long available = Math.max(cash, 0L);
        long take = Math.min(want, available);
        if (take <= 0L) {
            return 0L;
        }
        return write(player, cash - take) ? take : 0L;
    }

    /**
     * 到期自动扣款专用：先扣现金，不够就继续扣成负数。
     *
     * <p>这就是「等自动扣的没钱了再调整为负数」：余额还是玩家能看到的那一个数，
     * 只是这次扣款允许它跨过 0。负数就是没还上的欠款，玩家赚到 EMC 时会先把它填回 0。
     * 唯一不越过的是存储下限（{@link LoanConstants#MONEY_FLOOR}），防止 long 溢出。
     *
     * <p>返回真正扣掉的钱：正常情况下等于 {@code want}；已经到下限、或者钱包写不进去时返回 0，
     * 调用方据此记逾期。
     */
    public static long takeForced(ServerPlayer player, long want) {
        if (want <= 0L) {
            return 0L;
        }
        long cash = cash(player);
        // 扣完后的余额夹在下限和上限之间；实际扣掉的就是差额
        long target = Math.max(-LoanConstants.MONEY_FLOOR,
                Math.min(LoanConstants.MONEY_CEIL, cash - want));
        long taken = cash - target;
        if (taken <= 0L) {
            return 0L;
        }
        return write(player, target) ? taken : 0L;
    }

    /**
     * 扣一笔精确的钱（可以扣成负数）。
     * 只用在「玩家主动要求把钱打给放贷方」这种明确动作上，自动扣款走 {@link #takeForced}。
     */
    public static boolean takeExact(ServerPlayer player, long amount) {
        if (amount <= 0L) {
            return true;
        }
        long cash = cash(player);
        return write(player, cash - amount);
    }

    /** 给钱（借到的本金、放贷方的回款都走这里）。 */
    public static boolean give(ServerPlayer player, long amount) {
        if (amount <= 0L) {
            return true;
        }
        long cash = cash(player);
        return write(player, cash + amount);
    }

    private static boolean write(ServerPlayer player, long value) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return false;
        }
        long safe = Math.max(-LoanConstants.MONEY_FLOOR, Math.min(LoanConstants.MONEY_CEIL, value));
        if (MarketManager.projecteActive()) {
            return ProjectEmcBridge.setEmc(player, safe);
        }
        MarketManager.data(server).setTestWallet(player.getUUID(), safe);
        return true;
    }
}
