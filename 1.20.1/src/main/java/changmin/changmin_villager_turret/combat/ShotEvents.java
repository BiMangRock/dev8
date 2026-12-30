package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.api.ShotUpgrades;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity;
import changmin.changmin_villager_turret.roulette.effect.Rules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 쏠 때 몇 발째인지 세어 강화 투사체를 고르고, 맞은 자리에 효과를 부릅니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class ShotEvents {

    /** 투사체에 적는 단계 (1 강화, 2 강화+, 3 영구) */
    private static final String STAGE = "cvt_combat_stage";
    private static final String COUNT = "cvt_combat_shots_";
    private static final String LAST = "cvt_combat_shot_time_";

    private ShotEvents() {}

    @SubscribeEvent
    public static void onShot(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || event.loadedFromDisk()) return;
        if (!(event.getEntity() instanceof Projectile shot) || !(shot.getOwner() instanceof LivingEntity shooter)) return;
        ShotKind kind = ShotKind.of(shot);
        if (kind == null) return;
        int stage = kind.isEnemy() ? ShotUpgrades.ENHANCED : stage(level, shooter, kind);
        int every = kind.isEnemy() ? CombatConfig.ENEMY_SHOTS_PER_FIELD.get() : Rules.shotsPerField(shooter, CombatConfig.SHOTS_PER_FIELD.get());
        if (stage > ShotUpgrades.BASE && every > 0 && countShot(shooter, kind.name(), every)) {
            // 검귀는 부딪히지 않고 스쳐 지나가므로 나가는 순간에 길을 찢습니다
            if (kind == ShotKind.GHOUL) Fields.openRift(level, shooter.position(), shot.getDeltaMovement(), shooter);
            else shot.getPersistentData().putInt(STAGE, stage);
        }
    }

    /** 치유 토템은 하트를 쏘지 않고 바로 치유하므로, 치유한 횟수를 하트 투사체로 칩니다. */
    public static void onHeal(LivingEntity healer, LivingEntity patient) {
        if (!(healer.level() instanceof ServerLevel level) || Combos.onTouch(level, ShotKind.HEART, patient, Vec3.ZERO, healer)) return;
        int stage = stage(level, healer, ShotKind.HEART);
        if (stage > ShotUpgrades.BASE && countShot(healer, ShotKind.HEART.name(), Rules.shotsPerField(healer, CombatConfig.SHOTS_PER_FIELD.get()))) {
            Fields.open(level, ShotKind.HEART, stage, patient.position(), patient, Vec3.ZERO, healer);
        }
    }

    /** 이번이 강화 효과가 나갈 차례인지. 같은 순간에 나간 여러 발은 첫 발만 셉니다. */
    public static boolean countShot(LivingEntity shooter, String name, int every) {
        CompoundTag data = shooter.getPersistentData();
        long now = shooter.level().getGameTime();
        if (data.contains(LAST + name) && data.getLong(LAST + name) == now) return false;
        data.putLong(LAST + name, now);
        int count = data.getInt(COUNT + name) + 1;
        data.putInt(COUNT + name, count >= every ? 0 : count);
        return count >= every;
    }

    /** 이 터렛이 쓸 수 있는 강화 단계 */
    public static int stage(ServerLevel level, LivingEntity shooter, ShotKind kind) {
        Entity turret = turretOf(level, shooter);
        if (Rules.isUpgradedNight(turret)) return Math.max(ShotUpgrades.ENHANCED, ShotUpgrades.level(turret, kind.upgrade));
        if (turret instanceof AbstractTurretEntity t && t.getTurretLevel() < CombatConfig.MIN_TURRET_LEVEL.get()) return ShotUpgrades.BASE;
        return ShotUpgrades.level(turret, kind.upgrade);
    }

    /** 수호 골렘이 쏜 것은 골렘을 부른 터렛의 것으로 칩니다. */
    public static Entity turretOf(ServerLevel level, Entity shooter) {
        CompoundTag data = shooter.getPersistentData();
        if (data.hasUUID(GolemTurretEntity.KEY_OWNER)) {
            Entity turret = level.getEntity(data.getUUID(GolemTurretEntity.KEY_OWNER));
            if (turret != null) return turret;
        }
        return shooter;
    }

    // 관통이나 아군 통과로 취소된 충돌은 세지 않도록 가장 늦게 봅니다
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onImpact(ProjectileImpactEvent event) {
        Projectile shot = event.getProjectile();
        HitResult hit = event.getRayTraceResult();
        if (!(shot.level() instanceof ServerLevel level) || hit.getType() == HitResult.Type.MISS) return;
        ShotKind kind = ShotKind.of(shot);
        if (kind == null) return;
        CompoundTag data = shot.getPersistentData();
        Entity victim = hit instanceof EntityHitResult entityHit ? entityHit.getEntity() : null;
        // 조합 공격이 터지면 그 발의 강화 효과는 조합이 대신합니다
        if (victim instanceof LivingEntity body && Combos.onTouch(level, kind, body, shot.getDeltaMovement(), shot.getOwner())) data.remove(STAGE);
        int stage = data.getInt(STAGE);
        if (stage <= ShotUpgrades.BASE) return;
        if (victim != null && kind != ShotKind.HEART && !(kind.isEnemy() ? Foes.isAlly(victim) : Foes.isEnemy(victim))) return;
        data.remove(STAGE);
        Fields.open(level, kind, stage, victim != null ? victim.position() : hit.getLocation(), victim, shot.getDeltaMovement(), shot.getOwner());
    }

    /** 관통하는 삼지창과 벽을 뚫는 화살은 처음 다치게 한 순간에 부릅니다. */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        Entity direct = event.getSource().getDirectEntity();
        if (direct == null) return;
        ShotKind kind = ShotKind.of(direct);
        if (kind == null) {
            Combos.onMelee(level, direct, victim);
            return;
        }
        if (Combos.onTouch(level, kind, victim, direct.getDeltaMovement(), event.getSource().getEntity())) direct.getPersistentData().remove(STAGE);
        if (!direct.getPersistentData().contains(STAGE)) return;
        int stage = direct.getPersistentData().getInt(STAGE);
        direct.getPersistentData().remove(STAGE);
        Vec3 motion = direct.getDeltaMovement();
        Fields.open(level, kind, stage, victim.position(), victim, motion, event.getSource().getEntity());
    }
}
