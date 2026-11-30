package zixiu.actions;

import com.badlogic.gdx.Gdx;
import com.megacrit.cardcrawl.actions.AbstractGameAction;
import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.cards.CardGroup;
import com.megacrit.cardcrawl.characters.AbstractPlayer;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.vfx.cardManip.ShowCardAndAddToHandEffect;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;

/**
 * 「丛」：查看抽牌堆顶若干张，挑 1 张置入手牌；若它和本回合上一张打出的牌同类型，再复制 1 张。
 *
 * <p>选牌用原版网格界面（和「未」同一条路，见 {@link PlayFromDrawPileAction}）。
 * 顶 N 张只是「打开一个临时组」，选完才真正从抽牌堆里移走被选中的那一张，其余原样留在堆顶。
 * 与「未」一样保留求解器握手：求解器填好选择后自己收口并关界面，避免两边互等。
 */
public class PickFromDrawPileTopAction extends AbstractGameAction {

    private static final Logger logger = LogManager.getLogger(PickFromDrawPileTopAction.class);

    /** 看几张。 */
    private final int count;
    /** 本回合上一张打出的牌类型；没有上一张时为 null。 */
    private final AbstractCard.CardType previousType;

    private boolean opened = false;
    /**
     * 当前选中的牌。界面开着时跟着界面刷新；界面关掉后冻结——
     * 有些流程会在关闭时清空 selectedCards，只能靠关闭前记下的这一笔。
     */
    private AbstractCard picked;
    private float filledSeconds;
    /** 兜底：选择填好之后过了这么久还没人收口，就自己收（防止两边互等卡死）。 */
    private static final float STUCK_TIMEOUT = 12.0F;

    public PickFromDrawPileTopAction(int count, AbstractCard.CardType previousType) {
        this.count = Math.max(1, count);
        this.previousType = previousType;
        this.actionType = ActionType.CARD_MANIPULATION;
        this.duration = Settings.ACTION_DUR_FAST;
    }

    @Override
    public void update() {
        AbstractPlayer player = AbstractDungeon.player;
        if (player == null) {
            this.isDone = true;
            return;
        }
        if (!this.opened) {
            CardGroup top = topCards(player, this.count);
            if (top.isEmpty()) {
                this.isDone = true;
                return;
            }
            // 开界面前先清掉上一次留下的选择，免得把旧牌当成这次选的
            AbstractDungeon.gridSelectScreen.selectedCards.clear();
            AbstractDungeon.gridSelectScreen.open(top, 1,
                    "选择一张牌置入手牌", false, false, true, false);
            this.opened = true;
            this.filledSeconds = 0.0F;
            logger.info("[zixiu] thicket open grid (count=" + this.count + ")");
            return;
        }
        if (AbstractDungeon.screen == AbstractDungeon.CurrentScreen.GRID) {
            // 界面还开着：跟着界面走，先不落地
            this.picked = AbstractDungeon.gridSelectScreen.selectedCards.isEmpty()
                    ? null
                    : AbstractDungeon.gridSelectScreen.selectedCards.get(0);
            if (this.picked == null) {
                this.filledSeconds = 0.0F;
                return;
            }
            this.filledSeconds += Gdx.graphics.getDeltaTime();

            boolean bySolver = zixiu.compat.PilotBridge.solverSelecting();
            boolean stuck = this.filledSeconds >= STUCK_TIMEOUT;
            if (bySolver || stuck) {
                // 自己收口：取走选择、关界面，下一帧走下面的落地逻辑
                logger.info("[zixiu] thicket consume selection ("
                        + (bySolver ? "solver" : "stuck-timeout") + ") "
                        + this.picked.cardID + " after " + this.filledSeconds + "s");
                AbstractDungeon.gridSelectScreen.selectedCards.clear();
                zixiu.compat.PilotBridge.setSolverSelecting(false);
                this.filledSeconds = 0.0F;
                AbstractDungeon.closeCurrentScreen();
                return;
            }
            return;
        }
        if (this.picked == null && !AbstractDungeon.gridSelectScreen.selectedCards.isEmpty()) {
            // 兜底：填选和关界面挤在同一帧时，上一帧没来得及记
            this.picked = AbstractDungeon.gridSelectScreen.selectedCards.get(0);
        }
        if (this.picked == null) {
            // 没选过就关了：当作取消，什么都不拿
            this.isDone = true;
            return;
        }
        AbstractDungeon.gridSelectScreen.selectedCards.clear();
        logger.info("[zixiu] thicket pick " + this.picked.cardID
                + " previousType=" + this.previousType);
        deliver(player, this.picked);
        this.isDone = true;
    }

    /** 抽牌堆顶 N 张（顶 = group 末尾），放进临时组给网格界面显示。 */
    private CardGroup topCards(AbstractPlayer player, int n) {
        ArrayList<AbstractCard> pile = player.drawPile.group;
        CardGroup top = new CardGroup(CardGroup.CardGroupType.UNSPECIFIED);
        int start = Math.max(0, pile.size() - n);
        // 倒着取，让堆顶那张排在网格第一格
        for (int i = pile.size() - 1; i >= start; i--) {
            top.addToBottom(pile.get(i));
        }
        return top;
    }

    private void deliver(AbstractPlayer player, AbstractCard card) {
        player.drawPile.removeCard(card);
        insertToHand(card);
        if (shouldCopy(card)) {
            logger.info("[zixiu] thicket copy " + card.cardID + " type=" + card.type);
            insertToHand(card.makeStatEquivalentCopy());
        }
    }

    /** 只认攻击 / 技能 / 能力这三种类型；状态牌、诅咒牌不做复制。 */
    private boolean shouldCopy(AbstractCard card) {
        if (this.previousType == null || card.type != this.previousType) {
            return false;
        }
        return card.type == AbstractCard.CardType.ATTACK
                || card.type == AbstractCard.CardType.SKILL
                || card.type == AbstractCard.CardType.POWER;
    }

    private void insertToHand(AbstractCard card) {
        AbstractDungeon.effectList.add(new ShowCardAndAddToHandEffect(
                card, (float) Settings.WIDTH / 2.0F, (float) Settings.HEIGHT / 2.0F));
    }
}
