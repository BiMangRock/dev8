package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;

/** 덥석 꽃. 가까이 온 좀비 하나를 통째로 삼키고 씹다가 뼈를 뱉습니다. 씹는 동안에는 다른 좀비를 물지 못합니다. */
public class SnapPlant extends Trap {

    private static final double NOTICE = 1.8D;
    private static final double BITE_REACH = 2.6D;
    private static final int BITE = 7;
    private static final int SPIT = BITE + 49;

    @Nullable
    private LivingEntity prey;
    private int chewed = -1;

    public SnapPlant(EntityType<? extends SnapPlant> type, Level level) {
        super(type, level);
    }

    @Override public TrapKind kind() { return TrapKind.PLANT; }
    @Override protected int full() { return TrapsConfig.PLANT_USES.get(); }

    @Override
    protected void watch(ServerLevel level) {
        this.prey = Foes.around(level, this.position(), NOTICE, 2.0D, true).stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (this.prey == null) return;
        Vec3 to = this.prey.position().subtract(this.position());
        this.setYRot((float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90.0F);
        use(BITE, TrapsConfig.PLANT_REST.get() * 20);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel server) || !this.isAlive()) return;
        if (this.prey != null && this.prey.isAlive() && !Foes.isBoss(this.prey)) Foes.hold(this.prey);
        if (this.chewed < 0) return;
        this.chewed++;
        if (this.chewed % 9 == 4 && this.chewed < SPIT - BITE - 6) sound(SoundEvents.GENERIC_EAT, 0.8F, 0.7F);
        if (this.chewed == SPIT - BITE) spit(server);
    }

    @Override
    protected void strike(ServerLevel level) {
        LivingEntity foe = this.prey;
        this.prey = null;
        if (foe == null || !foe.isAlive() || foe.distanceToSqr(this) > BITE_REACH * BITE_REACH) return;
        sound(SoundEvents.EVOKER_FANGS_ATTACK, 0.9F, 1.1F);
        if (Foes.isBoss(foe) || foe.getMaxHealth() > TrapsConfig.PLANT_LIMIT.get()) {
            hurt(foe, TrapsConfig.PLANT_BITE.get());
            wear();
            return;
        }
        level.sendParticles(ParticleTypes.POOF, foe.getX(), foe.getY() + 1.0D, foe.getZ(), 8, 0.2D, 0.4D, 0.2D, 0.02D);
        Foes.hurt(foe, this, credit(), Float.MAX_VALUE);
        // 삼킨 몸이 바닥에 남아 쓰러지지 않게 바로 치웁니다
        if (foe.isDeadOrDying()) foe.discard();
        this.chewed = 0;
    }

    private void spit(ServerLevel level) {
        this.chewed = -1;
        Vec3 way = Vec3.directionFromRotation(0.0F, this.getYRot());
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.BONE)), this.getX() + way.x * 0.7D, this.getY() + 1.1D, this.getZ() + way.z * 0.7D, 14, 0.12D, 0.1D, 0.12D, 0.14D);
        sound(SoundEvents.PLAYER_BURP, 1.0F, 0.7F);
        wear();
    }
}
