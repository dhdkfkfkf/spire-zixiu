package zixiu.powers;

import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.powers.AbstractPower;
import zixiu.ZixiuMod;

/** 蚀骨的「劫」：玩家施加的持续伤害被 Boss 记下，归劫时转化为攻击。 */
public class HuaJiePower extends AbstractPower {

    public static final String POWER_ID = ZixiuMod.makeID("HuaJie");

    public HuaJiePower(AbstractCreature owner, int amount) {
        this.name = "劫";
        this.ID = POWER_ID;
        this.owner = owner;
        this.amount = amount;
        this.type = PowerType.BUFF;
        this.isTurnBased = false;
        PowerIcons.apply(this, "Yanling");
        updateDescription();
    }

    @Override
    public void updateDescription() {
        this.description = "归劫伤害提高 " + this.amount * 2
                + "。持续伤害会积累劫；化劫会消耗部分劫。";
    }
}
