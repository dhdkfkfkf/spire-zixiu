package zixiu.cards;

import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.characters.AbstractPlayer;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import zixiu.actions.PickFromDrawPileTopAction;

import java.util.ArrayList;

/**
 * 丛：扒开一丛草，从牌堆顶挑一张。挑到和上一张同类型的，就再多拿一张。
 *
 * <p>「上一张」取本回合出牌记录里除自己以外最近的一张；没有上一张时只拿一张。
 */
public class Thicket extends ZixiuCard {

    public static final String ID = "Thicket";
    public static final String GLYPH = "丛";

    public Thicket() {
        super(ID, 1, CardType.SKILL, CardRarity.UNCOMMON, CardTarget.SELF);
        this.exhaust = true;
        this.baseMagicNumber = 3;
        this.magicNumber = 3;
    }

    @Override
    public void use(AbstractPlayer p, AbstractMonster m) {
        AbstractDungeon.actionManager.addToBottom(
                new PickFromDrawPileTopAction(this.magicNumber, previousPlayedType()));
    }

    /** 本回合上一张打出的牌类型。跳过自己，避免把「丛」本身当成上一张。 */
    private AbstractCard.CardType previousPlayedType() {
        if (AbstractDungeon.actionManager == null) {
            return null;
        }
        ArrayList<AbstractCard> played = AbstractDungeon.actionManager.cardsPlayedThisTurn;
        for (int i = played.size() - 1; i >= 0; i--) {
            AbstractCard card = played.get(i);
            if (card != this) {
                return card.type;
            }
        }
        return null;
    }

    @Override
    public AbstractCard makeCopy() {
        return new Thicket();
    }

    @Override
    public void upgrade() {
        if (!this.upgraded) {
            upgradeName();
            // 看 3 张 → 看 4 张；费用与消耗不变
            upgradeMagicNumber(1);
        }
    }
}
