package changmin.changmin_villager_turret.allies.hero;

import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 한 웨이브 동안 함께 싸우다 돌아가는 영웅을 부릅니다. 영웅 소환권 같은 다른 묶음의 물건이 이 함수를 씁니다.
 * 다음 {@link WaveEvent.Ended}가 오거나 정해 둔 시간이 지나면 스스로 돌아갑니다. 서버에서만 부르세요.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class AllySummons {

    private static final String LEAVES_AT = "cvt_allies_guest_until";
    /** 웨이브를 맡은 주민에게서 이 거리 안에 있는 손님만 그 웨이브가 끝날 때 돌아갑니다. */
    private static final double WAVE_RANGE = 128.0D;

    private AllySummons() {}

    /** 힐러 영웅을 부릅니다. 자리가 없으면 null. */
    @Nullable
    public static Mob healerHero(ServerLevel level, Vec3 pos, float yaw) {
        return summon(level, ModEntityTypes.HEALER_HERO.get(), pos, yaw);
    }

    /** 화염의 여신을 부릅니다. 자리가 없으면 null. */
    @Nullable
    public static Mob goddessOfFlame(ServerLevel level, Vec3 pos, float yaw) {
        return summon(level, ModEntityTypes.GODDESS_OF_FLAME.get(), pos, yaw);
    }

    public static boolean isGuest(Entity entity) {
        return entity.getPersistentData().contains(LEAVES_AT);
    }

    @Nullable
    private static Mob summon(ServerLevel level, EntityType<? extends Mob> type, Vec3 pos, float yaw) {
        if (!level.noCollision(type.getAABB(pos.x, pos.y, pos.z))) return null;
        Mob hero = type.create(level);
        if (hero == null) return null;
        hero.moveTo(pos.x, pos.y, pos.z, yaw, 0.0F);
        hero.setYHeadRot(yaw);
        hero.setYBodyRot(yaw);
        hero.finalizeSpawn(level, level.getCurrentDifficultyAt(new BlockPos(pos)), MobSpawnType.MOB_SUMMONED, null, null);
        hero.setPersistenceRequired();
        hero.getPersistentData().putLong(LEAVES_AT, level.getGameTime() + AlliesConfig.HERO_GUEST_SECONDS.get() * 20L);
        if (!level.addFreshEntity(hero)) return null;
        flash(level, hero);
        return hero;
    }

    @SubscribeEvent
    public static void onWaveEnded(WaveEvent.Ended event) {
        List<Mob> guests = new ArrayList<>(event.level().getEntitiesOfClass(Mob.class,
                event.villager().getBoundingBox().inflate(WAVE_RANGE), AllySummons::isGuest));
        guests.forEach(AllySummons::leave);
    }

    @SubscribeEvent
    public static void onLivingUpdate(LivingEvent.LivingUpdateEvent event) {
        if (event.getEntityLiving().tickCount % 20 != 0 || !(event.getEntityLiving() instanceof Mob mob)) return;
        if (mob.level.isClientSide || !isGuest(mob)) return;
        if (mob.level.getGameTime() >= mob.getPersistentData().getLong(LEAVES_AT)) leave(mob);
    }

    /** 영웅이 세워 둔 치유 토템도 함께 거둬 갑니다. */
    private static void leave(Mob hero) {
        if (!hero.isAlive() || !(hero.level instanceof ServerLevel level)) return;
        level.getEntitiesOfClass(HealerTurretEntity.class, hero.getBoundingBox().inflate(WAVE_RANGE),
                totem -> hero.getUUID().equals(totem.getOwnerUUID())).forEach(Entity::discard);
        flash(level, hero);
        hero.discard();
    }

    private static void flash(ServerLevel level, Mob hero) {
        level.sendParticles(ParticleTypes.END_ROD, hero.getX(), hero.getY(0.5D), hero.getZ(), 40, 0.4D, 0.9D, 0.4D, 0.06D);
        level.playSound(null, hero.blockPosition(), SoundEvents.ILLUSIONER_MIRROR_MOVE, hero.getSoundSource(), 1.0F, 1.2F);
    }
}
