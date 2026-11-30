package zixiu.patches;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireReturn;
import com.megacrit.cardcrawl.ui.buttons.DynamicBanner;
import zixiu.ui.VictoryPoem;

/**
 * 读诗的黑屏阶段不画原版「胜利！」横幅。
 *
 * <p>横幅在 {@code VictoryScreen} 构造时就 appear，而且绘制在 VictoryScreen.render 之后。
 * 不挡住的话，它正好压在诗文的头一行上。这里只跳过 render，不改横幅内部状态；
 * 玩家点「前进」后 {@code VictoryPoem.isActive()} 变 false，横幅照原样出现。
 */
@SpirePatch(clz = DynamicBanner.class, method = "render",
        paramtypes = {"com.badlogic.gdx.graphics.g2d.SpriteBatch"})
public class VictoryPoemHideBanner {

    @SpirePrefixPatch
    public static SpireReturn<Void> Prefix(DynamicBanner __instance, SpriteBatch sb) {
        if (VictoryPoem.isActive()) {
            return SpireReturn.Return(null);
        }
        return SpireReturn.Continue();
    }
}
