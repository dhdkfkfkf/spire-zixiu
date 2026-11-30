package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireReturn;
import com.megacrit.cardcrawl.characters.AbstractPlayer;
import zixiu.character.ZixiuCharacter;

/** 心魔 60% 觉醒的 0.8 秒内不接收手牌/出牌输入。 */
@SpirePatch(clz = AbstractPlayer.class, method = "updateInput")
public class HeartmindInputLockPatch {

    @SpirePrefixPatch
    public static SpireReturn<Void> Prefix(AbstractPlayer __instance) {
        if (__instance instanceof ZixiuCharacter
                && ((ZixiuCharacter) __instance).heartmindAwakeningLocked) {
            return SpireReturn.Return(null);
        }
        return SpireReturn.Continue();
    }
}
