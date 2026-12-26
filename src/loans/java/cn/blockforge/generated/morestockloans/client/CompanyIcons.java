package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.registry.ModItems;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * 8 家公司徽标的客户端缓存。
 *
 * <p>主模组的 {@code StockIcons} 会按物品 id 缓存图标，但那是铁锭、铜锭的图标。
 * 这里给每家公司在附属模组里注册一个只用来画图的小物品（{@code logo_iron} 等），
 * 由 {@code StockIconsMixin} 换进去；每一帧界面都要画 8 个图标，所以 ItemStack 也只建一次。
 *
 * <p>注册表还没就绪时返回 {@link ItemStack#EMPTY}，Mixin 会退回主模组原来的图标，
 * 下一帧再试，不会因为一次取不到就永远画不出图标。
 */
public final class CompanyIcons {
    private static final Map<String, ItemStack> CACHE = new HashMap<>();

    private CompanyIcons() {
    }

    public static ItemStack of(String stockId) {
        if (stockId == null || stockId.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack cached = CACHE.get(stockId);
        if (cached != null) {
            return cached;
        }
        if (!ModItems.hasCompanyLogo(stockId)) {
            return ItemStack.EMPTY;
        }
        ItemStack built = ModItems.companyLogo(stockId);
        if (!built.isEmpty()) {
            CACHE.put(stockId, built);
        }
        return built;
    }
}
