package changmin.changmin_villager_turret.dare.devil;

import net.minecraft.network.chat.TranslatableComponent;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.dare.DareConfig;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.combat.carry.CarryMode;
import changmin.changmin_villager_turret.roulette.effect.Look;
import changmin.changmin_villager_turret.roulette.effect.Looks;
import changmin.changmin_villager_turret.roulette.scene.RouletteProp;
import changmin.changmin_villager_turret.roulette.scene.Scenery;
import changmin.changmin_villager_turret.screens.wave.WaveDirector;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import java.util.Random;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import com.mojang.math.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 악마 본체가 거는 공격들. 바퀴를 돌려 고르고, 3초 동안 알려 준 뒤에 나갑니다. 숫자는 src/main/parts/dare/정한값.md에 있습니다. */
final class DevilAttacks {

    static final int WARN_TICKS = 60;
    private static final int FIRST_TICKS = 100;
    private static final int[] PAUSE = {0, 320, 280, 200};
    private static final ParticleOptions RED = new DustParticleOptions(new Vector3f(0.95F, 0.12F, 0.14F), 1.6F);
    private static final double WHEEL_SIZE = 1.9D;
    private static final int NAP_TICKS = 160;
    private static final int STOP_TICKS = 100;
    private static final int CLONE_TICKS = 260;
    private static final int CONTRACT_TICKS = 300;

    private final TrueDevilEntity devil;
    private final ServerLevel level;
    private final Random random;
    private Scenery scenery;
    private RouletteProp wheel;

    /** 곧 나갈 공격 */
    private final List<Attack> next = new ArrayList<>();
    private int wait = FIRST_TICKS;
    private boolean doubled;
    private boolean closed;

    /** 멈춘 터렛이 다시 일하는 때 */
    private final Map<AbstractTurretEntity, Map<Look.Badge, Long>> rests = new HashMap<>();
    private final Map<AbstractTurretEntity, Vec3> homes = new HashMap<>();
    private final List<Mob> minions = new ArrayList<>();

    private RouletteProp contract;
    private int contractHits;
    private int contractEnds;
    private long contractHitAt;

    DevilAttacks(TrueDevilEntity devil, ServerLevel level) {
        this.devil = devil;
        this.level = level;
        this.random = devil.getRandom();
    }

    void open(Vec3 at, float yaw) {
        this.scenery = new Scenery(this.level, at, yaw);
        this.wheel = this.scenery.wheel(this.wheelAt(), yaw, WHEEL_SIZE, Arrays.stream(Attack.values()).mapToInt(attack -> attack.icon.ordinal()).toArray());
        this.scenery.puff(at, 2.0D);
    }

    /** 바퀴는 언제나 악마의 등 뒤에 있습니다. */
    private Vec3 wheelAt() {
        return this.devil.position().add(Vec3.directionFromRotation(0.0F, this.devil.yBodyRot).scale(-2.4D)).add(0.0D, 0.2D, 0.0D);
    }

    void write(CompoundTag news) {
        news.putIntArray("Next", this.next.stream().mapToInt(Attack::ordinal).toArray());
        news.putInt("NextIn", this.next.isEmpty() ? 0 : this.wait);
        news.putBoolean("Doubled", this.doubled);
        if (this.contract != null) news.putInt("Contract", 3 - this.contractHits);
    }

    // ── 진행 ──

    void tick() {
        if (this.closed) return;
        this.scenery.tick();
        if (this.wheel != null && !this.wheel.isRemoved()) {
            Vec3 at = this.wheelAt();
            this.wheel.setPos(at.x, at.y, at.z);
            this.wheel.face(this.devil.yBodyRot);
        }
        this.tickRests();
        this.tickContract();
        this.minions.removeIf(mob -> !mob.isAlive());
        if (this.devil.isOver()) return;
        if (this.devil.isLast()) {
            this.tickJackpot();
            return;
        }
        if (this.devil.isStunned()) return;
        if (--this.wait > 0) return;
        if (this.next.isEmpty()) {
            this.choose();
            return;
        }
        List<Attack> now = List.copyOf(this.next);
        this.next.clear();
        this.wait = PAUSE[this.devil.phase()];
        boolean twice = this.doubled && !now.contains(Attack.DOUBLE);
        if (twice) this.doubled = false;
        double delay = 0.0D;
        for (Attack attack : now) {
            for (int i = 0; i < (twice && attack != Attack.BLANK ? 2 : 1); i++) {
                if (delay == 0.0D) this.cast(attack);
                else this.scenery.later(delay, () -> this.cast(attack));
                delay += 1.6D;
            }
        }
    }

    private void choose() {
        int count = this.devil.phase() == 1 ? 1 : 2;
        List<Attack> pool = new ArrayList<>();
        for (Attack attack : Attack.values()) {
            if (attack.phase > this.devil.phase() || attack == Attack.CONTRACT && this.contract != null || attack == Attack.MINIONS && this.minions.size() > 12) continue;
            if ((attack == Attack.NAP || attack == Attack.SWAP) && this.turrets().size() < 2) continue;
            for (int i = 0; i < attack.weight; i++) pool.add(attack);
        }
        Attack first = pool.get(this.random.nextInt(pool.size()));
        this.next.add(first);
        // 꽝은 혼자 나옵니다
        if (count == 2 && first != Attack.BLANK) {
            pool.removeIf(attack -> attack == first || attack == Attack.BLANK);
            this.next.add(pool.get(this.random.nextInt(pool.size())));
        }
        this.wait = WARN_TICKS;
        this.scenery.spin(this.wheel, first.ordinal(), 2.4D);
        this.sound(SoundEvents.NOTE_BLOCK_HAT, this.devil.position(), 2.0F, 0.6F);
        for (int i = 0; i < 9; i++) this.scenery.later(i * 0.25D, () -> this.sound(SoundEvents.NOTE_BLOCK_HAT, this.devil.position(), 1.2F, 1.2F));
    }

    private void cast(Attack attack) {
        if (this.closed || this.devil.isOver() || this.devil.isStunned() || this.devil.isLast()) return;
        if (attack == Attack.BLANK) {
            this.next.clear();
            this.devil.stun();
            return;
        }
        this.devil.play(attack.clip);
        this.sound(SoundEvents.WITCH_CELEBRATE, this.devil.position(), 1.6F, 0.6F);
        this.scenery.later(attack.wind / 20.0D, () -> this.run(attack));
    }

    private void run(Attack attack) {
        if (this.closed || this.devil.isOver() || this.devil.isStunned()) return;
        switch (attack) {
            case FIRE_RAIN -> this.fireRain(14, 4.0D);
            case MINIONS -> this.minions();
            case CARDS -> this.cards();
            case ROLLER -> this.roller();
            case NAP -> this.nap();
            case SWAP -> this.swap();
            case DOUBLE -> {
                this.doubled = true;
                this.devil.say("double", ChatFormatting.GOLD);
            }
            case STAMP -> this.stamp();
            case DICE -> this.dice();
            case CLONES -> this.clones();
            case CONTRACT -> this.contract();
            default -> {}
        }
    }

    // ── 최후의 잭팟 ──

    void jackpot() {
        this.next.clear();
        this.scenery.spin(this.wheel, 0, -1.0D);
        this.wait = 30;
    }

    private void tickJackpot() {
        if (--this.wait > 0) return;
        this.wait = 45;
        Attack[] pool = {Attack.FIRE_RAIN, Attack.ROLLER, Attack.STAMP, Attack.DICE, Attack.CARDS};
        Attack attack = pool[this.random.nextInt(pool.length)];
        if (attack == Attack.STAMP) this.scenery.later(1.0D, () -> this.run(attack));
        else this.run(attack);
    }

    // ── 도우미 ──

    private void sound(SoundEvent sound, Vec3 at, float volume, float pitch) {
        this.level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    private List<AbstractTurretEntity> turrets() {
        return this.level.getEntitiesOfClass(AbstractTurretEntity.class, this.devil.villager.getBoundingBox().inflate(WaveDirector.RANGE), turret -> turret.isAlive() && Foes.isAlly(turret));
    }

    /** 바닥에 붉은 원을 그려 어디에 떨어지는지 알려 줍니다. */
    private void ring(Vec3 at, double radius) {
        int dots = Math.max(12, (int) (radius * 9.0D));
        for (int i = 0; i < dots; i++) {
            double a = Math.PI * 2.0D * i / dots;
            this.level.sendParticles(RED, at.x + Math.cos(a) * radius, at.y + 0.12D, at.z + Math.sin(a) * radius, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private void warn(Vec3 at, double radius, double seconds) {
        for (double t = 0.0D; t < seconds; t += 0.25D) this.scenery.later(t, () -> this.ring(at, radius));
    }

    private boolean hit(LivingEntity victim, double amount) {
        DamageSource source = DamageSource.indirectMagic(this.devil, this.devil);
        return victim.hurt(source, (float) (amount * DareConfig.DEVIL_DAMAGE.get()));
    }

    /** 이 둘레의 우리 편을 다치게 하고 밀어냅니다. */
    List<LivingEntity> blast(Vec3 at, double radius, double amount) {
        List<LivingEntity> victims = Foes.around(this.level, at, radius, 4.0D, false);
        for (LivingEntity victim : victims) if (this.hit(victim, amount) && victim instanceof ServerPlayer) Foes.fling(victim, at, 0.5D, 0.35D);
        return victims;
    }

    private void boom(Vec3 at, boolean big) {
        this.level.sendParticles(big ? ParticleTypes.EXPLOSION_EMITTER : ParticleTypes.EXPLOSION, at.x, at.y + 0.5D, at.z, big ? 1 : 3, 0.3D, 0.3D, 0.3D, 0.0D);
        this.level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.3D, at.z, 24, 0.6D, 0.3D, 0.6D, 0.06D);
        this.sound(SoundEvents.GENERIC_EXPLODE, at, big ? 1.4F : 0.8F, big ? 0.8F : 1.2F);
    }

    /** 노리는 자리: 상대, 터렛, 주민 가운데 하나의 둘레 */
    private Vec3 aim(double loose) {
        List<LivingEntity> targets = new ArrayList<>(this.devil.players());
        targets.addAll(this.devil.players());
        targets.addAll(this.turrets());
        targets.add(this.devil.villager);
        LivingEntity target = targets.get(this.random.nextInt(targets.size()));
        return this.devil.surface(target.position().add((this.random.nextDouble() - 0.5D) * loose * 2.0D, 0.0D, (this.random.nextDouble() - 0.5D) * loose * 2.0D));
    }

    // ── 불덩이 비 ──

    private void fireRain(int count, double seconds) {
        for (int i = 0; i < count; i++) {
            Vec3 at = i % 3 == 2 ? this.devil.around(2.0D, 12.0D) : this.aim(2.5D);
            double start = i * seconds / count;
            this.scenery.later(start, () -> this.warn(at, 2.0D, 1.3D));
            this.scenery.later(start + 0.4D, () -> this.scenery.fly(new ItemStack(Items.FIRE_CHARGE), at.add(3.0D, 14.0D, 2.0D), at, 2.2D, 0.9D, 0.0D));
            this.scenery.later(start + 1.35D, () -> {
                this.boom(at, false);
                this.blast(at, 2.0D, 6.0D).forEach(victim -> {
                    if (victim instanceof ServerPlayer) victim.setSecondsOnFire(2);
                });
            });
        }
    }

    // ── 부하 소환 ──

    private void minions() {
        this.devil.say("minions", ChatFormatting.RED);
        for (int i = 0; i < 10; i++) {
            Mob mob = (i < 7 ? EntityType.ZOMBIE : EntityType.HUSK).create(this.level);
            if (mob == null) continue;
            Vec3 at = this.devil.around(9.0D, 14.0D);
            mob.moveTo(at.x, at.y, at.z, this.random.nextFloat() * 360.0F, 0.0F);
            mob.finalizeSpawn(this.level, this.level.getCurrentDifficultyAt(mob.blockPosition()), MobSpawnType.EVENT, null, null);
            if (!this.devil.villager.enlist(mob)) continue;
            this.minions.add(mob);
            this.level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.8D, at.z, 12, 0.3D, 0.6D, 0.3D, 0.02D);
        }
        this.sound(SoundEvents.EVOKER_PREPARE_SUMMON, this.devil.position(), 1.5F, 0.7F);
    }

    // ── 저주 카드 ──

    /** 카드 여섯 장이 땅에 꽂힙니다. 별 카드를 누르면 세지고, 저주 카드는 건드리거나 놔두면 터집니다. */
    private void cards() {
        ServerPlayer player = this.devil.challenger();
        Vec3 center = player == null ? this.devil.villager.position() : player.position();
        int star = this.random.nextInt(6);
        double turn = this.random.nextDouble() * Math.PI;
        for (int i = 0; i < 6; i++) {
            double a = turn + i * Math.PI / 3.0D;
            Vec3 at = this.devil.surface(center.add(Math.cos(a) * 3.6D, 0.0D, Math.sin(a) * 3.6D));
            boolean good = i == star;
            boolean[] done = {false};
            RouletteProp[] card = new RouletteProp[1];
            float yaw = (float) Math.toDegrees(Mth.atan2(-(center.x - at.x), center.z - at.z));
            card[0] = this.scenery.target(good ? "card_good_hard" : "card_bad_hard", this.devil.position().add(0.0D, 3.5D, 0.0D), yaw, 1.1D, one -> {
                if (done[0]) return;
                done[0] = true;
                if (good) this.star(one, card[0]);
                else this.curse(card[0]);
            });
            this.scenery.label(card[0], new TranslatableComponent("changmin_villager_turret.dare.duel." + (good ? "star_card" : "curse_card")).withStyle(good ? ChatFormatting.YELLOW : ChatFormatting.RED));
            this.scenery.move(card[0], at.add(0.0D, 0.15D, 0.0D), 0.7D + i * 0.08D, 1.5D);
            this.scenery.later(6.0D + (good ? 0.0D : i * 0.15D), () -> {
                if (done[0]) return;
                done[0] = true;
                if (good) this.fade(card[0]);
                else this.curse(card[0]);
            });
            if (!good) this.scenery.later(4.6D, () -> {
                if (!done[0]) this.warn(at, 2.2D, 1.4D);
            });
        }
        this.sound(SoundEvents.BOOK_PAGE_TURN, center, 2.0F, 0.7F);
    }

    private void star(ServerPlayer player, RouletteProp card) {
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 300, 2));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        this.level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, card.getX(), card.getY() + 0.8D, card.getZ(), 40, 0.3D, 0.5D, 0.3D, 0.3D);
        this.sound(SoundEvents.PLAYER_LEVELUP, card.position(), 1.0F, 1.6F);
        this.devil.say("star", ChatFormatting.YELLOW, player.getDisplayName());
        this.fade(card);
    }

    private void curse(RouletteProp card) {
        this.boom(card.position(), false);
        for (LivingEntity victim : this.blast(card.position(), 2.2D, 6.0D)) if (victim instanceof ServerPlayer) victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
        card.discard();
    }

    private void fade(RouletteProp prop) {
        this.scenery.puff(prop.position(), 0.8D);
        prop.discard();
    }

    // ── 굴러오는 룰렛 ──

    private void roller() {
        ServerPlayer player = this.devil.challenger();
        List<AbstractTurretEntity> turrets = this.turrets();
        LivingEntity target = player != null && (turrets.isEmpty() || this.random.nextBoolean()) ? player : turrets.isEmpty() ? this.devil.villager : turrets.get(this.random.nextInt(turrets.size()));
        Vec3 way = target.position().subtract(this.devil.position()).multiply(1.0D, 0.0D, 1.0D);
        way = way.lengthSqr() < 0.01D ? new Vec3(1.0D, 0.0D, 0.0D) : way.normalize();
        Vec3 from = this.devil.position().add(way.scale(2.0D));
        double length = 24.0D;
        Vec3 line = way;
        for (int k = 0; k < 4; k++) this.scenery.later(k * 0.25D, () -> {
            for (double d = 0.0D; d < length; d += 0.7D) {
                Vec3 at = this.devil.surface(from.add(line.scale(d)));
                this.level.sendParticles(RED, at.x, at.y + 0.12D, at.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        });
        float yaw = (float) Math.toDegrees(Mth.atan2(-way.x, way.z));
        this.scenery.later(1.1D, () -> {
            RouletteProp wheel = this.scenery.wheel(from, yaw + 90.0F, 0.85D, Arrays.stream(Attack.values()).mapToInt(attack -> attack.icon.ordinal()).toArray());
            this.scenery.spin(wheel, 0, -1.0D);
            Set<LivingEntity> struck = new HashSet<>();
            int steps = 48;
            for (int i = 1; i <= steps; i++) {
                double far = length * i / steps;
                boolean last = i == steps;
                this.scenery.later(i * 0.05D, () -> {
                    Vec3 at = this.devil.surface(from.add(line.scale(far)));
                    wheel.setPos(at.x, at.y, at.z);
                    if (this.random.nextInt(3) == 0) this.sound(SoundEvents.WOOD_STEP, at, 1.5F, 0.6F);
                    for (LivingEntity victim : Foes.around(this.level, at, 1.7D, 4.0D, false)) {
                        if (!struck.add(victim)) continue;
                        this.hit(victim, 9.0D);
                        if (victim instanceof ServerPlayer) Foes.fling(victim, at, 0.9D, 0.5D);
                    }
                    if (last) {
                        this.boom(at, false);
                        wheel.discard();
                    }
                });
            }
        });
    }

    // ── 터렛 낮잠, 자리 바꾸기 ──

    private void rest(AbstractTurretEntity turret, Look.Badge why, int ticks) {
        this.rests.computeIfAbsent(turret, key -> new HashMap<>()).put(why, this.level.getGameTime() + ticks);
        Looks.badge(turret, why, true);
    }

    private void tickRests() {
        long now = this.level.getGameTime();
        this.rests.forEach((turret, whys) -> {
            whys.entrySet().removeIf(entry -> {
                if (entry.getValue() > now && Looks.of(turret).has(entry.getKey())) return false;
                Looks.badge(turret, entry.getKey(), false);
                return true;
            });
            if (!whys.isEmpty()) turret.setTarget(null);
        });
        this.rests.values().removeIf(Map::isEmpty);
    }

    private void nap() {
        List<AbstractTurretEntity> turrets = new ArrayList<>(this.turrets());
        for (int i = 0; i < 2 && !turrets.isEmpty(); i++) {
            AbstractTurretEntity turret = turrets.remove(this.random.nextInt(turrets.size()));
            this.rest(turret, Look.Badge.NAP, NAP_TICKS);
            this.level.sendParticles(ParticleTypes.CLOUD, turret.getX(), turret.getY() + turret.getBbHeight() + 0.2D, turret.getZ(), 6, 0.2D, 0.1D, 0.2D, 0.01D);
            this.sound(SoundEvents.FOX_SLEEP, turret.position(), 1.2F, 1.0F);
        }
        this.devil.say("nap", ChatFormatting.YELLOW);
    }

    private void swap() {
        List<AbstractTurretEntity> turrets = new ArrayList<>(this.turrets());
        turrets.removeIf(turret -> CarryMode.isOn(turret) || turret.getBbWidth() >= 1.5F || turret.isNoGravity());
        if (turrets.size() < 2) return;
        AbstractTurretEntity a = turrets.remove(this.random.nextInt(turrets.size()));
        AbstractTurretEntity b = turrets.remove(this.random.nextInt(turrets.size()));
        Vec3 from = a.position();
        this.homes.putIfAbsent(a, from);
        this.homes.putIfAbsent(b, b.position());
        this.jump(a, b.position());
        this.jump(b, from);
        this.devil.say("swap", ChatFormatting.YELLOW, a.getType().getDescription(), b.getType().getDescription());
    }

    private void jump(AbstractTurretEntity turret, Vec3 to) {
        this.level.sendParticles(ParticleTypes.PORTAL, turret.getX(), turret.getY() + 1.0D, turret.getZ(), 40, 0.4D, 0.8D, 0.4D, 0.4D);
        turret.teleportTo(to.x, to.y, to.z);
        this.sound(SoundEvents.ENDERMAN_TELEPORT, to, 1.0F, 0.9F);
    }

    // ── 도장 내려찍기 ──

    private void stamp() {
        Vec3 at = this.aim(1.0D);
        this.warn(at, 3.8D, 1.0D);
        RouletteProp stamp = this.scenery.decor("roulette/stamp_hard", "idle", at.add(0.0D, 11.0D, 0.0D), this.devil.yBodyRot, 4.5D, 50);
        this.scenery.later(0.75D, () -> this.scenery.move(stamp, at, 0.3D, 0.0D));
        this.scenery.later(1.1D, () -> {
            this.boom(at, true);
            this.sound(SoundEvents.ANVIL_LAND, at, 1.5F, 0.5F);
            for (LivingEntity victim : this.blast(at, 3.8D, 10.0D)) if (victim instanceof AbstractTurretEntity turret) this.rest(turret, Look.Badge.SCARED, STOP_TICKS);
        });
    }

    // ── 주사위 폭탄 ──

    private void dice() {
        Vec3 at = this.aim(1.5D);
        int pips = 1 + this.random.nextInt(6);
        double reach = 1.6D + pips * 0.6D;
        int[] hits = {0};
        boolean[] done = {false};
        RouletteProp[] dice = new RouletteProp[1];
        dice[0] = this.scenery.target("devil_dice", this.devil.position().add(0.0D, 3.5D, 0.0D), this.devil.yBodyRot, 1.5D, player -> {
            if (done[0]) return;
            this.sound(SoundEvents.BONE_BLOCK_HIT, dice[0].position(), 1.2F, 0.7F + hits[0] * 0.2F);
            if (++hits[0] < 3) return;
            done[0] = true;
            this.sound(SoundEvents.BONE_BLOCK_BREAK, dice[0].position(), 1.5F, 0.8F);
            this.level.sendParticles(ParticleTypes.CRIT, dice[0].getX(), dice[0].getY() + 0.7D, dice[0].getZ(), 30, 0.4D, 0.4D, 0.4D, 0.3D);
            this.fade(dice[0]);
        });
        this.scenery.move(dice[0], at, 1.0D, 3.0D);
        this.scenery.later(1.05D, () -> {
            if (done[0]) return;
            this.scenery.play(dice[0], "still", null);
            this.sound(SoundEvents.BONE_BLOCK_PLACE, at, 1.5F, 0.6F);
        });
        this.warn(at, reach, 4.6D);
        for (int second = 0; second < 4; second++) {
            int left = 4 - second;
            this.scenery.later(1.0D + second, () -> {
                if (done[0]) return;
                this.scenery.label(dice[0], new TranslatableComponent("changmin_villager_turret.dare.duel.dice", pips, left).withStyle(ChatFormatting.GOLD));
                this.sound(SoundEvents.NOTE_BLOCK_HAT, at, 1.5F, 0.8F + (4 - left) * 0.25F);
            });
        }
        this.scenery.later(5.0D, () -> {
            if (done[0]) return;
            done[0] = true;
            dice[0].discard();
            this.boom(at, true);
            this.blast(at, reach, 4.0D + pips * 2.0D);
        });
    }

    // ── 셋 중 하나만 진짜 ──

    private void clones() {
        List<Vec3> spots = new ArrayList<>();
        double turn = this.random.nextDouble() * Math.PI * 2.0D;
        for (int i = 0; i < 3; i++) {
            double a = turn + i * Math.PI * 2.0D / 3.0D;
            spots.add(this.devil.surface(this.devil.villager.position().add(Math.cos(a) * 9.0D, 0.0D, Math.sin(a) * 9.0D)));
        }
        this.scenery.puff(this.devil.position(), 2.5D);
        this.devil.hoverAt(spots.get(0));
        this.devil.copy(spots.get(1), CLONE_TICKS);
        this.devil.copy(spots.get(2), CLONE_TICKS);
        for (Vec3 spot : spots) this.scenery.puff(spot, 2.5D);
        this.sound(SoundEvents.ILLUSIONER_MIRROR_MOVE, this.devil.villager.position(), 2.0F, 0.7F);
        this.devil.say("clones", ChatFormatting.LIGHT_PURPLE);
    }

    // ── 강제 계약 ──

    /** 주민 앞에 계약서가 펼쳐지고 사슬로 체력을 빨아들입니다. 세 번 때리면 찢어집니다. */
    private void contract() {
        if (this.contract != null) return;
        LivingEntity villager = this.devil.villager;
        Vec3 way = this.devil.position().subtract(villager.position()).multiply(1.0D, 0.0D, 1.0D);
        way = way.lengthSqr() < 0.01D ? new Vec3(1.0D, 0.0D, 0.0D) : way.normalize();
        Vec3 at = this.devil.surface(villager.position().add(way.scale(3.0D)));
        float yaw = (float) Math.toDegrees(Mth.atan2(way.x, -way.z));
        this.contractHits = 0;
        this.contractEnds = this.devil.tickCount + CONTRACT_TICKS;
        this.contract = this.scenery.target("contract", at, yaw, 1.4D, player -> {
            if (this.contract == null || this.level.getGameTime() - this.contractHitAt < 6L) return;
            this.contractHitAt = this.level.getGameTime();
            this.contractHits++;
            this.scenery.play(this.contract, "hit", "idle");
            this.sound(SoundEvents.BOOK_PAGE_TURN, at, 1.5F, 0.6F);
            this.sound(SoundEvents.CHAIN_BREAK, at, 1.2F, 0.8F);
            this.label();
            if (this.contractHits < 3) return;
            this.devil.say("contract_torn", ChatFormatting.GREEN);
            this.fade(this.contract);
            this.contract = null;
        });
        this.label();
        this.sound(SoundEvents.CHAIN_PLACE, at, 2.0F, 0.6F);
        this.devil.say("contract", ChatFormatting.RED);
    }

    private void label() {
        this.scenery.label(this.contract, new TranslatableComponent("changmin_villager_turret.dare.duel.contract", 3 - this.contractHits).withStyle(ChatFormatting.RED));
    }

    private void tickContract() {
        if (this.contract == null) return;
        LivingEntity villager = this.devil.villager;
        if (this.devil.tickCount > this.contractEnds || this.contract.isRemoved()) {
            this.contract.discard();
            this.contract = null;
            return;
        }
        if (this.devil.tickCount % 5 == 0) {
            Vec3 from = this.contract.position().add(0.0D, 1.1D, 0.0D);
            Vec3 way = villager.position().add(0.0D, 1.0D, 0.0D).subtract(from);
            for (int i = 0; i <= 8; i++) {
                Vec3 at = from.add(way.scale(i / 8.0D));
                this.level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y - Math.sin(Math.PI * i / 8.0D) * 0.3D, at.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
        if (this.devil.tickCount % 20 == 0) this.hit(villager, Math.max(1.0D, villager.getMaxHealth() * 0.03D));
    }

    // ── 걷기 ──

    void close() {
        if (this.closed) return;
        this.closed = true;
        this.next.clear();
        if (this.scenery != null) this.scenery.end();
        this.rests.forEach((turret, whys) -> whys.keySet().forEach(why -> Looks.badge(turret, why, false)));
        this.rests.clear();
        this.homes.forEach((turret, home) -> {
            if (turret.isAlive() && !CarryMode.isOn(turret)) this.jump(turret, home);
        });
        this.homes.clear();
        this.minions.stream().filter(Entity::isAlive).forEach(mob -> {
            this.level.sendParticles(ParticleTypes.POOF, mob.getX(), mob.getY() + 1.0D, mob.getZ(), 10, 0.3D, 0.5D, 0.3D, 0.02D);
            mob.discard();
        });
        this.minions.clear();
    }
}
