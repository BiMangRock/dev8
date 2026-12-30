package changmin.changmin_villager_turret.genie.client;

import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;

import java.util.function.Function;

/** 엔티티마다 크기가 다른 물건의 렌더러 */
class SizedGeoRenderer<T extends Entity & GeoAnimatable> extends FlyingGeoRenderer<T> {

    private final Function<T, Float> size;

    SizedGeoRenderer(EntityRendererProvider.Context context, Function<T, String> name, Function<T, Float> size) {
        super(context, name, 1.0F);
        this.size = size;
    }

    @Override public float getWidthScale(T entity) { return this.size.apply(entity); }
    @Override public float getHeightScale(T entity) { return this.size.apply(entity); }
}
