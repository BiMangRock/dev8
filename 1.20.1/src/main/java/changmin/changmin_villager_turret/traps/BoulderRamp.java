package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** 구르는 바위. 앞길에 적이 들어서면 문이 열리고 바위가 굴러 내려갑니다. 잠시 뒤 새 바위가 올라옵니다. */
public class BoulderRamp extends Trap {

    /** 문이 열리고 바위가 움직이기 시작하는 틱 */
    static final int GATE = 5;
    /** 새 바위가 땅에서 올라오는 틱 */
    static final int RISE = 16;
    private static final double LANE = 1.0D;

    public BoulderRamp(EntityType<? extends BoulderRamp> type, Level level) {
        super(type, level);
    }

    @Override public TrapKind kind() { return TrapKind.BOULDER; }
    @Override protected int full() { return TrapsConfig.BOULDER_USES.get(); }
    @Override protected boolean canPack() { return !isResting(); }

    @Override
    protected void watch(ServerLevel level) {
        if (this.tickCount % 4 == 0 && isLaneBusy()) use(GATE, TrapsConfig.BOULDER_REST.get() * 20);
    }

    private boolean isLaneBusy() {
        Vec3 way = Vec3.directionFromRotation(0.0F, this.getYRot());
        double reach = Math.min(10.0D, TrapsConfig.BOULDER_REACH.get());
        List<LivingEntity> foes = this.level().getEntitiesOfClass(LivingEntity.class, new AABB(this.position(), this.position().add(way.scale(reach))).inflate(1.5D, 2.0D, 1.5D), Foes::isEnemy);
        for (LivingEntity foe : foes) {
            Vec3 to = foe.position().subtract(this.position());
            double ahead = to.dot(way);
            if (ahead > 1.0D && ahead < reach && Math.abs(to.x * way.z - to.z * way.x) < LANE) return true;
        }
        return false;
    }

    @Override
    protected void strike(ServerLevel level) {
        sound(SoundEvents.WOODEN_TRAPDOOR_OPEN, 1.0F, 0.7F);
        TrapBoulderEntity.roll(this);
        wear();
    }

    /** 화면: 경사 위의 바위가 제자리보다 얼마나 낮은지(블록, 0 이하). 굴러가고 없으면 NaN */
    public double loaded(float partialTick) {
        double since = sinceUse(partialTick), rest = TrapsConfig.BOULDER_REST.get() * 20.0D;
        if (since < GATE + 3 || since >= rest) return 0.0D;
        return since < rest - RISE ? Double.NaN : -1.6D * (1.0D - (since - rest + RISE) / RISE);
    }
}
