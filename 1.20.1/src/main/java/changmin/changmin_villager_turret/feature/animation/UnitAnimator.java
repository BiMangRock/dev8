package changmin.changmin_villager_turret.feature.animation;

import software.bernie.geckolib.core.animation.Animation;
import changmin.changmin_villager_turret.combat.carry.CarryMotion;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

import javax.annotation.Nullable;
import java.util.List;

/**
 * 터렛과 소환수의 동작을 맞춰 주는 부품.
 *
 * 서버: 동작을 시작시키고, 놓는 순간(release)까지 틱을 셉니다. 그래서 화살은 활을 놓는 순간에 나갑니다.
 * 클라이언트: 서버가 보낸 동작 번호·속도·시작 시각을 받아 재생하고, 없으면 기본 동작을 돌립니다.
 *
 * 전달 값 한 칸(int)의 구성: 번호 4비트 | 속도 7비트(1/8배 단위) | 시작한 게임 시각 21비트
 */
public final class UnitAnimator {

    /** 동작이 바뀔 때 자세를 잇는 시간(틱). 놓는 순간 계산에도 들어갑니다. */
    public static final int TRANSITION_TICKS = 3;

    private static final int SPEED_STEPS = 8;
    private static final int TIME_MASK = (1 << 21) - 1;
    /** 이만큼 늦게 받은 동작은 이미 지난 것으로 보고 틀지 않습니다. (멀리서 다가온 플레이어) */
    private static final int LATE_LIMIT = 10;

    private final LivingEntity entity;
    private final AnimatedUnit unit;
    private final EntityDataAccessor<Integer> slot;
    private final AnimatableInstanceCache factory;

    // 서버
    @Nullable
    private UnitAction windup;
    private int windupTicks;
    private long busyUntil;

    // 클라이언트
    private int seen;
    @Nullable
    private UnitAction shown;
    private double shownSpeed;
    private long shownUntil;
    private boolean restart;
    @Nullable
    private UnitAction idle;
    private long idleUntil;

    public <T extends LivingEntity & AnimatedUnit> UnitAnimator(T entity, EntityDataAccessor<Integer> slot) {
        this.entity = entity;
        this.unit = entity;
        this.slot = slot;
        // 기본 방식은 번호를 무시하고 기록을 하나만 둡니다. 모습마다 따로 둘 수 있게 번호로 나누는 방식(true)을 씁니다.
        this.factory = GeckoLibUtil.createInstanceCache(entity, true);
    }

    AnimatableInstanceCache factory() {
        return this.factory;
    }

    // ───────────────────── 서버 ─────────────────────

    /** 매 틱 한 번, 공격 판단보다 먼저 부릅니다. 놓는 순간을 아무도 쓰지 않았으면(적이 사라짐) 취소합니다. */
    public void tickServer() {
        if (this.windup == null) return;
        if (this.windupTicks > 0) {
            this.windupTicks--;
        } else {
            this.windup = null;
        }
    }

    /** 동작을 바로 재생합니다. */
    public void play(UnitAction action, double speed) {
        int steps = speedSteps(speed);
        long now = this.entity.level().getGameTime();
        int index = CarryMotion.actions(this.entity, this.unit.animationSet()).indexOf(action) + 1;
        this.entity.getEntityData().set(this.slot, index << 28 | steps << 21 | (int) (now & TIME_MASK));
        this.busyUntil = now + ticks(action.seconds(), steps);
    }

    public void play(UnitAction action) {
        play(action, 1.0D);
    }

    /** 공격 준비 중이 아니고 다른 동작도 없을 때만 재생합니다. (맞음 등 덜 중요한 동작) */
    public void playIfFree(UnitAction action) {
        if (this.windup == null && this.entity.level().getGameTime() >= this.busyUntil) play(action);
    }

    public boolean isWindingUp() {
        return this.windup != null;
    }

    public boolean isWindingUp(UnitAction action) {
        return this.windup == action;
    }

    /** 준비 동작을 시작합니다. */
    public void begin(UnitAction action, double speed) {
        play(action, speed);
        this.windup = action;
        this.windupTicks = ticks(action.releaseSeconds(), speedSteps(speed));
    }

    /** 준비 동작이 놓는 순간에 닿았으면 한 번만 true */
    public boolean released(UnitAction action) {
        if (this.windup != action || this.windupTicks > 0) return false;
        this.windup = null;
        return true;
    }

    /**
     * 쿨타임마다 반복하는 공격. 쿨타임이 끝나는 때에 놓도록 미리 준비 동작을 시작하므로 공격 속도는 그대로입니다.
     * 쿨타임이 동작보다 짧으면 동작을 빨리 돌립니다.
     *
     * @param cooldown     남은 쿨타임(틱)
     * @param fullCooldown 전체 쿨타임(틱)
     * @return 지금이 놓는 순간이면 true
     */
    public boolean attack(UnitAction action, int cooldown, int fullCooldown) {
        if (changmin.changmin_villager_turret.potions.TurretPotions.isDrinking(this.entity)) {
            this.windup = null;
            return false;
        }
        if (released(action)) return true;
        if (this.windup == null) {
            double speed = speedFor(action, fullCooldown);
            if (cooldown <= leadTicks(action, fullCooldown)) begin(action, speed);
        }
        return false;
    }

    /** 동작이 이 시간 안에 끝나려면 필요한 속도 (느리게 하지는 않음) */
    public static double speedFor(UnitAction action, int withinTicks) {
        return Math.max(1.0D, (TRANSITION_TICKS + action.seconds() * 20.0D) / Math.max(1, withinTicks));
    }

    /** 놓는 순간보다 몇 틱 먼저 준비를 시작해야 하는지 */
    public static int leadTicks(UnitAction action, int withinTicks) {
        return ticks(action.releaseSeconds(), speedSteps(speedFor(action, withinTicks)));
    }

    private static int speedSteps(double speed) {
        return Math.max(1, Math.min(127, (int) Math.ceil(speed * SPEED_STEPS)));
    }

    private static int ticks(double seconds, int steps) {
        return (int) Math.round((TRANSITION_TICKS + seconds * 20.0D) * SPEED_STEPS / steps);
    }

    // ───────────────────── 클라이언트 ─────────────────────

    /** 지금 한 번짜리 동작을 재생하는 중인지 */
    public boolean isShowingAction() {
        return this.shown != null;
    }

    PlayState animate(AnimationController<? extends GeoAnimatable> controller) {
        if (this.entity.isDeadOrDying() && this.unit.hasDeathAnimation()) {
            this.shown = null;
            return show(controller, "death", 1.0D, false);
        }
        long now = this.entity.level().getGameTime();
        receive(now);
        if (this.shown != null && (now >= this.shownUntil || CarryMotion.interrupts(this.entity, this.shown) || changmin.changmin_villager_turret.potions.TurretPotions.isDrinking(this.entity))) this.shown = null;
        if (this.shown != null) {
            this.idle = null;
            if (this.restart) {
                controller.forceAnimationReset();
                this.restart = false;
            }
            return show(controller, this.shown.animation(), this.shownSpeed, false);
        }
        CarryMotion.Step step = CarryMotion.step(this.entity);
        if (step != null) return show(controller, step.animation(), step.speed(), true);
        String base = this.unit.baseAnimation();
        return show(controller, base.equals("idle") ? idleAnimation(now) : base, this.unit.baseSpeed(), true);
    }

    private void receive(long now) {
        int value = this.entity.getEntityData().get(this.slot);
        if (value == this.seen) return;
        this.seen = value;
        List<UnitAction> actions = CarryMotion.actions(this.entity, this.unit.animationSet());
        int index = (value >>> 28) - 1;
        if (index < 0 || index >= actions.size()) return;
        int late = (int) (now - (value & TIME_MASK)) & TIME_MASK;
        if (late > LATE_LIMIT && late < TIME_MASK - LATE_LIMIT) return;
        int steps = value >>> 21 & 127;
        UnitAction action = actions.get(index);
        this.shown = CarryMotion.whileMoving(this.entity, action);
        // 걸으며 하는 동작은 놓는 순간이 다를 수 있으니, 서버가 세는 순간에 맞도록 속도를 바꿉니다
        if (this.shown != action) steps = Math.max(1, (int) Math.round(steps * this.shown.releaseSeconds() / action.releaseSeconds()));
        this.shownSpeed = steps / (double) SPEED_STEPS;
        // 끝 자세가 풀리기 전에 기본 동작으로 넘어가도록 한 틱 일찍 끝냅니다
        this.shownUntil = now + ticks(this.shown.seconds(), steps) - 1;
        this.restart = true;
    }

    /** 한가할 때는 기본 동작을 몇 번 돌리다가 다른 쉬는 동작을 한 번 섞습니다. */
    private String idleAnimation(long now) {
        List<UnitAction> extra = this.unit.animationSet().idles();
        boolean calm = !(this.entity instanceof net.minecraft.world.entity.Mob mob && mob.isAggressive());
        if (extra.isEmpty() || !calm) {
            this.idle = null;
            this.idleUntil = now + 80;
            return "idle";
        }
        if (now >= this.idleUntil) {
            if (this.idle == null && this.idleUntil > 0) {
                this.idle = extra.get(this.entity.getRandom().nextInt(extra.size()));
                this.idleUntil = now + ticks(this.idle.seconds(), SPEED_STEPS) - 1;
            } else {
                this.idle = null;
                this.idleUntil = now + 80L * (2 + this.entity.getRandom().nextInt(3));
            }
        }
        return this.idle == null ? "idle" : this.idle.animation();
    }

    private static PlayState show(AnimationController<? extends GeoAnimatable> controller, String name, double speed, boolean loop) {
        controller.setAnimationSpeed(speed);
        controller.setAnimation(RawAnimation.begin().then(name,
                loop ? Animation.LoopType.LOOP : Animation.LoopType.HOLD_ON_LAST_FRAME));
        return PlayState.CONTINUE;
    }
}
