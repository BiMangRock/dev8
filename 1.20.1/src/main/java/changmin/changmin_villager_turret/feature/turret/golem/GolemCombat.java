package changmin.changmin_villager_turret.feature.turret.golem;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** 수호자 전투 공용 도구: 적 판정, 범위 안의 적 찾기, 반사·범위 피해 */
final class GolemCombat {

    /** 반사·범위 피해를 주는 중인지. 반사 피해가 다시 반사를 부르는 것을 막습니다. (서버 스레드 전용) */
    private static boolean secondary = false;

    private GolemCombat() {}

    static boolean isSecondary() {
        return secondary;
    }

    static void hurtSecondary(LivingEntity target, DamageSource source, float amount) {
        if (amount <= 0.0F || !target.isAlive()) return;
        boolean prev = secondary;
        secondary = true;
        try {
            target.hurt(source, amount);
        } finally {
            secondary = prev;
        }
    }

    /** 공격해도 되는 적인지 (터렛·플레이어·주민 제외) */
    static boolean isEnemy(Entity e) {
        if (!(e instanceof LivingEntity living) || !living.isAlive()) return false;
        if (IAlly.isAllyEntity(e)) return false;
        return IZombieTribe.isZombieTribe(living) || e instanceof Enemy;
    }

    static boolean isBoss(Entity e) {
        return e instanceof ZombieBossEntity || e instanceof ApostleOfTheEndEntity;
    }

    static List<LivingEntity> enemiesNear(Level level, Vec3 center, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius), GolemCombat::isEnemy);
    }

    /** 물약이 깨지는 소리와 색깔 입자 */
    static void splashFx(LivingEntity target, MobEffectInstance effect) {
        target.level().levelEvent(2002, target.blockPosition(), effect.getEffect().getColor());
    }
}
