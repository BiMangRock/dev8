package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** 터렛 수리 키트. 상자가 열리고 공구가 날아가 둘레의 터렛을 모두 고칩니다. */
public class RepairKitEntity extends ToolProp {

    /** 상자가 열리기 시작하는 틱, 공구가 날아가는 틱, 터렛이 고쳐지는 틱, 사라지는 틱 */
    public static final int OPEN = 6;
    private static final int THROW = OPEN + 9;
    private static final int HEAL = OPEN + 21;
    public static final int LIFE = OPEN + 62;

    public RepairKitEntity(EntityType<? extends RepairKitEntity> type, Level level) {
        super(type, level);
    }

    static void place(ServerLevel level, Vec3 at, float yaw) {
        RepairKitEntity kit = new RepairKitEntity(TrapsEntities.REPAIR_KIT.get(), level);
        kit.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        level.addFreshEntity(kit);
        kit.sound(SoundEvents.WOOD_PLACE, 1.0F, 0.8F);
    }

    /** 이 자리에서 고칠 수 있는 다친 터렛 */
    static List<LivingEntity> broken(Level level, Vec3 at) {
        double range = TrapsConfig.REPAIR_RANGE.get();
        return level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(range),
                turret -> TurretOwnership.isOwnable(turret) && turret.isAlive() && turret.getHealth() < turret.getMaxHealth() && turret.distanceToSqr(at) <= range * range);
    }

    @Override
    protected void work(ServerLevel level) {
        int age = this.age();
        if (age == OPEN) sound(SoundEvents.CHEST_OPEN, 1.0F, 1.2F);
        if (age == THROW) {
            for (LivingEntity turret : broken(level, this.position())) throwTools(level, turret);
        }
        if (age == HEAL) {
            List<LivingEntity> turrets = broken(level, this.position());
            turrets.forEach(turret -> fix(level, turret));
            if (!turrets.isEmpty()) sound(ModSounds.TURRET_COMMON_UPGRADE.get(), 1.0F, 1.1F);
        }
        if (age >= LIFE) {
            level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.3D, this.getZ(), 8, 0.3D, 0.2D, 0.3D, 0.02D);
            this.discard();
        }
    }

    /** 상자에서 터렛까지 이어지는 별 */
    private void throwTools(ServerLevel level, LivingEntity turret) {
        Vec3 from = this.position().add(0.0D, 0.9D, 0.0D), to = turret.position().add(0.0D, turret.getBbHeight() * 0.6D, 0.0D);
        for (int i = 0; i <= 10; i++) {
            double k = i / 10.0D;
            Vec3 at = from.add(to.subtract(from).scale(k)).add(0.0D, 4.0D * k * (1.0D - k), 0.0D);
            level.sendParticles(ModParticles.LEVELUP_STAR.get(), at.x, at.y, at.z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
        }
    }

    private static void fix(ServerLevel level, LivingEntity turret) {
        turret.heal(turret.getMaxHealth());
        level.sendParticles(ModParticles.HEAL_PLUS.get(), turret.getX(), turret.getY() + turret.getBbHeight() * 0.6D, turret.getZ(), 12, 0.4D, 0.6D, 0.4D, 0.0D);
        if (turret instanceof AnimatedUnit unit && unit.animationSet().actions().contains(UnitAnimationSet.CHEER)) unit.getAnimator().playIfFree(UnitAnimationSet.CHEER);
    }
}
