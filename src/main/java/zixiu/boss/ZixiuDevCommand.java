package zixiu.boss;

import basemod.DevConsole;
import basemod.devcommands.ConsoleCommand;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;

/**
 * 开发用控制台命令：
 *
 * <pre>
 * fight heartmind    // BaseMod 控制台先起一场心魔战
 * zixiu hp 49        // 把心魔血量改到 49%，看觉醒
 * zixiu phase        // 同上，固定 49%
 * zixiu die          // 直接触发倒地 + 纵向溶解
 * zixiu poem         // 直接打开胜利结算（诗句页）
 * zixiu ending       // 直接进砚秋通关结局（分镜 + 诗句 + 结算）
 * </pre>
 *
 * 只在控制台里存在，不影响正式流程。
 */
public class ZixiuDevCommand extends ConsoleCommand {

    private static final Logger logger = LogManager.getLogger(ZixiuDevCommand.class);

    /** 直接拉 VictoryScreen 后，强制 VICTORY 屏幕若干帧，防止地图/旧界面把 screen 改回去。 */
    public static int poemHoldFrames;

    public ZixiuDevCommand() {
        this.requiresPlayer = true;
        this.minExtraTokens = 1;
        this.maxExtraTokens = 2;
        this.simpleCheck = true;
    }

    @Override
    protected void execute(String[] tokens, int depth) {
        String sub = tokens.length > 1 ? tokens[1].toLowerCase() : "";
        if (sub.equals("poem")) {
            AbstractDungeon.closeCurrentScreen();
            AbstractDungeon.victoryScreen =
                    new com.megacrit.cardcrawl.screens.VictoryScreen(null);
            // 从地图/房间直接拉起来时，确保屏幕真的切到 VICTORY
            AbstractDungeon.screen = AbstractDungeon.CurrentScreen.VICTORY;
            AbstractDungeon.isScreenUp = true;
            AbstractDungeon.overlayMenu.showBlackScreen(1.0F);
            poemHoldFrames = 90;
            logger.info("[zixiu] poem command: screen=" + AbstractDungeon.screen
                    + " victory=" + (AbstractDungeon.victoryScreen != null));
            DevConsole.log("打开胜利结算（诗句页 → 点击前进 → 统计）");
            return;
        }
        if (sub.equals("ending")) {
            com.megacrit.cardcrawl.map.MapRoomNode node =
                    new com.megacrit.cardcrawl.map.MapRoomNode(3, 4);
            node.room = new com.megacrit.cardcrawl.rooms.TrueVictoryRoom();
            AbstractDungeon.nextRoom = node;
            AbstractDungeon.closeCurrentScreen();
            AbstractDungeon.nextRoomTransitionStart();
            DevConsole.log("进入砚秋通关结局（四幅分镜 → 诗句 → 胜利结算）");
            return;
        }
        if (sub.equals("stats")) {
            DevConsole.log(OldDraftTracker.LIVE.debugSummary());
            return;
        }
        if (sub.equals("mode")) {
            if (tokens.length < 3) {
                DevConsole.log("用法: zixiu mode duan|qian|shi|wang|auto");
                return;
            }
            String rawMode = tokens[2].toLowerCase();
            if (rawMode.equals("auto") || rawMode.equals("off")) {
                OldDraftTracker.forcedMode = null;
                DevConsole.log("心魔模式 -> 自动（按整局表现）");
                return;
            }
            OldDraft.Mode mode = parseMode(rawMode);
            if (mode == null) {
                DevConsole.log("未知模式；用 duan / qian / shi / wang");
                return;
            }
            OldDraftTracker.forcedMode = mode;
            HeartmindMonster active = findBoss();
            if (active != null) {
                active.setMode(mode);
            }
            DevConsole.log("心魔模式 -> " + mode);
            return;
        }
        HeartmindMonster boss = findBoss();
        if (boss == null) {
            DevConsole.log("当前战斗没有心魔。先执行 fight heartmind");
            return;
        }
        if (sub.equals("hp")) {
            if (tokens.length < 3) {
                DevConsole.log("用法: zixiu hp <1-100>");
                return;
            }
            int pct;
            try {
                pct = Integer.parseInt(tokens[2]);
            } catch (NumberFormatException e) {
                DevConsole.log("用法: zixiu hp <1-100>");
                return;
            }
            pct = Math.max(1, Math.min(100, pct));
            boss.currentHealth = Math.max(1, boss.maxHealth * pct / 100);
            boss.healthBarUpdatedEvent();
            DevConsole.log("心魔 HP -> " + boss.currentHealth + "/" + boss.maxHealth);
            return;
        }
        if (sub.equals("phase")) {
            boss.currentHealth = Math.max(1, boss.maxHealth * 49 / 100);
            boss.healthBarUpdatedEvent();
            DevConsole.log("心魔 HP -> " + boss.currentHealth + "/" + boss.maxHealth + "（觉醒）");
            return;
        }
        if (sub.equals("stage")) {
            if (tokens.length < 3) {
                DevConsole.log("用法: zixiu stage 1|2|3");
                return;
            }
            int stage;
            try {
                stage = Integer.parseInt(tokens[2]);
            } catch (NumberFormatException e) {
                DevConsole.log("用法: zixiu stage 1|2|3");
                return;
            }
            stage = Math.max(1, Math.min(3, stage));
            int pct = stage == 3 ? 20 : stage == 2 ? 40 : 80;
            boss.currentHealth = Math.max(1, boss.maxHealth * pct / 100);
            boss.healthBarUpdatedEvent();
            DevConsole.log("心魔 stage -> " + stage + "（HP " + boss.currentHealth + "/" + boss.maxHealth + "）");
            return;
        }
        if (sub.equals("die")) {
            boss.currentHealth = 0;
            boss.healthBarUpdatedEvent();
            boss.die(false);
            DevConsole.log("心魔死亡演出触发");
            return;
        }
        DevConsole.log("用法: zixiu hp <1-100> | zixiu phase | zixiu die | zixiu poem | zixiu ending");
    }

    @Override
    protected ArrayList<String> extraOptions(String[] tokens, int depth) {
        ArrayList<String> options = new ArrayList<String>();
        options.add("hp");
        options.add("phase");
        options.add("die");
        options.add("poem");
        options.add("ending");
        options.add("stats");
        options.add("mode");
        options.add("stage");
        return options;
    }

    /**
     * 每帧由 ZixiuDebugHotkeys 调用：把刚拉起来的 VictoryScreen 按在 VICTORY 上。
     *
     * <p>不再按帧数自动放手——只要诗句页还开着（还没点「前进」），就一直按住，
     * 否则 F7 拉起后 90 帧一到就自己退回地图/结算。玩家点「前进」后
     * {@code VictoryPoem.isActive()} 变 false，这个 hold 自然结束。
     */
    public static void tickPoemHold() {
        if (poemHoldFrames <= 0) {
            return;
        }
        if (zixiu.ui.VictoryPoem.holdFinished()) {
            logger.info("[zixiu] poem hold released: screen=" + AbstractDungeon.screen);
            poemHoldFrames = 0;
            return;
        }
        poemHoldFrames = 1;
        AbstractDungeon.screen = AbstractDungeon.CurrentScreen.VICTORY;
        AbstractDungeon.isScreenUp = true;
        AbstractDungeon.overlayMenu.showBlackScreen(1.0F);
    }

    private static OldDraft.Mode parseMode(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.toLowerCase();
        if (value.equals("duan") || value.equals("df") || value.equals("断锋")) {
            return OldDraft.Mode.DUAN_FENG;
        }
        if (value.equals("qian") || value.equals("qf") || value.equals("千锋")) {
            return OldDraft.Mode.QIAN_FENG;
        }
        if (value.equals("shi") || value.equals("sg") || value.equals("蚀骨")) {
            return OldDraft.Mode.SHI_GU;
        }
        if (value.equals("wang") || value.equals("wj") || value.equals("妄机")) {
            return OldDraft.Mode.WANG_JI;
        }
        return null;
    }

    private static HeartmindMonster findBoss() {        if (AbstractDungeon.getMonsters() == null) {
            return null;
        }
        for (AbstractMonster monster : AbstractDungeon.getMonsters().monsters) {
            if (monster instanceof HeartmindMonster) {
                return (HeartmindMonster) monster;
            }
        }
        return null;
    }
}
