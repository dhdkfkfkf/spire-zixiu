package zixiu.powers;

import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.powers.AbstractPower;
import zixiu.ZixiuMod;

/** 妄机的推演进度：观机/封演/逆演积累，破演按层数放大。 */
public class TuiYanPower extends AbstractPower {

    public static final String POWER_ID = ZixiuMod.makeID("TuiYan");

    public TuiYanPower(AbstractCreature owner, int amount) {
        this.name = "推演";
        this.ID = POWER_ID;
        this.owner = owner;
        this.amount = amount;
        this.type = PowerType.BUFF;
        this.isTurnBased = false;
        PowerIcons.apply(this, "Whole");
        updateDescription();
    }

    @Override
    public void updateDescription() {
        this.description = "破演伤害提高 " + this.amount * 2
                + "。玩家的出牌、能量与抽牌会推进推演。";
    }
}
