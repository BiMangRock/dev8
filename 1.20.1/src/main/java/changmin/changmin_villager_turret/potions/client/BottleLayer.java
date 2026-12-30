package changmin.changmin_villager_turret.potions.client;

import com.mojang.math.Axis;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.potions.TurretPotions;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtils;

/** 마시는 동안 손에 든 물약 병 */
public final class BottleLayer<T extends LivingEntity & AnimatedUnit> extends GeoRenderLayer<T> {

    /** 뼈의 자리는 칸이고, 그리는 자리는 칸의 1/16입니다. */
    private static final float UNIT = 1.0F / 16.0F;

    private final UnitGeoRenderer<T> body;

    public BottleLayer(UnitGeoRenderer<T> renderer) {
        super(renderer);
        this.body = renderer;
    }

    @Override
    public void render(PoseStack stack, T entity, BakedGeoModel body, RenderType drawn, MultiBufferSource buffer, VertexConsumer consumer,
                       float partialTick, int light, int overlay) {
        float t = DrinkPose.time(entity, partialTick);
        TurretPotions.Dose dose = TurretPotions.dose(entity);
        if (t < 0.0F || dose == null || entity.isInvisible()) return;
        GeoBone chest = body.getBone("body").orElse(null), head = body.getBone("head").orElse(null), arm = body.getBone("right_arm").orElse(null);
        if (chest == null || head == null || arm == null) return;
        DrinkPose.Grip grip = DrinkPose.grip(t, DrinkPose.side(entity), head.getPivotY(), Math.abs(arm.getPivotX()));
        if (grip.size() <= 0.01F) return;
        stack.pushPose();
        this.body.enterBody(stack);
        enter(stack, chest);
        stack.translate(grip.at().x * UNIT, grip.at().y * UNIT, grip.at().z * UNIT);
        stack.mulPose(Axis.XP.rotationDegrees(grip.pitch()));
        stack.mulPose(Axis.ZP.rotationDegrees(grip.roll()));
        float size = UNIT * grip.size();
        stack.scale(size, size, size);
        VoxelShape.get("bottle_" + dose.kind().id).draw(stack.last(), buffer.getBuffer(PotionScenes.SOLID), light, null, false);
        stack.popPose();
    }

    private static void enter(PoseStack stack, GeoBone bone) {
        if (bone.getParent() != null) enter(stack, bone.getParent());
        RenderUtils.prepMatrixForBone(stack, bone);
    }
}
