package changmin.changmin_villager_turret.banners.area;

import changmin.changmin_villager_turret.banners.BannerEntity;
import changmin.changmin_villager_turret.banners.BannerKind;
import changmin.changmin_villager_turret.banners.Banners;
import changmin.changmin_villager_turret.banners.BannersConfig;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.CombatConfig;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.combat.ground.PoolBlock;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * 서리, 독, 불 배너의 영역에 들어온 적에게 하는 일. 0.5초마다 한 번만 봅니다.
 * 땅 블록은 건드리지 않습니다. 바뀐 땅의 모습은 화면 쪽(client/AreaView)이 그립니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class AreaEffects {

    private static final UUID SLOW_ID = UUID.nameUUIDFromBytes("cvt_banner_frost".getBytes());
    private static final int INTERVAL = 10;
    private static final int DAMAGE_INTERVAL = 20;
    /** 바닐라의 불은 남은 시간이 20의 배수일 때 다치게 합니다. 0.5초마다 이 값으로 되돌리면 타기만 하고 다치지 않습니다. */
    private static final int BURN_TICKS = 39;
    /** 감속 효과 한 단계가 늦추는 비율 (바닐라) */
    private static final double SLOWNESS_STEP = 0.15D;

    private static final Map<ServerLevel, Set<LivingEntity>> SLOWED = new WeakHashMap<>();

    private AreaEffects() {}

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        if (now % INTERVAL != 0) return;
        Map<LivingEntity, Set<BannerKind>> inside = find(level);
        boolean hurts = now % DAMAGE_INTERVAL == 0;
        Set<LivingEntity> slowed = new HashSet<>();
        inside.forEach((foe, kinds) -> {
            double scale = Foes.isBoss(foe) ? BannersConfig.BOSS_SCALE.get() : 1.0D;
            if (kinds.contains(BannerKind.FROST)) {
                slow(foe, BannersConfig.FROST_SLOW.get() * scale);
                slowed.add(foe);
                if (hurts) level.sendParticles(ParticleTypes.SNOWFLAKE, foe.getX(), foe.getY() + 0.3D, foe.getZ(), 2, 0.3D, 0.2D, 0.3D, 0.01D);
            }
            if (kinds.contains(BannerKind.POISON) && hurts && !inPool(level, foe)) {
                hurt(foe, foe.damageSources().magic(), BannersConfig.POISON_DAMAGE.get() * scale);
                for (int i = 0; i < 3; i++) {
                    level.sendParticles(ParticleTypes.ENTITY_EFFECT, foe.getRandomX(0.6D), foe.getRandomY(), foe.getRandomZ(0.6D), 0, 0.45D, 0.75D, 0.15D, 1.0D);
                }
            }
            if (kinds.contains(BannerKind.FIRE) && !foe.fireImmune()) {
                if (foe.getRemainingFireTicks() < BURN_TICKS) foe.setRemainingFireTicks(BURN_TICKS);
                if (hurts) hurt(foe, foe.damageSources().onFire(), BannersConfig.FIRE_DAMAGE.get() * scale);
            }
        });
        Set<LivingEntity> before = SLOWED.put(level, slowed);
        if (before == null) return;
        for (LivingEntity foe : before) if (!slowed.contains(foe)) slow(foe, 0.0D);
    }

    /** 영역 안의 적과 걸린 종류. 같은 종류가 겹쳐도 한 번만 들어갑니다. */
    private static Map<LivingEntity, Set<BannerKind>> find(ServerLevel level) {
        Map<LivingEntity, Set<BannerKind>> inside = new HashMap<>();
        for (BannerEntity banner : Banners.in(level)) {
            if (!banner.kind().isArea() || banner.isRemoved()) continue;
            double radius = Banners.radius(banner);
            AABB box = new AABB(banner.position(), banner.position()).inflate(radius, BannersConfig.CLIMB + 1.0D, radius);
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, box, Foes::isEnemy)) {
                if (BannerKind.inArea(banner.position(), radius, foe.position()) && nearGround(level, foe)) {
                    inside.computeIfAbsent(foe, key -> EnumSet.noneOf(BannerKind.class)).add(banner.kind());
                }
            }
        }
        return inside;
    }

    /** 높이 나는 적은 땅에 닿지 않습니다. 뛰거나 튕긴 정도는 닿은 것으로 봅니다. */
    private static boolean nearGround(ServerLevel level, LivingEntity foe) {
        return foe.onGround() || !level.noCollision(foe, foe.getBoundingBox().expandTowards(0.0D, -1.3D, 0.0D));
    }

    /** 진짜 독 웅덩이가 이미 다치게 하고 있으면 겹쳐서 다치지 않습니다. */
    private static boolean inPool(ServerLevel level, LivingEntity foe) {
        return CombatConfig.GROUND_EFFECTS.get() && (level.getBlockState(foe.blockPosition()).getBlock() instanceof PoolBlock
                || level.getBlockState(foe.blockPosition().below()).getBlock() instanceof PoolBlock);
    }

    /** 무적 시간에 막히지 않고, 터렛의 공격을 막지도 않습니다. */
    private static void hurt(LivingEntity foe, DamageSource source, double amount) {
        if (amount <= 0.0D || !foe.isAlive()) return;
        int immune = foe.invulnerableTime;
        foe.invulnerableTime = 0;
        foe.hurt(source, (float) amount);
        foe.invulnerableTime = immune;
    }

    /** amount만큼 느리게 합니다. 이미 감속에 걸려 있으면 더 센 쪽만 남도록 모자란 만큼만 더합니다. */
    private static void slow(LivingEntity foe, double amount) {
        AttributeInstance speed = foe.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        MobEffectInstance effect = foe.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
        double already = effect == null ? 0.0D : Math.min(1.0D, SLOWNESS_STEP * (effect.getAmplifier() + 1));
        double wanted = amount <= already ? 0.0D : 1.0D - (1.0D - amount) / (1.0D - already);
        AttributeModifier old = speed.getModifier(SLOW_ID);
        if (Math.abs((old == null ? 0.0D : -old.getAmount()) - wanted) < 1.0E-6D) return;
        if (old != null) speed.removeModifier(SLOW_ID);
        // 저장하지 않는 방식이라 다시 접속해도 느린 채로 남지 않습니다
        if (wanted > 0.0D) speed.addTransientModifier(new AttributeModifier(SLOW_ID, "cvt_banner", -wanted, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }
}
