package zixiu.boss;

import basemod.BaseMod;
import basemod.abstracts.CustomSavable;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Type;

/**
 * 砚秋的终局 Boss 选择：原版心脏 / 心魔·旧我。
 *
 * <p>两个层次：
 * <ul>
 *   <li>{@link #runChoice}：本局锁定的选择，随 Run 存档（{@link #SAVE_KEY}）；</li>
 *   <li>{@link #selected}：选角界面记住的上次选择，写进玩家偏好（{@link #PREF_KEY}），
 *       新局/再来一局都沿用，不再自动切回默认。</li>
 * </ul>
 * 每日/无尽本局强制原版心脏，但不会覆盖玩家的偏好。
 */
public final class BossChoice {

    private static final Logger logger = LogManager.getLogger(BossChoice.class);

    /** 本局选择，写进 Run 存档。 */
    public static final String SAVE_KEY = "zixiu:finalBoss";
    /** 选角界面的上次选择，写进玩家偏好（跨局保留）。 */
    private static final String PREF_KEY = "zixiu_FINAL_BOSS";

    public enum Choice {
        HEART,
        HEARTMIND
    }

    /** 选角界面当前显示的选择；默认心脏，之后由偏好恢复。 */
    private static Choice selected = Choice.HEART;
    /** 本局锁定的选择；Act 4 的 getBoss 补丁与结局分支读它。 */
    private static Choice runChoice = Choice.HEART;

    /**
     * save field 已恢复过本局选择。用来防止 {@link #beginRun()} 在
     * {@code receiveStartGame} 早于 {@code onLoad} 时把读档结果冲掉。
     */
    private static boolean loadedFromSave;
    /** 选角页面的一次性初始化标记。 */
    private static boolean charSelectSeen;
    /** 玩家偏好只读一次。 */
    private static boolean prefLoaded;

    private BossChoice() {
    }

    public static Choice selected() {
        return selected;
    }

    public static Choice runChoice() {
        return runChoice;
    }

    public static boolean isHeartmind() {
        return runChoice == Choice.HEARTMIND;
    }

    public static void toggleSelected() {
        selected = selected == Choice.HEART ? Choice.HEARTMIND : Choice.HEART;
        savePref();
        logger.info("[zixiu] boss choice selected " + selected);
    }

    /** 选角界面每帧调用：进入砚秋选角时读取偏好，不再复位到默认。 */
    public static void tickCharSelect(boolean onZixiuCharSelect) {
        if (!onZixiuCharSelect) {
            charSelectSeen = false;
            return;
        }
        if (!charSelectSeen) {
            charSelectSeen = true;
            loadedFromSave = false;
            loadPref();
        }
    }

    /**
     * 开局时锁定选择。新开局把选角结果写进本局；读档保留 save field 恢复的值。
     * 每日挑战/无尽模式本局强制原版心脏，但不动玩家偏好。
     */
    public static void beginRun() {
        loadPref();
        if (loadedFromSave) {
            loadedFromSave = false;
            logger.info("[zixiu] boss choice restored from save: " + runChoice);
            return;
        }
        if (CardCrawlGame.loadingSave) {
            // onLoad 可能还没跑；先保留 runChoice，等它恢复
            logger.info("[zixiu] boss choice loading save, keep " + runChoice);
            return;
        }
        Choice effective = selected;
        if (Settings.isDailyRun || Settings.isEndless
                || !(AbstractDungeon.player instanceof zixiu.character.ZixiuCharacter)) {
            effective = Choice.HEART;
        }
        runChoice = effective;
        // 不清 selected：选角界面收尾时不要“跳回”默认；偏好也保留到下一局
        logger.info("[zixiu] boss choice locked for run: " + runChoice);
    }

    private static void loadPref() {
        if (prefLoaded || CardCrawlGame.playerPref == null) {
            return;
        }
        prefLoaded = true;
        int value = CardCrawlGame.playerPref.getInteger(PREF_KEY, Choice.HEART.ordinal());
        if (value >= 0 && value < Choice.values().length) {
            selected = Choice.values()[value];
        }
        logger.info("[zixiu] boss choice preference loaded: " + selected);
    }

    private static void savePref() {
        if (CardCrawlGame.playerPref == null) {
            return;
        }
        try {
            CardCrawlGame.playerPref.putInteger(PREF_KEY, selected.ordinal());
            CardCrawlGame.playerPref.flush();
        } catch (Throwable t) {
            logger.warn("[zixiu] boss choice preference save failed: " + t);
        }
    }

    /** 注册到 BaseMod；必须在读档前调用。 */
    public static void registerSaveField() {
        BaseMod.addSaveField(SAVE_KEY, new CustomSavable<Integer>() {
            @Override
            public Integer onSave() {
                return Integer.valueOf(runChoice.ordinal());
            }

            @Override
            public void onLoad(Integer value) {
                if (value != null && value.intValue() >= 0
                        && value.intValue() < Choice.values().length) {
                    runChoice = Choice.values()[value.intValue()];
                    loadedFromSave = true;
                    logger.info("[zixiu] boss choice load " + runChoice);
                }
            }

            @Override
            public Type savedType() {
                return Integer.class;
            }
        });
    }
}
