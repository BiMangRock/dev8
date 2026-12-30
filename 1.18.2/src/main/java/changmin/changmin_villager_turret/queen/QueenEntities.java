package changmin.changmin_villager_turret.queen;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class QueenEntities {

    public static final RegistryObject<EntityType<GoldenQueenEntity>> GOLDEN_QUEEN = register("golden_queen",
            EntityType.Builder.<GoldenQueenEntity>of(GoldenQueenEntity::new, MobCategory.MISC)
                    .sized(0.7F, 1.95F).clientTrackingRange(8).updateInterval(1).fireImmune());

    /** 10레벨부터 여왕을 지키는 황금 근위대. 저장하지 않고 여왕이 다시 부릅니다. */
    public static final RegistryObject<EntityType<GoldenGuardEntity>> GOLDEN_GUARD = register("golden_guard",
            EntityType.Builder.<GoldenGuardEntity>of(GoldenGuardEntity::new, MobCategory.MISC)
                    .sized(0.7F, 2.1F).clientTrackingRange(8).noSave());

    /** 매수된 적. 원래 모습을 품고 있다가 돌려놓습니다. */
    public static final RegistryObject<EntityType<BribedEntity>> BRIBED = register("queen_bribed",
            EntityType.Builder.<BribedEntity>of(BribedEntity::new, MobCategory.MISC).sized(0.6F, 1.95F).clientTrackingRange(8).noSummon());

    /** 던진 금화, 금괴, 돈주머니 */
    public static final RegistryObject<EntityType<QueenShotEntity>> SHOT = register("queen_coin",
            EntityType.Builder.<QueenShotEntity>of(QueenShotEntity::new, MobCategory.MISC)
                    .sized(0.3F, 0.3F).clientTrackingRange(8).updateInterval(1).noSave().noSummon());

    /** 적이 떨어뜨린 금. 여왕만 줍습니다. */
    public static final RegistryObject<EntityType<QueenGoldEntity>> GOLD = register("queen_gold",
            EntityType.Builder.<QueenGoldEntity>of(QueenGoldEntity::new, MobCategory.MISC)
                    .sized(0.3F, 0.3F).clientTrackingRange(6).updateInterval(5).noSave());

    public static final RegistryObject<EntityType<QueenVaultEntity>> VAULT = register("queen_vault",
            EntityType.Builder.<QueenVaultEntity>of(QueenVaultEntity::new, MobCategory.MISC)
                    .sized(3.0F, 3.0F).clientTrackingRange(8).noSave().noSummon().fireImmune());

    private QueenEntities() {}

    private static <T extends Entity> RegistryObject<EntityType<T>> register(String name, EntityType.Builder<T> builder) {
        return QueenModule.ENTITY_TYPES.register(name, () -> builder.build(name));
    }

    static void init() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(GOLDEN_QUEEN.get(), GoldenQueenEntity.createAttributes().build());
        event.put(GOLDEN_GUARD.get(), GoldenGuardEntity.createAttributes().build());
        event.put(BRIBED.get(), BribedEntity.createAttributes().build());
    }
}
