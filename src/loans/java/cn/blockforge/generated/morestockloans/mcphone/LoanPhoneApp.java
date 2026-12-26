package cn.blockforge.generated.morestockloans.mcphone;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.morestockloans.client.LoanScreen;
import com.november.mcphone.api.client.app.IPhoneApp;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/**
 * MCphone 的「贷款」App —— 软联动，只在装了 MCphone 时才被它的 SPI 扫到。
 *
 * <p>注册方式和主模组一样：jar 里放一份
 * {@code META-INF/services/com.november.mcphone.api.client.app.IPhoneApp}。
 * 没装 MCphone 时没人去读那个文件，这个类也不会被加载，所以没有「不装手机就崩」的问题。
 *
 * <p>点图标直接打开贷款界面（和工作台合出来的贷款终端同一个界面、同一份数据）。
 * 这是「联动」而不是「依赖」：不装 MCphone，用物品照样能进贷款系统。
 */
public final class LoanPhoneApp implements IPhoneApp {
    public static final ResourceLocation APP_ID =
            ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MOD_ID, "loan_bank");

    private static final ResourceLocation ICON =
            ResourceLocation.fromNamespaceAndPath(MoreStockLoans.MOD_ID, "textures/app/loan_bank.png");

    @Override
    public ResourceLocation getId() {
        return APP_ID;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("app.more_stock_loans.loan_bank");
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
        LoanScreen.open();
    }

    /**
     * 贷款 App 不预装：玩家要在 MCphone 自带的「应用商店」里自己下载。
     *
     * <p>以前用的默认值 true，一开局主屏就直接有一个「贷款」图标；现在和主流 MCphone
     * 联动模组保持一致——App 挂在商店里，玩家想要再点下载。已经装过的人不受影响
     * （MCphone 会记住已安装列表，不会因为这里改了就把图标删掉）。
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
        return Component.translatable("app.more_stock_loans.loan_bank.desc").getString();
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
