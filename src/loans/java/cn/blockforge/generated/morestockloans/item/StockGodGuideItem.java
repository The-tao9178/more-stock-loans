package cn.blockforge.generated.morestockloans.item;

import cn.blockforge.generated.morestockloans.client.StockGodGuideBook;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * 股神模式教程书：右键翻开，讲清测试模式怎么开、股神面板四个页签分别干什么、
 * 怎么改事件刷新间隔、怎么让新公司上市或退市、自定义模式怎么用。
 *
 * <p>只讲玩法，不涉及任何「隐藏机制」的真名——书是给房主看的工具说明，
 * 普通玩家拿不到也没关系（它本来就在创造模式物品栏里）。
 */
public class StockGodGuideItem extends Item {
    public StockGodGuideItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            StockGodGuideBook.open();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("item.more_stock_loans.stock_god_guide.tip1")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.more_stock_loans.stock_god_guide.tip2")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
