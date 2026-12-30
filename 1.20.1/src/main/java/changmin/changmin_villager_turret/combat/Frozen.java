package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.fx.FxAction;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 꽁꽁 언 몹. 얼어 있는 동안 AI가 꺼지고, 풀리는 시각은 몹에게 저장해서 다시 접속해도 이어집니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class Frozen {

    public static final long FOREVER = Long.MAX_VALUE;

    private static final String UNTIL = "cvt_combat_frozen_until";
    private static final String HAD_NO_AI = "cvt_combat_frozen_noai";
    /** 도안의 얼음 껍질: 3.6초짜리이고 3초에 깨진다 */
    private static final double SHELL_SECONDS = 3.6D;

    private static final Set<Mob> FROZEN = Collections.newSetFromMap(new WeakHashMap<>());

    private Frozen() {}

    public static boolean isFrozen(Entity entity) {
        return entity.getPersistentData().contains(UNTIL);
    }

    public static boolean isForever(Entity entity) {
        return entity.getPersistentData().getLong(UNTIL) == FOREVER;
    }

    /** 얼립니다. 이미 얼어 있으면 더 늦게 풀리는 쪽을 따릅니다. 새로 얼었으면 true */
    public static boolean freeze(LivingEntity victim, double seconds) {
        if (!(victim instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) return false;
        CompoundTag data = mob.getPersistentData();
        long until = seconds == Double.POSITIVE_INFINITY ? FOREVER : level.getGameTime() + Math.round(seconds * 20.0D);
        boolean fresh = !data.contains(UNTIL);
        if (fresh) {
            data.putBoolean(HAD_NO_AI, mob.isNoAi());
            Vec3 ground = Foes.ground(level, mob.position(), mob);
            if (!mob.onGround() && !mob.isNoGravity()) mob.teleportTo(ground.x, ground.y, ground.z);
            mob.setDeltaMovement(Vec3.ZERO);
            mob.setNoAi(true);
            FROZEN.add(mob);
        }
        data.putLong(UNTIL, Math.max(until, data.getLong(UNTIL)));
        return fresh;
    }

    /** 얼음 껍질까지 씌웁니다. */
    public static void freezeInShell(LivingEntity victim, double seconds) {
        if (!freeze(victim, seconds) || !(victim.level() instanceof ServerLevel level)) return;
        FxEntity.once(level, "frost_shell", victim.position(), victim.yBodyRot, SHELL_SECONDS, null, FxAction.NONE)
                .size(shellSize(victim)).attach(victim).spawn();
    }

    /** 껍질 모델은 좀비 크기에 맞춰져 있습니다. */
    public static float shellSize(LivingEntity victim) {
        return Math.max(victim.getBbHeight() / 1.95F, victim.getBbWidth() / 0.7F);
    }

    public static void thaw(Mob mob) {
        CompoundTag data = mob.getPersistentData();
        if (!data.contains(UNTIL)) return;
        mob.setNoAi(data.getBoolean(HAD_NO_AI));
        data.remove(UNTIL);
        data.remove(HAD_NO_AI);
        FROZEN.remove(mob);
        mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false));
        mob.playSound(SoundEvents.GLASS_BREAK, 0.6F, 1.3F);
    }

    public static List<Mob> all(ServerLevel level) {
        List<Mob> list = new ArrayList<>();
        for (Mob mob : FROZEN) if (mob.level() == level && mob.isAlive() && !mob.isRemoved()) list.add(mob);
        return list;
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || FROZEN.isEmpty()) return;
        long now = level.getGameTime();
        for (Mob mob : all(level)) {
            if (now >= mob.getPersistentData().getLong(UNTIL)) thaw(mob);
        }
        FROZEN.removeIf(mob -> mob.isRemoved() || !mob.isAlive());
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide && event.getEntity() instanceof Mob mob && isFrozen(mob)) FROZEN.add(mob);
    }

    /** 얼었거나 효과에 붙들린 몹은 때리지 못합니다. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        Entity attacker = event.getSource().getDirectEntity();
        if (attacker instanceof LivingEntity && !attacker.level().isClientSide && (isFrozen(attacker) || Foes.isHeld(attacker))) event.setCanceled(true);
    }
}
