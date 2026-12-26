package cn.blockforge.generated.morestockloans.client;

import cn.blockforge.generated.morestockloans.market.Companies;
import cn.blockforge.generated.morestockloans.net.NewsSnapshotPayload;

import java.util.ArrayList;
import java.util.List;

/**
 * 客户端手里最近一份「股市热点」快照。
 *
 * <p>报纸界面、手机里的新闻 App、股票详情页的 CEO 那一行都只读这一份数据，
 * 保证「CEO 是谁」「今天有什么新闻」到处显示的是同一份。
 *
 * <p>{@link #revision()} 是自增号：界面靠它判断要不要重算缓存文字；
 * {@link #badge()} 是「从上次点开手机 App 到现在又出了几期」，给手机图标上的小红点用。
 */
public final class NewsClientState {
    private static volatile NewsSnapshotPayload snapshot;
    private static volatile long revision;
    /** 上次点开报纸/App 时看到的期号；-1 表示这次进世界还没看过。 */
    private static volatile int seenIssue = -1;

    private NewsClientState() {
    }

    public static void update(NewsSnapshotPayload payload) {
        if (payload == null) {
            return;
        }
        if (payload.equals(snapshot)) {
            return;
        }
        snapshot = payload;
        revision = revision + 1L;
        // 名单跟着报纸一起下来：新公司上市/退市，界面上的公司列表、图标、行情行数都靠它
        applyRoster(payload);
        // 刚进世界收到的第一份不算「新消息」，别一上线就亮红点；
        // 换到另一个存档时，新存档的期号可能比上个存档小，也要把已读期号退回去
        if (seenIssue < 0 || payload.issue() < seenIssue) {
            seenIssue = payload.issue();
        }
    }

    public static NewsSnapshotPayload snapshot() {
        return snapshot;
    }

    public static long revision() {
        return revision;
    }

    /**
     * 服务器有没有开着测试模式。
     *
     * <p>没开时公司档案里根本没有「实力值」这个数字（服务器填的是 -1），
     * 所以界面上想显示隐藏评级也无从显示——这道开关在服务器那边，客户端改不了。
     */
    public static boolean testMode() {
        NewsSnapshotPayload current = snapshot;
        return current != null && current.testMode();
    }

    /** 自定义模式开没开（测试模式打开时才可能为真）：开了解可以直接在报纸界面操作公司。 */
    public static boolean customMode() {
        NewsSnapshotPayload current = snapshot;
        return current != null && current.testMode() && current.customMode();
    }

    /** 服务器现在的事件刷新间隔（秒）。 */
    public static int eventIntervalSeconds() {
        NewsSnapshotPayload current = snapshot;
        return current == null ? 75 : current.eventIntervalSeconds();
    }

    /** 这条新闻玩家自己删掉了没有（删的只是他自己那份，别人照常看得到）。 */
    public static boolean hidden(long itemId) {
        return NewsArchive.hidden(itemId);
    }

    /** 当前还没被玩家删掉的新闻条数。 */
    public static int visibleCount() {
        NewsSnapshotPayload current = snapshot;
        if (current == null) {
            return 0;
        }
        int count = 0;
        for (NewsSnapshotPayload.ItemView item : current.items()) {
            if (!NewsArchive.hidden(item.id())) {
                count++;
            }
        }
        return count;
    }

    /** 手机图标上的红点数量：最多显示到 9，避免图标上挂一大串数字。 */
    public static int badge() {
        NewsSnapshotPayload current = snapshot;
        if (current == null || seenIssue < 0) {
            return 0;
        }
        int count = current.issue() - seenIssue;
        return count <= 0 ? 0 : Math.min(count, 9);
    }

    /** 玩家点开报纸/新闻 App：把当前期号记成已读。 */
    public static void markSeen() {
        NewsSnapshotPayload current = snapshot;
        if (current != null) {
            seenIssue = current.issue();
        }
    }

    /** 把服务器同步的公司名单交给 {@link Companies}，界面和股票定义都读那一份。 */
    private static void applyRoster(NewsSnapshotPayload payload) {
        List<Companies.Info> roster = new ArrayList<>();
        for (NewsSnapshotPayload.CompanyView view : payload.companies()) {
            if (view.stockId().isEmpty()) {
                continue;
            }
            roster.add(new Companies.Info(view.stockId(), view.name(), view.symbol(), view.sectorId(),
                    view.listed(), false, view.basePrice(), view.totalShares(), view.itemId(),
                    view.logoStyle()));
        }
        if (!roster.isEmpty()) {
            Companies.replaceRoster(roster);
        }
    }

    /** 退出世界：名单和报价都清掉，回到主菜单不会还挂着上一局的股票。 */
    public static void reset() {
        snapshot = null;
        seenIssue = -1;
        revision = revision + 1L;
        Companies.resetRoster();
        BoardClientState.reset();
        // 「我删掉的旧报纸」是按玩家 UUID 存的：换人（换存档/换账号）要重新读一份
        NewsArchive.reset();
    }

    public static NewsSnapshotPayload.CompanyView company(String stockId) {
        NewsSnapshotPayload current = snapshot;
        return current == null || stockId == null ? null : current.companyOf(stockId);
    }

    /** 这只股票最近一条新闻；没有返回 null。 */
    public static NewsSnapshotPayload.ItemView latestNews(String stockId) {
        NewsSnapshotPayload current = snapshot;
        if (current == null || stockId == null) {
            return null;
        }
        int index = current.latestIndexOf(stockId);
        return index < 0 ? null : current.items().get(index);
    }
}
