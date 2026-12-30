package changmin.changmin_villager_turret.moth.client;

import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.moth.MothWitchEntity;
import changmin.changmin_villager_turret.queen.client.BoneMesh;
import changmin.changmin_villager_turret.queen.client.Piece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.geo.render.built.GeoBone;

import java.util.Map;
import java.util.WeakHashMap;

/** 나방 마녀. 쓰러지면 몸이 작아지며 나방 떼로 바뀝니다. */
class MothWitchRenderer extends UnitGeoRenderer<MothWitchEntity> {

    private static final float BAR_WIDTH = 50.0F;
    private static final int LAST_MOTHS = 22;
    /** 마녀마다 발밑에서 본 오른손의 자리. 사슬이 손에서 나가도록 그릴 때 적어 둡니다. */
    private static final Map<MothWitchEntity, Vec3> HANDS = new WeakHashMap<>();

    private MothWitchEntity witch;
    private Matrix4f toFeet;

    MothWitchRenderer(EntityRendererProvider.Context context) {
        super(context, "moth_witch", 0.5F);
        BoneMesh.clear();
    }

    @Override
    public void render(MothWitchEntity witch, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float gone = witch.scattered(partialTick);
        this.shadowRadius = 0.5F * (1.0F - gone);
        this.witch = witch;
        this.toFeet = pose.last().pose().copy();
        this.toFeet.invert();
        if (gone < 1.0F) {
            float left = 1.0F - (float) MothLight.ease(gone);
            pose.pushPose();
            pose.translate(0.0D, 0.6D * (1.0F - left), 0.0D);
            pose.scale(left, left, left);
            super.render(witch, yaw, partialTick, pose, buffer, light);
            pose.popPose();
        }
        if (gone > 0.0F) scatter(witch, partialTick, pose, buffer);
    }

    private static void scatter(MothWitchEntity witch, float partialTick, PoseStack pose, MultiBufferSource buffer) {
        double t = (witch.deathTime + partialTick - MothWitchEntity.SCATTER_TICK) / 20.0D;
        LightMoth.ready(witch.level.getGameTime() % 240000L + partialTick);
        for (int i = 0; i < LAST_MOTHS; i++) {
            double z = (i * 7 % 11) / 11.0D, k = (t - z * 0.25D) / (0.9D + z * 0.2D);
            if (k <= 0.0D || k >= 1.0D) continue;
            double[] at = last(i, z, k), next = last(i, z, k + 0.02D);
            pose.pushPose();
            pose.translate(at[0], at[1], at[2]);
            LightMoth.draw(pose, buffer, next[0] - at[0], next[1] - at[1], next[2] - at[2], 1.1F * MothLight.clamp((1.0D - k) * 3.0D), t * 24.0D + i);
            pose.popPose();
        }
    }

    private static double[] last(int i, double z, double k) {
        double w = i * 2.4D + k * 3.0D, r = (4.0D + 34.0D * k * (0.4D + z)) / 16.0D;
        return new double[]{Math.cos(w) * r, (14.0D + i * 5 % 13 + 58.0D * k * k + 10.0D * k) / 16.0D, Math.sin(w) * r};
    }

    /** 사슬을 쥔 손의 자리(월드) */
    static Vec3 hand(MothWitchEntity witch, float partialTick) {
        return witch.getPosition(partialTick).add(HANDS.getOrDefault(witch, new Vec3(0.0D, 1.3D, 0.0D)));
    }

    private void watchHand(GeoBone bone, PoseStack pose) {
        if (!bone.name.equals("right_hand")) return;
        Vector4f at = new Vector4f(bone.rotationPointX / 16.0F, (bone.rotationPointY - 4.0F) / 16.0F, (bone.rotationPointZ - 4.0F) / 16.0F, 1.0F);
        at.transform(pose.last().pose());
        at.transform(this.toFeet);
        HANDS.put(this.witch, new Vec3(at.x(), at.y(), at.z()));
    }

    @Override
    public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
        Piece.walk(bone, pose, out, light, overlay, each -> true, this::watchHand);
    }

    /** 날 때는 도는 쪽으로 몸을 눕힙니다. */
    @Override
    protected void applyRotations(MothWitchEntity witch, PoseStack pose, float age, float bodyYaw, float partialTick) {
        super.applyRotations(witch, pose, age, bodyYaw, partialTick);
        if (!witch.isFlying() || witch.isDeadOrDying()) return;
        float turn = Mth.clamp(Mth.wrapDegrees(witch.yBodyRot - witch.yBodyRotO), -10.0F, 10.0F);
        pose.translate(0.0D, 1.2D, 0.0D);
        pose.mulPose(Vector3f.ZP.rotationDegrees(turn * 1.4F));
        pose.translate(0.0D, -1.2D, 0.0D);
    }

    // ── 이름표 ──

    @Override
    public boolean shouldShowName(MothWitchEntity witch) {
        return witch.isAlive();
    }

    @Override
    protected void renderNameTag(MothWitchEntity witch, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(witch) > 4096.0D) return;
        pose.pushPose();
        double top = witch.isFlying() ? 3.7D : 2.85D;
        pose.translate(0.0D, top, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        if (TurretUpgradeHint.canUpgrade(witch)) line(TurretUpgradeHint.STAR, -42.0F, TurretUpgradeHint.STAR_COLOR, pose, buffer, light);
        line(witch.getType().getDescription(), -32.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("Lv. %d (%d/%d)", witch.getTurretLevel(), (int) witch.getHealth(), (int) witch.getMaxHealth())), -22.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("XP: %d/%d", witch.getXp(), witch.getNeededXp())), -12.0F, -1, pose, buffer, light);
        float health = witch.getHealth() / witch.getMaxHealth();
        bar(2.0F, health, health < 0.25F ? 0xFF0000 : health < 0.5F ? 0xFFFF00 : 0x00FF00, pose, buffer);
        bar(7.0F, witch.getXp() / (float) witch.getNeededXp(), 0xC79CFF, pose, buffer);
        pose.popPose();
    }

    private void line(Component text, float y, int color, PoseStack pose, MultiBufferSource buffer, int light) {
        Font font = this.getFont();
        font.drawInBatch(text, -font.width(text) / 2.0F, y, color, false, pose.last().pose(), buffer, false, 0, light);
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
}
