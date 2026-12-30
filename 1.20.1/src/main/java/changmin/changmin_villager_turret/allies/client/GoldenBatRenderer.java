package changmin.changmin_villager_turret.allies.client;

import software.bernie.geckolib.cache.object.BakedGeoModel;
import com.mojang.math.Axis;
import changmin.changmin_villager_turret.allies.bat.BatStage;
import changmin.changmin_villager_turret.allies.bat.GoldenBatEntity;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.screens.client.window.TurretWindow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtils;

import java.util.Arrays;

/** 황금 박쥐. 단계마다 모델이 달라 렌더러를 하나씩 두고, 횃대와 브레스를 함께 그립니다. */
class GoldenBatRenderer extends EntityRenderer<GoldenBatEntity> {

    /** 도안에서 불길이 커지고 줄어드는 때(초). 동작이 이어지는 3틱을 더했습니다. */
    private static final float BREATH_FROM = 0.95F;
    private static final float BREATH_TO = 3.35F;
    private static final float BAR_WIDTH = 50.0F;

    private final Body[] bodies;
    private final GoldProp perch = new GoldProp("bat_perch", "idle", true);
    private final GoldProp breath = new GoldProp("golden_breath", "loop", true);

    GoldenBatRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.bodies = Arrays.stream(BatStage.values()).map(stage -> new Body(context, stage)).toArray(Body[]::new);
    }

    @Override
    public ResourceLocation getTextureLocation(GoldenBatEntity bat) {
        return body(bat).getTextureLocation(bat);
    }

    private Body body(GoldenBatEntity bat) {
        return this.bodies[bat.stage().ordinal()];
    }

    @Override
    public void render(GoldenBatEntity bat, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        Body body = body(bat);
        this.shadowRadius = bat.stage().size.width * 0.5F;
        boolean inWindow = TurretWindow.isDrawingModel();
        pose.pushPose();
        // 업그레이드 창에서는 횃대가 없으니, 매달려 자는 몸을 창 안으로 올립니다.
        if (inWindow && bat.isAsleep()) pose.translate(0.0D, bat.getBbHeight() + 0.3D, 0.0D);
        if (inWindow && bat.stage().hasBreath()) pose.scale(0.65F, 0.65F, 0.65F);
        body.render(bat, yaw, partialTick, pose, buffer, light);
        pose.popPose();
        if (!inWindow) {
            if (bat.isAlive()) drawPerch(bat, partialTick, pose, buffer);
            drawBreath(bat, body, partialTick, buffer);
        }
        super.render(bat, yaw, partialTick, pose, buffer, light);
    }

    private void drawPerch(GoldenBatEntity bat, float partialTick, PoseStack pose, MultiBufferSource buffer) {
        Vec3 home = bat.home();
        Vec3 gap = home.subtract(bat.getPosition(partialTick));
        if (gap.lengthSqr() > 4096.0D) return;
        pose.pushPose();
        pose.translate(gap.x, gap.y, gap.z);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - bat.homeYaw()));
        this.perch.draw(0.0D, pose, buffer, LevelRenderer.getLightColor(bat.level(), BlockPos.containing(home).above()));
        pose.popPose();
    }

    private void drawBreath(GoldenBatEntity bat, Body body, float partialTick, MultiBufferSource buffer) {
        float seconds = bat.breathSeconds(partialTick);
        if (seconds < 0.0F || !bat.stage().hasBreath()) return;
        float strength = ease(BREATH_FROM - 0.03F, BREATH_FROM + 0.28F, seconds) * (1.0F - ease(BREATH_TO - 0.05F, BREATH_TO + 0.22F, seconds));
        if (strength <= 0.02F) return;
        float scale = (float) (bat.stage().breathScale * bat.breathLength() / bat.stage().breathLength);
        float wide = scale * (0.4F + 0.6F * strength);
        PoseStack mouth = new PoseStack();
        mouth.last().pose().set(body.mouthPose);
        mouth.last().normal().set(body.mouthNormal);
        mouth.scale(wide, wide, scale * strength);
        this.breath.drawUnscaled(bat.tickCount + partialTick, mouth, buffer, LightTexture.FULL_BRIGHT);
    }

    private static float ease(float from, float to, float value) {
        float t = Mth.clamp((value - from) / (to - from), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    // ── 이름표 ──

    @Override
    protected boolean shouldShowName(GoldenBatEntity bat) {
        return bat.isAlive();
    }

    @Override
    protected void renderNameTag(GoldenBatEntity bat, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(bat) > 4096.0D) return;
        pose.pushPose();
        pose.translate(0.0D, bat.isAsleep() ? 1.0D : bat.getBbHeight() + 1.1D, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        if (TurretUpgradeHint.canUpgrade(bat)) line(TurretUpgradeHint.STAR, -42.0F, TurretUpgradeHint.STAR_COLOR, pose, buffer, light);
        line(bat.getType().getDescription(), -32.0F, -1, pose, buffer, light);
        line(Component.literal(String.format("Lv. %d (%d/%d)", bat.getTurretLevel(), (int) bat.getHealth(), (int) bat.getMaxHealth())), -22.0F, -1, pose, buffer, light);
        line(Component.literal(String.format("XP: %d/%d", bat.getXp(), bat.getNeededXp())), -12.0F, -1, pose, buffer, light);
        float health = bat.getHealth() / bat.getMaxHealth();
        bar(2.0F, health, health < 0.25F ? 0xFF0000 : health < 0.5F ? 0xFFFF00 : 0x00FF00, pose, buffer);
        bar(7.0F, bat.getXp() / (float) bat.getNeededXp(), 0xFFC02E, pose, buffer);
        pose.popPose();
    }

    private void line(Component text, float y, int color, PoseStack pose, MultiBufferSource buffer, int light) {
        Font font = this.getFont();
        font.drawInBatch(text, -font.width(text) / 2.0F, y, color, false, pose.last().pose(), buffer, Font.DisplayMode.NORMAL, 0, light);
    }

    private static void bar(float y, float filled, int color, PoseStack pose, MultiBufferSource buffer) {
        quad(y, BAR_WIDTH, 0x80505050, pose, buffer);
        quad(y, BAR_WIDTH * Mth.clamp(filled, 0.0F, 1.0F), 0xFF000000 | color, pose, buffer);
    }

    private static void quad(float y, float width, int color, PoseStack pose, MultiBufferSource buffer) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.lightning());
        Matrix4f matrix = pose.last().pose();
        float x = -BAR_WIDTH / 2.0F;
        consumer.vertex(matrix, x, y + 3.0F, 0.0F).color(color).endVertex();
        consumer.vertex(matrix, x + width, y + 3.0F, 0.0F).color(color).endVertex();
        consumer.vertex(matrix, x + width, y, 0.0F).color(color).endVertex();
        consumer.vertex(matrix, x, y, 0.0F).color(color).endVertex();
    }

    /** 한 단계의 몸. 그리면서 입의 자리를 적어 두어 거기에 브레스를 붙입니다. */
    private static final class Body extends UnitGeoRenderer<GoldenBatEntity> {

        private final BatStage stage;
        private Matrix4f mouthPose = new Matrix4f();
        private Matrix3f mouthNormal = new Matrix3f();

        Body(EntityRendererProvider.Context context, BatStage stage) {
            super(context, "golden_bat_" + stage.number(), 0.0F);
            this.stage = stage;
            this.addRenderLayer(new Shine(this, new ResourceLocation(changmin_villager_turret.MODID,
                    "textures/entity/golden_bat_" + stage.number() + "_shine.png")));
        }

        /** 단계가 바뀌면 뼈가 달라지므로 동작 기록도 따로 둡니다. */
        @Override
        public long getInstanceId(GoldenBatEntity bat) {
            return bat.getUUID().hashCode() * 31L + this.stage.ordinal();
        }

        @Override
        public boolean shouldShowName(GoldenBatEntity bat) {
            return false;
        }

        @Override
        public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer consumer, int light, int overlay,
                                      float red, float green, float blue, float alpha) {
            if (bone.getName().equals("mouth")) {
                pose.pushPose();
                RenderUtils.prepMatrixForBone(pose, bone);
                RenderUtils.translateToPivotPoint(pose, bone);
                this.mouthPose = new Matrix4f(pose.last().pose());
                this.mouthNormal = new Matrix3f(pose.last().normal());
                pose.popPose();
            }
            super.renderRecursively(bone, pose, consumer, light, overlay, red, green, blue, alpha);
        }
    }

    /** 금 위로 지나가는 빛줄기 */
    private static final class Shine extends GeoRenderLayer<GoldenBatEntity> {

        private final ResourceLocation map;

        Shine(Body body, ResourceLocation map) {
            super(body);
            this.map = map;
        }

        @Override
        public void render(PoseStack pose, GoldenBatEntity bat, BakedGeoModel model, RenderType drawn, MultiBufferSource buffer, VertexConsumer consumer,
                           float partialTick, int light, int overlay) {
            if (bat.isInvisible()) return;
            RenderType type = GoldRenderTypes.shine(this.map);
            this.getRenderer().reRender(model, pose, buffer, bat, type, buffer.getBuffer(type), partialTick,
                    light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }
    }
}
