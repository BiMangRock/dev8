package changmin.changmin_villager_turret.seolya.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.crane.client.CraneShape;
import changmin.changmin_villager_turret.queen.client.BoneMesh;
import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.seolya.SeolyaConfig;
import changmin.changmin_villager_turret.seolya.SeolyaEntity;
import changmin.changmin_villager_turret.seolya.SeolyaShow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix3f;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.resource.GeckoLibCache;

import java.util.Map;
import java.util.WeakHashMap;

import static changmin.changmin_villager_turret.swallow.client.SwallowInk.clamp;
import static changmin.changmin_villager_turret.swallow.client.SwallowInk.ease;
import static changmin.changmin_villager_turret.swallow.client.SwallowInk.out;

/** 설야의 스킬 효과를 입체로 그립니다. 길이는 16칸 = 1블록이고, 시간은 초입니다. 셈은 도안 페이지와 같습니다. */
final class SeolyaEffects {

    private static final RenderType SOLID = RenderType.entityCutoutNoCull(new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/swallow/dot.png"));
    private static final RenderType PARTS = RenderType.entityCutoutNoCull(new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/seolya_parts.png"));
    private static final ResourceLocation PARTS_MODEL = new ResourceLocation(changmin_villager_turret.MODID, "geo/seolya_parts.geo.json");
    private static final double TAU = Math.PI * 2.0D;
    /** 도안에서 첫눈이 쌓이는 반지름(칸) */
    private static final double POND = 46.0D;
    private static final int POND_CELLS = 38;
    private static final double POND_CELL = 2.6D;
    private static final double[] CRACK = cracks();
    /** 손과 동백은 저마다 자세가 달라 모델을 하나씩 둡니다. */
    private static final Map<Object, Piece> PIECES = new WeakHashMap<>();

    private final PoseStack pose;
    private final MultiBufferSource buffer;
    private final SeolyaEntity hero;
    private final SeolyaShow show;
    private final Vec3 origin;
    private final double now;
    private final float partialTick;
    private final int light;

    SeolyaEffects(SeolyaEntity hero, PoseStack pose, MultiBufferSource buffer, Vec3 origin, float partialTick, int light) {
        this.hero = hero;
        this.show = hero.show;
        this.pose = pose;
        this.buffer = buffer;
        this.origin = origin;
        this.now = hero.tickCount + partialTick;
        this.partialTick = partialTick;
        this.light = light;
    }

    void draw() {
        // 도안 조각을 먼저 한꺼번에, 칸으로 쌓은 것을 그다음에 그려 그림을 덜 바꿉니다
        for (SeolyaShow.Step step : this.show.steps) for (SeolyaShow.Spike spike : step.spikes()) trail(spike, step.from());
        for (SeolyaShow.Frost frost : this.show.frosts) frost(frost);
        for (SeolyaShow.Hand hand : this.show.hands) wrist(hand);
        for (SeolyaShow.Flight flight : this.show.flights) icicle(flight);
        for (SeolyaShow.Fan fan : this.show.fans) fan(fan);
        for (SeolyaShow.Ice ice : this.show.iced.values()) crust(ice);
        if (this.show.winter != null) this.show.cold.forEach(this::shell);
        for (SeolyaShow.Mend mend : this.show.mends) petals(mend);
        double bud = since(this.show.budAt);
        wrapped(bud);
        dying();
        for (SeolyaShow.Bit bit : this.show.bits) if (bit.shape != SeolyaShow.Shape.CUBE) bit(bit);

        for (SeolyaShow.Bit bit : this.show.bits) if (bit.shape == SeolyaShow.Shape.CUBE) bit(bit);
        for (SeolyaShow.Hoop hoop : this.show.hoops) hoop(hoop);
        for (SeolyaShow.Surge surge : this.show.surges) surge(surge);
        for (SeolyaShow.Step step : this.show.steps) rime(step);
        if (this.show.snow != null) snow(this.show.snow);
        if (this.show.winter != null) winter(this.show.winter);
        this.show.fallen.forEach(this::dizzy);
        healing(bud);

        for (SeolyaShow.Hand hand : this.show.hands) hand(hand);
        if (bud > 0.0D && bud < 3.98D) flower(this.show, this.show.budSpot, bud, 1.0D);
        for (SeolyaShow.Mend mend : this.show.mends) mend(mend);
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

    private void size(double size) { size(size, size, size); }

    private void size(double x, double y, double z) {
        this.pose.scale((float) Math.max(0.001D, x), (float) Math.max(0.001D, y), (float) Math.max(0.001D, z));
    }

    private VertexConsumer solid() { return this.buffer.getBuffer(SOLID); }

    /** 둘레의 밝기를 받는 덩어리 */
    private void shape(CraneShape shape, int light) { shape.draw(this.pose, solid(), true, 1.0F, 1.0F, 1.0F, light); }

    /** 도안의 얼음 조각 하나 */
    private void part(String name, int light) {
        GeoBone bone = GeckoLibCache.getInstance().getGeoModels().get(PARTS_MODEL).getBone(name).orElse(null);
        if (bone == null) return;
        this.pose.pushPose();
        this.pose.scale(16.0F * Piece.MODEL_SCALE, 16.0F * Piece.MODEL_SCALE, 16.0F * Piece.MODEL_SCALE);
        BoneMesh.draw(bone, this.pose, this.buffer.getBuffer(PARTS), light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        this.pose.popPose();
    }

    private int lightAt(Vec3 at) { return LevelRenderer.getLightColor(this.hero.level, new BlockPos(at.x, at.y + 0.6D, at.z)); }

    private Entity entity(int id) { return this.hero.level.getEntity(id); }

    private static double bump(double a, double b, double t) { return Math.sin(Math.PI * clamp((t - a) / (b - a))); }
    private static double mix(double a, double b, double k) { return a + (b - a) * k; }

    private static double noise(int... values) {
        long h = 7L;
        for (int v : values) h = Math.floorMod((h * 31L + v * 97L + 13L) * 16807L, 2147483647L);
        // 이웃한 칸끼리 줄무늬가 지지 않게 한 번 더 섞습니다
        h = (h ^ h >>> 13) * 1274126177L & 2147483647L;
        return (h ^ h >>> 16) / 2147483647.0D * 2.0D - 1.0D;
    }

    private static double hash(double i, int seed) {
        double v = Math.sin(i * 127.1D + seed * 311.7D + 7.3D) * 43758.5453D;
        return v - Math.floor(v);
    }

    /** +z가 way를 보게 돌립니다. */
    private void face(Vec3 way) {
        y(Math.atan2(way.x, way.z));
        x(-Math.atan2(way.y, way.horizontalDistance()));
    }

    private void billboard() { this.pose.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation()); }

    // ── 땅에 솟는 얼음 ──

    private void spike(SeolyaShow.Spike spike, double k, int light) {
        if (k < 0.03D) return;
        at(spike.at().add(0.0D, (-0.4D - 1.5D * (1.0D - k)) / 16.0D, 0.0D));
        x(spike.tilt());
        y(spike.turn());
        size(spike.size() * (0.5D + 0.5D * k), spike.size() * k, spike.size() * (0.5D + 0.5D * k));
        part("spike" + spike.kind(), light);
        this.pose.popPose();
    }

    private void trail(SeolyaShow.Spike spike, int from) {
        double age = since(from + spike.after());
        if (age < 0.0D) return;
        spike(spike, spike.tall() * (age < 2.1D ? out(age / 0.16D) * (1.0D + 0.18D * bump(0.08D, 0.3D, age)) : 1.0D - ease((age - 2.1D) / 1.9D)), this.light);
    }

    private void rime(SeolyaShow.Step step) {
        double age = since(step.from()), k = out(age / 0.2D) * (1.0D - ease((age - 2.6D) / 1.9D));
        if (k < 0.02D) return;
        at(step.at().add(0.0D, (0.1D + 0.3D * k) / 16.0D, 0.0D));
        y(step.turn());
        size(1.15D * k, 0.7D, 1.15D * k);
        shape(SeolyaShapes.FROST[step.frost()], this.light);
        this.pose.popPose();
    }

    private void frost(SeolyaShow.Frost frost) {
        for (SeolyaShow.Spike spike : frost.spikes()) {
            double d = since(frost.from() + spike.after());
            if (d > 0.0D) spike(spike, spike.tall() * out(d / 0.12D) * (1.0D - ease((d - 0.35D) / 0.5D)), this.light);
        }
    }

    // ── 고드름 ──

    private void icicle(SeolyaShow.Flight flight) {
        if (since(flight.start()) < 0.0D) return;
        Vec3 here = this.show.at(flight, this.partialTick), way = flight.from().subtract(here);
        at(here);
        if (way.lengthSqr() > 1.0E-4D) face(way);
        else y(Math.toRadians(180.0D - this.hero.yBodyRot));
        z(this.now);
        size(1.15D);
        part("icicle", LightTexture.FULL_BRIGHT);
        this.pose.popPose();
    }

    private void fan(SeolyaShow.Fan fan) {
        double d = since(fan.from()) / 0.14D;
        if (d < 0.0D || d >= 1.5D) return;
        Vec3 side = new Vec3(fan.way().z, 0.0D, -fan.way().x);
        for (int i = 0; i < 9; i++) {
            double u = (i - 4) / 4.0D;
            Vec3 go = fan.way().scale((44.0D - 10.0D * Math.abs(u)) / 16.0D).add(side.scale(38.0D * u / 16.0D)).add(0.0D, 5.0D * noise(i, 3) / 16.0D, 0.0D);
            at(fan.at().add(go.scale(d)));
            face(go.scale(-1.0D));
            z(i + this.now * 0.8D);
            size(1.1D * clamp(3.0D - 2.0D * d));
            part("chip", LightTexture.FULL_BRIGHT);
            this.pose.popPose();
        }
    }

    // ── 언 적 ──

    /** 언 적을 휘감고 오르는 얼음 */
    private void crust(SeolyaShow.Ice ice) {
        double k = out(since(ice.from()) / 0.3D);
        if (k < 0.03D) return;
        at(ice.at());
        y(Math.toRadians(180.0D - ice.yaw()));
        size((0.62D + 0.38D * k) * ice.size(), k * ice.size(), (0.62D + 0.38D * k) * ice.size());
        part("crust", lightAt(ice.at()));
        this.pose.popPose();
    }

    /** 추위가 찰수록 발밑에 얼음이 낍니다. */
    private void shell(int id, int from) {
        Entity foe = entity(id);
        if (foe == null) return;
        double c = clamp(since(from) / SeolyaConfig.WINTER_FREEZE_AFTER.get()), k = 0.3D * c * c, s = 0.5D * SeolyaShow.size(foe);
        if (k < 0.03D) return;
        at(foe.getPosition(this.partialTick));
        y(id);
        size(s, s * k, s);
        part("shell", this.light);
        this.pose.popPose();
    }

    // ── 검은 얼음 손 ──

    private void wrist(SeolyaShow.Hand hand) {
        for (SeolyaShow.Spike spike : hand.spikes) {
            double d = since(hand.from) - spike.after() / 20.0D;
            if (d > 0.0D) spike(spike, spike.tall() * out(d / 0.2D) * (1.0D - ease((since(hand.from) - 3.2D) / 0.25D)), this.light);
        }
    }

    private void hand(SeolyaShow.Hand hand) {
        double t = since(hand.from);
        if (t <= 0.0D || t >= 3.48D) return;
        Piece piece = piece(hand, "seolya_hand", "grab");
        piece.pose(3.0D + t * 20.0D);
        Vec3 where = hand.at;
        this.pose.pushPose();
        this.pose.translate(where.x - this.origin.x, where.y - this.origin.y + 0.15D * hand.size, where.z - this.origin.z);
        y(Math.toRadians(180.0D - hand.yaw));
        float size = (float) hand.size;
        this.pose.scale(size, size, size);
        if (hand.side < 0) {
            this.pose.last().pose().multiply(Matrix4f.createScaleMatrix(-1.0F, 1.0F, 1.0F));
            this.pose.last().normal().mul(Matrix3f.createScaleMatrix(-1.0F, 1.0F, 1.0F));
        }
        piece.draw(this.pose, this.buffer, lightAt(where), bone -> true, null);
        piece.drawGlow(this.pose, this.buffer, bone -> true);
        this.pose.popPose();
    }

    private static Piece piece(Object key, String name, String animation) {
        return PIECES.computeIfAbsent(key, made -> {
            Piece piece = new Piece(name, animation, false);
            piece.pose(0.0D);
            return piece;
        });
    }

    // ── 첫눈 ──

    /** 칸마다 가장 가까운 금 두 개까지의 거리 차이. 작으면 금이 간 자리입니다. */
    private static double[] cracks() {
        double[] all = new double[POND_CELLS * POND_CELLS];
        for (int n = 0; n < all.length; n++) {
            double x = (n / POND_CELLS - POND_CELLS / 2.0D + 0.5D) * POND_CELL, z = (n % POND_CELLS - POND_CELLS / 2.0D + 0.5D) * POND_CELL, first = 1.0E3D, second = 1.0E3D;
            for (int i = 0; i < 13; i++) {
                double a = i * 2.39996D, q = POND * 0.92D * Math.sqrt((i + 0.3D) / 13.0D), d = Math.hypot(x - Math.cos(a) * q, z - Math.sin(a) * q);
                if (d < first) {
                    second = first;
                    first = d;
                } else if (d < second) second = d;
            }
            all[n] = second - first;
        }
        return all;
    }

    private void snow(SeolyaShow.Zone zone) {
        double t = since(zone.from), gone = ease(since(zone.end) / 0.8D), k = clamp((t - 0.7D) / 1.1D);
        if (t < 0.0D || gone > 0.99D) return;
        int light = lightAt(zone.at);
        cloud(zone, t, k, gone, light);
        double scale = zone.radius * 16.0D / POND;
        falling(zone.at, t, (POND - 3.0D) * scale, zone.sky - 4.0D, ease((t - 1.4D) / 0.6D) * (1.0D - gone), 230, true);
        double depth = ease((t - 1.7D) / 1.9D);
        pond(zone, scale, depth, clamp((t - 3.7D) / 0.9D), gone, light);
        if (depth < 0.3D || gone > 0.5D) return;
        for (LivingEntity foe : Foes.around(this.hero.level, zone.at, zone.radius, 3.0D, true)) cap(foe, ease((t - 2.2D) / 1.8D) * (1.0D - gone));
    }

    private void cap(LivingEntity foe, double k) {
        if (k < 0.05D || this.show.fallen.containsKey(foe.getId()) || foe.isInvisible()) return;
        double s = SeolyaShow.size(foe) * mix(0.55D, 0.94D, k);
        at(foe.getPosition(this.partialTick).add(0.0D, foe.getBbHeight() - 0.02D, 0.0D));
        y(-Math.toRadians(Mth.rotLerp(this.partialTick, foe.yHeadRotO, foe.yHeadRot)));
        size(s, s * k, s);
        shape(SeolyaShapes.CAP, lightAt(foe.position()));
        this.pose.popPose();
    }

    /** 작은 구름 조각이 돌며 모여들어 한 덩어리가 되고, 끝나면 풀어집니다. */
    private void cloud(SeolyaShow.Zone zone, double t, double k, double gone, int light) {
        if (k < 0.01D) return;
        double b = ease((k - 0.3D) / 0.7D) * (1.0D - ease(gone * 1.3D)), scale = zone.radius * 16.0D / POND;
        at(zone.at.add(0.0D, (zone.sky + 1.6D * Math.sin(t * 1.1D)) / 16.0D, 0.0D));
        size(scale);
        if (b > 0.01D) {
            this.pose.pushPose();
            y(0.12D * Math.sin(t * 0.35D) + (1.0D - b) * 1.4D);
            size(b, b * (1.0D + 0.03D * Math.sin(t * 1.7D)), b);
            shape(SeolyaShapes.CLOUD, light);
            this.pose.popPose();
        }
        for (int i = 0; i < 9; i++) {
            double a = i / 9.0D * TAU + t * 0.22D + (1.0D - k) * 3.4D, r = mix(86.0D, 40.0D + 5.0D * noise(i, 1), ease(k)) + 40.0D * gone;
            this.pose.pushPose();
            this.pose.translate(Math.cos(a) * r, -3.0D + 5.0D * noise(i, 2) + 1.4D * Math.sin(t + i), Math.sin(a) * r * 0.78D);
            y(-a);
            size((0.75D + 0.3D * noise(i, 3)) * clamp(k * 3.0D) * (1.0D - gone));
            shape(SeolyaShapes.WISP, light);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    /** 하늘에서 at 둘레로 내리는 눈. 작은 알갱이와 여섯 갈래 눈송이입니다. swirl이면 나선을 그립니다. */
    private void falling(Vec3 at, double t, double radius, double high, double k, int count, boolean swirl) {
        if (k < 0.01D) return;
        at(at);
        int stars = (int) (count * 0.36D);
        for (int n = 0; n < (count + stars) * k; n++) {
            boolean star = n % 4 == 3;
            double i = n * 1.37D, a = hash(i, 1) * TAU + (swirl ? 0.2D * t : 0.0D), q = Math.sqrt(hash(i, 2)) * radius;
            double u = (hash(i, 3) + t * (star ? 0.13D + 0.05D * noise(n, 3) : 0.2D + 0.09D * noise(n, 1))) % 1.0D, grown = clamp(u * 9.0D) * clamp((1.0D - u) * 12.0D);
            this.pose.pushPose();
            this.pose.translate(Math.cos(a) * q + 2.4D * Math.sin(t * 1.4D + n), high * (1.0D - u), Math.sin(a) * q + 2.4D * Math.cos(t * 1.1D + n * 2.0D));
            x(star ? 0.5D * Math.sin(t * 1.1D + n) : t + n);
            y(star ? t * 0.6D + n : t * 0.7D + n);
            if (star) z(t * 0.9D + n * 2.0D);
            size(grown * (star ? 2.4D + 1.5D * Math.abs(noise(n, 4)) : 0.75D + 0.4D * Math.abs(noise(n, 2))));
            (star ? SeolyaShapes.STAR : SeolyaShapes.CUBE).draw(this.pose, solid(), false);
            this.pose.popPose();
        }
        this.pose.popPose();
    }

    /** 촘촘한 칸으로 소복이 쌓였다가 가운데부터 빙판으로 굳습니다. */
    private void pond(SeolyaShow.Zone zone, double scale, double depth, double freeze, double gone, int light) {
        if (depth < 0.01D) return;
        int side = POND_CELLS;
        double[] tall = new double[side * side];
        float[] paint = new float[side * side * 3];
        for (int n = 0; n < tall.length; n++) {
            int i = n / side, j = n % side;
            double x = (i - side / 2.0D + 0.5D) * POND_CELL, z = (j - side / 2.0D + 0.5D) * POND_CELL, a = Math.atan2(z, x), u = Math.hypot(x, z) / (POND * (0.95D + 0.05D * Math.sin(a * 3.0D + 1.0D) + 0.035D * Math.sin(a * 7.0D))), e = clamp((1.0D - u) * 7.0D);
            double grow = clamp(depth * 1.7D - 0.7D * hash(n, 1) * (1.0D - depth));
            if (e <= 0.0D || grow < 0.05D) continue;
            double edge = freeze * 1.45D - u, k = u < 0.84D ? ease(edge / 0.22D) : 0.0D, front = u < 0.84D ? clamp(1.0D - Math.abs(edge - 0.08D) / 0.09D) : 0.0D, bank = 0.8D + 1.5D * clamp((u - 0.8D) / 0.12D) * e;
            double dune = 2.1D + 1.1D * Math.sin(x * 0.11D + 1.0D) * Math.cos(z * 0.13D) + 0.5D * Math.sin(x * 0.27D - z * 0.21D);
            tall[n] = Math.max(0.05D, mix(dune * grow * e * (0.35D + 0.65D * Math.min(1.0D, depth * 1.2D)) + (u > 0.8D ? bank * freeze * 0.9D : 0.0D), 0.75D + 0.1D * noise(i, j, 5), k) * (1.0D - gone) + 1.4D * front);
            boolean crack = CRACK[n] < 1.5D;
            double v = 0.95D + 0.05D * noise(i, j, 9), haze = 0.5D + 0.5D * Math.sin(x * 0.09D + z * 0.05D) * Math.sin(z * 0.12D - x * 0.04D), deep = 1.0D - u, lit = clamp((x + z) / 90.0D + 0.5D);
            double red = mix(v * 0.97D, crack ? 0.92D : mix(0.34D, 0.62D, haze) - 0.14D * deep + 0.08D * lit, k), green = mix(v * 0.985D, crack ? 1.0D : mix(0.66D, 0.86D, haze) - 0.12D * deep, k);
            paint[n * 3] = clamp(red + 0.3D * front);
            paint[n * 3 + 1] = clamp(green + 0.2D * front);
            paint[n * 3 + 2] = 1.0F;
        }
        field(zone, side, POND_CELL * scale, tall, paint, light);
    }

    // ── 온 세상 겨울 ──

    private void winter(SeolyaShow.Zone zone) {
        double t = since(zone.from), melt = ease(since(zone.end) / 1.0D);
        if (t < 0.0D || melt > 0.99D) return;
        double reach = SeolyaShow.reach(t, zone.radius) * 16.0D;
        int side = Mth.ceil(zone.radius * 2.0D) * 2;
        double[] tall = new double[side * side];
        float[] paint = new float[side * side * 3];
        for (int i = 0; i < side; i++) for (int j = 0; j < side; j++) {
            int n = i * side + j;
            double x = (i - side / 2.0D + 0.5D) * 8.0D, z = (j - side / 2.0D + 0.5D) * 8.0D, c = clamp(clamp((reach - Math.hypot(x, z) + 9.0D * noise(i, j, 2)) / 26.0D) * (1.0D - melt) * 1.25D - 0.25D * (noise(i, j) * 0.5D + 0.5D));
            if (c < 0.04D) continue;
            tall[n] = 0.5D + 2.6D * c * (1.0D + 0.35D * noise(i, j, 3));
            double v = 0.93D + 0.07D * noise(i, j, 9);
            paint[n * 3] = (float) (v * 0.95D);
            paint[n * 3 + 1] = (float) (v * 0.98D);
            paint[n * 3 + 2] = 1.0F;
        }
        field(zone, side, 8.0D, tall, paint, lightAt(zone.at));
        falling(zone.at, t * 1.5D, zone.radius * 16.0D, 100.0D, ease(t / 1.0D) * (1.0D - melt), 420, false);
        this.show.cold.forEach(this::gauge);
    }

    /** 추위 눈금: 얼어붙을 때까지 다섯 칸이 차례로 찹니다. */
    private void gauge(int id, int from) {
        Entity foe = entity(id);
        if (foe == null) return;
        double age = since(from), filled = clamp(age / SeolyaConfig.WINTER_FREEZE_AFTER.get()) * 5.0D, s = clamp(age * 6.0D);
        at(foe.getPosition(this.partialTick).add(0.0D, foe.getBbHeight() + 0.5D, 0.0D));
        billboard();
        size(s);
        panel(0.0D, 0.0D, 19.5D, 4.5D, 0.0D, 0x070B20);
        for (int i = 0; i < 5; i++) {
            double left = -9.0D + i * 3.75D, k = clamp(filled - i);
            // 카메라를 향해 돌리면 왼쪽과 오른쪽이 바뀝니다
            panel(-(left + 1.5D), 0.0D, 3.0D, 3.0D, 0.15D, 0x30508E);
            if (k > 0.02D) panel(-(left + 1.5D * k), 0.0D, 3.0D * k, 3.0D, 0.3D, 0xB6E6FA);
        }
        this.pose.popPose();
    }

    private void panel(double x, double y, double wide, double tall, double front, int colour) {
        this.pose.pushPose();
        this.pose.translate(x, y, -front);
        size(wide, tall, 0.1D);
        SeolyaShapes.CUBE.draw(this.pose, solid(), false, (colour >> 16 & 255) / 255.0F, (colour >> 8 & 255) / 255.0F, (colour & 255) / 255.0F);
        this.pose.popPose();
    }

    // ── 땅에 쌓인 칸들 ──

    /** 칸마다 땅 높이에 맞춰 기둥을 세웁니다. 옆 칸에 가린 면은 그리지 않습니다. tall은 칸의 두께, cell은 칸의 너비(모두 도안의 칸) */
    private void field(SeolyaShow.Zone zone, int side, double cell, double[] tall, float[] paint, int light) {
        double[] top = new double[side * side];
        for (int i = 0; i < side; i++) for (int j = 0; j < side; j++) {
            int n = i * side + j;
            double x = (i - side / 2.0D + 0.5D) * cell / 16.0D, z = (j - side / 2.0D + 0.5D) * cell / 16.0D, ground = tall[n] > 0.0D ? zone.ground(zone.at.x + x, zone.at.z + z) : Double.NaN;
            top[n] = Double.isNaN(ground) ? Double.NaN : (ground - zone.at.y) * 16.0D + tall[n];
        }
        at(zone.at);
        VertexConsumer out = solid();
        Matrix4f place = this.pose.last().pose();
        Vector3f[] normals = {turned(0.0F, 1.0F, 0.0F), turned(-1.0F, 0.0F, 0.0F), turned(1.0F, 0.0F, 0.0F), turned(0.0F, 0.0F, -1.0F), turned(0.0F, 0.0F, 1.0F)};
        for (int i = 0; i < side; i++) for (int j = 0; j < side; j++) {
            int n = i * side + j;
            if (Double.isNaN(top[n])) continue;
            float x0 = (float) ((i - side / 2.0D) * cell), x1 = x0 + (float) cell, z0 = (float) ((j - side / 2.0D) * cell), z1 = z0 + (float) cell, y1 = (float) top[n], low = (float) (top[n] - tall[n]);
            float r = paint[n * 3], g = paint[n * 3 + 1], b = paint[n * 3 + 2];
            quad(out, place, normals[0], light, r, g, b, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0);
            float w = edge(top, side, i - 1, j, low), e = edge(top, side, i + 1, j, low), s = edge(top, side, i, j - 1, low), o = edge(top, side, i, j + 1, low);
            if (w < y1) quad(out, place, normals[1], light, r, g, b, x0, w, z0, x0, w, z1, x0, y1, z1, x0, y1, z0);
            if (e < y1) quad(out, place, normals[2], light, r, g, b, x1, e, z1, x1, e, z0, x1, y1, z0, x1, y1, z1);
            if (s < y1) quad(out, place, normals[3], light, r, g, b, x1, s, z0, x0, s, z0, x0, y1, z0, x1, y1, z0);
            if (o < y1) quad(out, place, normals[4], light, r, g, b, x0, o, z1, x1, o, z1, x1, y1, z1, x0, y1, z1);
        }
        this.pose.popPose();
    }

    private static float edge(double[] top, int side, int i, int j, float low) {
        if (i < 0 || j < 0 || i >= side || j >= side || Double.isNaN(top[i * side + j])) return low;
        return Math.max(low, (float) top[i * side + j]);
    }

    private Vector3f turned(float x, float y, float z) {
        Vector3f way = new Vector3f(x, y, z);
        way.transform(this.pose.last().normal());
        way.normalize();
        return way;
    }

    private static void quad(VertexConsumer out, Matrix4f place, Vector3f normal, int light, float r, float g, float b, float... p) {
        for (int i = 0; i < 12; i += 3) {
            out.vertex(place, p[i], p[i + 1], p[i + 2]).color(r, g, b, 1.0F).uv(0.5F, 0.5F).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(normal.x(), normal.y(), normal.z()).endVertex();
        }
    }

    // ── 동백 겨울잠 ──

    private void flower(Object key, Vec3 where, double t, double size) {
        Piece piece = piece(key, "seolya_bud", "bloom");
        // 같은 영웅이 다시 쓰면 처음부터 틉니다
        if (key == this.show && t < 0.15D) {
            PIECES.remove(key);
            piece = piece(key, "seolya_bud", "bloom");
        }
        piece.pose(3.0D + t * 20.0D);
        this.pose.pushPose();
        this.pose.translate(where.x - this.origin.x, where.y - this.origin.y, where.z - this.origin.z);
        this.pose.scale((float) size, (float) size, (float) size);
        piece.draw(this.pose, this.buffer, lightAt(where), bone -> true, null);
        piece.drawGlow(this.pose, this.buffer, bone -> true);
        this.pose.popPose();
    }

    /** 닫힌 봉오리를 감아 오르는 눈송이 */
    private void wrapped(double t) {
        double shut = ease((t - 0.5D) / 0.3D) * (1.0D - ease((t - 1.95D) / 0.2D));
        if (shut < 0.02D) return;
        for (int i = 0; i < 26; i++) {
            double u = (i / 26.0D + t * 0.34D) % 1.0D, a = i * 2.4D + t * 2.1D, r = 21.0D + 3.0D * Math.sin(Math.PI * u);
            at(this.show.budSpot.add(Math.cos(a) * r / 16.0D, (3.0D + 48.0D * u) / 16.0D, Math.sin(a) * r / 16.0D));
            y(-a + Math.PI / 2.0D);
            z(t * 2.0D + i);
            size(0.62D * shut * Math.sin(Math.PI * u));
            part("flake", LightTexture.FULL_BRIGHT);
            this.pose.popPose();
        }
    }

    /** 꽃잎 물결이 터렛으로 날아갑니다. */
    private void petals(SeolyaShow.Mend mend) {
        Entity ally = entity(mend.ally());
        double w = since(mend.from());
        if (ally == null || w < 0.25D || w > 1.6D) return;
        Vec3 from = this.show.budSpot, way = ally.getPosition(this.partialTick).subtract(from);
        for (int i = 0; i < 26; i++) {
            double d = (w - 0.25D - i * 0.022D) / 0.72D;
            if (d <= 0.0D || d >= 1.0D) continue;
            double a = i * 2.4D + d * 7.0D, r = 7.0D * Math.sin(Math.PI * d) + 5.0D * d;
            at(from.add(way.scale(ease(d))).add(Math.cos(a) * r / 16.0D, (mix(30.0D, 7.0D, ease(d)) + 20.0D * Math.sin(Math.PI * d) + Math.sin(a) * r * 0.6D) / 16.0D, Math.sin(a) * r / 16.0D));
            x(w * 7.0D + i);
            y(w * 5.0D + i);
            z(i);
            size(1.15D * clamp(d * 8.0D) * clamp(5.0D - 5.0D * d));
            part("petal", this.light);
            this.pose.popPose();
        }
    }

    private void mend(SeolyaShow.Mend mend) {
        Entity ally = entity(mend.ally());
        double s = since(mend.from()) - 0.75D;
        if (ally == null || !ally.isAlive() || s <= 0.0D) return;
        // 오므린 채 잠깐 머물렀다가 핍니다
        double t = s < 0.8D ? s : s < 1.1D ? 0.8D + (s - 0.8D) * 0.5D : 1.95D + (s - 1.1D);
        if (t < 3.98D) flower(mend, ally.getPosition(this.partialTick), t, 0.44D * SeolyaShow.size(ally));
    }

    /** 회복하는 동안 떠오르는 초록 십자 */
    private void healing(double t) {
        for (int i = 0; i < 6; i++) plus(this.show.budSpot, i, (t - 0.65D - i * 0.19D) / 0.9D, 24.0D, 14.0D);
        for (SeolyaShow.Mend mend : this.show.mends) {
            Entity ally = entity(mend.ally());
            if (ally != null) for (int i = 0; i < 6; i++) plus(ally.getPosition(this.partialTick), i, (since(mend.from()) - 1.35D - i * 0.16D) / 0.9D, 13.0D, 12.0D);
        }
    }

    private void plus(Vec3 where, int i, double d, double far, double low) {
        if (d <= 0.0D || d >= 1.0D) return;
        at(where.add(Math.cos(i * 2.4D) * far / 16.0D, (low + 26.0D * d) / 16.0D, Math.sin(i * 2.4D) * far / 16.0D));
        billboard();
        size(6.8D * clamp(d * 6.0D) * clamp(3.0D - 3.0D * d));
        SeolyaShapes.PLUS.draw(this.pose, solid(), false);
        this.pose.popPose();
    }

    // ── 넘어진 적과 쓰러지는 몸 ──

    private void dizzy(int id, int from) {
        Entity foe = entity(id);
        double t = since(from);
        if (foe == null || t < 0.5D || t > 2.0D) return;
        for (int j = 0; j < 3; j++) {
            double a = t * 5.0D + j * TAU / 3.0D;
            at(foe.getPosition(this.partialTick).add(Math.cos(a) * 0.32D, 0.85D, Math.sin(a) * 0.32D));
            billboard();
            size(4.6D * clamp((2.0D - t) * 4.0D));
            SeolyaShapes.DIZZY.draw(this.pose, solid(), false);
            this.pose.popPose();
        }
    }

    /** 주저앉은 몸 둘레로 얼음이 솟습니다. */
    private void dying() {
        if (!this.hero.isDeadOrDying() || this.hero.isShattered()) return;
        double t = (this.hero.deathTime + this.partialTick) / 20.0D - 1.8D;
        for (int i = 0; i < 16; i++) {
            double a = i / 16.0D * TAU, d = t - 0.06D * (i % 5);
            if (d > 0.0D) spike(new SeolyaShow.Spike(i % 4, this.origin.add(Math.sin(a) * 0.69D, 0.0D, Math.cos(a) * 0.63D), 1.0D, a, 0.0D, 0.9D, 0.0D), out(d / 0.5D) * (0.9D + 0.3D * noise(i, 2)), this.light);
        }
    }

    // ── 흩어지는 것 ──

    private void bit(SeolyaShow.Bit bit) {
        double t = bit.age(this.partialTick), grown = bit.grown(this.partialTick);
        if (grown < 0.01D) return;
        at(bit.at(this.partialTick));
        x(bit.spin + t * 4.0D);
        y(bit.spin * 0.7D + t * 5.0D);
        size(bit.size * grown);
        int colour = bit.colour;
        switch (bit.shape) {
            case CUBE -> SeolyaShapes.CUBE.draw(this.pose, solid(), false, (colour >> 16 & 255) / 255.0F, (colour >> 8 & 255) / 255.0F, (colour & 255) / 255.0F);
            case CHIP -> part("chip", LightTexture.FULL_BRIGHT);
            case FLAKE -> part("flake", LightTexture.FULL_BRIGHT);
            case PETAL -> part("petal", this.light);
        }
        this.pose.popPose();
    }

    private void hoop(SeolyaShow.Hoop hoop) {
        double k = since(hoop.from()) / hoop.life();
        if (k < 0.0D || k >= 1.0D) return;
        at(hoop.at());
        face(hoop.way());
        double grown = hoop.size() * (0.35D + 0.65D * out(k));
        size(grown, grown, grown * (1.0D - k));
        SeolyaShapes.HOOP.draw(this.pose, solid(), false);
        this.pose.popPose();
    }

    private void surge(SeolyaShow.Surge surge) {
        double k = since(surge.from()) / surge.life();
        if (k <= 0.0D || k >= 1.0D) return;
        double far = surge.size() * (1.0D - Math.pow(1.0D - k, 2.2D));
        at(surge.at());
        for (int i = 0; i < 54; i++) {
            double a = i / 54.0D * TAU, j = (i * 37 % 11) / 11.0D, s = (2.0D + 2.8D * j) * Math.pow(Math.sin(Math.PI * clamp(k * 0.94D + 0.06D)), 0.6D);
            this.pose.pushPose();
            this.pose.translate(Math.cos(a) * far * (0.9D + 0.14D * j), s * 0.5D + 7.0D * j * Math.sin(Math.PI * k), Math.sin(a) * far * (0.9D + 0.14D * j));
            x(a + k * 4.0D);
            y(a * 3.0D);
            z(k * 3.0D);
            size(s);
            shape(SeolyaShapes.PUFF[i % 4 == 3 ? 1 : 0], this.light);
            this.pose.popPose();
        }
        this.pose.popPose();
    }
}
