package changmin.changmin_villager_turret.mounts;

import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * 영웅 한 명의 탈것. 따로 돌아다니는 엔티티가 아니라 영웅의 일부여서, 타면 영웅의 몸 크기와 속도가 바뀌고 그림만 함께 그려집니다.
 * 그래서 저장하고 다시 열거나 순간이동해도 탈것만 남거나 둘로 늘어나지 않습니다.
 *
 * 전달 값 한 칸(int)의 구성: 상태 2비트 | 시작한 게임 시각 28비트
 */
public final class HeroMount {

    public enum State { NONE, APPEAR, RIDE, RAM }

    private static final UUID SPEED_ID = UUID.fromString("6b0c6a53-9a0b-4a35-9b43-7f1f0c2f5a11");
    private static final EntityDimensions SIZE = EntityDimensions.scalable(1.3F, 2.75F);
    private static final float EYES = 1.5F;
    private static final float STEP = 1.0F;
    private static final int TIME_BITS = 28;
    private static final int TIME_MASK = (1 << TIME_BITS) - 1;

    /** 이 속도(블록/초)보다 느리면 서 있고, 빠르면 달립니다. */
    private static final double STILL = 0.25D;
    private static final double RUN = 2.4D;

    private static final double RAM_NEAR = 2.0D;
    private static final double RAM_FAR = 7.0D;
    private static final double RAM_REACH = 2.2D;
    /** 닿기 전 이만큼의 틱 동안 앞으로 튀어 나갑니다. */
    private static final int DASH_TICKS = 7;
    private static final double DASH_SPEED = 0.7D;

    private static final int STUCK_CHECKS = 3;
    private static final int REST_TICKS = 200;

    private final PathfinderMob hero;
    private final MountedHero rider;
    private final EntityDataAccessor<Integer> slot;
    public final MountKind kind;

    // 서버
    private int stateTicks;
    private int restTicks = 20;
    private int ramCooldown = 60;
    private Vec3 ramDirection = Vec3.ZERO;
    private double dash;
    @Nullable
    private LivingEntity ramTarget;
    private Vec3 lastSpot = Vec3.ZERO;
    private int stuck;

    // 클라이언트: 순간 속도는 튀므로 부드럽게 이어 붙인 값
    private double pace;
    private boolean running;

    public <T extends PathfinderMob & MountedHero> HeroMount(T hero, EntityDataAccessor<Integer> slot, MountKind kind) {
        this.hero = hero;
        this.rider = hero;
        this.slot = slot;
        this.kind = kind;
    }

    // ───────────────────── 상태 ─────────────────────

    public State state() {
        return State.values()[this.hero.getEntityData().get(this.slot) >>> TIME_BITS & 3];
    }

    public boolean isMounted() {
        return state() != State.NONE;
    }

    public boolean isRamming() {
        return state() == State.RAM;
    }

    /** 지금 상태가 시작된 뒤 지난 틱 */
    public int elapsed() {
        return (int) this.hero.level().getGameTime() - this.hero.getEntityData().get(this.slot) & TIME_MASK;
    }

    private void set(State state) {
        this.hero.getEntityData().set(this.slot, state.ordinal() << TIME_BITS | (int) this.hero.level().getGameTime() & TIME_MASK);
        this.stateTicks = 0;
    }

    // ───────────────────── 영웅의 몸 ─────────────────────

    public EntityDimensions size(EntityDimensions onFoot) {
        return isMounted() ? SIZE : onFoot;
    }

    public float eyeHeight(float onFoot) {
        return isMounted() ? this.kind.rise + EYES : onFoot;
    }

    /** 타서 높아진 만큼. 손에서 나가는 투사체의 자리를 올릴 때 씁니다. */
    public float rise() {
        return isMounted() ? this.kind.rise : 0.0F;
    }

    /** 전달 값이 바뀌면 서버와 화면 양쪽에서 부릅니다. */
    public void onSynced() {
        this.hero.refreshDimensions();
        this.hero.setMaxUpStep(isMounted() ? STEP : 0.6F);
    }

    /** 영웅이 계속 도는 동작. 타고 있지 않으면 null */
    @Nullable
    public String riderAnimation() {
        if (!isMounted()) return null;
        double speed = speed();
        return speed < STILL ? "ride_idle" : isRunning() ? "ride_run" : "ride_walk";
    }

    // ───────────────────── 서버 ─────────────────────

    /** 영웅의 aiStep 끝에서 매 틱 부릅니다. */
    public void tickServer() {
        if (this.ramCooldown > 0) this.ramCooldown--;
        this.stateTicks++;
        switch (state()) {
            case NONE -> {
                if (--this.restTicks <= 0) {
                    this.restTicks = 20;
                    if (canMount()) mount();
                }
            }
            case APPEAR -> {
                this.hero.getNavigation().stop();
                if (this.stateTicks >= MountKind.APPEAR_SECONDS * 20.0D) set(State.RIDE);
            }
            case RIDE -> {
                if (!fits()) {
                    dismount();
                } else if (this.ramCooldown <= 0 && this.hero.tickCount % 5 == 0) {
                    tryRam();
                }
            }
            case RAM -> tickRam();
        }
    }

    private boolean canMount() {
        return this.rider.getHeroLevel() >= MountsConfig.MOUNT_LEVEL.get() && this.hero.isAlive() && !this.hero.isPassenger()
                && !this.hero.isInWaterOrBubble() && this.hero.onGround() && !this.rider.isCasting()
                && this.hero.level().noCollision(this.hero, SIZE.makeBoundingBox(this.hero.position()).deflate(1.0E-3D));
    }

    private void mount() {
        set(State.APPEAR);
        AttributeInstance speed = this.hero.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && speed.getModifier(SPEED_ID) == null) {
            speed.addTransientModifier(new AttributeModifier(SPEED_ID, "Hero Mount", MountsConfig.MOUNT_SPEED.get() - 1.0D, AttributeModifier.Operation.MULTIPLY_BASE));
        }
        this.lastSpot = this.hero.position();
        this.stuck = 0;
        boolean stag = this.kind == MountKind.WHITE_STAG;
        burst(stag ? ParticleTypes.END_ROD : ParticleTypes.FLAME, 30, this.hero.position().add(0.0D, 0.9D, 0.0D), 0.7D);
        sound(stag ? SoundEvents.AMETHYST_BLOCK_CHIME : SoundEvents.FIRECHARGE_USE, 1.0F, stag ? 0.9F : 0.8F);
        sound(stag ? SoundEvents.HORSE_ARMOR : SoundEvents.HORSE_ANGRY, 0.7F, stag ? 1.3F : 0.9F);
    }

    public void dismount() {
        if (!isMounted()) return;
        set(State.NONE);
        this.restTicks = REST_TICKS;
        AttributeInstance speed = this.hero.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SPEED_ID);
        burst(ParticleTypes.POOF, 14, this.hero.position().add(0.0D, 0.7D, 0.0D), 0.6D);
    }

    /** 배나 광차에 타거나, 벽에 끼거나, 좁은 길에서 3초 동안 나아가지 못하면 잠깐 내려서 걷습니다. */
    private boolean fits() {
        if (this.hero.isPassenger() || this.hero.isInWall()) return false;
        if (this.stateTicks % 20 != 0) return true;
        Vec3 spot = this.hero.position();
        boolean trying = !this.hero.getNavigation().isDone() && !this.rider.isCasting();
        this.stuck = trying && spot.distanceToSqr(this.lastSpot) < 0.1D ? this.stuck + 1 : 0;
        this.lastSpot = spot;
        return this.stuck < STUCK_CHECKS;
    }

    private void tryRam() {
        LivingEntity target = this.hero.getTarget();
        if (target == null || !Foes.isEnemy(target) || this.rider.isCasting() || !this.hero.onGround()) return;
        Vec3 gap = target.position().subtract(this.hero.position());
        double distance = gap.horizontalDistance();
        if (distance < RAM_NEAR || distance > RAM_FAR || Math.abs(gap.y) > 1.5D || !this.hero.hasLineOfSight(target)) return;
        this.ramDirection = new Vec3(gap.x, 0.0D, gap.z).normalize();
        double length = distance - 1.0D;
        if (!isPathOpen(length)) return;
        this.ramTarget = target;
        this.ramCooldown = MountsConfig.RAM_SECONDS.get() * 20;
        set(State.RAM);
        this.rider.getAnimator().begin(this.kind.ram, 1.0D);
        sound(this.kind == MountKind.WHITE_STAG ? SoundEvents.HORSE_BREATHE : SoundEvents.HORSE_ANGRY, 1.0F, 1.1F);
    }

    /** 가는 길에 낭떠러지나 용암, 물이 있으면 들이받지 않습니다. */
    private boolean isPathOpen(double length) {
        Level level = this.hero.level();
        for (double d = 1.0D; d <= length + 1.0D; d += 1.0D) {
            BlockPos feet = BlockPos.containing(this.hero.position().add(this.ramDirection.scale(d)).add(0.0D, 0.2D, 0.0D));
            boolean floor = false;
            for (int down = 0; down <= 2 && !floor; down++) {
                BlockPos pos = feet.below(down);
                if (!level.getFluidState(pos).isEmpty()) return false;
                floor = !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
            }
            if (!floor) return false;
        }
        return true;
    }

    private void tickRam() {
        int hit = UnitAnimator.TRANSITION_TICKS + (int) Math.round(this.kind.ram.releaseSeconds() * 20.0D);
        this.hero.getNavigation().stop();
        if (this.stateTicks <= hit) {
            // 튀어 나가기 전까지는 적을 따라 방향을 고칩니다.
            if (this.stateTicks <= hit - DASH_TICKS && this.ramTarget != null && this.ramTarget.isAlive()) {
                Vec3 gap = this.ramTarget.position().subtract(this.hero.position());
                if (gap.horizontalDistanceSqr() > 0.01D) this.ramDirection = new Vec3(gap.x, 0.0D, gap.z).normalize();
                this.dash = Mth.clamp((gap.horizontalDistance() - 1.4D) / DASH_TICKS, 0.05D, DASH_SPEED);
            }
            face();
            if (this.stateTicks > hit - DASH_TICKS) push(this.dash);
            if (this.stateTicks == hit) impact();
        }
        if (this.stateTicks >= UnitAnimator.TRANSITION_TICKS + MountKind.RAM_SECONDS * 20.0D) {
            this.ramTarget = null;
            set(State.RIDE);
        }
    }

    private void face() {
        float yaw = (float) (Mth.atan2(this.ramDirection.z, this.ramDirection.x) * Mth.RAD_TO_DEG) - 90.0F;
        this.hero.setYRot(Mth.approachDegrees(this.hero.getYRot(), yaw, 30.0F));
        this.hero.yBodyRot = this.hero.getYRot();
        this.hero.yHeadRot = this.hero.getYRot();
    }

    private void push(double speed) {
        this.hero.setDeltaMovement(this.ramDirection.x * speed, this.hero.getDeltaMovement().y, this.ramDirection.z * speed);
    }

    private void impact() {
        Vec3 front = this.hero.position().add(this.ramDirection.scale(1.4D));
        int hits = 0;
        for (LivingEntity victim : Foes.around(this.hero.level(), front, RAM_REACH, 3.0D, true)) {
            if (!Foes.hurt(victim, this.hero, this.hero, MountsConfig.RAM_DAMAGE.get())) continue;
            hits++;
            if (this.kind == MountKind.FLAME_HORSE) victim.setSecondsOnFire(3);
            if (!Foes.isBoss(victim)) Foes.fling(victim, this.hero.position(), 0.9D, 0.42D);
        }
        if (hits == 0) return;
        Vec3 spot = front.add(0.0D, 1.0D, 0.0D);
        burst(this.kind == MountKind.WHITE_STAG ? ParticleTypes.END_ROD : ParticleTypes.FLAME, 16, spot, 0.35D);
        burst(ParticleTypes.CRIT, 12, spot, 0.4D);
        sound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.0F, 0.8F);
        this.rider.onRamHit(hits);
    }

    private void burst(ParticleOptions particle, int count, Vec3 at, double spread) {
        if (this.hero.level() instanceof ServerLevel level) level.sendParticles(particle, at.x, at.y, at.z, count, spread, spread * 0.7D, spread, 0.04D);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.hero.playSound(sound, volume, pitch);
    }

    // ───────────────────── 화면 ─────────────────────

    /** 화면 쪽에서 매 틱 부릅니다. */
    public void tickClient() {
        double now = Math.hypot(this.hero.getX() - this.hero.xo, this.hero.getZ() - this.hero.zo) * 20.0D;
        this.pace += (Math.min(now, 12.0D) - this.pace) * 0.35D;
        this.running = this.running ? this.pace > RUN * 0.8D : this.pace > RUN;
    }

    /** 움직이는 속도(블록/초) */
    public double speed() {
        return this.pace;
    }

    public boolean isRunning() {
        return this.running;
    }

    public boolean isStill() {
        return this.pace < STILL;
    }
}
