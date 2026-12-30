package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.api.ShotUpgrades;
import changmin.changmin_villager_turret.combat.fx.FxAction;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import changmin.changmin_villager_turret.combat.ground.GroundSpread;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningShockEntity;
import changmin.changmin_villager_turret.registry.ModEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 강화+: 맞은 자리에 흔적이 8~10초 남습니다. 진짜 블록은 바꾸지 않고 모델로만 보여 줍니다.
 * 얼음과 독버섯은 영구 옵션(3단계)이 있으면 땅이 전용 블록으로 바뀝니다.
 * 시각(초)은 모델의 움직임에 맞춘 값입니다.
 */
final class Plus {

    /** 흔적이 이만큼 가까이 있으면 새로 만들지 않고 있던 것을 더 오래 둡니다. */
    private static final double MERGE = 3.0D;
    /** 먹구름의 벼락 모델은 +X쪽 58/16블록 떨어진 적에게 꽂힙니다. */
    private static final double BOLT_REACH = 58.0D / 16.0D;

    /**
     * @param model 흔적 모델
     * @param cover 땅을 덮는 모델
     * @param from  강화 효과가 시작되고 몇 초 뒤에 이어받는지. 0이면 강화 효과 대신 나옵니다.
     * @param off   강화 효과가 완전히 사라지는 때
     */
    private record Trace(String model, @Nullable String cover, double from, double off, double play, double stay, double end, double coverPlay, double coverEnd) {}

    private static final Map<ShotKind, Trace> TRACES = Map.of(
            ShotKind.FROST, new Trace("permafrost", "frozen_ground", 0.0D, 0.0D, 4.2D, 8.0D, 3.0D, 3.0D, 3.0D),
            ShotKind.POISON, new Trace("mushroom_farm", "mushroom_ground", 0.0D, 0.0D, 4.8D, 9.0D, 3.4D, 3.0D, 3.0D),
            ShotKind.WATER, new Trace("great_whirl", null, 0.0D, 0.0D, 5.0D, 8.0D, 4.4D, 0.0D, 0.0D),
            ShotKind.ARROW, new Trace("arrow_forest", "arrow_ground", 0.0D, 0.0D, 5.4D, 10.0D, 3.0D, 4.0D, 3.0D),
            ShotKind.PLASMA, new Trace("plasma_core", "plasma_core_ground", 2.98D, 3.75D, 2.6D, 8.0D, 2.3D, 2.6D, 2.3D),
            ShotKind.HEART, new Trace("life_tree", "life_tree_ground", 4.85D, 5.9D, 3.4D, 8.0D, 3.0D, 3.4D, 3.0D),
            ShotKind.BOLT, new Trace("storm_field", "storm_field_ground", 1.42D, 3.4D, 2.0D, 8.0D, 3.0D, 2.0D, 3.0D),
            ShotKind.FIRE, new Trace("lava_field", "lava_field_ground", 3.3D, 4.85D, 2.2D, 8.0D, 2.8D, 2.2D, 2.8D));

    /** 터렛마다 남겨 둔 흔적 */
    private static final Map<UUID, List<FxEntity>> OWNED = new HashMap<>();
    private static final Map<ServerLevel, List<FxEntity>> STANDING = new WeakHashMap<>();

    private Plus() {}

    static boolean has(ShotKind kind) {
        return TRACES.containsKey(kind);
    }

    /** 강화 효과가 사라지는 때 */
    static double baseSeconds(ShotKind kind) {
        return TRACES.get(kind).off;
    }

    static double takeOver(ShotKind kind) {
        return TRACES.get(kind).from;
    }

    /** 흔적을 남깁니다. 가까이에 같은 흔적이 있으면 그것을 더 오래 두고 false */
    static boolean open(ServerLevel level, ShotKind kind, int stage, Vec3 at, @Nullable Entity owner) {
        Trace trace = TRACES.get(kind);
        List<FxEntity> standing = STANDING.computeIfAbsent(level, key -> new ArrayList<>());
        standing.removeIf(fx -> fx.isRemoved() || fx.isEnding());
        for (FxEntity fx : standing) {
            if (!fx.model().equals(trace.model) || fx.position().distanceToSqr(at) > MERGE * MERGE) continue;
            fx.stayFor(trace.stay);
            if (fx.passenger() != null) fx.passenger().stayFor(trace.stay);
            return false;
        }
        boolean forever = stage >= ShotUpgrades.PERMANENT && (kind == ShotKind.FROST || kind == ShotKind.POISON);
        FxEntity fx = FxEntity.staying(level, trace.model, at, 0.0F, trace.play, trace.stay, trace.end, owner, action(kind, trace, forever));
        if (trace.cover != null && !forever) {
            // 덮개는 play가 짧은 만큼 stay를 길게 해서 함께 끝나게 합니다
            double wait = trace.play - trace.coverPlay;
            FxEntity cover = FxEntity.staying(level, trace.cover, at, 0.0F, trace.coverPlay, trace.stay + wait, trace.coverEnd, owner, FxAction.NONE);
            fx.carry(cover.spawn());
        }
        if (owner != null) limit(owner, kind, fx);
        standing.add(fx);
        Fields.big(level, fx).spawn();
        return true;
    }

    /** 터렛마다 흔적은 몇 개까지만. 생명의 나무는 한 그루만 둡니다. */
    private static void limit(Entity owner, ShotKind kind, FxEntity fx) {
        List<FxEntity> list = OWNED.computeIfAbsent(owner.getUUID(), key -> new ArrayList<>());
        list.removeIf(old -> old.isRemoved() || old.isEnding());
        list.add(fx);
        int most = kind == ShotKind.HEART ? 1 : CombatConfig.PLUS_PER_TURRET.get();
        while (list.size() > most) finish(list.remove(0));
        if (OWNED.size() > 200) OWNED.values().removeIf(all -> all.stream().allMatch(Entity::isRemoved));
    }

    private static void finish(FxEntity fx) {
        fx.finish();
        if (fx.passenger() != null) fx.passenger().finish();
    }

    private static FxAction action(ShotKind kind, Trace trace, boolean forever) {
        return switch (kind) {
            case FROST -> ice(trace, forever);
            case POISON -> farm(trace, forever);
            case WATER -> whirl(trace);
            case ARROW -> forest(trace);
            case PLASMA -> core();
            case HEART -> tree(trace);
            case BOLT -> storm(trace);
            case FIRE -> lava();
            default -> FxAction.NONE;
        };
    }

    private static void harm(FxEntity fx, LivingEntity victim, double amount) {
        Fields.harm(fx, victim, amount * CombatConfig.PLUS_DAMAGE.get());
    }

    private static List<LivingEntity> foes(FxEntity fx, double radius, double height) {
        return Fields.enemies(fx, radius * CombatConfig.PLUS_RADIUS.get(), height);
    }

    // ───────────────────── 얼음 ─────────────────────

    /** 얼어붙은 땅: 닿은 적이 얼음 조각상이 되고, 땅이 녹을 때 함께 풀린다. 영구 옵션이 있으면 땅도 적도 녹지 않는다. */
    private static FxAction ice(Trace trace, boolean forever) {
        Set<LivingEntity> touched = new HashSet<>();
        return (fx, level) -> {
            if (fx.at(0.05D)) Fields.sound(fx, SoundEvents.POWDER_SNOW_BREAK, 2.0F, 0.6F);
            if (fx.at(0.6D)) Fields.sound(fx, SoundEvents.GLASS_BREAK, 1.5F, 0.5F);
            double left = (fx.endAt() - fx.tickCount) * 0.05D;
            // 처음에는 서리가 번지는 만큼, 그 뒤에는 0.5초마다 새로 들어온 적을 얼립니다
            double reach = Math.min(5.0D, (fx.age() - 0.12D) / 0.12D);
            if (!fx.isEnding() && reach > 0.0D && (fx.age() < 1.0D || Fields.every(fx, 10))) {
                for (LivingEntity victim : foes(fx, reach, 3.0D)) {
                    if (!touched.add(victim)) {
                        if (Foes.isBoss(victim)) victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2, false, false));
                        continue;
                    }
                    harm(fx, victim, 4.0D);
                    if (!victim.isAlive()) continue;
                    if (Foes.isBoss(victim)) Frozen.freezeInShell(victim, 3.0D);
                    else Statues.freeze(level, victim, forever ? Double.POSITIVE_INFINITY : left + 0.4D);
                }
            }
            if (forever) grow(fx, level, GroundSpread.Kind.FROST, trace);
            else if (fx.tickCount == fx.endAt()) Fields.sound(fx, SoundEvents.GLASS_BREAK, 1.5F, 0.8F);
            if (!fx.isEnding() && Fields.every(fx, 6)) Fields.burst(level, fx, ParticleTypes.SNOWFLAKE, 3, 1.0D, 2.5D, 0.02D);
        };
    }

    /** 영구 옵션: 0.4초부터 3초에 걸쳐 땅이 바뀌고, 모델이 사라지는 자리에 장식 블록이 남습니다. */
    private static void grow(FxEntity fx, ServerLevel level, GroundSpread.Kind kind, Trace trace) {
        if (Fields.between(fx, 0.4D, 3.01D) && Fields.every(fx, 4)) {
            GroundSpread.spread(level, BlockPos.containing(fx.position()), kind, Math.min(1.0D, (fx.age() - 0.2D) / 2.6D), CombatConfig.PERMANENT_SIZE.get());
        }
        if (fx.tickCount == fx.endAt() + 20) GroundSpread.decorate(level, BlockPos.containing(fx.position()), kind, CombatConfig.PERMANENT_SIZE.get());
    }

    // ───────────────────── 독 ─────────────────────

    /** 독버섯 농장: 버섯이 터졌다가 다시 자란다. 들어온 적은 머리에도 버섯이 돋는다. */
    private static FxAction farm(Trace trace, boolean forever) {
        Map<LivingEntity, FxEntity> caps = new HashMap<>();
        return (fx, level) -> {
            if (fx.at(0.6D)) {
                Fields.sound(fx, SoundEvents.FUNGUS_BREAK, 2.0F, 0.5F);
                for (LivingEntity victim : foes(fx, 3.0D, 3.0D)) if (!Foes.isBoss(victim)) Foes.fling(victim, fx.position(), 0.3D, 0.35D);
            }
            if (fx.at(3.3D)) {
                Fields.sound(fx, SoundEvents.PUFFER_FISH_BLOW_OUT, 2.0F, 0.5F);
                for (LivingEntity victim : foes(fx, 5.0D, 3.5D)) harm(fx, victim, 8.0D);
            }
            if (fx.age() > 1.2D && !fx.isEnding() && Fields.every(fx, 10)) {
                for (LivingEntity victim : foes(fx, 5.0D, 3.0D)) {
                    harm(fx, victim, 1.0D);
                    victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1, false, false));
                    if (fx.age() > 3.5D && !caps.containsKey(victim) && caps.size() < 12) {
                        caps.put(victim, FxEntity.staying(level, "spore_cap", victim.position(), victim.yBodyRot, 1.0D, 5.0D, 0.0D, fx.owner(), FxAction.NONE)
                                .size(0.85F * victim.getBbWidth() / 0.6F).attach(victim, victim.getBbHeight() - 0.05F).spawn());
                    }
                }
                Fields.burst(level, fx, ParticleTypes.SPORE_BLOSSOM_AIR, 5, 1.5D, 2.5D, 0.0D);
            }
            if (forever) grow(fx, level, GroundSpread.Kind.POISON, trace);
        };
    }

    // ───────────────────── 물 ─────────────────────

    /** 거대한 소용돌이: 물기둥에 휩쓸린 적이 웅덩이를 돌다가 빨려 들고, 가운데에서 다시 튀어 오른다. */
    private static FxAction whirl(Trace trace) {
        return (fx, level) -> {
            if (fx.at(0.3D)) Fields.sound(fx, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 2.0F, 0.5F);
            boolean first = fx.age() < 3.4D;
            if (fx.age() > 0.4D && !fx.isEnding()) {
                int index = 0;
                for (LivingEntity victim : foes(fx, first ? 4.5D : 5.5D, 7.0D)) {
                    if (Fields.every(fx, 10)) harm(fx, victim, 1.0D);
                    if (Foes.isBoss(victim)) {
                        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 10, 2, false, false));
                        continue;
                    }
                    if (first) {
                        Fields.spin(fx, victim, 3.0D, 1.5D + (index++ % 5) * 0.8D, 0.15D);
                    } else {
                        // 4.7초에 한 바퀴: 3.4초 동안 빨려 들고 1.3초 동안 튀어 오릅니다
                        double turn = (fx.age() + victim.getId() % 5 * 0.9D) % 4.7D;
                        if (turn < 3.4D) Fields.spin(fx, victim, 4.3D - 3.7D * Math.pow(turn / 3.4D, 1.5D), 0.05D, 0.1D + 0.12D * turn / 3.4D);
                        else Fields.spin(fx, victim, 0.6D + 3.7D * (turn - 3.4D) / 1.3D, 4.5D * Math.sin((turn - 3.4D) / 1.3D * Math.PI), 0.12D);
                    }
                }
                if (Fields.every(fx, 14)) Fields.sound(fx, SoundEvents.PLAYER_SWIM, 1.2F, 0.5F);
            }
        };
    }

    // ───────────────────── 화살 ─────────────────────

    /** 화살 숲: 화살이 쏟아져 박히고, 숲에 발을 들인 적은 가시에 계속 찔린다. */
    private static FxAction forest(Trace trace) {
        return (fx, level) -> {
            for (double wave : new double[]{0.7D, 1.35D, 1.95D}) {
                if (!fx.at(wave)) continue;
                Fields.sound(fx, SoundEvents.ARROW_HIT, 1.5F, 0.7F);
                for (LivingEntity victim : foes(fx, 4.0D, 4.0D)) harm(fx, victim, 4.0D);
            }
            if (fx.at(2.0D)) Fields.sound(fx, SoundEvents.TRIDENT_HIT_GROUND, 2.0F, 0.5F);
            if (fx.age() < 3.0D || fx.isEnding() || !Fields.every(fx, 20)) return;
            int snaps = 0;
            for (LivingEntity victim : foes(fx, 5.0D, 3.0D)) {
                harm(fx, victim, 3.0D);
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2, false, false));
                if (snaps++ < 4) FxEntity.once(level, "thorn_snap", victim.position(), victim.getId() * 57 % 360, 1.0D, fx.owner(), FxAction.NONE).spawn();
            }
            if (snaps > 0) Fields.sound(fx, SoundEvents.SWEET_BERRY_BUSH_BREAK, 1.5F, 0.6F);
        };
    }

    // ───────────────────── 플라즈마 ─────────────────────

    /** 블랙홀 핵: 다가온 적을 끌어당겨 삼킨다. */
    private static FxAction core() {
        return (fx, level) -> {
            if (fx.age() < 0.8D || fx.isEnding()) {
                if (fx.tickCount == fx.endAt() + 20) {
                    Fields.sound(fx, SoundEvents.GENERIC_EXPLODE, 1.2F, 1.7F);
                    for (LivingEntity victim : foes(fx, 3.0D, 4.0D)) {
                        harm(fx, victim, 6.0D);
                        if (!Foes.isBoss(victim)) Foes.fling(victim, fx.position(), 0.5D, 0.4D);
                    }
                }
                return;
            }
            for (LivingEntity victim : foes(fx, 5.0D, 5.0D)) {
                double distance = Fields.distance(fx, victim);
                if (Fields.every(fx, 10)) harm(fx, victim, distance < 2.0D ? 3.0D : 1.0D);
                if (Foes.isBoss(victim)) continue;
                double angle = Math.atan2(victim.getZ() - fx.getZ(), victim.getX() - fx.getX()) + 0.1D;
                double r = Math.max(1.1D, distance * 0.965D);
                Foes.pull(victim, new Vec3(fx.getX() + Math.cos(angle) * r, fx.getY() + Math.max(0.0D, 3.2D - r) * 0.9D, fx.getZ() + Math.sin(angle) * r), 0.5D, 0.35D);
            }
            if (Fields.every(fx, 20)) Fields.sound(fx, SoundEvents.BEACON_AMBIENT, 1.0F, 0.5F);
        };
    }

    // ───────────────────── 하트 ─────────────────────

    /** 생명의 나무: 0.5초부터 1.15초마다 열매가 떨어져 아군을 치유한다. */
    private static FxAction tree(Trace trace) {
        return (fx, level) -> {
            if (fx.at(0.2D)) Fields.sound(fx, SoundEvents.AZALEA_LEAVES_PLACE, 2.0F, 0.7F);
            if (fx.isEnding() || fx.age() < trace.play + 0.5D) return;
            int since = (int) Math.round((fx.age() - trace.play - 0.5D) * 20.0D);
            if (since % 23 != 11) return;
            for (LivingEntity friend : Fields.allies(fx, 6.0D, 5.0D)) {
                if (friend.getHealth() >= friend.getMaxHealth()) continue;
                friend.heal(CombatConfig.TREE_HEAL.get().floatValue());
                level.sendParticles(ModParticles.HEAL_HEART.get(), friend.getX(), friend.getY() + friend.getBbHeight() + 0.2D, friend.getZ(), 2, 0.3D, 0.1D, 0.3D, 0.0D);
            }
            Fields.sound(fx, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.2F);
        };
    }

    // ───────────────────── 번개 ─────────────────────

    /** 뇌운: 1초부터 1.6초마다 가까운 적에게 벼락을 치고, 마지막 낙뢰를 치고 흩어진다. */
    private static FxAction storm(Trace trace) {
        return (fx, level) -> {
            if (fx.at(0.4D)) Fields.sound(fx, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.6F, 0.7F);
            int since = (int) Math.round((fx.age() - trace.play - 1.0D) * 20.0D);
            if (!fx.isEnding() && since >= 0 && since % 32 == 0) {
                foes(fx, 6.5D, 5.0D).stream().min(Comparator.comparingDouble(foe -> foe.hurtTime * 100.0D + Fields.distance(fx, foe)))
                        .ifPresent(foe -> strike(fx, level, foe));
            }
            if (fx.tickCount == fx.endAt() + 14) {
                FxEntity.once(level, "storm_last", fx.position(), 0.0F, 0.7D, fx.owner(), FxAction.NONE).spawn();
                Fields.sound(fx, SoundEvents.LIGHTNING_BOLT_IMPACT, 2.0F, 0.8F);
                for (LivingEntity victim : foes(fx, 3.0D, 5.0D)) {
                    harm(fx, victim, 12.0D);
                    LightningShockEntity.attach(victim);
                }
            }
        };
    }

    private static void strike(FxEntity fx, ServerLevel level, LivingEntity foe) {
        Vec3 along = new Vec3(foe.getX() - fx.getX(), 0.0D, foe.getZ() - fx.getZ());
        along = along.lengthSqr() < 0.01D ? new Vec3(1.0D, 0.0D, 0.0D) : along.normalize();
        // 벼락이 꽂히는 끝이 적의 발밑에 오도록 놓습니다
        Vec3 from = foe.position().subtract(along.scale(BOLT_REACH));
        FxEntity.once(level, "storm_bolt", from, Fields.yawOfX(along), 0.7D, fx.owner(), FxAction.NONE).spawn();
        level.playSound(null, foe, SoundEvents.LIGHTNING_BOLT_IMPACT, net.minecraft.sounds.SoundSource.NEUTRAL, 1.2F, 1.2F);
        harm(fx, foe, 8.0D);
        foe.addEffect(new MobEffectInstance(ModEffects.STUN.get(), Foes.isBoss(foe) ? 5 : 20));
        LightningShockEntity.attach(foe);
    }

    // ───────────────────── 불 ─────────────────────

    /** 용암 지대: 밟은 적이 느려지고 타오른다. */
    private static FxAction lava() {
        return (fx, level) -> {
            if (fx.at(0.3D)) Fields.sound(fx, SoundEvents.LAVA_EXTINGUISH, 1.0F, 0.6F);
            if (fx.tickCount == fx.endAt()) Fields.sound(fx, SoundEvents.LAVA_EXTINGUISH, 1.5F, 0.8F);
            if (fx.age() < 0.8D || fx.isEnding() || !Fields.every(fx, 10)) return;
            for (LivingEntity victim : foes(fx, 3.8D, 2.0D)) {
                harm(fx, victim, 2.0D);
                victim.setSecondsOnFire(4);
                victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 15, 2, false, false));
            }
            Fields.burst(level, fx, ParticleTypes.LAVA, 2, 0.4D, 2.0D, 0.0D);
            if (Fields.every(fx, 30)) Fields.sound(fx, SoundEvents.LAVA_AMBIENT, 1.0F, 0.9F);
        };
    }
}
