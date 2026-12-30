package changmin.changmin_villager_turret.rewards;

import net.minecraft.tags.DamageTypeTags;
import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.golem.GuardianIronGolem;
import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndEntity;
import changmin.changmin_villager_turret.feature.zombie.raged_angel_zombie.RagedAngelZombieEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.roulette.effect.Rules;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** 조각상 여덟 개의 효과. 같은 조각상이 여럿이어도 가장 가까운 하나만 셉니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class StatueEffects {

    /** 월드마다 지금 켜져 있는 조각상 (서버) */
    private static final Map<Level, Set<StatueBlockEntity>> ACTIVE = new WeakHashMap<>();

    private static final String STATUE_GOLEM = "cvt_rewards_statue_golem";

    private StatueEffects() {}

    static void add(StatueBlockEntity statue) {
        Level level = statue.getLevel();
        if (level != null && !level.isClientSide) ACTIVE.computeIfAbsent(level, l -> new HashSet<>()).add(statue);
    }

    static void remove(StatueBlockEntity statue) {
        Set<StatueBlockEntity> statues = ACTIVE.get(statue.getLevel());
        if (statues != null) statues.remove(statue);
    }

    /** 이 자리에 효과가 닿는 가장 가까운 조각상 */
    @Nullable
    private static StatueBlockEntity find(Level level, StatueKind kind, Vec3 pos) {
        Set<StatueBlockEntity> statues = ACTIVE.get(level);
        if (statues == null || statues.isEmpty()) return null;
        double best = Math.pow(RewardsConfig.STATUE_RADIUS.get(), 2.0D);
        StatueBlockEntity found = null;
        for (StatueBlockEntity statue : statues) {
            if (statue.kind() != kind) continue;
            double distance = pos.distanceToSqr(Vec3.atBottomCenterOf(statue.getBlockPos()));
            if (distance > best) continue;
            best = distance;
            found = statue;
        }
        return found;
    }

    /** 이 자리에 효과가 닿는 조각상이 있는지. kind가 null이면 아무것이나 */
    public static boolean isNear(ServerLevel level, @Nullable StatueKind kind, Vec3 pos) {
        if (kind != null) return find(level, kind, pos) != null;
        for (StatueKind any : StatueKind.values()) if (find(level, any, pos) != null) return true;
        return false;
    }

    /** 주민 상인상: 이 자리의 상점에서 희귀 장터가 열릴 확률에 더할 값. 근처에 없으면 0 */
    public static double rareShopBonus(ServerLevel level, BlockPos shop) {
        return find(level, StatueKind.MERCHANT_BUST, Vec3.atBottomCenterOf(shop)) == null ? 0.0D
                : RewardsConfig.SHOP_BONUS.get() * Rules.statue(level, Vec3.atBottomCenterOf(shop));
    }

    private static boolean isTurret(Entity entity) {
        return TurretOwnership.isOwnable(entity);
    }

    /** 터렛이거나 터렛이 부른 벌, 골렘, 영웅 */
    private static boolean fightsForTurrets(@Nullable Entity entity) {
        return entity instanceof IAlly && !(entity instanceof Player) && !(entity instanceof AbstractVillager);
    }

    // ───────────────────── 웨이브의 시작과 끝 ─────────────────────

    @SubscribeEvent
    public static void onWaveStarted(WaveEvent.Started event) {
        ServerLevel level = event.level();
        Vec3 center = event.villager().position();
        rechargeHearts(level, center);
        StatueBlockEntity golem = find(level, StatueKind.SLEEPING_GOLEM, center);
        if (golem != null) wakeGolem(level, golem, RewardsConfig.GOLEM_SECONDS.get() * 20);
    }

    @SubscribeEvent
    public static void onWaveEnded(WaveEvent.Ended event) {
        ServerLevel level = event.level();
        rechargeHearts(level, event.villager().position());
        AABB area = event.villager().getBoundingBox().inflate(RewardsConfig.STATUE_RADIUS.get() * 2.0D);
        Set<StatueBlockEntity> used = new HashSet<>();
        for (LivingEntity turret : level.getEntitiesOfClass(LivingEntity.class, area, e -> e.isAlive() && isTurret(e))) {
            StatueBlockEntity apple = find(level, StatueKind.GOLDEN_APPLE, turret.position());
            if (apple == null || turret.getHealth() >= turret.getMaxHealth()) continue;
            turret.heal((float) (turret.getMaxHealth() * RewardsConfig.APPLE_HEAL.get() * Rules.statue(level, turret.position())));
            level.sendParticles(ModParticles.HEAL_HEART.get(), turret.getX(), turret.getY() + 1.8D, turret.getZ(), 5, 0.4D, 0.3D, 0.4D, 0.0D);
            if (used.add(apple)) apple.play(PropBlockEntity.CLIP_GET);
        }
    }

    private static void rechargeHearts(ServerLevel level, Vec3 center) {
        double range = Math.pow(RewardsConfig.STATUE_RADIUS.get(), 2.0D);
        for (StatueBlockEntity statue : ACTIVE.getOrDefault(level, Set.of())) {
            if (statue.kind() == StatueKind.DIAMOND_HEART && center.distanceToSqr(Vec3.atBottomCenterOf(statue.getBlockPos())) <= range) {
                statue.setSpent(false);
            }
        }
    }

    /** 룰렛에서 뽑았을 때: 이미 깨어난 골렘을 끝까지 싸우게 하고, 없으면 새로 깨웁니다. */
    public static void keepGolem(ServerLevel level, Vec3 center, int ticks) {
        StatueBlockEntity statue = find(level, StatueKind.SLEEPING_GOLEM, center);
        if (statue == null) return;
        List<GuardianIronGolem> awake = level.getEntitiesOfClass(GuardianIronGolem.class, new AABB(statue.getBlockPos()).inflate(48.0D),
                golem -> golem.isAlive() && golem.getPersistentData().getBoolean(STATUE_GOLEM));
        if (awake.isEmpty()) wakeGolem(level, statue, ticks);
        else awake.forEach(golem -> golem.fightFor(ticks));
    }

    private static void wakeGolem(ServerLevel level, StatueBlockEntity statue, int ticks) {
        GuardianIronGolem golem = ModEntityTypes.GUARDIAN_IRON_GOLEM.get().create(level);
        if (golem == null) return;
        Direction facing = statue.getBlockState().getValue(PropBlock.FACING);
        BlockPos spot = statue.getBlockPos().relative(facing, 2);
        golem.moveTo(spot.getX() + 0.5D, spot.getY(), spot.getZ() + 0.5D, facing.toYRot(), 0.0F);
        if (!level.noCollision(golem)) {
            BlockPos above = statue.getBlockPos().above(2);
            golem.moveTo(above.getX() + 0.5D, above.getY(), above.getZ() + 0.5D, facing.toYRot(), 0.0F);
        }
        CompoundTag stats = new CompoundTag();
        stats.putDouble("hp", RewardsConfig.GOLEM_HEALTH.get());
        stats.putDouble("dmg", RewardsConfig.GOLEM_DAMAGE.get());
        stats.putDouble("kbRes", 1.0D);
        stats.putInt("resist", -1);
        golem.applyStats(stats);
        golem.setHealth(golem.getMaxHealth());
        golem.setPersistenceRequired();
        golem.fightFor(ticks);
        golem.getPersistentData().putBoolean(STATUE_GOLEM, true);
        level.addFreshEntity(golem);
        golem.beginRise();
        statue.play(PropBlockEntity.CLIP_GET);
        level.playSound(null, spot, SoundEvents.IRON_GOLEM_REPAIR, SoundSource.NEUTRAL, 1.0F, 0.7F);
    }

    // ───────────────────── 싸움 ─────────────────────

    /** 다이아 심장: 쓰러질 터렛을 웨이브마다 한 번 살립니다. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity turret = event.getEntity();
        if (!(turret.level() instanceof ServerLevel level) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !isTurret(turret)) return;
        StatueBlockEntity heart = find(level, StatueKind.DIAMOND_HEART, turret.position());
        if (heart == null || heart.isSpent()) return;
        heart.setSpent(true);
        event.setCanceled(true);
        turret.setHealth((float) Math.max(1.0D, Math.min(1.0D, RewardsConfig.HEART_HEALTH.get() * Rules.statue(level, turret.position())) * turret.getMaxHealth()));
        turret.invulnerableTime = 40;
        heart.play(PropBlockEntity.CLIP_GET);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, turret.getX(), turret.getY() + 1.0D, turret.getZ(), 40, 0.4D, 0.6D, 0.4D, 0.3D);
        level.playSound(null, turret.blockPosition(), SoundEvents.TOTEM_USE, SoundSource.NEUTRAL, 0.7F, 1.3F);
    }

    /** 부서진 보스 투구, 전설의 검 */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (victim.level().isClientSide || attacker == null) return;
        double bonus = 0.0D;
        if (fightsForTurrets(attacker) && find(victim.level(), StatueKind.LEGEND_SWORD, attacker.position()) != null) {
            bonus += RewardsConfig.SWORD_DAMAGE.get();
        }
        if (isBoss(victim) && IAlly.isAllyEntity(attacker) && find(victim.level(), StatueKind.BOSS_HELMET, victim.position()) != null) {
            bonus += RewardsConfig.BOSS_DAMAGE.get();
        }
        if (bonus > 0.0D) event.setAmount((float) (event.getAmount() * (1.0D + bonus * Rules.statue(victim.level(), victim.position()))));
    }

    private static boolean isBoss(LivingEntity entity) {
        return entity instanceof ZombieBossEntity || entity instanceof ApostleOfTheEndEntity || entity instanceof RagedAngelZombieEntity;
    }

    /** 황금 천사상 */
    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        LivingEntity turret = event.getEntity();
        if (turret.level().isClientSide || !isTurret(turret)) return;
        if (find(turret.level(), StatueKind.GOLDEN_TOTEM, turret.position()) != null) {
            event.setAmount((float) (event.getAmount() * (1.0D + RewardsConfig.HEAL_BONUS.get() * Rules.statue(turret.level(), turret.position()))));
        }
    }

    /** 크리퍼: 블록은 부수지 않고 적만 밀어냅니다. */
    static void tickCreeper(Level level, BlockPos pos, BlockState state, StatueBlockEntity statue) {
        long now = level.getGameTime();
        if (now % 10 != 0 || now < statue.readyAt()) return;
        Vec3 center = Vec3.atBottomCenterOf(pos);
        if (find(level, StatueKind.CREEPER, center) != statue) return;
        double range = RewardsConfig.CREEPER_RANGE.get();
        List<LivingEntity> enemies = level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(range), StatueEffects::isEnemy);
        if (enemies.isEmpty()) return;
        statue.setReadyAt(now + Math.round(RewardsConfig.CREEPER_SECONDS.get() * 20L * Rules.creeperRest(level, center)));
        statue.play(PropBlockEntity.CLIP_GET);
        for (LivingEntity enemy : enemies) {
            enemy.hurt(enemy.damageSources().magic(), (float) (RewardsConfig.CREEPER_DAMAGE.get() * Rules.statue(level, center)));
            enemy.knockback(1.6D, center.x - enemy.getX(), center.z - enemy.getZ());
        }
        ((ServerLevel) level).sendParticles(ParticleTypes.EXPLOSION, center.x, center.y + 1.0D, center.z, 6, 1.2D, 0.6D, 1.2D, 0.0D);
        level.playSound(null, pos, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 0.7F, 1.3F);
    }

    private static boolean isEnemy(LivingEntity entity) {
        return entity.isAlive() && !IAlly.isAllyEntity(entity) && (IZombieTribe.isZombieTribe(entity) || entity instanceof Enemy);
    }
}
