package cn.blockforge.generated.morestockloans.market;

/**
 * 报纸上的一条新闻（服务器存档里的原始记录）。
 *
 * <p>只存「哪家公司 / 哪个板块、哪条事件、涨跌多少、第几天」，正文由客户端用语言文件现场组装，
 * 所以存档很小、换语言也能跟着变。
 *
 * <p>{@code companyId} 为空、{@code sectorId} 不为空 → 板块新闻；两个都为空 →
 * 全市场新闻；{@code companyId} 不为空 → 单家公司新闻。
 * {@code chainFrom} 非空表示这是某条新闻的后续报道，报纸上会打上「追踪」标记。
 *
 * @param id         这条稿子的永久编号（单调递增）：玩家「删掉自己那份报纸记录」时按它记，
 *                   不会因为上面又来了新新闻、下标整体前移而删错一条
 * @param tick       发生时的游戏时间（只用来排序/展示）
 * @param day        发生时的游戏日
 * @param companyId  股票 id；板块/全市场事件是空串
 * @param eventId    事件 id（对应语言文件里的正文）
 * @param percent    对股价的冲击，带正负号（0.06 = 涨 6%）
 * @param marketWide 是不是全市场事件
 * @param chainFrom  触发它的上一条事件 id；不是连锁就是空串
 * @param ceoBefore  事件前的 CEO（没变化就是空串）
 * @param ceoAfter   事件后的 CEO；空串表示这条新闻没有让这家公司换 CEO
 * @param sectorId   板块 id；单家公司新闻和全市场新闻都是空串
 * @param actor      新闻里的「当事人」：玩家名（某股迎来巨股东）、学者名、巨头公司名……；
 *                   没有具体人物时是空串。只用来在报纸上补一句「当事人：XXX」，不影响股价逻辑
 */
public record NewsItem(long id, long tick, int day, String companyId, String eventId, double percent,
                       boolean marketWide, String chainFrom, String ceoBefore, String ceoAfter,
                       String sectorId, String actor) {

    /** 还没编号的稿子：调用方只写内容，编号由 {@link NewsData#addItem} 统一发。 */
    public NewsItem(long tick, int day, String companyId, String eventId, double percent,
                    boolean marketWide, String chainFrom, String ceoBefore, String ceoAfter,
                    String sectorId) {
        this(0L, tick, day, companyId, eventId, percent, marketWide, chainFrom, ceoBefore, ceoAfter,
                sectorId, "");
    }

    /** 带当事人的稿子（玩家活动、学者表态、巨头点名这一类）。 */
    public NewsItem(long tick, int day, String companyId, String eventId, double percent,
                    boolean marketWide, String chainFrom, String ceoBefore, String ceoAfter,
                    String sectorId, String actor) {
        this(0L, tick, day, companyId, eventId, percent, marketWide, chainFrom, ceoBefore, ceoAfter,
                sectorId, actor == null ? "" : actor);
    }

    /** 补一个编号（记录不可变，所以复制一份回去）。 */
    public NewsItem withId(long newId) {
        return new NewsItem(newId, this.tick, this.day, this.companyId, this.eventId, this.percent,
                this.marketWide, this.chainFrom, this.ceoBefore, this.ceoAfter, this.sectorId,
                this.actor);
    }

    /** 这条新闻写的是不是一个板块（而不是单家公司）。 */
    public boolean sectorWide() {
        return !this.marketWide && (this.companyId == null || this.companyId.isEmpty())
                && this.sectorId != null && !this.sectorId.isEmpty();
    }
}
