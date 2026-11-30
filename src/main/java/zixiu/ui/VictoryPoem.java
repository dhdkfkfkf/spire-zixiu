package zixiu.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.math.MathUtils;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.FontHelper;
import com.megacrit.cardcrawl.screens.GameOverScreen;
import com.megacrit.cardcrawl.screens.VictoryScreen;
import com.megacrit.cardcrawl.ui.buttons.ReturnToMenuButton;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import zixiu.character.ZixiuCharacter;

import java.lang.reflect.Field;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 砚秋心脏结局：通关动画结束后的黑屏过渡阶段，居中淡入六行诗文。
 *
 * <p>挂载点是 {@link VictoryScreen#render} 的 Postfix（见 {@code VictoryPoemRender}）。
 * 此时 {@code showingStats == false}，画面就是原版「通关动画结束 → 点击前进」之间的黑屏；
 * 玩家点击原版「前进」后 {@code showingStats} 变 true，诗文立刻停止绘制，进入正式结算。
 *
 * <p>只在砚秋的心脏结局出现：{@code VictoryScreen} 只由 {@code TrueVictoryRoom} 的通关
 * Cutscene 创建，三层普通通关走的是 {@code DeathScreen}（即使 isVictory=true），不会经过这里。
 */
public final class VictoryPoem {

    private static final Logger logger = LogManager.getLogger(VictoryPoem.class);

    /** 诗文、字体、排版、动画的全部可调参数都集中在这里。 */
    public static final class Config {
        /** 游戏自带的思源宋体（PC 版 jar 内路径，其他语言下也存在）。 */
        public static final String FONT_PATH = "font/zhs/SourceHanSerifSC-Medium.otf";
        /** 生成位图字体时的像素大小；实际显示再乘 Settings.scale。 */
        public static final int FONT_PIXEL_SIZE = 64;
        /** 相对 Settings.scale 的显示字号倍率。 */
        public static final float FONT_SCALE = 0.72F;
        /** 整块同步淡入时长（秒）。 */
        public static final float FADE_SECONDS = 1.8F;
        /** 组内行距（× 行高）。 */
        public static final float LINE_SPACING = 1.5F;
        /** 组与组之间额外增加的间距（× 行高）。 */
        public static final float GROUP_GAP = 1.1F;
        /**
         * 文字块整体上移一点（× Settings.scale）。原版「前进」按钮在屏幕 15% 高度，
         * 严格居中时最后一行会贴到它的热区上；上移这一点点仍然读作居中，又留出干净的间隔。
         */
        public static final float CENTER_OFFSET_Y = 50.0F;
        /** 温润米白，不使用描边、发光或阴影。 */
        public static final Color TEXT_COLOR = new Color(0.91F, 0.88F, 0.81F, 1.0F);

        /** 六行，逗号留在行尾，不插空字符串行；组间距离由 GROUP_GAP 控制。 */
        public static final String[] LINES = {
                "既自以心为形役，",
                "奚惆怅而独悲？",
                "悟已往之不谏，",
                "知来者之可追。",
                "实迷途其未远，",
                "觉今是而昨非。"
        };

        private Config() {
        }
    }

    private static BitmapFont font;
    private static boolean fontAttempted;
    private static float appliedScale = -1.0F;

    /** 当前这一段 VictoryScreen 和已经过去的淡入时间。 */
    private static VictoryScreen owner;
    private static float elapsed;

    private static Field showingStatsField;
    private static boolean showingStatsFieldMissing;
    /** 诊断：F7 拉起来后第一条 render 的状态只打一次，便于排查“只有胜利”横幅。 */
    private static boolean stateLogged;

    private VictoryPoem() {
    }

    /**
     * 当前是否处在「心脏结局黑屏读诗」这一段。原版横幅 / 顶栏的渲染与更新补丁也用它，
     * 让这一段只剩黑底、诗文和原版「前进」按钮。
     */
    public static boolean isActive() {
        return isPending() && AbstractDungeon.screen == AbstractDungeon.CurrentScreen.VICTORY;
    }

    /**
     * VictoryScreen 已经建好、但玩家还没点「前进」。
     *
     * <p>和 {@link #isActive()} 的区别是不要求屏幕当前就是 VICTORY：F7 从地图拉起
     * VictoryScreen 后，地图/房间可能先把 screen 抢回去；只要这个屏幕还没进入统计，
     * 就仍然算「诗句页还欠着」，tickPoemHold 要继续把它按回 VICTORY。
     */
    public static boolean isPending() {
        VictoryScreen screen = AbstractDungeon.victoryScreen;
        if (screen == null || !(AbstractDungeon.player instanceof ZixiuCharacter)) {
            return false;
        }
        return !showingStats(screen);
    }

    /**
     * F7 的临时诗句页什么时候可以不再强按 VICTORY：屏幕没了，或玩家已经点进统计。
     * 注意这里不看当前 {@code screen}——地图/房间可能已经把 screen 抢回去，
     * 那正是需要继续强按的时候。
     */
    public static boolean holdFinished() {
        VictoryScreen screen = AbstractDungeon.victoryScreen;
        return screen == null || showingStats(screen);
    }

    /** 诗句已经淡入，可以接受“任意位置点击继续”。 */
    public static boolean canAdvance() {
        return isActive() && elapsed >= 1.0F;
    }

    /**
     * 任意位置点击继续：不依赖「前进」按钮是否可见/可点。
     *
     * <p>某些结局路径下 VictoryScreen.update() 没有被正常驱动，按钮的淡入和 hitbox
     * 都不会更新。这里直接把内部按钮标记为 clicked 再手动 update 一次，
     * 复用的仍是原版点击分支（进入统计、重建按钮、记录进度）。
     */
    public static void advance() {
        VictoryScreen screen = AbstractDungeon.victoryScreen;
        if (screen == null || !isActive()) {
            return;
        }
        try {
            ReturnToMenuButton button = returnButton(screen);
            if (button == null || button.hb == null) {
                return;
            }
            button.hb.clicked = true;
            screen.update();
            logger.info("[zixiu] poem click-anywhere advance");
        } catch (Throwable t) {
            logger.warn("[zixiu] poem advance failed: " + t);
        }
    }

    private static ReturnToMenuButton returnButton(VictoryScreen screen) {
        try {
            Field field = GameOverScreen.class.getDeclaredField("returnButton");
            field.setAccessible(true);
            return (ReturnToMenuButton) field.get(screen);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 由 {@code VictoryScreen.render} 的 Postfix 调用。 */
    public static void render(SpriteBatch sb, VictoryScreen screen) {
        if (!stateLogged) {
            stateLogged = true;
            logger.info("[zixiu] poem render screen=" + AbstractDungeon.screen
                    + " victory=" + (screen != null)
                    + " player=" + (AbstractDungeon.player == null
                            ? "null" : AbstractDungeon.player.getClass().getSimpleName())
                    + " showing=" + (screen == null ? "n/a" : String.valueOf(showingStats(screen))));
        }
        if (screen == null || AbstractDungeon.victoryScreen != screen
                || AbstractDungeon.screen != AbstractDungeon.CurrentScreen.VICTORY) {
            return;
        }
        if (!(AbstractDungeon.player instanceof ZixiuCharacter)) {
            return;
        }
        // 已经点过「前进」：正式结算画面，诗文不参与
        if (showingStats(screen)) {
            return;
        }

        if (owner != screen) {
            owner = screen;
            elapsed = 0.0F;
            logger.info("[zixiu] poem begin (new VictoryScreen)");
        }

        ensureFont();
        // 字体生成可能占掉第一帧的一部分时间；这里仍然计时，只是限制单帧步长。
        // 即使字体加载失败也要推进，否则 canAdvance() 永远不会解锁点击继续。
        elapsed += Math.min(Gdx.graphics.getDeltaTime(), 0.1F);
        if (font == null) {
            return;
        }

        float scale = Settings.scale > 0.0F ? Settings.scale * Config.FONT_SCALE : Config.FONT_SCALE;
        if (Math.abs(scale - appliedScale) > 1.0E-4F) {
            font.getData().setScale(scale);
            appliedScale = scale;
        }

        float t = MathUtils.clamp(elapsed / Config.FADE_SECONDS, 0.0F, 1.0F);
        Color color = Config.TEXT_COLOR;
        color.a = t;

        // getLineHeight() 是生成时的像素值，不随 data.scale 变化，这里自己乘上显示倍率
        float lineHeight = font.getLineHeight() * appliedScale;
        float lineStep = lineHeight * Config.LINE_SPACING;
        float groupGap = lineHeight * Config.GROUP_GAP;
        float totalHeight = lineStep * (Config.LINES.length - 1) + groupGap * 2.0F;
        float x = Settings.WIDTH / 2.0F;
        float y = Settings.HEIGHT / 2.0F + totalHeight / 2.0F
                + Config.CENTER_OFFSET_Y * Settings.scale;

        sb.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        for (int i = 0; i < Config.LINES.length; i++) {
            // 第 3、5 行之前各多拉开一组间距
            if (i == 2 || i == 4) {
                y -= groupGap;
            }
            FontHelper.renderFontCentered(sb, font, Config.LINES[i], x, y, color);
            y -= lineStep;
        }
        sb.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
    }

    /** 字体只生成一次；失败就静默跳过诗文，不影响原版结算。 */
    private static void ensureFont() {
        if (fontAttempted) {
            return;
        }
        fontAttempted = true;
        try {
            FreeTypeFontGenerator generator = new FreeTypeFontGenerator(
                    Gdx.files.internal(Config.FONT_PATH));
            FreeTypeFontGenerator.FreeTypeFontParameter parameter =
                    new FreeTypeFontGenerator.FreeTypeFontParameter();
            parameter.size = Config.FONT_PIXEL_SIZE;
            parameter.characters = glyphs();
            parameter.color = Color.WHITE;
            parameter.hinting = FreeTypeFontGenerator.Hinting.Slight;
            parameter.kerning = false;
            parameter.minFilter = Texture.TextureFilter.Linear;
            parameter.magFilter = Texture.TextureFilter.Linear;
            font = generator.generateFont(parameter);
            generator.dispose();
            logger.info("[zixiu] victory poem font ready ("
                    + Config.FONT_PIXEL_SIZE + "px, " + glyphs().length() + " glyphs)");
        } catch (Throwable t) {
            font = null;
            logger.warn("[zixiu] victory poem font failed to load: " + t);
        }
    }

    private static String glyphs() {
        Set<Character> unique = new LinkedHashSet<Character>();
        for (String line : Config.LINES) {
            for (int i = 0; i < line.length(); i++) {
                unique.add(Character.valueOf(line.charAt(i)));
            }
        }
        unique.add(Character.valueOf(' '));
        StringBuilder sb = new StringBuilder(unique.size());
        for (Character c : unique) {
            sb.append(c.charValue());
        }
        return sb.toString();
    }

    /**
     * {@code GameOverScreen.showingStats} 是 protected 字段，用反射读。
     * 读不到时按「已经在结算画面」处理——宁可不出诗文，也不能压在正式结算上。
     */
    private static boolean showingStats(VictoryScreen screen) {
        if (showingStatsField == null && !showingStatsFieldMissing) {
            try {
                showingStatsField = GameOverScreen.class.getDeclaredField("showingStats");
                showingStatsField.setAccessible(true);
            } catch (Throwable t) {
                showingStatsFieldMissing = true;
                logger.warn("[zixiu] cannot read GameOverScreen.showingStats: " + t);
            }
        }
        if (showingStatsField == null) {
            return true;
        }
        try {
            return showingStatsField.getBoolean(screen);
        } catch (Throwable t) {
            return true;
        }
    }

    /** 退出游戏时释放位图字体纹理。 */
    public static void dispose() {
        if (font != null) {
            font.dispose();
            font = null;
        }
        fontAttempted = false;
        appliedScale = -1.0F;
        owner = null;
        elapsed = 0.0F;
    }
}
