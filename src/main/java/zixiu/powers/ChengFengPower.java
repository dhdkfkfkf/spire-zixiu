package zixiu.powers;

import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.powers.AbstractPower;
import zixiu.ZixiuMod;

/** 断锋的承锋层数：只做显示，实际增益在 HeartmindMonster 的反斩/破锋里结算。 */
public class ChengFengPower extends AbstractPower {

    public static final String POWER_ID = ZixiuMod.makeID("ChengFeng");

    public ChengFengPower(AbstractCreature owner, int amount) {
        this.name = "承锋";
        this.ID = POWER_ID;
        this.owner = owner;
        this.amount = amount;
        this.type = PowerType.BUFF;
        this.isTurnBased = false;
        PowerIcons.apply(this, "Sky");
        updateDescription();
    }

    @Override
    public void updateDescription() {
        this.description = "反斩与破锋的伤害提高 " + this.amount * 3
                + "。打出高额单次攻击时积累；反击后清空。";
    }
}
