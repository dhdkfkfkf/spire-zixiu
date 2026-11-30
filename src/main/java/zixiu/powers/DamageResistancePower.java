package zixiu.powers;

import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.powers.AbstractPower;
import zixiu.ZixiuMod;

/** 心魔的全局伤害抗性：实际减免在 HeartmindMonster.damage 里结算。 */
public class DamageResistancePower extends AbstractPower {

    public static final String POWER_ID = ZixiuMod.makeID("DamageResistance");

    public DamageResistancePower(AbstractCreature owner, int percent) {
        this.name = "旧稿残墨";
        this.ID = POWER_ID;
        this.owner = owner;
        this.amount = percent;
        this.type = PowerType.BUFF;
        this.isTurnBased = false;
        PowerIcons.apply(this, "Immortal");
        updateDescription();
    }

    @Override
    public void updateDescription() {
        this.description = "受到的直接伤害降低 " + this.amount + "%。";
    }
}
