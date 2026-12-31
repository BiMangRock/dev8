package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.dare.devil.TrueDevilEntity;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/** 전투 묶음이 함께 쓰는 판정: 적과 아군, 보스, 범위 찾기, 피해, 끌어당기기 */
public final class Foes {

    private static final String HELD_UNTIL = "cvt_combat_held";
    private static final int GROUND_SEARCH = 8;

    private Foes() {}

    /** 터렛 쪽에서 본 적. 터렛이 노리는 대상과 같습니다. */
    public static boolean isEnemy(Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive()
                && IZombieTribe.isZombieTribe(living) && !IAlly.isAllyEntity(entity);
    }

    public static boolean isAlly(Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && !living.isSpectator() && IAlly.isAllyEntity(entity);
    }

    public static boolean isBoss(Entity entity) {
        return entity instanceof ZombieBossEntity || entity instanceof ApostleOfTheEndEntity || entity instanceof TrueDevilEntity;
    }

    /** 바닥이 center인 원기둥 안의 생물 */
    public static List<LivingEntity> around(Level level, Vec3 center, double radius, double height, boolean enemies) {
        AABB box = new AABB(center.x - radius, center.y - 1.0D, center.z - radius, center.x + radius, center.y + height, center.z + radius);
        return level.getEntitiesOfClass(LivingEntity.class, box, living -> {
            if (!(enemies ? isEnemy(living) : isAlly(living))) return false;
            double dx = living.getX() - center.x;
            double dz = living.getZ() - center.z;
            double reach = radius + living.getBbWidth() * 0.5D;
            return dx * dx + dz * dz <= reach * reach;
        });
    }

    /** 터렛이 준 피해로 칩니다. 연달아 맞아도 무적 시간에 막히지 않습니다. */
    public static boolean hurt(LivingEntity victim, Entity direct, @Nullable Entity owner, double amount) {
        if (amount <= 0.0D || !victim.isAlive()) return false;
        victim.invulnerableTime = 0;
        return victim.hurt(direct.damageSources().indirectMagic(direct, owner == null ? direct : owner), (float) amount);
    }

    /** 효과가 몸을 붙들고 있는 동안: 길찾기를 멈추고 때리지 못합니다. 매 틱 부릅니다. */
    public static void hold(LivingEntity victim) {
        victim.getPersistentData().putLong(HELD_UNTIL, victim.level().getGameTime() + 2L);
        victim.fallDistance = 0.0F;
        if (victim instanceof Mob mob) mob.getNavigation().stop();
    }

    public static boolean isHeld(Entity entity) {
        return entity.getPersistentData().getLong(HELD_UNTIL) >= entity.level().getGameTime();
    }

    /** 붙들고 그 자리로 끌고 갑니다. */
    public static void pull(LivingEntity victim, Vec3 to, double strength, double maxSpeed) {
        hold(victim);
        Vec3 move = to.subtract(victim.position()).scale(strength);
        if (move.lengthSqr() > maxSpeed * maxSpeed) move = move.normalize().scale(maxSpeed);
        launch(victim, move);
    }

    /** center에서 바깥으로 튕겨 냅니다. */
    public static void fling(LivingEntity victim, Vec3 center, double out, double up) {
        Vec3 away = new Vec3(victim.getX() - center.x, 0.0D, victim.getZ() - center.z);
        if (away.lengthSqr() < 1.0E-4D) away = new Vec3(victim.getRandom().nextDouble() - 0.5D, 0.0D, victim.getRandom().nextDouble() - 0.5D);
        away = away.normalize().scale(out);
        launch(victim, new Vec3(away.x, up, away.z));
    }

    private static void launch(LivingEntity victim, Vec3 motion) {
        victim.setDeltaMovement(motion);
        victim.hasImpulse = true;
        victim.hurtMarked = true;
    }

    /** 맞은 자리 아래의 땅. 가까이에 땅이 없으면 그 자리 */
    public static Vec3 ground(Level level, Vec3 from, @Nullable Entity ignore) {
        Vec3 top = from.add(0.0D, 0.6D, 0.0D);
        if (level.getBlockState(BlockPos.containing(top)).blocksMotion()) top = from;
        BlockHitResult hit = level.clip(new ClipContext(top, from.add(0.0D, -GROUND_SEARCH, 0.0D),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, ignore));
        return hit.getType() == HitResult.Type.MISS ? from : hit.getLocation();
    }
}
