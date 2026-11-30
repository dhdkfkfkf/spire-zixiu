package zixiu.powers;

import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.powers.AbstractPower;
import zixiu.ZixiuMod;

/** 千锋的「锋势」：截锋被打掉时积累，破阵时转化为反击。 */
public class FengShiPower extends AbstractPower {

    public static final String POWER_ID = ZixiuMod.makeID("FengShi");

    public FengShiPower(AbstractCreature owner, int amount) {
        this.name = "锋势";
        this.ID = POWER_ID;
        this.owner = owner;
        this.amount = amount;
        this.type = PowerType.BUFF;
        this.isTurnBased = false;
        PowerIcons.apply(this, "Du");
        updateDescription();
    }

    @Override
    public void updateDescription() {
        this.description = "破阵伤害提高 " + this.amount * 3
                + "。截锋每被消耗一层，锋势 +1。";
    }
}
