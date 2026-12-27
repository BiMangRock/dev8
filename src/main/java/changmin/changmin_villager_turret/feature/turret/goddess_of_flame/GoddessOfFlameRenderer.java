package changmin.changmin_villager_turret.feature.turret.goddess_of_flame;

import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public class GoddessOfFlameRenderer extends UnitGeoRenderer<GoddessOfFlameEntity> {

    public GoddessOfFlameRenderer(EntityRendererProvider.Context context) {
        super(context, "goddess_of_flame", 0.4F);
    }

    /** 쓰러지는 동작이 도안에 없어 바닐라처럼 옆으로 눕습니다. */
    @Override
    protected float getDeathMaxRotation(GoddessOfFlameEntity entity) {
        return 90.0F;
    }
}
