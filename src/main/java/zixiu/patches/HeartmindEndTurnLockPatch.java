package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireReturn;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.ui.buttons.EndTurnButton;
import zixiu.character.ZixiuCharacter;

/** 心魔觉醒时「结束回合」按钮也不响应。 */
@SpirePatch(clz = EndTurnButton.class, method = "update")
public class HeartmindEndTurnLockPatch {

    @SpirePrefixPatch
    public static SpireReturn<Void> Prefix(EndTurnButton __instance) {
        if (AbstractDungeon.player instanceof ZixiuCharacter
                && ((ZixiuCharacter) AbstractDungeon.player).heartmindAwakeningLocked) {
            return SpireReturn.Return(null);
        }
        return SpireReturn.Continue();
    }
}
