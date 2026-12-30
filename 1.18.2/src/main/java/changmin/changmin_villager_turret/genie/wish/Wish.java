package changmin.changmin_villager_turret.genie.wish;

import changmin.changmin_villager_turret.genie.GenieConfig;
import net.minecraftforge.common.ForgeConfigSpec;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/** 지니가 들어주는 소원. 이름과 설명은 언어 파일의 changmin_villager_turret.wish.(id) 와 .desc */
public enum Wish {
    POWER("power", Grade.COMMON, 14, Needs.TURRETS, () -> GenieConfig.POWER_SECONDS, () -> GenieConfig.POWER_PERCENT),
    HEAL("heal", Grade.COMMON, 14, Needs.TURRETS),
    SPEED("speed", Grade.COMMON, 14, Needs.TURRETS, () -> GenieConfig.SPEED_SECONDS, () -> GenieConfig.SPEED_PERCENT),
    EMERALD("emerald", Grade.COMMON, 13, Needs.NOTHING, () -> GenieConfig.EMERALDS),
    SHIELD("shield", Grade.COMMON, 13, Needs.TURRETS, () -> GenieConfig.SHIELD_SECONDS, () -> GenieConfig.SHIELD_PERCENT),
    RAIN("rain", Grade.RARE, 8, Needs.NOTHING),
    ICE("ice", Grade.RARE, 8, Needs.ENEMIES, () -> GenieConfig.ICE_SECONDS),
    TOKEN("token", Grade.JACKPOT, 4, Needs.TOKEN),
    GREED("greed", Grade.PRANK, 6, Needs.ENEMIES, () -> GenieConfig.MASK_PERCENT, () -> GenieConfig.MASK_REWARD),
    CHICKEN("chicken", Grade.PRANK, 3, Needs.CHICKENS),
    SECRET("secret", Grade.PRANK, 3, Needs.NOTHING);

    /** 구슬과 카드의 모양 */
    public enum Grade {
        COMMON("common", "good"), RARE("rare", "big"), JACKPOT("jackpot", "big"), PRANK("prank", "prank");

        public final String id;
        public final String look;

        Grade(String id, String look) {
            this.id = id;
            this.look = look;
        }
    }

    /** 이것이 없으면 쓸모없는 소원이라 내놓지 않습니다. */
    enum Needs { NOTHING, TURRETS, ENEMIES, CHICKENS, TOKEN }

    public final String id;
    public final Grade grade;
    public final int defaultWeight;
    final Needs needs;
    private final Supplier<ForgeConfigSpec.IntValue>[] numbers;

    @SafeVarargs
    Wish(String id, Grade grade, int defaultWeight, Needs needs, Supplier<ForgeConfigSpec.IntValue>... numbers) {
        this.id = id;
        this.grade = grade;
        this.defaultWeight = defaultWeight;
        this.needs = needs;
        this.numbers = numbers;
    }

    @Nullable
    public static Wish byId(String id) {
        for (Wish wish : values()) if (wish.id.equals(id)) return wish;
        return null;
    }

    public boolean isPrank() {
        return this.grade == Grade.PRANK;
    }

    public String nameKey() {
        return "changmin_villager_turret.wish." + this.id;
    }

    public String textKey() {
        return this.nameKey() + ".desc";
    }

    /** 설명에 들어갈 숫자 (설정값) */
    public Object[] textNumbers() {
        Object[] values = new Object[this.numbers.length];
        for (int i = 0; i < values.length; i++) values[i] = this.numbers[i].get().get();
        return values;
    }
}
