package zixiu.boss;

/**
 * Boss 战开始时从 {@link OldDraftTracker} 生成的不可变快照。
 *
 * <p>只用来挑招式/表现，不参与数值计算，也不按玩家的强牌额外加难度。
 */
public final class OldDraft {

    public enum Style {
        BALANCED,
        AGGRESSIVE,
        DEFENSIVE,
        TECHNICAL
    }

    public final Style style;
    public final String topCardId;
    public final int attack;
    public final int skill;
    public final int power;
    public final int fusions;
    public final int splits;
    public final int chains;
    public final int exposures;
    public final int burns;

    OldDraft(int attack, int skill, int power, int fusions, int splits,
             int chains, int exposures, int burns, String topCardId) {
        this.attack = attack;
        this.skill = skill;
        this.power = power;
        this.fusions = fusions;
        this.splits = splits;
        this.chains = chains;
        this.exposures = exposures;
        this.burns = burns;
        this.topCardId = topCardId;
        this.style = styleOf(attack, skill, power, fusions, splits, chains);
    }

    public static OldDraft empty() {
        return new OldDraft(0, 0, 0, 0, 0, 0, 0, 0, null);
    }

    private static Style styleOf(int attack, int skill, int power,
                                 int fusions, int splits, int chains) {
        int total = attack + skill + power;
        int technical = fusions + splits + chains / 2;
        if (total == 0 && technical == 0) {
            return Style.BALANCED;
        }
        // 拆合明显多于普通出牌 → 技术型
        if (technical >= 8 && technical * 2 >= total) {
            return Style.TECHNICAL;
        }
        if (attack > skill * 1.3F) {
            return Style.AGGRESSIVE;
        }
        if (skill > attack * 1.3F) {
            return Style.DEFENSIVE;
        }
        return Style.BALANCED;
    }
}
