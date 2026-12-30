package changmin.changmin_villager_turret.tide.client;

import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.queen.client.BoneMesh;
import changmin.changmin_villager_turret.swallow.client.SwallowInk;
import changmin.changmin_villager_turret.tide.TideAnchorEntity;
import changmin.changmin_villager_turret.tide.TideShow;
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
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.Map;
import java.util.WeakHashMap;

/** 너울과 촉수, 스킬의 효과. 쓰러지면 몸이 물이 되어 무너집니다. */
class TideAnchorRenderer extends UnitGeoRenderer<TideAnchorEntity> {

    private static final float BAR_WIDTH = 50.0F;

    private final Map<TideAnchorEntity, TideStream> streams = new WeakHashMap<>();
    private final Map<TideShow.Arm, TideTentacle> tentacles = new WeakHashMap<>();
    private TideStream stream = new TideStream();

    TideAnchorRenderer(EntityRendererProvider.Context context) {
        super(context, "tide_anchor", 0.55F);
        BoneMesh.clear();
    }

    @Override
    public void render(TideAnchorEntity hero, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float left = 1.0F - (float) SwallowInk.ease(hero.melted(partialTick));
        Vec3 at = hero.getPosition(partialTick);
        this.shadowRadius = 0.55F * left;
        this.stream = this.streams.computeIfAbsent(hero, key -> new TideStream());
        this.stream.begin(pose, at, hero.tickCount + partialTick, hero.isAlive() && hero.getAnimator().isShowingAction());
        if (left > 0.02F) {
            float wide = Mth.sqrt(left);
            pose.pushPose();
            pose.scale(wide, left, wide);
            super.render(hero, yaw, partialTick, pose, buffer, light);
            pose.popPose();
        }
        new TideEffects(hero, pose, buffer, at, partialTick).draw(this.stream, this.tentacles,
                (foe, alpha) -> TideGhost.draw(this.entityRenderDispatcher.getRenderer(foe), foe, partialTick, pose, buffer, alpha));
    }

    @Override
    public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
        if (Math.abs(bone.getScaleX()) < 0.02F && Math.abs(bone.getScaleY()) < 0.02F) return;
        pose.pushPose();
        RenderUtils.prepMatrixForBone(pose, bone);
        this.stream.seen(bone, pose);
        BoneMesh.draw(bone, pose, out, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        for (GeoBone child : bone.childBones) renderRecursively(child, pose, out, light, overlay, red, green, blue, alpha);
        pose.popPose();
    }

    // ── 이름표 ──

    @Override
    public boolean shouldShowName(TideAnchorEntity hero) {
        return hero.isAlive() && !hero.show.isAloft();
    }

    @Override
    protected void renderNameTag(TideAnchorEntity hero, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(hero) > 4096.0D) return;
        pose.pushPose();
        pose.translate(0.0D, 2.95D, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        if (TurretUpgradeHint.canUpgrade(hero)) line(TurretUpgradeHint.STAR, -42.0F, TurretUpgradeHint.STAR_COLOR, pose, buffer, light);
        line(hero.getType().getDescription(), -32.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("Lv. %d (%d/%d)", hero.getTurretLevel(), (int) hero.getHealth(), (int) hero.getMaxHealth())), -22.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("XP: %d/%d", hero.getXp(), hero.getNeededXp())), -12.0F, -1, pose, buffer, light);
        float health = hero.getHealth() / hero.getMaxHealth();
        bar(2.0F, health, health < 0.25F ? 0xFF0000 : health < 0.5F ? 0xFFFF00 : 0x00FF00, pose, buffer);
        bar(7.0F, hero.getXp() / (float) hero.getNeededXp(), 0x3CC8C0, pose, buffer);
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
