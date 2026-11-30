package zixiu.boss;

import basemod.devcommands.ConsoleCommand;
import basemod.interfaces.PostUpdateSubscriber;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;

/**
 * 开发/验收快捷键（避免每次打一整局到心脏）：
 *
 * <pre>
 * Ctrl+Shift+F5   起一场心魔战
 * Ctrl+Shift+F6   心魔死亡（倒地 + 溶解）
 * Ctrl+Shift+F7   直接进入第四层（TheEnding）
 * Ctrl+Shift+F8   起一场心魔战
 * Ctrl+Shift+F9   心魔血量 → 49%（触发 60% 觉醒）
 * Ctrl+Shift+F10  心魔死亡（倒地 + 溶解）
 * Ctrl+Shift+F11  心魔血量 → 40%（改写阶段）
 * Ctrl+Shift+F12  心魔血量 → 20%（妄造阶段）
 * Ctrl+Shift+1/2/3/4  强制断锋 / 千锋 / 蚀骨 / 妄机（下一场或当前心魔）
 * </pre>
 *
 * 走的是 BaseMod 的 `fight` / `act` / `zixiu` 控制台命令，不依赖控制台 UI 是否打开。
 */
public class ZixiuDebugHotkeys implements PostUpdateSubscriber {

    @Override
    public void receivePostUpdate() {
        ZixiuDevCommand.tickPoemHold();
        if (Gdx.input == null) {
            return;
        }
        if (!Gdx.input.isKeyPressed(Input.Keys.CONTROL_LEFT)
                || !Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT)) {
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1)) {
            ConsoleCommand.execute(new String[]{"zixiu", "mode", "duan"});
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2)) {
            ConsoleCommand.execute(new String[]{"zixiu", "mode", "qian"});
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_3)) {
            ConsoleCommand.execute(new String[]{"zixiu", "mode", "shi"});
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_4)) {
            ConsoleCommand.execute(new String[]{"zixiu", "mode", "wang"});
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.F5)
                || Gdx.input.isKeyJustPressed(Input.Keys.F8)) {
            ConsoleCommand.execute(new String[]{"fight", "heartmind"});
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.F6)
                || Gdx.input.isKeyJustPressed(Input.Keys.F10)) {
            ConsoleCommand.execute(new String[]{"zixiu", "die"});
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.F7)) {
            ConsoleCommand.execute(new String[]{"act", "TheEnding"});
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.F9)) {
            ConsoleCommand.execute(new String[]{"zixiu", "phase"});
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.F11)) {
            ConsoleCommand.execute(new String[]{"zixiu", "stage", "2"});
        } else if (Gdx.input.isKeyJustPressed(Input.Keys.F12)) {
            ConsoleCommand.execute(new String[]{"zixiu", "stage", "3"});
        }
    }
}
