package changmin.changmin_villager_turret.traps.client;

import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.traps.TrapTurretEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.util.Mth;

/** 함정 터렛 */
class TrapTurretRenderer extends UnitGeoRenderer<TrapTurretEntity> {

    private static final float BAR_WIDTH = 50.0F;

    TrapTurretRenderer(EntityRendererProvider.Context context) {
        super(context, "trap_turret", 0.4F);
    }

    // ── 이름표 ──

    @Override
    public boolean shouldShowName(TrapTurretEntity turret) {
        return turret.isAlive();
    }

    @Override
    protected void renderNameTag(TrapTurretEntity turret, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(turret) > 4096.0D) return;
        pose.pushPose();
        pose.translate(0.0D, 2.5D, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        if (TurretUpgradeHint.canUpgrade(turret)) line(TurretUpgradeHint.STAR, -42.0F, TurretUpgradeHint.STAR_COLOR, pose, buffer, light);
        line(turret.getType().getDescription(), -32.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("Lv. %d (%d/%d)", turret.getTurretLevel(), (int) turret.getHealth(), (int) turret.getMaxHealth())), -22.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("XP: %d/%d", turret.getXp(), turret.getNeededXp())), -12.0F, -1, pose, buffer, light);
        float health = turret.getHealth() / turret.getMaxHealth();
        bar(2.0F, health, health < 0.25F ? 0xFF0000 : health < 0.5F ? 0xFFFF00 : 0x00FF00, pose, buffer);
        bar(7.0F, turret.getXp() / (float) turret.getNeededXp(), 0x55FFFF, pose, buffer);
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
