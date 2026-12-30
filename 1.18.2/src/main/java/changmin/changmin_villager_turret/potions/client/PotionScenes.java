package changmin.changmin_villager_turret.potions.client;

import changmin.changmin_villager_turret.api.TurretLook;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.potions.PotionKind;
import changmin.changmin_villager_turret.potions.TurretPotions;
import changmin.changmin_villager_turret.potions.net.PotionCue;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** 물약을 마신 터렛 둘레에 효과를 그립니다. 화면에만 있고 엔티티는 만들지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class PotionScenes {

    static final RenderType SOLID = RenderType.entityCutoutNoCull(new ResourceLocation("forge", "textures/white.png"));
    private static final float UNITS = 32.0F;
    private static final double VIEW = 64.0D;
    /** 한 화면에 그리는 면의 한도. 가까운 터렛부터 그립니다. */
    private static final int MOST_FACES = 25000;
    /** 모든 효과는 이 시간 안에 다 사라집니다. */
    private static final float LEAVE_SECONDS = 1.7F;
    /** 머리와 이름표 맨 윗줄 사이(블록) */
    private static final float NAME_TAG = 1.3F;
    private static final float HALF_HEART = 16.0F;
    private static final float DRAWN_HEART = 92.0F;
    private static final double SHOT_WAIT_SECONDS = 1.0D;

    private static final List<Scene> SCENES = new ArrayList<>();

    private PotionScenes() {}

    /** 터렛 하나에 걸린 효과 하나 */
    private static final class Scene {
        final LivingEntity turret;
        final TurretPotions.Dose dose;
        final PotionFx fx;
        final List<Flight> flights = new ArrayList<>();
        double last = Double.NaN;
        /** 사라지기 시작한 시각(초) */
        double leftAt;
        int hurtTime;
        int level = -1;

        Scene(LivingEntity turret, TurretPotions.Dose dose) {
            this.turret = turret;
            this.dose = dose;
            this.fx = PotionFx.of(dose.kind(), turret);
            this.leftAt = dose.until() / 20.0D;
        }

        float age(double now) {
            return (float) (now - this.dose.from() / 20.0D);
        }

        boolean isOver(double now) {
            return now - this.leftAt > LEAVE_SECONDS && this.fx.sparks.isEmpty() || this.turret.isRemoved() || this.age(now) < 0.0F && now >= this.leftAt;
        }
    }

    /** 쏜 것 하나를 뒤쫓습니다. */
    private static final class Flight {
        final int id;
        final double since;
        @Nullable
        Vec3 last;
        float gone;
        int still;

        Flight(int id, double since) {
            this.id = id;
            this.since = since;
        }
    }

    // ───────────────────── 서버가 알려 준 순간 ─────────────────────

    public static void receive(PotionCue cue) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        for (Scene scene : SCENES) {
            double now = level.getGameTime() / 20.0D;
            if (scene.turret.getId() != cue.entityId() || now >= scene.leftAt) continue;
            float k = UNITS / TurretLook.scale(scene.turret);
            switch (cue.type()) {
                case SHOT -> {
                    scene.fx.shot();
                    scene.flights.add(new Flight(cue.shotId(), now));
                }
                case HIT -> scene.fx.hit(cue.x() * k, cue.y() * k, cue.z() * k);
                case BLOCK -> scene.fx.block((float) Mth.atan2(cue.x(), -cue.z()));
                case KILL -> scene.fx.kill(cue.x() * k, cue.y() * k, cue.z() * k);
            }
        }
    }

    // ───────────────────── 그리기 ─────────────────────

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS || mc.level == null) return;
        if (SCENES.isEmpty() && TurretPotions.seen().isEmpty()) return;
        float partialTick = event.getPartialTick();
        double now = (mc.level.getGameTime() + (double) partialTick) / 20.0D;
        gather(mc.level, now);
        if (SCENES.isEmpty()) return;

        Vec3 camera = event.getCamera().getPosition();
        SCENES.sort(Comparator.comparingDouble(scene -> scene.turret.distanceToSqr(camera)));
        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
        VertexConsumer out = buffer.getBuffer(SOLID);
        PoseStack stack = event.getPoseStack();
        // 엔티티보다 먼저 그리는 때라 빛의 방향이 아직 정해지지 않아 직접 정합니다
        if (mc.level.effects().constantAmbientLight()) Lighting.setupNetherLevel(stack.last().pose());
        else Lighting.setupLevel(stack.last().pose());
        int faces = 0;
        for (Scene scene : SCENES) {
            step(scene, mc.level, now, partialTick);
            if (faces > MOST_FACES || scene.turret.isInvisible() || scene.turret.distanceToSqr(camera) > VIEW * VIEW) continue;
            Vec3 at = scene.turret.getPosition(partialTick).subtract(camera);
            int light = LevelRenderer.getLightColor(mc.level, new BlockPos(scene.turret.getEyePosition()));
            float size = TurretLook.scale(scene.turret) / UNITS;
            stack.pushPose();
            stack.translate(at.x, at.y, at.z);
            stack.scale(size, size, size);
            if (scene.age(now) >= 0.0F) faces += scene.fx.back.draw(stack, out, light) + scene.fx.still.draw(stack, out, light);
            faces += scene.fx.sparks.draw(stack, out, light);
            stack.popPose();
        }
        buffer.endBatch(SOLID);
    }

    /** 새로 마신 터렛의 장면을 만들고, 끝난 장면을 치웁니다. */
    private static void gather(ClientLevel level, double now) {
        for (var it = TurretPotions.seen().int2ObjectEntrySet().iterator(); it.hasNext(); ) {
            Int2ObjectMap.Entry<TurretPotions.Dose> entry = it.next();
            TurretPotions.Dose dose = entry.getValue();
            if (!(level.getEntity(entry.getIntKey()) instanceof LivingEntity turret) || now > dose.until() / 20.0D) {
                it.remove();
                continue;
            }
            boolean known = false;
            for (Scene scene : SCENES) {
                if (scene.turret != turret) continue;
                if (scene.dose.equals(dose)) known = true;
                else scene.leftAt = Math.min(scene.leftAt, now);
            }
            if (!known && turret.isAlive()) SCENES.add(new Scene(turret, dose));
        }
        for (Scene scene : SCENES) if (!scene.turret.isAlive()) scene.leftAt = Math.min(scene.leftAt, now);
        SCENES.removeIf(scene -> scene.turret.level != level || scene.isOver(now));
    }

    private static void step(Scene scene, ClientLevel level, double now, float partialTick) {
        float dt = Double.isNaN(scene.last) ? 0.0F : (float) Mth.clamp(now - scene.last, 0.0D, 0.1D);
        scene.last = now;
        PotionFx fx = scene.fx;
        LivingEntity turret = scene.turret;
        fx.lift = DrinkPose.lift(turret);
        fx.rise = rise(turret);
        fx.back.turnY = Mth.PI - Mth.rotLerp(partialTick, turret.yBodyRotO, turret.yBodyRot) * Mth.DEG_TO_RAD;
        fx.sparks.step(dt);
        float e = scene.age(now), q = now >= scene.leftAt ? (float) (now - scene.leftAt) : -1.0F;
        if (e < 0.0F) {
            sip(fx, turret, scene.dose.kind(), e + TurretPotions.DRINK_TICKS / 20.0F, dt);
            return;
        }
        fx.fighting = turret instanceof Mob mob && mob.isAggressive();
        if (turret.hurtTime > scene.hurtTime && q < 0.0F) fx.hurt();
        scene.hurtTime = turret.hurtTime;
        if (turret instanceof AbstractTurretEntity grower) {
            fx.growth = Mth.clamp(grower.getXp() / (float) Math.max(1, grower.getNeededXp()), 0.0F, 1.0F);
            if (scene.level >= 0 && grower.getTurretLevel() > scene.level && q < 0.0F) fx.levelUp();
            scene.level = grower.getTurretLevel();
        }
        fx.step(e, q, dt);
        if (dt > 0.0F) scene.flights.removeIf(flight -> !follow(flight, scene, level, now, partialTick, dt));
    }

    /** 도안의 심장(가운데 92칸)이 이름표 바로 위에 오도록 올리는 높이 */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static float rise(LivingEntity turret) {
        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(turret) instanceof UnitGeoRenderer renderer)) return 0.0F;
        return (renderer.modelHeight(turret) + NAME_TAG) * UNITS / TurretLook.scale(turret) + HALF_HEART - DRAWN_HEART;
    }

    /** @return 계속 뒤쫓을지 */
    private static boolean follow(Flight flight, Scene scene, ClientLevel level, double now, float partialTick, float dt) {
        Entity shot = level.getEntity(flight.id);
        // 알림이 투사체보다 먼저 올 수 있습니다
        if (shot == null) return flight.last == null && now - flight.since < SHOT_WAIT_SECONDS;
        float k = UNITS / TurretLook.scale(scene.turret);
        Vec3 at = shot.getPosition(partialTick).add(0.0D, shot.getBbHeight() * 0.5D, 0.0D);
        Vec3 from = flight.last == null ? at : flight.last;
        flight.last = at;
        float moved = (float) at.distanceTo(from) * k;
        if (moved < 0.5F) return ++flight.still < 12;
        flight.still = 0;
        flight.gone += moved;
        Vec3 foot = scene.turret.getPosition(partialTick), a = from.subtract(foot).scale(k), b = at.subtract(foot).scale(k);
        scene.fx.flight((float) a.x, (float) a.y, (float) a.z, (float) b.x, (float) b.y, (float) b.z, flight.gone, dt);
        return true;
    }

    /** 마개가 튀고, 다 마신 병이 사라지는 순간의 조각 */
    private static void sip(PotionFx fx, LivingEntity turret, PotionKind kind, float t, float dt) {
        boolean cork = PotionFx.passed(DrinkPose.CORK, t, dt), gone = PotionFx.passed(DrinkPose.GONE, t, dt);
        if (!cork && !gone) return;
        int side = DrinkPose.side(turret);
        Vec3 grip = DrinkPose.grip(t, side, DrinkPose.headY(turret), 8.0F).at();
        Vector3f p = fx.back.spot((float) grip.x, (float) grip.y + (cork ? 6.0F : 0.0F), (float) grip.z);
        for (int i = 0; i < (cork ? 4 : 9); i++) {
            int color = cork ? 0x17A550 : i % 3 == 0 ? 0xF7C93C : liquid(kind);
            fx.sparks.add(p.x(), p.y(), p.z(), color, cork ? 2.0F : 2.6F, cork ? 0.8F : 0.6F)
                    .speed(fx.wide(40.0F), fx.between(24.0F, 56.0F), fx.wide(40.0F)).fall(155.0F);
        }
    }

    private static int liquid(PotionKind kind) {
        return switch (kind) {
            case POWER -> 0xD8402A;
            case RELOAD -> 0x3F97DC;
            case RANGE -> 0x8C57CF;
            case DEFENSE -> 0xD9682B;
            case REGEN -> 0xE84A74;
            case WISDOM -> 0x7CC832;
        };
    }

    @SubscribeEvent
    public static void onLeave(ClientPlayerNetworkEvent.LoggedOutEvent event) {
        SCENES.clear();
        TurretPotions.seen().clear();
    }

    @Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    static final class Setup {
        private Setup() {}

        @SubscribeEvent
        public static void onReload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((ResourceManagerReloadListener) manager -> VoxelShape.forget());
        }
    }
}
