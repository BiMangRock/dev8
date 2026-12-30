package changmin.changmin_villager_turret.crane.client;

import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.crane.CloudCraneEntity;
import changmin.changmin_villager_turret.crane.CraneLeap;
import changmin.changmin_villager_turret.queen.client.BoneMesh;
import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.swallow.client.SwallowInk;
import changmin.changmin_villager_turret.swallow.client.SwallowInk.Sheet;
import changmin.changmin_villager_turret.swallow.client.SwallowTrail;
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

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** 구름학과 스킬의 효과. 쓰러지면 몸이 깃털로 흩어지고 학이 날아오릅니다. */
class CloudCraneRenderer extends UnitGeoRenderer<CloudCraneEntity> {

    private static final float BAR_WIDTH = 50.0F;
    private static final float[] JADE = {0.4F, 0.9F, 0.84F};
    private static final List<SwallowTrail.Blade> SWORD = List.of(new SwallowTrail.Blade("sword", 14.0F, 40.0F, JADE, SwallowInk.WHITE));
    private static final RenderType GHOST = SwallowInk.ghost("crane/ghost");

    private final Map<CloudCraneEntity, SwallowTrail> trails = new WeakHashMap<>();
    /** 학 내림 때와 쓰러진 뒤에 나타나는 큰 학 */
    private final Map<CloudCraneEntity, Piece> cranes = new WeakHashMap<>();
    private SwallowTrail trail = new SwallowTrail(GHOST, SWORD);

    CloudCraneRenderer(EntityRendererProvider.Context context) {
        super(context, "cloud_crane", 0.45F);
        BoneMesh.clear();
    }

    @Override
    public void render(CloudCraneEntity hero, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float gone = hero.scattered(partialTick), left = 1.0F - (float) SwallowInk.ease(gone);
        Vec3 at = hero.getPosition(partialTick);
        double now = hero.tickCount + partialTick;
        CraneLeap leap = hero.leap();
        boolean rushing = leap != null && leap.isRushing(hero.leapTick(partialTick) + 0.5D);
        this.shadowRadius = 0.45F * left;
        this.trail = this.trails.computeIfAbsent(hero, key -> new SwallowTrail(GHOST, SWORD));
        this.trail.begin(pose, at, now, rushing, hero.isAlive() && !hero.isRunning());
        if (left > 0.0F) {
            pose.pushPose();
            pose.scale(left, left, left);
            super.render(hero, yaw, partialTick, pose, buffer, light);
            pose.popPose();
        }
        SwallowTrail trail = this.trail;
        trail.end();
        trail.drawGhosts(pose, buffer);
        new CraneEffects(hero, pose, buffer, at, partialTick, light).draw(this.cranes.computeIfAbsent(hero, key -> new Piece("great_crane", "glide", true)));
        SwallowInk.add(pose, at, 0.0F, 1.0F, ink -> {
            trail.drawBlades(ink, at);
            reset(ink, (now - hero.show.resetAt) / 20.0D);
        });
    }

    @Override
    public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
        if (Math.abs(bone.getScaleX()) < 0.02F && Math.abs(bone.getScaleY()) < 0.02F) return;
        pose.pushPose();
        RenderUtils.prepMatrixForBone(pose, bone);
        this.trail.seen(bone, pose);
        BoneMesh.draw(bone, pose, out, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        for (GeoBone child : bone.childBones) renderRecursively(child, pose, out, light, overlay, red, green, blue, alpha);
        pose.popPose();
    }

    /** 스킬이 돌아왔다는 표시가 이름표 위에 톡 튀어나옵니다. */
    private static void reset(SwallowInk ink, double t) {
        if (t < 0.0D || t > 0.9D) return;
        double k = t / 0.2D, pop = k < 0.5D ? 2.6D * k : 1.3D - 0.6D * (Math.min(1.0D, k) - 0.5D);
        ink.board(Sheet.RESET, 0.0D, 64.0D + 4.0D * SwallowInk.out(t / 0.9D), 0.0D, 11.0D * pop, 11.0D * pop, 0.0D, (0.9D - t) / 0.2D, 0.0D);
    }

    // ── 이름표 ──

    @Override
    public boolean shouldShowName(CloudCraneEntity hero) {
        return hero.isAlive() && !hero.show.isAloft();
    }

    @Override
    protected void renderNameTag(CloudCraneEntity hero, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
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
        bar(7.0F, hero.getXp() / (float) hero.getNeededXp(), 0x5FE0C8, pose, buffer);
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
