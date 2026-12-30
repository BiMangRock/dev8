package changmin.changmin_villager_turret.trail.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.golem.GuardianSnowball;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TurretTridentEntity;
import changmin.changmin_villager_turret.feature.turret.villager_turret.TurretArrow;
import changmin.changmin_villager_turret.trail.Impact;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 주민 터렛의 화살, 삼지창, 눈덩이가 지나간 자리와 맞은 자리를 그립니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class ShotTrails {

    private static final double VIEW = 48.0D;
    private static final int MOST_CRUMBS = 900, MOST_BURSTS = 40, HONEY_EACH = 3, KEEP = 12;
    /** 맞은 뒤 꼬리가 따라 들어오는 시간(틱) */
    private static final double CATCH_UP = 4.0D;

    private enum Kind {ARROW, TRIDENT, SNOW}

    /** 날아가는 것 하나가 지나온 길. path의 앞이 가장 최근 */
    private static final class Trail {
        final Entity shot;
        final Kind kind;
        final int look;
        final double width;
        final List<Vec3> path = new ArrayList<>();
        double carried, flown;
        int crumbs;
        /** 멈춘 때. 아직 날고 있으면 음수 */
        double ended = -1.0D;

        Trail(Entity shot, Kind kind) {
            this.shot = shot;
            this.kind = kind;
            this.look = shot instanceof TurretArrow arrow ? arrow.look() : 0;
            this.width = shot instanceof TurretArrow arrow ? arrow.scale() : 1.0D;
        }
    }

    /** 꼬리에서 떨어져 나온 조각 */
    private record Crumb(Kind kind, int look, Vec3 at, double born, int seed) {
        double life() {
            return this.kind == Kind.ARROW ? 9.0D : this.kind == Kind.TRIDENT ? 10.0D : 14.0D;
        }
    }

    private static final Map<Integer, Trail> TRAILS = new HashMap<>();
    private static final List<Crumb> CRUMBS = new ArrayList<>();
    private static final List<Burst> BURSTS = new ArrayList<>();
    private static ClientLevel world;
    private static int clock;

    private ShotTrails() {}

    /** 서버가 보낸 입자의 속도 칸을 풀어 씁니다. {@link Impact} */
    public static void impact(ClientLevel level, double x, double y, double z, double kind, double detail, double size) {
        Impact[] kinds = Impact.values();
        int k = (int) Math.round(kind);
        if (k < 0 || k >= kinds.length) return;
        if (BURSTS.size() >= MOST_BURSTS) BURSTS.remove(0);
        Burst burst = new Burst(level, kinds[k], new Vec3(x, y, z), clock, (int) Math.round(detail), size, clock % 97 + BURSTS.size());
        // 벌 떼에 쏘인 몹이 꿀로 뒤덮이지 않게 가장 오래된 것부터 지웁니다
        if (BURSTS.stream().filter(burst::sharesHost).count() >= HONEY_EACH) BURSTS.remove(BURSTS.stream().filter(burst::sharesHost).findFirst().orElseThrow());
        BURSTS.add(burst);
    }

    // ───────────────────── 살피기 ─────────────────────

    private static Kind kindOf(Entity entity) {
        if (entity instanceof TurretArrow) return Kind.ARROW;
        if (entity instanceof TurretTridentEntity) return Kind.TRIDENT;
        return entity instanceof GuardianSnowball ball && ball.isSnow() ? Kind.SNOW : null;
    }

    private static boolean isStuck(Entity entity) {
        return entity instanceof TurretArrow arrow && arrow.isStuck() || entity instanceof TurretTridentEntity trident && trident.isStuck();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level != world || level == null) {
            TRAILS.clear();
            CRUMBS.clear();
            BURSTS.clear();
            world = level;
            if (level == null) return;
        }
        if (minecraft.isPaused()) return;
        clock++;
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        for (Entity entity : level.entitiesForRendering()) {
            Kind kind = kindOf(entity);
            if (kind == null || TRAILS.containsKey(entity.getId()) || isStuck(entity) || entity.distanceToSqr(eye) > VIEW * VIEW) continue;
            TRAILS.put(entity.getId(), new Trail(entity, kind));
        }
        for (Trail trail : TRAILS.values()) if (trail.ended < 0.0D) follow(trail);
        TRAILS.values().removeIf(trail -> trail.ended >= 0.0D && clock - trail.ended > CATCH_UP && (trail.shot.isRemoved() || isStuck(trail.shot)));
        CRUMBS.removeIf(crumb -> clock - crumb.born > crumb.life());
        BURSTS.removeIf(burst -> burst.isOver(clock));
    }

    private static void follow(Trail trail) {
        if (trail.shot.isRemoved() || isStuck(trail.shot)) {
            if (!trail.shot.isRemoved()) trail.path.add(0, trail.shot.position());
            trail.ended = clock;
            return;
        }
        Vec3 at = trail.shot.position().add(0.0D, trail.kind == Kind.SNOW ? 0.12D : 0.0D, 0.0D);
        if (!trail.path.isEmpty()) {
            Vec3 from = trail.path.get(0);
            double step = from.distanceTo(at);
            if (step > 12.0D) trail.path.clear(); // 벽을 건너뛴 화살은 꼬리를 새로 시작합니다
            else {
                double gap = (trail.kind == Kind.ARROW ? 0.5D : trail.kind == Kind.TRIDENT ? 0.33D : 0.23D) * Math.max(1.0D, step / 1.2D);
                for (trail.carried += step; trail.carried >= gap && CRUMBS.size() < MOST_CRUMBS; trail.carried -= gap) {
                    double k = step < 1.0E-4D ? 1.0D : Mth.clamp(1.0D - (trail.carried - gap) / step, 0.0D, 1.0D);
                    CRUMBS.add(new Crumb(trail.kind, trail.look, from.lerp(at, k), clock - 1 + k, trail.crumbs++));
                }
                trail.flown += step;
            }
        }
        trail.path.add(0, at);
        if (trail.path.size() > KEEP) trail.path.remove(KEEP);
    }

    // ───────────────────── 그리기 ─────────────────────

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || TRAILS.isEmpty() && CRUMBS.isEmpty() && BURSTS.isEmpty()) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) return;
        // "훌륭하게!" 화질에서는 이때 입자만 담는 버퍼에 그리고 있으므로 본래 화면에 그리고 되돌립니다
        int bound = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        minecraft.getMainRenderTarget().bindWrite(false);
        float partialTick = event.getPartialTick();
        double now = clock - 1 + partialTick, day = (level.getSkyDarken(partialTick) - 0.2D) / 0.8D;
        Camera camera = event.getCamera();
        Brush brush = new Brush(event.getPoseStack(), camera.getPosition(), camera.getXRot(), camera.getYRot());

        brush.begin(true);
        for (Burst burst : BURSTS) if (now >= burst.born) burst.solid(brush, (now - burst.born) / 20.0D, lum(level, burst.at, day), partialTick);
        brush.end();

        brush.begin(false);
        for (Trail trail : TRAILS.values()) {
            List<Vec3> line = line(trail, partialTick, now);
            if (line.size() < 2) continue;
            if (trail.kind == Kind.ARROW) streak(brush, trail, line);
            else if (trail.kind == Kind.TRIDENT) wave(brush, trail, line, now, lum(level, line.get(0), day));
        }
        for (Crumb crumb : CRUMBS) crumb(brush, crumb, now - crumb.born, lum(level, crumb.at, day));
        for (Burst burst : BURSTS) if (now >= burst.born) burst.clear(brush, (now - burst.born) / 20.0D, lum(level, burst.at, day));
        brush.end();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
    }

    private static double lum(ClientLevel level, Vec3 at, double day) {
        int light = LevelRenderer.getLightColor(level, new BlockPos(Mth.floor(at.x), Mth.floor(at.y + 0.3D), Mth.floor(at.z)));
        return Math.max(0.25D, Math.max(LightTexture.sky(light) / 15.0D * (0.25D + 0.75D * Mth.clamp(day, 0.0D, 1.0D)), LightTexture.block(light) / 15.0D));
    }

    /** 지금 보이는 머리부터 지나온 길. 멈춘 뒤에는 뒤쪽부터 짧아집니다. */
    private static List<Vec3> line(Trail trail, float partialTick, double now) {
        List<Vec3> points = new ArrayList<>();
        if (trail.path.size() < 2) return points;
        boolean flying = trail.ended < 0.0D;
        points.add(flying ? trail.path.get(1).lerp(trail.path.get(0), partialTick) : trail.path.get(0));
        double left = (trail.kind == Kind.ARROW ? 3.0D : 2.0D) * (flying ? 1.0D : 1.0D - (now - trail.ended) / CATCH_UP);
        for (int i = 1; i < trail.path.size() && left > 0.0D; i++) {
            Vec3 from = points.get(points.size() - 1), to = trail.path.get(i);
            double step = from.distanceTo(to);
            if (step < 0.01D) continue;
            points.add(step > left ? from.lerp(to, left / step) : to);
            left -= step;
        }
        return points;
    }

    /** 길을 n등분한 점들 */
    private static List<Vec3> even(List<Vec3> line, int n) {
        double total = 0.0D;
        for (int i = 1; i < line.size(); i++) total += line.get(i).distanceTo(line.get(i - 1));
        List<Vec3> points = new ArrayList<>(n + 1);
        double want = 0.0D, gone = 0.0D;
        for (int i = 1; i < line.size(); i++) {
            Vec3 a = line.get(i - 1), b = line.get(i);
            double step = a.distanceTo(b);
            for (; want <= gone + step + 1.0E-6D && points.size() <= n; want += total / n) points.add(a.lerp(b, step < 1.0E-6D ? 0.0D : (want - gone) / step));
            gone += step;
        }
        return points;
    }

    private static void streak(Brush brush, Trail trail, List<Vec3> line) {
        int[] c = ShotLook.arrow(trail.look);
        List<Brush.Knot> haze = new ArrayList<>(), core = new ArrayList<>();
        List<Vec3> points = even(line, 14);
        for (int i = 0; i < points.size(); i++) {
            double k = i / 14.0D;
            haze.add(new Brush.Knot(points.get(i), 0.42D * trail.width * (1.0D - k), 0.75D * (1.0D - k), c[2]));
            core.add(new Brush.Knot(points.get(i), 0.12D * trail.width * (1.0D - k * 0.8D), 1.0D - k * 0.8D, k < 0.4D ? c[0] : c[1]));
        }
        brush.ribbon(Brush.SOFT, haze);
        brush.ribbon(Brush.WHITE, core);
    }

    /** 창의 양옆으로 갈라지는 물살. 앞이 높고 뒤로 갈수록 낮아집니다. */
    private static void wave(Brush brush, Trail trail, List<Vec3> line, double now, double lum) {
        double total = 0.0D;
        for (int i = 1; i < line.size(); i++) total += line.get(i).distanceTo(line.get(i - 1));
        int n = Math.min(12, (int) (total / 0.166D));
        if (n < 2) return;
        double fade = Mth.clamp(trail.flown / 1.5D, 0.0D, 1.0D) * (trail.ended < 0.0D ? 1.0D : Mth.clamp(1.0D - (now - trail.ended) / CATCH_UP, 0.0D, 1.0D));
        List<Vec3> points = even(line, n);
        // 뒤에서 앞으로 겹쳐 그립니다
        for (int i = points.size() - 1; i >= 1; i--) {
            Vec3 ahead = points.get(i - 1).subtract(points.get(i)).normalize(), side = ahead.cross(new Vec3(0.0D, 1.0D, 0.0D));
            side = side.lengthSqr() < 1.0E-4D ? new Vec3(1.0D, 0.0D, 0.0D) : side.normalize();
            Vec3 rise = side.cross(ahead);
            double h = (1.05D - i * 0.075D) * fade + Math.sin(now * 0.9D - i * 0.8D) * 0.05D;
            if (h <= 0.05D) continue;
            Vec3 o = points.get(i).subtract(rise.scale(0.28D));
            for (int s = -1; s <= 1; s += 2) {
                Vec3 up = rise.scale(0.94D).add(side.scale(0.34D * s)), out = side.scale(0.94D).subtract(rise.scale(0.34D * s));
                Vec3 foot = o.add(side.scale(0.24D * s));
                brush.box(foot.add(up.scale(h * 0.3D)), ahead.scale(0.095D), up.scale(h * 0.3D), out.scale(0.08D), i % 2 == 0 ? 0x2F9BEA : 0x1B5FC4, lum, 0.78D);
                brush.box(foot.add(up.scale(h * 0.6D + 0.05D)), ahead.scale(0.105D), up.scale(0.05D), out.scale(0.075D), 0xF2FDFF, lum, 1.0D);
            }
        }
    }

    private static void crumb(Brush brush, Crumb crumb, double age, double lum) {
        if (age < 0.0D || age > crumb.life()) return;
        double k = age / crumb.life(), a = age / 20.0D, r = Burst.rnd(crumb.seed, 1) - 0.5D, q = Burst.rnd(crumb.seed, 2) - 0.5D;
        switch (crumb.kind) {
            case ARROW -> {
                boolean drip = crumb.look == 1;
                brush.sprite(ShotLook.crumb(crumb.look), crumb.at.add(q * 0.3D, r * 0.4D - (drip ? a * a * 4.0D : 0.0D), q * 0.3D), 0.19D * (1.0D - k), ShotLook.arrow(crumb.look)[1], 1.0D, 1.0D, 0.0D, 0.0D);
            }
            case TRIDENT -> brush.sprite(Brush.FOAM, crumb.at.add(q * 0.8D, -0.25D + r * 0.3D - a * 0.6D, q * 0.8D), 0.26D * (1.0D - k), 0xF2FDFF, lum, 1.0D, crumb.seed, 0.0D);
            case SNOW -> brush.sprite(crumb.seed % 3 == 0 ? Brush.FOAM : Brush.PUFF, crumb.at.add(q * 0.15D, r * 0.25D - a * 0.4D, q * 0.15D), 0.34D * (1.0D - k), crumb.seed % 2 == 0 ? 0xD3F0FF : 0xFFFFFF, lum, 1.0D, crumb.seed * Math.PI / 2.0D, 0.0D);
        }
    }
}
