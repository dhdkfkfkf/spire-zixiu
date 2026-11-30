package zixiu.patches;

import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePostfixPatch;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.input.InputHelper;
import zixiu.ui.VictoryPoem;

/**
 * 诗句页允许任意位置点击继续，避免极端情况下原版「前进」按钮没被更新/看不见。
 * 点击后走 VictoryScreen 自己的点击分支，不绕过统计/解锁/结算逻辑。
 */
@SpirePatch(clz = AbstractDungeon.class, method = "update")
public class PoemClickAnywherePatch {

    @SpirePostfixPatch
    public static void Postfix() {
        if (VictoryPoem.canAdvance() && InputHelper.justClickedLeft) {
            VictoryPoem.advance();
        }
    }
}
