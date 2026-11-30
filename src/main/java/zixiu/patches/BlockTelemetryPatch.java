package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePostfixPatch;
import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;

/** 整局格挡获取遥测，供「妄机」评分；只记玩家。 */
@SpirePatch(clz = AbstractCreature.class, method = "addBlock")
public class BlockTelemetryPatch {

    @SpirePostfixPatch
    public static void Postfix(AbstractCreature __instance, int amount) {
        if (__instance instanceof zixiu.character.ZixiuCharacter
                && __instance == AbstractDungeon.player) {
            zixiu.boss.OldDraftTracker.LIVE.recordBlockGained(amount);
            zixiu.boss.HeartmindMonster.notifyEngineBlock(amount);
        }
    }
}
