package zixiu.boss;

import com.megacrit.cardcrawl.actions.AbstractGameAction;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import zixiu.character.ZixiuCharacter;

/**
 * 半血觉醒的短演出：0.8 秒内锁玩家输入、同步换装/换背景，结束时重掷意图。
 * 60%（改写）与 30%（妄造）各触发一次。
 *
 * <p>它是一个普通 action，action 队列会自然挡住敌方回合；输入锁挂在玩家实例上，
 * 求解器沙盒克隆玩家时不会把真实玩家锁死。阶段本身仍由 HP 推导，不依赖这个 action。
 */
public class HeartmindAwakening extends AbstractGameAction {

    private static final float DURATION = 0.8F;

    private final HeartmindMonster boss;
    private final int stage;
    private boolean started;

    public HeartmindAwakening(HeartmindMonster boss, int stage) {
        this.boss = boss;
        this.stage = stage;
        this.actionType = ActionType.SPECIAL;
        this.duration = DURATION;
    }

    @Override
    public void update() {
        if (!this.started) {
            this.started = true;
            this.boss.beginAwakening(this.stage);
            this.boss.sayAwakening(this.stage);
            lock(true);
        }
        tickDuration();
        if (this.isDone) {
            lock(false);
            this.boss.finishAwakening(this.stage);
        }
    }

    private static void lock(boolean value) {
        if (AbstractDungeon.player instanceof ZixiuCharacter) {
            ((ZixiuCharacter) AbstractDungeon.player).heartmindAwakeningLocked = value;
        }
    }
}
