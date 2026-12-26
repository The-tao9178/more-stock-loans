package cn.blockforge.generated.morestockloans.mcphone;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.morestockloans.client.NewsClientState;
import cn.blockforge.generated.morestockloans.client.NewspaperScreen;
import com.november.mcphone.api.client.app.IPhoneApp;
import com.november.mcphone.api.client.ui.IPhonePage;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/**
 * MCphone 的「股市热点」App —— 读报纸、看 CEO 变动。
 *
 * <p>和贷款 App 一样走 MCphone 公开的 SPI（jar 里的 services 文件），没装 MCphone 就不会被加载。
 *
 * <p>它<b>不是预装</b>的：{@link #isPreinstalled()} 返回 false，玩家要在手机自带的
 * 「应用商店」里自己下载安装，装完才出现在主屏。这样和市面上其他 MCphone 联动模组的做法一致，
 * 也不会一开局就把主屏塞满。以后新加的 App 也照这个来。
 *
 * <p>点图标直接在手机里打开报纸页面（{@link NewspaperPhonePage}），不弹出大界面。
 */
public final class NewspaperPhoneApp implements IPhoneApp {
    public static final ResourceLocation APP_ID =
            ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MOD_ID, "stock_news");

    private static final ResourceLocation ICON =
            ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MOD_ID, "textures/app/stock_news.png");

    /** 复用同一个页面对象：从手机切到大屏再切回来时，别把「正在读哪条」丢了。 */
    private static NewspaperPhonePage cachedPage;

    @Override
    public ResourceLocation getId() {
        return APP_ID;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("app.more_stock_loans.stock_news");
    }

    @Override
    public ResourceLocation getIconTexture() {
        return ICON;
    }

    @Override
    public void onPress() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.getConnection() == null) {
            return;
        }
        // 旧版 MCphone 没有 openPage 这条路时兜底：直接开桌面版报纸
        NewspaperScreen.open();
    }

    @Override
    public IPhonePage openPage() {
        if (cachedPage == null) {
            cachedPage = new NewspaperPhonePage();
        }
        return cachedPage;
    }

    @Override
    public boolean opensInsidePhone() {
        return true;
    }

    /** 手机图标上的红点：上次点开到现在又出了几期（最多显示 9）。 */
    @Override
    public int getBadgeCount() {
        return NewsClientState.badge();
    }

    /**
     * 不在应用商店里预装：玩家要在应用商店里自己点「下载」。
     * 这是 MCphone 官方接口里的开关，不是我们另写一套安装逻辑。
     */
    @Override
    public boolean isPreinstalled() {
        return false;
    }

    @Override
    public String getVersion() {
        return ModList.get().getModContainerById(MoreStockLoans.MOD_ID)
                .map(container -> container.getModInfo().getVersion().toString())
                .orElse("1.0.0");
    }

    @Override
    public String getAuthor() {
        return "AutoMods";
    }

    @Override
    public String getDescription() {
        return Component.translatable("app.more_stock_loans.stock_news.desc").getString();
    }

    /**
     * 告诉 MCphone「这两个模组是一起用的」：应用商店会把本 App 归到「联动 App」那一栏，
     * 而不是散落在普通应用里。玩家一眼能看出它是跟着交易所/贷款模组一起来的。
     */
    @Override
    public java.util.List<com.november.mcphone.api.client.app.RequiredMod> companionMods() {
        return java.util.List.of(
                new com.november.mcphone.api.client.app.RequiredMod(
                        MoreStockLoans.MAIN_MOD_ID, "共享证券交易所"),
                new com.november.mcphone.api.client.app.RequiredMod(
                        MoreStockLoans.MOD_ID, "更多炒股：贷款与热点"));
    }
}
