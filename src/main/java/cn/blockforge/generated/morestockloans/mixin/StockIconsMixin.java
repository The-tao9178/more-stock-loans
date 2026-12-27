package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.client.CompanyIcons;
import cn.blockforge.generated.sharedstockexchange.client.StockIcons;
import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 把主模组按「物品」画的股票图标换成公司的行业徽标，但不改主模组一个字节。
 *
 * <p>主模组所有要画股票图标的地方（交易列表、股票详情、手机炒股页、我们的报纸公司档案）
 * 都走 {@link StockIcons#of(StockDefinition)}。这里在方法开头拦一下：
 * 认识的公司返回附属模组自己的徽标物品，不认识的（以后主模组加的新股票）不拦，
 * 照常走它自己的铁锭/铜锭图标。
 *
 * <p>{@code defaultRequire=0}：哪天主模组改了这个方法的签名，注入不上也只是图标回到原样，
 * 不会让游戏崩掉。
 */
@Mixin(value = StockIcons.class, remap = false)
public abstract class StockIconsMixin {
    @Inject(method = "of", at = @At("HEAD"), cancellable = true)
    private static void moreStockLoans$companyLogo(StockDefinition definition,
                                                   CallbackInfoReturnable<ItemStack> callback) {
        if (definition == null) {
            return;
        }
        ItemStack logo = CompanyIcons.of(definition.id());
        if (!logo.isEmpty()) {
            callback.setReturnValue(logo);
        }
    }
}
