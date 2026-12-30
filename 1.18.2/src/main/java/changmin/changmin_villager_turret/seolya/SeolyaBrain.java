package changmin.changmin_villager_turret.seolya;

import changmin.changmin_villager_turret.api.Ultimate;
import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.combat.Frozen;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 설야가 무엇을 할지 정합니다. 서버에서만 움직입니다. */
final class SeolyaBrain {

    private static final double RUN_SPEED = 4.4D;
    /** 고드름이 1틱에 나는 거리 */
    private static final double FLY = 1.1D;
    /** 고드름이 깨진 뒤 조각이 닿는 틱과 거리 */
    static final int CHIP_TICKS = 3;
    private static final double CHIP_REACH = 3.2D;
    /** 이만큼 던질 때마다 다음 공격이 서리 물결이 됩니다. */
    private static final int THROWS = 3;
    private static final double HAND_REACH = 11.0D;
    /** 손이 솟은 뒤 붙잡는 틱, 움켜쥐는 틱, 얼리는 틱 */
    static final int GRAB_TICK = 6;
    private static final int CLENCH_TICK = 9;
    private static final int FREEZE_TICK = 11;
    /** 첫눈이 시작된 뒤 눈이 닿는 틱, 빙판이 되는 틱 */
    private static final int SNOW_TICK = 34;
    private static final int ICE_TICK = 88;
    static final int FALL_TICKS = 46;
    private static final double BUD_RADIUS = 5.2D;
    private static final double MEND_REACH = 10.0D;
    /** 꽃이 핀 뒤 꽃잎이 터렛을 고치기 시작하는 틱 */
    private static final int MEND_TICK = 27;
    private static final int MEND_PULSES = 5;

    /** 날아가는 고드름이나 조각 하나 */
    private static final class Flying {
        final LivingEntity foe;
        final boolean chip;
        int left;

        Flying(LivingEntity foe, boolean chip, int left) {
            this.foe = foe;
            this.chip = chip;
            this.left = left;
        }
    }

    /** 서리 물결이 닿을 적과 닿는 때 */
    private record Wave(LivingEntity foe, long at) {}

    private final SeolyaEntity hero;

    @Nullable
    private SeolyaMove move;
    private int moveTick;
    private int restTicks;

    private int throwIn;
    private int handIn = 30;
    private int snowIn = 60;
    private int budIn = 60;
    private int winterIn = 100;
    private int thrown;

    @Nullable
    private LivingEntity prey;
    private float yaw;
    private final List<Flying> flying = new ArrayList<>();
    private final List<Wave> waves = new ArrayList<>();
    /** 손이 붙잡는 적과 손이 솟는 때 */
    private final Map<LivingEntity, Long> hands = new LinkedHashMap<>();
    private final Map<LivingEntity, Long> iced = new LinkedHashMap<>();
    private final Map<LivingEntity, Long> fallen = new LinkedHashMap<>();
    private final Map<LivingEntity, Long> cold = new LinkedHashMap<>();
    private final Set<LivingEntity> slipped = new HashSet<>();
    private final List<LivingEntity> mending = new ArrayList<>();
    private long mendAt;

    @Nullable
    private Vec3 snow;
    private long snowAt;
    private long snowEnd;
    @Nullable
    private Vec3 winter;
    private long winterAt;
    private long winterEnd;

    SeolyaBrain(SeolyaEntity hero) {
        this.hero = hero;
    }

    Ultimate ultimate() { return new Ultimate(this.winterIn, SeolyaConfig.WINTER_COOLDOWN.get() * 20, SeolyaConfig.WINTER_LEVEL.get(), "seolya"); }

    boolean isFree() { return this.move == null; }

    /** 동백이 닫혀 있는 동안 */
    boolean isAsleep() {
        return this.move == SeolyaMove.BUD && this.moveTick >= SeolyaMove.tick(0.8D) && this.moveTick < this.move.beatAt(2);
    }

    // ── 매 틱 ──

    void tick(ServerLevel level) {
        this.throwIn--;
        this.handIn--;
        this.snowIn--;
        this.budIn--;
        this.winterIn--;
        LivingEntity target = this.hero.getTarget();
        if (target != null && !target.isAlive()) target = null;
        if (target != null && !this.hero.isRunning() && (this.move == null || this.move.isThrow())) this.hero.getLookControl().setLookAt(target, 40.0F, 40.0F);
        fly(level);
        tickWaves(level);
        tickHands(level);
        tickSnow(level);
        tickMend(level);
        tickWinter(level);
        tickIced();
        if (this.move != null) act(level);
        else if (this.hero.isRunning()) run(level, target);
        else if (--this.restTicks <= 0) choose(level, target);
    }

    private void begin(SeolyaMove move) {
        this.move = move;
        this.moveTick = 0;
        this.hero.getAnimator().play(move.action);
        switch (move) {
            case WINTER -> this.hero.cry();
            case BUD, HURT, DEATH -> {}
            default -> this.hero.shout();
        }
    }

    /** 정해 둔 쪽을 보고 쓰는 기술을 시작하고 화면에 알립니다. */
    private void perform(ServerLevel level, SeolyaMove move, Vec3 way) {
        halt();
        begin(move);
        this.yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
        CompoundTag tag = new CompoundTag();
        tag.putByte("k", (byte) move.ordinal());
        tag.putFloat("y", this.yaw);
        tag.putLong("t", level.getGameTime());
        SeolyaShow.put(tag, "a", this.hero.position());
        this.hero.showSkill(tag);
    }

    private void act(ServerLevel level) {
        int beat = this.move.beat(++this.moveTick);
        if (beat >= 0) release(level, beat);
        if (isAsleep()) this.hero.heal((float) (this.hero.getMaxHealth() * this.hero.budHeal() / (this.move.beatAt(2) - SeolyaMove.tick(0.8D))));
        if (this.moveTick < this.move.ticks()) return;
        if (this.move.isThrow() || this.move == SeolyaMove.FROST) this.throwIn = SeolyaConfig.ICICLE_TICKS.get();
        this.move = null;
        this.restTicks = 2;
    }

    private void release(ServerLevel level, int beat) {
        switch (this.move) {
            case THROW1, THROW2 -> cast(level);
            case FROST -> frost(level);
            case HAND -> raiseHands(level);
            case SNOW -> sound(HeroSounds.SEOLYA_SNOW.get(), 1.4F, 1.0F);
            case BUD -> {
                if (beat == 0) {
                    sound(HeroSounds.SEOLYA_BUD.get(), 1.4F, 1.0F);
                } else if (beat == 1) sound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.8F);
                else bloom(level);
            }
            case WINTER -> spreadWinter(level);
            default -> {}
        }
    }

    // ── 고르기 ──

    private void choose(ServerLevel level, @Nullable LivingEntity target) {
        double away = away();
        if (useSkill(level, target)) return;
        LivingEntity foe = target == null ? null : aim(level, target);
        if (foe != null) {
            if (this.throwIn > 0) return;
            this.prey = foe;
            if (this.thrown >= THROWS && !seen(level, SeolyaConfig.FROST_RADIUS.get()).isEmpty()) {
                this.thrown = 0;
                begin(SeolyaMove.FROST);
            } else begin(this.thrown++ % 2 == 0 ? SeolyaMove.THROW1 : SeolyaMove.THROW2);
        } else if (target != null && canChase(target)) startRunning(target.position());
        else if (target != null ? away > 1.2D : this.hero.heroPost().wander(level, 1)) startRunning(this.hero.heroPost().spot());
    }

    private boolean useSkill(ServerLevel level, @Nullable LivingEntity target) {
        int turretLevel = this.hero.getTurretLevel();
        if (this.budIn <= 0 && turretLevel >= SeolyaConfig.BUD_LEVEL.get() && bud(level)) return true;
        if (target == null) return false;
        if (this.winterIn <= 0 && turretLevel >= SeolyaConfig.WINTER_LEVEL.get() && winter(level)) return true;
        if (this.snowIn <= 0 && turretLevel >= SeolyaConfig.SNOW_LEVEL.get() && this.winter == null && snow(level)) return true;
        return this.handIn <= 0 && hand(level);
    }

    /** 지금 던질 적. 노리던 적이 닿지 않으면 가장 가까운 적 */
    @Nullable
    private LivingEntity aim(ServerLevel level, @Nullable LivingEntity target) {
        if (target != null && canHit(target)) return target;
        return seen(level, this.hero.range()).stream().min(Comparator.comparingDouble(this.hero::distanceToSqr)).orElse(null);
    }

    private boolean canHit(LivingEntity foe) {
        return foe.isAlive() && this.hero.distanceToSqr(foe) <= Mth.square(this.hero.range()) && this.hero.getSensing().hasLineOfSight(foe);
    }

    private List<LivingEntity> seen(ServerLevel level, double radius) {
        List<LivingEntity> foes = foes(level, this.hero.position(), radius);
        foes.removeIf(foe -> !this.hero.getSensing().hasLineOfSight(foe));
        return foes;
    }

    private double away() {
        return this.hero.post().subtract(this.hero.position()).horizontalDistance();
    }

    private boolean canChase(LivingEntity foe) {
        return foe.position().subtract(this.hero.post()).horizontalDistance() < leash() + this.hero.range();
    }

    // ── 고드름 던지기 ──

    private void cast(ServerLevel level) {
        if (this.prey == null || !this.prey.isAlive()) this.prey = aim(level, this.hero.getTarget());
        if (this.prey == null) return;
        int ticks = Math.max(2, (int) Math.ceil(this.hero.distanceTo(this.prey) / FLY));
        this.flying.add(new Flying(this.prey, false, ticks));
        CompoundTag tag = new CompoundTag();
        tag.putInt("i", this.prey.getId());
        tag.putInt("n", ticks);
        tag.putBoolean("r", this.move == SeolyaMove.THROW2);
        tag.putLong("t", level.getGameTime());
        this.hero.showThrow(tag);
        sound(HeroSounds.SEOLYA_ICICLE.get(), 0.9F, 1.0F);
    }

    private void fly(ServerLevel level) {
        List<Flying> landed = new ArrayList<>();
        this.flying.removeIf(shot -> {
            if (--shot.left > 0) return false;
            landed.add(shot);
            return true;
        });
        for (Flying shot : landed) {
            strike(shot.foe, this.hero.icicleDamage() * (shot.chip ? 0.5D : 1.0D), shot.chip ? 0.0D : 0.12D);
            shot.foe.playSound(HeroSounds.SEOLYA_ICICLE_BREAK.get(), shot.chip ? 0.4F : 0.9F, shot.chip ? 1.3F : 1.0F);
            if (!shot.chip) splinter(level, shot.foe);
        }
    }

    /** 깨진 조각이 맞은 적의 뒤쪽으로 부채꼴로 튑니다. */
    private void splinter(ServerLevel level, LivingEntity hit) {
        Vec3 way = flat(hit.position().subtract(this.hero.position()));
        for (LivingEntity foe : foes(level, hit.position(), CHIP_REACH)) {
            if (foe == hit) continue;
            Vec3 to = flat(foe.position().subtract(hit.position()));
            if (to.x * way.x + to.z * way.z > 0.35D) this.flying.add(new Flying(foe, true, CHIP_TICKS));
        }
    }

    // ── 서리 물결 ──

    private void frost(ServerLevel level) {
        Vec3 here = this.hero.position();
        for (LivingEntity foe : foes(level, here, SeolyaConfig.FROST_RADIUS.get())) this.waves.add(new Wave(foe, level.getGameTime() + 1L + Math.round(foe.position().subtract(here).horizontalDistance() * 1.4D)));
        level.broadcastEntityEvent(this.hero, SeolyaEntity.EVENT_FROST);
        sound(HeroSounds.SEOLYA_FROST.get(), 1.2F, 1.0F);
    }

    private void tickWaves(ServerLevel level) {
        List<Wave> now = this.waves.stream().filter(wave -> wave.at <= level.getGameTime()).toList();
        this.waves.removeAll(now);
        for (Wave wave : now) {
            strike(wave.foe, this.hero.frostDamage(), 0.0D);
            slow(wave.foe, SeolyaConfig.FROST_SLOW.get() * 20, Foes.isBoss(wave.foe) ? 1 : 2);
        }
    }

    // ── 검은 얼음 손 ──

    /** 가장 가까운 적부터 하나씩 붙잡습니다. 이미 언 적은 건너뜁니다. */
    private boolean hand(ServerLevel level) {
        List<LivingEntity> near = handTargets(level);
        if (near.isEmpty()) return false;
        this.handIn = SeolyaConfig.HAND_COOLDOWN.get() * 20;
        perform(level, SeolyaMove.HAND, flat(near.get(0).position().subtract(this.hero.position())));
        return true;
    }

    private List<LivingEntity> handTargets(ServerLevel level) {
        List<LivingEntity> near = seen(level, HAND_REACH);
        near.removeIf(foe -> Frozen.isFrozen(foe) || this.fallen.containsKey(foe));
        near.sort(Comparator.comparingDouble(foe -> this.hero.distanceToSqr(foe) - (Foes.isBoss(foe) ? 30.0D : 0.0D)));
        return near.subList(0, Math.min(near.size(), SeolyaConfig.HAND_COUNT.get()));
    }

    private void raiseHands(ServerLevel level) {
        long now = level.getGameTime();
        this.hands.clear();
        for (LivingEntity foe : handTargets(level)) this.hands.put(foe, now + this.hands.size() * 2L);
        this.hero.showHands(SeolyaShow.pack(this.hands));
        sound(HeroSounds.SEOLYA_HAND.get(), 1.4F, 1.0F);
    }

    private void tickHands(ServerLevel level) {
        long now = level.getGameTime();
        for (Iterator<Map.Entry<LivingEntity, Long>> each = this.hands.entrySet().iterator(); each.hasNext(); ) {
            Map.Entry<LivingEntity, Long> entry = each.next();
            LivingEntity foe = entry.getKey();
            long age = now - entry.getValue();
            if (!foe.isAlive() || age > FREEZE_TICK) {
                each.remove();
                continue;
            }
            if (age < GRAB_TICK) continue;
            pin(foe);
            if (age == CLENCH_TICK) {
                strike(foe, this.hero.handDamage(), 0.0D);
                foe.playSound(HeroSounds.SEOLYA_CLENCH.get(), 1.2F, 1.0F);
            }
            if (age == FREEZE_TICK && foe.isAlive()) freeze(level, foe, SeolyaConfig.HAND_FREEZE.get());
        }
    }

    // ── 첫눈 ──

    /** 적이 셋 이상 모였거나 보스가 있는 곳에 눈구름을 띄웁니다. 빙판이 될 때까지 걸어올 만큼 앞에 놓습니다. */
    private boolean snow(ServerLevel level) {
        double radius = SeolyaConfig.SNOW_RADIUS.get();
        List<LivingEntity> near = seen(level, this.hero.range());
        LivingEntity middle = densest(near, radius);
        if (middle == null || near.stream().filter(foe -> foe.distanceToSqr(middle) < radius * radius).mapToInt(foe -> Foes.isBoss(foe) ? 3 : 1).sum() < 3) return false;
        Vec3 here = this.hero.position(), way = middle.position().subtract(here);
        double far = way.horizontalDistance();
        this.snowIn = SeolyaConfig.SNOW_COOLDOWN.get() * 20;
        this.snow = Foes.ground(level, here.add(way.scale(far < 1.0D ? 1.0D : (far - Math.min(4.0D, far * 0.45D)) / far)).add(0.0D, 0.5D, 0.0D), this.hero);
        perform(level, SeolyaMove.SNOW, flat(way));
        this.snowAt = level.getGameTime() + SeolyaMove.tick(0.0D);
        this.snowEnd = this.snowAt + ICE_TICK + this.hero.iceTicks();
        this.slipped.clear();
        this.hero.showSnow(SeolyaShow.zone(this.snow, radius, this.snowAt, this.snowEnd));
        sound(SoundEvents.SNOW_PLACE, 1.4F, 0.8F);
        return true;
    }

    private void tickSnow(ServerLevel level) {
        long now = level.getGameTime();
        if (this.snow != null) {
            long age = now - this.snowAt;
            if (now >= this.snowEnd) {
                this.snow = null;
                this.hero.showSnow(new CompoundTag());
            } else {
                if (age == ICE_TICK - 14L) level.playSound(null, this.snow.x, this.snow.y, this.snow.z, HeroSounds.SEOLYA_ICE.get(), this.hero.getSoundSource(), 1.6F, 1.0F);
                if (age >= SNOW_TICK) for (LivingEntity foe : near(level, this.snow, SeolyaConfig.SNOW_RADIUS.get(), 1.5D)) {
                    slow(foe, 15, Foes.isBoss(foe) ? 0 : 3);
                    if (age < ICE_TICK || Foes.isBoss(foe) || Frozen.isFrozen(foe) || Foes.isHeld(foe) || !this.slipped.add(foe)) continue;
                    this.fallen.put(foe, now);
                    Vec3 speed = foe.getDeltaMovement().multiply(1.0D, 0.0D, 1.0D), look = Vec3.directionFromRotation(0.0F, foe.yBodyRot);
                    foe.setDeltaMovement(flat(speed.lengthSqr() < 1.0E-3D ? look : speed).scale(0.3D).add(0.0D, 0.12D, 0.0D));
                    foe.hurtMarked = true;
                    foe.playSound(SoundEvents.PLAYER_SMALL_FALL, 1.0F, 1.4F);
                }
            }
        }
        this.fallen.entrySet().removeIf(entry -> !entry.getKey().isAlive() || now - entry.getValue() >= FALL_TICKS);
        this.fallen.forEach((foe, since) -> {
            Foes.hold(foe);
            // 땅에 붙은 채로 빙판을 미끄러집니다
            Vec3 speed = foe.getDeltaMovement();
            if (now - since < 24L && foe.isOnGround()) foe.setDeltaMovement(speed.x * 1.5D, speed.y, speed.z * 1.5D);
            if (now - since == 7L) {
                strike(foe, this.hero.snowDamage(), 0.0D);
                foe.playSound(SoundEvents.PLAYER_BIG_FALL, 1.0F, 1.0F);
            }
        });
        this.hero.showFallen(SeolyaShow.pack(this.fallen));
    }

    // ── 동백 겨울잠 ──

    /** 스스로 다쳤거나 둘레의 터렛이 많이 다쳤을 때 씁니다. */
    private boolean bud(ServerLevel level) {
        if (this.hero.getHealth() > this.hero.getMaxHealth() * 0.55F && hurtTurrets(level).stream().noneMatch(ally -> ally.getHealth() < ally.getMaxHealth() * 0.5F)) return false;
        this.budIn = SeolyaConfig.BUD_COOLDOWN.get() * 20;
        perform(level, SeolyaMove.BUD, flat(this.hero.getForward()));
        return true;
    }

    /** 다친 터렛들. 많이 다친 것부터 */
    private List<LivingEntity> hurtTurrets(ServerLevel level) {
        List<LivingEntity> list = new ArrayList<>(Foes.around(level, this.hero.position().add(0.0D, -3.0D, 0.0D), MEND_REACH, 8.0D, false));
        list.removeIf(ally -> ally == this.hero || !(ally instanceof AbstractTurretEntity) || ally.getHealth() >= ally.getMaxHealth());
        list.sort(Comparator.comparingDouble(ally -> ally.getHealth() / ally.getMaxHealth()));
        return list;
    }

    private void bloom(ServerLevel level) {
        for (LivingEntity foe : foes(level, this.hero.position(), BUD_RADIUS)) {
            strike(foe, SeolyaConfig.BUD_DAMAGE.get(), 0.0D);
            if (!Foes.isBoss(foe)) Foes.fling(foe, this.hero.position(), 0.8D, 0.3D);
        }
        List<LivingEntity> hurt = hurtTurrets(level);
        this.mending.clear();
        this.mending.addAll(hurt.subList(0, Math.min(hurt.size(), SeolyaConfig.BUD_COUNT.get())));
        this.mendAt = level.getGameTime();
        CompoundTag tag = new CompoundTag();
        tag.putIntArray("i", this.mending.stream().mapToInt(LivingEntity::getId).toArray());
        tag.putLong("t", this.mendAt);
        this.hero.showMend(tag);
        sound(HeroSounds.SEOLYA_BLOOM.get(), 1.6F, 1.0F);
    }

    private void tickMend(ServerLevel level) {
        long age = level.getGameTime() - this.mendAt - MEND_TICK;
        if (this.mending.isEmpty() || age < 0L || age % 5L != 0L) return;
        for (LivingEntity ally : this.mending) if (ally.isAlive()) ally.heal((float) (ally.getMaxHealth() * this.hero.budMend() / MEND_PULSES));
        if (age == 0L) this.mending.forEach(ally -> ally.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.4F));
        if (age >= (MEND_PULSES - 1) * 5L) this.mending.clear();
    }

    // ── 온 세상 겨울 ──

    /** 적이 넷 이상이거나 보스가 있을 때 싸움터를 겨울로 바꿉니다. */
    private boolean winter(ServerLevel level) {
        List<LivingEntity> near = seen(level, SeolyaConfig.WINTER_RADIUS.get());
        if (near.stream().mapToInt(foe -> Foes.isBoss(foe) ? 4 : 1).sum() < 4) return false;
        this.winterIn = SeolyaConfig.WINTER_COOLDOWN.get() * 20;
        perform(level, SeolyaMove.WINTER, flat(densest(near, 4.0D).position().subtract(this.hero.position())));
        return true;
    }

    private void spreadWinter(ServerLevel level) {
        this.winter = this.hero.position();
        this.winterAt = level.getGameTime();
        this.winterEnd = this.winterAt + SeolyaConfig.WINTER_SECONDS.get() * 20L;
        this.cold.clear();
        this.hero.showWinter(SeolyaShow.zone(this.winter, SeolyaConfig.WINTER_RADIUS.get(), this.winterAt, this.winterEnd));
        sound(HeroSounds.SEOLYA_WINTER.get(), 2.2F, 1.0F);
    }

    /** 눈 위의 적은 추위에 걸려 점점 느려지고, 오래 있으면 얼어붙습니다. 적마다 눈에 닿은 때부터 따로 셉니다. */
    private void tickWinter(ServerLevel level) {
        if (this.winter == null) return;
        long now = level.getGameTime();
        if (now >= this.winterEnd) {
            this.winter = null;
            this.cold.clear();
            this.hero.showWinter(new CompoundTag());
            this.hero.showCold(new CompoundTag());
            return;
        }
        Set<LivingEntity> on = new HashSet<>(near(level, this.winter, SeolyaShow.reach((now - this.winterAt) / 20.0D, SeolyaConfig.WINTER_RADIUS.get()), 2.5D));
        this.cold.keySet().removeIf(foe -> !on.contains(foe) || Frozen.isFrozen(foe));
        long after = Math.max(1L, Math.round(SeolyaConfig.WINTER_FREEZE_AFTER.get() * 20.0D));
        for (LivingEntity foe : on) {
            if (Frozen.isFrozen(foe)) continue;
            long age = now - this.cold.computeIfAbsent(foe, key -> now);
            if (age >= after) {
                this.cold.remove(foe);
                strike(foe, this.hero.winterDamage(), 0.0D);
                if (foe.isAlive()) freeze(level, foe, Math.max(1.5D, (this.winterEnd - now) / 20.0D));
                continue;
            }
            if (age % 5L == 0L) slow(foe, 15, Foes.isBoss(foe) ? 0 : (int) Math.min(3L, 4L * age / after));
            if (age > 0L && age % 20L == 0L) strike(foe, this.hero.chill(), 0.0D);
        }
        this.hero.showCold(SeolyaShow.pack(this.cold));
    }

    // ── 얼리기 ──

    private void freeze(ServerLevel level, LivingEntity foe, double seconds) {
        if (seconds <= 0.0D) return;
        Frozen.freeze(foe, Foes.isBoss(foe) ? Math.min(1.0D, seconds) : seconds);
        if (Frozen.isFrozen(foe)) this.iced.putIfAbsent(foe, level.getGameTime());
        foe.playSound(HeroSounds.SEOLYA_FREEZE.get(), 1.2F, 1.0F);
    }

    private void tickIced() {
        this.iced.keySet().removeIf(foe -> !foe.isAlive() || !Frozen.isFrozen(foe));
        this.hero.showIced(SeolyaShow.pack(this.iced));
    }

    /** 둘레에 적이 가장 많이 모인 적. 보스는 셋으로 칩니다. */
    @Nullable
    private static LivingEntity densest(List<LivingEntity> foes, double radius) {
        LivingEntity best = null;
        double most = 0.0D;
        for (LivingEntity foe : foes) {
            double score = foes.stream().filter(other -> other.distanceToSqr(foe) < radius * radius).mapToDouble(other -> Foes.isBoss(other) ? 3.0D : 1.0D).sum() + (Foes.isBoss(foe) ? 0.5D : 0.0D);
            if (score <= most) continue;
            most = score;
            best = foe;
        }
        return best;
    }

    /** 쓰러졌습니다. 이미 언 적은 제때 풀립니다. */
    void stop() {
        this.flying.clear();
        this.waves.clear();
        this.hands.clear();
        this.fallen.clear();
        this.cold.clear();
        this.iced.clear();
        this.mending.clear();
        this.snow = null;
        this.winter = null;
        this.move = null;
        this.hero.showSkill(new CompoundTag());
        this.hero.showSnow(new CompoundTag());
        this.hero.showWinter(new CompoundTag());
        this.hero.showCold(new CompoundTag());
        this.hero.showIced(new CompoundTag());
        this.hero.showFallen(new CompoundTag());
    }

    // ── 스르륵 이동 ──

    private void halt() {
        this.hero.getNavigation().stop();
        this.hero.setRunning(false);
    }

    private void startRunning(Vec3 to) {
        if (!this.hero.getNavigation().moveTo(to.x, to.y, to.z, modifier(RUN_SPEED * this.hero.heroPost().pace()))) {
            this.restTicks = 10;
            return;
        }
        this.hero.setRunning(true);
        this.moveTick = 0;
    }

    /** 던질 수 있는 데까지만 다가가고, 적이 없으면 제자리로 돌아갑니다. */
    private void run(ServerLevel level, @Nullable LivingEntity target) {
        this.moveTick++;
        boolean chasing = target != null && canChase(target) && away() < leash() + 1.0D;
        if (chasing && canHit(target)) {
            halt();
            this.restTicks = 0;
            return;
        }
        double left = this.hero.heroPost().left();
        Vec3 goal = chasing ? target.position() : this.hero.heroPost().spot();
        boolean there = !chasing && left < 0.7D;
        // 한두 걸음 거리는 길찾기가 이미 다 온 것으로 치므로 곧장 걸어갑니다
        if (!chasing && !there && left < 2.0D && this.moveTick < 60) {
            this.hero.getNavigation().stop();
            this.hero.getMoveControl().setWantedPosition(goal.x, goal.y, goal.z, modifier(RUN_SPEED * this.hero.heroPost().pace()));
            return;
        }
        if (!there && this.moveTick < 200 && (this.moveTick % 8 != 0 || this.hero.getNavigation().moveTo(goal.x, goal.y, goal.z, modifier(RUN_SPEED * this.hero.heroPost().pace())))
                && !(this.hero.getNavigation().isDone() && this.moveTick % 8 > 2)) return;
        halt();
        this.restTicks = there ? 2 : 10;
    }

    // ── 보조 ──

    private static void slow(LivingEntity foe, int ticks, int strength) {
        if (ticks > 0 && foe.isAlive()) foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, strength, false, false));
    }

    /** 그 자리에 붙들어 둡니다. */
    private static void pin(LivingEntity foe) {
        Foes.hold(foe);
        foe.setDeltaMovement(0.0D, Math.min(0.0D, foe.getDeltaMovement().y), 0.0D);
    }

    /** 바닥 높이가 비슷한 적만. 머리 위로 날아가는 적은 눈에 닿지 않습니다. */
    private static List<LivingEntity> near(ServerLevel level, Vec3 at, double radius, double tall) {
        List<LivingEntity> list = foes(level, at, radius);
        list.removeIf(foe -> Math.abs(foe.getY() - at.y) > tall || !foe.isOnGround() && !Frozen.isFrozen(foe) && foe.isNoGravity());
        return list;
    }

    private void strike(LivingEntity foe, double damage, double push) {
        if (!Foes.isEnemy(foe)) return;
        // 맞을 때마다 밀려나면 눈밭과 빙판을 벗어나므로, 밀치는 힘은 여기서 정한 것만 씁니다
        Vec3 speed = foe.getDeltaMovement();
        Foes.hurt(foe, this.hero, this.hero, damage);
        foe.setDeltaMovement(speed);
        if (push > 0.0D && !Foes.isBoss(foe)) Foes.fling(foe, this.hero.position(), push, push * 0.4D);
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        this.hero.playSound(sound, volume, pitch);
    }

    private static Vec3 flat(Vec3 way) {
        Vec3 level = way.multiply(1.0D, 0.0D, 1.0D);
        return level.lengthSqr() < 1.0E-4D ? new Vec3(0.0D, 0.0D, 1.0D) : level.normalize();
    }

    /** 적과 싸우면서 제자리를 벗어나 있어도 되는 거리 */
    private double leash() { return this.hero.heroPost().leash(); }

    /** 이 속도(블록/초)로 움직이게 하는 길찾기 배율. 땅의 마찰을 거꾸로 푼 값입니다. */
    private static double modifier(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0D * (1.0D - 0.546D) / 0.98D);
    }

    private static List<LivingEntity> foes(ServerLevel level, Vec3 at, double radius) {
        return new ArrayList<>(Foes.around(level, at.add(0.0D, -3.0D, 0.0D), radius, 8.0D, true));
    }

    void save(CompoundTag tag) {
        tag.putInt("SeolyaWinterIn", Math.max(0, this.winterIn));
    }

    void load(CompoundTag tag) {
        this.winterIn = tag.getInt("SeolyaWinterIn");
    }
}
