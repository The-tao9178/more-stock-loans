package cn.blockforge.generated.morestockloans.client;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.lang.reflect.Method;

/**
 * 调用界面底座的受保护方法（{@code addRenderableWidget}/{@code rebuildWidgets}）。
 *
 * <p>这两个方法在 1.20.1 的 {@code Screen} 里是 {@code protected}，跨包直接调不到。
 * 这里用 Forge 自带的反射助手按 1.20.1 的 SRG 方法名调用（{@code m_142416_}/{@code m_232761_}），
 * 正式安装的客户端里原版方法就是这些名字；开发环境里助手会自动换算成可读名。
 */
public final class ScreenWidgetAccess {
    private static final Method ADD_WIDGET =
            ObfuscationReflectionHelper.findMethod(Screen.class, "m_142416_", GuiEventListener.class);
    private static final Method REBUILD_WIDGETS =
            ObfuscationReflectionHelper.findMethod(Screen.class, "m_232761_");

    private ScreenWidgetAccess() {
    }

    public static void add(Object screen, GuiEventListener widget) {
        invoke(ADD_WIDGET, screen, widget);
    }

    public static void rebuild(Object screen) {
        invoke(REBUILD_WIDGETS, screen);
    }

    private static void invoke(Method method, Object target, Object... args) {
        try {
            method.invoke(target, args);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("调用界面控件方法失败: " + method.getName(), exception);
        }
    }
}
