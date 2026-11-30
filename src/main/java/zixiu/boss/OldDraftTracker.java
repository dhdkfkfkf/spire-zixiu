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
    private final Map<String, Integer> cards = new HashMap<String, Integer>();

    /** 读档先放这里，等玩家/开局就绪后合并进 LIVE。 */
    private static String pending;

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
        }
        if (card.cardID != null) {
            Integer old = this.cards.get(card.cardID);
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

    // ---- 快照 ----

    public OldDraft snapshot() {
        List<Map.Entry<String, Integer>> top = topCards();
        String topId = top.isEmpty() ? null : top.get(0).getKey();
        return new OldDraft(this.attack, this.skill, this.power,
                this.fusions, this.splits, this.chains, this.exposures, this.burns, topId);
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
                .append(this.burns).append('|');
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
