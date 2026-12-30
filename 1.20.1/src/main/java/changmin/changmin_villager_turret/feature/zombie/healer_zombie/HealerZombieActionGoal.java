package changmin.changmin_villager_turret.feature.zombie.healer_zombie;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

public class HealerZombieActionGoal extends Goal {
    /** 치유 동작 2초(이어지는 3틱 포함). 도안에서 1.4초에 손을 내밀고 1.7초에 하트가 닿습니다. */
    private static final int LENGTH = 43;
    private static final int RELEASE = 31;
    private static final int ARRIVE = 37;
    /** canUse가 2틱에 한 번 불리므로 120틱. 치유 한 번의 간격은 예전과 같은 약 8초입니다. */
    private static final int COOLDOWN = 60;

    private final HealerZombieEntity healer;
    private LivingEntity target;
    private int tickCounter = 0;
    private int cooldown = 0;

    public HealerZombieActionGoal(HealerZombieEntity healer) {
        this.healer = healer;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.cooldown > 0) {
            this.cooldown--;
            return false;
        }

        if (this.healer.getHealth() <= this.healer.getMaxHealth() * 0.5F) {
            this.target = this.healer;
            return true;
        }

        double range = this.healer.getHealRange();
        List<LivingEntity> targets = this.healer.level().getEntitiesOfClass(
                LivingEntity.class,
                this.healer.getBoundingBox().inflate(range),
                e -> e.isAlive() && IZombieTribe.isZombieTribe(e) && !(e instanceof IAlly)
        );

        LivingEntity worstAlly = null;
        double maxLostHealth = 0;

        for (LivingEntity entity : targets) {
            double lostHealth = entity.getMaxHealth() - entity.getHealth();
            if (lostHealth > maxLostHealth) {
                maxLostHealth = lostHealth;
                worstAlly = entity;
            }
        }

        if (worstAlly != null && maxLostHealth > 0) {
            this.target = worstAlly;
            return true;
        }

        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return this.tickCounter < LENGTH;
    }

    /** 동작과 하트가 맞물리게 매 틱 움직입니다. (그냥 두면 2틱에 한 번) */
    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.tickCounter = 0;
        this.healer.getNavigation().stop();
        this.healer.setHealing(true);
    }

    @Override
    public void tick() {
        if (this.target != null && this.target.isAlive()) {
            this.healer.getLookControl().setLookAt(this.target, 30.0F, 30.0F);
        }

        this.tickCounter++;

        if (this.target == null || !this.target.isAlive() || !(this.healer.level() instanceof ServerLevel serverLevel)) return;
        if (this.tickCounter >= RELEASE && this.tickCounter < ARRIVE) {
            sendHearts(serverLevel, (this.tickCounter - RELEASE) / (double) (ARRIVE - RELEASE));
        }
        if (this.tickCounter == ARRIVE) {
            this.target.heal(this.healer.getHealAmount());
            serverLevel.sendParticles(ParticleTypes.HEART, this.target.getX(), this.target.getY(0.5D) + 0.5D, this.target.getZ(), 5, 0.3D, 0.3D, 0.3D, 0.02D);
            this.healer.playSound(ModSounds.ZOMBIE_HEALER_HEAL.get(), 0.8F, 1.0F);
            this.healer.addXp(1);
        }
    }

    @Override
    public void stop() {
        this.target = null;
        this.tickCounter = 0;
        this.cooldown = COOLDOWN;
        this.healer.setHealing(false);
    }

    /** 내민 손에서 다친 좀비까지 하트가 날아가는 것처럼, 틱마다 조금 더 먼 곳에 하트를 띄웁니다. */
    private void sendHearts(ServerLevel level, double from) {
        Vec3 hand = this.healer.position().add(Vec3.directionFromRotation(0.0F, this.healer.getYHeadRot()).scale(0.9D)).add(0.0D, 1.2D, 0.0D);
        Vec3 path = this.target.position().add(0.0D, this.target.getBbHeight() * 0.6D, 0.0D).subtract(hand);
        for (int i = 0; i < 2; i++) {
            double ratio = from + i * 0.5D / (ARRIVE - RELEASE);
            Vec3 at = hand.add(path.scale(ratio)).add(0.0D, Math.sin(Math.PI * ratio) * 0.4D, 0.0D);
            level.sendParticles(ParticleTypes.HEART, at.x, at.y, at.z, 1, 0.05D, 0.05D, 0.05D, 0.0D);
        }
    }
}
