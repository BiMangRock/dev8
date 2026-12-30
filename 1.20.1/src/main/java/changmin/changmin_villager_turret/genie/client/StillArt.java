package changmin.changmin_villager_turret.genie.client;

import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.state.BoneSnapshot;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.GeckoLibCache;

/** 엔티티 없이 도안 모델을 가만히 있는 자세로 그립니다. (머리에 쓴 가면, 둘레를 도는 칼날, 손에 든 램프) */
final class StillArt {

    private StillArt() {}

    static void draw(String name, PoseStack pose, MultiBufferSource buffer, int light) {
        BakedGeoModel model = GeckoLibCache.getBakedModels().get(file("geo/" + name + ".geo.json"));
        if (model == null) return;
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityCutoutNoCull(file("textures/entity/" + name + ".png")));
        for (GeoBone bone : model.topLevelBones()) {
            rest(bone);
            Piece.walk(bone, pose, consumer, light, OverlayTexture.NO_OVERLAY, each -> true, null);
        }
    }

    private static ResourceLocation file(String path) {
        return new ResourceLocation(changmin_villager_turret.MODID, path);
    }

    /** 같은 모델을 쓰는 엔티티가 남긴 자세를 지웁니다. */
    private static void rest(GeoBone bone) {
        BoneSnapshot start = bone.getInitialSnapshot();
        if (start != null) {
            bone.setRotX(start.getRotX());
            bone.setRotY(start.getRotY());
            bone.setRotZ(start.getRotZ());
            bone.setPosX(start.getOffsetX());
            bone.setPosY(start.getOffsetY());
            bone.setPosZ(start.getOffsetZ());
            bone.setScaleX(start.getScaleX());
            bone.setScaleY(start.getScaleY());
            bone.setScaleZ(start.getScaleZ());
        }
        bone.getChildBones().forEach(StillArt::rest);
    }
}
