package changmin.changmin_villager_turret.feature.turret.plasma_wizard;

import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

/** 플라즈마 구: 크기 업그레이드만큼 크게 그립니다. */
public class PlasmaOrbRenderer extends FlyingGeoRenderer<PlasmaOrbEntity> {

    public PlasmaOrbRenderer(EntityRendererProvider.Context context) {
        super(context, "plasma_orb", 1.0F);
    }

    @Override
    public float getWidthScale(PlasmaOrbEntity orb) {
        return orb.getOrbScale();
    }

    @Override
    public float getHeightScale(PlasmaOrbEntity orb) {
        return orb.getOrbScale();
    }
}
