package changmin.changmin_villager_turret.allies;

import changmin.changmin_villager_turret.allies.bat.GoldShotEntity;
import changmin.changmin_villager_turret.allies.bat.GoldenBatEntity;
import changmin.changmin_villager_turret.allies.gold.GoldenStatueEntity;
import changmin.changmin_villager_turret.allies.staff.GildBoltEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.RegistryObject;

public final class AlliesEntities {

    public static final RegistryObject<EntityType<GoldenStatueEntity>> GOLDEN_STATUE = AlliesModule.ENTITY_TYPES.register("golden_statue",
            () -> EntityType.Builder.<GoldenStatueEntity>of(GoldenStatueEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).updateInterval(10).noSummon().fireImmune().build("golden_statue"));

    public static final RegistryObject<EntityType<GildBoltEntity>> GILD_BOLT = AlliesModule.ENTITY_TYPES.register("gild_bolt",
            () -> EntityType.Builder.<GildBoltEntity>of(GildBoltEntity::new, MobCategory.MISC)
                    .sized(0.4F, 0.4F).clientTrackingRange(8).updateInterval(2).noSave().build("gild_bolt"));

    public static final RegistryObject<EntityType<GoldenBatEntity>> GOLDEN_BAT = AlliesModule.ENTITY_TYPES.register("golden_bat",
            () -> EntityType.Builder.<GoldenBatEntity>of(GoldenBatEntity::new, MobCategory.MISC)
                    .sized(0.8F, 1.2F).clientTrackingRange(8).updateInterval(1).fireImmune().build("golden_bat"));

    public static final RegistryObject<EntityType<GoldShotEntity>> GOLD_SHOT = AlliesModule.ENTITY_TYPES.register("gold_shot",
            () -> EntityType.Builder.<GoldShotEntity>of(GoldShotEntity::new, MobCategory.MISC)
                    .sized(0.35F, 0.35F).clientTrackingRange(8).updateInterval(1).noSave().build("gold_shot"));

    private AlliesEntities() {}

    static void init() {}
}
