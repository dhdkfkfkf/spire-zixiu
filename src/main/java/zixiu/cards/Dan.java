package zixiu.cards;

import com.megacrit.cardcrawl.actions.common.DrawCardAction;
import com.megacrit.cardcrawl.actions.common.GainBlockAction;
import com.megacrit.cardcrawl.actions.common.GainEnergyAction;
import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.characters.AbstractPlayer;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.monsters.AbstractMonster;

/**
 * 胆：拿命换一口气。六点格挡、两张牌、两点能量，代价是永久少一段命。
 *
 * <p>最大生命值不够付代价时这张牌打不出去——否则一次减到 0 会直接把自己玩死。
 * 代价数值放在 magicNumber 里（4 → 升级 3），守卫与结算用的是同一个数。
 */
public class Dan extends ZixiuCard {

    public static final String ID = "Dan";
    public static final String GLYPH = "胆";

    public Dan() {
        super(ID, 1, CardType.SKILL, CardRarity.COMMON, CardTarget.SELF);
        this.exhaust = true;
        this.baseBlock = 6;
        this.baseMagicNumber = 4;
        this.magicNumber = 4;
    }

    @Override
    public boolean canUse(AbstractPlayer p, AbstractMonster m) {
        if (!super.canUse(p, m)) {
            return false;
        }
        // 打出后会永久失去 magicNumber 点最大生命；只剩这一点时不能打
        if (p.maxHealth <= this.magicNumber) {
            this.cantUseMessage = "最大生命值不足，不能打出。";
            return false;
        }
        return true;
    }

    @Override
    public void use(AbstractPlayer p, AbstractMonster m) {
        AbstractDungeon.actionManager.addToBottom(new GainBlockAction(p, p, this.block));
        AbstractDungeon.actionManager.addToBottom(new DrawCardAction(p, 2));
        AbstractDungeon.actionManager.addToBottom(new GainEnergyAction(2));
        p.decreaseMaxHealth(this.magicNumber);
    }

    @Override
    public AbstractCard makeCopy() {
        return new Dan();
    }

    @Override
    public void upgrade() {
        if (!this.upgraded) {
            upgradeName();
            upgradeBlock(3);
            // 代价 4 → 3，守卫门槛也跟着从 4 降到 3
            upgradeMagicNumber(-1);
        }
    }
}
