package changmin.changmin_villager_turret.allies.gold;

import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.allies.AlliesEntities;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;

import java.util.Comparator;
import java.util.List;

/** 몹을 황금으로 굳히는 규칙. 지팡이와 황금 박쥐가 함께 씁니다. */
public final class GoldRules {

    /** 굳지 않는 보스들. data/.../tags/entity_types/gild_immune.json */
    public static final TagKey<EntityType<?>> IMMUNE = TagKey.create(Registries.ENTITY_TYPE,
            new ResourceLocation(changmin_villager_turret.MODID, "gild_immune"));

    private GoldRules() {}

    /** 황금 공격이 맞는 적인지 (굳지 않는 보스도 포함) */
    public static boolean isEnemy(Entity entity) {
        return entity instanceof Mob mob && mob.isAlive() && !IAlly.isAllyEntity(mob)
                && (mob instanceof Enemy || IZombieTribe.isZombieTribe(mob));
    }

    public static boolean canGild(Entity entity) {
        return isEnemy(entity) && !entity.getType().is(IMMUNE);
    }

    /**
     * 몹을 그 자리에서 황금 조각상으로 바꿉니다. 웨이브에서는 이미 잡은 것으로 칩니다.
     * @param extraGold 깨질 때 더 나올 금 조각 수
     * @return 굳었으면 true
     */
    public static boolean gild(ServerLevel level, LivingEntity target, int extraGold) {
        if (!canGild(target)) return false;
        Mob mob = (Mob) target;
        makeRoom(level);
        mob.ejectPassengers();
        mob.stopRiding();
        GoldenStatueEntity statue = new GoldenStatueEntity(AlliesEntities.GOLDEN_STATUE.get(), level);
        statue.takeForm(mob, extraGold);
        // 조각상을 먼저 보내야 화면 쪽에서 아직 남아 있는 몹의 자세를 그대로 본뜰 수 있습니다.
        if (!level.addFreshEntity(statue)) return false;
        statue.dropKeepsakes(mob);
        mob.discard();
        level.playSound(null, statue.blockPosition(), SoundEvents.ARMOR_EQUIP_GOLD, SoundSource.HOSTILE, 1.2F, 0.7F);
        level.playSound(null, statue.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5F, 0.8F);
        return true;
    }

    private static void makeRoom(ServerLevel level) {
        List<? extends GoldenStatueEntity> standing = level.getEntities(AlliesEntities.GOLDEN_STATUE.get(), statue -> !statue.isBroken());
        int extra = standing.size() + 1 - AlliesConfig.STATUE_LIMIT.get();
        if (extra <= 0) return;
        standing.stream().sorted(Comparator.comparingLong(GoldenStatueEntity::breaksAt)).limit(extra)
                .toList().forEach(GoldenStatueEntity::breakApart);
    }
}
