package zixiu.patches;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePostfixPatch;
import com.megacrit.cardcrawl.screens.VictoryScreen;
import zixiu.ui.VictoryPoem;

/**
 * 砚秋心脏结局的六行诗文画在 {@link VictoryScreen} 的黑屏阶段。
 *
 * <p>{@code VictoryScreen} 只由心脏结局的 Cutscene 创建；普通三层通关走 DeathScreen，
 * 所以这里不需要再判断「是不是击败心脏」。
 */
@SpirePatch(clz = VictoryScreen.class, method = "render",
        paramtypes = {"com.badlogic.gdx.graphics.g2d.SpriteBatch"})
public class VictoryPoemRender {

    @SpirePostfixPatch
    public static void Postfix(VictoryScreen __instance, SpriteBatch sb) {
        VictoryPoem.render(sb, __instance);
    }
}
