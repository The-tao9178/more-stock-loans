package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.market.StockRoster;
import cn.blockforge.generated.sharedstockexchange.market.StockDefinition;
import cn.blockforge.generated.sharedstockexchange.market.Stocks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * 把主模组的股票表交给 {@link StockRoster} 接管，同时补上新公司的名字和查找。
 *
 * <p>三处注入：
 * <ul>
 *   <li>{@link Stocks#nameKey(String)}：主模组所有显示股票名的地方都经过它
 *       （交易列表、详情页、聊天公告、手机 App），八家老公司换成年报里的公司名，
 *       新公司直接返回它的名字；</li>
 *   <li>{@link Stocks#byId(String)}：主模组的买入、卖出、清仓都先按 id 查定义。
 *       新上市公司不在主模组写死的表里，这里补一条查找，交易就能照常走主模组的完整流程
 *       （扣钱、手续费、分红、公告一条不少）；</li>
 *   <li><b>静态初始化末尾</b>：把主模组写死的 8 家原始定义抄一份存进 {@code StockRoster}，
 *       然后把 {@code Stocks.ALL} 字段整体换成 {@code StockRoster} 的窗口列表。
 *       这样主模组的交易界面、手机界面、详情页都不用改一行，读到的就是「老公司 + 新公司」：
 *       交易界面打开时只露出 8 行一页（翻页由窗口偏移控制），其它界面看完整名单。</li>
 * </ul>
 *
 * <p>注入失败（主模组改名）也只是退回原来的 8 家静态表，不会崩游戏。
 */
@Mixin(value = Stocks.class, remap = false)
public abstract class StocksMixin {
    /** 主模组的静态股票列表；加 @Mutable 是为了在静态初始化末尾能把这个 final 字段换掉。 */
    @Shadow
    @Final
    @Mutable
    public static List<StockDefinition> ALL;

    @Inject(method = "<clinit>", at = @At("RETURN"))
    private static void moreStockLoans$takeOverRoster(CallbackInfo callback) {
        StockRoster.install(ALL);
        ALL = StockRoster.viewList();
    }

    @Inject(method = "nameKey", at = @At("HEAD"), cancellable = true)
    private static void moreStockLoans$companyName(String id, CallbackInfoReturnable<String> callback) {
        String key = Companies.nameKey(id);
        if (key != null) {
            callback.setReturnValue(key);
        }
    }

    @Inject(method = "byId", at = @At("HEAD"), cancellable = true)
    private static void moreStockLoans$dynamicById(String id, CallbackInfoReturnable<StockDefinition> callback) {
        // resolve：名单里没有的新公司会去服务器存档里补查一次，
        // 免得服务器刚起步、名单晚了一步时，买单被判成「没有这只股票」
        Companies.Info info = Companies.resolve(id);
        if (info != null && !info.flagship() && info.listed()) {
            callback.setReturnValue(info.definition());
        }
    }
}
