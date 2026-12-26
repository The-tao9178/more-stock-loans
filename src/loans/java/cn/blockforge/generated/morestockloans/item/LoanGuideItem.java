package cn.blockforge.generated.morestockloans.item;

import cn.blockforge.generated.morestockloans.client.LoanGuideBook;
import cn.blockforge.generated.morestockloans.mcphone.LoanPhoneBooks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;

import java.util.List;

/**
 * 炒股扩展之借钱教程书：右键打开分页教程，从「钱从哪来」讲到信用分、抵押、逾期强平和强平线。
 *
 * <p>做成一本真书（工作台合成），而不是一条聊天提示：新玩家可以放在背包里随时翻，
 * 单人、联机、没装 MCphone 都能用。
 *
 * <p>手机书城那行说明是<b>有条件显示</b>的：只有装了 MCphone、
 * 而且书城目录里真的写出了那一份 txt 才说「书架里也有」——
 * 免得哪天 MCphone 改了目录、书城看不到，物品说明还在骗玩家去翻。
 * （手机主屏上不再额外放一个「借钱教程」App：书城就是书架，一个入口够了。）
 */
public class LoanGuideItem extends Item {
    public LoanGuideItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            LoanGuideBook.open();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.more_stock_loans.loan_guide.tip1")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.more_stock_loans.loan_guide.tip2")
                .withStyle(ChatFormatting.DARK_GRAY));
        if (!mcphoneLoaded()) {
            return;
        }
        // 手机书城那份要确认真的写出来了再说（这是客户端的文件检查，异常一律当「没有」），
        // 免得哪天目录不可写，物品说明还在骗玩家去翻书架
        if (FMLEnvironment.dist == Dist.CLIENT && LoanPhoneBooks.bookFileExists()) {
            tooltip.add(Component.translatable("item.more_stock_loans.loan_guide.tip3")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** 装没装 MCphone（两边都能安全调用，不碰任何客户端类）。 */
    private static boolean mcphoneLoaded() {
        try {
            return ModList.get().isLoaded("mcphone");
        } catch (Throwable throwable) {
            // 模组列表还没初始化（理论上不会）：当没装，少一行说明而已
            return false;
        }
    }
}
