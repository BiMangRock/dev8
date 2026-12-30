package changmin.changmin_villager_turret.prism.client;

import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.prism.PrismMageEntity;
import changmin.changmin_villager_turret.prism.PrismSpell;
import changmin.changmin_villager_turret.queen.client.BoneMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.util.RenderUtils;

import java.util.Map;
import java.util.WeakHashMap;

/** 프리즘 마법사의 몸. 색 조각은 켜진 것만 빛나고, 스킬의 빛은 {@link PrismStage}가 그립니다. */
class PrismMageRenderer extends UnitGeoRenderer<PrismMageEntity> {

    private static final float BAR_WIDTH = 50.0F;

    private final Map<PrismMageEntity, PrismStage> stages = new WeakHashMap<>();
    private PrismStage stage;

    PrismMageRenderer(EntityRendererProvider.Context context) {
        super(context, "prism_mage", 0.4F);
        BoneMesh.clear();
    }

    @Override
    public void render(PrismMageEntity hero, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        this.stage = this.stages.computeIfAbsent(hero, PrismStage::new);
        this.stage.begin(pose, partialTick);
        float size = size(hero, partialTick);
        this.shadowRadius = 0.4F * size;
        if (size > 0.02F) {
            pose.pushPose();
            pose.scale(size, size, size);
            super.render(hero, yaw, partialTick, pose, buffer, light);
            pose.popPose();
        }
        this.stage.figures(pose, buffer, light);
    }

    /** 분신으로 갈라질 때 사라졌다가 합쳐질 때 다시 나타나고, 쓰러지면 부서져 사라집니다. */
    private static float size(PrismMageEntity hero, float partialTick) {
        if (hero.isDeadOrDying()) return hero.deathTime + partialTick < PrismMageEntity.SHATTER_TICK ? 1.0F : 0.0F;
        PrismSpell spell = hero.spell();
        if (spell == null || spell.kind() != PrismSpell.Kind.CLONE) return 1.0F;
        if (hero.isAway(partialTick)) return 0.0F;
        double t = hero.spellTime(partialTick);
        return (float) (t < PrismSpell.CLONE_JOIN - 0.1D ? 1.0D - 0.7D * PrismInk.ease((t - 0.5D) / 0.12D) : PrismInk.out((t - PrismSpell.CLONE_JOIN + 0.06D) / 0.12D));
    }

    @Override
    public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
        if (Math.abs(bone.getScaleX()) < 0.02F && Math.abs(bone.getScaleY()) < 0.02F) return;
        boolean glow = light == LightTexture.FULL_BRIGHT;
        double lit = bone.getName().length() == 4 && bone.getName().startsWith("orb") ? this.stage.light(bone.getName().charAt(3) - '0') : 1.0D;
        if (glow && lit < 0.5D) return;
        pose.pushPose();
        RenderUtils.prepMatrixForBone(pose, bone);
        this.stage.seen(bone, pose);
        float shade = 1.0F;
        if (bone.getName().length() == 4 && bone.getName().startsWith("orb")) {
            shade = (float) (0.42D + 0.58D * Math.min(1.0D, lit));
            float size = (float) (0.8D + 0.2D * Math.min(1.0D, lit) + Math.max(0.0D, lit - 1.0D));
            RenderUtils.translateToPivotPoint(pose, bone);
            pose.scale(size, size, size);
            RenderUtils.translateAwayFromPivotPoint(pose, bone);
        }
        BoneMesh.draw(bone, pose, out, light, overlay, shade, shade, shade, 1.0F);
        for (GeoBone child : bone.getChildBones()) renderRecursively(child, pose, out, light, overlay, red, green, blue, alpha);
        pose.popPose();
    }

    // ── 이름표 ──

    @Override
    public boolean shouldShowName(PrismMageEntity hero) {
        return hero.isAlive() && !hero.isAway(1.0F);
    }

    @Override
    protected void renderNameTag(PrismMageEntity hero, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(hero) > 4096.0D) return;
        pose.pushPose();
        pose.translate(0.0D, 2.85D, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        if (TurretUpgradeHint.canUpgrade(hero)) line(TurretUpgradeHint.STAR, -42.0F, TurretUpgradeHint.STAR_COLOR, pose, buffer, light);
        line(hero.getType().getDescription(), -32.0F, -1, pose, buffer, light);
        line(Component.literal(String.format("Lv. %d (%d/%d)", hero.getTurretLevel(), (int) hero.getHealth(), (int) hero.getMaxHealth())), -22.0F, -1, pose, buffer, light);
        line(Component.literal(String.format("XP: %d/%d", hero.getXp(), hero.getNeededXp())), -12.0F, -1, pose, buffer, light);
        float health = hero.getHealth() / hero.getMaxHealth();
        bar(2.0F, health, health < 0.25F ? 0xFF0000 : health < 0.5F ? 0xFFFF00 : 0x00FF00, pose, buffer);
        bar(7.0F, hero.getXp() / (float) hero.getNeededXp(), 0x9FC8FF, pose, buffer);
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
}
