package zixiu.patches;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.evacipated.cardcrawl.modthespire.lib.SpireReturn;
import com.megacrit.cardcrawl.scenes.TheEndingScene;
import zixiu.boss.HeartmindBackground;

/** 心魔房间里不画 Act 4 心脏场景的前景，避免盖在书房背景/Boss 上。 */
@SpirePatch(clz = TheEndingScene.class, method = "renderCombatRoomFg",
        paramtypes = {"com.badlogic.gdx.graphics.g2d.SpriteBatch"})
public class HeartmindSceneFgPatch {

    @SpirePrefixPatch
    public static SpireReturn<Void> Prefix(TheEndingScene __instance, SpriteBatch sb) {
        if (HeartmindBackground.isActive()) {
            return SpireReturn.Return(null);
        }
        return SpireReturn.Continue();
    }
}
