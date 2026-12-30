package changmin.changmin_villager_turret.queen;

import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.combat.carry.CarryMode;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 황금 여왕이 무엇을 할지 정합니다. 서버에서만 움직입니다. */
final class QueenBrain {

    /** 금을 줍는 동작이 닿는 거리 */
    private static final double GATHER_REACH = 2.8D;
    private static final double WALK_SPEED = 1.5D;
    private static final double THRONE_SPEED = 2.2D;
    private static final double RIDE_SPEED = 3.0D;
    private static final double CHARGE_STEP = 0.48D;
    private static final int CHARGE_LIMIT = 34;
    private static final int CALM_BEFORE_RIDE = 160;
    private static final double MAX_FLIGHT = 0.44D;

    private final GoldenQueenEntity queen;

    @Nullable
    private QueenMove move;
    @Nullable
    private UnitAction action;
    private int moveTicks;
    private int restTicks;

    private int tossIn = 20;
    private int bribeIn = 80;
    private int vaultIn = 60;
    private int chargeIn = 100;
    private int twirlIn = 60;
    private int calmTicks;
    @Nullable
    private LivingEntity bribing;

    private record Drop(Vec3 at, float scale, double damage, long when) {}
    private final List<Drop> drops = new ArrayList<>();

    @Nullable
    private Vec3 chargeWay;
    private int chargeTicks;
    private final Set<LivingEntity> rammed = new HashSet<>();

    private double flight;
    private final GoldenGuardEntity[] guards = new GoldenGuardEntity[2];
    private final int[] guardIn = {20, 30};

    QueenBrain(GoldenQueenEntity queen) {
        this.queen = queen;
    }

    // ── 매 틱 ──

    void tick(ServerLevel level) {
        this.tossIn--;
        this.bribeIn--;
        this.vaultIn--;
        this.chargeIn--;
        this.twirlIn--;
        dropVaults(level);
        tendGuards(level);

        LivingEntity target = this.queen.getTarget();
        if (target != null && !target.isAlive()) target = null;
        this.calmTicks = target == null ? this.calmTicks + 1 : 0;
        if (target != null) this.queen.getLookControl().setLookAt(target, 30.0F, 30.0F);

        if (this.move != null) {
            act(level, target);
        } else if (this.queen.ride() == GoldenQueenEntity.Ride.FREE && --this.restTicks <= 0) {
            choose(level, target);
        }
        ride(level);
        if (this.queen.ride() == GoldenQueenEntity.Ride.CHARGE) return;
        if (this.queen.isFlying()) {
            fly(target);
            if (this.queen.tickCount % 10 == 0) rain(level);
        } else {
            walk(target);
        }
    }

    // ── 동작 ──

    private void begin(QueenMove move) {
        this.move = move;
        this.action = this.queen.action(move);
        this.queen.getAnimator().begin(this.action, 1.0D);
        switch (move) {
            case VAULT, AWAKEN -> this.queen.cry();
            case COLLECT, HURT, DEATH -> {}
            default -> this.queen.shout();
        }
        this.moveTicks = (int) Math.round(this.action.seconds() * 20.0D) + 3;
    }

    private void act(ServerLevel level, @Nullable LivingEntity target) {
        if (this.queen.getAnimator().released(this.action)) release(level, target);
        if (--this.moveTicks > 0) return;
        this.move = null;
        this.action = null;
        this.restTicks = 4;
    }

    private void release(ServerLevel level, @Nullable LivingEntity target) {
        switch (this.move) {
            case TOSS -> toss(level, target);
            case BRIBE -> sendPurse(level);
            case VAULT -> callVaults(level);
            case COLLECT -> gather(level);
            case RISE -> {
                this.queen.setTier(this.queen.tier() + 1);
                this.queen.flecks(50, 0.7D);
                this.queen.heal(this.queen.getMaxHealth() * 0.15F);
                this.queen.playSound(HeroSounds.QUEEN_RISE.get(), 1.5F, 0.9F + this.queen.tier() * 0.06F);
            }
            case TWIRL -> {
                this.queen.announceTwirl();
                this.queen.playSound(HeroSounds.QUEEN_TWIRL.get(), 1.2F, 1.0F);
                double damage = this.queen.tossDamage() * 1.5D;
                for (LivingEntity foe : foes(level, this.queen.position().add(0.0D, -4.0D, 0.0D), 3.6D, 9.0D)) Foes.hurt(foe, this.queen, this.queen, damage);
            }
            case AWAKEN -> {
                this.queen.setAwake(true);
                this.queen.flecks(70, 0.9D);
                this.queen.playSound(HeroSounds.QUEEN_AWAKEN.get(), 1.8F, 1.0F);
            }
            default -> {}
        }
    }

    /** 지금 할 일 하나를 고릅니다. */
    private void choose(ServerLevel level, @Nullable LivingEntity target) {
        int turretLevel = this.queen.getTurretLevel();
        if (!this.queen.isAwake() && turretLevel >= QueenConfig.AWAKEN_LEVEL.get()) {
            if (this.queen.isRiding()) leaveMount();
            begin(QueenMove.AWAKEN);
            return;
        }
        if (!this.queen.isRiding() && mayRide(target)) {
            if (this.queen.mount() == GoldenQueenEntity.NO_MOUNT) {
                this.queen.setMount(this.queen.getRandom().nextBoolean() ? GoldenQueenEntity.CARRIAGE : GoldenQueenEntity.PALANQUIN);
            }
            callMount();
            return;
        }
        // 날아다니는 여왕은 싸울 때 탈것에서 날아오릅니다.
        if (this.queen.isAwake() && this.queen.isRiding() && target != null) {
            leaveMount();
            this.queen.setDeltaMovement(0.0D, 0.3D, 0.0D);
            begin(QueenMove.TWIRL);
            this.twirlIn = 140;
            return;
        }
        if (this.queen.tier() < 3 && this.queen.gold() >= QueenConfig.goldFor(this.queen.tier() + 1)) {
            begin(QueenMove.RISE);
            return;
        }
        List<LivingEntity> near = target == null ? List.of() : foes(level, this.queen.position().add(0.0D, -3.0D, 0.0D), 11.0D, 8.0D);
        if (this.vaultIn <= 0 && this.queen.tier() >= 2 && worthVault(near)) {
            begin(QueenMove.VAULT);
            this.vaultIn = QueenConfig.VAULT_COOLDOWN.get() * 20;
            this.queen.playSound(HeroSounds.QUEEN_VAULT_CALL.get(), 1.4F, 1.0F);
            return;
        }
        if (this.bribeIn <= 0 && near.size() >= 2 && bribed(level) < QueenConfig.BRIBE_LIMIT.get()) {
            this.bribing = near.stream().filter(BribedEntity::canBribe).filter(foe -> this.queen.getSensing().hasLineOfSight(foe))
                    .max(Comparator.comparingDouble(LivingEntity::getHealth)).orElse(null);
            if (this.bribing != null) {
                begin(QueenMove.BRIBE);
                this.bribeIn = QueenConfig.BRIBE_COOLDOWN.get() * 20;
                return;
            }
            this.bribeIn = 40;
        }
        if (this.queen.isRiding() && this.chargeIn <= 0 && target != null && startCharge(level, target)) return;
        if (this.queen.isFlying() && this.twirlIn <= 0 && target != null && horizontal(target.position().subtract(this.queen.position())) < 5.0D) {
            begin(QueenMove.TWIRL);
            this.twirlIn = 120;
            return;
        }
        if (canGather(level) && (target == null || this.tossIn > 0)) {
            begin(QueenMove.COLLECT);
            return;
        }
        if (this.tossIn <= 0 && target != null && this.queen.distanceTo(target) <= this.queen.range() + 3.0D
                && this.queen.getSensing().hasLineOfSight(target)) {
            begin(QueenMove.TOSS);
            this.tossIn = this.queen.tossTicks();
        }
    }

    // ── 금던지기 ──

    private void toss(ServerLevel level, @Nullable LivingEntity target) {
        List<LivingEntity> prey = foes(level, this.queen.position().add(0.0D, -4.0D, 0.0D), this.queen.range(), 10.0D);
        prey.removeIf(foe -> !this.queen.getSensing().hasLineOfSight(foe));
        prey.sort(Comparator.comparingDouble(this.queen::distanceToSqr));
        if (target != null && prey.remove(target)) prey.add(0, target);
        if (prey.isEmpty()) return;
        int tier = this.queen.tier();
        int count = 3 + (tier > 1 ? 1 : 0) + (tier > 2 ? 1 : 0);
        for (int i = 0; i < count; i++) {
            level.addFreshEntity(QueenShotEntity.coin(this.queen, hand(), prey.get(i % prey.size()), tier == 3 && i % 2 == 1, (i - (count - 1) / 2.0D) * 0.35D, i * 2));
        }
        this.queen.playSound(HeroSounds.QUEEN_TOSS.get(), 1.0F, 1.0F);
    }

    /** 부채를 든 손 언저리 */
    private Vec3 hand() {
        float yaw = this.queen.yBodyRot * Mth.DEG_TO_RAD;
        double up = this.queen.isRiding() ? 2.2D : this.queen.isAwake() ? 2.6D : 1.3D;
        return this.queen.position().add(-Mth.sin(yaw) * 0.7D, up, Mth.cos(yaw) * 0.7D);
    }

    // ── 매수 ──

    private void sendPurse(ServerLevel level) {
        if (this.bribing == null || !BribedEntity.canBribe(this.bribing)) return;
        level.addFreshEntity(QueenShotEntity.purse(this.queen, hand(), this.bribing));
        this.queen.playSound(HeroSounds.QUEEN_BRIBE.get(), 1.2F, 1.0F);
        this.bribing = null;
    }

    private long bribed(ServerLevel level) {
        return level.getEntitiesOfClass(BribedEntity.class, this.queen.getBoundingBox().inflate(48.0D), ally -> ally.serves(this.queen)).size();
    }

    // ── 황금 금고 ──

    private boolean worthVault(List<LivingEntity> near) {
        return near.size() >= 4 || this.queen.tier() == 3 && near.size() >= 2 || near.stream().anyMatch(Foes::isBoss);
    }

    /** 모은 금을 다 쓰고 빈손이 되면서 금고를 부릅니다. 각성하면 세 개가 잇달아 떨어집니다. */
    private void callVaults(ServerLevel level) {
        int spent = this.queen.gold();
        double damage = this.queen.vaultDamage(spent);
        float size = 0.9F + this.queen.tier() * 0.12F;
        long now = level.getGameTime();
        List<LivingEntity> foes = foes(level, this.queen.position().add(0.0D, -4.0D, 0.0D), 13.0D, 10.0D);
        this.queen.setGold(0);
        this.queen.setTier(0);
        this.queen.flecks(60, 0.8D);
        if (this.queen.isAwake()) {
            Vec3 first = crowd(foes, List.of());
            Vec3 second = crowd(foes, List.of(first));
            Vec3 third = crowd(foes, List.of());
            this.drops.add(new Drop(first, size * 0.85F, damage * 0.6D, now + 4));
            this.drops.add(new Drop(second, size * 0.85F, damage * 0.6D, now + 13));
            this.drops.add(new Drop(third, size * 1.5F, damage, now + 26));
        } else {
            this.drops.add(new Drop(crowd(foes, List.of()), size, damage, now + 2));
        }
    }

    /** 적이 가장 많이 모인 자리. taken 근처는 뺍니다. */
    private Vec3 crowd(List<LivingEntity> foes, List<Vec3> taken) {
        Vec3 best = null;
        double most = -1.0D;
        for (LivingEntity foe : foes) {
            if (!foe.isAlive() || taken.stream().anyMatch(at -> at.distanceToSqr(foe.position()) < 9.0D)) continue;
            double score = Foes.isBoss(foe) ? 4.0D : 0.0D;
            for (LivingEntity other : foes) if (other.distanceToSqr(foe) < 6.25D) score++;
            if (score <= most) continue;
            most = score;
            best = foe.position();
        }
        if (best != null) return best;
        float yaw = this.queen.yBodyRot * Mth.DEG_TO_RAD;
        return this.queen.position().add(-Mth.sin(yaw) * 4.0D, 0.0D, Mth.cos(yaw) * 4.0D);
    }

    private void dropVaults(ServerLevel level) {
        if (this.drops.isEmpty()) return;
        long now = level.getGameTime();
        for (Drop drop : this.drops) {
            if (now >= drop.when) level.addFreshEntity(QueenVaultEntity.over(this.queen, Foes.ground(level, drop.at, this.queen), drop.scale, drop.damage));
        }
        this.drops.removeIf(drop -> now >= drop.when);
    }

    // ── 금 모으기 ──

    private boolean wantsGold() {
        return this.queen.gold() < QueenConfig.goldFor(3) + 6;
    }

    private boolean canGather(ServerLevel level) {
        return wantsGold() && (!coins(level, GATHER_REACH).isEmpty() || !gifts(level, GATHER_REACH).isEmpty());
    }

    private List<QueenGoldEntity> coins(ServerLevel level, double reach) {
        return level.getEntitiesOfClass(QueenGoldEntity.class, area(reach), QueenGoldEntity::isReady);
    }

    /** 플레이어가 던져 준 금 조각과 금 주괴 */
    private List<ItemEntity> gifts(ServerLevel level, double reach) {
        return level.getEntitiesOfClass(ItemEntity.class, area(reach), item -> item.isAlive() && item.getThrower() != null
                && level.getPlayerByUUID(item.getThrower()) != null && worth(item) > 0);
    }

    private static int worth(ItemEntity item) {
        return item.getItem().is(Items.GOLD_NUGGET) ? 1 : item.getItem().is(Items.GOLD_INGOT) ? 9 : 0;
    }

    private AABB area(double reach) {
        return this.queen.getBoundingBox().inflate(reach, this.queen.isFlying() ? 5.0D : 2.0D, reach);
    }

    private void gather(ServerLevel level) {
        for (QueenGoldEntity coin : coins(level, GATHER_REACH + 0.8D)) coin.flyTo(this.queen);
        for (ItemEntity gift : gifts(level, GATHER_REACH + 0.8D)) {
            while (wantsGold() && !gift.getItem().isEmpty()) {
                int value = worth(gift);
                gift.getItem().shrink(1);
                for (int i = 0; i < Math.min(3, value); i++) {
                    QueenGoldEntity coin = QueenGoldEntity.at(level, gift.position().add(0.0D, 0.2D, 0.0D), value > 1);
                    coin.setWorth(value > 1 ? 3 : 1);
                    level.addFreshEntity(coin);
                    coin.flyTo(this.queen);
                }
            }
            if (gift.getItem().isEmpty()) gift.discard();
            else gift.setItem(gift.getItem().copy());
        }
        this.queen.playSound(HeroSounds.QUEEN_COLLECT.get(), 1.0F, 1.0F);
    }

    /** 걸어가서 주울 만한 가장 가까운 금 */
    @Nullable
    private Vec3 goldSpot(ServerLevel level, double reach) {
        if (!wantsGold()) return null;
        Vec3 post = this.queen.post();
        double limit = Mth.square(QueenConfig.GATHER_RANGE.get());
        List<Vec3> spots = new ArrayList<>();
        for (QueenGoldEntity coin : coins(level, reach)) spots.add(coin.position());
        for (ItemEntity gift : gifts(level, reach)) spots.add(gift.position());
        return spots.stream().filter(spot -> spot.distanceToSqr(post) <= limit)
                .min(Comparator.comparingDouble(spot -> spot.distanceToSqr(this.queen.position()))).orElse(null);
    }

    // ── 걷기 ──

    /** 싸우면서 제자리를 벗어날 수 있는 거리 */
    private double leash() { return this.queen.heroPost().leash(); }

    /** 이 속도(블록/초)로 걷게 하는 길찾기 배율. 땅의 마찰을 거꾸로 푼 값입니다. */
    private static double modifier(double blocksPerSecond) {
        return Math.sqrt(blocksPerSecond / 20.0D * (1.0D - 0.546D) / 0.98D);
    }

    private double speed() {
        return this.queen.isRiding() ? RIDE_SPEED : this.queen.tier() == 3 ? THRONE_SPEED : WALK_SPEED;
    }

    private void walk(@Nullable LivingEntity target) {
        var path = this.queen.getNavigation();
        if (this.move != null || this.queen.ride() != GoldenQueenEntity.Ride.FREE) {
            path.stop();
            return;
        }
        if (this.queen.tickCount % 10 != 0) return;
        ServerLevel level = (ServerLevel) this.queen.level;
        // 적이 바로 앞이면 금보다 싸움이 먼저입니다.
        boolean pressed = target != null && this.queen.distanceTo(target) < 5.0D;
        Vec3 spot = pressed ? null : goldSpot(level, target == null ? QueenConfig.GATHER_RANGE.get() : 6.0D);
        Vec3 post = this.queen.post();
        if (spot == null && target == null) {
            this.queen.heroPost().wander(level, 10);
            if (this.queen.heroPost().left() > (this.queen.isRiding() ? 2.0D : 1.0D)) spot = this.queen.heroPost().spot();
        } else if (spot == null && this.queen.position().distanceTo(post) > leash()) {
            spot = post;
        }
        // 자유롭거나 이동 모드면 멀리 있는 적에게 다가갑니다
        boolean chases = this.queen.heroPost().isFree() || CarryMode.isOn(this.queen) && target != null
                && target.position().distanceTo(post) < this.queen.range() + CarryMode.range(this.queen);
        if (spot == null && target != null && chases && this.queen.distanceTo(target) > 9.0D) {
            spot = target.position();
        }
        if (spot == null) path.stop();
        else path.moveTo(spot.x, spot.y, spot.z, modifier(speed()));
    }

    // ── 탈것 ──

    /** 5레벨부터 늘 탑니다. 각성한 뒤에는 한가할 때만 탑니다. */
    private boolean mayRide(@Nullable LivingEntity target) {
        if (this.queen.getTurretLevel() < QueenConfig.MOUNT_LEVEL.get()) return false;
        if (!this.queen.isAwake()) return true;
        return target == null && this.calmTicks > CALM_BEFORE_RIDE && (this.queen.isOnGround() || standsLow());
    }

    /** 내려앉을 땅이 바로 아래인지 */
    private boolean standsLow() {
        Vec3 ground = Foes.ground(this.queen.level, this.queen.position(), this.queen);
        return this.queen.getY() - ground.y < 0.9D && this.queen.getY() - ground.y >= 0.0D;
    }

    private void callMount() {
        this.queen.setDeltaMovement(Vec3.ZERO);
        this.queen.setRiding(true);
        this.queen.setRide(GoldenQueenEntity.Ride.APPEAR);
        this.queen.flecks(40, 1.2D);
        this.queen.playSound(this.queen.mount() == GoldenQueenEntity.CARRIAGE ? SoundEvents.HORSE_AMBIENT : SoundEvents.RAVAGER_AMBIENT, 1.0F, 1.2F);
        this.queen.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.6F, 1.0F);
    }

    private void leaveMount() {
        this.queen.flecks(60, 1.4D);
        this.queen.playSound(SoundEvents.CHAIN_BREAK, 1.0F, 1.4F);
        this.queen.setRiding(false);
        this.queen.setRide(GoldenQueenEntity.Ride.FREE);
        this.chargeWay = null;
    }

    private void ride(ServerLevel level) {
        if (!this.queen.isRiding()) return;
        boolean carriage = this.queen.mount() == GoldenQueenEntity.CARRIAGE;
        float ticks = this.queen.rideTicks(0.0F);
        switch (this.queen.ride()) {
            case APPEAR -> { if (ticks >= (carriage ? 42 : 30)) this.queen.setRide(GoldenQueenEntity.Ride.FREE); }
            case RAM -> { if (ticks >= (carriage ? 24 : 16)) this.queen.setRide(GoldenQueenEntity.Ride.FREE); }
            case CHARGE -> charge(level, carriage);
            default -> {}
        }
    }

    private boolean startCharge(ServerLevel level, LivingEntity target) {
        Vec3 way = target.position().subtract(this.queen.position());
        double distance = horizontal(way);
        if (distance < 4.0D || distance > 13.0D || Math.abs(way.y) > 1.5D || !this.queen.isOnGround() || !this.queen.getSensing().hasLineOfSight(target)) return false;
        Vec3 forward = new Vec3(way.x / distance, 0.0D, way.z / distance);
        for (double d = 1.0D; d < distance; d++) if (!firm(level, this.queen.position().add(forward.scale(d)))) return false;
        this.chargeWay = forward;
        this.chargeTicks = Math.min(CHARGE_LIMIT, (int) ((distance + 3.0D) / CHARGE_STEP));
        this.chargeIn = QueenConfig.CHARGE_COOLDOWN.get() * 20;
        this.rammed.clear();
        this.queen.getNavigation().stop();
        this.queen.setRide(GoldenQueenEntity.Ride.CHARGE);
        this.queen.playSound(this.queen.mount() == GoldenQueenEntity.CARRIAGE ? SoundEvents.HORSE_ANGRY : SoundEvents.RAVAGER_ROAR, 1.1F, 1.2F);
        return true;
    }

    /** 앞에 디딜 땅이 있는지 */
    private static boolean firm(ServerLevel level, Vec3 at) {
        for (int down = 0; down <= 2; down++) {
            BlockPos pos = new BlockPos(at.x, at.y + 0.2D - down, at.z);
            if (level.getBlockState(pos).getMaterial().blocksMotion()) return true;
            if (!level.getFluidState(pos).isEmpty()) return false;
        }
        return false;
    }

    private void charge(ServerLevel level, boolean carriage) {
        if (this.chargeWay == null) {
            this.queen.setRide(GoldenQueenEntity.Ride.FREE);
            return;
        }
        Vec3 way = this.chargeWay;
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
        this.queen.setYRot(yaw);
        this.queen.setYHeadRot(yaw);
        double step = Math.min(CHARGE_STEP, 0.12D + this.queen.rideTicks(0.0F) * 0.05D);
        this.queen.setDeltaMovement(way.x * step, this.queen.getDeltaMovement().y, way.z * step);
        if (this.queen.tickCount % 4 == 0) this.queen.playSound(carriage ? SoundEvents.HORSE_GALLOP : SoundEvents.RAVAGER_STEP, 1.0F, carriage ? 1.0F : 1.4F);

        Vec3 front = this.queen.position().add(way.scale(carriage ? 2.6D : 1.2D));
        List<LivingEntity> hit = new ArrayList<>(foes(level, front, 1.6D, 3.0D));
        hit.addAll(foes(level, this.queen.position(), 1.5D, 3.0D));
        for (LivingEntity foe : hit) {
            if (!this.rammed.add(foe)) continue;
            Foes.hurt(foe, this.queen, this.queen, QueenConfig.CHARGE_DAMAGE.get() + this.queen.getTurretLevel() * 0.5D);
            if (!Foes.isBoss(foe)) Foes.fling(foe, front.subtract(way), 0.55D, 0.55D);
            this.queen.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, 0.8F);
        }
        boolean blocked = this.queen.rideTicks(0.0F) > 3.0F && this.queen.horizontalCollision;
        if (--this.chargeTicks > 0 && !blocked && firm(level, this.queen.position().add(way.scale(carriage ? 3.0D : 1.5D)))) return;
        this.chargeWay = null;
        this.queen.setDeltaMovement(way.scale(0.1D));
        this.queen.setRide(GoldenQueenEntity.Ride.RAM);
        this.queen.playSound(carriage ? SoundEvents.HORSE_ANGRY : SoundEvents.RAVAGER_ATTACK, 1.0F, 1.1F);
    }

    // ── 날기 ──

    /** 적의 머리 위로 8자를 그리며 납니다. 적 위를 지날 때 낮고 빠르게 스칩니다. */
    private void fly(@Nullable LivingEntity target) {
        ServerLevel level = (ServerLevel) this.queen.level;
        Vec3 post = this.queen.post();
        Vec3 spot;
        if (target != null) {
            double low = 0.5D - 0.5D * Math.cos(2.0D * this.flight);
            this.flight += (this.move == null || this.move == QueenMove.TWIRL ? 0.03D + 0.035D * low : 0.022D);
            Vec3 way = target.position().subtract(post).multiply(1.0D, 0.0D, 1.0D);
            double reach = leash() + this.queen.range() - 6.0D;
            Vec3 center = way.length() > reach ? post.add(way.normalize().scale(reach)) : post.add(way);
            double yaw = this.queen.getId() * 1.7D;
            double a = 4.6D * Math.cos(this.flight), b = -2.6D * Math.sin(2.0D * this.flight);
            double up = (54.0D + 34.0D * Math.cos(2.0D * this.flight)) / 32.0D - 0.4D;
            spot = new Vec3(center.x + a * Math.cos(yaw) - b * Math.sin(yaw), target.getY() + up, center.z + a * Math.sin(yaw) + b * Math.cos(yaw));
        } else {
            this.flight += 0.03D;
            Vec3 gold = this.queen.tickCount % 5 == 0 || this.goldAt != null ? this.goldAt = goldSpot(level, QueenConfig.GATHER_RANGE.get()) : null;
            Vec3 center = gold == null ? this.queen.heroPost().spot() : gold;
            double wide = gold == null && this.calmTicks < CALM_BEFORE_RIDE - 40 ? 2.2D : 0.0D;
            Vec3 ground = Foes.ground(level, center.add(0.0D, 1.0D, 0.0D), this.queen);
            double up = this.calmTicks >= CALM_BEFORE_RIDE - 40 && gold == null ? 0.2D : 0.7D + 0.3D * Math.sin(this.flight * 1.7D);
            spot = new Vec3(center.x + wide * Math.cos(this.flight), ground.y + up, center.z + wide * Math.sin(this.flight));
        }
        Vec3 way = spot.subtract(this.queen.position());
        double distance = way.length();
        double cap = this.move == null || this.move == QueenMove.TWIRL ? MAX_FLIGHT : MAX_FLIGHT * 0.55D;
        if (this.move == QueenMove.AWAKEN) cap = 0.0D;
        Vec3 wanted = distance < 0.01D ? Vec3.ZERO : way.scale(Math.min(cap, distance * 0.25D) / distance);
        this.queen.setDeltaMovement(this.queen.getDeltaMovement().lerp(wanted, 0.22D));
    }

    @Nullable
    private Vec3 goldAt;

    private void rain(ServerLevel level) {
        double damage = QueenConfig.RAIN_DAMAGE.get() * (1.0D + this.queen.tier() * 0.35D);
        for (LivingEntity foe : foes(level, this.queen.position().add(0.0D, -6.0D, 0.0D), 1.3D, 8.0D)) Foes.hurt(foe, this.queen, this.queen, damage);
    }

    // ── 근위대 ──

    private void tendGuards(ServerLevel level) {
        if (this.queen.getTurretLevel() < QueenConfig.GUARD_LEVEL.get()) return;
        for (int i = 0; i < this.guards.length; i++) {
            GoldenGuardEntity guard = this.guards[i];
            if (guard != null && !guard.isRemoved()) {
                if (guard.isAlive()) this.guardIn[i] = QueenConfig.GUARD_RETURN.get() * 20;
                continue;
            }
            if (--this.guardIn[i] > 0) continue;
            guard = GoldenGuardEntity.call(level, this.queen, i);
            this.guards[i] = guard;
            this.guardIn[i] = QueenConfig.GUARD_RETURN.get() * 20;
        }
    }

    void dismissGuards() {
        for (int i = 0; i < this.guards.length; i++) {
            if (this.guards[i] != null) this.guards[i].leave();
            this.guards[i] = null;
        }
    }

    // ── 보조 ──

    static double horizontal(Vec3 way) {
        return Math.sqrt(way.x * way.x + way.z * way.z);
    }

    private static List<LivingEntity> foes(ServerLevel level, Vec3 center, double radius, double height) {
        return new ArrayList<>(Foes.around(level, center, radius, height, true));
    }

    void save(CompoundTag tag) {
        tag.putInt("QueenVaultIn", Math.max(0, this.vaultIn));
        tag.putInt("QueenBribeIn", Math.max(0, this.bribeIn));
    }

    void load(CompoundTag tag) {
        this.vaultIn = tag.getInt("QueenVaultIn");
        this.bribeIn = tag.getInt("QueenBribeIn");
    }
}
