package zixiu.patches;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireReturn;
import com.megacrit.cardcrawl.ui.panels.TopPanel;
import zixiu.ui.VictoryPoem;

/** 读诗的黑屏阶段不画顶栏（金币 / 生命 / 遗物 / 药水），让背景保持纯黑。 */
@SpirePatch(clz = TopPanel.class, method = "render",
        paramtypes = {"com.badlogic.gdx.graphics.g2d.SpriteBatch"})
public class VictoryPoemHideTopBar {

    @SpirePrefixPatch
    public static SpireReturn<Void> Prefix(TopPanel __instance, SpriteBatch sb) {
        if (VictoryPoem.isActive()) {
            return SpireReturn.Return(null);
        }
        return SpireReturn.Continue();
    }
}
