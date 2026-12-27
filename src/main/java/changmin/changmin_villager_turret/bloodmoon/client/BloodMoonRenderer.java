package changmin.changmin_villager_turret.bloodmoon.client;

import changmin.changmin_villager_turret.bloodmoon.BloodMoonEntity;
import changmin.changmin_villager_turret.bloodmoon.BloodMove;
import changmin.changmin_villager_turret.bloodmoon.BloodScene;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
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
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** 적월과 스킬의 효과. 쓰러지면 몸이 재가 되어 흩어집니다. */
class BloodMoonRenderer extends UnitGeoRenderer<BloodMoonEntity> {

    private static final float BAR_WIDTH = 50.0F;
    private static final RenderType GHOST = SwallowInk.ghost("bloodmoon/ghost");
    private static final RenderType SOLID = RenderType.entityCutoutNoCull(new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/swallow/dot.png"));
    /** 자리를 적어 둘 뼈와, 그 뼈에서 아래로 내려간 길이(1/32블록) */
    private static final String GRIP = "sword", TIP = "tip", CORE = "core", HAND = "left_hand";
    private static final float GRIP_DOWN = 10.0F, TIP_DOWN = 62.0F, HAND_DOWN = 10.0F;

    private final Map<BloodMoonEntity, SwallowTrail> ghosts = new WeakHashMap<>();
    private final Map<BloodMoonEntity, BloodTrail> trails = new WeakHashMap<>();
    private final Map<String, Vec3> seen = new HashMap<>();
    private SwallowTrail ghost = new SwallowTrail(GHOST, List.of());
    private Matrix4f away = new Matrix4f();
    private Vec3 origin = Vec3.ZERO;

    BloodMoonRenderer(EntityRendererProvider.Context context) {
        super(context, "blood_moon", 0.6F);
        BoneMesh.clear();
    }

    @Override
    public void render(BloodMoonEntity hero, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float left = 1.0F - (float) BloodBrush.ease(hero.scattered(partialTick));
        double now = hero.tickCount + partialTick;
        BloodScene scene = hero.scene();
        this.origin = hero.getPosition(partialTick);
        this.away = pose.last().pose().copy();
        this.away.invert();
        this.seen.clear();
        this.shadowRadius = 0.6F * left;
        this.ghost = this.ghosts.computeIfAbsent(hero, key -> new SwallowTrail(GHOST, List.of()));
        this.ghost.begin(pose, this.origin, now, scene != null && scene.move() == BloodMove.GLIDE && hero.isRushing(partialTick), false);
        if (left > 0.0F) {
            pose.pushPose();
            pose.scale(left, left, left);
            super.render(hero, yaw, partialTick, pose, buffer, light);
            pose.popPose();
        }
        this.ghost.end();
        this.ghost.drawGhosts(pose, buffer);
        Vec3 chest = this.origin.add(0.0D, 1.7D, 0.0D), core = this.seen.getOrDefault(CORE, chest), tip = this.seen.get(TIP);
        hero.show.core = core;
        hero.show.tip = tip;
        BloodBrush brush = new BloodBrush(pose, buffer.getBuffer(SOLID), this.origin, light);
        BloodTrail trail = this.trails.computeIfAbsent(hero, key -> new BloodTrail());
        if (tip != null && hero.isAlive() && !hero.isRunning()) trail.add(now, this.seen.get(GRIP), tip);
        trail.draw(brush, now);
        new BloodEffects(hero, brush, this.origin, this.entityRenderDispatcher.camera.getPosition(), core, this.seen.getOrDefault(HAND, chest), partialTick).draw();
    }

    @Override
    public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
        if (Math.abs(bone.getScaleX()) < 0.02F && Math.abs(bone.getScaleY()) < 0.02F) return;
        pose.pushPose();
        RenderUtils.prepMatrixForBone(pose, bone);
        this.ghost.seen(bone, pose);
        switch (bone.name) {
            case GRIP -> {
                see(GRIP, bone, pose, GRIP_DOWN);
                see(TIP, bone, pose, TIP_DOWN);
            }
            case CORE -> see(CORE, bone, pose, 0.0F);
            case HAND -> see(HAND, bone, pose, HAND_DOWN);
            default -> {}
        }
        BoneMesh.draw(bone, pose, out, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        for (GeoBone child : bone.childBones) renderRecursively(child, pose, out, light, overlay, red, green, blue, alpha);
        pose.popPose();
    }

    /** 뼈의 축에서 down만큼 내려간 점이 월드의 어디에 그려지는지 적어 둡니다. */
    private void see(String name, GeoBone bone, PoseStack pose, float down) {
        if (this.seen.containsKey(name)) return;
        Vector4f spot = new Vector4f(bone.rotationPointX / 16.0F, (bone.rotationPointY - down) / 16.0F, bone.rotationPointZ / 16.0F, 1.0F);
        spot.transform(pose.last().pose());
        spot.transform(this.away);
        this.seen.put(name, this.origin.add(spot.x(), spot.y(), spot.z()));
    }

    // ── 이름표 ──

    @Override
    public boolean shouldShowName(BloodMoonEntity hero) {
        return hero.isAlive() && !hero.show.isAloft();
    }

    @Override
    protected void renderNameTag(BloodMoonEntity hero, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
        if (this.entityRenderDispatcher.distanceToSqr(hero) > 4096.0D) return;
        pose.pushPose();
        pose.translate(0.0D, 3.95D, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.025F, -0.025F, 0.025F);
        if (TurretUpgradeHint.canUpgrade(hero)) line(TurretUpgradeHint.STAR, -42.0F, TurretUpgradeHint.STAR_COLOR, pose, buffer, light);
        line(hero.getType().getDescription(), -32.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("Lv. %d (%d/%d)", hero.getTurretLevel(), (int) hero.getHealth(), (int) hero.getMaxHealth())), -22.0F, -1, pose, buffer, light);
        line(new TextComponent(String.format("XP: %d/%d", hero.getXp(), hero.getNeededXp())), -12.0F, -1, pose, buffer, light);
        float health = hero.getHealth() / hero.getMaxHealth();
        bar(2.0F, health, health < 0.25F ? 0xFF0000 : health < 0.5F ? 0xFFFF00 : 0x00FF00, pose, buffer);
        bar(7.0F, hero.getXp() / (float) hero.getNeededXp(), 0xFF6A3C, pose, buffer);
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
