package changmin.changmin_villager_turret.feature.turret.golem;

import changmin.changmin_villager_turret.combat.fx.FxAction;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import changmin.changmin_villager_turret.storm.StormStrikes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** 철골렘이 땅을 내려찍어 만든 운석 구덩이. 피해는 골렘이 따로 주고, 땅은 화면에서만 파입니다. */
public final class GolemSlam {

    /** storm/client/Slam이 그립니다. */
    public static final String MODEL = "golem_slam";
    private static final double SECONDS = 2.5D;
    /** 크기 1인 구덩이의 반지름과, 그때의 피해 범위(블록) */
    private static final double PIT = 1.35D, REACH = 3.4D;

    private GolemSlam() {}

    static void land(ServerLevel level, LivingEntity golem, float radius, @Nullable LivingEntity target) {
        double size = Mth.clamp(radius / REACH, 0.7D, 1.25D);
        Vec3 way = target != null ? target.position().subtract(golem.position()) : Vec3.directionFromRotation(0.0F, golem.yBodyRot);
        way = way.multiply(1.0D, 0.0D, 1.0D);
        way = way.lengthSqr() < 0.01D ? Vec3.directionFromRotation(0.0F, golem.yBodyRot) : way.normalize();
        // 주먹이 닿는 앞쪽. 골렘은 구덩이의 가장자리에 섭니다
        Vec3 at = StormStrikes.onGround(level, golem.position().add(way.scale(golem.getBbWidth() * 0.5D + PIT * size * 0.9D)));
        FxEntity.once(level, MODEL, at, golem.yBodyRot, SECONDS, golem, FxAction.NONE).size((float) size).spawn();
    }
}
