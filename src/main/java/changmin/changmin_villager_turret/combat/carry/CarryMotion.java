package changmin.changmin_villager_turret.combat.carry;

import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 캐리 모드의 걸음. 속도(블록/초)는 도안의 걸음에서 잰 값이고, 이 속도로 움직여야 발이 미끄러지지 않습니다.
 * 다른 속도로 움직이면 동작을 그 비율만큼 빠르거나 느리게 돌립니다.
 */
public final class CarryMotion {

    /** 이보다 느리면 서 있는 것으로 봅니다(블록/초). */
    private static final double STILL = 0.25D;

    static final UnitAction RAM = new UnitAction("ram", 0.9D);
    static final UnitAction ADVANCE = new UnitAction("advance", 1.92D, 0.55D);
    static final UnitAction SWING = new UnitAction("swing", 2.0D, 1.0D);

    /** 한 가지 걸음 */
    public record Step(String animation, double speed) {}

    /** 걸으면서 쏘는 동작. speed는 그때의 이동 속도 */
    public record Moving(UnitAction action, double speed) {}

    /** 한 종류의 터렛이 움직이는 방식 */
    static final class Gait {
        final Step walk;
        final Step run;
        /** 달리기보다 빠른 돌진. 없으면 null */
        @Nullable
        Step charge;
        final CarryRole role;
        /** 적과 두려는 거리(블록) */
        final double distance;
        /** 멈춰서 둘러보기, 제자리에 돌아와 자세 잡기 */
        UnitAction scout;
        UnitAction settle;
        /** 제자리에서 쏘는 동작의 이름 → 걸으며 쏘는 동작 */
        final Map<String, Moving> forward = new HashMap<>();
        final Map<String, Moving> backward = new HashMap<>();
        final List<UnitAction> extra = new ArrayList<>();
        private List<UnitAction> all;

        Gait(CarryRole role, double distance, Step walk, Step run) {
            this.role = role;
            this.distance = distance;
            this.walk = walk;
            this.run = run;
        }

        Gait stops(String scout, double scoutSeconds, String settle, double settleSeconds) {
            this.scout = new UnitAction(scout, scoutSeconds);
            this.settle = new UnitAction(settle, settleSeconds);
            this.extra.add(this.scout);
            this.extra.add(this.settle);
            return this;
        }

        Gait extra(UnitAction... actions) {
            this.extra.addAll(List.of(actions));
            return this;
        }

        Gait charge(String animation, double speed) {
            this.charge = new Step(animation, speed);
            return this;
        }

        /** 걸으며 쏘기: 원래 동작, 앞으로 갈 때, 뒤로 갈 때 */
        Gait shoot(String standing, Moving forward, Moving backward) {
            this.forward.put(standing, forward);
            this.backward.put(standing, backward);
            return this;
        }
    }

    private static final Map<String, Gait> GAITS = new HashMap<>();

    private static Step step(String name, double speed) {
        return new Step(name, speed);
    }

    private static Moving moving(String name, double seconds, double release, double speed) {
        return new Moving(new UnitAction(name, seconds, release), speed);
    }

    static {
        GAITS.put("villager_turret", new Gait(CarryRole.RANGED, 8.0D, step("walk", 1.25D), step("run", 3.5D))
                .stops("scout", 4.0D, "settle", 1.8D)
                .shoot("shoot", moving("moveshoot", 3.2D, 2.15D, 1.0D), moving("backshoot", 3.2D, 2.15D, 1.25D)));
        Moving runThrow = moving("run_throw", 3.0D, 0.9D, 3.84D);
        GAITS.put("trident_turret", new Gait(CarryRole.RANGED, 7.0D, step("walk", 1.5D), step("run", 3.84D))
                .stops("scout", 4.0D, "settle", 2.2D).shoot("throw", runThrow, runThrow));
        GAITS.put("tanker_turret", new Gait(CarryRole.TANK, 1.6D, step("walk", 0.95D), step("run", 3.0D))
                .charge("charge", 3.86D).stops("scout", 4.0D, "settle", 2.0D).extra(RAM, ADVANCE));
        Moving healWalk = moving("carry_heal_walk", 3.0D, 1.9D, 0.94D);
        GAITS.put("healer_turret", new Gait(CarryRole.HEALER, 7.0D, step("carry_walk", 0.94D), step("carry_run", 3.26D))
                .stops("carry_look", 4.6D, "carry_return", 2.4D).shoot("heal", healWalk, healWalk).shoot("heal_all", healWalk, healWalk));
        GAITS.put("lightning_wizard", new Gait(CarryRole.RANGED, 9.0D, step("carry_walk", 1.56D), step("carry_run", 3.88D))
                .stops("carry_look", 4.0D, "carry_return", 2.5D)
                .shoot("shoot", moving("carry_shoot_walk", 2.5D, 1.7D, 1.25D), moving("carry_shoot_back", 2.5D, 1.7D, 1.13D)));
        GAITS.put("plasma_wizard", new Gait(CarryRole.RANGED, 8.0D, step("walk", 0.94D), step("run", 2.82D))
                .stops("scout", 4.0D, "settle", 2.0D)
                .shoot("shoot", moving("walk_shoot", 2.5D, 1.8D, 0.94D), moving("back_shoot", 2.5D, 1.8D, 0.87D)));
        Moving beeWalk = moving("carry_summon", 3.6D, 1.95D, 0.78D);
        GAITS.put("bee_summoner_turret", new Gait(CarryRole.RANGED, 9.0D, step("walk", 0.78D), step("run", 2.2D))
                .stops("scout", 5.0D, "settle", 2.6D).shoot("summon", beeWalk, beeWalk));
        GAITS.put("iron_golem_turret", new Gait(CarryRole.FIGHTER, 1.8D, step("walk", 1.17D), step("run", 2.32D))
                .stops("look", 5.2D, "settle", 2.3D).extra(SWING));
        Moving snowWalk = moving("carry_summon", 2.88D, 1.68D, 0.59D);
        GAITS.put("snow_golem_turret", new Gait(CarryRole.RANGED, 9.0D, step("carry_walk", 0.59D), step("carry_run", 1.44D))
                .stops("carry_look", 4.6D, "carry_return", 1.8D).shoot("summon", snowWalk, snowWalk));
        GAITS.put("resource_villager", new Gait(CarryRole.WORKER, 6.0D, step("walk", 0.55D), step("run", 1.36D))
                .stops("scan", 4.0D, "settle", 1.9D));
        GAITS.put("resource_villager_easy", new Gait(CarryRole.WORKER, 6.0D, step("walk", 1.5D), step("run", 4.0D))
                .stops("scan", 3.2D, "settle", 2.0D));
    }

    private CarryMotion() {}

    @Nullable
    static Gait gait(LivingEntity entity) {
        if (!(entity instanceof CarryUnit)) return null;
        return GAITS.get(EntityType.getKey(entity.getType()).getPath());
    }

    // ───────────────────── 동작 (UnitAnimator가 부름) ─────────────────────

    /** 도안의 동작 뒤에 캐리 모드에서만 쓰는 동작을 이어 붙인 목록. 순서가 곧 번호입니다. */
    public static List<UnitAction> actions(LivingEntity entity, UnitAnimationSet set) {
        Gait gait = gait(entity);
        if (gait == null) return set.actions();
        if (gait.all == null) {
            List<UnitAction> all = new ArrayList<>(set.actions());
            all.addAll(gait.extra);
            gait.all = List.copyOf(all);
        }
        return gait.all;
    }

    /** 움직이는 중이면 걷거나 달리는 동작, 서 있으면 null */
    @Nullable
    public static Step step(LivingEntity entity) {
        Gait gait = gait(entity);
        double speed = gait == null ? 0.0D : speed(entity);
        if (speed < STILL) return null;
        Step step = speed < (gait.walk.speed() + gait.run.speed()) * 0.5D ? gait.walk
                : gait.charge != null && speed > (gait.run.speed() + gait.charge.speed()) * 0.5D ? gait.charge : gait.run;
        return new Step(step.animation(), Mth.clamp(speed / step.speed(), 0.5D, 1.6D));
    }

    /** 지금 움직이는 중이면 같은 일을 걸으며 하는 동작으로 바꿉니다. */
    public static UnitAction whileMoving(LivingEntity entity, UnitAction action) {
        if (gait(entity) == null || speed(entity) < STILL) return action;
        Moving moving = moving(entity, action, movesBack(entity));
        return moving == null ? action : moving.action();
    }

    @Nullable
    static Moving moving(LivingEntity entity, UnitAction action, boolean back) {
        Gait gait = gait(entity);
        return gait == null ? null : (back ? gait.backward : gait.forward).get(action.animation());
    }

    /** 놓는 순간이 없는 가벼운 동작은 걷기 시작하면 그만둡니다. */
    public static boolean interrupts(LivingEntity entity, UnitAction action) {
        return action.releaseSeconds() == 0.0D && action != RAM && gait(entity) != null && speed(entity) >= STILL;
    }

    /** 걸어가는 동안에는 몸이 가는 쪽을 봅니다. 쏘는 중에는 적을 봅니다. */
    public static boolean faceTravel(Mob mob) {
        if (gait(mob) == null || speed(mob) < STILL) return false;
        if (mob instanceof AnimatedUnit unit && (unit.getAnimator().isShowingAction() || unit.getAnimator().isWindingUp())) return false;
        float yaw = (float) Math.toDegrees(Math.atan2(mob.getZ() - mob.zo, mob.getX() - mob.xo)) - 90.0F;
        mob.yBodyRot = Mth.approachDegrees(mob.yBodyRot, yaw, 20.0F);
        return true;
    }

    private static boolean movesBack(LivingEntity entity) {
        double yaw = Math.toRadians(entity.yHeadRot);
        return -Math.sin(yaw) * (entity.getX() - entity.xo) + Math.cos(yaw) * (entity.getZ() - entity.zo) < 0.0D;
    }

    /** 지금 움직이는 속도(블록/초) */
    static double speed(LivingEntity entity) {
        return Math.hypot(entity.getX() - entity.xo, entity.getZ() - entity.zo) * 20.0D;
    }

    /** 이 속도(블록/초)로 걷게 하는 길찾기 배율. 땅의 마찰과 바닐라의 가속 식을 거꾸로 푼 값입니다. */
    static double modifier(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0D * (1.0D - 0.546D) / 0.98D);
    }
}
