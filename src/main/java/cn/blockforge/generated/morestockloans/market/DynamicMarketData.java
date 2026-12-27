package cn.blockforge.generated.morestockloans.market;

/**
 * 给主模组的行情存档补上「动态上市公司」的能力。
 *
 * <p>主模组的 {@code MarketData} 只给八只写死的股票建资金池，而且读档时会跳过
 * 「不在初始表里」的 id。这个接口由 Mixin（{@code MarketDataDynamicMixin}）实现，
 * 让附属模组可以：
 * <ul>
 *   <li>给新上市的公司建资金池 / 股份池；</li>
 *   <li>退市时按最后价格给股东清偿（钱从公司自己的资金池里出，不够就按比例分），
 *       再把这只股票的池子、走势、持仓记录一起清掉；</li>
 *   <li>读档时把新公司上次存下的池子和走势接回来。</li>
 * </ul>
 *
 * <p>方法名带 {@code moreStockLoans$} 前缀，避免和主模组以后新增的方法重名。
 */
public interface DynamicMarketData {
    /** 给一家新公司建资金池。{@code emcPool / sharePool} 就是初始价格。 */
    void moreStockLoans$listStock(String stockId, double emcPool, double sharePool);

    /**
     * 退市：按「最后价格 × multiplier」给所有股东清偿，钱从公司资金池里扣，
     * 池子不够就按比例分。清偿款进玩家的「待领分红」，上线自动到账。
     *
     * @return 实际赔付出去的总金额
     */
    long moreStockLoans$delistStock(String stockId, double multiplier);

    /** 读档用：把上次存下的资金池直接装回来（不重建初始值）。 */
    void moreStockLoans$restoreStock(String stockId, double emcPool, double sharePool);

    /** 读档用：把上次存下的价格走势接回来。 */
    void moreStockLoans$restoreHistory(String stockId, java.util.List<Double> prices);
}
