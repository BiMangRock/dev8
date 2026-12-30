package changmin.changmin_villager_turret.combat.carry;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.CombatConfig;
import changmin.changmin_villager_turret.combat.ShotEvents;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.roulette.effect.Rules;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.pathfinder.BlockPathTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * 캐리 모드: 일정 레벨이 된 터렛이 제자리 둘레를 돌아다니며 싸웁니다.
 * 켜짐과 제자리는 터렛의 저장 데이터에 남습니다. 모두 서버에서만 부릅니다.
 *
 * 상점이나 업그레이드 창에서 쓸 것: {@link #isUnlocked}, {@link #isOn}, {@link #setOn}, {@link #range}, {@link #unlockLevel}
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class CarryMode {

    private static final String ON = "cvt_combat_carry";
    private static final String HOME = "cvt_combat_carry_home";
    private static final String RALLY = "cvt_combat_carry_rally";

    private CarryMode() {}

    // ───────────────────── 켜고 끄기 ─────────────────────

    /** 캐리 모드가 열리는 레벨. 자원 수확 주민은 레벨이 5까지라 따로 정합니다. */
    public static int unlockLevel(Entity turret) {
        return turret instanceof AbstractResourceVillagerEntity ? CombatConfig.CARRY_RESOURCE_LEVEL.get() : CombatConfig.CARRY_LEVEL.get();
    }

    public static boolean isUnlocked(Entity turret) {
        return turret instanceof CarryUnit && (level(turret) >= unlockLevel(turret) || Rules.carriesAll(turret));
    }

    /** 이동(true)인지 고정(false)인지 */
    public static boolean isOn(Entity turret) {
        return turret.getPersistentData().getBoolean(ON) && isUnlocked(turret);
    }

    /** 이동과 고정을 바꿉니다. 켠 자리가 제자리가 되고, 끄면 제자리로 돌아가 섭니다. 아직 열리지 않았으면 false */
    public static boolean setOn(Entity turret, boolean on) {
        if (on && !isUnlocked(turret)) return false;
        if (on && !isOn(turret)) setHome(turret, turret.position());
        turret.getPersistentData().putBoolean(ON, on);
        if (!on) turret.getPersistentData().remove(RALLY);
        return true;
    }

    /** 제자리에서 갈 수 있는 거리(블록) */
    public static double range(Entity turret) {
        int extra = Math.max(0, level(turret) - unlockLevel(turret));
        return Math.min(CombatConfig.CARRY_MAX_RANGE.get(), CombatConfig.CARRY_RANGE.get() + extra);
    }

    private static int level(Entity turret) {
        return turret instanceof AbstractTurretEntity t ? t.getTurretLevel()
                : turret instanceof AbstractResourceVillagerEntity r ? r.getTurretLevel() : 0;
    }

    // ───────────────────── 자리 ─────────────────────

    private static void setHome(Entity turret, Vec3 at) {
        CompoundTag home = new CompoundTag();
        home.putDouble("x", at.x);
        home.putDouble("y", at.y);
        home.putDouble("z", at.z);
        // 회수했다가 다시 놓으면 고유 번호가 바뀌므로 새 자리를 제자리로 잡을 수 있습니다
        home.putUUID("turret", turret.getUUID());
        turret.getPersistentData().put(HOME, home);
    }

    /** 제자리. 캐리 모드를 켠 적이 없으면 null */
    @Nullable
    static Vec3 home(Entity turret) {
        CompoundTag home = turret.getPersistentData().getCompound(HOME);
        return home.hasUUID("turret") ? new Vec3(home.getDouble("x"), home.getDouble("y"), home.getDouble("z")) : null;
    }

    /** 지금 지킬 자리: 깃발이 부르면 깃발, 아니면 제자리 */
    static Vec3 post(Entity turret) {
        CompoundTag data = turret.getPersistentData();
        if (data.contains(RALLY)) return Vec3.atBottomCenterOf(BlockPos.of(data.getLong(RALLY)));
        Vec3 home = home(turret);
        return home == null ? turret.position() : home;
    }

    static boolean isRallied(Entity turret) {
        return turret.getPersistentData().contains(RALLY);
    }

    static boolean rally(PathfinderMob turret, BlockPos pos) {
        Vec3 home = home(turret);
        if (!isOn(turret) || home == null) return false;
        // 깃발은 제자리에서 갈 수 있는 거리의 두 배까지 따라갑니다
        double reach = range(turret) * 2.0D;
        if (home.distanceToSqr(Vec3.atBottomCenterOf(pos)) > reach * reach) return false;
        turret.getPersistentData().putLong(RALLY, pos.asLong());
        return true;
    }

    static void stopRally(PathfinderMob turret) {
        turret.getPersistentData().remove(RALLY);
    }

    // ───────────────────── 터렛에 붙이기 ─────────────────────

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel) || !(event.getEntity() instanceof CarryUnit) || !(event.getEntity() instanceof PathfinderMob turret)) return;
        CarryMotion.Gait gait = CarryMotion.gait(turret);
        if (gait == null) return;
        CompoundTag home = turret.getPersistentData().getCompound(HOME);
        if (home.hasUUID("turret") && !home.getUUID("turret").equals(turret.getUUID())) {
            setHome(turret, turret.position());
            turret.getPersistentData().remove(RALLY);
        }
        turret.setPathfindingMalus(BlockPathTypes.WATER, -1.0F);
        turret.setPathfindingMalus(BlockPathTypes.DANGER_FIRE, -1.0F);
        turret.setPathfindingMalus(BlockPathTypes.DAMAGE_FIRE, -1.0F);
        turret.goalSelector.addGoal(0, new CarryGoal(turret, gait));
    }

    /** 걸을 수 있게 하거나 제자리에 박습니다. */
    static void setWalking(PathfinderMob turret, boolean walking) {
        var speed = turret.getAttribute(Attributes.MOVEMENT_SPEED);
        double value = walking ? 1.0D : 0.0D;
        if (speed != null && speed.getBaseValue() != value) speed.setBaseValue(value);
    }

    /** 이동 모드는 고정보다 조금 약합니다. */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker == null || !(attacker.level() instanceof ServerLevel level)) return;
        if (ShotEvents.turretOf(level, attacker) instanceof CarryUnit unit && isOn((Entity) unit)) {
            event.setAmount(event.getAmount() * CombatConfig.CARRY_DAMAGE.get().floatValue());
        }
    }
}
