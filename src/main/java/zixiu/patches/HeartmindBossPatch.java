package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePostfixPatch;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.monsters.MonsterGroup;
import zixiu.boss.BossChoice;
import zixiu.boss.HeartmindMonster;

/**
 * Act 4 Boss 的返回组：选心魔时换成 HeartmindMonster，其他情况原样返回。
 *
 * <p>{@code bossKey} / {@code lastCombatMetricKey} 仍然是 "The Heart"，
 * 所以地图、击杀统计和原版成就路径不变；原版心脏类也不被替换。
 */
@SpirePatch(clz = AbstractDungeon.class, method = "getBoss")
public class HeartmindBossPatch {

    @SpirePostfixPatch
    public static MonsterGroup Postfix(MonsterGroup __result) {
        if (AbstractDungeon.id != null
                && AbstractDungeon.id.equals("TheEnding")
                && AbstractDungeon.player instanceof zixiu.character.ZixiuCharacter
                && BossChoice.isHeartmind()) {
            return new MonsterGroup(new HeartmindMonster());
        }
        return __result;
    }
}
