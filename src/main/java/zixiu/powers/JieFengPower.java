package zixiu.powers;

import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.powers.AbstractPower;
import zixiu.ZixiuMod;

/** 千锋的截锋层数：每层挡下一次直接攻击的部分伤害；耗尽后进入破绽。 */
public class JieFengPower extends AbstractPower {

    public static final String POWER_ID = ZixiuMod.makeID("JieFeng");

    public JieFengPower(AbstractCreature owner, int amount) {
        this.name = "截锋";
        this.ID = POWER_ID;
        this.owner = owner;
        this.amount = amount;
        this.type = PowerType.BUFF;
        this.isTurnBased = false;
        PowerIcons.apply(this, "Immortal");
        updateDescription();
    }

    @Override
    public void updateDescription() {
        this.description = "每层抵消一次攻击的 4 点伤害；层数耗尽时陷入破绽。";
    }
}
