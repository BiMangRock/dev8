package changmin.changmin_villager_turret.crane.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.crane.CloudCraneEntity;
import changmin.changmin_villager_turret.crane.CraneShow;
import changmin.changmin_villager_turret.queen.client.Piece;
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

/** 구름학의 스킬 효과를 입체로 그립니다. 길이는 16칸 = 1블록이고, 시간은 초입니다. */
final class CraneEffects {

    private static final RenderType SOLID = RenderType.entityCutoutNoCull(new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/swallow/dot.png"));
    private static final double TAU = Math.PI * 2.0D;
    /** 동작이 앞 동작에서 넘어오는 데 걸리는 틱. 효과의 시각은 그만큼 늦춥니다. */
    private static final double LEAD = 3.0D;
    /** 꽂힌 깃털의 자리: 옆, 몸 높이에서의 위치, 깊이, 기울기 */
    private static final double[][] SEATS = {{-2.4D, 0.68D, 1.0D, 0.5D}, {2.6D, 0.58D, 0.0D, -0.6D}, {0.4D, 0.78D, 0.0D, 0.05D}};
    private static final double LAND = 0.98D;
    private static final double CROWN_TIME = 1.5D;

    private final PoseStack pose;
    private final MultiBufferSource buffer;
    private final CloudCraneEntity hero;
    private final CraneShow show;
    private final Vec3 origin;
    private final double now;
    private final float partialTick;
    private final int light;

    CraneEffects(CloudCraneEntity hero, PoseStack pose, MultiBufferSource buffer, Vec3 origin, float partialTick, int light) {
        this.hero = hero;
        this.show = hero.show;
        this.pose = pose;
        this.buffer = buffer;
        this.origin = origin;
        this.now = hero.tickCount + partialTick;
        this.partialTick = partialTick;
        this.light = light;
    }

    void draw(Piece crane) {
        for (CraneShow.Bit bit : this.show.bits) bit(bit);
        for (CraneShow.Beam beam : this.show.beams) beam(beam);
        for (CraneShow.Hoop hoop : this.show.hoops) hoop(hoop);
        for (CraneShow.Surge surge : this.show.surges) surge(surge);
        for (CraneShow.Quill quill : this.show.quills) quill(quill);
        this.show.dizzy.forEach(this::dizzy);
        double guard = since(this.show.guardAt);
        if (guard >= 0.0D && guard < 0.6D) whirl(this.origin, guard, clamp(guard * 8.0D) * clamp((0.6D - guard) * 6.0D), 19.0D, 26.0D, 0.5D);
        evade(since(this.show.evadeAt + LEAD));
        fall(crane, since(this.show.fallAt + LEAD));
        if (this.show.hasVitals()) for (int i = 0; i < CraneShow.CREST_COUNT; i++) crest(i);
        lotus();
        if (this.hero.isDeadOrDying()) lastCrane(crane, (this.hero.deathTime + this.partialTick - CloudCraneEntity.SCATTER_TICK) / 20.0D);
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
    private void z(double angle) { this.pose.mulPose(Vector3f.ZP.rotation((float) angle)); }

    private void size(double size) { this.pose.scale((float) size, (float) size, (float) size); }

    private void solid(CraneShape shape) { shape.draw(this.pose, out(), true); }

    private void glow(CraneShape shape) { shape.draw(this.pose, out(), false); }

    private VertexConsumer out() { return this.buffer.getBuffer(SOLID); }

    private static double bump(double k) { return Math.sin(Math.PI * clamp(k)); }

    private static double mix(double a, double b, double k) { return a + (b - a) * k; }

    // ── 흩어지는 것 ──

    private void bit(CraneShow.Bit bit) {
        double t = since(bit.from());
        if (t < 0.0D || t >= bit.life()) return;
        boolean mist = bit.kind() == CraneShow.Bit.Kind.MIST;
        int seed = System.identityHashCode(bit) & 255;
        at(bit.at(t));
        x(seed + t * (mist ? 0.8D : 6.0D));
        y(seed * 0.7D + t * (mist ? 1.0D : 5.0D));
        size(bit.size() * 16.0D * (mist ? Math.min(1.0D, 0.4D + t * 6.0D) : 1.0D) * clamp((bit.life() - t) * 4.0D));
        switch (bit.kind()) {
            case MIST -> solid(CraneShapes.WISP[0]);
            case JADE -> CraneShapes.CUBE.draw(this.pose, out(), false, 0.62F, 0.95F, 0.87F);
            case GOLD -> CraneShapes.CUBE.draw(this.pose, out(), false, 1.0F, 0.86F, 0.5F);
        }
        this.pose.popPose();
    }

    /** 뒤에서부터 가늘어지며 사라지는 네모난 빛줄기 */
    private void beam(CraneShow.Beam beam) {
        double k = since(beam.from()) / beam.life();
        if (k < 0.0D || k >= 1.0D) return;
        Vec3 a = beam.a().lerp(beam.b(), ease(k * 1.1D - 0.1D)), way = beam.b().subtract(a);
        double length = way.length() * 16.0D, width = beam.width() * 16.0D * (1.0D - k * k);
        if (length < 0.1D) return;
        at(a);
        face(way);
        this.pose.translate(0.0D, 0.0D, length / 2.0D);
        z(Math.PI / 4.0D);
        this.pose.scale((float) width, (float) width, (float) length);
        CraneShapes.CUBE.draw(this.pose, out(), false, (beam.colour() >> 16 & 255) / 255.0F, (beam.colour() >> 8 & 255) / 255.0F, (beam.colour() & 255) / 255.0F);
        this.pose.popPose();
    }

    /** +z가 way를 보게 돌립니다. */
    private void face(Vec3 way) {
        y(Math.atan2(way.x, way.z));
        x(-Math.atan2(way.y, way.horizontalDistance()));
    }

    private void hoop(CraneShow.Hoop hoop) {
        double k = since(hoop.from()) / hoop.life();
        if (k < 0.0D || k >= 1.0D) return;
        double grown = 1.0D - Math.pow(1.0D - k, 3.0D), thin = 1.0D - k * k;
        at(hoop.at());
        face(hoop.way());
        size(hoop.size() * 16.0D * (0.35D + 0.65D * grown));
        // 흐려지는 대신 스물네 토막이 저마다 가늘어집니다
        for (int i = 0; i < 24; i++) {
            this.pose.pushPose();
            z(i * TAU / 24.0D);
            this.pose.translate(0.5D, 0.0D, 0.0D);
            this.pose.scale((float) (0.05D * thin), (float) (0.135D * (0.35D + 0.65D * thin)), (float) (0.05D * thin));
            CraneShapes.CUBE.draw(this.pose, out(), false, i % 3 == 0 ? 1.0F : 0.75F, i % 3 == 0 ? 0.92F : 0.97F, i % 3 == 0 ? 0.66F : 0.92F);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    /** 땅을 훑고 퍼지는 구름 물결 */
    private void surge(CraneShow.Surge surge) {
        double k = since(surge.from()) / surge.life();
        if (k <= 0.0D || k >= 1.0D) return;
        double far = surge.size() * 16.0D * (1.0D - Math.pow(1.0D - k, 2.2D));
        at(surge.at());
        for (int i = 0; i < 54; i++) {
            double a = i / 54.0D * TAU, j = (i * 37 % 11) / 11.0D, s = (3.4D + 4.2D * j) * Math.pow(Math.max(0.0D, bump(k * 0.94D + 0.06D)), 0.6D);
            this.pose.pushPose();
            this.pose.translate(Math.cos(a) * far * (0.9D + 0.14D * j), s * 0.5D + 7.0D * j * bump(k), Math.sin(a) * far * (0.9D + 0.14D * j));
            x(a + k * 4.0D);
            y(a * 3.0D);
            size(Math.max(0.01D, s));
            solid(CraneShapes.WISP[i % 4 == 3 ? 1 : 0]);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    /** 몸 둘레를 감아 오르는 회오리: 구름 세 줄기와 깃털 */
    private void whirl(Vec3 where, double t, double k, double radius, double height, double wisp) {
        if (k <= 0.02D) return;
        at(where);
        for (int i = 0; i < 48; i++) {
            this.pose.pushPose();
            if (i < 39) {
                double u = (i % 13) / 12.0D, a = (i % 3) * TAU / 3.0D + u * 2.6D - t * 6.0D, r = radius * (0.45D + 0.55D * u);
                this.pose.translate(Math.cos(a) * r, 2.0D + height * Math.pow(u, 1.3D), Math.sin(a) * r);
                x(a);
                y(a * 2.0D);
                size(wisp * k * (4.4D - 2.4D * u));
                solid(CraneShapes.WISP[i % 5 == 4 ? 1 : 0]);
            } else {
                double a = i * TAU / 9.0D - t * 7.5D;
                this.pose.translate(Math.cos(a) * radius * 0.8D, 4.0D + height * ((i * 0.37D + t * 0.8D) % 1.0D), Math.sin(a) * radius * 0.8D);
                x(0.5D);
                y(-a);
                z(0.6D);
                size(9.0D * k);
                solid(CraneShapes.SMALL[i % 2]);
            }
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    // ── 적에게 남는 것 ──

    private void quill(CraneShow.Quill quill) {
        Entity foe = this.hero.level.getEntity(quill.foe());
        if (foe == null) return;
        double k = since(quill.from()), end = quill.gone() == 0 ? 0.0D : clamp(since(quill.gone()) / 0.12D);
        if (end >= 1.0D) return;
        double[] seat = SEATS[quill.seat()];
        at(foe.getPosition(this.partialTick).add(0.0D, foe.getBbHeight() * seat[1], 0.0D));
        y(quill.yaw());
        double big = Math.min(1.6D, Math.max(1.0D, foe.getBbWidth()));
        this.pose.translate(seat[0] * big, 0.0D, foe.getBbWidth() * 5.6D + seat[2] + 7.0D * (1.0D - ease(k / 0.07D)));
        z(seat[3]);
        x(1.05D + 0.25D * Math.exp(-k * 7.0D) * Math.sin(k * 60.0D));
        size(big * (1.0D + 0.5D * end));
        this.pose.translate(0.0D, -1.5D, 0.0D);
        solid(CraneShapes.QUILL);
        this.pose.popPose();
    }

    private void dizzy(int id, int from) {
        Entity foe = this.hero.level.getEntity(id);
        if (foe == null || !foe.isAlive()) return;
        double t = since(from);
        at(foe.getPosition(this.partialTick).add(0.0D, foe.getBbHeight() + 0.3D, 0.0D));
        for (int i = 0; i < 3; i++) {
            double a = t * 5.0D + i * TAU / 3.0D, far = 5.0D + foe.getBbWidth() * 4.0D;
            this.pose.pushPose();
            this.pose.translate(Math.cos(a) * far, Math.sin(a * 2.0D) * 0.8D, Math.sin(a) * far);
            y(-a * 1.5D);
            size(1.3D * clamp(t * 8.0D));
            glow(CraneShapes.STAR);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    // ── 구름 오르기 ──

    private void evade(double t) {
        if (t < 0.0D || t > 2.0D) return;
        for (int i = 0; i < CraneShow.CLOUD_STEPS.length; i++) {
            double[] step = CraneShow.CLOUD_STEPS[i];
            double d = t - step[0], k = ease((d + 0.1D) / 0.12D), gone = ease((t - step[4]) / 0.16D);
            if (k <= 0.01D || gone >= 0.99D) continue;
            double press = Math.exp(-Math.max(0.0D, d) * 9.0D) * Math.sin(Math.max(0.0D, d) * 22.0D) * 1.6D, s = k * (1.0D - gone);
            at(this.show.cloudStep(i));
            this.pose.translate(0.0D, (i == 2 ? -4.1D : -2.4D) - Math.max(0.0D, press) - 5.0D * gone, 0.0D);
            this.pose.scale((float) (s * (1.0D + press * 0.06D)), (float) (s * (1.0D - press * 0.08D)), (float) (s * (1.0D + press * 0.06D)));
            solid(i == 2 ? CraneShapes.CLOUD_BIG : CraneShapes.CLOUD_SMALL);
            this.pose.popPose();
        }
    }

    // ── 학 내림 ──

    private void fall(Piece crane, double t) {
        if (t < 0.0D || t > LAND + CROWN_TIME) return;
        double u = clamp((t - 0.3D) / (LAND - 0.3D)), on = ease((t - 0.3D) / 0.2D) * (1.0D - ease((t - LAND + 0.02D) / 0.16D));
        if (on > 0.02D) {
            double w = clamp((t - 0.74D) / (LAND - 0.74D));
            at(this.origin);
            this.pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - this.hero.yBodyRot));
            this.pose.translate(0.0D, mix(mix(26.0D, 62.0D, ease(u * 1.7D)), 14.0D, Math.pow(w, 1.6D)), mix(14.0D, 2.0D, w));
            x(-mix(-0.35D, 1.15D, ease((t - 0.6D) / 0.24D)));
            crane(crane, 1.75D * on, w > 0.0D);
            this.pose.popPose();
        }
        whirl(this.show.fallTo, t * 0.7D, ease((t - 0.3D) / 0.3D) * clamp((LAND + 0.06D - t) * 9.0D), 36.0D, 20.0D, 1.0D);
        crown(t - LAND);
    }

    private void crane(Piece crane, double size, boolean diving) {
        size(16.0D * size);
        crane.play(diving ? "dive" : "glide", !diving);
        crane.pose(this.now);
        crane.draw(this.pose, this.buffer, this.light, bone -> true, null);
        crane.drawGlow(this.pose, this.buffer, bone -> true);
    }

    /** 땅에서 솟아 바깥으로 젖혀지는 깃털 왕관 */
    private void crown(double k) {
        if (k <= 0.0D || k >= CROWN_TIME) return;
        at(this.show.fallTo);
        for (int i = 0; i < 21; i++) {
            boolean outer = i < 14;
            double a = (outer ? i : i + 0.5D) / (outer ? 14.0D : 7.0D) * TAU, d = k - (i * 7 % 5) * 0.012D - (outer ? 0.04D : 0.0D), up = clamp(d / 0.13D);
            double over = 1.0D + 0.22D * bump((d - 0.08D) / 0.22D), gone = ease((k - CROWN_TIME + 0.4D - (i % 4) * 0.03D) / 0.3D), far = outer ? 31.0D : 17.0D;
            this.pose.pushPose();
            this.pose.translate(Math.sin(a) * far, -9.0D * gone, Math.cos(a) * far);
            y(a + Math.PI);
            size(Math.max(0.01D, (outer ? 1.18D + 0.16D * (i % 2) : 0.72D) * up * over * (1.0D - gone)));
            x(-(outer ? 0.75D : 0.42D) * ease(d / 0.22D) - 0.05D * Math.sin(k * 9.0D + i));
            solid(outer ? CraneShapes.PLUME : CraneShapes.PLUME_JADE);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    // ── 네 방향 약점 ──

    /** 허공에 선 금빛 고리와 날개, 가운데에서 도는 옥 */
    private void crest(int index) {
        double t = since(this.show.vitalAt), k = ease((t - index * 0.07D) / 0.25D), hit = this.show.isPierced(index) ? clamp(since(this.show.pierced[index]) / 0.16D) : 0.0D;
        if (k <= 0.01D || hit >= 1.0D) return;
        Vec3 way = this.show.out(index);
        double a = Math.atan2(way.x, way.z);
        at(this.show.crest(index, this.partialTick));
        this.pose.translate(0.0D, 1.1D * Math.sin(t * 3.2D + a), 0.0D);
        y(a + (1.0D - k) * 5.0D);
        size(Math.max(0.01D, 1.2D * k * (1.0D + 0.35D * bump(hit)) * (1.0D - 0.8D * hit * hit * hit)));
        glow(CraneShapes.RING);
        this.pose.pushPose();
        y(t * 3.0D);
        size(1.0D + 0.14D * Math.sin(t * 9.0D + a));
        glow(CraneShapes.GEM);
        this.pose.popPose();
        for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 4; i++) {
            this.pose.pushPose();
            this.pose.translate(s * 6.5D, 3.0D - i * 3.0D, -1.6D - i * 0.5D);
            x(-0.12D);
            z(-s * (0.62D + i * 0.33D + 0.13D * Math.sin(t * 4.0D - i * 0.5D) + 0.5D * hit));
            size(0.74D - i * 0.1D);
            solid(i == 3 ? CraneShapes.PLUME_JADE : CraneShapes.PLUME);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    /** 땅에서 솟은 꽃잎이 두 겹으로 벌어집니다. */
    private void lotus() {
        double k = since(this.show.bloomAt), gone = clamp((since(this.show.bloomEnd) + 0.5D) / 0.5D);
        if (k <= 0.0D || gone >= 1.0D) return;
        at(this.show.bloom);
        y(0.16D * k);
        size(1.5D);
        for (int i = 0; i < 27; i++) {
            int kind = i / 9;
            double a = (i % 9 + (kind == 1 ? 0.5D : 0.0D)) / 9.0D * TAU, d = k - kind * 0.07D - (i % 3) * 0.02D, up = ease(d / 0.22D);
            double open = 1.0D - Math.pow(1.0D - clamp((d - 0.1D) / 0.5D), 3.0D), far = kind == 0 ? 42.0D : kind == 1 ? 34.0D : 7.0D;
            this.pose.pushPose();
            this.pose.translate(Math.sin(a) * far, -3.0D * gone, Math.cos(a) * far);
            y(a);
            size(Math.max(0.01D, (kind == 0 ? 1.0D : kind == 1 ? 0.74D : 0.9D) * up * (1.0D - ease(gone))));
            x(kind == 2 ? 0.3D : (-0.55D + (kind == 0 ? 1.38D : 0.98D) * open + 0.035D * Math.sin(k * 2.4D + i)) * (1.0D - gone) - 0.5D * gone);
            solid(kind == 2 ? CraneShapes.STAMEN : CraneShapes.PETAL);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    /** 쓰러진 자리에서 학 한 마리가 날아오릅니다. */
    private void lastCrane(Piece crane, double t) {
        double k = t / 1.6D;
        if (k <= 0.0D || k >= 1.0D) return;
        at(this.origin);
        this.pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - this.hero.yBodyRot));
        this.pose.translate(0.0D, 10.0D + 90.0D * k * k, -70.0D * k * k);
        x(0.5D * ease(k * 2.0D));
        crane(crane, 1.2D * ease(k / 0.2D) * (1.0D - ease((k - 0.8D) / 0.2D)), false);
        this.pose.popPose();
    }
}
