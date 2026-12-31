package changmin.changmin_villager_turret.dare;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.dare.abyss.AbyssGateEntity;
import changmin.changmin_villager_turret.dare.devil.ImpEntity;
import changmin.changmin_villager_turret.dare.devil.TrueDevilEntity;
import changmin.changmin_villager_turret.dare.net.DareNetwork;
import changmin.changmin_villager_turret.roulette.EqualTokenItem;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 더 어려운 것을 찾는 사람을 위한 놀이: 심연, 서약, 악마의 뒷방, 악마 본체. 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class DareModule {

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, changmin_villager_turret.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITIES, changmin_villager_turret.MODID);

    public static final RegistryObject<EntityType<AbyssGateEntity>> ABYSS_GATE = ENTITY_TYPES.register("abyss_gate",
            () -> EntityType.Builder.<AbyssGateEntity>of(AbyssGateEntity::new, MobCategory.MISC).sized(3.0F, 4.0F).fireImmune().noSave().noSummon()
                    .clientTrackingRange(8).build("abyss_gate"));

    /** 결투에 나선 악마의 본모습 */
    public static final RegistryObject<EntityType<TrueDevilEntity>> TRUE_DEVIL = ENTITY_TYPES.register("true_devil",
            () -> EntityType.Builder.<TrueDevilEntity>of(TrueDevilEntity::new, MobCategory.MONSTER).sized(2.6F, 5.6F).fireImmune().noSave().updateInterval(1).clientTrackingRange(10).build("true_devil"));

    /** 이기면 따라다니는 꼬마 악마 */
    public static final RegistryObject<EntityType<ImpEntity>> IMP = ENTITY_TYPES.register("little_devil",
            () -> EntityType.Builder.<ImpEntity>of(ImpEntity::new, MobCategory.MISC).sized(0.6F, 0.9F).fireImmune().noSave().updateInterval(1).clientTrackingRange(8).build("little_devil"));

    /** 악마 본체를 이긴 사람의 빛나는 증표. 뿔에 불이 붙고, 심연에서 저주를 넷 가운데 고릅니다. */
    public static final RegistryObject<Item> SHINING_TOKEN = ITEMS.register("shining_token",
            () -> new EqualTokenItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant().tab(net.minecraft.world.item.CreativeModeTab.TAB_MISC)) {
                @Override
                public boolean isFoil(net.minecraft.world.item.ItemStack stack) {
                    return true;
                }
            });

    /** 꼬마 악마를 부르고 돌려보내는 방울 */
    public static final RegistryObject<Item> IMP_BELL = ITEMS.register("little_devil_bell",
            () -> new changmin.changmin_villager_turret.dare.devil.ImpBellItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant().tab(net.minecraft.world.item.CreativeModeTab.TAB_MISC)));

    private DareModule() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        // serverconfig/changmin_villager_turret-dare.toml 로 저장됩니다.
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, DareConfig.SPEC, changmin_villager_turret.MODID + "-dare.toml");
        modBus.addListener((EntityAttributeCreationEvent event) -> {
            event.put(TRUE_DEVIL.get(), TrueDevilEntity.createAttributes().build());
        });
        DareNetwork.register();
    }
}
