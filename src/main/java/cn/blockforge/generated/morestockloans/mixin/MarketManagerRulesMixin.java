package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.logic.LoanRules;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 游戏规则「删掉未成年退款」的实际执行点，不改主模组源码。
 *
 * <p>主模组有三个地方会走到退款：设置页按钮、{@code /stock refund}、以及「欠债时点一下退款」的浅层入口，
 * 最后都落在 {@link MarketManager#refund}。所以只要在这里拦一道，三条路一起关掉，
 * 不需要分别去改界面和命令。
 *
 * <p>没开这条规则（默认）时，这里什么都不做，主模组的行为和原来一模一样。
 */
@Mixin(value = MarketManager.class, remap = false)
public abstract class MarketManagerRulesMixin {
    @Inject(method = "refund", at = @At("HEAD"), cancellable = true)
    private static void moreStockLoans$blockRefund(ServerPlayer player, CallbackInfoReturnable<Component> callback) {
        MinecraftServer server = player == null ? null : player.getServer();
        if (server == null || !LoanRules.refundDisabled(server)) {
            return;
        }
        callback.setReturnValue(Component.translatable("message.more_stock_loans.chat.refund_disabled")
                .withStyle(ChatFormatting.RED));
    }
}
