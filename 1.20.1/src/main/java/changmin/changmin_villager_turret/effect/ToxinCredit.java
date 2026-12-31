package changmin.changmin_villager_turret.effect;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity;
import changmin.changmin_villager_turret.screens.wave.TurretStats;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * 독이나 위더로 쓰러진 적은, 그것을 마지막으로 건 터렛이 잡은 것으로 칩니다.
 * 바닐라의 독과 위더 피해에는 누가 걸었는지가 없어서 맞은 적에게 따로 적어 둡니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class ToxinCredit {

    private static final String BY = "cvt_toxin_by_";
    private static final String UNTIL = "cvt_toxin_until_";

    private ToxinCredit() {}

    private static String key(MobEffect effect) {
        return effect == MobEffects.POISON ? "poison" : "wither";
    }

    /** 독이나 위더를 건 직후에 부릅니다. 다른 효과이거나 걸리지 않았으면 아무 일도 없습니다. */
    static void mark(LivingEntity victim, MobEffect effect, @Nullable Entity source) {
        if (effect != MobEffects.POISON && effect != MobEffects.WITHER) return;
        MobEffectInstance active = victim.getEffect(effect);
        AbstractTurretEntity turret = TurretStats.resolve(source);
        if (active == null || turret == null) return;
        CompoundTag data = victim.getPersistentData();
        data.putUUID(BY + key(effect), turret.getUUID());
        data.putLong(UNTIL + key(effect), victim.level().getGameTime() + active.getDuration());
    }

    /** 이 피해가 독이나 위더라면 그것을 건 터렛. 아니면 null */
    @Nullable
    public static AbstractTurretEntity find(LivingEntity victim, DamageSource source) {
        if (source.getEntity() != null || !(victim.level() instanceof ServerLevel level)) return null;
        MobEffect effect = source.is(DamageTypes.MAGIC) ? MobEffects.POISON : source.is(DamageTypes.WITHER) ? MobEffects.WITHER : null;
        if (effect == null) return null;
        CompoundTag data = victim.getPersistentData();
        String key = key(effect);
        if (!data.hasUUID(BY + key) || level.getGameTime() > data.getLong(UNTIL + key)) return null;
        return level.getEntity(data.getUUID(BY + key)) instanceof AbstractTurretEntity turret && turret.isAlive() ? turret : null;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        AbstractTurretEntity turret = find(victim, event.getSource());
        if (turret == null || !(victim.level() instanceof ServerLevel level)) return;
        if (!(turret instanceof GolemTurretEntity golem)) turret.killedEntity(level, victim);
        else if (IZombieTribe.isZombieTribe(victim)) golem.addXp(1); // 수호자가 잡았을 때와 같습니다
    }
}
