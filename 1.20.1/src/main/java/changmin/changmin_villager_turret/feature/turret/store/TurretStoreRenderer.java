package changmin.changmin_villager_turret.feature.turret.store;

import com.mojang.math.Axis;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.GlowRenderType;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import software.bernie.geckolib.util.RenderUtils;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.GeckoLibCache;

import javax.annotation.Nullable;

/** 상점 주민과 가판대. 가판대는 몸을 돌려도 움직이지 않게 따로 그리고, 파는 동작에서는 실제로 사고판 물건을 손에 올립니다. */
public class TurretStoreRenderer extends UnitGeoRenderer<TurretStoreEntity> {

    private static final ResourceLocation STALL = new ResourceLocation(changmin_villager_turret.MODID, "geo/turret_store_stall.geo.json");
    private static final ResourceLocation STALL_TEXTURE = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/turret_store_stall.png");

    /** 천막 앞자락 수와 기본 각도(도안의 천막 기울기를 되돌린 값) */
    private static final int FLAPS = 10;
    private static final float FLAP_ANGLE = 29.745F;

    /** 손에 든 물건의 자리. 그리는 동안에만 채웁니다. */
    private record HandPose(Matrix4f pose, Matrix3f normal) {}

    @Nullable
    private HandPose soldPose, paidPose;
    private boolean customSold, customPaid;

    public TurretStoreRenderer(EntityRendererProvider.Context context) {
        super(context, "turret_store", 0.5F);
    }

    @Override
    public void render(TurretStoreEntity entity, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        this.soldPose = this.paidPose = null;
        this.customSold = !entity.soldItem().isEmpty();
        this.customPaid = !entity.paidItem().isEmpty() && !entity.paidItem().is(Items.EMERALD);
        if (entity.hasStall()) drawStall(entity, partialTick, pose, buffer, light);
        super.render(entity, yaw, partialTick, pose, buffer, light);
        if (this.soldPose != null) drawItem(entity.soldItem(), this.soldPose, pose, buffer, light);
        if (this.paidPose != null) drawItem(entity.paidItem(), this.paidPose, pose, buffer, light);
    }

    @Override
    public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
        boolean sold = this.customSold && bone.getName().equals("egg");
        if (sold || this.customPaid && bone.getName().equals("gem")) {
            HandPose hand = null;
            if (bone.getScaleX() > 0.05F) {
                pose.pushPose();
                RenderUtils.prepMatrixForBone(pose, bone);
                RenderUtils.translateToPivotPoint(pose, bone);
                hand = new HandPose(new Matrix4f(pose.last().pose()), new Matrix3f(pose.last().normal()));
                pose.popPose();
            }
            if (sold) this.soldPose = hand; else this.paidPose = hand;
            return;
        }
        super.renderRecursively(bone, pose, consumer, light, overlay, red, green, blue, alpha);
    }

    // ── 손에 든 물건 ──

    private static void drawItem(ItemStack stack, HandPose hand, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.last().pose().set(hand.pose);
        pose.last().normal().set(hand.normal);
        pose.translate(0.0D, 0.28D, 0.0D);
        pose.scale(0.6F, 0.6F, 0.6F);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffer, Minecraft.getInstance().level, 0);
        pose.popPose();
    }

    // ── 가판대 ──

    private static BakedGeoModel stallModel() {
        return GeckoLibCache.getBakedModels().get(STALL);
    }

    private void drawStall(TurretStoreEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        BakedGeoModel model = stallModel();
        sway(model, (entity.tickCount + partialTick) / 20.0F);
        for (String crate : new String[]{"cr", "sk"}) model.getBone(crate).ifPresent(bone -> bone.setHidden(!entity.hasCrate()));
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - entity.stallFacing().toYRot()));
        pose.scale(this.scaleWidth, this.scaleHeight, this.scaleWidth);
        drawBones(model, pose, buffer.getBuffer(RenderType.entityCutoutNoCull(STALL_TEXTURE)), light);
        drawBones(model, pose, buffer.getBuffer(GlowRenderType.glow(GlowRenderType.maskOf(STALL_TEXTURE))), LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private void drawBones(BakedGeoModel model, PoseStack pose, VertexConsumer consumer, int light) {
        for (GeoBone bone : model.topLevelBones()) super.renderRecursively(bone, pose, consumer, light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
    }

    /** 천막 자락, 등불, 휘장, 저울이 바람에 살짝 흔들립니다. (6초마다 되풀이) */
    private static void sway(BakedGeoModel model, float seconds) {
        float w = seconds / 6.0F * Mth.TWO_PI;
        for (int i = 0; i < FLAPS; i++) turn(model, "val" + i, FLAP_ANGLE + 5.0F * Mth.sin(2.0F * w - i * 0.7F) - 2.0F + 2.0F * Mth.sin(w + i), 0.0F);
        turn(model, "lan", 2.5F * Mth.sin(w), 3.0F * Mth.sin(w + 1.0F));
        turn(model, "banner", -1.2F * Math.abs(Mth.sin(w)), 0.0F);
        turn(model, "scale", 0.0F, 7.0F + 1.2F * Mth.sin(w));
        turn(model, "pan1", 0.0F, -7.0F - 1.2F * Mth.sin(w));
        turn(model, "pan-1", 0.0F, -7.0F - 1.2F * Mth.sin(w));
    }

    private static void turn(BakedGeoModel model, String name, float x, float z) {
        model.getBone(name).ifPresent(bone -> {
            bone.setRotX(x * Mth.DEG_TO_RAD);
            bone.setRotZ(z * Mth.DEG_TO_RAD);
        });
    }

    /** 이름은 천막에 가리지 않게 그 위에 띄웁니다. */
    @Override
    protected void renderNameTag(TurretStoreEntity entity, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        if (entity.hasStall()) pose.translate(0.0D, 0.75D, 0.0D);
        super.renderNameTag(entity, name, pose, buffer, light);
        pose.popPose();
    }
}
