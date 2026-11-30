package zixiu.patches;

import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePatch;
import com.evacipated.cardcrawl.modthespire.lib.SpirePrefixPatch;
import com.megacrit.cardcrawl.rooms.AbstractRoom;
import zixiu.boss.HeartmindBackground;

/**
 * 心魔 Boss 战的书房背景画在房间绘制之前（场景背景之后、怪物之前）。
 * 其他房间/其他 Boss 由 {@link HeartmindBackground#isActive()} 挡掉。
 */
@SpirePatch(clz = AbstractRoom.class, method = "render",
        paramtypes = {"com.badlogic.gdx.graphics.g2d.SpriteBatch"})
public class HeartmindRoomRenderPatch {

    @SpirePrefixPatch
    public static void Prefix(AbstractRoom __instance, SpriteBatch sb) {
        HeartmindBackground.render(sb);
    }
}
