package cn.blockforge.generated.morestockloans.mixin;

import cn.blockforge.generated.morestockloans.client.LoanBalanceText;
import cn.blockforge.generated.morestockloans.client.LoanClientState;
import cn.blockforge.generated.morestockloans.logic.LoanRules;
import cn.blockforge.generated.sharedstockexchange.client.SettingsScreen;
import cn.blockforge.generated.sharedstockexchange.client.UiTheme;
import cn.blockforge.generated.sharedstockexchange.market.MarketFormat;
import cn.blockforge.generated.sharedstockexchange.net.MarketSnapshotPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.client.gui.components.Button;

/**
 * 主模组设置页上的两件事，都在运行时织进去，不改主模组源码：
 *
 * <ol>
 *   <li><b>把「负债系统」那一行整个拿掉</b>：装了贷款附属以后，欠钱只来自贷款（到期扣款扣成负数），
 *       「买股票可以透支」的开关已经没有意义，{@code MarketManagerMixin} 也一直把它按在「关」上。
 *       留着那个点了没反应的开关只会让人以为坏了，所以这里把按钮藏起来、把标签也跳过不画，
 *       腾出来的那一行正好用来显示「余额：1000 (-500)」。</li>
 *   <li><b>在那一行显示余额 / 欠款</b>：显示规则还是 {@link LoanBalanceText} 那一套，
 *       和主交易界面、贷款界面完全一致；不欠钱的时候不显示一个空的数字，
 *       而是说明一句「负债开关已由贷款系统接管」，玩家不会以为开关不见了是 bug。</li>
 * </ol>
 *
 * <p>性能：这段注入每帧都会跑，所以只在「现金或欠款真的变了」时才重新翻译、重新拼字符串。
 * 平时每帧只是拿缓存好的一行字画一下，不产生新的对象。
 *
 * <p>注入没匹配上时（比如主模组改了方法名）{@code injectors.defaultRequire} 是 0，游戏不会崩，
 * 只是设置页上那个开关会重新出现——不影响贷款本身能不能用。
 * <p>注入名说明：1.20.1 正式客户端里原版 {@code init()} 会被混淆成 {@code m_7856_}，所以这里直接写正式名并关掉自动重映射。
 */
@Mixin(SettingsScreen.class)
public abstract class SettingsScreenMixin {
    @Shadow(remap = false)
    private Button debtButton;

    @Shadow(remap = false)
    private Button refundButton;

    @Unique
    private long moreStockLoans$lastCash = Long.MIN_VALUE;

    @Unique
    private long moreStockLoans$lastDebt = Long.MIN_VALUE;

    @Unique
    private String moreStockLoans$debtLine;

    @Unique
    private boolean moreStockLoans$debtShown;

    /** 主模组 init() 刚把那个开关建出来，紧接着就把它藏掉：看不见、点不到、也不会被 narrated。 */
    @Inject(method = "m_7856_()V", at = @At("TAIL"), remap = false)
    private void moreStockLoans$hideDebtToggle(CallbackInfo callback) {
        if (this.debtButton != null) {
            this.debtButton.visible = false;
            this.debtButton.active = false;
        }
        this.moreStockLoans$syncRefundButton();
    }

    /** 规则 loanDisableRefund 开着时，设置页的「未成年退款」按钮直接不显示（点了也没用）。 */
    @Unique
    private void moreStockLoans$syncRefundButton() {
        if (this.refundButton == null) {
            return;
        }
        boolean disabled = moreStockLoans$refundDisabledClient();
        this.refundButton.visible = !disabled;
        this.refundButton.active = !disabled;
    }

    @Unique
    private static boolean moreStockLoans$refundDisabledClient() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null && LoanRules.refundDisabled(minecraft.level.getGameRules());
    }

    /**
     * 主模组在设置页上把「负债系统」这几个字画出来的时候，这里直接拦掉。
     *
     * <p>判断用「语言键是不是 settings_debt」而不是「第几个 drawString」：
     * 主模组以后在设置页上加一行字，这里也不会误删别人的文字。
     */
    @Redirect(method = "drawGameSettings",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphics;m_280614_(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"),
            remap = false)
    private int moreStockLoans$skipDebtLabel(GuiGraphics graphics, Font font, Component text,
                                             int x, int y, int color, boolean shadow) {
        if (moreStockLoans$isDebtLabel(text)) {
            return 0;
        }
        return graphics.drawString(font, text, x, y, color, shadow);
    }

    @Unique
    private static boolean moreStockLoans$isDebtLabel(Component text) {
        return text != null
                && text.getContents() instanceof TranslatableContents contents
                && "gui.shared_stock_exchange.settings_debt".equals(contents.getKey());
    }

    /** 原来开关那一行，现在用来显示「余额 (-欠款)」或一句说明。 */
    @Inject(method = "drawGameSettings", at = @At("TAIL"), remap = false)
    private void moreStockLoans$drawDebt(GuiGraphics graphics, UiTheme.Palette palette,
                                         MarketSnapshotPayload snapshot, CallbackInfo callback) {
        // 规则可能在界面开着的时候被改（/loans rules refund off）：每帧对一下按钮状态
        this.moreStockLoans$syncRefundButton();
        long cash = snapshot == null ? LoanClientState.cash() : snapshot.balance();
        long debt = LoanClientState.debt();
        boolean hasDebt = debt > 0L || cash < 0L;
        if (this.moreStockLoans$debtLine == null
                || cash != this.moreStockLoans$lastCash
                || debt != this.moreStockLoans$lastDebt
                || hasDebt != this.moreStockLoans$debtShown) {
            Font font = Minecraft.getInstance().font;
            String text = hasDebt
                    ? LoanBalanceText.decorate(Component.translatable(
                            "gui.more_stock_loans.settings_debt",
                            MarketFormat.emc((double) cash)), cash, debt).getString()
                    : Component.translatable("gui.more_stock_loans.settings_debt_removed").getString();
            this.moreStockLoans$debtLine = font.plainSubstrByWidth(text, 186);
            this.moreStockLoans$lastCash = cash;
            this.moreStockLoans$lastDebt = debt;
            this.moreStockLoans$debtShown = hasDebt;
        }
        int color = hasDebt ? 0xFFFF5555 : palette.dim();
        graphics.drawString(Minecraft.getInstance().font, this.moreStockLoans$debtLine, 10, 50, color, false);
    }
}
