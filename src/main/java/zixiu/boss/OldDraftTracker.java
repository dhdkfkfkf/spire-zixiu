package zixiu.boss;

import basemod.BaseMod;
import basemod.abstracts.CustomSavable;
import com.megacrit.cardcrawl.cards.AbstractCard;
import com.megacrit.cardcrawl.dungeons.AbstractDungeon;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import zixiu.character.ZixiuCharacter;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 「旧稿」：整局爬塔期间玩家战斗习惯的轻量记录。
 *
 * <p>它是 Run 级数据，不是每场战斗/每回合状态。用静态 + {@code PilotStatics} 镜像：
 * 求解器沙盒里模拟出牌/合拆会写进来，出沙盒时由现有 capture/restore 还原，不需要求解器专门适配。
 *
 * <p>上限约 200 个事件，卡牌计数图最多保留若干常见牌；Boss 战开始时生成不可变快照。
 */
public final class OldDraftTracker {

    private static final Logger logger = LogManager.getLogger(OldDraftTracker.class);

    public static final String SAVE_KEY = "zixiu:oldDraft";
    private static final int MAX_EVENTS = 200;
    private static final int TOP_CARDS = 5;

    /** 当前 Run 的记录。求解器通过 PilotStatics 快照/还原。 */
    public static final OldDraftTracker LIVE = new OldDraftTracker();

    private int events;
    private int attack;
    private int skill;
    private int power;
    private int fusions;
    private int splits;
    private int chains;
    private int exposures;
    private int burns;

    // 整局战斗遥测：用于四模式评分，不做数值惩罚
    private int hits;
    private int peakHit;
    private int bigHits;
    private int burstDamage;
    private int totalDamage;
    private int dotDamage;
    private int energyGained;
    private int cardsDrawn;
    private int blockGained;
    private int powersPlayed;
    private int repeatedPlays;

    private final Map<String, Integer> cards = new HashMap<String, Integer>();

    /** 读档先放这里，等玩家/开局就绪后合并进 LIVE。 */
    private static String pending;

    /** 开发测试用：强制下一场心魔使用某个模式。 */
    public static OldDraft.Mode forcedMode;

    private OldDraftTracker() {
    }

    // ---- 采样 ----

    public void recordCard(AbstractCard card) {
        if (card == null || this.events >= MAX_EVENTS) {
            return;
        }
        this.events++;
        if (card.type == AbstractCard.CardType.ATTACK) {
            this.attack++;
        } else if (card.type == AbstractCard.CardType.SKILL) {
            this.skill++;
        } else if (card.type == AbstractCard.CardType.POWER) {
            this.power++;
            this.recordPowerPlayed();
        }
        if (card.cardID != null) {
            Integer old = this.cards.get(card.cardID);
            if (old != null) {
                this.recordRepeat();
            }
            this.cards.put(card.cardID, Integer.valueOf(old == null ? 1 : old.intValue() + 1));
        }
    }

    public void recordFusion() {
        if (this.events < MAX_EVENTS) {
            this.events++;
            this.fusions++;
        }
    }

    public void recordSplit() {
        if (this.events < MAX_EVENTS) {
            this.events++;
            this.splits++;
        }
    }

    public void recordChain() {
        if (this.events < MAX_EVENTS) {
            this.events++;
            this.chains++;
        }
    }

    public void recordExposure() {
        if (this.events < MAX_EVENTS) {
            this.events++;
            this.exposures++;
        }
    }

    public void recordBurn() {
        if (this.events < MAX_EVENTS) {
            this.events++;
            this.burns++;
        }
    }

    /** 玩家对敌人的一次命中：output 为格挡前伤害，actual 为实际扣血。 */
    public void recordHit(int output, int actual) {
        if (output <= 0) {
            return;
        }
        this.hits = cap(this.hits + 1);
        if (actual > this.peakHit) {
            this.peakHit = actual;
        }
        if (actual >= 25) {
            this.bigHits = cap(this.bigHits + 1);
            this.burstDamage = cap(this.burstDamage + actual);
        }
        this.totalDamage = cap(this.totalDamage + Math.max(0, actual));
    }

    public void recordDotDamage(int amount) {
        if (amount > 0) {
            this.dotDamage = cap(this.dotDamage + amount);
        }
    }

    public void recordEnergyGained(int amount) {
        if (amount > 0) {
            this.energyGained = cap(this.energyGained + amount);
        }
    }

    public void recordCardsDrawn(int amount) {
        if (amount > 0) {
            this.cardsDrawn = cap(this.cardsDrawn + amount);
        }
    }

    public void recordBlockGained(int amount) {
        if (amount > 0) {
            this.blockGained = cap(this.blockGained + amount);
        }
    }

    public void recordPowerPlayed() {
        this.powersPlayed = cap(this.powersPlayed + 1);
    }

    public void recordRepeat() {
        this.repeatedPlays = cap(this.repeatedPlays + 1);
    }

    private static int cap(int value) {
        return Math.min(999999, value);
    }

    /** 开发用：一行打印当前整局遥测和最终模式。 */
    public String debugSummary() {
        OldDraft snapshot = snapshot();
        return "mode=" + snapshot.mode
                + " style=" + snapshot.style
                + " hits=" + hits + " peak=" + peakHit + " big=" + bigHits
                + " total=" + totalDamage + " dot=" + dotDamage
                + " energy=" + energyGained + " draw=" + cardsDrawn
                + " block=" + blockGained + " powers=" + powersPlayed
                + " repeats=" + repeatedPlays + " chains=" + chains
                + " fusions=" + fusions + " splits=" + splits;
    }

    // ---- 快照 ----

    public OldDraft snapshot() {
        List<Map.Entry<String, Integer>> top = topCards();
        String topId = top.isEmpty() ? null : top.get(0).getKey();
        return new OldDraft(this.attack, this.skill, this.power,
                this.fusions, this.splits, this.chains, this.exposures, this.burns,
                topId, selectMode());
    }

    /**
     * 四模式评分。四项都只是行为倾向，不做隐藏数值惩罚；
     * 没有任何有效数据时返回 null，由 OldDraft 按旧稿风格稳定回退。
     */
    private OldDraft.Mode selectMode() {
        if (forcedMode != null) {
            return forcedMode;
        }
        int played = this.attack + this.skill + this.power;
        double burst = this.peakHit / 3.0
                + this.bigHits
                + (this.totalDamage > 0
                ? this.burstDamage * 5.0 / this.totalDamage : 0.0);
        // 千锋看的是“每张攻击牌打出的额外段数”，而不是总命中数；
        // 否则任何卡组都会因为一路打怪而把命中数堆高。
        double multi = Math.max(0, this.hits - this.attack) * 10.0
                / Math.max(1, this.attack)
                + this.chains * 0.2;
        double dot = (this.totalDamage > 0
                ? this.dotDamage * 30.0 / this.totalDamage : 0.0)
                + (this.exposures + this.burns) * 10.0 / Math.max(1, played);
        // 引擎按“每张牌产生的资源”归一，避免长局自动把妄机推到最高分
        double engine = played == 0 ? 0.0
                : (this.energyGained * 2.0
                + this.cardsDrawn * 2.0
                + this.blockGained * 0.3
                + this.powersPlayed * 10.0
                + this.repeatedPlays * 4.0
                + (this.fusions + this.splits) * 3.0) / played;

        double max = Math.max(Math.max(burst, multi), Math.max(dot, engine));
        if (max <= 0.0001) {
            return null;
        }
        // 稳定 tie-break：同一分数按固定顺序，不随机
        if (Math.abs(burst - max) < 0.0001) {
            return OldDraft.Mode.DUAN_FENG;
        }
        if (Math.abs(multi - max) < 0.0001) {
            return OldDraft.Mode.QIAN_FENG;
        }
        if (Math.abs(dot - max) < 0.0001) {
            return OldDraft.Mode.SHI_GU;
        }
        return OldDraft.Mode.WANG_JI;
    }

    private List<Map.Entry<String, Integer>> topCards() {
        List<Map.Entry<String, Integer>> list =
                new ArrayList<Map.Entry<String, Integer>>(this.cards.entrySet());
        Collections.sort(list, new Comparator<Map.Entry<String, Integer>>() {
            @Override
            public int compare(Map.Entry<String, Integer> a, Map.Entry<String, Integer> b) {
                return b.getValue().intValue() - a.getValue().intValue();
            }
        });
        if (list.size() > TOP_CARDS) {
            return new ArrayList<Map.Entry<String, Integer>>(list.subList(0, TOP_CARDS));
        }
        return list;
    }

    // ---- 镜像 ----

    public OldDraftTracker copy() {
        OldDraftTracker copy = new OldDraftTracker();
        copy.events = this.events;
        copy.attack = this.attack;
        copy.skill = this.skill;
        copy.power = this.power;
        copy.fusions = this.fusions;
        copy.splits = this.splits;
        copy.chains = this.chains;
        copy.exposures = this.exposures;
        copy.burns = this.burns;
        copy.hits = this.hits;
        copy.peakHit = this.peakHit;
        copy.bigHits = this.bigHits;
        copy.burstDamage = this.burstDamage;
        copy.totalDamage = this.totalDamage;
        copy.dotDamage = this.dotDamage;
        copy.energyGained = this.energyGained;
        copy.cardsDrawn = this.cardsDrawn;
        copy.blockGained = this.blockGained;
        copy.powersPlayed = this.powersPlayed;
        copy.repeatedPlays = this.repeatedPlays;
        copy.cards.putAll(this.cards);
        return copy;
    }

    public void copyFrom(OldDraftTracker source) {
        this.events = source.events;
        this.attack = source.attack;
        this.skill = source.skill;
        this.power = source.power;
        this.fusions = source.fusions;
        this.splits = source.splits;
        this.chains = source.chains;
        this.exposures = source.exposures;
        this.burns = source.burns;
        this.hits = source.hits;
        this.peakHit = source.peakHit;
        this.bigHits = source.bigHits;
        this.burstDamage = source.burstDamage;
        this.totalDamage = source.totalDamage;
        this.dotDamage = source.dotDamage;
        this.energyGained = source.energyGained;
        this.cardsDrawn = source.cardsDrawn;
        this.blockGained = source.blockGained;
        this.powersPlayed = source.powersPlayed;
        this.repeatedPlays = source.repeatedPlays;
        this.cards.clear();
        this.cards.putAll(source.cards);
    }

    public void reset() {
        this.events = 0;
        this.attack = 0;
        this.skill = 0;
        this.power = 0;
        this.fusions = 0;
        this.splits = 0;
        this.chains = 0;
        this.exposures = 0;
        this.burns = 0;
        this.hits = 0;
        this.peakHit = 0;
        this.bigHits = 0;
        this.burstDamage = 0;
        this.totalDamage = 0;
        this.dotDamage = 0;
        this.energyGained = 0;
        this.cardsDrawn = 0;
        this.blockGained = 0;
        this.powersPlayed = 0;
        this.repeatedPlays = 0;
        this.cards.clear();
    }

    private void merge(OldDraftTracker other) {
        this.events = Math.min(MAX_EVENTS, this.events + other.events);
        this.attack += other.attack;
        this.skill += other.skill;
        this.power += other.power;
        this.fusions += other.fusions;
        this.splits += other.splits;
        this.chains += other.chains;
        this.exposures += other.exposures;
        this.burns += other.burns;
        this.hits += other.hits;
        this.peakHit = Math.max(this.peakHit, other.peakHit);
        this.bigHits += other.bigHits;
        this.burstDamage += other.burstDamage;
        this.totalDamage += other.totalDamage;
        this.dotDamage += other.dotDamage;
        this.energyGained += other.energyGained;
        this.cardsDrawn += other.cardsDrawn;
        this.blockGained += other.blockGained;
        this.powersPlayed += other.powersPlayed;
        this.repeatedPlays += other.repeatedPlays;
        for (Map.Entry<String, Integer> entry : other.cards.entrySet()) {
            Integer old = this.cards.get(entry.getKey());
            this.cards.put(entry.getKey(), Integer.valueOf(
                    old == null ? entry.getValue().intValue()
                            : old.intValue() + entry.getValue().intValue()));
        }
    }

    // ---- 存档 ----

    public String encode() {
        StringBuilder sb = new StringBuilder();
        sb.append(this.events).append(',').append(this.attack).append(',')
                .append(this.skill).append(',').append(this.power).append(',')
                .append(this.fusions).append(',').append(this.splits).append(',')
                .append(this.chains).append(',').append(this.exposures).append(',')
                .append(this.burns).append(',')
                .append(this.hits).append(',').append(this.peakHit).append(',')
                .append(this.bigHits).append(',').append(this.burstDamage).append(',')
                .append(this.totalDamage).append(',').append(this.dotDamage).append(',')
                .append(this.energyGained).append(',').append(this.cardsDrawn).append(',')
                .append(this.blockGained).append(',').append(this.powersPlayed).append(',')
                .append(this.repeatedPlays).append('|');
        boolean first = true;
        for (Map.Entry<String, Integer> entry : topCards()) {
            if (!first) {
                sb.append(',');
            }
            first = false;
            sb.append(entry.getKey()).append(':').append(entry.getValue());
        }
        return sb.toString();
    }

    public static OldDraftTracker decode(String raw) {
        OldDraftTracker tracker = new OldDraftTracker();
        if (raw == null || raw.isEmpty()) {
            return tracker;
        }
        try {
            int bar = raw.indexOf('|');
            String head = bar < 0 ? raw : raw.substring(0, bar);
            String[] parts = head.split(",");
            if (parts.length >= 6) {
                tracker.events = Integer.parseInt(parts[0].trim());
                tracker.attack = Integer.parseInt(parts[1].trim());
                tracker.skill = Integer.parseInt(parts[2].trim());
                tracker.power = Integer.parseInt(parts[3].trim());
                tracker.fusions = Integer.parseInt(parts[4].trim());
                tracker.splits = Integer.parseInt(parts[5].trim());
                if (parts.length >= 9) {
                    tracker.chains = Integer.parseInt(parts[6].trim());
                    tracker.exposures = Integer.parseInt(parts[7].trim());
                    tracker.burns = Integer.parseInt(parts[8].trim());
                }
                if (parts.length >= 20) {
                    tracker.hits = Integer.parseInt(parts[9].trim());
                    tracker.peakHit = Integer.parseInt(parts[10].trim());
                    tracker.bigHits = Integer.parseInt(parts[11].trim());
                    tracker.burstDamage = Integer.parseInt(parts[12].trim());
                    tracker.totalDamage = Integer.parseInt(parts[13].trim());
                    tracker.dotDamage = Integer.parseInt(parts[14].trim());
                    tracker.energyGained = Integer.parseInt(parts[15].trim());
                    tracker.cardsDrawn = Integer.parseInt(parts[16].trim());
                    tracker.blockGained = Integer.parseInt(parts[17].trim());
                    tracker.powersPlayed = Integer.parseInt(parts[18].trim());
                    tracker.repeatedPlays = Integer.parseInt(parts[19].trim());
                }
            }
            if (bar >= 0 && bar + 1 < raw.length()) {
                for (String pair : raw.substring(bar + 1).split(",")) {
                    int colon = pair.lastIndexOf(':');
                    if (colon > 0 && colon + 1 < pair.length()) {
                        String id = pair.substring(0, colon);
                        int count = Integer.parseInt(pair.substring(colon + 1).trim());
                        if (count > 0) {
                            tracker.cards.put(id, Integer.valueOf(count));
                        }
                    }
                }
            }
        } catch (Throwable t) {
            logger.warn("[zixiu] old draft decode failed, use empty: " + t);
            tracker.reset();
        }
        return tracker;
    }

    /** 新局重置；读档的 pending 合并进来。 */
    public static void beginRun() {
        if (pending != null) {
            LIVE.merge(decode(pending));
            pending = null;
        } else {
            LIVE.reset();
        }
    }

    /** 读档 pending 可能在 beginRun 之后才到；Boss 开始前再合并一次。 */
    public static void applyPending() {
        if (pending == null) {
            return;
        }
        String raw = pending;
        pending = null;
        LIVE.merge(decode(raw));
    }

    public static void registerSaveField() {
        BaseMod.addSaveField(SAVE_KEY, new CustomSavable<String>() {
            @Override
            public String onSave() {
                if (!(AbstractDungeon.player instanceof ZixiuCharacter)) {
                    return "";
                }
                return LIVE.encode();
            }

            @Override
            public void onLoad(String value) {
                if (value != null && !value.isEmpty()) {
                    pending = value;
                }
            }

            @Override
            public Type savedType() {
                return String.class;
            }
        });
    }
}
