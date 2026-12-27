package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

/**
 * 手机里的「股市热点」和桌面大屏报纸之间来回切。
 *
 * <p>和主模组炒股页那套切换（{@code PhoneSwitch}）是同一个思路，但独立一份：
 * 主模组只记着「从炒股 App 进来的那个手机界面」，报纸 App 得有自己的位置，
 * 不然从手机报纸切到大屏、再点「手机」会回到炒股页，把玩家手里的报纸弄丢。
 *
 * <p>这里刻意不引用 MCphone 的任何类，只认它的 modid 和原版 {@link Screen}：
 * 没装手机模组时没人会记住手机界面，大屏报纸上也就不会出现「手机」按钮，
 * 界面和原来一模一样。
 */
@Mod.EventBusSubscriber(modid = MoreStockLoans.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class NewsPhoneSwitch {
    /** MCphone 的 modid。只用来判断「装没装」，不加载它的任何类。 */
    public static final String MCPHONE_MODID = "mcphone";

    /** 上一次在手机里打开报纸时那个手机界面。只在内存里，不写存档。 */
    private static Screen phoneScreen;

    private NewsPhoneSwitch() {
    }

    /** 装了 MCphone 没有。用 modid 判断，避免加载它的类。 */
    public static boolean mcphoneLoaded() {
        return ModList.get().isLoaded(MCPHONE_MODID);
    }

    /** 记住当前的手机界面（手机报纸页每帧都会调一次，只有换了对象才真的赋值）。 */
    public static void remember(Screen screen) {
        if (screen == null || screen == phoneScreen || !mcphoneLoaded()) {
            return;
        }
        phoneScreen = screen;
    }

    /** 大屏报纸上要不要显示「手机」按钮：装了手机模组，并且这次游戏里从手机报纸进来过。 */
    public static boolean canReturnToPhone() {
        return phoneScreen != null && mcphoneLoaded();
    }

    /** 手机里的报纸页点「大屏」：记住手机界面，再打开大屏报纸。 */
    public static boolean openBigScreen() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getConnection() == null) {
            return false;
        }
        remember(minecraft.screen);
        try {
            minecraft.setScreen(new NewspaperScreen());
            return true;
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.warn("[更多炒股] 从手机报纸切到大屏失败", exception);
            return false;
        }
    }

    /** 大屏上点「手机」：把之前记住的那个手机界面放回去。 */
    public static boolean returnToPhone() {
        Minecraft minecraft = Minecraft.getInstance();
        Screen screen = phoneScreen;
        if (screen == null || !mcphoneLoaded()) {
            return false;
        }
        if (minecraft.screen == screen) {
            return true;
        }
        minecraft.setScreen(screen);
        return true;
    }

    /** 退出世界时丢掉引用：那个手机界面已经不属于当前世界了。 */
    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        phoneScreen = null;
    }
}
