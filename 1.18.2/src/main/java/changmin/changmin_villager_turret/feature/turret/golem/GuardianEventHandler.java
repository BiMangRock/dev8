package changmin.changmin_villager_turret.feature.turret.golem;

import javax.annotation.Nullable;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import changmin.changmin_villager_turret.effect.UndeadPoison;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** 수호자 공통 이벤트: 처치 경험치는 터렛에게, 눈골렘 눈 깔기 금지 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GuardianEventHandler {

    private GuardianEventHandler() {}

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntityLiving();
        if (event.isCanceled() || !(dead.level instanceof ServerLevel sl)) return;
        Entity killer = event.getSource().getEntity();
        if (killer instanceof Mob guardian && IZombieTribe.isZombieTribe(dead)) {
            GolemTurretEntity turret = GuardianCommon.owner(guardian, sl);
            if (turret != null) turret.addXp(1);
        }
    }

    /** 수호 눈골렘은 지나간 자리에 눈을 깔지 않음 */
    @SubscribeEvent
    public static void onGriefing(EntityMobGriefingEvent event) {
        if (event.getEntity() instanceof GuardianSnowGolem) event.setResult(Event.Result.DENY);
    }

    // ───────────────────── 수호자 수명 ─────────────────────

    /** 수호자에 붙는 남은 수명(틱) */
    static final String K_LIFETIME = "cvt_lifetime";

    @SubscribeEvent
    public static void onLivingUpdate(LivingEvent.LivingUpdateEvent event) {
        LivingEntity e = event.getEntityLiving();
        if (e.tickCount % 10 != 0 || !(e.level instanceof ServerLevel sl)) return;
        CompoundTag data = e.getPersistentData();
        if (!data.contains(K_LIFETIME)) return;
        int left = data.getInt(K_LIFETIME) - 10;
        data.putInt(K_LIFETIME, left);
        if (left <= 0) {
            sl.sendParticles(ParticleTypes.POOF, e.getX(), e.getY() + 0.8D, e.getZ(), 10, 0.3D, 0.5D, 0.3D, 0.02D);
            e.discard();
        }
    }

    // ───────────────────── 물약 루트 Ⅴ 잔류 구름 ─────────────────────

    private record Cloud(ServerLevel level, Vec3 pos, MobEffectInstance effect, @Nullable Entity owner, long until) {}

    private static final int MAX_CLOUDS = 64;
    private static final List<Cloud> CLOUDS = new ArrayList<>();

    /** 적에게만 효과를 주는 잔류 구름 */
    static void addCloud(ServerLevel level, Vec3 pos, MobEffectInstance effect, @Nullable Entity owner, int ticks) {
        if (CLOUDS.size() < MAX_CLOUDS) CLOUDS.add(new Cloud(level, pos, effect, owner, level.getGameTime() + ticks));
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || CLOUDS.isEmpty() || !(event.world instanceof ServerLevel sl)) return;
        long now = sl.getGameTime();
        CLOUDS.removeIf(c -> c.level() == sl && now >= c.until());
        if (now % 10 != 0) return;
        for (Cloud c : CLOUDS) {
            if (c.level() != sl) continue;
            sl.sendParticles(ParticleTypes.EFFECT, c.pos().x, c.pos().y + 0.3D, c.pos().z, 12, 1.5D, 0.2D, 1.5D, 0.0D);
            for (LivingEntity e : GolemCombat.enemiesNear(sl, c.pos(), 3.0D)) {
                UndeadPoison.apply(e, new MobEffectInstance(c.effect()), c.owner());
            }
        }
    }

    /** 월드를 나가면 남은 구름을 지웁니다. */
    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        CLOUDS.clear();
    }
}
