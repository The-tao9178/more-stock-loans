package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.market.PlayerActivityNews;
import cn.blockforge.generated.sharedstockexchange.market.MarketManager;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 交易前后各拦一下，把「玩家这笔交易到底成交了多少」交给 {@link PlayerActivityNews}。
 *
 * <p>为什么不直接看返回的消息：主模组成交和失败都返回一串文字，解析文字很脆；
 * 比一比「交易前后的持仓差」最实在——没成交时差就是 0，绝不会把失败的单子写成新闻。
 *
 * <p>只在 {@code trade} 这一个入口拦：界面买卖、命令买卖、手机 App 买卖最后都走这里。
 */
@Mixin(value = MarketManager.class, remap = false)
public abstract class MarketManagerTradeMixin {
    @Inject(method = "trade", at = @At("HEAD"))
    private static void moreStockLoans$beforeTrade(ServerPlayer player, String stockId, int shares,
                                                   boolean buying,
                                                   CallbackInfoReturnable<Component> callback) {
        PlayerActivityNews.before(player, stockId, buying);
    }

    @Inject(method = "trade", at = @At("RETURN"))
    private static void moreStockLoans$afterTrade(ServerPlayer player, String stockId, int shares,
                                                  boolean buying,
                                                  CallbackInfoReturnable<Component> callback) {
        PlayerActivityNews.after(player);
    }
}
