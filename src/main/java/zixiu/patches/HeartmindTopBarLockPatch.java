package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireReturn;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.ui.panels.TopPanel;
import zixiu.character.ZixiuCharacter;

/** 觉醒的 0.8 秒内顶栏（药水/遗物等）不响应点击。 */
@SpirePatch(clz = TopPanel.class, method = "update")
public class HeartmindTopBarLockPatch {

    @SpirePrefixPatch
    public static SpireReturn<Void> Prefix() {
        if (AbstractDungeon.player instanceof ZixiuCharacter
                && ((ZixiuCharacter) AbstractDungeon.player).heartmindAwakeningLocked) {
            return SpireReturn.Return(null);
        }
        return SpireReturn.Continue();
    }
}
