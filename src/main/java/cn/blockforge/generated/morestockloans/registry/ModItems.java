package cn.blockforge.generated.morestockloans.registry;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.morestockloans.item.LoanGuideItem;
import cn.blockforge.generated.morestockloans.item.LoanTerminalItem;
import cn.blockforge.generated.morestockloans.item.StockGodGuideItem;
import cn.blockforge.generated.morestockloans.item.StockNewspaperItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;

/** 附属模组自己的物品（和主模组的注册表完全分开，不碰它的任何 id）。 */
public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MoreStockLoans.MOD_ID);

    public static final RegistryObject<Item> LOAN_TERMINAL = ITEMS.register("loan_terminal",
            () -> new LoanTerminalItem(new Item.Properties().stacksTo(1)));

    /** 炒股扩展之借钱教程书：右键翻教程，教怎么借、怎么放贷、信用分怎么掉。 */
    public static final RegistryObject<Item> LOAN_GUIDE = ITEMS.register("loan_guide",
            () -> new LoanGuideItem(new Item.Properties().stacksTo(1)));

    /** 股市热点报纸：刊登交易所里真实发生的事件和 CEO 变动，右键翻开。 */
    public static final RegistryObject<Item> STOCK_NEWSPAPER = ITEMS.register("stock_newspaper",
            () -> new StockNewspaperItem(new Item.Properties().stacksTo(1)));

    /** 股神模式教程书：讲测试模式、股神面板、自定义模式怎么用，右键翻开。 */
    public static final RegistryObject<Item> STOCK_GOD_GUIDE = ITEMS.register("stock_god_guide",
            () -> new StockGodGuideItem(new Item.Properties().stacksTo(1)));

    /**
     * 8 家公司的徽标物品。
     *
     * <p>它们只是「会画图的图标载体」：不进创造模式物品栏、没有配方、也不能从任何地方拿到，
     * 平时玩家看不到它们。主模组的交易列表、股票详情、手机炒股页要画图标时，
     * 附属模组的 {@code StockIconsMixin} 会把这些徽标塞回去，于是铁锭/铜锭的图标
     * 就换成了对应公司的小招牌，主模组源码不用改。
     *
     * <p>用物品而不是直接画贴图，是因为主模组那几处都是 {@code graphics.renderItem(...)}，
     * 给它一个真的 ItemStack 最省事，也不会破坏主模组自己的渲染节奏。
     */
    private static final Map<String, RegistryObject<Item>> COMPANY_LOGOS = new LinkedHashMap<>();

    static {
        logo("iron");
        logo("copper");
        logo("redstone");
        logo("lapis");
        logo("gold");
        logo("diamond");
        logo("emerald");
        logo("ender_pearl");
    }

    private ModItems() {
    }

    private static void logo(String stockId) {
        COMPANY_LOGOS.put(stockId, ITEMS.register("logo_" + stockId,
                () -> new Item(new Item.Properties())));
    }

    /**
     * 某只股票对应的公司徽标；不认识的 id、或者注册表还没就绪时返回空，
     * 调用方会退回主模组原来的物品图标，绝不会因为这里出问题而不画图标。
     */
    public static ItemStack companyLogo(String stockId) {
        RegistryObject<Item> item = COMPANY_LOGOS.get(stockId);
        if (item == null) {
            return ItemStack.EMPTY;
        }
        try {
            return new ItemStack(item.get());
        } catch (RuntimeException exception) {
            // 注册表还没初始化（理论上不会发生在渲染阶段）：先不画，下一帧再试
            return ItemStack.EMPTY;
        }
    }

    public static boolean hasCompanyLogo(String stockId) {
        return COMPANY_LOGOS.containsKey(stockId);
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
