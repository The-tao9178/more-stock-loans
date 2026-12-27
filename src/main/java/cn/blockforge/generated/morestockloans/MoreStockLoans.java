package cn.blockforge.generated.morestockloans;

import cn.blockforge.generated.morestockloans.logic.LoanRules;
import cn.blockforge.generated.morestockloans.net.ModNetworking;
import cn.blockforge.generated.morestockloans.registry.ModItems;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 「更多炒股：贷款系统」——共享证券交易所（shared_stock_exchange）的附属模组。
 *
 * <p>三条硬规矩，写在这里，后面所有代码都照它来：
 * <ol>
 *   <li><b>钱只有一本账。</b>现金的进出全部走主模组的钱包（等价交换的 EMC，或主模组自带的测试钱包），
 *       这里不另开现金账户。贷款只记「合同参数 + 还款进度」。</li>
 *   <li><b>不改主模组。</b>主模组的源码、jar、资源一个字节都不动；要在它的界面上补一句「(-欠款)」，
 *       用附属自己的 Mixin 在运行时挂上去。主模组照常从官方地址下载安装。</li>
 *   <li><b>没装主模组就不加载。</b>{@code META-INF/mods.toml} 里把 shared_stock_exchange 写成 required。</li>
 * </ol>
 *
 * <p>性能上的取舍：计息和扣款只在「游戏日变了」时跑一次（不是每 tick 算钱），
 * 每次结算只碰有贷款记录的玩家，而且只有在线玩家才扣现金；
 * 每份合同都记着「算到第几天、扣到第几天」，读档、重进、时间跳跃都不会同一天算两次。
 */
@Mod(MoreStockLoans.MOD_ID)
public final class MoreStockLoans {
    public static final String MOD_ID = "more_stock_loans";
    public static final String MAIN_MOD_ID = "shared_stock_exchange";
    public static final Logger LOGGER = LoggerFactory.getLogger("MoreStockLoans");

    public MoreStockLoans() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        // 两条游戏规则（删掉未成年退款 / 贷款抵押机制）在这里注册进游戏；
        // 新世界创建、老存档读档时都会带上默认值，游戏自带的 /gamerule 也能改
        LoanRules.bootstrap();
        ModItems.register(modBus);
        // 创造模式物品栏不再自己开一格：ModTabs 监听主模组的物品栏事件，把贷款终端塞进去
        ModNetworking.register();
    }
}
