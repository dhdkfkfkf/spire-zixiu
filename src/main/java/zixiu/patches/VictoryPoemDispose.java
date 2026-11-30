package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePostfixPatch;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import zixiu.boss.HeartmindDissolve;
import zixiu.ui.VictoryPoem;

/** 退出游戏时释放诗文字体与心魔溶解 shader/mesh。 */
@SpirePatch(clz = CardCrawlGame.class, method = "dispose")
public class VictoryPoemDispose {

    @SpirePostfixPatch
    public static void Postfix() {
        VictoryPoem.dispose();
        HeartmindDissolve.dispose();
    }
}
