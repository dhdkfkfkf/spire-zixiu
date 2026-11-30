package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePostfixPatch;
import com.megacrit.cardcrawl.characters.AbstractPlayer;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;

/**
 * 整局抽牌遥测，供「妄机」评分。
 * draw() 内部会调用 draw(1)，所以只挂 draw(int)，避免双计。
 */
@SpirePatch(clz = AbstractPlayer.class, method = "draw",
        paramtypes = {"int"})
public class DrawTelemetryPatch {

    @SpirePostfixPatch
    public static void Postfix(AbstractPlayer __instance, int amount) {
        if (__instance instanceof zixiu.character.ZixiuCharacter
                && __instance == AbstractDungeon.player) {
            zixiu.boss.OldDraftTracker.LIVE.recordCardsDrawn(amount);
            zixiu.boss.HeartmindMonster.notifyEngineDraw(amount);
        }
    }
}
