package changmin.changmin_villager_turret.rock.client;

import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.queen.client.BoneMesh;
import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.rock.RockKidEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.util.Mth;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.Map;
import java.util.WeakHashMap;

/** 바우와 발밑의 돌 물결. 쓰러지면 몸이 돌 조각으로 흩어집니다. */
class RockKidRenderer extends UnitGeoRenderer<RockKidEntity> {

    private static final float BAR_WIDTH = 50.0F;
    /** 돌 물결 위에 선 발의 높이(블록) */
    private static final double WAVE_TOP = 0.9D;

    private final Map<RockKidEntity, Piece> waves = new WeakHashMap<>();

    RockKidRenderer(EntityRendererProvider.Context context) {
        super(context, "rock_kid", 0.45F);
        BoneMesh.clear();
    }

    @Override
    public void render(RockKidEntity hero, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float left = 1.0F - hero.scattered(partialTick), rise = hero.surfRise(partialTick);
        double now = hero.tickCount + partialTick;
        this.shadowRadius = 0.45F * left;
        if (rise > 0.0F) wave(hero, rise, now, partialTick, pose, buffer, light);
        if (left > 0.0F) {
            pose.pushPose();
            pose.translate(0.0D, WAVE_TOP * rise + (rise > 0.0F ? 0.05D * Math.sin(now * Math.PI / 8.0D + 1.0D) * rise : 0.0D), 0.0D);
            pose.scale(left, left, left);
            super.render(hero, yaw, partialTick, pose, buffer, light);
            pose.popPose();
        }
        RockEffects.draw(hero.show, pose, buffer, hero.getPosition(partialTick), now, light);
    }

    private void wave(RockKidEntity hero, float rise, double now, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        Piece wave = this.waves.computeIfAbsent(hero, key -> new Piece("rock_wave", "roll", true));
        pose.pushPose();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - Mth.rotLerp(partialTick, hero.yBodyRotO, hero.yBodyRot)));
        pose.translate(0.0D, -1.1D * (1.0F - rise), 0.0D);
        wave.pose(now);
        wave.draw(pose, buffer, light, bone -> true, null);
        wave.drawGlow(pose, buffer, bone -> true);
        pose.popPose();
    }

    @Override
    public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
        if (Math.abs(bone.getScaleX()) < 0.02F && Math.abs(bone.getScaleY()) < 0.02F) return;
        pose.pushPose();
        RenderUtils.prepMatrixForBone(pose, bone);
        BoneMesh.draw(bone, pose, out, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        for (GeoBone child : bone.childBones) renderRecursively(child, pose, out, light, overlay, red, green, blue, alpha);
        pose.popPose();
    }

    // ── 이름표 ──

    @Override
    public boolean shouldShowName(RockKidEntity hero) {
        return hero.isAlive();
    }

    @Override
    protected void renderNameTag(RockKidEntity hero, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(hero) > 4096.0D) return;
        pose.pushPose();
        pose.translate(0.0D, 2.75D, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        if (TurretUpgradeHint.canUpgrade(hero)) line(TurretUpgradeHint.STAR, -42.0F, TurretUpgradeHint.STAR_COLOR, pose, buffer, light);
        line(hero.getType().getDescription(), -32.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("Lv. %d (%d/%d)", hero.getTurretLevel(), (int) hero.getHealth(), (int) hero.getMaxHealth())), -22.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("XP: %d/%d", hero.getXp(), hero.getNeededXp())), -12.0F, -1, pose, buffer, light);
        float health = hero.getHealth() / hero.getMaxHealth();
        bar(2.0F, health, health < 0.25F ? 0xFF0000 : health < 0.5F ? 0xFFFF00 : 0x00FF00, pose, buffer);
        bar(7.0F, hero.getXp() / (float) hero.getNeededXp(), 0xF0A840, pose, buffer);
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
