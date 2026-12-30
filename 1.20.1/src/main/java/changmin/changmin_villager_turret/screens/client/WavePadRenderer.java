package changmin.changmin_villager_turret.screens.client;

import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import changmin.changmin_villager_turret.screens.pad.WavePadEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import software.bernie.geckolib.cache.object.BakedGeoModel;

import java.util.List;

/** 웨이브 시작 발판. 못 막은 단계를 다시 할 때는 검과 방패 대신 RE 표지판을 띄웁니다. */
final class WavePadRenderer extends FlyingGeoRenderer<WavePadEntity> {

    WavePadRenderer(EntityRendererProvider.Context context, float scale) {
        super(context, "wave_pad", scale);
    }

    @Override
    protected void arrange(BakedGeoModel model, WavePadEntity pad, float partialTick) {
        for (String bone : List.of("sword_r", "sword_l", "shield")) model.getBone(bone).ifPresent(it -> it.setHidden(pad.isRetry()));
        model.getBone("retry").ifPresent(it -> it.setHidden(!pad.isRetry()));
    }
}
