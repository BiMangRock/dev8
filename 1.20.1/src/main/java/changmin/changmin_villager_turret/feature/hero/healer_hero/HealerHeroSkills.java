package changmin.changmin_villager_turret.feature.hero.healer_hero;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** 힐러 영웅의 기술. 동작이 알맞은 순간에 닿았을 때 {@link HealerHeroEntity}가 부릅니다. */
final class HealerHeroSkills {

    /** 도안에서 토템이 내려앉는 앞쪽 거리(블록) */
    private static final double TOTEM_DISTANCE = 0.85D;
    /** 탈것에 앉아 놓을 때는 탈것의 옆으로 비켜 놓습니다. */
    private static final double RIDE_TOTEM_DISTANCE = 1.7D;
    private static final double HEART_SPEED = 0.3D;
    private static final double FAN_DEGREES = 8.0D;

    private HealerHeroSkills() {}

    static void placeTotem(HealerHeroEntity hero) {
        HealerTurretEntity turret = ModEntityTypes.HEALER_TURRET.get().create(hero.level());
        if (turret == null) return;
        Vec3 spot = hero.position().add(Vec3.directionFromRotation(0.0F, hero.getMount().isMounted() ? hero.yBodyRot - 60.0F : hero.yBodyRot)
                .scale(hero.getMount().isMounted() ? RIDE_TOTEM_DISTANCE : TOTEM_DISTANCE));
        turret.moveTo(spot.x, spot.y, spot.z, hero.yBodyRot, 0.0F);
        boolean blocked = !hero.level().noCollision(turret)
                || !hero.level().getEntitiesOfClass(HealerTurretEntity.class, turret.getBoundingBox()).isEmpty();
        if (blocked) {
            double x = hero.getX() + (hero.getRandom().nextDouble() - 0.5D) * 4.0D;
            double z = hero.getZ() + (hero.getRandom().nextDouble() - 0.5D) * 4.0D;
            turret.moveTo(x, hero.getY(), z, hero.yBodyRot, 0.0F);
            if (!hero.level().noCollision(turret)) turret.moveTo(hero.getX(), hero.getY(), hero.getZ(), hero.yBodyRot, 0.0F);
        }
        turret.setOwnerUUID(hero.getUUID());
        hero.level().addFreshEntity(turret);
        hero.playSound(ModSounds.HERO_HEALER_TOTEM.get(), 1.0F, 1.0F);
        hero.trackSummonedTurret(turret.getUUID());
    }

    /** 레벨만큼의 하트를 부채꼴로 쏩니다. */
    static void shootHearts(HealerHeroEntity hero, LivingEntity target) {
        int count = Math.max(1, hero.getHeroLevel());
        Vec3 start = hero.position().add(0.0D, hero.getEyeHeight() - 0.3D, 0.0D);
        Vec3 aim = target.position().add(0.0D, target.getEyeHeight() * 0.8D, 0.0D).subtract(start).normalize();
        for (int i = 0; i < count; i++) {
            Vec3 dir = aim.yRot((float) Math.toRadians((i - (count - 1) / 2.0D) * -FAN_DEGREES));
            LoveProjectileEntity heart = new LoveProjectileEntity(hero.level(), hero, hero.getHeroLevel());
            heart.setPos(start.add(dir.scale(0.6D)));
            heart.setDeltaMovement(dir.scale(HEART_SPEED));
            hero.level().addFreshEntity(heart);
        }
    }
}
