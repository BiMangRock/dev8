package changmin.changmin_villager_turret.tide.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.crane.client.CraneShape;
import changmin.changmin_villager_turret.tide.TideAnchorEntity;
import changmin.changmin_villager_turret.tide.TideShow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

import static changmin.changmin_villager_turret.swallow.client.SwallowInk.clamp;
import static changmin.changmin_villager_turret.swallow.client.SwallowInk.ease;

/** 너울의 스킬 효과를 입체로 그립니다. 길이는 16칸 = 1블록이고, 시간은 초입니다. 앞은 -z입니다. */
final class TideEffects {

    private static final RenderType SOLID = RenderType.entityCutoutNoCull(new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/swallow/dot.png"));
    private static final double TAU = Math.PI * 2.0D;
    /** 손을 뻗기 시작해서 촉수가 떠나는 때, 영혼을 잡아채는 때(초). 앞 동작에서 넘어오는 3틱을 더한 값입니다. */
    private static final double THROWN = 0.51D;
    private static final double YANKED = 0.77D;
    private static final int[] DROPS = {0x22A0A6, 0x5CD0C8, 0xB8F4E8, 0xFFFFFF};

    private final PoseStack pose;
    private final MultiBufferSource buffer;
    private final TideAnchorEntity hero;
    private final TideShow show;
    private final Vec3 origin;
    private final double now;
    private final float partialTick;

    TideEffects(TideAnchorEntity hero, PoseStack pose, MultiBufferSource buffer, Vec3 origin, float partialTick) {
        this.hero = hero;
        this.show = hero.show;
        this.pose = pose;
        this.buffer = buffer;
        this.origin = origin;
        this.now = hero.tickCount + partialTick;
        this.partialTick = partialTick;
    }

    void draw(TideStream stream, Map<TideShow.Arm, TideTentacle> tentacles, SoulPainter painter) {
        for (TideShow.Arm arm : this.show.arms.values()) arm(arm, tentacles);
        for (TideShow.Arm arm : this.show.sinking) arm(arm, tentacles);
        for (TideShow.Splash splash : this.show.splashes) splash(splash);
        for (TideShow.Swell swell : this.show.swells) swell(swell);
        for (TideShow.Bit bit : this.show.bits) bit(bit);
        for (TideShow.Heal heal : this.show.heals) heal(heal);
        for (TideStream.Drip drip : stream.drips) drip(drip);
        soul(stream.hand, painter);
    }

    /** 끌려 나온 영혼을 그 적의 모습으로 그립니다. pose는 영혼의 발밑 */
    interface SoulPainter {
        void paint(LivingEntity foe, float alpha);
    }

    // ── 보조 ──

    private double since(double tick) { return (this.now - tick) / 20.0D; }

    /** 월드의 자리로 옮기고 칸 단위로 맞춥니다. 끝나면 popPose */
    private void at(Vec3 where) {
        this.pose.pushPose();
        this.pose.translate(where.x - this.origin.x, where.y - this.origin.y, where.z - this.origin.z);
        this.pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
    }

    private void x(double angle) { this.pose.mulPose(Vector3f.XP.rotation((float) angle)); }
    private void y(double angle) { this.pose.mulPose(Vector3f.YP.rotation((float) angle)); }

    /** 앞(-z)이 그 쪽을 보게 돌립니다. */
    private void face(float yaw) { this.pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - yaw)); }

    private void size(double size) { size(size, size, size); }

    private void size(double x, double y, double z) { this.pose.scale((float) Math.max(0.01D, x), (float) Math.max(0.01D, y), (float) Math.max(0.01D, z)); }

    private void water(CraneShape shape) { shape.draw(this.pose, out(), true); }

    private void glow(CraneShape shape) { shape.draw(this.pose, out(), false); }

    private void cube(int colour, boolean lit) {
        TideShapes.CUBE.draw(this.pose, out(), lit, (colour >> 16 & 255) / 255.0F, (colour >> 8 & 255) / 255.0F, (colour & 255) / 255.0F);
    }

    private VertexConsumer out() { return this.buffer.getBuffer(SOLID); }

    private static double bump(double k) { return Math.sin(Math.PI * clamp(k)); }

    private int lightAt(Vec3 where) { return LevelRenderer.getLightColor(this.hero.level, new BlockPos(where.add(0.0D, 0.5D, 0.0D))); }

    // ── 촉수 ──

    private void arm(TideShow.Arm arm, Map<TideShow.Arm, TideTentacle> tentacles) {
        double age = since(arm.born), gone = arm.gone > 0 ? since(arm.gone) : 0.0D;
        int light = lightAt(arm.at);
        if (gone * 20.0D < TideShow.SINK - 1) {
            TideTentacle tentacle = tentacles.computeIfAbsent(arm, key -> new TideTentacle(key, this.now));
            tentacle.pose(arm, this.now);
            at(arm.at);
            face(TideShow.yaw(arm, this.now));
            size(16.0D * arm.size);
            tentacle.piece.draw(this.pose, this.buffer, light, bone -> true, null);
            tentacle.piece.drawGlow(this.pose, this.buffer, bone -> true);
            this.pose.popPose();
        }
        nest(arm, clamp(arm.old ? 1.0D : age / 0.3D) * (1.0D - ease((gone - 0.25D) / 0.4D)), light);
    }

    /** 밑동을 에워싼 깨진 바위와 거품 */
    private void nest(TideShow.Arm arm, double k, int light) {
        if (k <= 0.01D) return;
        double t = this.now / 20.0D;
        at(arm.at);
        size(arm.size);
        for (int i = 0; i < 20; i++) {
            this.pose.pushPose();
            if (i < 11) {
                double a = i / 11.0D * TAU + i % 3 * 0.1D, far = 7.6D + i % 2 * 1.6D, up = 1.0D - Math.pow(1.0D - clamp(k * 1.4D - i % 4 * 0.08D), 3.0D);
                this.pose.translate(Math.sin(a) * far, -3.4D + 3.8D * up, Math.cos(a) * far);
                y(a);
                x(0.6D * up);
                size((0.62D + 0.13D * (i * 5 % 4)) * Math.min(1.0D, up * 2.0D));
                TideShapes.STONE[i % 3].draw(this.pose, out(), true, 1.0F, 1.0F, 1.0F, light);
            } else {
                double a = i * 2.4D + t * 0.7D, far = 5.4D + i % 3 * 0.5D;
                this.pose.translate(Math.sin(a) * far, 0.9D + 0.7D * Math.sin(t * 4.0D + i), Math.cos(a) * far);
                size(0.95D * k);
                water(TideShapes.FOAM);
            }
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    // ── 물 ──

    private void bit(TideShow.Bit bit) {
        double t = since(bit.from());
        if (t < 0.0D || t >= bit.life()) return;
        int seed = System.identityHashCode(bit) & 255;
        at(bit.at(t));
        x(seed + t * 4.0D);
        y(seed * 0.7D);
        size(bit.size() * 16.0D * clamp((bit.life() - t) * 4.0D));
        cube(bit.colour(), true);
        this.pose.popPose();
    }

    /** 닻 끝에서 흩날리는 물방울 넷. 차츰 처지며 가늘어집니다. */
    private void drip(TideStream.Drip drip) {
        double age = (this.now - drip.time()) / TideStream.LIFE;
        if (age < 0.0D || age >= 1.0D) return;
        for (int i = 0; i < 4; i++) {
            double h = (drip.seed() * 13 + i * 7) % 11 / 11.0D, u = i / 3.0D;
            at(drip.inner().lerp(drip.outer(), u + (h - 0.5D) * 0.2D).add(0.0D, -0.9D * age * age * (0.4D + h), 0.0D));
            x(drip.seed() + i);
            y(drip.seed() * 2.0D);
            size(drip.strength() * Math.pow(1.0D - age, 0.8D) * (1.2D + 2.2D * u) * (0.7D + 0.5D * h));
            cube(DROPS[(int) Math.min(3L, Math.round(u * 2.0D + h * 1.4D))], true);
            this.pose.popPose();
        }
    }

    /** 둥근 물보라: 가운데가 부풀었다 꺼지며 물 언덕이 고리로 밀려 나가고, 물방울과 거품이 튑니다. */
    private void splash(TideShow.Splash splash) {
        double k = since(splash.from()) / splash.life(), wide = splash.wide(), high = splash.high();
        if (k <= 0.0D || k >= 1.0D) return;
        double out = 1.0D - (1.0D - k) * (1.0D - k);
        at(splash.at());
        for (int i = 0; i < 36; i++) {
            this.pose.pushPose();
            if (i == 0) {
                double h = Math.sin(Math.PI * Math.pow(clamp(k / 0.5D), 0.7D)), r = wide * (0.3D + 0.25D * k) * Math.min(1.0D, h * 3.0D);
                this.pose.translate(0.0D, -0.3D, 0.0D);
                y(1.0D);
                size(r, high * 0.5D * h, r);
                water(TideShapes.HILL[0]);
            } else if (i < 13) {
                double a = i / 12.0D * TAU, far = wide * (0.25D + 0.8D * out), h = Math.sin(Math.PI * Math.pow(clamp(k * 1.05D), 0.6D)) * (0.8D + 0.13D * (i * 5 % 4));
                this.pose.translate(Math.sin(a) * far, -0.3D, Math.cos(a) * far);
                y(a);
                size(wide * (0.2D + 0.16D * out) * Math.min(1.0D, h * 2.5D), high * 0.27D * h, wide * 0.22D * Math.min(1.0D, h * 2.0D));
                water(TideShapes.HILL[i % 2]);
            } else if (i < 24) {
                double a = i * 2.4D, j = i * 7 % 11 / 11.0D, u = clamp(k * 1.15D - j * 0.1D), far = wide * (0.2D + (0.65D + 0.55D * j) * u);
                this.pose.translate(Math.sin(a) * far, Math.max(0.5D, high * (2.5D + 1.3D * (1.0D - j)) * u * (1.0D - u)), Math.cos(a) * far);
                y(a);
                size(wide * (0.055D + 0.03D * (i % 3)) * Math.min(1.0D, u * 8.0D) * (1.0D - ease((u - 0.72D) / 0.28D)));
                water(TideShapes.BLOB);
            } else {
                double a = i / 12.0D * TAU + 0.26D, far = wide * (0.3D + 0.85D * out), h = Math.sin(Math.PI * Math.pow(k, 0.75D));
                int j = i * 5 % 3;
                this.pose.translate(Math.sin(a) * far, high * (0.12D + 0.06D * j) * h + 1.0D, Math.cos(a) * far);
                y(a * 3.0D + k);
                size(wide * (0.13D + 0.035D * j) * h);
                water(TideShapes.PUFF);
            }
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    /** 밖으로 밀려 나가는 물벽. 물마루에는 거품이 입니다. */
    private void swell(TideShow.Swell swell) {
        double t = since(swell.from()), k = t / swell.life();
        if (k <= 0.0D || k >= 1.0D) return;
        boolean tide = swell.tide();
        double far = tide ? 14.0D + 92.0D * (1.0D - Math.pow(1.0D - clamp(t / 1.05D), 1.6D)) : 20.0D + 44.0D * (1.0D - (1.0D - k) * (1.0D - k));
        double tall = tide ? 2.1D * clamp(t / 0.16D) * (1.0D - ease((t - 0.55D) / 0.55D)) : 0.95D * Math.pow(bump(k), 0.7D);
        double arc = tide ? TAU : 2.5D;
        int count = tide ? 44 : 13;
        if (tall <= 0.18D) return;
        at(swell.at());
        face(swell.yaw());
        for (int i = 0; i < count; i++) {
            double u = tide ? i / (double) count : (i + 0.5D) / count - 0.5D, a = u * arc, edge = tide ? 1.0D : Math.pow(Math.max(0.0D, Math.cos(Math.PI * u * 0.92D)), 0.6D);
            double h = tall * edge * (1.0D + 0.09D * Math.sin(i / (double) count * TAU * 5.0D + t * 6.0D)), deep = 0.35D + 0.65D * h;
            this.pose.pushPose();
            this.pose.translate(-Math.sin(a) * far, -0.4D, -Math.cos(a) * far);
            y(a + Math.PI);
            size(arc * far / count / 7.1D, h, deep);
            water(TideShapes.CURL[i % 3]);
            this.pose.popPose();
            double crest = far + 8.5D * deep, c = a + arc / count * 0.25D * (i % 3 - 1), foam = Math.min(arc * crest / count, 6.6D * h) * (0.62D + 0.13D * (i * 5 % 3));
            this.pose.pushPose();
            this.pose.translate(-Math.sin(c) * crest, 13.4D * h + 0.8D * Math.sin(i * 1.9D + t * 7.0D), -Math.cos(c) * crest);
            y(i * 2.1D);
            size(foam, foam * 0.85D, foam);
            water(TideShapes.PUFF);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    /** 맞은 적에게서 둥글게 날아와 몸에 스며드는 회복 */
    private void heal(TideShow.Heal heal) {
        double k = since(heal.from());
        if (k <= 0.0D || k >= 1.0D) return;
        double u = ease(k * 1.1D);
        Vec3 to = this.origin.add((heal.order() % 3 - 1) * 0.35D, 1.7D, 0.0D);
        at(heal.at().add(0.0D, 1.3D, 0.0D).lerp(to, u).add(0.0D, 1.25D * Math.sin(Math.PI * u), 0.0D));
        y(this.now / 7.0D + heal.order());
        size(Math.min(1.0D, k * 6.0D) * (1.0D - ease((k - 0.8D) / 0.2D)));
        glow(TideShapes.PLUS);
        this.pose.popPose();
    }

    // ── 영혼 낚기 ──

    private void soul(Vec3 hand, SoulPainter painter) {
        if (this.show.soulFoe < 0 || !(this.hero.level.getEntity(this.show.soulFoe) instanceof LivingEntity foe)) return;
        double t = since(this.show.soulAt), back = ease(since(this.show.soulBack) / 0.35D), pull = this.show.pulled ? ease((t - YANKED) / 0.22D) : 0.0D, out = pull * (1.0D - back);
        Vec3 body = foe.getPosition(this.partialTick), where = body.lerp(this.show.soul, out);
        this.show.body = body;
        Vec3 heart = body.add(0.0D, foe.getBbHeight() * 0.65D, 0.0D), chest = where.add(0.0D, foe.getBbHeight() * 0.65D, 0.0D);
        double free = clamp((t - YANKED - 0.75D) / 0.3D), thrown = clamp((t - THROWN) / 0.14D);
        if (t < YANKED + 1.05D && back <= 0.0D) rope(hand, pull > 0.0D ? chest : heart, thrown, t, clamp((t - THROWN - 0.1D) / 0.12D) * (1.0D - free), 1.0D - free);
        else if (back < 1.0D && this.show.pulled) rope(heart, chest, 1.0D, t * 0.4D, 0.0D, 0.42D * (1.0D - back));
        if (!this.show.pulled || t < YANKED - 0.05D || back >= 1.0D) return;
        double hit = since(this.show.soulHit), shake = hit >= 0.0D && hit < 0.35D ? Math.sin(hit * 60.0D) * 1.6D * (1.0D - hit / 0.35D) : 0.0D;
        at(where.add(0.0D, (0.15D + 0.05D * Math.sin(t * 5.0D)) * out, 0.0D));
        this.pose.translate(shake, 0.0D, shake * 0.6D);
        size(16.0D);
        painter.paint(foe, (float) (0.72D * clamp((t - YANKED + 0.05D) / 0.08D) * (1.0D - back * 0.6D)));
        this.pose.popPose();
    }

    /** 마디를 이어 붙여 물결치며 뻗는 촉수. coil이면 끝이 상대를 휘감습니다. */
    private void rope(Vec3 a, Vec3 b, double k, double t, double coil, double thick) {
        if (k <= 0.01D || thick <= 0.02D) return;
        Vec3 way = b.subtract(a), side = new Vec3(way.z, 0.0D, -way.x).normalize();
        double length = way.length();
        for (int i = 0; i < 58; i++) {
            double big;
            if (i < 40) {
                double u = i / 39.0D, w = Math.sin(Math.PI * u) * Math.min(0.38D, length * k * 0.09D);
                at(a.add(way.scale(u * k)).add(side.scale(w * Math.sin(u * 9.0D - t * 13.0D))).add(0.0D, w * 0.7D * Math.cos(u * 7.0D - t * 11.0D), 0.0D));
                big = thick * (3.0D - 1.3D * u);
            } else {
                double v = (i - 40) / 17.0D, w = v * TAU * 1.7D + t * 1.5D, r = (6.6D - 1.2D * v) / 16.0D;
                at(b.add(Math.cos(w) * r, (-5.0D + 11.0D * v) / 16.0D, Math.sin(w) * r));
                big = thick * coil * (2.0D - 1.1D * v);
            }
            x(i);
            y(i * 2.0D + t);
            size(big * 0.54D);
            if (big > 0.02D) glow(TideShapes.LINK);
            this.pose.popPose();
        }
    }
}
