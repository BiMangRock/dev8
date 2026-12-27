package changmin.changmin_villager_turret.dawn.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.crane.client.CraneShape;
import changmin.changmin_villager_turret.dawn.DawnMageEntity;
import changmin.changmin_villager_turret.dawn.DawnShow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static changmin.changmin_villager_turret.swallow.client.SwallowInk.clamp;
import static changmin.changmin_villager_turret.swallow.client.SwallowInk.ease;

/** 여명의 스킬 효과를 입체로 그립니다. 길이는 16칸 = 1블록이고, 시간은 초입니다. */
final class DawnEffects {

    private static final RenderType SOLID = RenderType.entityCutoutNoCull(new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/swallow/dot.png"));
    private static final double TAU = Math.PI * 2.0D;
    /** 부챗살 햇살 사이의 각도 */
    private static final double FAN = Math.toRadians(17.2D);

    private final PoseStack pose;
    private final MultiBufferSource buffer;
    private final DawnMageEntity hero;
    private final DawnShow show;
    private final Vec3 origin;
    private final double now;
    private final float partialTick;

    DawnEffects(DawnMageEntity hero, PoseStack pose, MultiBufferSource buffer, Vec3 origin, float partialTick) {
        this.hero = hero;
        this.show = hero.show;
        this.pose = pose;
        this.buffer = buffer;
        this.origin = origin;
        this.now = hero.tickCount + partialTick;
        this.partialTick = partialTick;
    }

    void draw() {
        for (DawnShow.Bit bit : this.show.bits) bit(bit);
        for (DawnShow.Hoop hoop : this.show.hoops) hoop(hoop);
        for (DawnShow.Dome dome : this.show.domes) dome(dome);
        for (DawnShow.Surge surge : this.show.surges) surge(surge);
        for (DawnShow.Flight flight : this.show.flights) flight(flight);
        for (DawnShow.Noon noon : this.show.noons) noon(noon);
        dial(this.show.dial(this.partialTick));
        veil(this.show.veil(this.partialTick));
        leap(this.show.leap(this.partialTick));
        day(this.show.day(this.partialTick));
    }

    // ── 보조 ──

    private double since(double tick) { return (this.now - tick) / 20.0D; }

    /** 월드의 자리로 옮기고 칸 단위로 맞춥니다. 끝나면 popPose */
    private void at(Vec3 where) {
        this.pose.pushPose();
        this.pose.translate(where.x - this.origin.x, where.y - this.origin.y, where.z - this.origin.z);
        this.pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
    }

    /** 기술을 시작한 자리에서, 앞이 -z이고 오른쪽이 +x가 되게 돌립니다. */
    private void stage(double x, double y, double z) {
        at(this.show.world(x, y, z));
        this.pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - this.show.yaw));
    }

    private void x(double angle) { this.pose.mulPose(Vector3f.XP.rotation((float) angle)); }
    private void y(double angle) { this.pose.mulPose(Vector3f.YP.rotation((float) angle)); }
    private void z(double angle) { this.pose.mulPose(Vector3f.ZP.rotation((float) angle)); }

    private void size(double size) { size(size, size, size); }

    private void size(double x, double y, double z) {
        this.pose.scale((float) Math.max(0.001D, x), (float) Math.max(0.001D, y), (float) Math.max(0.001D, z));
    }

    private void solid(CraneShape shape) { shape.draw(this.pose, out(), true); }

    private void glow(CraneShape shape) { shape.draw(this.pose, out(), false); }

    private void glass(CraneShape shape, double alpha) { DawnGlass.add(shape, this.pose, alpha); }

    private VertexConsumer out() { return this.buffer.getBuffer(SOLID); }

    private static double bump(double k) { return Math.sin(Math.PI * clamp(k)); }

    /** +z가 way를 보게 돌립니다. */
    private void face(Vec3 way) {
        y(Math.atan2(way.x, way.z));
        x(-Math.atan2(way.y, way.horizontalDistance()));
    }

    // ── 흩어지는 것 ──

    private void bit(DawnShow.Bit bit) {
        double t = since(bit.from());
        if (t < 0.0D || t >= bit.life()) return;
        int seed = System.identityHashCode(bit) & 255, colour = bit.colour();
        at(bit.at(t));
        x(seed + t * 4.0D);
        y(seed * 0.7D + t * 5.0D);
        size(bit.size() * clamp((bit.life() - t) * 4.0D));
        DawnShapes.CUBE.draw(this.pose, out(), false, (colour >> 16 & 255) / 255.0F, (colour >> 8 & 255) / 255.0F, (colour & 255) / 255.0F);
        this.pose.popPose();
    }

    private void hoop(DawnShow.Hoop hoop) {
        double k = since(hoop.from()) / hoop.life();
        if (k < 0.0D || k >= 1.0D) return;
        at(hoop.at());
        face(hoop.way());
        double grown = hoop.size() * 16.0D * (0.35D + 0.65D * (1.0D - Math.pow(1.0D - k, 3.0D)));
        size(grown, grown, grown * 0.8D);
        glass(DawnShapes.HOOP, 1.0D - k * k);
        this.pose.popPose();
    }

    /** 땅에서 둥글게 부푸는 두 겹의 빛과, 바깥으로 통통 튀어 나가는 작은 해들 */
    private void dome(DawnShow.Dome dome) {
        double u = since(dome.from()) / dome.life();
        if (u <= 0.0D || u >= 1.0D) return;
        double size = dome.size() * 16.0D;
        at(dome.at());
        for (int i = 0; i < 2; i++) {
            double r = size * (i == 0 ? 0.95D : 0.55D) * (1.0D - Math.pow(1.0D - clamp(u * 2.4D), 3.0D)), alpha = (i == 0 ? 0.5D : 0.8D) * (1.0D - ease((u - (i == 0 ? 0.22D : 0.12D)) / 0.5D));
            this.pose.pushPose();
            size(r, r * (0.86D + 0.1D * Math.sin(u * 9.0D)), r);
            glass(DawnShapes.DOME, alpha);
            this.pose.popPose();
        }
        for (int i = 0; i < dome.count(); i++) {
            double a = (i + 0.5D * (i % 2)) / dome.count() * TAU, far = size * (i % 2 == 0 ? 0.74D : 1.02D), v = clamp(u * 1.25D), run = 1.0D - (1.0D - v) * (1.0D - v);
            double hop = Math.abs(Math.sin(v * Math.PI * 1.9D)) * (1.0D - v * 0.75D), r = size * 0.05D * (i % 3 == 0 ? 1.5D : 1.0D);
            this.pose.pushPose();
            this.pose.translate(Math.sin(a) * far * run, r + size * 0.5D * hop, Math.cos(a) * far * run);
            x(v * 5.0D);
            y(i);
            size(r * (1.0D - ease((u - 0.7D) / 0.3D)));
            glow(DawnShapes.SMALL);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    private void surge(DawnShow.Surge surge) {
        double k = since(surge.from()) / surge.life();
        if (k <= 0.0D || k >= 1.0D) return;
        double far = surge.size() * 16.0D * (1.0D - Math.pow(1.0D - k, 2.4D));
        at(surge.at());
        for (int i = 0; i < 60; i++) {
            double a = i / 60.0D * TAU, j = (i * 37 % 11) / 11.0D;
            this.pose.pushPose();
            this.pose.translate(Math.cos(a) * far * (0.9D + 0.16D * j), 2.0D + 9.0D * j * bump(k), Math.sin(a) * far * (0.9D + 0.16D * j));
            x(a + k * 5.0D);
            y(a * 3.0D);
            size((4.0D + 5.0D * j) * Math.pow(bump(k * 0.92D + 0.08D), 0.7D));
            glow(DawnShapes.TINY);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    // ── 해 ──

    /** 햇살이 둘레를 도는 해. 자리와 방향은 미리 맞춰 둡니다. radius는 칸 */
    private void sun(CraneShape ball, double radius, int rays, double t, double ray) {
        y(t * 1.3D);
        x(t * 0.9D);
        this.pose.pushPose();
        size(radius);
        glow(ball);
        this.pose.popPose();
        if (ray < 0.02D) return;
        for (int i = 0; i < rays; i++) {
            double y = 1.0D - 2.0D * (i + 0.5D) / rays, a = i * 2.4D, r = Math.sqrt(1.0D - y * y);
            Vec3 out = new Vec3(Math.cos(a) * r, y, Math.sin(a) * r);
            this.pose.pushPose();
            this.pose.translate(out.x * radius * 1.16D, out.y * radius * 1.16D, out.z * radius * 1.16D);
            face(out);
            x(Math.PI / 2.0D);
            size(radius * 0.3D, radius * ray * (0.3D + 0.1D * (i % 2) + 0.05D * Math.sin(t * 9.0D + i * 2.0D)), radius * 0.3D);
            glow(DawnShapes.RAY);
            this.pose.popPose();
        }
    }

    private void flight(DawnShow.Flight flight) {
        double k = flight.progress(this.partialTick), t = this.now / 20.0D;
        if (k < 0.0D || k > 1.0D) return;
        Vec3 here = flight.at(k, this.partialTick);
        at(here);
        switch (flight.kind) {
            case ORB -> sun(DawnShapes.SMALL, 4.0D, 8, t * 6.0D, 1.0D);
            case BIG -> sun(DawnShapes.SMALL, 9.8D, 14, t * 4.0D, 0.9D);
            default -> {
                face(flight.at(Math.min(1.0D, k + 0.02D), this.partialTick).subtract(flight.at(Math.max(0.0D, k - 0.02D), this.partialTick)));
                y(-Math.PI / 2.0D);
                z(t * 13.0D + flight.bend.x * 3.0D);
                size(flight.kind == DawnShow.Kind.SHARD ? 17.0D : 22.0D);
                glow(DawnShapes.MOON);
            }
        }
        this.pose.popPose();
    }

    /** 떠오르는 반쪽 해와 부챗살 햇살. k는 솟은 정도, ray는 햇살이 뻗은 정도, hit은 받아 낸 충격 */
    private void half(double x, double z, double radius, double k, double ray, double t, double alpha, double hit) {
        if (k < 0.01D || alpha < 0.01D) return;
        stage(x, 0.0D, z);
        size(radius / 24.0D);
        this.pose.pushPose();
        size(0.5D + 0.5D * k, k, 1.0D + 1.5D * hit);
        glass(DawnShapes.HALF, alpha);
        this.pose.popPose();
        for (int i = -5; i <= 5; i++) {
            double w = i * FAN, u = clamp(ray * 1.6D - Math.abs(i) * 0.1D), far = 27.0D + 2.0D * hit + 0.8D * Math.sin(t * 5.0D + i);
            if (u < 0.02D) continue;
            this.pose.pushPose();
            this.pose.translate(Math.sin(w) * far, Math.cos(w) * far * k, 0.0D);
            z(-w);
            size(8.5D, (i % 2 != 0 ? 8.0D : 13.0D) * u * (1.0D + 0.08D * Math.sin(t * 7.0D + i * 2.0D)), 7.0D);
            glass(DawnShapes.RAY, alpha);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    // ── 해시계 ──

    private void dial(double t) {
        if (t < DawnShow.PLANT) return;
        double gone = ease((t - 2.1D) / 0.35D);
        for (int i = 0; i < DawnShow.STONES; i++) {
            double a = DawnShow.stone(i), k = (t - DawnShow.PLANT - 0.02D - i * 0.022D) / 0.18D, lit = t - DawnShow.needleTime(a);
            double up = (k <= 0.0D ? 0.0D : k < 1.0D ? 1.12D * ease(k) : 1.12D - 0.12D * ease((k - 1.0D) * 2.0D)) * (1.0D - gone), on = lit < 0.0D ? 0.0D : ease(lit / 0.08D) * (1.0D - ease((lit - 0.35D) / 0.5D));
            if (up < 0.01D) continue;
            stage(Math.sin(a) * DawnShow.DIAL_REACH, -18.0D * (1.0D - up), -Math.cos(a) * DawnShow.DIAL_REACH);
            y(-a);
            solid(DawnShapes.STONE);
            if (on > 0.02D) {
                this.pose.translate(0.0D, 17.0D + 7.0D * on, 0.0D);
                y(on * 4.0D);
                size(5.7D * on);
                glow(DawnShapes.SMALL);
            }
            this.pose.popPose();
        }
        double grow = ease((t - DawnShow.SWEEP_FROM + 0.12D) / 0.12D) * (1.0D - ease((t - DawnShow.SWEEP_TO - 0.02D) / 0.14D));
        if (grow < 0.02D) return;
        // 앞선 바늘과, 뒤따르며 옅어지는 잔상
        for (int i = 0; i < 7; i++) {
            double before = t - i * 0.018D;
            if (i > 0 && (before < DawnShow.SWEEP_FROM || t > DawnShow.SWEEP_TO + 0.1D)) continue;
            stage(0.0D, 17.0D, 0.0D);
            y(-DawnShow.needle(before));
            size(120.0D, 90.0D, 70.0D * grow);
            if (i == 0) glow(DawnShapes.HAND);
            else glass(DawnShapes.HAND, 0.42D - i * 0.055D);
            this.pose.popPose();
        }
    }

    // ── 아침 장막 ──

    private void veil(double t) {
        if (t < 0.0D) return;
        double last = this.show.caughtAt.isEmpty() ? 9.0D : since(this.show.caughtAt.get(this.show.caughtAt.size() - 1)), gone = ease((t - 1.52D) / 0.22D), up = ease((t - 0.2D) / 0.2D);
        half(0.0D, -22.0D - 8.0D * gone, 40.0D * (1.0D + 0.12D * gone), up * (1.0D + 0.08D * bump((t - 0.36D) / 0.2D)), clamp((t - 0.32D) / 0.3D), t, 0.62D * (1.0D - gone), Math.exp(-last * 9.0D));
        // 받아 낸 빛은 되돌려 보낼 때까지 장막에 맺혀 있습니다
        if (t > 1.5D) return;
        for (int i = 0; i < this.show.caught.size(); i++) {
            double e = since(this.show.caughtAt.get(i));
            at(this.show.caught.get(i).add(Math.sin(t * 5.0D + i) * 0.08D, Math.cos(t * 4.0D + i) * 0.08D, 0.0D));
            x(t * 3.0D);
            y(t * 4.0D);
            size(5.0D * ease(e / 0.12D) * (1.0D + 0.15D * Math.sin(t * 12.0D + i)));
            glow(DawnShapes.TINY);
            this.pose.popPose();
        }
    }

    // ── 해돋이 도약 ──

    private void leap(double t) {
        if (t < 0.0D) return;
        double gone = ease((t - 1.12D) / 0.5D);
        half(0.0D, 26.0D, 50.0D, ease((t - 0.24D) / 0.42D) * (1.0D - gone), clamp((t - 0.45D) / 0.3D) * (1.0D - gone), t, 0.62D * (1.0D - 0.4D * gone), 0.0D);
    }

    // ── 하루해 ──

    private void day(double t) {
        if (t < 0.3D || t >= DawnShow.BOOM) return;
        double noon = ease((t - 1.15D) / 0.4D) * (1.0D - ease((t - 2.4D) / 0.3D));
        at(this.show.sun(t));
        sun(DawnShapes.BIG, 25.0D * (0.55D + 0.45D * ease((t - 0.35D) / 0.8D) + 0.1D * bump((t - 1.5D) / 0.6D)), 26, t * 0.5D, 0.9D + 0.5D * noon);
        this.pose.popPose();
    }

    /** 빨라진 터렛 둘레로 겹화살표가 떠오릅니다. */
    private void noon(DawnShow.Noon noon) {
        Entity turret = this.hero.level.getEntity(noon.turret());
        if (turret == null || !turret.isAlive()) return;
        double t = since(noon.from()), left = -since(noon.end()), on = ease(t / 0.3D) * ease(left / 0.4D);
        for (int i = 0; i < 4; i++) {
            double k = (t * 1.1D + i / 4.0D) % 1.0D, a = i * TAU / 4.0D + 0.5D;
            at(turret.getPosition(this.partialTick).add(Math.cos(a) * 0.75D, 0.4D + 1.8D * k, Math.sin(a) * 0.75D));
            y(Math.PI / 2.0D - a);
            size(6.5D * on * Math.min(1.0D, 5.0D * Math.min(k, 1.0D - k)));
            glow(DawnShapes.FAST);
            this.pose.popPose();
        }
    }
}
