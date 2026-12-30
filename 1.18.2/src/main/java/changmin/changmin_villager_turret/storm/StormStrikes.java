package changmin.changmin_villager_turret.storm;

import changmin.changmin_villager_turret.combat.fx.FxAction;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 번개 마법사 궁극기의 낙뢰를 고르고 내보냅니다. 피해는 터렛이 따로 주고, 여기서는 보이는 것과 소리만 맡습니다.
 * 땅을 파는 큰 낙뢰는 몇 줄기만 치고, 나머지 적에게는 가는 번개가 떨어집니다. 적이 많아도 화면이 하얘지지 않습니다.
 */
public final class StormStrikes {

    public static final String PREFIX = "wizard_storm/";
    public static final String STRIKE = "wizard_storm/strike";
    public static final String ZAP = "wizard_storm/zap";
    /** 큰 낙뢰가 떨어지기 전에 땅이 먼저 전기를 띠는 시간(틱). 터렛이 피해를 주는 간격과 같습니다. */
    public static final int WARN = 5;

    private static final double STRIKE_SECONDS = 2.75D;
    private static final double ZAP_SECONDS = 0.4D;
    private static final int PER_VOLLEY = 2;
    private static final int MOST_STRIKES = 9;
    private static final int MOST_ZAPS = 8;
    /** 구덩이끼리 겹치지 않게 두는 거리 */
    private static final double APART = 1.7D;

    private final List<FxEntity> strikes = new ArrayList<>();
    private Set<Integer> due = new HashSet<>();

    /** 번개가 한 차례 떨어질 때. last면 다음 차례가 없습니다. */
    public void volley(ServerLevel level, LivingEntity wizard, List<LivingEntity> victims, boolean last) {
        this.strikes.removeIf(Entity::isRemoved);
        int zaps = 0;
        for (LivingEntity victim : victims) {
            if (this.due.contains(victim.getId()) || zaps >= MOST_ZAPS) continue;
            zaps++;
            FxEntity.once(level, ZAP, victim.position(), 0.0F, ZAP_SECONDS, wizard, FxAction.NONE).spawn();
        }
        if (zaps > 0) sound(level, victims.get(0).position(), false);

        Set<Integer> next = new HashSet<>();
        if (!last) {
            for (LivingEntity victim : victims) {
                if (next.size() >= PER_VOLLEY || this.strikes.size() >= MOST_STRIKES) break;
                if (!victim.isAlive() || this.isCrowded(victim.position())) continue;
                next.add(victim.getId());
                this.strikes.add(FxEntity.once(level, STRIKE, victim.position(), 0.0F, STRIKE_SECONDS, wizard, StormStrikes::fall).attach(victim).spawn());
            }
        }
        this.due = next;
    }

    private boolean isCrowded(Vec3 at) {
        for (FxEntity strike : this.strikes) if (strike.position().distanceToSqr(at) < APART * APART) return true;
        return false;
    }

    /** 적을 따라다니다가 떨어지는 순간 땅에 박힙니다. */
    private static void fall(FxEntity fx, ServerLevel level) {
        if (fx.tickCount != WARN) return;
        fx.release();
        fx.setPos(onGround(level, fx.position()));
        sound(level, fx.position(), true);
    }

    /** 바로 아래 땅의 겉면. 가까이에 땅이 없으면 그 자리 그대로 */
    public static Vec3 onGround(ServerLevel level, Vec3 at) {
        BlockPos.MutableBlockPos below = new BlockPos.MutableBlockPos(at.x, at.y, at.z);
        for (int i = 0; i < 4; i++, below.move(0, -1, 0)) {
            double top = level.getBlockState(below).getCollisionShape(level, below).max(net.minecraft.core.Direction.Axis.Y);
            if (top > 0.0D && below.getY() + top <= at.y + 0.6D) return new Vec3(at.x, below.getY() + top, at.z);
        }
        return at;
    }

    private static void sound(ServerLevel level, Vec3 at, boolean big) {
        float pitch = 0.85F + level.random.nextFloat() * 0.35F;
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.NEUTRAL, big ? 1.6F : 0.5F, big ? pitch * 0.8F : pitch * 1.4F);
        if (big) level.playSound(null, at.x, at.y, at.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.NEUTRAL, 1.2F, pitch);
    }
}
