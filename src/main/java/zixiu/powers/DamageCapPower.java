package zixiu.powers;

import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.powers.AbstractPower;
import zixiu.ZixiuMod;

/** 心魔的旧稿护体：每回合最多失去的生命值，防止被一两回合爆发秒杀。 */
public class DamageCapPower extends AbstractPower {

    public static final String POWER_ID = ZixiuMod.makeID("DamageCap");

    public DamageCapPower(AbstractCreature owner, int amount) {
        this.name = "旧稿护体";
        this.ID = POWER_ID;
        this.owner = owner;
        this.amount = amount;
        this.type = PowerType.BUFF;
        this.isTurnBased = true;
        PowerIcons.apply(this, "Sen");
        updateDescription();
    }

    @Override
    public void updateDescription() {
        this.description = "每回合最多失去 " + this.amount + " 点生命。";
    }
}
