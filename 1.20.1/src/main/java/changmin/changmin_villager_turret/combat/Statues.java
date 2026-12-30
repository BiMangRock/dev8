package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.api.WaveMobs;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.fx.FxAction;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 얼음 조각상이 된 적. 맞으면 깨지면서 옆의 적까지 얼립니다.
 * 녹지 않는 조각상은 잡은 것으로 치고 터렛이 노리지 않습니다. 플레이어가 때리면 부서집니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class Statues {

    private static final String SINCE = "cvt_combat_statue_since";
    /** 얼린 바로 그 공격에 깨지지 않도록 잠깐 기다립니다. */
    private static final int HARDEN_TICKS = 10;
    private static final double SPREAD = 2.6D;

    /** 녹지 않는 조각상. 오래된 것이 앞 */
    private static final List<Mob> FOREVER = new ArrayList<>();

    private Statues() {}

    static void freeze(ServerLevel level, LivingEntity victim, double seconds) {
        if (!(victim instanceof Mob mob)) return;
        boolean forever = seconds == Double.POSITIVE_INFINITY;
        boolean statue = mob.getPersistentData().contains(SINCE);
        Frozen.freeze(mob, seconds);
        mob.getPersistentData().putLong(SINCE, level.getGameTime());
        if (!statue) dress(level, mob, forever ? -1.0D : Math.max(0.0D, seconds - 1.2D));
        if (forever) settle(mob);
    }

    /** 얼음을 씌웁니다. stay가 음수면 녹지 않습니다. */
    private static void dress(ServerLevel level, Mob mob, double stay) {
        FxEntity.staying(level, "ice_statue", mob.position(), mob.yBodyRot, 1.2D, stay, 1.4D, null, FxAction.NONE)
                .size(Frozen.shellSize(mob)).attach(mob).spawn();
    }

    private static void settle(Mob mob) {
        mob.setInvulnerable(true);
        mob.setPersistenceRequired();
        WaveMobs.setNotCounted(mob, true);
        FOREVER.removeIf(old -> old == mob || old.isRemoved() || !old.isAlive());
        FOREVER.add(mob);
        while (FOREVER.size() > CombatConfig.MAX_STATUES.get()) shatter(FOREVER.remove(0), null);
    }

    static boolean isStatue(Entity entity) {
        return entity.getPersistentData().contains(SINCE) && Frozen.isFrozen(entity);
    }

    /** 깨집니다. 잠깐 언 적은 큰 피해를 입고 풀려나고, 녹지 않는 조각상은 부서져 사라집니다. */
    private static void shatter(Mob mob, @Nullable Entity by) {
        if (!(mob.level() instanceof ServerLevel level) || mob.isRemoved()) return;
        boolean forever = Frozen.isForever(mob);
        mob.getPersistentData().remove(SINCE);
        mob.setInvulnerable(false);
        Frozen.thaw(mob);
        for (FxEntity fx : level.getEntitiesOfClass(FxEntity.class, mob.getBoundingBox().inflate(0.5D))) {
            if (fx.model().equals("ice_statue") && fx.host() == mob) fx.discard();
        }
        Vec3 at = mob.position();
        FxEntity.once(level, "ice_shatter", at, mob.yBodyRot, 1.6D, by, FxAction.NONE).size(Frozen.shellSize(mob)).spawn();
        mob.playSound(SoundEvents.GLASS_BREAK, 2.0F, 0.7F);
        DamageSource source = by == null ? mob.damageSources().magic() : by.damageSources().indirectMagic(by, by);
        mob.invulnerableTime = 0;
        mob.hurt(source, forever ? Float.MAX_VALUE : CombatConfig.SHATTER_DAMAGE.get().floatValue());
        for (LivingEntity near : Foes.around(level, at, SPREAD, 3.0D, true)) {
            if (near != mob && !Frozen.isFrozen(near) && !Foes.isBoss(near)) Frozen.freezeInShell(near, CombatConfig.FREEZE_SECONDS.get());
        }
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof Mob mob) || mob.level().isClientSide || !isStatue(mob)) return;
        if (mob.level().getGameTime() - mob.getPersistentData().getLong(SINCE) < HARDEN_TICKS) return;
        // 독이나 불 같은 잔피해에는 깨지지 않습니다
        if (event.getSource().getEntity() == null) return;
        shatter(mob, event.getSource().getEntity());
    }

    /** 녹지 않는 조각상은 피해를 받지 않으므로 플레이어의 손길을 따로 봅니다. */
    @SubscribeEvent
    public static void onPunch(AttackEntityEvent event) {
        if (event.getTarget() instanceof Mob mob && !mob.level().isClientSide && isStatue(mob) && Frozen.isForever(mob)) {
            event.setCanceled(true);
            FOREVER.remove(mob);
            shatter(mob, event.getEntity());
        }
    }

    /** 다시 접속하면 얼음을 새로 씌웁니다. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob) || !isStatue(mob)) return;
        level.getServer().tell(new net.minecraft.server.TickTask(level.getServer().getTickCount(), () -> {
            if (mob.isRemoved() || !Frozen.isFrozen(mob)) return;
            boolean forever = Frozen.isForever(mob);
            dress(level, mob, forever ? -1.0D : 0.0D);
            if (forever) settle(mob);
        }));
    }
}
