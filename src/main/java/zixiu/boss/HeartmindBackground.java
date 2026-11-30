package zixiu.boss;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.vfx.combat.FlameParticleEffect;

/**
 * 心魔 Boss 战背景：始终纯黑。二阶段在纯黑上持续冒火，不再画书房。
 *
 * <p>挂在 {@code AbstractRoom.render} 的 Prefix：盖住 Act 4 心脏场景，又位于怪物之下。
 */
public final class HeartmindBackground {

    private static float fireTimer;

    private HeartmindBackground() {
    }

    public static boolean isActive() {
        return AbstractDungeon.getCurrRoom() != null && findBoss() != null;
    }

    public static HeartmindMonster findBoss() {
        if (AbstractDungeon.getMonsters() == null) {
            return null;
        }
        for (AbstractMonster monster : AbstractDungeon.getMonsters().monsters) {
            if (monster instanceof HeartmindMonster) {
                return (HeartmindMonster) monster;
            }
        }
        return null;
    }

    public static void render(SpriteBatch sb) {
        HeartmindMonster boss = findBoss();
        if (boss == null || !isActive()) {
            return;
        }
        drawBlack(sb);
        if (boss.isPhase2()) {
            spawnBackgroundFire(boss.isStage3() ? 4 : 2, boss.isStage3() ? 0.07F : 0.11F);
        }
    }

    private static void drawBlack(SpriteBatch sb) {
        sb.setColor(Color.BLACK);
        if (Settings.isSixteenByTen) {
            sb.draw(ImageMaster.WHITE_SQUARE_IMG, 0.0F, 0.0F, Settings.WIDTH, Settings.HEIGHT);
        } else {
            sb.draw(ImageMaster.WHITE_SQUARE_IMG, 0.0F, -50.0F * Settings.scale,
                    Settings.WIDTH, Settings.HEIGHT + 110.0F * Settings.scale);
        }
        sb.setColor(Color.WHITE);
    }

    /** 二阶段：纯黑背景上沿底部持续冒火，取代书房图。 */
    private static void spawnBackgroundFire(int count, float interval) {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.1F);
        fireTimer -= dt;
        if (fireTimer > 0.0F) {
            return;
        }
        fireTimer = interval;
        float floorY = AbstractDungeon.floorY;
        for (int i = 0; i < count; i++) {
            float x = MathUtils.random(0.0F, Settings.WIDTH);
            float y = floorY + MathUtils.random(0.0F, 70.0F) * Settings.scale;
            AbstractDungeon.effectList.add(new FlameParticleEffect(x, y));
        }
    }
}
