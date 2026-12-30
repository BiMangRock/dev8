package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.api.ShotUpgrades;
import changmin.changmin_villager_turret.combat.fx.FxAction;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningShockEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie_commander.ZombieCommanderMaggotEntity;
import changmin.changmin_villager_turret.registry.ModEffects;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import com.mojang.logging.LogUtils;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 강화 투사체가 맞은 자리에 남기는 효과 12가지.
 * 시각(초)은 도안의 움직임에 맞춘 값이라, 모델을 바꾸지 않는 한 고치지 않습니다.
 */
public final class Fields {

    /** 공간 균열은 도안에서 길이 10블록, 폭은 이만큼 */
    private static final double RIFT_HALF_LENGTH = 5.0D;
    private static final double RIFT_HALF_WIDTH = 1.6D;

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Map<ServerLevel, List<FxEntity>> BIG = new WeakHashMap<>();

    private Fields() {}

    /** 맞은 자리에 효과를 엽니다. */
    public static void open(ServerLevel level, ShotKind kind, int stage, Vec3 hit, @Nullable Entity victim, Vec3 motion, @Nullable Entity owner) {
        Vec3 at = Foes.ground(level, hit, victim);
        boolean plus = stage >= ShotUpgrades.PLUS && Plus.has(kind);
        if (plus && Plus.takeOver(kind) == 0.0D) {
            if (Plus.open(level, kind, stage, at, owner)) return;
        } else if (plus) {
            // 강화 효과가 끝나 갈 때 가운데에서 흔적이 이어받습니다
            double from = Plus.takeOver(kind);
            FxAction base = action(kind, victim);
            FxEntity fx = FxEntity.once(level, kind.field, at, 0.0F, Plus.baseSeconds(kind), owner, (self, world) -> {
                base.tick(self, world);
                if (self.at(from)) Plus.open(world, kind, stage, at, self.owner());
            }).takenOverAt(from);
            big(level, fx).spawn();
            return;
        }
        FxEntity fx = FxEntity.once(level, kind.field, at, 0.0F, kind.seconds, owner, action(kind, victim));
        big(level, fx).spawn();
    }

    /** 공간 균열: 검귀가 지나갈 길을 따라 놓입니다. */
    static void openRift(ServerLevel level, Vec3 start, Vec3 motion, @Nullable Entity owner) {
        Vec3 along = new Vec3(motion.x, 0.0D, motion.z);
        if (along.lengthSqr() < 1.0E-6D) return;
        along = along.normalize();
        Vec3 middle = Foes.ground(level, start.add(along.scale(RIFT_HALF_LENGTH + 1.0D)), owner);
        FxEntity fx = FxEntity.once(level, ShotKind.GHOUL.field, middle, yawOfX(along), ShotKind.GHOUL.seconds, owner, rift(along));
        big(level, fx).spawn();
    }

    /** 모델의 +X쪽이 이 방향을 보게 하는 각도 */
    static float yawOfX(Vec3 direction) {
        return (float) Math.toDegrees(Math.atan2(direction.z, direction.x));
    }

    /** 큰 효과의 수를 셉니다. 한도를 넘으면 오래된 것부터 사라집니다. */
    static FxEntity big(ServerLevel level, FxEntity fx) {
        List<FxEntity> list = BIG.computeIfAbsent(level, key -> new ArrayList<>());
        list.removeIf(Entity::isRemoved);
        list.add(fx);
        LOGGER.debug("효과 {} 자리 {} 주인 {}", fx.model(), fx.blockPosition().toShortString(), fx.owner());
        while (list.size() > CombatConfig.MAX_EFFECTS.get()) list.remove(0).discard();
        return fx;
    }

    private static FxAction action(ShotKind kind, @Nullable Entity victim) {
        return switch (kind) {
            case FROST -> frost();
            case POISON -> toadstools();
            case WATER -> whirlpool();
            case ARROW -> arrowRain();
            case PLASMA -> blackHole();
            case HEART -> garden();
            case BOLT -> thunder(victim);
            case FIRE -> flamePillar();
            case MAGGOT -> maggotNest();
            case LIGHT -> lightBrand(victim);
            case BONE -> boneCage();
            case GHOUL -> FxAction.NONE; // openRift가 따로 놓습니다
        };
    }

    // ───────────────────── 함께 쓰는 것 ─────────────────────

    static double radius() {
        return CombatConfig.FIELD_RADIUS.get();
    }

    static List<LivingEntity> enemies(FxEntity fx, double radius, double height) {
        return Foes.around(fx.level(), fx.position(), radius, height, true);
    }

    static List<LivingEntity> allies(FxEntity fx, double radius, double height) {
        return Foes.around(fx.level(), fx.position(), radius, height, false);
    }

    static void harm(FxEntity fx, LivingEntity victim, double amount) {
        Foes.hurt(victim, fx, fx.owner(), amount * CombatConfig.FIELD_DAMAGE.get());
    }

    private static void harmAlly(FxEntity fx, LivingEntity victim, double amount) {
        Foes.hurt(victim, fx, fx.owner(), amount * CombatConfig.ENEMY_FIELD_DAMAGE.get());
    }

    static void sound(FxEntity fx, SoundEvent sound, float volume, float pitch) {
        fx.level().playSound(null, fx.getX(), fx.getY(), fx.getZ(), sound, SoundSource.NEUTRAL, volume, pitch);
    }

    static void burst(ServerLevel level, FxEntity fx, ParticleOptions particle, int count, double height, double spread, double speed) {
        level.sendParticles(particle, fx.getX(), fx.getY() + height, fx.getZ(), count, spread, height * 0.5D, spread, speed);
    }

    static double distance(FxEntity fx, Entity entity) {
        return Math.hypot(entity.getX() - fx.getX(), entity.getZ() - fx.getZ());
    }

    static boolean every(FxEntity fx, int ticks) {
        return fx.tickCount % ticks == 0;
    }

    static boolean between(FxEntity fx, double from, double to) {
        return fx.age() >= from && fx.age() < to;
    }

    // ───────────────────── 아군의 8가지 ─────────────────────

    /** 서리 결계: 서리가 바깥으로 번지며 닿는 차례로 얼린다. */
    private static FxAction frost() {
        Set<LivingEntity> touched = new HashSet<>();
        return (fx, level) -> {
            if (fx.at(0.05D)) sound(fx, SoundEvents.POWDER_SNOW_BREAK, 1.5F, 0.7F);
            double reach = (fx.age() - 0.55D) / 0.208D;
            if (reach > 0.0D && fx.age() < 4.0D) {
                for (LivingEntity victim : enemies(fx, Math.min(radius(), reach), 3.0D)) {
                    if (!touched.add(victim)) continue;
                    harm(fx, victim, 3.0D);
                    Frozen.freezeInShell(victim, CombatConfig.FREEZE_SECONDS.get());
                    victim.playSound(SoundEvents.GLASS_PLACE, 1.0F, 1.4F);
                }
            }
            if (between(fx, 0.5D, 4.2D) && every(fx, 4)) burst(level, fx, ParticleTypes.SNOWFLAKE, 3, 0.5D, 1.4D, 0.02D);
        };
    }

    /** 독버섯 숲: 자라며 밀어내고, 포자로 갉다가 한꺼번에 터진다. */
    private static FxAction toadstools() {
        return (fx, level) -> {
            if (fx.at(0.6D)) {
                sound(fx, SoundEvents.FUNGUS_BREAK, 1.5F, 0.6F);
                for (LivingEntity victim : enemies(fx, 1.7D, 3.0D)) if (!Foes.isBoss(victim)) Foes.fling(victim, fx.position(), 0.25D, 0.35D);
            }
            if (between(fx, 1.5D, 3.5D) && every(fx, 10)) {
                for (LivingEntity victim : enemies(fx, radius(), 3.0D)) {
                    harm(fx, victim, 0.5D);
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2, false, false));
                }
                burst(level, fx, ParticleTypes.SPORE_BLOSSOM_AIR, 6, 1.2D, 1.5D, 0.0D);
            }
            if (fx.at(3.55D)) {
                sound(fx, SoundEvents.PUFFER_FISH_BLOW_OUT, 2.0F, 0.6F);
                for (LivingEntity victim : enemies(fx, radius(), 3.5D)) {
                    harm(fx, victim, 7.0D);
                    if (!Foes.isBoss(victim)) Foes.fling(victim, fx.position(), 0.35D, 0.3D);
                }
            }
        };
    }

    /** 소용돌이: 물기둥이 적을 띄워 빙빙 돌리다 떨어뜨린다. */
    private static FxAction whirlpool() {
        return (fx, level) -> {
            if (fx.at(0.3D)) sound(fx, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.5F, 0.7F);
            if (between(fx, 0.45D, 4.1D)) {
                int index = 0;
                for (LivingEntity victim : enemies(fx, radius(), 6.0D)) {
                    if (!Foes.isBoss(victim)) spin(fx, victim, 1.7D, 1.2D + (index++ % 5) * 0.6D, 0.17D);
                    if (every(fx, 10)) harm(fx, victim, 1.0D);
                }
                if (every(fx, 12)) sound(fx, SoundEvents.PLAYER_SWIM, 0.8F, 0.7F);
            }
            if (fx.at(4.1D)) {
                sound(fx, SoundEvents.GENERIC_SPLASH, 1.5F, 0.6F);
                for (LivingEntity victim : enemies(fx, radius(), 6.0D)) harm(fx, victim, 4.0D);
            }
        };
    }

    /** 가운데를 끼고 돌립니다. turn은 틱마다 도는 각도(라디안) */
    static void spin(FxEntity fx, LivingEntity victim, double ring, double height, double turn) {
        double angle = Math.atan2(victim.getZ() - fx.getZ(), victim.getX() - fx.getX()) - turn;
        double r = distance(fx, victim) * 0.85D + ring * 0.15D;
        Foes.pull(victim, new Vec3(fx.getX() + Math.cos(angle) * r, fx.getY() + height, fx.getZ() + Math.sin(angle) * r), 0.5D, 0.7D);
    }

    /** 화살비: 세 번 쏟아지고 마지막에 큰 화살이 떨어진다. */
    private static FxAction arrowRain() {
        return (fx, level) -> {
            // 맞고 밀려나면 마지막 큰 화살을 벗어나므로, 쏟아지는 동안 발을 묶습니다
            if (between(fx, 0.3D, 2.35D) && every(fx, 4)) {
                for (LivingEntity victim : enemies(fx, radius(), 4.0D)) victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, Foes.isBoss(victim) ? 1 : 5, false, false));
            }
            for (double wave : new double[]{0.7D, 1.35D, 1.95D}) {
                if (!fx.at(wave)) continue;
                sound(fx, SoundEvents.ARROW_HIT, 1.2F, 0.8F);
                for (LivingEntity victim : enemies(fx, radius(), 4.0D)) {
                    harm(fx, victim, 2.0D);
                    victim.setDeltaMovement(0.0D, Math.min(0.0D, victim.getDeltaMovement().y), 0.0D);
                }
            }
            if (fx.at(2.35D)) {
                sound(fx, SoundEvents.TRIDENT_HIT_GROUND, 1.8F, 0.6F);
                burst(level, fx, ParticleTypes.CRIT, 30, 0.6D, 1.2D, 0.3D);
                for (LivingEntity victim : enemies(fx, radius(), 4.0D)) {
                    harm(fx, victim, 6.0D);
                    if (!Foes.isBoss(victim)) Foes.fling(victim, fx.position(), 0.45D, 0.35D);
                }
            }
        };
    }

    /** 작은 블랙홀: 끌어모았다가 터뜨린다. */
    private static FxAction blackHole() {
        return (fx, level) -> {
            if (fx.at(0.4D)) sound(fx, SoundEvents.PORTAL_TRIGGER, 0.5F, 1.6F);
            if (between(fx, 0.45D, 2.85D)) {
                double rise = Math.max(0.0D, fx.age() - 1.2D) * 0.8D;
                for (LivingEntity victim : enemies(fx, radius() + 1.0D, 4.0D)) {
                    if (!Foes.isBoss(victim)) spinInto(fx, victim, rise);
                }
            }
            if (fx.at(2.9D)) {
                sound(fx, SoundEvents.GENERIC_EXPLODE, 1.5F, 1.4F);
                burst(level, fx, ParticleTypes.DRAGON_BREATH, 40, 1.2D, 0.5D, 0.15D);
                for (LivingEntity victim : enemies(fx, radius() + 0.5D, 4.0D)) {
                    harm(fx, victim, 10.0D);
                    if (!Foes.isBoss(victim)) Foes.fling(victim, fx.position(), 0.6D, 0.5D);
                }
            }
        };
    }

    private static void spinInto(FxEntity fx, LivingEntity victim, double height) {
        double angle = Math.atan2(victim.getZ() - fx.getZ(), victim.getX() - fx.getX()) + 0.14D;
        double r = Math.max(0.2D, distance(fx, victim) * 0.95D);
        Foes.pull(victim, new Vec3(fx.getX() + Math.cos(angle) * r, fx.getY() + height, fx.getZ() + Math.sin(angle) * r), 0.5D, 0.45D);
    }

    /** 치유 꽃밭: 안에 있는 아군이 계속 회복한다. */
    private static FxAction garden() {
        return (fx, level) -> {
            if (fx.at(0.3D)) sound(fx, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 1.0F);
            if (between(fx, 0.7D, 4.8D) && every(fx, 10)) {
                for (LivingEntity friend : allies(fx, radius(), 3.0D)) {
                    if (friend.getHealth() >= friend.getMaxHealth()) continue;
                    friend.heal(CombatConfig.GARDEN_HEAL.get().floatValue());
                    level.sendParticles(ModParticles.HEAL_HEART.get(), friend.getX(), friend.getY() + friend.getBbHeight() + 0.2D, friend.getZ(), 1, 0.2D, 0.1D, 0.2D, 0.0D);
                }
            }
        };
    }

    /** 낙뢰: 첫 벼락은 과녁에 꽂히고, 되칠 때마다 옆 적에게 튄다. */
    private static FxAction thunder(@Nullable Entity first) {
        double[] jumps = {0.86D, 0.99D, 1.12D, 1.3D};
        Set<LivingEntity> struck = new HashSet<>();
        return (fx, level) -> {
            if (fx.at(0.8D)) {
                level.playSound(null, fx.getX(), fx.getY(), fx.getZ(), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.NEUTRAL, 1.5F, 1.2F);
                sound(fx, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.5F, 1.0F);
                List<LivingEntity> close = enemies(fx, 1.5D, 5.0D);
                LivingEntity target = close.contains(first) ? (LivingEntity) first : close.isEmpty() ? null : close.get(0);
                if (target != null) strike(fx, target, struck, 10.0D);
            }
            for (double jump : jumps) {
                if (!fx.at(jump)) continue;
                enemies(fx, radius() + 1.0D, 5.0D).stream().filter(e -> !struck.contains(e))
                        .min(Comparator.comparingDouble(e -> distance(fx, e))).ifPresent(e -> strike(fx, e, struck, 5.0D));
            }
        };
    }

    private static void strike(FxEntity fx, LivingEntity victim, Set<LivingEntity> struck, double amount) {
        struck.add(victim);
        harm(fx, victim, amount);
        victim.addEffect(new MobEffectInstance(ModEffects.STUN.get(), Foes.isBoss(victim) ? 10 : 25));
        LightningShockEntity.attach(victim);
    }

    /** 불기둥: 불길이 적을 휘감아 띄우고 태운다. */
    private static FxAction flamePillar() {
        return (fx, level) -> {
            if (fx.at(0.74D)) {
                sound(fx, SoundEvents.FIRECHARGE_USE, 2.0F, 0.5F);
                for (LivingEntity victim : enemies(fx, radius(), 5.0D)) harm(fx, victim, 4.0D);
            }
            if (between(fx, 0.74D, 3.2D)) {
                int index = 0;
                for (LivingEntity victim : enemies(fx, radius(), 6.0D)) {
                    if (!Foes.isBoss(victim)) spin(fx, victim, 2.0D, 1.8D + (index++ % 5) * 0.45D, 0.1D);
                    victim.setSecondsOnFire(4);
                    if (every(fx, 10)) harm(fx, victim, 1.0D);
                }
                if (every(fx, 8)) sound(fx, SoundEvents.FIRE_AMBIENT, 1.5F, 0.8F);
            }
        };
    }

    // ───────────────────── 좀비 진영의 4가지 ─────────────────────

    /** 구더기 알집: 부풀다 터지며 구더기가 나온다. */
    private static FxAction maggotNest() {
        return (fx, level) -> {
            for (double beat : new double[]{0.95D, 1.4D, 1.75D}) if (fx.at(beat)) sound(fx, SoundEvents.SLIME_SQUISH, 1.0F, 0.5F);
            if (!fx.at(2.2D)) return;
            sound(fx, SoundEvents.SLIME_BLOCK_BREAK, 1.8F, 0.6F);
            for (LivingEntity victim : allies(fx, radius(), 3.0D)) harmAlly(fx, victim, 2.0D);
            Entity owner = fx.owner();
            for (int i = 0; i < CombatConfig.NEST_MAGGOTS.get(); i++) {
                ZombieCommanderMaggotEntity maggot = new ZombieCommanderMaggotEntity(ModEntityTypes.COMMANDER_MAGGOT.get(), level);
                double angle = Math.PI * 2.0D * i / CombatConfig.NEST_MAGGOTS.get();
                maggot.moveTo(fx.getX(), fx.getY() + 0.6D, fx.getZ(), (float) Math.toDegrees(angle), 0.0F);
                maggot.setDeltaMovement(Math.cos(angle) * 0.25D, 0.35D, Math.sin(angle) * 0.25D);
                maggot.setLifeTicks(200);
                if (owner != null) maggot.setOwner(owner.getUUID());
                level.addFreshEntity(maggot);
            }
        };
    }

    /** 빛의 낙인: 낙인이 찍힌 자리에 잠시 뒤 빛기둥이 떨어진다. */
    private static FxAction lightBrand(@Nullable Entity branded) {
        return (fx, level) -> {
            if (branded != null && branded.isAlive() && fx.age() < 1.0D) {
                Vec3 at = Foes.ground(level, branded.position(), branded);
                fx.setPos(at.x, at.y, at.z);
            }
            if (fx.at(0.4D)) sound(fx, SoundEvents.BEACON_ACTIVATE, 1.0F, 1.6F);
            if (fx.at(1.7D)) {
                sound(fx, SoundEvents.BEACON_DEACTIVATE, 1.5F, 1.4F);
                for (LivingEntity victim : allies(fx, 1.5D, 6.0D)) harmAlly(fx, victim, 5.0D);
            }
            if (between(fx, 1.75D, 3.6D) && every(fx, 10)) for (LivingEntity victim : allies(fx, 1.0D, 6.0D)) harmAlly(fx, victim, 1.0D);
        };
    }

    /** 공간 균열: 찢어진 채 남아 있다가 한 번 더 터진다. */
    private static FxAction rift(Vec3 along) {
        return (fx, level) -> {
            if (fx.at(0.36D)) sound(fx, SoundEvents.PORTAL_TRIGGER, 0.4F, 1.9F);
            if (!fx.at(2.8D)) return;
            sound(fx, SoundEvents.GENERIC_EXPLODE, 1.2F, 1.6F);
            for (LivingEntity victim : allies(fx, RIFT_HALF_LENGTH, 4.0D)) {
                Vec3 to = victim.position().subtract(fx.position());
                double side = Math.abs(to.x * along.z - to.z * along.x);
                if (side <= RIFT_HALF_WIDTH + victim.getBbWidth() * 0.5D) harmAlly(fx, victim, 5.0D);
            }
        };
    }

    /** 갈비뼈 감옥: 가두고 조여들다 으스러진다. */
    private static FxAction boneCage() {
        return (fx, level) -> {
            if (fx.at(0.4D)) sound(fx, SoundEvents.SKELETON_STEP, 2.0F, 0.5F);
            if (between(fx, 0.5D, 2.7D)) {
                for (LivingEntity victim : allies(fx, 1.7D, 3.0D)) victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 5, 3, false, false));
            }
            if (fx.at(2.7D)) {
                sound(fx, SoundEvents.BONE_BLOCK_BREAK, 2.0F, 0.6F);
                for (LivingEntity victim : allies(fx, 1.7D, 3.0D)) harmAlly(fx, victim, 5.0D);
            }
        };
    }
}
