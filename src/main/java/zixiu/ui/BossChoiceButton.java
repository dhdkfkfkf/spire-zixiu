package zixiu.ui;

import basemod.interfaces.PostRenderSubscriber;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.helpers.FontHelper;
import com.megacrit.cardcrawl.screens.charSelect.CharacterOption;
import com.megacrit.cardcrawl.screens.charSelect.CharacterSelectScreen;
import zixiu.boss.BossChoice;
import zixiu.character.ZixiuCharacter;

/**
 * 选角界面的终局 Boss 选择器。
 *
 * <pre>
 *        终局 Boss
 *   原版心脏  /  心魔·旧我
 * </pre>
 * 当前选择高亮，另一个压暗；整行点击就在两者之间切换。
 * 状态走 {@link BossChoice}（随 Run 存档），和拆合规则完全独立。
 */
public class BossChoiceButton implements PostRenderSubscriber {

    private static final float LABEL_Y_OFFSET = 30.0F;
    /** 比拆合规则（148）再高 80px，给两行留出间距。 */
    private static final float ANCHOR_Y_FROM_CONFIRM = 228.0F;
    private static final float ANCHOR_X_FROM_CONFIRM = 110.0F;
    private static final float EDGE_MARGIN = 8.0F;
    private static final float CLICK_PAD_Y = 16.0F;

    private static final String TITLE = "终局 Boss";
    private static final String HEART = "原版心脏";
    private static final String HEARTMIND = "心魔·旧我";
    private static final String SEPARATOR = "  /  ";

    private static final Color DIM = new Color(0.52F, 0.50F, 0.46F, 0.85F);
    private static final Color DIM_HOVER = new Color(0.82F, 0.78F, 0.70F, 0.95F);

    private static final GlyphLayout LAYOUT = new GlyphLayout();

    private static boolean wasLeftDown;

    @Override
    public void receivePostRender(SpriteBatch sb) {
        boolean onZixiu = visible();
        BossChoice.tickCharSelect(onZixiu);
        if (!onZixiu) {
            return;
        }

        float s = Settings.scale;
        float cy = anchorY();

        if (Settings.isDailyRun) {
            String value = "原版心脏（每日固定）";
            float cx = clampInside(anchorX(), TITLE, textWidth(FontHelper.tipBodyFont, value));
            FontHelper.renderFontCentered(sb, FontHelper.charDescFont, TITLE,
                    cx, cy + LABEL_Y_OFFSET * s, new Color(0.79F, 0.64F, 0.36F, 0.9F));
            FontHelper.renderFontCentered(sb, FontHelper.tipBodyFont, value,
                    cx, cy, new Color(0.70F, 0.66F, 0.58F, 0.9F));
            return;
        }

        float wa = textWidth(FontHelper.tipBodyFont, HEART);
        float ws = textWidth(FontHelper.tipBodyFont, SEPARATOR);
        float wb = textWidth(FontHelper.tipBodyFont, HEARTMIND);
        float lineWidth = wa + ws + wb;
        float cx = clampInside(anchorX(), TITLE, lineWidth);
        float left = cx - lineWidth / 2.0F;

        float halfW = lineWidth / 2.0F + 8.0F * s;
        float halfH = textHeight(FontHelper.tipBodyFont, HEART) / 2.0F + CLICK_PAD_Y * s;
        boolean hovering = Math.abs(inputX() - cx) <= halfW
                && Math.abs(inputY() - cy) <= halfH;

        boolean down = Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        boolean pressedNow = (down && !wasLeftDown)
                || com.megacrit.cardcrawl.helpers.input.InputHelper.justClickedLeft;
        wasLeftDown = down;
        if (hovering && pressedNow) {
            BossChoice.toggleSelected();
            wasLeftDown = true;
        }

        boolean heartSelected = BossChoice.selected() == BossChoice.Choice.HEART;
        Color selectedColor = hovering ? Settings.GOLD_COLOR : Settings.CREAM_COLOR;
        Color otherColor = hovering ? DIM_HOVER : DIM;
        Color sepColor = hovering ? DIM_HOVER : DIM;

        FontHelper.renderFontCentered(sb, FontHelper.charDescFont, TITLE,
                cx, cy + LABEL_Y_OFFSET * s,
                hovering ? Settings.GOLD_COLOR : new Color(0.79F, 0.64F, 0.36F, 0.9F));
        FontHelper.renderFontLeft(sb, FontHelper.tipBodyFont, HEART,
                left, cy, heartSelected ? selectedColor : otherColor);
        FontHelper.renderFontLeft(sb, FontHelper.tipBodyFont, SEPARATOR,
                left + wa, cy, sepColor);
        FontHelper.renderFontLeft(sb, FontHelper.tipBodyFont, HEARTMIND,
                left + wa + ws, cy, heartSelected ? otherColor : selectedColor);
    }

    private static float textWidth(BitmapFont font, String text) {
        LAYOUT.setText(font, text);
        return LAYOUT.width;
    }

    private static float textHeight(BitmapFont font, String text) {
        LAYOUT.setText(font, text);
        return LAYOUT.height;
    }

    private static float inputX() {
        return com.megacrit.cardcrawl.helpers.input.InputHelper.mX;
    }

    private static float inputY() {
        return com.megacrit.cardcrawl.helpers.input.InputHelper.mY;
    }

    private static float anchorX() {
        CharacterSelectScreen screen = screen();
        if (screen != null && screen.confirmButton != null && screen.confirmButton.hb != null) {
            return screen.confirmButton.hb.cX - ANCHOR_X_FROM_CONFIRM * Settings.scale;
        }
        return Settings.WIDTH * 0.5F;
    }

    private static float anchorY() {
        CharacterSelectScreen screen = screen();
        if (screen != null && screen.confirmButton != null && screen.confirmButton.hb != null) {
            return screen.confirmButton.hb.cY + ANCHOR_Y_FROM_CONFIRM * Settings.scale;
        }
        return Settings.HEIGHT * 0.19F + 80.0F * Settings.scale;
    }

    /** 把中心的 x 夹在屏幕内；两行里取更宽的那一行来算。 */
    private static float clampInside(float cx, String title, float lineWidth) {
        float halfW = Math.max(lineWidth / 2.0F,
                textWidth(FontHelper.charDescFont, title) / 2.0F);
        float margin = EDGE_MARGIN * Settings.scale;
        float min = halfW + margin;
        float max = Settings.WIDTH - halfW - margin;
        if (min > max) {
            return Settings.WIDTH * 0.5F;
        }
        return Math.max(min, Math.min(cx, max));
    }

    private static CharacterSelectScreen screen() {
        return com.megacrit.cardcrawl.core.CardCrawlGame.mainMenuScreen == null
                ? null
                : com.megacrit.cardcrawl.core.CardCrawlGame.mainMenuScreen.charSelectScreen;
    }

    /** 只在选角界面、且当前选中的是砚秋时显示。 */
    private static boolean visible() {
        if (com.megacrit.cardcrawl.core.CardCrawlGame.mode
                != com.megacrit.cardcrawl.core.CardCrawlGame.GameMode.CHAR_SELECT) {
            return false;
        }
        if (com.megacrit.cardcrawl.core.CardCrawlGame.mainMenuScreen == null
                || com.megacrit.cardcrawl.core.CardCrawlGame.mainMenuScreen.screen
                != com.megacrit.cardcrawl.screens.mainMenu.MainMenuScreen.CurScreen.CHAR_SELECT) {
            return false;
        }
        CharacterSelectScreen screen = screen();
        if (screen == null || screen.options == null) {
            return false;
        }
        for (CharacterOption option : screen.options) {
            if (option != null && option.selected && option.c instanceof ZixiuCharacter) {
                return true;
            }
        }
        return false;
    }
}
