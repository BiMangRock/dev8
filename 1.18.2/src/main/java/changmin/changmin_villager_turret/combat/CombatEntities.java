package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.combat.fx.FxEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.RegistryObject;

public final class CombatEntities {

    public static final RegistryObject<EntityType<FxEntity>> FX = CombatModule.ENTITY_TYPES.register("combat_fx",
            () -> EntityType.Builder.<FxEntity>of(FxEntity::new, MobCategory.MISC)
                    .sized(0.5F, 0.5F).clientTrackingRange(6).updateInterval(2).noSave().fireImmune()
                    .build("combat_fx"));

    private CombatEntities() {}

    static void init() {}
}
