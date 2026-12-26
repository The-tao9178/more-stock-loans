package cn.blockforge.generated.morestockloans.item;

import cn.blockforge.generated.morestockloans.client.NewspaperScreen;
import cn.blockforge.generated.morestockloans.client.NewsClientState;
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
 * 股市热点报纸：拿在手上右键翻开。
 *
 * <p>报纸内容是全服共享的——上面登的是交易所里真实发生的事件、CEO 变动，
 * 不是每个玩家一份。所以物品本身不存数据，打开时向服务器要最新一期；
 * 更新了模组、换存档也不会出现「手里这份是旧的」这种问题。
 *
 * <p>没装 MCphone 也能用（桌面版报纸）；装了 MCphone 的话，手机「应用商店」里
 * 还能下载「股市热点」App，在手机里读同一份报纸。
 */
public class StockNewspaperItem extends Item {
    public StockNewspaperItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            NewspaperScreen.open();
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip,
                                TooltipFlag flag) {
        tooltip.add(Component.translatable("item.more_stock_loans.stock_newspaper.tip1")
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.more_stock_loans.stock_newspaper.tip2")
                .withStyle(ChatFormatting.DARK_GRAY));
        int badge = 0;
        try {
            badge = NewsClientState.badge();
        } catch (Throwable ignored) {
            // 没有客户端状态（理论上不会）就当 0，不影响物品提示
        }
        if (badge > 0) {
            tooltip.add(Component.translatable("item.more_stock_loans.stock_newspaper.tip_new", badge)
                    .withStyle(ChatFormatting.GOLD));
        } else {
            tooltip.add(Component.translatable("item.more_stock_loans.stock_newspaper.tip3")
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
