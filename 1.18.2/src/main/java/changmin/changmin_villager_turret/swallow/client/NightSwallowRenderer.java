package changmin.changmin_villager_turret.swallow.client;

import changmin.changmin_villager_turret.client.TurretUpgradeHint;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.queen.client.BoneMesh;
import changmin.changmin_villager_turret.swallow.NightSwallowEntity;
import changmin.changmin_villager_turret.swallow.SwallowLeap;
import changmin.changmin_villager_turret.swallow.SwallowShow;
import changmin.changmin_villager_turret.swallow.client.SwallowInk.Sheet;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** 밤제비와 스킬의 빛. 쓰러지면 몸이 깃털과 제비 떼로 흩어집니다. */
class NightSwallowRenderer extends UnitGeoRenderer<NightSwallowEntity> {

    private static final float BAR_WIDTH = 50.0F;
    private static final int LAST_BIRDS = 12;

    private static final List<SwallowTrail.Blade> DAGGERS = List.of(new SwallowTrail.Blade("dagger_r", 8.0F, 21.0F, SwallowInk.SKY, SwallowInk.WHITE),
            new SwallowTrail.Blade("dagger_l", 8.0F, 21.0F, SwallowInk.RUST, SwallowInk.CREAM));

    private final Map<NightSwallowEntity, SwallowTrail> trails = new WeakHashMap<>();
    private SwallowTrail trail = new SwallowTrail(SwallowInk.GHOST, DAGGERS);
    /** 밤사냥 동안 그림자처럼 어두워진 몸 */
    private boolean shadow;

    NightSwallowRenderer(EntityRendererProvider.Context context) {
        super(context, "night_swallow", 0.45F);
        BoneMesh.clear();
    }

    @Override
    public void render(NightSwallowEntity hero, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float gone = hero.scattered(partialTick), left = 1.0F - (float) SwallowInk.ease(gone);
        Vec3 at = hero.getPosition(partialTick);
        double now = hero.tickCount + partialTick;
        SwallowLeap leap = hero.leap();
        boolean rushing = leap != null && leap.isRushing(hero.leapTick(partialTick) + 0.5D);
        this.shadow = hero.show.isShadow();
        this.shadowRadius = 0.45F * left;
        this.trail = this.trails.computeIfAbsent(hero, key -> new SwallowTrail(SwallowInk.GHOST, DAGGERS));
        this.trail.begin(pose, at, now, rushing, rushing || now - hero.show.spinAt < 13.0D || hero.show.isHunting());
        if (left > 0.0F) {
            pose.pushPose();
            pose.scale(left, left, left);
            super.render(hero, yaw, partialTick, pose, buffer, light);
            pose.popPose();
        }
        SwallowTrail trail = this.trail;
        trail.end();
        trail.drawGhosts(pose, buffer);
        SwallowInk.add(pose, at, 0.0F, 1.0F, ink -> {
            trail.drawBlades(ink, at);
            paint(ink, hero, at, now, partialTick);
        });
    }

    @Override
    public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
        if (Math.abs(bone.getScaleX()) < 0.02F && Math.abs(bone.getScaleY()) < 0.02F) return;
        pose.pushPose();
        RenderUtils.prepMatrixForBone(pose, bone);
        this.trail.seen(bone, pose);
        BoneMesh.draw(bone, pose, out, light, overlay, this.shadow ? 0.3F : 1.0F, this.shadow ? 0.42F : 1.0F, this.shadow ? 0.8F : 1.0F, 1.0F);
        for (GeoBone child : bone.childBones) renderRecursively(child, pose, out, light, overlay, red, green, blue, alpha);
        pose.popPose();
    }

    // ── 스킬의 빛. 좌표는 16칸 = 1블록 ──

    private static void paint(SwallowInk ink, NightSwallowEntity hero, Vec3 origin, double now, float partialTick) {
        SwallowShow show = hero.show;
        for (SwallowShow.Scar scar : show.scars) scar(ink, scar, scar.at().subtract(origin).scale(16.0D), now);
        spin(ink, (now - show.spinAt) / 13.2D);
        ripple(ink, Vec3.ZERO, 40.0D, (now - show.landAt) / 8.0D);
        reset(ink, (now - show.resetAt) / 20.0D);
        double hunt = (now - show.huntAt) / 20.0D, burst = (now - show.burstAt) / 20.0D;
        if (!show.isHunting() && (burst < 0.0D || burst > 1.7D)) hunt = -1.0D;
        if (hunt >= 0.0D) {
            Vec3 center = show.center.subtract(origin).scale(16.0D);
            double on = SwallowInk.ease(hunt / 0.3D) * (show.isHunting() ? 1.0D : 1.0D - SwallowInk.ease(burst / 0.5D));
            ink.flat(Sheet.ZONE, 170.0D * SwallowInk.out(hunt / 0.4D), center.x, center.y + 0.5D, center.z, 0.0D, SwallowInk.ALL, SwallowInk.WHITE, on * 0.85D);
            for (int i = 0; i < show.marks.size(); i++) mark(ink, hero, show, i, center, origin, now, partialTick);
        }
        if (hero.isDeadOrDying()) lastBirds(ink, (hero.deathTime + partialTick - NightSwallowEntity.SCATTER_TICK) / 20.0D);
    }

    /** 가늘고 긴 베인 자리. 밤사냥의 상처는 떨리면서 터질 때까지 남습니다. */
    private static void scar(SwallowInk ink, SwallowShow.Scar scar, Vec3 at, double now) {
        double age = (now - scar.from()) / 20.0D;
        if (age < 0.0D) return;
        boolean stays = scar.until() == 0;
        double left = (scar.until() - now) / 20.0D, size = scar.size() * 16.0D;
        double open = 1.0D - Math.pow(1.0D - SwallowInk.clamp(age / 0.07D), 2.0D);
        double tall = stays && age > 0.16D ? 0.62D + 0.1D * Math.sin(now * 1.5D + scar.roll() * 9.0D) : 1.15D - 0.5D * SwallowInk.clamp(age / 0.2D);
        ink.board(scar.rust() ? Sheet.SLIT_RUST : Sheet.SLIT_SKY, at.x, at.y, at.z, size * open, size * tall, scar.roll(), stays ? 1.0D : left / 0.16D, -8.0D);
    }

    private static void spin(SwallowInk ink, double k) {
        if (k <= 0.0D || k >= 1.0D) return;
        for (int i = 0; i < 2; i++) {
            double size = 84.0D * (i == 0 ? 1.0D : 0.8D) * (0.6D + 0.4D * Math.min(1.0D, k * 3.0D));
            ink.flat(i == 0 ? Sheet.RING_SKY : Sheet.RING_RUST, size, 0.0D, 21.0D - i * 7.0D, 0.0D, -k * 14.0D - i * Math.PI, SwallowInk.ALL, SwallowInk.WHITE,
                    SwallowInk.clamp(3.0D - 3.0D * k) * SwallowInk.clamp(k * 8.0D));
        }
        ripple(ink, Vec3.ZERO, 115.0D, k * 1.2D - 0.12D);
    }

    private static void ripple(SwallowInk ink, Vec3 at, double size, double k) {
        if (k > 0.0D && k < 1.0D) ink.flat(Sheet.WAVE, size * (1.0D - (1.0D - k) * (1.0D - k)) + 4.0D, at.x, at.y + 0.6D, at.z, 0.0D, SwallowInk.ALL, SwallowInk.WHITE, 1.4D - 1.4D * k);
    }

    /** 스킬이 돌아왔다는 표시가 이름표 위에 톡 튀어나옵니다. */
    private static void reset(SwallowInk ink, double t) {
        if (t < 0.0D || t > 0.9D) return;
        double k = t / 0.2D, pop = k < 0.5D ? 2.6D * k : 1.3D - 0.6D * (Math.min(1.0D, k) - 0.5D);
        ink.board(Sheet.RESET, 0.0D, 64.0D + 4.0D * SwallowInk.out(t / 0.9D), 0.0D, 11.0D * pop, 11.0D * pop, 0.0D, (0.9D - t) / 0.2D, 0.0D);
    }

    /** 가슴에서 날아간 제비가 적의 머리 위에 표식으로 앉고, 터지면 흩어져 날아오릅니다. */
    private static void mark(SwallowInk ink, NightSwallowEntity hero, SwallowShow show, int i, Vec3 center, Vec3 origin, double now, float partialTick) {
        SwallowShow.Mark mark = show.marks.get(i);
        Entity foe = hero.level.getEntity(mark.foe());
        boolean alive = foe instanceof LivingEntity living && living.isAlive();
        Vec3 feet = (alive ? foe.getPosition(partialTick) : mark.at()).subtract(origin).scale(16.0D);
        double hunt = (now - show.huntAt) / 20.0D, bang = (now - show.burstOf(i)) / 20.0D, flap = now * 0.45D + i * 0.3D;
        if (show.isHunting() || bang < 0.0D) {
            if (!alive) return;
            Vec3 top = feet.add(0.0D, foe.getBbHeight() * 16.0D + 13.0D + Math.sin(now * 0.2D + i) * 0.8D, 0.0D);
            double u = (hunt - i * 0.03D) / 0.32D;
            if (u <= 0.0D) return;
            if (u < 1.0D) {
                Vec3 from = show.start.subtract(origin).scale(16.0D).add(0.0D, 30.0D, 0.0D), at = from.lerp(top, u).add(0.0D, 16.0D * Math.sin(Math.PI * u), 0.0D);
                bird(ink, at, 1, flap, 12.0D, (i % 5 - 2) * 0.2D, 3.0D * u);
            } else {
                double size = 13.0D * (1.0D + 1.1D * SwallowInk.clamp(1.0D - (u - 1.0D) * 2.0D));
                ink.board(Sheet.BIRD_RUST_OPEN, top.x, top.y, top.z, size, size, Math.PI, 1.0D, 0.0D);
            }
            return;
        }
        ripple(ink, new Vec3(feet.x, Math.max(center.y, feet.y), feet.z), 58.0D, bang / 0.45D);
        for (int n = 0; n < 3; n++) {
            double k = bang - n * 0.09D;
            if (k <= 0.0D || k >= 1.5D) continue;
            double w = (i + n * 5) * 2.4D, out = SwallowInk.out(k / 1.5D);
            Vec3 at = feet.add(Math.cos(w) * 46.0D * out, 24.0D + (74.0D + (i + n) % 4 * 12.0D) * out, Math.sin(w) * 46.0D * out);
            bird(ink, at, (i + n) % 3 == 1 ? 1 : 0, now * 0.35D + n * 0.37D + i * 0.21D, 11.0D + (i + n) % 3 * 2.0D, Math.sin(w) * 0.5D, 3.0D - 2.1D * k);
        }
    }

    private static void lastBirds(SwallowInk ink, double t) {
        for (int i = 0; i < LAST_BIRDS; i++) {
            double k = (t - i % 4 * 0.06D) / 1.3D;
            if (k <= 0.0D || k >= 1.0D) continue;
            double w = i * 2.4D + k * 1.5D, out = SwallowInk.out(k);
            bird(ink, new Vec3(Math.cos(w) * 34.0D * out, 6.0D + (50.0D + i % 5 * 9.0D) * k, Math.sin(w) * 34.0D * out), i % 3 == 1 ? 1 : 0,
                    t * 7.0D + i * 0.37D, 11.0D + i % 3 * 2.0D, Math.sin(w) * 0.5D, 3.0D - 3.0D * k);
        }
    }

    private static void bird(SwallowInk ink, Vec3 at, int colour, double flap, double size, double roll, double alpha) {
        boolean open = flap - Math.floor(flap) < 0.5D;
        Sheet sheet = colour == 0 ? open ? Sheet.BIRD_SKY_OPEN : Sheet.BIRD_SKY_FOLD : open ? Sheet.BIRD_RUST_OPEN : Sheet.BIRD_RUST_FOLD;
        ink.board(sheet, at.x, at.y, at.z, size, size, roll, alpha, 0.0D);
    }

    // ── 이름표 ──

    @Override
    public boolean shouldShowName(NightSwallowEntity hero) {
        return hero.isAlive() && !hero.show.isShadow();
    }

    @Override
    protected void renderNameTag(NightSwallowEntity hero, Component name, PoseStack pose, MultiBufferSource buffer, int light) {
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
        bar(7.0F, hero.getXp() / (float) hero.getNeededXp(), 0xF6965A, pose, buffer);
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
