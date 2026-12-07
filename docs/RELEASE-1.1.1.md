# 1.1.1 — 字典与战斗奖励界面的闪退修复

## 问题

玩家反馈：**字典开着的时候，战斗中弹出战利品界面会闪退**。
某些 mod 可以在战斗还没结束时拿到药水战利品，战利品界面因此会在战斗中途弹出。
又因为字典和奖励界面共用屏幕 / overlay 状态，实际表现和「碰到字典」高度相关。

## 根因

原版顶栏「牌组」按钮在奖励界面里被点开时，走的顺序是：

```java
AbstractDungeon.closeCurrentScreen();
AbstractDungeon.deckViewScreen.open();
AbstractDungeon.previousScreen = COMBAT_REWARD;
```

字典之前是直接从奖励界面抢 `MASTER_DECK_VIEW`，没有先 `closeCurrentScreen()`，
奖励界面没有被正常收起 / 重开，按钮和 overlay 状态是旧的。
另外字典卡墙是从 `CancelButton.render` 的 Prefix 里画的：奖励界面在
「更新之后、下一次 PostUpdate 之前」抢走屏幕的那一帧，`wantOpen` 还来不及清掉，
卡墙会和奖励界面在同一帧一起渲染。

## 修复

1. 从奖励界面打开字典时，先走原版 `closeCurrentScreen()`，再接管屏幕（和原版牌组一致）。
2. `renderPage()` 只在 `AbstractDungeon.screen == MASTER_DECK_VIEW` 时绘制；别的界面接管后不叠画。
3. 奖励界面接管屏幕时，收掉字典留下的「返回」按钮，交给奖励界面自己的 proceed。

只改屏幕交接和渲染层；卡牌、遗物、事件、能力、数值与 1.1.0 完全相同。

## 验证

自动探针在真实战斗里跑了两个场景，1.1.1 都通过：

- 字典开着 → 战斗中加药水奖励 + 弹出奖励界面：字典自动退出，奖励界面正常显示，无异常。
- 奖励界面开着 → 打开字典 → 关闭：正确回到奖励界面，无异常。

修复前的 1.1.0 能复现出奖励界面上残留字典「返回」按钮的 overlay 问题。
