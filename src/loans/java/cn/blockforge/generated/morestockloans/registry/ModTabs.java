package cn.blockforge.generated.morestockloans.registry;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

/**
 * 创造模式物品栏：不自己新开一格，直接把贷款终端放进主模组的那一格「共享证券交易所」里。
 *
 * <p>做法是监听 {@link BuildCreativeModeTabContentsEvent}（主模组自己构建物品栏时触发），
 * 认出主模组的 {@code shared_stock_exchange:main} 就往里塞一个贷款终端。
 * 不改主模组源码，也不需要它配合：谁装的物品栏谁就能往里加。
 */
@EventBusSubscriber(modid = MoreStockLoans.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
public final class ModTabs {
    /** 主模组的创造模式物品栏 id。 */
    private static final ResourceLocation MAIN_TAB =
            ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MAIN_MOD_ID, "main");

    private ModTabs() {
    }

    @SubscribeEvent
    public static void onBuildContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().location().equals(MAIN_TAB)) {
            event.accept(new ItemStack(ModItems.LOAN_TERMINAL.get()));
            // 教程书也放这一格：新玩家翻物品栏就能找到怎么借钱
            event.accept(new ItemStack(ModItems.LOAN_GUIDE.get()));
            // 报纸也放这一格：和教程书并排，开局就能看到
            event.accept(new ItemStack(ModItems.STOCK_NEWSPAPER.get()));
            // 股神模式教程书：讲测试模式和股神面板怎么用
            event.accept(new ItemStack(ModItems.STOCK_GOD_GUIDE.get()));
        }
    }
}
