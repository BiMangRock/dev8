package changmin.changmin_villager_turret.storm.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.api.TurretLook;
import changmin.changmin_villager_turret.combat.client.WhirlPit;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardEntity;
import changmin.changmin_villager_turret.storm.StormStrikes;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static changmin.changmin_villager_turret.storm.client.Bolt.clamp;
import static changmin.changmin_villager_turret.storm.client.Bolt.ease;
import static changmin.changmin_villager_turret.storm.client.Bolt.rnd;

/**
 * 번개 마법사 궁극기의 장면: 먹구름, 비, 낙뢰, 파인 땅, 감전된 적.
 * 구름은 터렛의 궁극기 시간을 보고 화면마다 스스로 띄우고, 번개는 서버가 보낸 {@link FxEntity}의 자리에 떨어집니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class StormScene {

    private static final double VIEW = 64.0D;
    /** 이보다 멀면 잔가루, 비, 기어가는 전기를 그리지 않습니다. */
    private static final double DETAIL = 30.0D;
    private static final int GROW = 9, FADE = 14;
    private static final float WARN = StormStrikes.WARN / 20.0F;
    /** 번쩍, 꺼질 듯, 다시 번쩍 */
    private static final double[] PULSE = {1.25D, 1.0D, 0.3D, 0.95D, 0.55D, 0.2D, 0.8D, 0.4D, 0.15D};
    /** 지팡이 구슬의 자리: 오른쪽, 위, 뒤 */
    private static final double[] ORB = {0.43D, 3.14D, -0.14D};

    /** 한 터렛의 폭풍 */
    private static final class Storm {
        final LightningWizardEntity wizard;
        final StormCloud cloud = new StormCloud();
        final Vec3 center;
        final double size;
        /** 천장이 낮아 구름을 띄울 자리가 없음 */
        final boolean indoors;
        int age, gone;

        Storm(LightningWizardEntity wizard) {
            this.wizard = wizard;
            this.size = Math.min(7.0D, (4.0D + wizard.getUltRangeLevel()) * 0.8D + 0.4D) / StormCloud.RADIUS;
            Vec3 eye = wizard.position().add(0.0D, 1.5D, 0.0D);
            double want = 4.9D + this.size;
            BlockHitResult roof = level(wizard).clip(new ClipContext(eye, eye.add(0.0D, want + this.size * 1.2D, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, wizard));
            double room = roof.getType() == HitResult.Type.MISS ? want : roof.getLocation().y - eye.y - this.size * 1.2D;
            this.indoors = room < 3.0D;
            this.center = eye.add(0.0D, this.indoors ? Math.max(1.5D, roof.getLocation().y - eye.y) : room, 0.0D);
        }

        /** 0(없음)~1(다 자람) */
        double grown(float partialTick) {
            double in = 1.0D - clamp((this.age + partialTick) / GROW);
            return (1.0D - in * in * in) * (1.0D - ease((this.gone == 0 ? 0.0D : this.gone + partialTick) / FADE));
        }

        /** 이 자리로 떨어지는 번개가 시작되는 구름 밑 */
        Vec3 top(Vec3 at) {
            double dx = at.x - this.center.x, dz = at.z - this.center.z, r = Math.max(0.01D, Math.hypot(dx, dz)), k = Math.min(0.85D, 1.8D * this.size / r);
            return new Vec3(this.center.x + dx * k, this.center.y - (this.indoors ? 0.0D : 0.3D * this.size), this.center.z + dz * k);
        }
    }

    /** 낙뢰 하나에 딸린 모양 */
    private static final class Hit {
        final FxEntity fx;
        final boolean big;
        LivingEntity victim;
        Vec3 from;
        Bolt first, again;

        Hit(FxEntity fx) {
            this.fx = fx;
            this.big = fx.model().equals(StormStrikes.STRIKE);
        }

        /** 떨어진 뒤 지난 시간(초). 큰 낙뢰는 떨어지기 전이면 음수 */
        double age(float partialTick) {
            return (this.fx.tickCount + partialTick) / 20.0D - (this.big ? WARN : 0.0D);
        }

        double pulse(double a) {
            return a < 0.0D || a > 0.45D ? 0.0D : PULSE[Math.min(8, (int) (a * 20.0D))] * (a < 0.3D ? 1.0D : (0.45D - a) / 0.15D);
        }
    }

    private static final Map<Integer, Storm> STORMS = new HashMap<>();
    private static final Map<Integer, Hit> HITS = new HashMap<>();
    private static final StormGround GROUND = new StormGround();
    private static ClientLevel world;

    private StormScene() {}

    // 1.18.2와 1.20.1에서 이름이 다른 것
    private static net.minecraft.world.level.Level level(Entity entity) {
        return entity.level();
    }

    private static boolean calmFlashes(Minecraft minecraft) {
        return minecraft.options.hideLightningFlash().get();
    }

    // ───────────────────── 살피기 ─────────────────────

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level != world || level == null) {
            STORMS.clear();
            HITS.clear();
            GROUND.clear();
            GROUND.forget();
            world = level;
            if (level == null) return;
        }
        if (minecraft.isPaused()) return;
        for (Storm storm : STORMS.values()) {
            storm.age++;
            if (storm.gone > 0 || storm.wizard.isRemoved() || !storm.wizard.isAlive() || storm.wizard.getUltActiveTime() <= 0) storm.gone++;
        }
        STORMS.values().removeIf(storm -> storm.gone > FADE);
        HITS.values().removeIf(hit -> hit.fx.isRemoved());
        Vec3 eye = minecraft.gameRenderer.getMainCamera().getPosition();
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof LightningWizardEntity wizard) {
                if (wizard.getUltActiveTime() > 0 && !STORMS.containsKey(wizard.getId()) && wizard.distanceToSqr(eye) < VIEW * VIEW) STORMS.put(wizard.getId(), new Storm(wizard));
            } else if (entity instanceof FxEntity fx && fx.model().startsWith(StormStrikes.PREFIX) && fx.distanceToSqr(eye) < VIEW * VIEW) {
                Hit hit = HITS.computeIfAbsent(fx.getId(), id -> new Hit(fx));
                if (hit.victim == null && fx.host() instanceof LivingEntity victim) hit.victim = victim;
            }
        }
        if (HITS.isEmpty()) {
            GROUND.clear();
            GROUND.forget();
        } else {
            WhirlPit.enableStencil(minecraft);
            if (level.getGameTime() % 20 == 0) GROUND.forget();
        }
    }

    private static Storm nearest(Vec3 at) {
        Storm best = null;
        for (Storm storm : STORMS.values()) {
            if (best == null || storm.center.distanceToSqr(at) < best.center.distanceToSqr(at)) best = storm;
        }
        return best != null && best.center.distanceToSqr(at) < 20.0D * 20.0D ? best : null;
    }

    /** 번개의 모양은 처음 보일 때 한 번만 만듭니다. 점들은 떨어진 자리에서 잰 거리입니다. */
    private static void shape(Hit hit, double a) {
        if (hit.first != null) return;
        // 적을 따라다니는 동안은 매번 달라지므로 떨어진 뒤의 모양만 남깁니다
        Vec3 at = hit.fx.position();
        Storm storm = nearest(at);
        hit.from = storm == null ? new Vec3(0.3D, 7.0D, -0.3D) : storm.top(at).subtract(at);
        if (hit.from.y < 2.0D) hit.from = new Vec3(hit.from.x, 2.0D, hit.from.z);
        double[] from = {hit.from.x, hit.from.y, hit.from.z}, to = {0.0D, hit.big ? -0.45D : 0.05D, 0.0D};
        int seed = hit.fx.getId() % 997;
        hit.first = new Bolt(from, to, seed * 9 + 4, hit.big ? 6 : 1);
        hit.again = hit.big ? new Bolt(from, to, seed * 9 + 61, 6) : hit.first;
    }

    private static double day(ClientLevel level, float partialTick) {
        return clamp((level.getSkyDarken(partialTick) - 0.2D) / 0.8D);
    }

    /** 이 자리의 밝기. 하늘빛과 횃불 가운데 밝은 쪽 */
    private static double lum(ClientLevel level, Vec3 at, double day) {
        int light = LevelRenderer.getLightColor(level, new BlockPos(Mth.floor(at.x), Mth.floor(at.y + 0.6D), Mth.floor(at.z)));
        return Math.max(0.22D, Math.max(LightTexture.sky(light) / 15.0D * (0.25D + 0.75D * day), LightTexture.block(light) / 15.0D));
    }

    // ───────────────────── 땅 ─────────────────────

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        if (STORMS.isEmpty() && HITS.isEmpty()) return;
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) ground(event);
        else if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            // "훌륭하게!" 화질에서는 이때 입자만 담는 버퍼에 그리고 있습니다. 빛은 땅과 하늘의 색에 더해야 하므로 본래 화면에 그리고 되돌립니다.
            int bound = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            Minecraft.getInstance().getMainRenderTarget().bindWrite(false);
            sky(event);
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, bound);
        }
    }

    private static void ground(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !minecraft.getMainRenderTarget().isStencilEnabled()) return;
        PoseStack stack = event.getPoseStack();
        Vec3 eye = event.getCamera().getPosition();
        GROUND.clear();
        double flash = 0.0D;
        for (Hit hit : HITS.values()) {
            double a = hit.age(event.getPartialTick());
            if (!hit.big || a <= 0.0D) continue;
            GROUND.add(hit.fx.getId(), hit.fx.position(), a);
            flash = Math.max(flash, hit.pulse(a));
        }
        GROUND.measure(minecraft.level);
        if (minecraft.level.effects().constantAmbientLight()) Lighting.setupNetherLevel(stack.last().pose());
        else Lighting.setupLevel(stack.last().pose());
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        RenderType type = RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS);
        if (!GROUND.isEmpty()) GROUND.punch(stack, eye);
        VertexConsumer out = buffers.getBuffer(type);
        if (!GROUND.isEmpty()) GROUND.draw(out, stack, eye, flash);
        for (Hit hit : HITS.values()) {
            double a = hit.age(event.getPartialTick());
            Vec3 at = hit.fx.getPosition(event.getPartialTick());
            if (hit.big && a > -WARN && a < 1.4D && at.distanceToSqr(eye) < DETAIL * DETAIL) Rubble.draw(out, stack.last(), at.subtract(eye), a, hit.fx.getId() % 997, GROUND.skin(minecraft.level, at), (x, z) -> GROUND.height(at.x + x, at.z + z));
        }
        buffers.endBatch(type);
    }

    // ───────────────────── 하늘과 빛 ─────────────────────

    private static void sky(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) return;
        float partialTick = event.getPartialTick();
        Camera camera = event.getCamera();
        Vec3 eye = camera.getPosition();
        Paint paint = new Paint(event.getPoseStack(), eye, camera.getXRot(), camera.getYRot());
        boolean calm = calmFlashes(minecraft);
        double day = day(level, partialTick), dusk = 0.0D, hot = 0.0D, t = (level.getGameTime() % 24000L + partialTick) / 20.0D;
        for (Storm storm : STORMS.values()) dusk = Math.max(dusk, storm.grown(partialTick) * clamp((40.0D - storm.center.distanceTo(eye)) / 16.0D));
        for (Hit hit : HITS.values()) {
            shape(hit, hit.age(partialTick));
            if (hit.big && !calm) hot = Math.max(hot, hit.pulse(hit.age(partialTick)));
        }
        if (dusk > 0.01D) {
            double k = dusk * (0.3D + 0.7D * day);
            paint.dim((float) Math.min(1.0D, 1.0D - 0.4D * k + 0.2D * hot * k), (float) Math.min(1.0D, 1.0D - 0.35D * k + 0.23D * hot * k), (float) Math.min(1.0D, 1.0D - 0.2D * k + 0.2D * hot * k));
        }

        paint.beginSolid();
        for (Storm storm : STORMS.values()) {
            double grown = storm.grown(partialTick);
            if (storm.indoors || grown <= 0.02D) continue;
            paint.move(storm.center.x, storm.center.y, storm.center.z);
            storm.cloud.draw(paint, storm.center, (storm.age + partialTick) / 20.0D, grown, storm.size, 0.4D + 0.6D * day, flashes(storm, partialTick, t, calm));
        }
        paint.end();

        paint.beginSmoke();
        for (Storm storm : STORMS.values()) haze(paint, storm, partialTick, day);
        for (Hit hit : HITS.values()) if (hit.big && near(hit, eye)) dust(paint, hit, hit.age(partialTick), partialTick, lum(level, hit.fx.position(), day) * (1.0D - 0.35D * dusk));
        paint.end();

        paint.beginLight();
        GROUND.embers(paint);
        for (Storm storm : STORMS.values()) {
            if (storm.center.distanceToSqr(eye) < DETAIL * DETAIL * 1.4D) rain(paint, storm, partialTick, t);
            staff(paint, storm, partialTick, t, hot);
        }
        for (Hit hit : HITS.values()) {
            double a = hit.age(partialTick);
            Vec3 at = hit.fx.getPosition(partialTick);
            paint.move(at.x, at.y, at.z);
            if (!hit.big) zap(paint, hit, a, t);
            else if (a < 0.0D) warn(paint, hit, 1.0D + a / WARN, t);
            else {
                strike(paint, hit, a, calm);
                if (near(hit, eye)) {
                    crawl(paint, hit, at, a, t);
                    sparks(paint, hit, a);
                }
            }
            if (near(hit, eye)) shock(paint, hit, a, partialTick, t);
        }
        paint.end();
    }

    private static boolean near(Hit hit, Vec3 eye) {
        return hit.fx.distanceToSqr(eye) < DETAIL * DETAIL;
    }

    private static List<StormCloud.Flash> flashes(Storm storm, float partialTick, double t, boolean calm) {
        List<StormCloud.Flash> list = new ArrayList<>();
        for (Hit hit : HITS.values()) {
            double a = hit.age(partialTick), power = hit.big ? hit.pulse(a) * 1.25D : hit.pulse(a) * 0.4D;
            if (hit.big && a < 0.0D) power = (1.0D + a / WARN) * 0.5D;
            if (power < 0.05D || hit.from == null || list.size() >= 5 || nearest(hit.fx.position()) != storm) continue;
            Vec3 top = hit.fx.position().add(hit.from).subtract(storm.center);
            list.add(new StormCloud.Flash(top.x, top.z, calm ? power * 0.35D : power, 0.5D + power * 0.5D));
        }
        int beat = (int) (t * 9.0D) + storm.wizard.getId() * 7;
        double rumble = rnd(beat, 61);
        if (rumble > 0.45D) list.add(new StormCloud.Flash((rnd(beat, 62) - 0.5D) * 3.6D * storm.size, (rnd(beat, 63) - 0.5D) * 3.6D * storm.size, 0.55D * (rumble - 0.3D), 0.3D));
        return list;
    }

    /** 구름 가장자리의 옅은 안개 */
    private static void haze(Paint paint, Storm storm, float partialTick, double day) {
        double k = storm.grown(partialTick), t = (storm.age + partialTick) / 20.0D, s = storm.size;
        if (storm.indoors || k <= 0.3D) return;
        paint.move(storm.center.x, storm.center.y, storm.center.z);
        for (int i = 0; i < 18; i++) {
            double h = i / 18.0D * Math.PI * 2 + t * 0.4D;
            paint.smoke(Math.cos(h) * 2.5D * s * k, (rnd(i, 98) * 0.4D - 0.25D) * s, Math.sin(h) * 2.5D * s * k, s * k * (0.4D + rnd(i, 97) * 0.4D), 0x59627C, 0.35D + 0.5D * day, 0.3D * k, i);
        }
    }

    private static void rain(Paint paint, Storm storm, float partialTick, double t) {
        double k = storm.grown(partialTick);
        if (storm.indoors || k <= 0.5D) return;
        double floor = storm.wizard.getY(), from = storm.center.y - 0.3D * storm.size - floor;
        paint.move(storm.center.x, floor, storm.center.z);
        int drops = (int) (45 * storm.size);
        for (int i = 0; i < drops; i++) {
            double fall = (t * (1.6D + rnd(i, 51) * 0.5D) + rnd(i, 52)) % 1.0D, h = rnd(i, 53) * Math.PI * 2, r = Math.sqrt(rnd(i, 54)) * 2.3D * storm.size;
            double x = Math.cos(h) * r, z = Math.sin(h) * r, y = from * (1.0D - fall), bright = (k - 0.5D) * 0.4D;
            paint.beam(Paint.CORE, List.of(new double[]{x, Math.min(from, y + 0.4D), z, 1.0D}, new double[]{x - 0.03D, y, z, 1.0D}), 0.018D, 0x9FC2FF, bright);
            if (fall > 0.93D) paint.flat(Paint.RING, x, 0.02D, z, 0.1D + (fall - 0.93D) * 1.4D, 0x9FC2FF, bright * 1.6D);
        }
    }

    /** 지팡이에서 구름으로 오르는 전기 */
    private static void staff(Paint paint, Storm storm, float partialTick, double t, double hot) {
        LightningWizardEntity wizard = storm.wizard;
        double age = (storm.age + partialTick) / 20.0D, power = clamp(age / 0.2D) * (1.0D - clamp((storm.gone == 0 ? 0.0D : storm.gone + partialTick) / 5.0D));
        if (power <= 0.0D || wizard.isRemoved()) return;
        double turn = Math.toRadians(180.0F - Mth.rotLerp(partialTick, wizard.yBodyRotO, wizard.yBodyRot)), scale = TurretLook.scale(wizard);
        double x = (ORB[0] * Math.cos(turn) + ORB[2] * Math.sin(turn)) * scale, z = (-ORB[0] * Math.sin(turn) + ORB[2] * Math.cos(turn)) * scale, y = ORB[1] * scale;
        Vec3 at = wizard.getPosition(partialTick), top = storm.center.subtract(at);
        paint.move(at.x, at.y, at.z);
        int beat = (int) (t * 16.0D) + wizard.getId() * 13;
        double h = rnd(beat / 6, 4) * Math.PI * 2;
        double[] orb = {x, y, z}, cloud = {top.x + Math.cos(h) * 0.7D * storm.size, top.y - (storm.indoors ? 0.0D : 0.25D * storm.size), top.z + Math.sin(h) * 0.7D * storm.size};
        List<double[]> line = Bolt.crooked(orb, cloud, beat, 0.16D, 4);
        Bolt.spark(paint, line.subList(0, Math.max(2, (int) Math.ceil(line.size() * clamp(age / 0.22D)))), 0.05D, power * (0.65D + 0.35D * rnd(beat, 2)));
        if (rnd(beat, 9) > 0.4D) Bolt.spark(paint, Bolt.crooked(orb, new double[]{line.get(7)[0] + 0.25D, line.get(7)[1] - 0.2D, line.get(7)[2] + 0.2D}, beat + 3, 0.3D, 3), 0.025D, power * 0.8D);
        double shine = 0.55D + 0.45D * Math.max(clamp(1.0D - age), hot);
        paint.light(Paint.GLOW, x, y, z, 1.5D * shine, 0x3F8CFF, 0.8D * power, 0.0D, 0.15D);
        paint.light(Paint.STAR, x, y, z, 1.3D * shine, 0xE8F6FF, 0.9D * power, t * 2.0D, 0.15D);
    }

    // ───────────────────── 낙뢰 ─────────────────────

    /** 떨어지기 전: 땅이 먼저 전기를 띱니다. k는 0~1 */
    private static void warn(Paint paint, Hit hit, double k, double t) {
        paint.flat(Paint.RING, 0.0D, 0.03D, 0.0D, 1.5D * (1.0D - k) + 0.25D, 0x69C8FF, 0.7D * k);
        paint.flat(Paint.GLOW, 0.0D, 0.025D, 0.0D, 0.9D, 0x3F7DFF, 0.7D * k);
        hit.first.draw(paint, 0.022D, 0.55D * k, k * 1.1D - 0.1D, 0xCFE2FF);
        for (int j = 0; j < 3; j++) {
            double h = j * 2.1D + hit.fx.getId();
            Bolt.spark(paint, Bolt.crooked(new double[]{Math.cos(h) * 0.4D, 0.02D, Math.sin(h) * 0.4D}, new double[]{Math.cos(h) * 0.25D, 0.2D + k * 0.9D, Math.sin(h) * 0.25D}, (int) (t * 18.0D) + j, 0.3D, 3), 0.02D, k);
        }
    }

    private static void strike(Paint paint, Hit hit, double a, boolean calm) {
        double e = hit.pulse(a), glare = calm ? 0.35D : 1.0D;
        if (e > 0.0D) {
            (a < 0.15D ? hit.first : hit.again).draw(paint, 0.1D * (0.45D + 0.65D * e), Math.min(1.0D, e + 0.15D), 1.0D, 0xFFFFFF);
            paint.light(Paint.GLOW, hit.from.x, hit.from.y, hit.from.z, 2.6D, 0x4F8DFF, 0.55D * e * glare);
            paint.light(Paint.GLOW, 0.0D, 0.45D, 0.0D, 3.6D * (0.5D + e * 0.5D), 0x3C78FF, 0.75D * e * glare);
            paint.light(Paint.GLOW, 0.0D, 0.3D, 0.0D, 1.5D, 0xE6F4FF, 0.9D * e * glare);
            paint.flat(Paint.GLOW, 0.0D, 0.3D, 0.0D, 3.2D, 0x5A8CFF, 0.4D * e * glare);
        }
        if (a < 0.16D) {
            double k = 1.0D - a / 0.16D;
            paint.light(Paint.STAR, 0.0D, 0.5D, 0.0D, 2.2D + a * 14.0D, 0xFFFFFF, k * glare, 0.5D + hit.fx.getId(), 0.3D);
            paint.light(Paint.STAR, 0.0D, 0.5D, 0.0D, 1.6D + a * 9.0D, 0x8FD0FF, k * glare, 1.2D + hit.fx.getId(), 0.3D);
        }
        if (a < 0.45D) {
            double k = 1.0D - a / 0.45D, r = 0.4D + 2.5D * (1.0D - Math.pow(k, 2.5D));
            paint.flat(Paint.RING, 0.0D, 0.18D, 0.0D, r, 0x5F8CFF, k);
            paint.flat(Paint.RING, 0.0D, 0.22D, 0.0D, r * 0.72D, 0xFFFFFF, k * 0.6D);
        }
        if (a >= 0.4D && a < 1.0D) { // 줄기가 빛 알갱이로 흩어집니다
            double k = (a - 0.4D) / 0.6D;
            List<double[]> trunk = hit.again.trunk();
            for (int j = 0; j < trunk.size(); j += 2) {
                double[] p = trunk.get(j);
                if (rnd(j, hit.fx.getId()) >= k) paint.light(Paint.GLOW, p[0] + (rnd(j, 3) - 0.5D) * k * 0.5D, p[1] - k * k * 0.5D, p[2], 0.16D * (1.0D - k) + 0.03D, 0x7ECBFF, 1.0D - k);
            }
        }
    }

    /** 큰 낙뢰를 맞지 않은 적에게 떨어지는 가는 번개 */
    private static void zap(Paint paint, Hit hit, double a, double t) {
        double e = hit.pulse(a);
        if (e <= 0.0D) return;
        hit.first.draw(paint, 0.035D * (0.4D + 0.6D * e), Math.min(0.9D, e), 1.0D, 0xE6F4FF);
        paint.light(Paint.GLOW, 0.0D, 0.3D, 0.0D, 1.4D * e, 0x4F9DFF, 0.6D * e);
        paint.flat(Paint.RING, 0.0D, 0.05D, 0.0D, 0.2D + a * 2.2D, 0x69C8FF, 0.6D * clamp(1.0D - a / 0.35D));
    }

    /** 땅의 금을 따라 기어가는 전기 */
    private static void crawl(Paint paint, Hit hit, Vec3 at, double a, double t) {
        double run = a * 9.0D, fade = clamp((1.9D - a) / 1.3D);
        if (fade <= 0.0D) return;
        // 구덩이는 1/8블록 칸에 맞춰 그리므로 금도 같은 자리에 맞춥니다
        double ox = Math.floor(at.x * Crater.CELLS) / Crater.CELLS - at.x, oz = Math.floor(at.z * Crater.CELLS) / Crater.CELLS - at.z;
        int beat = (int) (t * 18.0D), n = 0;
        for (double[] c : Crater.of(hit.fx.getId()).cracks) {
            n += 7;
            double k = clamp((run - c[4]) / 0.3D), front = (run - c[4]) / 1.1D;
            if (k <= 0.0D) continue;
            double bright = fade * Math.min(1.0D, (0.35D + 0.65D * Math.max(0.0D, Math.sin(a * 17.0D - c[4] * 5.0D))) * Math.exp(-c[4] / 2.0D) + Math.exp(-front * front));
            if (bright < 0.05D) continue;
            List<double[]> points = new ArrayList<>(4);
            for (int q = 0; q < 4; q++) {
                double u = q / 3.0D * k, j = q % 3 == 0 ? 0.0D : 0.07D, x = ox + c[0] + (c[2] - c[0]) * u + (rnd(n + q, beat) - 0.5D) * j, z = oz + c[1] + (c[3] - c[1]) * u + (rnd(n + q, beat + 5) - 0.5D) * j;
                points.add(new double[]{x, Math.max(-0.12D, GROUND.height(at.x + x, at.z + z)) + 0.05D, z, 1.0D});
            }
            double w = 0.035D * Math.exp(-c[4] / 2.2D);
            paint.beam(Paint.BEAM, points, w * 6.0D + 0.06D, 0x2F7DFF, 0.55D * bright);
            paint.beam(Paint.CORE, points, w + 0.008D, 0xD9F4FF, bright);
        }
    }

    /** 꼬리를 끌며 튀는 불똥 */
    private static void sparks(Paint paint, Hit hit, double a) {
        if (a > 0.95D) return;
        int seed = hit.fx.getId() % 997;
        for (int j = 0; j < 26; j++) {
            double life = 0.45D + rnd(j, seed + 3) * 0.5D, k = 1.0D - a / life;
            if (k <= 0.0D) continue;
            double[] tip = ember(j, seed, a, 1.0D);
            paint.beam(Paint.BEAM, List.of(ember(j, seed, Math.max(0.0D, a - 0.05D), 0.2D), tip), 0.09D, j % 3 == 0 ? 0x8FD8FF : 0xFFB35A, k);
            paint.beam(Paint.CORE, List.of(ember(j, seed, Math.max(0.0D, a - 0.035D), 0.2D), tip), 0.025D, 0xFFF4DC, k);
        }
    }

    private static double[] ember(int j, int seed, double a, double width) {
        double h = rnd(j, seed + 5) * Math.PI * 2, v = 1.4D + rnd(j, seed + 6) * 3.0D;
        return new double[]{Math.cos(h) * v * a, Math.max(0.03D, 0.25D + (2.0D + rnd(j, seed + 7) * 3.6D) * a - 6.5D * a * a), Math.sin(h) * v * a, width};
    }

    /** 흙먼지, 구덩이에서 피는 연기, 그을린 적에게서 나는 연기 */
    private static void dust(Paint paint, Hit hit, double a, float partialTick, double lum) {
        Vec3 at = hit.fx.position();
        int seed = hit.fx.getId() % 997;
        paint.move(at.x, at.y, at.z);
        puffs(paint, 9, a - 0.03D, 1.25D, 0.9D, 0.75D, 0.7D, new int[]{0xB79C78, 0xD3BD9B, 0x9B8261}, seed, 0.4D, lum);
        puffs(paint, 6, a - 0.3D, 0.28D, 1.4D, 0.6D, 2.1D, new int[]{0x3A3942, 0x56545F, 0x2C2B33}, seed + 4, 0.55D, lum);
        if (hit.victim == null || hit.victim.isRemoved() || a < 0.4D) return;
        Vec3 body = hit.victim.getPosition(partialTick);
        paint.move(body.x, body.y + hit.victim.getBbHeight() * 0.5D, body.z);
        puffs(paint, 4, a - 0.4D, 0.15D, 1.1D, 0.4D, 1.3D, new int[]{0x3C3B44, 0x55545E}, seed + 40, 0.55D, lum);
    }

    private static void puffs(Paint paint, int n, double a, double radius, double life, double size, double rise, int[] colors, int seed, double thick, double lum) {
        if (a <= 0.0D || a > life) return;
        double k = a / life;
        for (int i = 0; i < n; i++) {
            double h = (double) i / n * Math.PI * 2 + rnd(i, seed) * 0.9D, q = radius * (1.0D - Math.exp(-a * 4.5D)) * (0.55D + rnd(i, seed + 1) * 0.6D);
            double s = size * (0.45D + rnd(i, seed + 2) * 0.6D) * (0.35D + 1.1D * Math.sqrt(k));
            paint.smoke(Math.cos(h) * q, 0.16D + s * 0.28D + rise * k * (0.3D + rnd(i, seed + 3)), Math.sin(h) * q, s, colors[i % colors.length], lum,
                    thick * Math.min(1.0D, a * 14.0D) * Math.pow(1.0D - k, 1.1D), (int) (rnd(i, seed + 4) * 4.0D) * Math.PI / 2.0D);
        }
    }

    // ───────────────────── 감전된 적 ─────────────────────

    /** 몸에 감기는 전기 */
    private static void shock(Paint paint, Hit hit, double a, float partialTick, double t) {
        LivingEntity body = hit.victim;
        if (body == null || body.isRemoved() || a < 0.03D || a > 1.15D) return;
        Vec3 at = body.getPosition(partialTick);
        paint.move(at.x, at.y + GROUND.sink(at.x, at.y, at.z), at.z);
        double r = body.getBbWidth() * 0.6D, tall = body.getBbHeight(), f = 1.0D - a / 1.2D;
        for (int j = 0; j < 4; j++) {
            int beat = (int) (t * 20.0D) + j * 31 + hit.fx.getId() * 7;
            if (rnd(beat, 6) >= 0.35D + f * 0.6D) continue;
            double h = rnd(beat, 3) * Math.PI * 2, q = h + 1.4D + rnd(beat, 4), y = tall * (0.1D + rnd(beat, 5) * 0.65D);
            Bolt.spark(paint, Bolt.crooked(new double[]{Math.cos(h) * r, y, Math.sin(h) * r}, new double[]{Math.cos(q) * r, y + (rnd(beat, 7) - 0.4D) * tall * 0.42D, Math.sin(q) * r}, beat, 0.35D, 3), 0.028D * (0.5D + f), f);
        }
    }

    /** 진짜 땅은 파이지 않았으므로 구덩이에 선 몸은 그릴 때만 내리고, 막 맞은 적은 부르르 떱니다. */
    private static Vec3 nudge(LivingEntity entity, float partialTick) {
        double y = GROUND.sink(entity.getX(), entity.getY(), entity.getZ()), x = 0.0D;
        for (Hit hit : HITS.values()) {
            if (hit.victim != entity) continue;
            double a = hit.age(partialTick);
            if (a > 0.0D && a < 0.5D) x = Math.sin(a * 95.0D) * 0.045D;
        }
        return new Vec3(x, y, 0.0D);
    }

    private static final Set<Entity> MOVED = new HashSet<>();

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void beforeLiving(RenderLivingEvent.Pre<?, ?> event) {
        if (HITS.isEmpty() || event.getEntity() == Minecraft.getInstance().player || !MOVED.add(event.getEntity())) return;
        Vec3 by = nudge(event.getEntity(), event.getPartialTick());
        event.getPoseStack().pushPose();
        event.getPoseStack().translate(by.x, by.y, by.z);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void afterLiving(RenderLivingEvent.Post<?, ?> event) {
        if (MOVED.remove(event.getEntity())) event.getPoseStack().popPose();
    }

    /** 낙뢰에 튀어 오르는 흙덩이 */
    private static final class Rubble {

        private interface Ground {
            float height(double x, double z);
        }

        private static final int SMALL = 24, BIG = 5;
        private static final float[][] UNIT = {{1, 1, 1}, {1, 1, -1}, {1, -1, -1}, {1, -1, 1}, {-1, 1, -1}, {-1, 1, 1}, {-1, -1, 1}, {-1, -1, -1}};
        private static final int[][] SIDES = {{0, 1, 2, 3}, {4, 5, 6, 7}, {4, 1, 0, 5}, {6, 3, 2, 7}, {5, 0, 3, 6}, {1, 4, 7, 2}};

        static void draw(VertexConsumer out, PoseStack.Pose at, Vec3 o, double a, int seed, StormGround.Skin skin, Ground ground) {
            if (a < 0.0D) { // 떨어지기 전: 잔돌이 먼저 떠오릅니다
                double k = 1.0D + a / WARN;
                for (int j = 0; j < 9; j++) {
                    double h = j * 2.4D, r = 0.35D + rnd(j, seed) * 0.6D;
                    box(out, at, o, Math.cos(h) * r, k * k * (0.25D + rnd(j, seed + 2) * 0.7D) + 0.04D, Math.sin(h) * r, 0.05D + rnd(j, 7) * 0.05D, 1.0D, k * 3.0D + j, j, j % 3 == 0 ? skin.top() : skin.inner(), j % 3 == 0 ? skin.color() : 0xFFFFFF, skin.light(), 1.0F);
                }
                return;
            }
            double life = 1.35D;
            for (int i = 0; i < SMALL + BIG && a < life; i++) {
                boolean huge = i >= SMALL;
                double h = rnd(i, 31 + seed) * Math.PI * 2, v = 3.1D * (0.35D + rnd(i, 32 + seed) * 0.75D) * (huge ? 0.8D : 1.0D), vy = 5.6D * (0.5D + rnd(i, 33 + seed) * 0.6D) * (huge ? 0.85D : 1.0D), land = vy / 5.5D;
                double b = a - land, y = b < 0.0D ? vy * a - 5.5D * a * a : b < 0.3D ? Math.sin(b / 0.3D * Math.PI) * vy * 0.05D : 0.0D, f = Math.min(a, land + 0.15D), turn = Math.min(a, land) * (3.0D + rnd(i, 35) * 5.0D);
                double x = Math.cos(h) * v * f, z = Math.sin(h) * v * f, k = clamp((life - a) * 3.5D), g = Math.max(-0.6D, ground.height(x, z));
                if (huge) { // 풀이 붙은 채 뜯겨 나온 덩이: 위에서 아래로 좁아집니다
                    double s = 0.3D * k, up = Math.max(g + 0.2D, y + 0.25D), lean = turn * 0.35D;
                    box(out, at, o, x, up, z, s, 0.45D, lean, i, skin.top(), skin.color(), skin.light(), 1.0F);
                    box(out, at, o, x, up - s * 0.42D, z, s * 0.86D, 0.5D, lean, i, skin.inner(), 0xFFFFFF, skin.light(), 0.95F);
                    box(out, at, o, x, up - s * 0.8D, z, s * 0.55D, 0.6D, lean, i, skin.deep(), 0xFFFFFF, skin.light(), 0.9F);
                } else {
                    double t = rnd(i, 34 + seed), s = 0.05D + 0.12D * t * t;
                    boolean sod = i % 4 == 2;
                    box(out, at, o, x, Math.max(g + s / 2.0D, y + s / 2.0D), z, s * k, 1.0D, turn + i, i * 1.3D, sod ? skin.top() : i % 4 == 3 ? skin.deep() : skin.inner(), sod ? skin.color() : 0xFFFFFF, skin.light(), i % 4 == 1 ? 0.45F : 1.0F);
                }
            }
        }

        private static void box(VertexConsumer out, PoseStack.Pose at, Vec3 o, double x, double y, double z, double size, double flat, double pitch, double yaw, TextureAtlasSprite sprite, int color, int light, float shade) {
            if (size < 0.01D) return;
            double sp = Math.sin(pitch), cp = Math.cos(pitch), sy = Math.sin(yaw), cy = Math.cos(yaw), half = size / 2.0D;
            float[][] p = new float[8][3];
            for (int i = 0; i < 8; i++) {
                double u = UNIT[i][0] * half, v = UNIT[i][1] * half * flat, w = UNIT[i][2] * half, v1 = v * cp - w * sp, w1 = v * sp + w * cp;
                p[i][0] = (float) (o.x + x + u * cy + w1 * sy);
                p[i][1] = (float) (o.y + y + v1);
                p[i][2] = (float) (o.z + z - u * sy + w1 * cy);
            }
            float uv = (float) Mth.clamp(size * 16.0D, 1.0D, 8.0D);
            for (int n = 0; n < 6; n++) {
                float[] a = p[SIDES[n][0]], b = p[SIDES[n][1]], c = p[SIDES[n][2]], d = p[SIDES[n][3]];
                float face = shade * (n == 2 ? 1.0F : n == 3 ? 0.55F : n < 2 ? 0.7F : 0.85F);
                StormGround.quad(out, at, sprite, n, n, uv, uv, color, face, face, light, a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2], d[0], d[1], d[2]);
            }
        }
    }
}
