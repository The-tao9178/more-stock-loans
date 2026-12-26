package cn.blockforge.generated.morestockloans.item;

import cn.blockforge.generated.morestockloans.client.LoanScreen;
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
 * 贷款终端：工作台合出来，拿在手上右键打开贷款系统。
 *
 * <p>为什么做成物品：需求里说「做进一个在工作台合成的贷款系统中或做进 mcphone 里」。
 * 做成物品最省事——不依赖手机界面，单人、联机、没装 MCphone 都能用；
 * 装了 MCphone 的话，手机主屏上还会额外多一个「贷款」App，两个入口看到的是同一份数据。
 */
public class LoanTerminalItem extends Item {
    public LoanTerminalItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            LoanScreen.open();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.more_stock_loans.loan_terminal.tip1")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.more_stock_loans.loan_terminal.tip2")
                .withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("item.more_stock_loans.loan_terminal.tip3")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
