package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** 끈끈이. 밟은 적의 발이 붙어 아주 느려집니다. 처음 밟힌 때부터 마르기 시작합니다. */
public class StickyTrap extends Trap {

    private static final double REACH = 0.75D;

    public StickyTrap(EntityType<? extends StickyTrap> type, Level level) {
        super(type, level);
    }

    @Override public TrapKind kind() { return TrapKind.STICKY; }
    @Override protected int full() { return TrapsConfig.STICKY_SECONDS.get() * 20; }

    @Override
    protected void watch(ServerLevel level) {
        if (this.left < full() && --this.left <= 0) {
            crumble();
            return;
        }
        for (LivingEntity foe : stepping(REACH)) {
            if (this.left == full()) this.left--;
            int slow = Foes.isBoss(foe) ? Math.min(2, TrapsConfig.STICKY_SLOWNESS.get()) : TrapsConfig.STICKY_SLOWNESS.get();
            MobEffectInstance now = foe.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            if (now == null || now.getAmplifier() < slow - 1 || now.getDuration() < 10) {
                foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, slow - 1, false, false));
            }
            // 뛰어서 벗어나지 못하게 발을 잡아당깁니다
            Vec3 move = foe.getDeltaMovement();
            if (move.y > 0.0D && !Foes.isBoss(foe)) foe.setDeltaMovement(move.x * 0.5D, 0.0D, move.z * 0.5D);
            if ((foe.tickCount + foe.getId()) % 14 == 0) foe.playSound(SoundEvents.HONEY_BLOCK_STEP, 0.7F, 0.8F + this.random.nextFloat() * 0.2F);
        }
    }

    @Override
    protected void show() {
        if (this.tickCount % 3 != 0) return;
        for (LivingEntity foe : stepping(REACH)) {
            double side = this.random.nextBoolean() ? 0.16D : -0.16D, turn = Math.toRadians(foe.yBodyRot);
            double x = foe.getX() + Math.cos(turn) * side, z = foe.getZ() + Math.sin(turn) * side;
            this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.HONEY_BLOCK.defaultBlockState()), x, this.getY() + 0.12D, z, 0.0D, 0.05D, 0.0D);
            this.level().addParticle(ParticleTypes.LANDING_HONEY, x, this.getY() + 0.08D, z, 0.0D, 0.0D, 0.0D);
        }
    }
}
