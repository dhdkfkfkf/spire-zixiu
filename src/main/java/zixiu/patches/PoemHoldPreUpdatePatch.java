package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import zixiu.boss.ZixiuDevCommand;

/**
 * F7 从地图/房间直接拉起 VictoryScreen 时，地图更新会在同一帧把 screen 抢回去。
 * 只在 PostUpdate 里按 VICTORY 不够——那样 VictoryScreen.update() 可能永远不跑，
 * 「前进」按钮的淡入/hitbox 就不会更新，看起来就是黑屏读诗但点不了。
 *
 * <p>在 AbstractDungeon.update 之前先按住 VICTORY，保证这一帧真的更新 VictoryScreen。
 */
@SpirePatch(clz = AbstractDungeon.class, method = "update")
public class PoemHoldPreUpdatePatch {

    @SpirePrefixPatch
    public static void Prefix() {
        if (ZixiuDevCommand.poemHoldFrames <= 0) {
            return;
        }
        AbstractDungeon.screen = AbstractDungeon.CurrentScreen.VICTORY;
        AbstractDungeon.isScreenUp = true;
    }
}
