package cn.blockforge.generated.morestockloans.data;

import net.minecraft.nbt.CompoundTag;

/**
 * 房主/管理员把某一家银行的规则改成了什么。
 *
 * <p>这只是一份「覆盖值」，不是新的一套规则：数据包里的 json 仍然是默认值，
 * 删掉这份覆盖、或者点「恢复默认」，银行就回到 json 写的那个样子。
 * 存的只有可调的那几项（日息、期限、罚息、宽限、额度上限），
 * 还款方式、能否逾期强平这些「本质」不开放给玩家改。
 *
 * <p>所有数字在被写进来之前都会经过 {@link BankRules#clamp}，
 * 所以存档里躺着的永远是「系统允许范围内」的数，读档时不用再夹一遍。
 */
public record BankOverride(double ratePerDay, int termDays, double lateRatePerDay, int graceDays,
                           long maxAmount) {

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("rate", this.ratePerDay);
        tag.putInt("term", this.termDays);
        tag.putDouble("late", this.lateRatePerDay);
        tag.putInt("grace", this.graceDays);
        tag.putLong("max", this.maxAmount);
        return tag;
    }

    public static BankOverride load(CompoundTag tag) {
        return new BankOverride(tag.getDouble("rate"), tag.getInt("term"),
                tag.getDouble("late"), tag.getInt("grace"), tag.getLong("max"));
    }
}
