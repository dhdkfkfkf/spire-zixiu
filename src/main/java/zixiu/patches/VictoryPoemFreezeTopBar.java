package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireReturn;
import com.megacrit.cardcrawl.ui.panels.TopPanel;
import zixiu.ui.VictoryPoem;

/**
 * 顶栏不画的时候，它的 update 也要停：否则金币 / 遗物 / 药水的不可见热区仍然能点，
 * 玩家在诗文阶段点到屏幕顶部会意外打开面板。
 */
@SpirePatch(clz = TopPanel.class, method = "update")
public class VictoryPoemFreezeTopBar {

    @SpirePrefixPatch
    public static SpireReturn<Void> Prefix() {
        if (VictoryPoem.isActive()) {
            return SpireReturn.Return(null);
        }
        return SpireReturn.Continue();
    }
}
