package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.api.ShotUpgrades;
import changmin.changmin_villager_turret.feature.hero.healer_hero.LoveProjectileEntity;
import changmin.changmin_villager_turret.feature.turret.goddess_of_flame.GoddessFireballEntity;
import changmin.changmin_villager_turret.feature.turret.golem.GuardianSnowball;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningProjectileEntity;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaOrbEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TurretTridentEntity;
import changmin.changmin_villager_turret.feature.turret.villager_turret.TurretArrow;
import changmin.changmin_villager_turret.feature.zombie.angel_zombie.AngelZombieArrow;
import changmin.changmin_villager_turret.feature.zombie.assassin2.SwordGhoulEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossArrow;
import changmin.changmin_villager_turret.feature.zombie.zombie_commander.ZombieCommanderProjectile;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;

/** 투사체 12종과 강화 효과. 앞의 8가지는 아군, 뒤의 4가지는 좀비 진영의 것입니다. */
public enum ShotKind {
    FROST(ShotUpgrades.FROST, "frost_field", 5.2D),
    POISON(ShotUpgrades.POISON, "toxic_bloom", 5.8D),
    WATER(ShotUpgrades.WATER, "whirlpool", 5.4D),
    ARROW(ShotUpgrades.ARROW, "arrow_rain", 5.2D),
    PLASMA(ShotUpgrades.PLASMA, "plasma_blackhole", 4.6D),
    HEART(ShotUpgrades.HEART, "heal_garden", 6.0D),
    BOLT(ShotUpgrades.BOLT, "thunder_strike", 3.4D),
    FIRE(ShotUpgrades.FIRE, "flame_pillar", 4.9D),
    MAGGOT(null, "maggot_nest", 5.6D),
    LIGHT(null, "light_brand", 5.2D),
    GHOUL(null, "space_rift", 4.8D),
    BONE(null, "bone_cage", 5.0D);

    /** 상점에서 산 단계의 이름. 좀비 진영의 투사체는 null */
    @Nullable
    public final String upgrade;
    public final String field;
    public final double seconds;

    ShotKind(@Nullable String upgrade, String field, double seconds) {
        this.upgrade = upgrade;
        this.field = field;
        this.seconds = seconds;
    }

    public boolean isEnemy() {
        return this.upgrade == null;
    }

    @Nullable
    public static ShotKind of(Entity shot) {
        if (shot instanceof GuardianSnowball ball) return ball.modelName().equals("guardian_potion") ? POISON : FROST;
        if (shot instanceof TurretTridentEntity) return WATER;
        if (shot instanceof TurretArrow) return ARROW;
        if (shot instanceof PlasmaOrbEntity) return PLASMA;
        if (shot instanceof LoveProjectileEntity) return HEART;
        if (shot instanceof LightningProjectileEntity) return BOLT;
        if (shot instanceof GoddessFireballEntity) return FIRE;
        if (shot instanceof ZombieCommanderProjectile) return MAGGOT;
        if (shot instanceof AngelZombieArrow) return LIGHT;
        if (shot instanceof SwordGhoulEntity) return GHOUL;
        if (shot instanceof ZombieBossArrow) return BONE;
        return null;
    }
}
