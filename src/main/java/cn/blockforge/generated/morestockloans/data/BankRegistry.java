package cn.blockforge.generated.morestockloans.data;

import cn.blockforge.generated.morestockloans.MoreStockLoans;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 所有银行的规则表，来自数据包：{@code data/<命名空间>/loans/banks/*.json}。
 *
 * <p>每次进服（以及 /reload）都会重新扫一遍，所以改 json 不用重启游戏。
 * 扫描结果按 id 排序存成只读快照，别的代码拿到的永远是稳定顺序，界面上不会跳来跳去。
 */
public final class BankRegistry extends SimpleJsonResourceReloadListener {
    public static final String DIRECTORY = "loans/banks";
    private static final Gson GSON = new Gson();

    private static volatile List<BankDefinition> banks = List.of();
    private static volatile Map<String, BankDefinition> byId = Map.of();

    public BankRegistry() {
        super(GSON, DIRECTORY);
    }

    /** 当前所有银行（按 id 排序的快照）。 */
    public static List<BankDefinition> all() {
        return banks;
    }

    public static BankDefinition byId(String id) {
        return id == null ? null : byId.get(id);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, BankDefinition> parsed = new LinkedHashMap<>();
        for (Map.Entry<ResourceLocation, JsonElement> entry : files.entrySet()) {
            ResourceLocation location = entry.getKey();
            try {
                JsonElement element = entry.getValue();
                if (element == null || !element.isJsonObject()) {
                    MoreStockLoans.LOGGER.warn("[更多炒股] 银行 {} 不是 json 对象，跳过", location);
                    continue;
                }
                JsonObject json = element.getAsJsonObject();
                // 文件名就是银行 id（同名的两个数据包，后读到的覆盖前面的）
                String id = location.getPath();
                int slash = id.lastIndexOf('/');
                if (slash >= 0) {
                    id = id.substring(slash + 1);
                }
                parsed.put(id, BankDefinition.fromJson(id, json));
            } catch (RuntimeException exception) {
                MoreStockLoans.LOGGER.warn("[更多炒股] 银行 {} 读不出来：{}", location, exception.toString());
            }
        }
        List<BankDefinition> list = new ArrayList<>(parsed.values());
        list.sort(Comparator.comparing(BankDefinition::id));
        banks = List.copyOf(list);
        byId = Map.copyOf(parsed);
        MoreStockLoans.LOGGER.info("[更多炒股] 读到 {} 家银行：{}", list.size(), parsed.keySet());
    }
}
