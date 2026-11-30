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
import com.megacrit.cardcrawl.actions.common.MakeTempCardInDrawPileAction;
import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.cards.DamageInfo;
import com.megacrit.cardcrawl.cards.status.Burn;
import com.megacrit.cardcrawl.characters.AbstractPlayer;
import com.megacrit.cardcrawl.core.AbstractCreature;
import com.megacrit.cardcrawl.core.CardCrawlGame;
import com.megacrit.cardcrawl.core.Settings;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import com.megacrit.cardcrawl.helpers.CardLibrary;
import com.megacrit.cardcrawl.helpers.ImageMaster;
import com.megacrit.cardcrawl.localization.CardStrings;
import com.megacrit.cardcrawl.localization.MonsterStrings;
import com.megacrit.cardcrawl.monsters.AbstractMonster;
import com.megacrit.cardcrawl.powers.AbstractPower;
import com.megacrit.cardcrawl.powers.DrawReductionPower;
import com.megacrit.cardcrawl.powers.FrailPower;
import com.megacrit.cardcrawl.powers.StrengthPower;
import com.megacrit.cardcrawl.powers.ThornsPower;
import com.megacrit.cardcrawl.powers.VulnerablePower;
import com.megacrit.cardcrawl.powers.WeakPower;
import com.megacrit.cardcrawl.vfx.SpeechBubble;
import com.megacrit.cardcrawl.vfx.combat.FlameParticleEffect;
import com.megacrit.cardcrawl.vfx.combat.GiantFireEffect;
import zixiu.ZixiuMod;
import zixiu.powers.BurnPower;
import zixiu.powers.ChengFengPower;
import zixiu.powers.DamageCapPower;
import zixiu.powers.DamageResistancePower;
import zixiu.powers.ExposurePower;
import zixiu.powers.FengShiPower;
import zixiu.powers.HuaJiePower;
import zixiu.powers.JieFengPower;
import zixiu.powers.TuiYanPower;

import java.util.HashMap;
import java.util.Map;

/**
 * 心魔·旧我：砚秋终局的专属 Boss（Act 4 替换原版心脏）。
 *
 * <p>完整流程：四模式招式 → 60%/30% 两次半血觉醒（0.8s 输入锁 + 换装/换景 + 重掷意图）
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

    // 四模式 MOVES 下标
    private static final int MOVE_DF_WINDUP = 8;
    private static final int MOVE_DF_COUNTER = 9;
    private static final int MOVE_DF_GUARD = 10;
    private static final int MOVE_DF_BREAK = 11;
    private static final int MOVE_QF_GUARD = 12;
    private static final int MOVE_QF_SLASH = 13;
    private static final int MOVE_QF_GATHER = 14;
    private static final int MOVE_QF_BREAK = 15;
    private static final int MOVE_SG_ERODE = 16;
    private static final int MOVE_SG_CLEANSE = 17;
    private static final int MOVE_SG_CORRODE = 18;
    private static final int MOVE_SG_RETURN = 19;
    private static final int MOVE_WJ_OBSERVE = 20;
    private static final int MOVE_WJ_SEAL = 21;
    private static final int MOVE_WJ_REVERSE = 22;
    private static final int MOVE_WJ_BREAK = 23;

    private static final int DIALOG_INTRO = 0;
    private static final int DIALOG_KNOWN = 1;
    private static final int DIALOG_AWAKEN = 2;
    private static final int DIALOG_LAST_WORD = 3;
    private static final int DIALOG_DEATH = 4;
    private static final int DIALOG_REPEAT = 5;
    private static final int DIALOG_AWAKEN3 = 6;
    private static final int DIALOG_DF = 7;
    private static final int DIALOG_QF = 8;
    private static final int DIALOG_SG = 9;
    private static final int DIALOG_WJ = 10;

    private static final int HP = 1000;
    private static final int HP_A20 = 1080;
    private static final int DAMAGE_RESIST_PERCENT = 15;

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
    private static final int AWAKEN3_STR = 2;
    /** 二阶段每个回合结束时稳定 +1 力量：可见、可预期，但会持续滚雪球。 */
    private static final int PHASE2_STR_GAIN = 1;

    // 四模式意图 id
    private static final byte DF_WINDUP = 10;
    private static final byte DF_COUNTER = 11;
    private static final byte DF_GUARD = 12;
    private static final byte DF_BREAK = 13;
    private static final byte QF_GUARD = 14;
    private static final byte QF_SLASH = 15;
    private static final byte QF_GATHER = 16;
    private static final byte QF_BREAK = 17;
    private static final byte SG_ERODE = 18;
    private static final byte SG_CLEANSE = 19;
    private static final byte SG_CORRODE = 20;
    private static final byte SG_RETURN = 21;
    private static final byte WJ_OBSERVE = 22;
    private static final byte WJ_SEAL = 23;
    private static final byte WJ_REVERSE = 24;
    private static final byte WJ_BREAK = 25;

    private static final String SHADOW_IMG = "zixiu/images/monsters/heartmind_shadow.png";
    private static final String COLOR_IMG = "zixiu/images/monsters/heartmind.png";

    private static final float DEATH_TOTAL = 1.8F;

    private Texture shadowImg;
    private Texture colorImg;

    /** 纯视觉：一阶段灰影 → 二阶段彩图 → 三阶段更盛的墨火。逻辑阶段始终看 HP。 */
    private boolean phase2Visual;
    private boolean phase3Visual;
    private float fireTimer;

    /** 旧稿快照；只影响招式选择，不参与数值。 */
    private OldDraft draft;
    /** 本场固定的四模式之一；战斗内不切换。 */
    private OldDraft.Mode mode;

    /** 60% / 30% 各一次觉醒；阶段由 HP 推导，不存额外血条。 */
    private boolean awakened;
    private boolean awakened3;

    /** 二阶段有限观察：玩家连续出同类型牌时换一次招。 */
    private AbstractCard.CardType lastPlayerType;
    private int playerRepeat;
    private boolean pendingReaction;
    private AbstractCard.CardType pendingReactionType;
    private boolean reacted;

    /** 模式循环的下标；每打一回合前进一格。 */
    private int modeStep;

    // 四模式状态
    private int chengFeng;
    private int jieFeng;
    private int tuiYan;
    private int fengShi;
    private int jie;
    private int attackPlays;
    private int skillPlays;
    private int powerPlays;

    /** 战斗内引擎识别；模式为妄机时使用。 */
    private int engineEnergy;
    private int engineDraw;
    private int engineBlock;
    private int engineGrowth;
    private final Map<String, Integer> fightCards = new HashMap<String, Integer>();

    /** 被动削攻每回合只触发一次。 */
    private boolean passiveWeakUsed;

    /** 旧稿护体：本回合已失去生命 / 受击格挡 / 凡庸只发一次。 */
    private int damageThisTurn;
    private int cardsPlayedForNormality;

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
        this.addPower(new DamageCapPower(this, Math.max(1, this.maxHealth * 20 / 100)));
        this.addPower(new DamageResistancePower(this, DAMAGE_RESIST_PERCENT));
        this.shadowImg = ImageMaster.loadImage(SHADOW_IMG);
        this.colorImg = ImageMaster.loadImage(COLOR_IMG);
        this.img = this.shadowImg;
        this.phase2Visual = false;
        this.phase3Visual = false;
        this.fireTimer = 0.0F;
        this.awakened = false;
        this.awakened3 = false;
        this.playerRepeat = 0;
        OldDraftTracker.applyPending();
        this.draft = OldDraftTracker.LIVE.snapshot();
        this.mode = this.draft == null ? OldDraft.Mode.DUAN_FENG : this.draft.mode;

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

    /** 低于 60% 进入二阶段；阶段本身不存任何隐藏计数器。 */
    /** 60% 以下进入改写。 */
    public boolean isPhase2() {
        return this.currentHealth > 0 && this.currentHealth * 10 < this.maxHealth * 6;
    }

    /** 30% 以下进入妄造。 */
    public boolean isStage3() {
        return this.currentHealth > 0 && this.currentHealth * 10 < this.maxHealth * 3;
    }

    /** 1 临摹，2 改写，3 妄造；只由当前 HP 推导。 */
    public int stage() {
        if (this.currentHealth <= 0) {
            return 1;
        }
        if (this.currentHealth * 10 < this.maxHealth * 3) {
            return 3;
        }
        if (this.currentHealth * 10 < this.maxHealth * 6) {
            return 2;
        }
        return 1;
    }

    public OldDraft.Mode mode() {
        return this.mode;
    }

    /** 仅开发调试：战斗内强制切换模式。 */
    public void setMode(OldDraft.Mode mode) {
        if (mode != null) {
            this.mode = mode;
            this.modeStep = 0;
            this.rollMove();
            this.createIntent();
        }
    }

    @Override
    public void usePreBattleAction() {
        if (!this.topCardName.isEmpty()) {
            sayText("我替你把一路走来的字都收好了。你最常写的，还是「"
                    + this.topCardName + "」。");
        } else {
            say(DIALOG_INTRO);
        }
        say(modeDialog());
    }

    private int modeDialog() {
        switch (this.mode) {
            case DUAN_FENG:
                return DIALOG_DF;
            case QIAN_FENG:
                return DIALOG_QF;
            case SHI_GU:
                return DIALOG_SG;
            default:
                return DIALOG_WJ;
        }
    }

    /** 觉醒演出开始时播放在 {@link HeartmindAwakening} 里调用，避免 render 兜底路径排 action。 */
    public void sayAwakening(int stage) {
        say(stage >= 3 ? DIALOG_AWAKEN3 : DIALOG_AWAKEN);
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
        switch (this.mode) {
            case DUAN_FENG:
                setDuanFengMove();
                break;
            case QIAN_FENG:
                setQianFengMove();
                break;
            case SHI_GU:
                setShiGuMove();
                break;
            default:
                setWangJiMove();
                break;
        }
    }

    /** 断锋：蓄锋 → 反斩 → 守锋 → 破锋。 */
    private void setDuanFengMove() {
        int s = stage();
        if (this.chengFeng >= 4 && this.modeStep % 4 != 1) {
            setNamedMove(MOVE_DF_COUNTER, DF_COUNTER, Intent.ATTACK,
                    10 + 3 * this.chengFeng + s);
            return;
        }
        switch (this.modeStep % 4) {
            case 0:
                setNamedMove(MOVE_DF_WINDUP, DF_WINDUP, Intent.DEFEND);
                break;
            case 1:
                setNamedMove(MOVE_DF_COUNTER, DF_COUNTER, Intent.ATTACK,
                        10 + 3 * this.chengFeng + s);
                break;
            case 2:
                setNamedMove(MOVE_DF_GUARD, DF_GUARD, Intent.DEFEND);
                break;
            default:
                setNamedMove(MOVE_DF_BREAK, DF_BREAK, Intent.ATTACK_DEBUFF,
                        14 + 4 * this.chengFeng + 2 * s);
                break;
        }
    }

    /** 千锋：护体 → 连斩 → 截势 → 破阵。 */
    private void setQianFengMove() {
        int s = stage();
        if (this.fengShi >= 4 && this.modeStep % 4 != 3) {
            setNamedMove(MOVE_QF_BREAK, QF_BREAK, Intent.ATTACK_DEBUFF,
                    8 + 3 * this.fengShi + s);
            return;
        }
        switch (this.modeStep % 4) {
            case 0:
                setNamedMove(MOVE_QF_GUARD, QF_GUARD, Intent.DEFEND);
                break;
            case 1:
                setNamedMove(MOVE_QF_SLASH, QF_SLASH, Intent.ATTACK,
                        5 + s, 3 + s, true);
                break;
            case 2:
                setNamedMove(MOVE_QF_GATHER, QF_GATHER, Intent.DEFEND_BUFF);
                break;
            default:
                setNamedMove(MOVE_QF_BREAK, QF_BREAK, Intent.ATTACK_DEBUFF,
                        8 + 3 * this.fengShi + s);
                break;
        }
    }

    /** 蚀骨：蚀身 → 化劫 → 侵蚀 → 归劫。 */
    private void setShiGuMove() {
        int s = stage();
        if (this.jie >= 6 && this.modeStep % 4 != 3) {
            setNamedMove(MOVE_SG_RETURN, SG_RETURN, Intent.ATTACK,
                    10 + 3 * s + 2 * this.jie + strengthAmount());
            return;
        }
        switch (this.modeStep % 4) {
            case 0:
                setNamedMove(MOVE_SG_ERODE, SG_ERODE, Intent.DEBUFF);
                break;
            case 1:
                setNamedMove(MOVE_SG_CLEANSE, SG_CLEANSE, Intent.DEFEND);
                break;
            case 2:
                setNamedMove(MOVE_SG_CORRODE, SG_CORRODE, Intent.DEFEND_BUFF);
                break;
            default:
                setNamedMove(MOVE_SG_RETURN, SG_RETURN, Intent.ATTACK,
                        10 + 3 * s + 2 * strengthAmount());
                break;
        }
    }

    /** 妄机：观机 → 封演 → 逆演 → 破演。 */
    private void setWangJiMove() {
        int s = stage();
        if (this.tuiYan >= 12 && this.modeStep % 4 != 3) {
            setNamedMove(MOVE_WJ_BREAK, WJ_BREAK, Intent.ATTACK_DEBUFF,
                    10 + 3 * s + 2 * this.tuiYan);
            return;
        }
        switch (this.modeStep % 4) {
            case 0:
                setNamedMove(MOVE_WJ_OBSERVE, WJ_OBSERVE, Intent.DEFEND);
                break;
            case 1:
                setNamedMove(MOVE_WJ_SEAL, WJ_SEAL, Intent.DEBUFF);
                break;
            case 2:
                setNamedMove(MOVE_WJ_REVERSE, WJ_REVERSE, Intent.DEFEND_BUFF);
                break;
            default:
                setNamedMove(MOVE_WJ_BREAK, WJ_BREAK, Intent.ATTACK_DEBUFF,
                        10 + 3 * s + 2 * this.tuiYan);
                break;
        }
    }

    private int strengthAmount() {
        AbstractPower p = getPower(StrengthPower.POWER_ID);
        return p == null ? 0 : p.amount;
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
        this.modeStep++;
        this.passiveWeakUsed = false;
        this.damageThisTurn = 0;
        if (!this.saidKnown && !isPhase2()) {
            this.saidKnown = true;
            say(DIALOG_KNOWN);
        } else if (!this.saidPhase2 && isPhase2()) {
            this.saidPhase2 = true;
            say(DIALOG_LAST_WORD);
        }

        int s = stage();
        switch (this.nextMove) {
            case DF_WINDUP:
                addToBottom(new GainBlockAction(this, this, 14 + 4 * s));
                addChengFeng(1);
                break;
            case DF_COUNTER:
                addToBottom(new DamageAction(p,
                        new DamageInfo(this, 10 + 3 * this.chengFeng + s,
                                DamageInfo.DamageType.NORMAL),
                        AbstractGameAction.AttackEffect.SLASH_HEAVY));
                addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, 2, true), 2));
                clearChengFeng();
                break;
            case DF_GUARD:
                addToBottom(new GainBlockAction(this, this, 20 + 4 * s));
                if (s >= 2) {
                    addChengFeng(1);
                }
                break;
            case DF_BREAK:
                addToBottom(new DamageAction(p,
                        new DamageInfo(this, 14 + 4 * this.chengFeng + 2 * s,
                                DamageInfo.DamageType.NORMAL),
                        AbstractGameAction.AttackEffect.SLASH_DIAGONAL));
                addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, 2, true), 2));
                halveChengFeng();
                break;

            case QF_GUARD:
                addToBottom(new GainBlockAction(this, this, 8 + 2 * s));
                addJieFeng(2 + s);
                break;
            case QF_SLASH:
                for (int i = 0; i < 3 + s; i++) {
                    addToBottom(new DamageAction(p,
                            new DamageInfo(this, 5 + s, DamageInfo.DamageType.NORMAL),
                            AbstractGameAction.AttackEffect.SLASH_DIAGONAL));
                }
                break;
            case QF_GATHER:
                addToBottom(new GainBlockAction(this, this, 8 + 2 * s));
                addToBottom(new ApplyPowerAction(this, this, new StrengthPower(this, 1), 1));
                addJieFeng(1);
                break;
            case QF_BREAK:
                addToBottom(new DamageAction(p,
                        new DamageInfo(this, 8 + 3 * this.fengShi + s,
                                DamageInfo.DamageType.NORMAL),
                        AbstractGameAction.AttackEffect.SLASH_HEAVY));
                addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, 2, true), 2));
                this.fengShi = 0;
                syncFengShi();
                break;

            case SG_ERODE:
                addToBottom(new ApplyPowerAction(p, this,
                        new BurnPower(p, 2 + s), 2 + s));
                addToBottom(new ApplyPowerAction(p, this,
                        new WeakPower(p, 1, true), 1));
                break;
            case SG_CLEANSE:
                int removed = cleanseDot(3 + s);
                addToBottom(new GainBlockAction(this, this, 8 + 2 * s));
                if (removed > 0) {
                    addToBottom(new ApplyPowerAction(this, this,
                            new StrengthPower(this, 1 + removed / 2), 1 + removed / 2));
                    this.jie = Math.max(0, this.jie - (removed + 1) / 2);
                    syncJie();
                }
                // 净化后的破绽：Boss 自身短暂易伤，玩家可以抓这个窗口
                addToBottom(new ApplyPowerAction(this, this,
                        new VulnerablePower(this, 2, false), 2));
                addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, 2, true), 2));
                break;
            case SG_CORRODE:
                addToBottom(new ApplyPowerAction(this, this,
                        new StrengthPower(this, 1 + s), 1 + s));
                addToBottom(new ApplyPowerAction(p, this,
                        new WeakPower(p, 1 + s, true), 1 + s));
                break;
            case SG_RETURN:
                addToBottom(new DamageAction(p,
                        new DamageInfo(this, 10 + 3 * s + 2 * this.jie + strengthAmount(),
                                DamageInfo.DamageType.NORMAL),
                        AbstractGameAction.AttackEffect.FIRE));
                addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, 2, true), 2));
                this.jie /= 2;
                syncJie();
                break;

            case WJ_OBSERVE:
                addToBottom(new GainBlockAction(this, this, 8 + 2 * s));
                addTuiYan(1 + s);
                break;
            case WJ_SEAL:
                addToBottom(new GainBlockAction(this, this, 6));
                sealCurrentEngine(p);
                addTuiYan(1);
                break;
            case WJ_REVERSE:
                int copiedBlock = Math.min(12,
                        Math.max(0, p.currentBlock / 2));
                addToBottom(new GainBlockAction(this, this, 6 + copiedBlock));
                if (strengthAmountOf(p) > 0) {
                    addToBottom(new ApplyPowerAction(this, this,
                            new StrengthPower(this, 1), 1));
                }
                addTuiYan(1);
                break;
            case WJ_BREAK:
                addToBottom(new DamageAction(p,
                        new DamageInfo(this, 10 + 3 * s + 2 * this.tuiYan,
                                DamageInfo.DamageType.NORMAL),
                        AbstractGameAction.AttackEffect.SLASH_HEAVY));
                addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, 2, true), 2));
                if (this.engineDraw >= Math.max(this.engineEnergy, this.engineGrowth)
                        && this.engineDraw > 0) {
                    addToBottom(new ApplyPowerAction(p, this, new DrawReductionPower(p, 1), 1));
                }
                this.tuiYan /= 2;
                syncTuiYan();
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

    private int strengthAmountOf(AbstractCreature creature) {
        AbstractPower p = creature.getPower(StrengthPower.POWER_ID);
        return p == null ? 0 : p.amount;
    }

    /** 蚀骨：只净化有限层，DoT 仍然有效；返回实际净化层数。 */
    private int cleanseDot(int budget) {
        int removed = drainPower(ExposurePower.POWER_ID, budget);
        removed += drainPower(BurnPower.POWER_ID, budget - removed);
        return removed;
    }

    private int drainPower(String id, int max) {
        if (max <= 0) {
            return 0;
        }
        AbstractPower p = getPower(id);
        if (p == null || p.amount <= 0) {
            return 0;
        }
        int take = Math.min(p.amount, max);
        p.amount -= take;
        if (p.amount <= 0) {
            this.powers.remove(p);
        } else {
            p.updateDescription();
        }
        return take;
    }

    /** 妄机封演：按战斗内最主要的引擎类型压制，不做永久封锁。 */
    private void sealCurrentEngine(AbstractPlayer p) {
        int max = Math.max(Math.max(this.engineEnergy, this.engineDraw),
                Math.max(this.engineBlock, this.engineGrowth));
        if (max <= 0) {
            addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, 1, true), 1));
            return;
        }
        if (this.engineDraw == max) {
            // 抽牌循环：下回合少抽 1 张，并压低攻击
            addToBottom(new ApplyPowerAction(p, this, new DrawReductionPower(p, 1), 1));
            addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, 1, true), 1));
        } else if (this.engineEnergy == max) {
            addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, 2, true), 2));
        } else if (this.engineBlock == max) {
            addToBottom(new ApplyPowerAction(p, this, new FrailPower(p, 2, true), 2));
            addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, 1, true), 1));
        } else {
            // 成长引擎：Boss 跟上成长，同时压低玩家攻击
            addToBottom(new ApplyPowerAction(this, this, new StrengthPower(this, 2), 2));
            addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, 1, true), 1));
        }
    }

    private void addChengFeng(int amount) {
        this.chengFeng = Math.min(10, this.chengFeng + amount);
        syncChengFeng();
    }

    private void clearChengFeng() {
        this.chengFeng = 0;
        syncChengFeng();
    }

    private void halveChengFeng() {
        this.chengFeng /= 2;
        syncChengFeng();
    }

    private void syncChengFeng() {
        AbstractPower p = getPower(ChengFengPower.POWER_ID);
        if (this.chengFeng <= 0) {
            if (p != null) {
                this.powers.remove(p);
            }
        } else if (p instanceof ChengFengPower) {
            p.amount = this.chengFeng;
            p.updateDescription();
        } else {
            addPower(new ChengFengPower(this, this.chengFeng));
        }
    }

    private void addJieFeng(int amount) {
        this.jieFeng = Math.min(10, this.jieFeng + amount);
        syncJieFeng();
    }

    private void addTuiYan(int amount) {
        this.tuiYan = Math.min(20, this.tuiYan + amount);
        syncTuiYan();
    }

    private void syncJieFeng() {
        AbstractPower p = getPower(JieFengPower.POWER_ID);
        if (this.jieFeng <= 0) {
            if (p != null) {
                this.powers.remove(p);
            }
        } else if (p instanceof JieFengPower) {
            p.amount = this.jieFeng;
            p.updateDescription();
        } else {
            addPower(new JieFengPower(this, this.jieFeng));
        }
    }

    private void syncTuiYan() {
        AbstractPower p = getPower(TuiYanPower.POWER_ID);
        if (this.tuiYan <= 0) {
            if (p != null) {
                this.powers.remove(p);
            }
        } else if (p instanceof TuiYanPower) {
            p.amount = this.tuiYan;
            p.updateDescription();
        } else {
            addPower(new TuiYanPower(this, this.tuiYan));
        }
    }

    private void syncFengShi() {
        AbstractPower p = getPower(FengShiPower.POWER_ID);
        if (this.fengShi <= 0) {
            if (p != null) {
                this.powers.remove(p);
            }
        } else if (p instanceof FengShiPower) {
            p.amount = this.fengShi;
            p.updateDescription();
        } else {
            addPower(new FengShiPower(this, this.fengShi));
        }
    }

    private void syncJie() {
        AbstractPower p = getPower(HuaJiePower.POWER_ID);
        if (this.jie <= 0) {
            if (p != null) {
                this.powers.remove(p);
            }
        } else if (p instanceof HuaJiePower) {
            p.amount = this.jie;
            p.updateDescription();
        } else {
            addPower(new HuaJiePower(this, this.jie));
        }
    }

    private void addJie(int amount) {
        this.jie = Math.min(20, this.jie + amount);
        syncJie();
    }

    /** 蚀骨：Boss 承受的持续伤害会积累劫。 */
    public void onDotDamage(int amount) {
        if (this.mode == OldDraft.Mode.SHI_GU && amount > 0) {
            addJie(1 + Math.min(2, amount / 5));
        }
    }

    /** 被动削攻：每个 Boss 回合最多一次，避免连续大伤害无限叠虚弱。 */
    private void applyPassiveWeak(int turns) {
        if (this.passiveWeakUsed) {
            return;
        }
        this.passiveWeakUsed = true;
        AbstractPlayer p = AbstractDungeon.player;
        if (p != null) {
            addToBottom(new ApplyPowerAction(p, this, new WeakPower(p, turns, true), turns));
        }
    }

    /** 妄机的战斗内引擎回调；只在该模式下积累。 */
    public static void notifyEngineEnergy(int amount) {
        for (HeartmindMonster boss : activeBosses()) {
            boss.onEngineEnergy(amount);
        }
    }

    public static void notifyEngineDraw(int amount) {
        for (HeartmindMonster boss : activeBosses()) {
            boss.onEngineDraw(amount);
        }
    }

    public static void notifyEngineBlock(int amount) {
        for (HeartmindMonster boss : activeBosses()) {
            boss.onEngineBlock(amount);
        }
    }

    private void onEngineEnergy(int amount) {
        if (this.mode == OldDraft.Mode.WANG_JI && amount > 0) {
            this.engineEnergy = Math.min(9999, this.engineEnergy + amount);
            addTuiYan(Math.max(1, amount / 2));
        }
    }

    private void onEngineDraw(int amount) {
        if (this.mode == OldDraft.Mode.WANG_JI && amount > 0) {
            this.engineDraw = Math.min(9999, this.engineDraw + amount);
            addTuiYan(Math.max(1, amount / 3));
        }
    }

    private void onEngineBlock(int amount) {
        if (this.mode == OldDraft.Mode.WANG_JI && amount > 0) {
            this.engineBlock = Math.min(9999, this.engineBlock + amount);
            addTuiYan(amount / 10);
        }
    }

    private static java.util.List<HeartmindMonster> activeBosses() {
        java.util.List<HeartmindMonster> result = new java.util.ArrayList<HeartmindMonster>();
        if (AbstractDungeon.getMonsters() == null) {
            return result;
        }
        for (AbstractMonster monster : AbstractDungeon.getMonsters().monsters) {
            if (monster instanceof HeartmindMonster) {
                result.add((HeartmindMonster) monster);
            }
        }
        return result;
    }

    private void addToBottom(AbstractGameAction action) {
        AbstractDungeon.actionManager.addToBottom(action);
    }

    @Override
    public void damage(DamageInfo info) {
        boolean playerHit = info != null && info.owner == AbstractDungeon.player
                && info.type != DamageInfo.DamageType.THORNS;

        // 断锋：承锋本身会压低后续单次攻击，玩家不能无成本连续爆发
        if (playerHit && this.mode == OldDraft.Mode.DUAN_FENG && this.chengFeng > 0) {
            info.output = Math.max(0, info.output - Math.min(15, this.chengFeng * 2));
        }

        // 千锋：每一层截锋挡下一次直接攻击的一部分伤害；耗尽后进入破绽
        if (playerHit && this.mode == OldDraft.Mode.QIAN_FENG && this.jieFeng > 0) {
            int reduce = 3 + stage();
            info.output = Math.max(0, info.output - reduce);
            this.jieFeng--;
            syncJieFeng();
            this.fengShi = Math.min(20, this.fengShi + 1);
            syncFengShi();
            if (this.fengShi >= 4) {
                applyPassiveWeak(2);
            }
            if (this.jieFeng == 0) {
                addPower(new VulnerablePower(this, 2, false));
            }
        }

        // 全局伤害抗性：先按百分比减伤，再由旧稿护体封顶
        if (playerHit && !this.isDying && !this.isDead) {
            info.output = (int) Math.ceil(
                    info.output * (100 - DAMAGE_RESIST_PERCENT) / 100.0);
        }

        // 旧稿护体：每回合总损失封顶，防止一两回合被爆发秒杀
        if (playerHit && !this.isDying && !this.isDead) {
            int cap = Math.max(1, this.maxHealth * 20 / 100);
            int remaining = cap - this.damageThisTurn;
            if (remaining <= 0) {
                info.output = 0;
            } else if (info.output > remaining) {
                info.output = remaining;
            }
        }

        super.damage(info);

        if (playerHit && !this.isDying && !this.isDead) {
            this.damageThisTurn += Math.max(0, this.lastDamageTaken);
            // 受击护盾不设上限：多段攻击每一段都会先撞上一小层格挡
            this.addBlock(2 + stage());
        }

        // 断锋：高额单次攻击转化为承锋
        if (playerHit && this.mode == OldDraft.Mode.DUAN_FENG) {
            int actual = Math.max(0, this.lastDamageTaken);
            int threshold = Math.max(15, 25 - 5 * (stage() - 1));
            if (actual >= threshold) {
                addChengFeng(1 + Math.min(2, (actual - threshold) / 20));
                applyPassiveWeak(2);
            }
        }
        checkAwakening();
    }

    @Override
    public void update() {
        super.update();
        // 兜底：毒/灼烧等不走 damage() 的最大生命扣减也能触发觉醒
        checkAwakening();
    }

    private void checkAwakening() {
        if (this.isDying || this.isDead || this.currentHealth <= 0) {
            return;
        }
        if (!this.awakened && isPhase2()) {
            this.awakened = true;
            AbstractDungeon.actionManager.addToBottom(new HeartmindAwakening(this, 2));
        }
        if (this.awakened && !this.awakened3 && isStage3()) {
            this.awakened3 = true;
            AbstractDungeon.actionManager.addToBottom(new HeartmindAwakening(this, 3));
        }
    }

    /** 觉醒动作开始：换装/换景/火焰；视觉只做一次。 */
    public void beginAwakening(int stage) {
        if (stage >= 2 && !this.phase2Visual) {
            this.phase2Visual = true;
            if (this.colorImg != null) {
                this.img = this.colorImg;
            }
            AbstractDungeon.effectList.add(new GiantFireEffect());
        }
        if (stage >= 3 && !this.phase2Visual) {
            this.phase2Visual = true;
            if (this.colorImg != null) {
                this.img = this.colorImg;
            }
            AbstractDungeon.effectList.add(new GiantFireEffect());
        }
        if (stage >= 3 && !this.phase3Visual) {
            this.phase3Visual = true;
            AbstractDungeon.effectList.add(new GiantFireEffect());
        }
    }

    /** 觉醒动作结束：重掷意图，让玩家看到正确的下一步。 */
    public void finishAwakening(int stage) {
        if (!this.isDying && !this.isDead) {
            // 觉醒的可见加压：不是隐藏成长，力量会直接显示在 Buff 栏。
            // 立即加，保证接下来 createIntent 显示的就是加成后的伤害。
            int gain = stage >= 3 ? AWAKEN3_STR : AWAKEN_STR;
            this.addPower(new StrengthPower(this, gain));

            // 千锋：多段攻击要面对荆棘
            if (this.mode == OldDraft.Mode.QIAN_FENG) {
                addToBottom(new ApplyPowerAction(this, this,
                        new ThornsPower(this, stage >= 3 ? 1 : 2), stage >= 3 ? 1 : 2));
            }

            this.rollMove();
            this.createIntent();
        }
    }

    private void onPlayerCard(AbstractCard card) {
        if (card == null) {
            return;
        }
        this.cardsPlayedForNormality++;
        if (this.cardsPlayedForNormality >= 6) {
            this.cardsPlayedForNormality -= 6;
            addToBottom(new MakeTempCardInDrawPileAction(
                    new EtherealNormality(), 1, true, true, false));
        }
        if (card.type == AbstractCard.CardType.ATTACK) {
            this.attackPlays = Math.min(999, this.attackPlays + 1);
        } else if (card.type == AbstractCard.CardType.SKILL) {
            this.skillPlays = Math.min(999, this.skillPlays + 1);
        } else if (card.type == AbstractCard.CardType.POWER) {
            this.powerPlays = Math.min(999, this.powerPlays + 1);
        }
        if (this.mode == OldDraft.Mode.WANG_JI) {
            if (card.cardID != null) {
                Integer old = this.fightCards.get(card.cardID);
                if (old != null) {
                    this.engineGrowth = Math.min(9999, this.engineGrowth + 1);
                    addTuiYan(1);
                }
                this.fightCards.put(card.cardID,
                        Integer.valueOf(old == null ? 1 : old.intValue() + 1));
            }
            if (card.type == AbstractCard.CardType.POWER) {
                this.engineGrowth = Math.min(9999, this.engineGrowth + 2);
                addTuiYan(2);
            }
        }
        if (!this.saidRepeat && this.attackPlays + this.skillPlays + this.powerPlays >= 8) {
            this.saidRepeat = true;
            say(DIALOG_REPEAT);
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
            sb.setColor(1.0F, 0.42F, 0.10F, this.phase3Visual ? 0.62F : 0.45F);
            sb.draw(this.img, this.drawX - w / 2.0F + this.animX,
                    this.drawY + this.animY, w, h);
            sb.setColor(Color.WHITE);
        }
        if (this.phase2Visual) {
            spawnFire();
        }
    }

    /** 视觉换图 + 火焰爆发；只在真实渲染时发生，求解器沙盒不受影响。 */
    private void ensurePhaseVisual() {
        if (this.isDying || this.isDead || !isPhase2()) {
            return;
        }
        if (isStage3() && !this.phase3Visual) {
            beginAwakening(3);
        } else if (!this.phase2Visual) {
            beginAwakening(2);
        }
    }

    private void spawnFire() {
        float dt = Math.min(Gdx.graphics.getDeltaTime(), 0.1F);
        this.fireTimer -= dt;
        if (this.fireTimer > 0.0F) {
            return;
        }
        this.fireTimer = this.phase3Visual ? 0.045F : 0.075F;
        float baseY = this.drawY + 10.0F * Settings.scale;
        int count = this.phase3Visual ? 4 : 2;
        for (int i = 0; i < count; i++) {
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
