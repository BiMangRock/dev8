package changmin.changmin_villager_turret.dawn.client;

import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.dawn.DawnMageEntity;
import changmin.changmin_villager_turret.queen.client.BoneMesh;
import changmin.changmin_villager_turret.swallow.client.SwallowInk;
import changmin.changmin_villager_turret.swallow.client.SwallowTrail;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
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
import software.bernie.geckolib3.util.RenderUtils;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** 여명과 스킬의 효과. 쓰러지면 몸이 빛 알갱이로 흩어집니다. */
class DawnMageRenderer extends UnitGeoRenderer<DawnMageEntity> {

    private static final float BAR_WIDTH = 50.0F;
    private static final float[] GOLD = {1.0F, 0.72F, 0.27F};
    private static final List<SwallowTrail.Blade> STAFF = List.of(new SwallowTrail.Blade("staff", 14.0F, 32.0F, GOLD, SwallowInk.CREAM));

    private final Map<DawnMageEntity, SwallowTrail> trails = new WeakHashMap<>();
    private SwallowTrail trail = new SwallowTrail(null, STAFF);
    /** 지금 그리는 영웅과 그 자리를 되돌리는 행렬 */
    private DawnMageEntity drawing;
    private Matrix4f away = new Matrix4f();
    private Vec3 origin = Vec3.ZERO;

    DawnMageRenderer(EntityRendererProvider.Context context) {
        super(context, "dawn_mage", 0.45F);
        BoneMesh.clear();
    }

    @Override
    public void render(DawnMageEntity hero, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float gone = hero.scattered(partialTick), left = 1.0F - (float) SwallowInk.ease(gone);
        Vec3 at = hero.getPosition(partialTick);
        double now = hero.tickCount + partialTick;
        this.shadowRadius = 0.45F * left;
        this.trail = this.trails.computeIfAbsent(hero, key -> new SwallowTrail(null, STAFF));
        this.trail.begin(pose, at, now, false, hero.isAlive() && !hero.isRunning());
        this.drawing = hero;
        this.origin = at;
        this.away = pose.last().pose().copy();
        this.away.invert();
        if (left > 0.0F) {
            pose.pushPose();
            pose.scale(left, left, left);
            super.render(hero, yaw, partialTick, pose, buffer, light);
            pose.popPose();
        }
        SwallowTrail trail = this.trail;
        trail.end();
        new DawnEffects(hero, pose, buffer, at, partialTick).draw();
        SwallowInk.add(pose, at, 0.0F, 1.0F, ink -> trail.drawBlades(ink, at));
    }

    @Override
    public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
        if (Math.abs(bone.getScaleX()) < 0.02F && Math.abs(bone.getScaleY()) < 0.02F) return;
        pose.pushPose();
        RenderUtils.prepMatrixForBone(pose, bone);
        this.trail.seen(bone, pose);
        if (bone.name.equals("sun")) orb(bone, pose);
        BoneMesh.draw(bone, pose, out, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        for (GeoBone child : bone.childBones) renderRecursively(child, pose, out, light, overlay, red, green, blue, alpha);
        pose.popPose();
    }

    /** 지팡이 안의 해가 있는 자리를 적어 둡니다. 던지는 빛이 여기서 떠납니다. */
    private void orb(GeoBone bone, PoseStack pose) {
        Matrix4f place = this.away.copy();
        place.multiply(pose.last().pose());
        Vector4f spot = new Vector4f(bone.rotationPointX / 16.0F, bone.rotationPointY / 16.0F, bone.rotationPointZ / 16.0F, 1.0F);
        spot.transform(place);
        this.drawing.show.orb = this.origin.add(spot.x(), spot.y(), spot.z());
    }

    // ── 이름표 ──

    @Override
    public boolean shouldShowName(DawnMageEntity hero) {
        return hero.isAlive();
    }

    @Override
    protected void renderNameTag(DawnMageEntity hero, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(hero) > 4096.0D) return;
        pose.pushPose();
        pose.translate(0.0D, 2.85D, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        if (TurretUpgradeHint.canUpgrade(hero)) line(TurretUpgradeHint.STAR, -42.0F, TurretUpgradeHint.STAR_COLOR, pose, buffer, light);
        line(hero.getType().getDescription(), -32.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("Lv. %d (%d/%d)", hero.getTurretLevel(), (int) hero.getHealth(), (int) hero.getMaxHealth())), -22.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("XP: %d/%d", hero.getXp(), hero.getNeededXp())), -12.0F, -1, pose, buffer, light);
        float health = hero.getHealth() / hero.getMaxHealth();
        bar(2.0F, health, health < 0.25F ? 0xFF0000 : health < 0.5F ? 0xFFFF00 : 0x00FF00, pose, buffer);
        bar(7.0F, hero.getXp() / (float) hero.getNeededXp(), 0xFFB03A, pose, buffer);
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
