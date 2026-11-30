package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePostfixPatch;
import com.megacrit.cardcrawl.characters.AbstractPlayer;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;

/** 整局能量获取遥测，供「妄机」评分；不改能量本身。 */
@SpirePatch(clz = AbstractPlayer.class, method = "gainEnergy")
public class EnergyTelemetryPatch {

    @SpirePostfixPatch
    public static void Postfix(AbstractPlayer __instance, int amount) {
        if (__instance instanceof zixiu.character.ZixiuCharacter
                && __instance == AbstractDungeon.player) {
            zixiu.boss.OldDraftTracker.LIVE.recordEnergyGained(amount);
            zixiu.boss.HeartmindMonster.notifyEngineEnergy(amount);
        }
    }
}
