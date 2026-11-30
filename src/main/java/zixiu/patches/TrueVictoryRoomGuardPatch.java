package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireReturn;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.rooms.TrueVictoryRoom;

/**
 * 结局 Cutscene 播完后会 openVictoryScreen()；如果 TrueVictoryRoom.update() 仍被调用，
 * Cutscene.updateIfDone() 会每帧 dispose + new VictoryScreen，导致：
 * - 每帧重建胜利屏，诗句淡入永远从头开始（看起来全黑）
 * - 「前进」按钮永远没机会淡入
 *
 * <p>一旦 VictoryScreen 已经存在，就把 TrueVictoryRoom 的 update 停掉并强制 VICTORY。
 * 只影响已经进入胜利屏之后的结局房间，不碰原版战斗/地图。
 */
@SpirePatch(clz = TrueVictoryRoom.class, method = "update")
public class TrueVictoryRoomGuardPatch {

    @SpirePrefixPatch
    public static SpireReturn<Void> Prefix(TrueVictoryRoom __instance) {
        if (AbstractDungeon.victoryScreen == null) {
            return SpireReturn.Continue();
        }
        AbstractDungeon.screen = AbstractDungeon.CurrentScreen.VICTORY;
        AbstractDungeon.isScreenUp = true;
        return SpireReturn.Return(null);
    }
}
