package changmin.changmin_villager_turret.mounts.client;

import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.mounts.GuardKind;
import changmin.changmin_villager_turret.mounts.HeroGuardEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

class HeroGuardRenderer extends UnitGeoRenderer<HeroGuardEntity> {

    HeroGuardRenderer(EntityRendererProvider.Context context, GuardKind kind) {
        super(context, kind.id, kind.flies ? 0.3F : 0.4F);
    }

    /** 작은 점에서 자라나는 동작으로 이어지는 동안 다 자란 모습이 잠깐 비치지 않게 합니다. */
    @Override
    public void render(HeroGuardEntity guard, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        if (guard.tickCount <= UnitAnimator.TRANSITION_TICKS) return;
        super.render(guard, yaw, partialTick, pose, buffer, light);
    }
}
