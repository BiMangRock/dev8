package changmin.changmin_villager_turret.genie.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.core.snapshot.BoneSnapshot;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.model.provider.GeoModelProvider;
import software.bernie.geckolib3.renderers.geo.IGeoRenderer;
import software.bernie.geckolib3.resource.GeckoLibCache;

/** 엔티티 없이 도안 모델을 가만히 있는 자세로 그립니다. (머리에 쓴 가면, 둘레를 도는 칼날, 손에 든 램프) */
final class StillArt implements IGeoRenderer<String> {

    private static final StillArt DRAWER = new StillArt();

    private MultiBufferSource buffer;

    private StillArt() {}

    static void draw(String name, PoseStack pose, MultiBufferSource buffer, int light) {
        GeoModel model = GeckoLibCache.getInstance().getGeoModels().get(file("geo/" + name + ".geo.json"));
        if (model == null) return;
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(DRAWER.getTextureLocation(name)));
        for (GeoBone bone : model.topLevelBones) {
            rest(bone);
            DRAWER.renderRecursively(bone, pose, consumer, light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
    }

    private static ResourceLocation file(String path) {
        return new ResourceLocation(changmin_villager_turret.MODID, path);
    }

    /** 같은 모델을 쓰는 엔티티가 남긴 자세를 지웁니다. */
    private static void rest(GeoBone bone) {
        BoneSnapshot start = bone.getInitialSnapshot();
        if (start != null) {
            bone.setRotationX(start.rotationValueX);
            bone.setRotationY(start.rotationValueY);
            bone.setRotationZ(start.rotationValueZ);
            bone.setPositionX(start.positionOffsetX);
            bone.setPositionY(start.positionOffsetY);
            bone.setPositionZ(start.positionOffsetZ);
            bone.setScaleX(start.scaleValueX);
            bone.setScaleY(start.scaleValueY);
            bone.setScaleZ(start.scaleValueZ);
        }
        bone.childBones.forEach(StillArt::rest);
    }

    @Override public ResourceLocation getTextureLocation(String name) { return file("textures/entity/" + name + ".png"); }
    @Override public GeoModelProvider<?> getGeoModelProvider() { return null; }
    @Override public MultiBufferSource getCurrentRTB() { return this.buffer; }
    @Override public void setCurrentRTB(MultiBufferSource buffer) { this.buffer = buffer; }
}
