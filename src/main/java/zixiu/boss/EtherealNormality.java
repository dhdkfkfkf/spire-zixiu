package zixiu.boss;

import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.cards.curses.Normality;

/**
 * 只持续一回合的凡庸：置入手牌后限制本回合最多打出 3 张牌，回合结束因虚无消耗。
 * 用来打断一两回合的成熟引擎，但不会永久污染牌组。
 */
public class EtherealNormality extends Normality {

    public EtherealNormality() {
        super();
        this.isEthereal = true;
    }

    @Override
    public AbstractCard makeCopy() {
        EtherealNormality copy = new EtherealNormality();
        copy.isEthereal = true;
        return copy;
    }
}
