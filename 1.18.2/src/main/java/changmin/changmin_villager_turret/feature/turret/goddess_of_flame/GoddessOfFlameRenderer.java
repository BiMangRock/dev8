package changmin.changmin_villager_turret.feature.turret.goddess_of_flame;

import changmin.changmin_villager_turret.mounts.client.MountedHeroRenderer;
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

public class GoddessOfFlameRenderer extends MountedHeroRenderer<GoddessOfFlameEntity> {

    private static final float BAR_WIDTH = 60.0F;
    private static final float BAR_HEIGHT = 2.5F;

    public GoddessOfFlameRenderer(EntityRendererProvider.Context context) {
        super(context, "goddess_of_flame", 0.4F);
    }

    /** 쓰러지는 동작이 도안에 없어 바닐라처럼 옆으로 눕습니다. */
    @Override
    protected float getDeathMaxRotation(GoddessOfFlameEntity entity) {
        return 90.0F;
    }

    /** 힐러 영웅과 같은 모양의 이름표: 이름, 레벨과 체력, 경험치 */
    @Override
    protected void renderNameTag(GoddessOfFlameEntity goddess, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(goddess) > 4096.0D) return;
        pose.pushPose();
        pose.translate(0.0D, goddess.getBbHeight() + 0.5D, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        line(name, -32.0F, 0xFFFFA24A, pose, buffer, light);
        line(new TextComponent(String.format("Lv. %d (%d/%d)", goddess.getHeroLevel(), (int) goddess.getHealth(), (int) goddess.getMaxHealth())), -22.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("XP: %d/%d", goddess.getXp(), goddess.getNeededXp())), -12.0F, -1, pose, buffer, light);
        bar(-2.0F, goddess.getHealth() / goddess.getMaxHealth(), 0xFFFF7A30, pose, buffer);
        bar(3.0F, goddess.getXp() / (float) goddess.getNeededXp(), 0xFFFFD700, pose, buffer);
        pose.popPose();
    }

    private void line(Component text, float y, int color, PoseStack pose, MultiBufferSource buffer, int light) {
        Font font = this.getFont();
        font.drawInBatch(text, -font.width(text) / 2.0F, y, color, false, pose.last().pose(), buffer, false, 0, light);
    }

    private static void bar(float y, float filled, int color, PoseStack pose, MultiBufferSource buffer) {
        quad(y, BAR_WIDTH, 0x80505050, pose, buffer);
        quad(y, BAR_WIDTH * Mth.clamp(filled, 0.0F, 1.0F), color, pose, buffer);
    }

    private static void quad(float y, float width, int color, PoseStack pose, MultiBufferSource buffer) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.lightning());
        Matrix4f matrix = pose.last().pose();
        float x = -BAR_WIDTH / 2.0F;
        consumer.vertex(matrix, x, y + BAR_HEIGHT, 0.0F).color(color).endVertex();
        consumer.vertex(matrix, x + width, y + BAR_HEIGHT, 0.0F).color(color).endVertex();
        consumer.vertex(matrix, x + width, y, 0.0F).color(color).endVertex();
        consumer.vertex(matrix, x, y, 0.0F).color(color).endVertex();
    }
}
