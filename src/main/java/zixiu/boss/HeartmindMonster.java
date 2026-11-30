package zixiu.boss;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.megacrit.cardcrawl.actions.AbstractGameAction;
import com.megacrit.cardcrawl.actions.animations.TalkAction;
import com.megacrit.cardcrawl.actions.common.ApplyPowerAction;
import com.megacrit.cardcrawl.actions.common.DamageAction;
import com.megacrit.cardcrawl.actions.common.GainBlockAction;
import com.megacrit.cardcrawl.actions.common.MakeTempCardInDiscardAction;
import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.cards.DamageInfo;
import com.megacrit.cardcrawl.cards.status.Burn;
import com.megacrit.cardcrawl.characters.AbstractPlayer;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.CardLibrary;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import com.megacrit.cardcrawl.localization.CardStrings;
import com.megacrit.cardcrawl.localization.MonsterStrings;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.powers.FrailPower;
import com.megacrit.cardcrawl.powers.StrengthPower;
import com.megacrit.cardcrawl.powers.VulnerablePower;
import com.megacrit.cardcrawl.powers.WeakPower;
import com.megacrit.cardcrawl.vfx.SpeechBubble;
import com.megacrit.cardcrawl.vfx.combat.FlameParticleEffect;
import com.megacrit.cardcrawl.vfx.combat.GiantFireEffect;
import zixiu.ZixiuMod;

/**
 * 心魔·旧我：砚秋终局的专属 Boss（Act 4 替换原版心脏）。
 *
 * <p>完整流程：两阶段固定/旧稿招式 → 50% 觉醒（0.8s 输入锁 + 换装/换景 + 重掷意图）
 * → 死亡倒地 + 纵向溶解 → 原版 TrueVictoryRoom / 诗句页 / 胜利结算。
 *
 * <p>求解器友好：阶段只由 HP 推导；旧稿在 OldDraftTracker + PilotStatics，Boss 个性和
 * 战斗内观察都在怪物实例上；只用标准 intent/action/power。GL shader / 火焰粒子只在 render 里。
 */
public class HeartmindMonster extends AbstractMonster {

    public static final String ID = ZixiuMod.makeID("Heartmind");
    public static final String NAME = "心魔·旧我";

    // MOVES 下标；null/缺文案时退回空字符串，不影响战斗
    private static final int MOVE_STRIKE = 0;
    private static final int MOVE_GUARD = 1;
    private static final int MOVE_WRITE = 2;
    private static final int MOVE_FLOURISH = 3;
    private static final int MOVE_STORM = 4;
    private static final int MOVE_FLAME = 5;
    private static final int MOVE_WILD_GUARD = 6;
    private static final int MOVE_FRAIL = 7;

    private static final int DIALOG_INTRO = 0;
    private static final int DIALOG_KNOWN = 1;
    private static final int DIALOG_AWAKEN = 2;
    private static final int DIALOG_LAST_WORD = 3;
    private static final int DIALOG_DEATH = 4;
    private static final int DIALOG_REPEAT = 5;

    private static final int HP = 1000;
    private static final int HP_A20 = 1080;

    private static final float HB_X = 0.0F;
    private static final float HB_Y = -10.0F;
    private static final float HB_W = 180.0F;
    private static final float HB_H = 300.0F;

    // Phase 1
    private static final byte MIMIC_STRIKE = 1;
    private static final byte MIMIC_GUARD = 2;
    private static final byte MIMIC_WRITE = 3;
    private static final byte MIMIC_FLOURISH = 7;
    private static final int STRIKE_DMG = 16;
    private static final int GUARD_BLOCK = 18;
    private static final int WRITE_DMG = 10;
    private static final int FLOURISH_DMG = 8;
    private static final int FLOURISH_HITS = 2;

    // Phase 2
    private static final byte WILD_STORM = 4;
    private static final byte WILD_FLAME = 5;
    private static final byte WILD_GUARD = 6;
    private static final byte WILD_FRAIL = 8;
    private static final int STORM_DMG = 9;
    private static final int STORM_HITS = 3;
    private static final int FLAME_DMG = 22;
    private static final int WILD_BLOCK = 28;
    private static final int WILD_STR = 2;
    private static final int FRAIL_DMG = 15;
    private static final int FRAIL_AMT = 2;
    private static final int AWAKEN_STR = 2;
    /** 二阶段每个回合结束时稳定 +1 力量：可见、可预期，但会持续滚雪球。 */
    private static final int PHASE2_STR_GAIN = 1;

    private static final String SHADOW_IMG = "zixiu/images/monsters/heartmind_shadow.png";
    private static final String COLOR_IMG = "zixiu/images/monsters/heartmind.png";

    private static final float DEATH_TOTAL = 1.8F;

    private Texture shadowImg;
    private Texture colorImg;

    /** 纯视觉：一阶段灰影 → 二阶段彩图。逻辑阶段始终看 HP。 */
    private boolean phase2Visual;
    private float fireTimer;

    /** 旧稿快照；只影响招式选择，不参与数值。 */
    private OldDraft draft;

    /** 50% 觉醒只触发一次。 */
    private boolean awakened;

    /** 二阶段有限观察：玩家连续出同类型牌时换一次招。 */
    private AbstractCard.CardType lastPlayerType;
    private int playerRepeat;
    private boolean pendingReaction;
    private AbstractCard.CardType pendingReactionType;
    private boolean reacted;

    /** 二阶段固定循环的下标；每打一回合前进一格。 */
    private int phase2Step;

    /** MonsterStrings 在 Boss 实例构造时读取，避免类初始化早于本地化加载。 */
    private final String[] moves;
    private final String[] dialog;

    /** 旧稿 Top 1：只用于开场台词和第一阶段的“签名招”类型，不复制效果。 */
    private final String topCardName;
    private final AbstractCard.CardType topCardType;

    /** 台词只播一次。 */
    private boolean saidKnown;
    private boolean saidPhase2;
    private boolean saidDeath;
    private boolean saidRepeat;

    public HeartmindMonster() {
        super(NAME, ID, HP, HB_X, HB_Y, HB_W, HB_H, null, 0.0F, 0.0F);
        MonsterStrings strings = CardCrawlGame.languagePack.getMonsterStrings(ID);
        this.moves = strings == null || strings.MOVES == null ? new String[0] : strings.MOVES;
        this.dialog = strings == null || strings.DIALOG == null ? new String[0] : strings.DIALOG;
        if (strings != null && strings.NAME != null && !strings.NAME.isEmpty()) {
            this.name = strings.NAME;
        }
        this.type = EnemyType.BOSS;
        setHp(AbstractDungeon.ascensionLevel >= 20 ? HP_A20 : HP);
        this.shadowImg = ImageMaster.loadImage(SHADOW_IMG);
        this.colorImg = ImageMaster.loadImage(COLOR_IMG);
        this.img = this.shadowImg;
        this.phase2Visual = false;
        this.fireTimer = 0.0F;
        this.awakened = false;
        this.playerRepeat = 0;
        OldDraftTracker.applyPending();
        this.draft = OldDraftTracker.LIVE.snapshot();

        AbstractCard top = this.draft == null || this.draft.topCardId == null
                ? null : CardLibrary.getCard(this.draft.topCardId);
        this.topCardType = top == null ? null : top.type;
        String name = "";
        if (top != null) {
            CardStrings strings2 = CardCrawlGame.languagePack.getCardStrings(top.cardID);
            name = strings2 == null || strings2.NAME == null ? "" : strings2.NAME;
        }
        this.topCardName = name;
    }

    /** 低于 50% 进入二阶段；阶段本身不存任何隐藏计数器。 */
    public boolean isPhase2() {
        return this.currentHealth > 0 && this.currentHealth * 2 < this.maxHealth;
    }

    @Override
    public void usePreBattleAction() {
        if (!this.topCardName.isEmpty()) {
            sayText("我替你把一路走来的字都收好了。你最常写的，还是「"
                    + this.topCardName + "」。");
        } else {
            say(DIALOG_INTRO);
        }
    }

    /** 觉醒演出开始时播放在 {@link HeartmindAwakening} 里调用，避免 render 兜底路径排 action。 */
    public void sayAwakening() {
        say(DIALOG_AWAKEN);
    }

    private void say(int index) {
        sayText(dialog(index));
    }

    private void sayText(String line) {
        if (line != null && !line.isEmpty()) {
            addToBottom(new TalkAction(this, line, 2.0F, 2.0F));
        }
    }

    /** 死亡台词直接生成气泡，不排队：死亡时 action 队列可能已接近结束。 */
    private void sayNow(String line) {
        if (line != null && !line.isEmpty()) {
            AbstractDungeon.effectList.add(new SpeechBubble(
                    this.hb.cX + this.dialogX, this.hb.cY + this.dialogY,
                    2.0F, line, this.isPlayer));
        }
    }

    private String moveName(int index) {
        return index >= 0 && this.moves != null && index < this.moves.length
                ? nonEmpty(this.moves[index], "") : "";
    }

    private String dialog(int index) {
        return index >= 0 && this.dialog != null && index < this.dialog.length
                ? nonEmpty(this.dialog[index], "") : "";
    }

    private static String nonEmpty(String value, String fallback) {
        return value == null || value.isEmpty() ? fallback : value;
    }

    private void setNamedMove(int nameIndex, byte move, Intent intent) {
        setMove(moveName(nameIndex), move, intent);
    }

    private void setNamedMove(int nameIndex, byte move, Intent intent, int damage) {
        setMove(moveName(nameIndex), move, intent, damage);
    }

    private void setNamedMove(int nameIndex, byte move, Intent intent,
                              int damage, int hits, boolean multi) {
        setMove(moveName(nameIndex), move, intent, damage, hits, multi);
    }

    @Override
    protected void getMove(int num) {
        if (!isPhase2()) {
            OldDraft.Style style = this.draft == null ? OldDraft.Style.BALANCED : this.draft.style;
            int turn = this.moveHistory == null ? 0 : this.moveHistory.size();
            setStyleCycleMove(style, turn % 4);
            return;
        }

        // 二阶段有限观察：玩家连续同类型出牌三次时，只换一次招回应
        if (this.pendingReaction) {
            this.pendingReaction = false;
            this.reacted = true;
            AbstractCard.CardType repeated = this.pendingReactionType;
            this.pendingReactionType = null;
            if (repeated == AbstractCard.CardType.ATTACK) {
                setNamedMove(MOVE_WILD_GUARD, WILD_GUARD, Intent.DEFEND_BUFF);
            } else if (repeated == AbstractCard.CardType.SKILL) {
                setNamedMove(MOVE_FLAME, WILD_FLAME, Intent.ATTACK_DEBUFF, FLAME_DMG);
            } else {
                setNamedMove(MOVE_STORM, WILD_STORM, Intent.ATTACK, STORM_DMG, STORM_HITS, true);
            }
            return;
        }

        // 固定四回合循环：妄雨 → 残守（力量）→ 焚稿 → 断章
        switch (this.phase2Step % 4) {
            case 0:
                setNamedMove(MOVE_STORM, WILD_STORM, Intent.ATTACK, STORM_DMG, STORM_HITS, true);
                break;
            case 1:
                setNamedMove(MOVE_WILD_GUARD, WILD_GUARD, Intent.DEFEND_BUFF);
                break;
            case 2:
                setNamedMove(MOVE_FLAME, WILD_FLAME, Intent.ATTACK_DEBUFF, FLAME_DMG);
                break;
            default:
                setNamedMove(MOVE_FRAIL, WILD_FRAIL, Intent.ATTACK_DEBUFF, FRAIL_DMG);
                break;
        }
    }

    /**
     * 一阶段四回合循环。第二格是旧稿的“签名招”：Top 1 是攻击/技能/能力时
     * 分别对应连书/临帖/藏锋；没有有效 Top 1 时退回风格默认。
     */
    private void setStyleCycleMove(OldDraft.Style style, int step) {
        byte signature = signatureMove(style);
        switch (style) {
            case AGGRESSIVE:
                switch (step) {
                    case 0: setPhase1Move(MIMIC_STRIKE); break;
                    case 1: setPhase1Move(signature); break;
                    case 2: setPhase1Move(MIMIC_WRITE); break;
                    default: setPhase1Move(MIMIC_FLOURISH); break;
                }
                break;
            case DEFENSIVE:
                switch (step) {
                    case 0: setPhase1Move(MIMIC_GUARD); break;
                    case 1: setPhase1Move(signature); break;
                    case 2: setPhase1Move(MIMIC_WRITE); break;
                    default: setPhase1Move(MIMIC_STRIKE); break;
                }
                break;
            case TECHNICAL:
                switch (step) {
                    case 0: setPhase1Move(MIMIC_WRITE); break;
                    case 1: setPhase1Move(signature); break;
                    case 2: setPhase1Move(MIMIC_GUARD); break;
                    default: setPhase1Move(MIMIC_FLOURISH); break;
                }
                break;
            default:
                switch (step) {
                    case 0: setPhase1Move(MIMIC_STRIKE); break;
                    case 1: setPhase1Move(signature); break;
                    case 2: setPhase1Move(MIMIC_WRITE); break;
                    default: setPhase1Move(MIMIC_GUARD); break;
                }
                break;
        }
    }

    private byte signatureMove(OldDraft.Style style) {
        if (this.topCardType == AbstractCard.CardType.ATTACK) {
            return MIMIC_FLOURISH;
        }
        if (this.topCardType == AbstractCard.CardType.SKILL) {
            return MIMIC_WRITE;
        }
        if (this.topCardType == AbstractCard.CardType.POWER) {
            return MIMIC_GUARD;
        }
        // 连书习惯明显：签名改用连书；曝光/灼烧习惯只作为“技术型”的旁证
        if (this.draft != null && this.draft.chains >= 6) {
            return MIMIC_FLOURISH;
        }
        if (this.draft != null && this.draft.exposures + this.draft.burns >= 10) {
            return MIMIC_WRITE;
        }
        switch (style) {
            case AGGRESSIVE:
            case TECHNICAL:
                return MIMIC_FLOURISH;
            case DEFENSIVE:
                return MIMIC_WRITE;
            default:
                return MIMIC_GUARD;
        }
    }

    private void setPhase1Move(byte move) {
        switch (move) {
            case MIMIC_STRIKE:
                setNamedMove(MOVE_STRIKE, MIMIC_STRIKE, Intent.ATTACK, STRIKE_DMG);
                break;
            case MIMIC_GUARD:
                setNamedMove(MOVE_GUARD, MIMIC_GUARD, Intent.DEFEND);
                break;
            case MIMIC_WRITE:
                setNamedMove(MOVE_WRITE, MIMIC_WRITE, Intent.ATTACK_DEBUFF, WRITE_DMG);
                break;
            case MIMIC_FLOURISH:
                setNamedMove(MOVE_FLOURISH, MIMIC_FLOURISH, Intent.ATTACK,
                        FLOURISH_DMG, FLOURISH_HITS, true);
                break;
            default:
                break;
        }
    }

    @Override
    public void takeTurn() {
        AbstractPlayer p = AbstractDungeon.player;
        if (isPhase2()) {
            this.phase2Step++;
        }
        if (!this.saidKnown && !isPhase2()) {
            this.saidKnown = true;
            say(DIALOG_KNOWN);
        } else if (!this.saidPhase2 && isPhase2()) {
            this.saidPhase2 = true;
            say(DIALOG_LAST_WORD);
        }
        switch (this.nextMove) {
            case MIMIC_STRIKE:
                addToBottom(new DamageAction(p,
                        new DamageInfo(this, STRIKE_DMG, DamageInfo.DamageType.NORMAL),
                        AbstractGameAction.AttackEffect.SLASH_HORIZONTAL));
                break;
            case MIMIC_GUARD:
                addToBottom(new GainBlockAction(this, this, GUARD_BLOCK));
                break;
            case MIMIC_WRITE:
                addToBottom(new DamageAction(p,
                        new DamageInfo(this, WRITE_DMG, DamageInfo.DamageType.NORMAL),
                        AbstractGameAction.AttackEffect.BLUNT_LIGHT));
                addToBottom(new ApplyPowerAction(p, this,
                        new WeakPower(p, 1, true), 1));
                break;
            case MIMIC_FLOURISH:
                for (int i = 0; i < FLOURISH_HITS; i++) {
                    addToBottom(new DamageAction(p,
                            new DamageInfo(this, FLOURISH_DMG, DamageInfo.DamageType.NORMAL),
                            AbstractGameAction.AttackEffect.SLASH_DIAGONAL));
                }
                break;
            case WILD_STORM:
                for (int i = 0; i < STORM_HITS; i++) {
                    addToBottom(new DamageAction(p,
                            new DamageInfo(this, STORM_DMG, DamageInfo.DamageType.NORMAL),
                            AbstractGameAction.AttackEffect.SLASH_DIAGONAL));
                }
                break;
            case WILD_FLAME:
                addToBottom(new DamageAction(p,
                        new DamageInfo(this, FLAME_DMG, DamageInfo.DamageType.NORMAL),
                        AbstractGameAction.AttackEffect.FIRE));
                addToBottom(new ApplyPowerAction(p, this,
                        new VulnerablePower(p, 1, true), 1));
                // 焚稿：烧掉一页，往弃牌堆塞一张「燃烧」
                addToBottom(new MakeTempCardInDiscardAction(new Burn(), 1));
                break;
            case WILD_GUARD:
                addToBottom(new GainBlockAction(this, this, WILD_BLOCK));
                addToBottom(new ApplyPowerAction(this, this,
                        new StrengthPower(this, WILD_STR), WILD_STR));
                break;
            case WILD_FRAIL:
                addToBottom(new DamageAction(p,
                        new DamageInfo(this, FRAIL_DMG, DamageInfo.DamageType.NORMAL),
                        AbstractGameAction.AttackEffect.SLASH_HEAVY));
                addToBottom(new ApplyPowerAction(p, this,
                        new FrailPower(p, FRAIL_AMT, true), FRAIL_AMT));
                break;
            default:
                break;
        }
        // 二阶段的持续压力：排在当前攻击动作之后结算，保证下一次意图显示加成后的伤害，
        // 同时不会让本回合已经展示的意图偷偷变重。
        if (isPhase2() && !this.isDying && !this.isDead) {
            addToBottom(new ApplyPowerAction(this, this,
                    new StrengthPower(this, PHASE2_STR_GAIN), PHASE2_STR_GAIN));
        }
        addToBottom(new com.megacrit.cardcrawl.actions.common.RollMoveAction(this));
    }

    private void addToBottom(AbstractGameAction action) {
        AbstractDungeon.actionManager.addToBottom(action);
    }

    @Override
    public void damage(DamageInfo info) {
        super.damage(info);
        if (!this.awakened && !this.isDying && !this.isDead
                && this.currentHealth > 0 && isPhase2()) {
            this.awakened = true;
            AbstractDungeon.actionManager.addToBottom(new HeartmindAwakening(this));
        }
    }

    @Override
    public void update() {
        super.update();
        // 兜底：毒/灼烧等不走 damage() 的最大生命扣减也能触发觉醒
        if (!this.awakened && !this.isDying && !this.isDead
                && this.currentHealth > 0 && isPhase2()) {
            this.awakened = true;
            AbstractDungeon.actionManager.addToBottom(new HeartmindAwakening(this));
        }
    }

    /** 觉醒动作开始：换装/换景/火焰；视觉只做一次。 */
    public void beginAwakening() {
        if (this.phase2Visual) {
            return;
        }
        this.phase2Visual = true;
        if (this.colorImg != null) {
            this.img = this.colorImg;
        }
        AbstractDungeon.effectList.add(new GiantFireEffect());
    }

    /** 觉醒动作结束：重掷二阶段意图，让玩家看到正确的下一步。 */
    public void finishAwakening() {
        if (isPhase2() && !this.isDying && !this.isDead) {
            // 觉醒的可见加压：不是隐藏成长，力量会直接显示在 Buff 栏。
            // 立即加，保证接下来 createIntent 显示的就是加成后的伤害。
            this.addPower(new StrengthPower(this, AWAKEN_STR));
            this.rollMove();
            this.createIntent();
        }
    }

    private void onPlayerCard(AbstractCard card) {
        if (!isPhase2() || card == null) {
            return;
        }
        if (card.type == this.lastPlayerType) {
            this.playerRepeat = Math.min(3, this.playerRepeat + 1);
        } else {
            this.lastPlayerType = card.type;
            this.playerRepeat = 1;
        }
        if (this.playerRepeat >= 3 && !this.reacted && !this.pendingReaction) {
            this.pendingReaction = true;
            this.pendingReactionType = this.lastPlayerType;
            if (!this.saidRepeat) {
                this.saidRepeat = true;
                say(DIALOG_REPEAT);
            }
        }
    }

    /** CardPlayHook 调用；只有场上有心魔时才记录。 */
    public static void notifyPlayerCard(AbstractCard card) {
        if (AbstractDungeon.getMonsters() == null) {
            return;
        }
        for (AbstractMonster monster : AbstractDungeon.getMonsters().monsters) {
            if (monster instanceof HeartmindMonster) {
                ((HeartmindMonster) monster).onPlayerCard(card);
            }
        }
    }

    @Override
    public void render(SpriteBatch sb) {
        if (this.isDying && !this.isDead && this.img != null) {
            float elapsed = Math.max(0.0F, DEATH_TOTAL - this.deathTimer);
            HeartmindDissolve.render(sb, this.img,
                    this.drawX + this.animX, this.drawY + this.animY,
                    this.img.getWidth() * Settings.scale,
                    this.img.getHeight() * Settings.scale,
                    elapsed);
            return;
        }
        if (this.isDead || this.escaped) {
            return;
        }

        ensurePhaseVisual();
        super.render(sb);
        if (this.phase2Visual && this.img != null) {
            float w = this.img.getWidth() * Settings.scale;
            float h = this.img.getHeight() * Settings.scale;
            sb.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
            sb.setColor(1.0F, 0.42F, 0.10F, 0.45F);
            sb.draw(this.img, this.drawX - w / 2.0F + this.animX,
                    this.drawY + this.animY, w, h);
            sb.setColor(Color.WHITE);
        }
        if (this.phase2Visual) {
            spawnFire();
        }
    }

    /** 视觉换图 + 一次火焰爆发；只在真实渲染时发生，求解器沙盒不受影响。 */
    private void ensurePhaseVisual() {
        if (this.phase2Visual || !isPhase2() || this.isDying || this.isDead) {
            return;
        }
        beginAwakening();
    }

    private void spawnFire() {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.1F);
        this.fireTimer -= dt;
        if (this.fireTimer > 0.0F) {
            return;
        }
        this.fireTimer = 0.075F;
        float baseY = this.drawY + 10.0F * Settings.scale;
        for (int i = 0; i < 2; i++) {
            float x = this.drawX + MathUtils.random(-80.0F, 80.0F) * Settings.scale;
            float y = baseY + MathUtils.random(0.0F, 70.0F) * Settings.scale;
            AbstractDungeon.effectList.add(new FlameParticleEffect(x, y));
        }
    }

    @Override
    public void die(boolean triggerRelics) {
        super.die(triggerRelics);
        if (!this.saidDeath) {
            this.saidDeath = true;
            sayNow(dialog(DIALOG_DEATH));
        }
        // 保证直接溶解有完整窗口（FAST_MODE 下原版只给 1.0 秒）
        this.deathTimer = Math.max(this.deathTimer, DEATH_TOTAL);
    }

    @Override
    public void dispose() {
        Texture current = this.img;
        super.dispose();
        if (this.shadowImg != null && this.shadowImg != current) {
            this.shadowImg.dispose();
        }
        if (this.colorImg != null && this.colorImg != current) {
            this.colorImg.dispose();
        }
        this.shadowImg = null;
        this.colorImg = null;
    }
}
