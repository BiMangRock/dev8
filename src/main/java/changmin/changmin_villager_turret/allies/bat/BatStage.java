package changmin.changmin_villager_turret.allies.bat;

import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.phys.Vec3;

/** 황금 박쥐의 성장 네 단계. 모델은 golden_bat_1~4, 탄환은 gold_shot_1~4 입니다. */
public enum BatStage {
    BABY(1.5D, 0.75D, 2.0D, 0.8F, 1.2F, 62, 19, 13, 0.0D, 0.0D, 0.0F),
    IRON(1.2D, 0.6D, 2.4D, 1.0F, 1.4F, 56, 24, 16, 0.0D, 0.0D, 0.0F),
    CROWNED(1.5D, 0.75D, 3.0D, 1.3F, 1.7F, 48, 31, 19, 7.4D, 0.56D, 1.02F),
    AMETHYST(1.8D, 0.9D, 3.6D, 1.6F, 2.0F, 44, 38, 22, 9.6D, 0.64D, 1.35F);

    /** 도안의 32칸 = 1블록 */
    private static final double UNIT = 1.0D / 32.0D;

    public final UnitAction hurt = new UnitAction("hurt", 1.0D);
    public final UnitAction shoot;
    public final UnitAction breath = new UnitAction("breath", 3.8D);
    public final UnitAction cocoon = new UnitAction("cocoon", 1.4D);
    public final UnitAction burst;
    public final UnitAnimationSet animations;
    public final EntityDimensions size;
    /** 땅에서 떠 있는 높이 */
    public final double altitude;
    private final double mouthHeight;
    private final double mouthForward;
    /** 브레스가 닿는 길이와 벌어지는 정도. 브레스가 없으면 0 */
    public final double breathLength;
    public final double breathOpen;
    public final float breathScale;

    BatStage(double shootSeconds, double spitSeconds, double burstSeconds, float width, float height, int altitude, int mouthHeight,
             int mouthForward, double breathLength, double breathOpen, float breathScale) {
        this.shoot = new UnitAction("shoot", shootSeconds, spitSeconds);
        this.burst = new UnitAction("burst", burstSeconds);
        this.animations = UnitAnimationSet.of(this.hurt, this.shoot, this.breath, this.cocoon, this.burst);
        this.size = EntityDimensions.scalable(width, height);
        this.altitude = altitude * UNIT;
        this.mouthHeight = mouthHeight * UNIT;
        this.mouthForward = mouthForward * UNIT;
        this.breathLength = breathLength;
        this.breathOpen = breathOpen;
        this.breathScale = breathScale;
    }

    public int number() {
        return this.ordinal() + 1;
    }

    public boolean hasBreath() {
        return this.breathLength > 0.0D;
    }

    Vec3 mouth(Vec3 feet, float yaw) {
        return feet.add(-Mth.sin(yaw * Mth.DEG_TO_RAD) * this.mouthForward, this.mouthHeight, Mth.cos(yaw * Mth.DEG_TO_RAD) * this.mouthForward);
    }

    static BatStage byIndex(int index) {
        return values()[Mth.clamp(index, 0, values().length - 1)];
    }

    static BatStage forLevel(int level) {
        if (level >= AlliesConfig.BAT_AMETHYST_LEVEL.get()) return AMETHYST;
        if (level >= AlliesConfig.BAT_CROWN_LEVEL.get()) return CROWNED;
        return level >= AlliesConfig.BAT_IRON_LEVEL.get() ? IRON : BABY;
    }
}
