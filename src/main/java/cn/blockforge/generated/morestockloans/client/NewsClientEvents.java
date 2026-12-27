package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import cn.blockforge.generated.morestockloans.net.NewsChatColors;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * 客户端的两件小事：
 *
 * <ol>
 *   <li>收到聊天里的新闻公告时，把涨跌数字上的「占位色」换成玩家自己在设置里选的
 *       上涨 / 下跌色（见 {@link NewsChatColors}）。这是配对配色表改的，不是每帧轮询：</li>
 *   <li>离开世界时把上一局的股票名单、报价清空，免得两个存档串味。</li>
 * </ol>
 */
@Mod.EventBusSubscriber(modid = MoreStockLoans.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class NewsClientEvents {
    private NewsClientEvents() {
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        // 退出世界时顺手清缓存：清不干净最多是下一局先显示「—」，绝不能因此崩在退出的路上
        try {
            NewsClientState.reset();
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.warn("[更多炒股] 清空报纸缓存出错（不影响退出）", exception);
        }
        try {
            // 筛选条件也是上一局的（行业 id 可能是这个存档里根本没有的），一起清掉
            MarketFilter.reset();
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.warn("[更多炒股] 清空筛选条件出错（不影响退出）", exception);
        }
    }

    /**
     * 聊天公告里的涨跌数字换成本机玩家选的涨跌颜色。
     *
     * <p>只处理带占位色的那一段，普通聊天消息原样放回（不会多分配对象）。
     * 这里包着 try/catch：改颜色只是锦上添花，哪怕聊天组件结构变了，也绝不能让聊天框报错。
     */
    @SubscribeEvent
    public static void onChat(ClientChatReceivedEvent event) {
        try {
            Component original = event.getMessage();
            Component recolored = recolor(original);
            if (recolored != null && recolored != original) {
                event.setMessage(recolored);
            }
        } catch (RuntimeException exception) {
            MoreStockLoans.LOGGER.warn("[更多炒股] 同步聊天公告的涨跌颜色出错（消息照常显示）", exception);
        }
    }

    /** 递归把占位色换成当前上涨 / 下跌色；没有占位色就返回 null 表示「没改」。 */
    private static Component recolor(Component component) {
        if (component == null) {
            return null;
        }
        boolean changed = false;

        // 1. 翻译文本的参数里可能嵌着组件（比如「公司名 + 涨跌」这种）
        ComponentContents contents = component.getContents();
        if (contents instanceof TranslatableContents translatable) {
            Object[] args = translatable.getArgs();
            Object[] newArgs = args;
            for (int i = 0; i < args.length; i++) {
                if (args[i] instanceof Component child) {
                    Component replaced = recolor(child);
                    if (replaced != null && replaced != child) {
                        if (newArgs == args) {
                            newArgs = args.clone();
                        }
                        newArgs[i] = replaced;
                        changed = true;
                    }
                }
            }
            if (newArgs != args) {
                contents = new TranslatableContents(translatable.getKey(), translatable.getFallback(), newArgs);
            }
        }

        // 2. 这一段本身的颜色
        Style style = component.getStyle();
        Style newStyle = style;
        TextColor color = style.getColor();
        if (color != null) {
            int rgb = color.getValue();
            if (rgb == NewsChatColors.UP_PLACEHOLDER) {
                newStyle = style.withColor(TextColor.fromRgb(NewsColors.up() & 0xFFFFFF));
                changed = true;
            } else if (rgb == NewsChatColors.DOWN_PLACEHOLDER) {
                newStyle = style.withColor(TextColor.fromRgb(NewsColors.down() & 0xFFFFFF));
                changed = true;
            }
        }

        // 3. 子段（涨跌数字就是作为追加子段挂上来的）
        List<Component> siblings = component.getSiblings();
        List<Component> rebuilt = null;
        for (int i = 0; i < siblings.size(); i++) {
            Component child = siblings.get(i);
            Component replaced = recolor(child);
            if (replaced != null && replaced != child) {
                if (rebuilt == null) {
                    rebuilt = new ArrayList<>(siblings);
                }
                rebuilt.set(i, replaced);
                changed = true;
            }
        }

        if (!changed) {
            return null;
        }
        MutableComponent out = MutableComponent.create(contents);
        out.setStyle(newStyle);
        if (rebuilt != null) {
            for (Component sibling : rebuilt) {
                out.append(sibling);
            }
        } else {
            for (Component sibling : siblings) {
                out.append(sibling);
            }
        }
        return out;
    }
}
