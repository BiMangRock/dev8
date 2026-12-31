package changmin.changmin_villager_turret.screens.wave;

import changmin.changmin_villager_turret.effect.ToxinCredit;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.SummonedBeeEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * 📊 터렛 전투 기록: 준 피해 · 처치 · 회복 · 받은 피해 (누적 / 이번 웨이브 / 웨이브 최고 기록)
 *
 * 터렛 persistentData 의 "cvt_stats" 에 저장되므로 재접속·회수 후 재설치해도 유지됩니다.
 * 업그레이드 창의 "전투 기록" 탭에서 볼 수 있습니다.
 *
 * 집계 기준
 *  - 피해: 방어구 적용 후 실제 피해, 남은 체력을 넘는 넘침 피해는 제외
 *  - 투사체·벌·골렘 수호자·번개가 준 피해도 그 터렛 몫
 *  - 회복: 실제로 채운 체력 (치유 토템)
 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class TurretStats {

    private TurretStats() {}

    private static final String ROOT = "cvt_stats";
    public static final String DEALT = "dealt", KILLS = "kills", HEALED = "healed", TAKEN = "taken";
    public static final String WAVE = "wave_", BEST = "best_";

    private static CompoundTag root(Entity turret) {
        CompoundTag pd = turret.getPersistentData();
        if (!pd.contains(ROOT)) pd.put(ROOT, new CompoundTag());
        return pd.getCompound(ROOT);
    }

    public static void add(Entity turret, String key, float amount) {
        if (amount <= 0) return;
        CompoundTag r = root(turret);
        r.putFloat(key, r.getFloat(key) + amount);
        r.putFloat(WAVE + key, r.getFloat(WAVE + key) + amount);
        if (r.getFloat(WAVE + key) > r.getFloat(BEST + key)) r.putFloat(BEST + key, r.getFloat(WAVE + key));
    }

    /** 새 웨이브 시작 시 "이번 웨이브" 기록 초기화 */
    public static void resetWave(Entity turret) {
        CompoundTag r = root(turret);
        for (String k : new String[]{DEALT, KILLS, HEALED, TAKEN}) r.remove(WAVE + k);
    }

    /** 공격 원인을 거슬러 올라가 터렛 찾기 (투사체 주인·벌·골렘 수호자) */
    @Nullable
    public static AbstractTurretEntity resolve(@Nullable Entity source) {
        if (source instanceof AbstractTurretEntity t) return t;
        if (source instanceof SummonedBeeEntity bee) return bee.getParentTurret();
        if (source instanceof Mob m && m.level instanceof ServerLevel sl
                && m.getPersistentData().hasUUID(GolemTurretEntity.KEY_OWNER)
                && sl.getEntity(m.getPersistentData().getUUID(GolemTurretEntity.KEY_OWNER)) instanceof AbstractTurretEntity t) {
            return t;
        }
        return null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (event.isCanceled()) return;
        LivingEntity victim = event.getEntityLiving();
        if (victim.level.isClientSide) return;
        float real = Math.min(event.getAmount(), victim.getHealth());

        AbstractTurretEntity attacker = resolve(event.getSource().getEntity());
        if (attacker != null && attacker != victim) add(attacker, DEALT, real);

        if (victim instanceof AbstractTurretEntity t) add(t, TAKEN, real);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || event.getEntityLiving().level.isClientSide) return;
        AbstractTurretEntity killer = resolve(event.getSource().getEntity());
        if (killer == null) killer = ToxinCredit.find(event.getEntityLiving(), event.getSource());
        if (killer != null) add(killer, KILLS, 1.0F);
    }

    /** 업그레이드 창에 보낼 기록 */
    public static CompoundTag copy(Entity turret) {
        return root(turret).copy();
    }
}
