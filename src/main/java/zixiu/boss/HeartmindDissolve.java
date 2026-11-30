package zixiu.boss;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.math.MathUtils;
import com.megacrit.cardcrawl.core.Settings;

/**
 * 心魔死亡：直接自下而上的纵向溶解，不做倒地。
 *
 * <p>用 SpriteBatch 把立绘切成横向薄片逐片消失/横向漂移，不依赖自定义 shader：
 * 求解器沙盒不渲染、移动端/GL 兼容性都更稳；视觉上是“纵向溶解 + 顶点偏移”。
 */
public final class HeartmindDissolve {

    private static final int SLICES = 120;
    private static final float DISSOLVE_TIME = 1.4F;

    private HeartmindDissolve() {
    }

    /**
     * @param elapsed 死亡开始后经过的秒数；由 Boss 的 deathTimer 换算
     */
    public static void render(SpriteBatch sb, Texture texture,
                              float centerX, float bottomY,
                              float width, float height, float elapsed) {
        if (texture == null) {
            return;
        }
        float dissolve = MathUtils.clamp(elapsed / DISSOLVE_TIME, 0.0F, 1.0F);

        int texW = texture.getWidth();
        int texH = texture.getHeight();
        if (texW <= 0 || texH <= 0) {
            return;
        }
        float wobbleScale = Settings.scale;

        for (int i = 0; i < SLICES; i++) {
            int y0 = i * texH / SLICES;
            int y1 = (i + 1) * texH / SLICES;
            if (y1 <= y0) {
                continue;
            }
            float sliceBottom = (float) y0 / texH;
            if (sliceBottom < dissolve) {
                continue;
            }
            float edgeAlpha = MathUtils.clamp((sliceBottom - dissolve) / 0.03F, 0.0F, 1.0F);
            if (edgeAlpha <= 0.0F) {
                continue;
            }
            // 底部薄片先消失；横向漂移模拟顶点偏移
            float wobble = MathUtils.sin(elapsed * 8.0F + i * 0.55F)
                    * 8.0F * dissolve * wobbleScale;
            float wobbleY = MathUtils.sin(elapsed * 6.0F + i * 0.37F)
                    * 2.0F * dissolve * wobbleScale;

            float sliceHeight = height * (y1 - y0) / texH;
            float sliceY = bottomY + height * y0 / texH + wobbleY;
            float sliceX = centerX - width / 2.0F + wobble;
            float originX = width / 2.0F;
            float originY = -height * y0 / texH;

            TextureRegion region = new TextureRegion(texture, 0, texH - y1, texW, y1 - y0);
            sb.setColor(1.0F, 1.0F, 1.0F, edgeAlpha);
            sb.draw(region, sliceX, sliceY, originX, originY,
                    width, sliceHeight, 1.0F, 1.0F, 0.0F);
        }
        sb.setColor(Color.WHITE);
    }

    /** 旧 shader 版本的清理入口保留为空，退出时不再有 GL 资源要释放。 */
    public static void dispose() {
    }
}
