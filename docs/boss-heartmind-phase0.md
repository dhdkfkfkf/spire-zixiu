# 心魔·旧我 Phase 0：调用链证据与最小实现方案

> 性质：只读调查 + 实现方案，**不含代码**。<br>
> 基线：本机 `desktop-1.0.jar`、BaseMod、StSLib、仓库 master（ModTheSpire.json 1.0.19）。<br>
> 证据来自 `javap -c -p` 反编译；标「待实测」的项尚未在游戏内跑过。<br>
> 设计边界以 `docs/boss-heartmind-spec.md`（含 2026-11-29 已确认决策）为准。

## 0. 结论摘要

- **只替换 Act 4 的 Boss 返回值**即可：`AbstractDungeon.getBoss()` 的 Postfix 在 `id == "TheEnding"` 且当前 Run 选心魔时返回自定义 `MonsterGroup`。地图、三把钥匙、Act 3 `SpireHeart` 事件、`CorruptHeart` 原类都不动；`bossKey` 仍是 `"The Heart"`，击杀统计/成就路径保持原版。
- **死亡演出可以延后房间结束**：`AbstractMonster.die()` 会把 `deathTimer` 加 1.8 秒（FAST_MODE 加 1.0）；`updateDeathAnimation()` 在 `deathTimer < 0` 时才置 `isDead` 并调 `AbstractRoom.endBattle()`。自定义怪可以 `super.die()` 后把 `deathTimer` 调成约 2.2 秒，房间会等倒地/溶解播完。
- **结局链不用改**：心魔死后仍走原版 `ProceedButton → TrueVictoryRoom → Cutscene → VictoryScreen`；心脏/心魔共用四幅分镜 + 诗句页。现有 `VictoryPoem`（本地工作树）可原样复用。
- **溶解 shader 可行**：`SpriteBatch.setShader/getShader` 存在。纵向溶解用 fragment shader；细碎“顶点偏移”需要把立绘画成细分 `Mesh`，单 quad 只能整体扭曲。
- **本局选择用 `BaseMod.addSaveField` 存进 Run 存档**；选角界面的上次选择写入玩家偏好，新局/再来一局沿用。
- **求解器不需要专门适配**：阶段由 HP 推导、旧稿状态挂在玩家/Boss 实例、只用标准 intent/action/power、战斗内无自定义选牌界面。

## 1. 调用链证据

### 1.1 Act 4 Boss 的创建与替换点

| 证据 | 位置 | 含义 |
|---|---|---|
| `MonsterRoomBoss.onPlayerEntry()` | `com.megacrit.cardcrawl.rooms.MonsterRoomBoss` | 先 `this.monsters = CardCrawlGame.dungeon.getBoss()`，再 `monsters.init()`；日志打印 `bossList.size()`，然后 `AbstractDungeon.bossList.remove(0)` |
| `TheEnding.initializeBoss()` | `com.megacrit.cardcrawl.dungeons.TheEnding` | 把 `"The Heart"` 加入 `bossList` 三次 |
| `AbstractDungeon.getBoss()` | `com.megacrit.cardcrawl.dungeons.AbstractDungeon` | `lastCombatMetricKey = bossKey`；`DungeonMap.atBoss = true`；`return MonsterHelper.getEncounter(bossKey)` |
| `AbstractDungeon.setBoss(String)` | 同上 | 设置 `bossKey`；读档时由 `SaveFile.boss` 恢复 |
| `MonsterHelper.getEncounter("The Heart")` | `com.megacrit.cardcrawl.helpers.MonsterHelper` | 返回原版心脏的 `MonsterGroup` |

**最小钩子**：

```
@SpirePatch(clz = AbstractDungeon.class, method = "getBoss")
Postfix:
  if (AbstractDungeon.id.equals("TheEnding")
      && BossChoice.runChoice() == Choice.HEARTMIND) {
      return new MonsterGroup(new HeartmindMonster());
  }
  return original;
```

- 只影响 Act 4 Boss 的返回组；`bossKey` / `lastCombatMetricKey` 仍是 `"The Heart"`，心脏击杀相关统计保持原版。
- 不替换 `CorruptHeart` 类、不改 `TheEnding.initializeBoss()`、不改 `MonsterHelper` 全局表，避免影响其他角色/其他 Mod。
- 待实测：地图上的 Act 4 Boss 图标仍是心脏（`bossList` 仍是 `"The Heart"`）。若要换图标，后续单独加一层 UI 补丁；不属于 v1 阻断项。

### 1.2 心魔死亡 → 房间结束 → TrueVictoryRoom → VictoryScreen

| 证据 | 位置 | 含义 |
|---|---|---|
| `AbstractMonster.die(boolean)` | `com.megacrit.cardcrawl.monsters.AbstractMonster` | 置 `isDying = true`；FAST_MODE 下 `deathTimer += 1.0`，否则 `+= 1.8` |
| `AbstractMonster.updateDeathAnimation()`（private） | 同上 | `isDying` 时递减 `deathTimer`；`< 1.8` 开始 tint fade；`< 0` 时 `isDead = true`；若 `getMonsters().areMonstersDead()` 且 `!isBattleOver` 且 `!cannotLose` → `getCurrRoom().endBattle()`；随后 `dispose()` |
| `MonsterGroup.areMonstersDead()` | `com.megacrit.cardcrawl.monsters.MonsterGroup` | 只看 `isDead || escaped` |
| `MonsterGroup.areMonstersBasicallyDead()` | 同上 | 只看 `isDying || isEscaping`；`AbstractRoom.update` 用它来跳过玩家输入 |
| `AbstractRoom.endBattle()` | `com.megacrit.cardcrawl.rooms.AbstractRoom` | `isBattleOver = true`；`endBattleTimer = 0.25f` |
| `AbstractRoom.update()` | 同上 | 等 action 队列空、`endBattleTimer < 0` 后 `phase = COMPLETE`；`rewardPopOutTimer` 结束后 `proceedButton.show()` |
| `ProceedButton.update()` | `com.megacrit.cardcrawl.ui.buttons.ProceedButton` | 当前房间是 `MonsterRoomBoss` 且 `AbstractDungeon.id.equals("TheEnding")` → `goToTrueVictoryRoom()` |
| `ProceedButton.goToTrueVictoryRoom()` | 同上 | `new MapRoomNode(3,4)` + `TrueVictoryRoom`，然后 `nextRoomTransitionStart()` |
| `TrueVictoryRoom` 构造器 | `com.megacrit.cardcrawl.rooms.TrueVictoryRoom` | `new Cutscene(player.chosenClass)` |
| `Cutscene.updateIfDone()` | `com.megacrit.cardcrawl.cutscenes.Cutscene` | 所有 panel 完成后 `dispose()`，再 `openVictoryScreen()` → `new VictoryScreen(null)` |
| `VictoryScreen` 构造器 | `com.megacrit.cardcrawl.screens.VictoryScreen` | `showingStats = false`；`screen = VICTORY`；`overlayMenu.showBlackScreen(1.0f)`；`dynamicBanner.appear("胜利！")`；`returnButton.appear("前进")` |
| `VictoryScreen.update()` | 同上 | 点「前进」/控制器 select → `showingStats = true` |

**实现含义**：

- 自定义 `HeartmindMonster` 在 `die(boolean)` 里先 `super.die(boolean)`（保留 `onDeath`、relic `onMonsterDeath`、`StatsScreen.incrementEnemySlain`），再把 `deathTimer` 调到约 `2.2f`。`deathTimer` 是 **public**，可直接写。
- 倒地 + 纵向溶解都放在 `deathTimer` 窗口内；`deathTimer < 0` 时才 `isDead`，房间不会提前 `endBattle`。
- 房间结束后仍是原版 `ProceedButton → TrueVictoryRoom → Cutscene → VictoryScreen`；心脏/心魔共用。
- 现有 `VictoryPoem` 挂在 `VictoryScreen.render` 的 Postfix，靠 `showingStats == false` 判断黑屏阶段；两条终局路线都能复用，无需再加“心魔专属”闸门（结局已统一）。
- 待实测：`ProceedButton` 的出现/点击节奏在 `TheEnding` 下是否与心脏一致；`deathTimer` 2.2s 是否够倒地+溶解。

### 1.3 “和主角一样倒地”的实际实现

| 证据 | 位置 | 含义 |
|---|---|---|
| `AbstractPlayer.playDeathAnimation()` | `com.megacrit.cardcrawl.characters.AbstractPlayer` | 实际只做 `img = corpseImg; renderCorpse = true`，**不是长倒地动画** |
| `AbstractMonster.updateDeathAnimation()` | `AbstractMonster` | 原版怪死亡是 1.8s 的 tint fade + dispose，也没有通用倒地动画 |

**实现含义**：

- “主角同款倒地”更准确是“主角同款的尸体/倒地姿态切换”，不是复用一段主角死亡动画。
- 心魔可以在 `deathTimer` 的前 ~0.35s 做一次很短的旋转/下沉（或切到一张倒地姿态图），然后进入纵向溶解；不需要新的 Spine。
- 如果要完全做成“尸体图切换 + 溶解”，需要一张心魔倒地姿态图；v1 可先用同一张立绘旋转/下沉占位。

### 1.4 纵向溶解与顶点偏移

| 证据 | 位置 | 含义 |
|---|---|---|
| `SpriteBatch.setShader(ShaderProgram)` / `getShader()` | `com.badlogic.gdx.graphics.g2d.SpriteBatch` | 可以在怪物 render 前后设置/恢复自定义 shader |
| `AbstractMonster.render(SpriteBatch)` | `AbstractMonster` | 用 `SpriteBatch.draw` 画 `img`；自定义怪可以 override `render` |
| 单 sprite 的顶点 | 4 个顶点 | 只改这 4 个顶点 = 整张四边形扭曲，不是细碎顶点偏移 |

**推荐实现**：

- 用细分 `Mesh`（例如 8×16 网格）+ `ShaderProgram`：
  - vertex shader：按时间/噪声给每个顶点加轻微 x/y 偏移，靠近溶解前沿更强；
  - fragment shader：纵向 alpha cutoff + 软边/噪声，自下而上溶解。
- shader 静态缓存，只建一次；mesh 每个心魔实例一个，`dispose()` 里释放。
- 在 `HeartmindMonster.render()` 里 `ShaderProgram previous = sb.getShader()` → `sb.setShader(dissolve)` → 画 mesh → `sb.setShader(previous)`，避免污染其他绘制。
- 备选降级：单 quad + fragment 溶解（不做细碎顶点偏移），视觉上仍可接受；Phase 3 先做降级版，Phase 5 再上细分 mesh。
- 待实测：StS 当前 gdx 版本在 GL/移动端的自定义 shader 编译与 `SpriteBatch` 恢复；`getShader()` 返回默认 shader 时的恢复行为。

### 1.5 场景 / 书房背景

| 证据 | 位置 | 含义 |
|---|---|---|
| `TheEndingScene` | `com.megacrit.cardcrawl.scenes.TheEndingScene` | Act 4 的默认场景（心脏房间） |
| `AbstractDungeon.render()` 顺序 | `AbstractDungeon` | scene bg → effects → `AbstractRoom.render()`（玩家/怪物）→ scene fg → 黑幕/界面 |
| `AbstractRoom.render()` | `AbstractRoom` | 战斗房间的绘制入口；在其 Prefix 画书房背景，会盖住 scene bg、且位于怪物之下 |

**推荐实现**：

- 在 `MonsterRoomBoss` 的绘制前（或 `AbstractRoom.render` Prefix + 守卫）画「书房背景」：
  - 一阶段：`yanqiu_bg.jpg` 全屏拉伸；
  - 二阶段：同一张图 + 火焰粒子/红色调/暗角。
- 需要确认/必要时挡掉 `TheEndingScene.renderCombatRoomFg` 的心脏前景，避免盖在书房上；Phase 2 实测。
- 背景纹理静态缓存；`Settings.isSixteenByTen` 时按 16:10 画，避免拉伸/黑边。
- BGM 复用 Act 4 心脏 BGM。

### 1.6 选角选择与 Run 存档

| 证据 | 位置 | 含义 |
|---|---|---|
| `BaseMod.addSaveField(String, CustomSavableRaw)` | `BaseMod` | 注册自定义存档字段 |
| `basemod.abstracts.CustomSavable<T>` | BaseMod | `onSave()` / `onLoad(T)`，底层写 `SaveFile.ModSaves.modSaves` |
| `CharSelectRulesButton` | 仓库 `zixiu/ui` | 选角界面的 `PostRenderSubscriber` + 自绘/自处理点击；已有锚点与边界保护 |
| `ZixiuMod.receiveStartGame()` | 仓库 `ZixiuMod` | 开局重置若干 Run 状态；可作为锁定选择的候选点 |

**推荐实现**：

- `BossChoice`：`enum Choice { HEART, HEARTMIND }`；`selected`（选角界面）与 `runChoice`（本局锁定）。
- `BaseMod.addSaveField("zixiu:finalBoss", new CustomSavable<Integer>() { onSave -> runChoice.ordinal(); onLoad -> runChoice = ...; })`。
- 选角 UI：在 `CharSelectRulesButton` 旁加独立的一行/一个按钮，默认心脏；点击切换；只对砚秋、`CardCrawlGame.mode == CHAR_SELECT` 显示；每日/无尽强制心脏。
- 锁定：`receiveStartGame()` 把 `selected` 写入 `runChoice`；读档由 save field 恢复。
- 偏好：`selected` 写入 `CardCrawlGame.playerPref`（`zixiu_FINAL_BOSS`），新局/再来一局/重启游戏都沿用上次选择；每日/无尽只改本局 `runChoice`，不覆盖偏好。
- 待实测：`receiveStartGame` 与 save field `onLoad` 的先后顺序；用 `CardCrawlGame.loadingSave` / `AbstractDungeon.loadingSave` 区分新局和读档，避免读档时被偏好覆盖。

### 1.7 旧稿 tracker

| 证据 | 位置 | 含义 |
|---|---|---|
| `FusionTracker` | 仓库 `zixiu/core` | 回合/战斗范围，不能塞整局学习数据 |
| `CardPlayHook` | 仓库 `zixiu/core` | 每张牌打出的统一入口；可采样卡牌类型/字形 |
| `DeferredCardInsert` / `FusionTracker` | 仓库 | 合/拆/连书的现有事件源 |
| `AbstractDungeon.player` | 游戏 | 求解器沙盒会克隆玩家对象；实例字段随克隆隔离 |

**推荐数据生命周期**：

- `OldDraftTracker` 挂在 `ZixiuCharacter` 实例（或由玩家实例引用的 Run 对象），**不要放静态**。
- 采样：`CardPlayHook`（卡牌类型/字形）、`FusionTracker`（合/拆/连书）、曝光/灼烧触发；上限约 200 个事件；只对砚秋。
- 进入 Boss 战：从玩家实例读 tracker，生成不可变 `OldDraft` 快照，存到 `HeartmindMonster` 实例。
- 第一阶段：快照选 2–3 个临摹招式；第二阶段：3–4 个伪字招式；战斗内有限换招也只存怪物实例。
- 存档/继续：`BaseMod.addSaveField` 再存一份 tracker 的计数/Top 5（或整个 tracker JSON）；不能在读档后变空。
- 求解器：玩家克隆的 tracker 被模拟修改，不写回真实玩家；快照在怪物实例上，克隆自带。无需专门适配。
- 不记录其他角色/原版心脏；新局清零；不跨局。

### 1.8 求解器兼容

保持“不专门适配”需要守：

1. 阶段由 `currentHealth < maxHealth / 2` 推导，不用隐藏计数器。
2. `OldDraftTracker`、`OldDraft`、招式池都在玩家/怪物实例上，不放静态。
3. 心魔只用标准 `AbstractMonster.Intent`、`AbstractGameAction`、`AbstractPower`；Boss 战不弹自定义选牌界面。
4. 50% 觉醒的逻辑切换是确定性的；0.6–1.0s 是演出/输入锁，不是求解器看不见的战斗状态。输入锁只挡真实玩家点击，不影响 action 队列推演。
5. 溶解/火焰 shader、倒地只做渲染；死亡窗口靠 `deathTimer`（普通字段），求解器可正常推进。

## 2. 最小实现拆分

### Phase 1 — 选择与存档

- 新增 `BossChoice`（enum + selected/runChoice + save field + 玩家偏好）。
- 新增 `BossChoiceButton`（参考 `CharSelectRulesButton`，独立命中区）。
- `receiveStartGame` 锁定选择；每日/无尽本局强制心脏，不覆盖偏好。
- 验证：选心脏时 Act 4 完全原版；选心魔时 `getBoss` 返回自定义组；读档/继续保留选择；新局/再来一局沿用上次选择。

### Phase 2 — 基础 Boss 与场景

- `HeartmindMonster extends AbstractMonster`：HP、两阶段意图、攻击/防御、死亡处理；固定平衡招式池。
- `AbstractDungeon.getBoss()` Postfix：`TheEnding` + 心魔 → `new MonsterGroup(new HeartmindMonster())`。
- `HeartmindBackground`：书房背景 + 二阶段火焰/红调；房间绘制 Prefix。
- 一阶段灰色阴影立绘（用户提供的 PNG 裁切）；二阶段同图 + 火焰叠加/粒子。
- 验证：无旧稿也能打完整场；意图/格挡/力量/易伤等原版规则一致。

### Phase 3 — 50% 觉醒

- `AwakeningAction`（短 action，约 0.6–1.0s）：同步切换背景/立绘/火焰；阶段逻辑由 HP 推导。
- 输入锁：短生命周期的 UI 标志，不进入隐藏战斗状态。
- 跨阈值/连击/击杀时不重复触发；击杀时跳过觉醒。
- 求解器沙盒实测：action 能被推演，不卡死。

### Phase 4 — 旧稿

- `OldDraftTracker` 挂玩家实例；`CardPlayHook`/`FusionTracker` 采样；上限 200。
- Boss 战开始生成 `OldDraft` 快照，存怪物实例。
- 第一阶段 2–3 个临摹招式；第二阶段 3–4 个伪字招式；有限换招。
- save field 持久化 tracker；求解器沙盒不污染真实 Run。

### Phase 5 — 死亡与结局

- `HeartmindMonster.die(boolean)`：`super.die()` → `deathTimer ≈ 2.2s`；短倒地/下沉 → 纵向溶解（细分 mesh + shader）。
- `dispose()` 释放 mesh/texture；shader 静态缓存。
- 房间结束仍走原版 `ProceedButton → TrueVictoryRoom → Cutscene → VictoryScreen`。
- 诗句页复用现有 `VictoryPoem`（心脏/心魔共用）；验证黑屏阶段、点击前进、结算恢复。

### Phase 6 — 回归

- 原版心脏全流程；其他角色；每日；进阶；读档/继续；无旧稿；极端伤害；低帧率；求解器。
- 构建/测试脚本；实机录屏或人工清单。

## 3. 风险与待实测

- **Shader/Mesh**：自定义 shader 在当前 gdx/GL/移动端的编译与恢复；细分 mesh 的绘制顺序、纹理过滤、`dispose` 时机。
- **场景层级**：`TheEndingScene` 的心脏前景是否会盖住书房；是否需要按房间挡掉 fg。
- **死亡窗口**：`deathTimer` 2.2s 在 FAST_MODE/低帧率下是否够；`ProceedButton` 出现时机。
- **存档顺序**：`receiveStartGame` 与 `CustomSavable.onLoad` 的先后；读档不能把选择冲回默认。
- **成就/统计**：`bossKey` 保留 `"The Heart"`；BaseMod `TrackKilledHeart` 在 `VictoryScreen` 上给自定义角色写 pref；原版 `HEARTBREAKER` 成就需实测。
- **求解器**：阶段 HP 推导、tracker 实例隔离、觉醒 action；需在 `spire-pilot` 沙盒跑一场心魔验证（不改求解器代码）。
- **资产**：一阶段立绘裁切/缩放；二阶段燃烧背景先用现有书房图 + 火焰占位；最终美术待定。
- **地图图标**：Act 4 地图 Boss 图标仍显示心脏；v1 接受，后续可单独处理。

## 4. 本阶段不做

- 不写 Java/资源/配置；不实现 Boss。
- 不定具体数值、行动表、伪字名称、最终 UI 文案。
- 不改原版心脏类、Act 3 事件、地图/钥匙。
- 不把未实测的 shader/场景结论当成保证值。
