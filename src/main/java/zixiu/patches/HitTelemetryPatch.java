package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePostfixPatch;
import com.megacrit.cardcrawl.cards.DamageInfo;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.monsters.AbstractMonster;

/**
 * 整局命中遥测：只记录玩家对敌人的直接攻击，用来给心魔的四模式评分。
 * 不改变伤害、不参与战斗结算。
 */
@SpirePatch(clz = AbstractMonster.class, method = "damage")
public class HitTelemetryPatch {

    @SpirePostfixPatch
    public static void Postfix(AbstractMonster __instance, DamageInfo info) {
        if (info == null || info.owner == null
                || info.owner != AbstractDungeon.player
                || !(AbstractDungeon.player instanceof zixiu.character.ZixiuCharacter)
                || info.type == DamageInfo.DamageType.THORNS) {
            return;
        }
        zixiu.boss.OldDraftTracker.LIVE.recordHit(
                info.output, Math.max(0, __instance.lastDamageTaken));
    }
}
