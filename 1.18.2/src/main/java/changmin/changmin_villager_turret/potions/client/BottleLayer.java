package changmin.changmin_villager_turret.potions.client;

import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.potions.TurretPotions;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;
import software.bernie.geckolib3.renderers.geo.GeoLayerRenderer;
import software.bernie.geckolib3.util.RenderUtils;

/** 마시는 동안 손에 든 물약 병 */
public final class BottleLayer<T extends LivingEntity & AnimatedUnit> extends GeoLayerRenderer<T> {

    /** 뼈의 자리는 칸이고, 그리는 자리는 칸의 1/16입니다. */
    private static final float UNIT = 1.0F / 16.0F;

    private final AnimatedGeoModel<T> model;

    public BottleLayer(GeoEntityRenderer<T> renderer, AnimatedGeoModel<T> model) {
        super(renderer);
        this.model = model;
    }

    @Override
    public void render(PoseStack stack, MultiBufferSource buffer, int light, T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        float t = DrinkPose.time(entity, partialTick);
        TurretPotions.Dose dose = TurretPotions.dose(entity);
        if (t < 0.0F || dose == null || entity.isInvisible()) return;
        GeoModel body = this.model.getModel(this.model.getModelLocation(entity));
        GeoBone chest = body.getBone("body").orElse(null), head = body.getBone("head").orElse(null), arm = body.getBone("right_arm").orElse(null);
        if (chest == null || head == null || arm == null) return;
        DrinkPose.Grip grip = DrinkPose.grip(t, DrinkPose.side(entity), head.rotationPointY, Math.abs(arm.rotationPointX));
        if (grip.size() <= 0.01F) return;
        stack.pushPose();
        enter(stack, chest);
        stack.translate(grip.at().x * UNIT, grip.at().y * UNIT, grip.at().z * UNIT);
        stack.mulPose(Vector3f.XP.rotationDegrees(grip.pitch()));
        stack.mulPose(Vector3f.ZP.rotationDegrees(grip.roll()));
        float size = UNIT * grip.size();
        stack.scale(size, size, size);
        VoxelShape.get("bottle_" + dose.kind().id).draw(stack.last(), buffer.getBuffer(PotionScenes.SOLID), light, null, false);
        stack.popPose();
    }

    private static void enter(PoseStack stack, GeoBone bone) {
        if (bone.parent != null) enter(stack, bone.parent);
        RenderUtils.prepMatrixForBone(stack, bone);
    }
}
