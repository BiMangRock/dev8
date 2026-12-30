package changmin.changmin_villager_turret.roulette;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.rewards.PropItem;
import changmin.changmin_villager_turret.roulette.effect.CopyEntity;
import changmin.changmin_villager_turret.roulette.net.RouletteNetwork;
import changmin.changmin_villager_turret.roulette.scene.RouletteProp;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 악마의 룰렛. 이 묶음의 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class RouletteModule {

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, changmin_villager_turret.MODID);
    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITIES, changmin_villager_turret.MODID);

    public static final RegistryObject<EntityType<RouletteProp>> PROP = ENTITY_TYPES.register("roulette_prop",
            () -> EntityType.Builder.<RouletteProp>of(RouletteProp::new, MobCategory.MISC).sized(0.5F, 0.5F).fireImmune().noSave().noSummon()
                    .clientTrackingRange(8).updateInterval(1).build("roulette_prop"));

    /** 도장을 찍은 사람의 분신 */
    public static final RegistryObject<EntityType<CopyEntity>> COPY = ENTITY_TYPES.register("roulette_copy",
            () -> EntityType.Builder.<CopyEntity>of(CopyEntity::new, MobCategory.MISC).sized(0.6F, 1.8F).noSave().noSummon().clientTrackingRange(10).build("roulette_copy"));

    /** 꽝이 나왔을 때 악마가 민망해하며 주는 사탕 */
    public static final RegistryObject<Item> CANDY = ITEMS.register("devil_candy", () -> new CandyItem(new Item.Properties().tab(CreativeModeTab.TAB_FOOD)
            .food(new FoodProperties.Builder().nutrition(2).saturationMod(0.6F).alwaysEat().fast()
                    .effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 0), 1.0F).build())));
    /** 하드 도장을 끝까지(82번) 깬 사람이 받는 증표 */
    public static final RegistryObject<Item> EQUAL_TOKEN = ITEMS.register("equal_token", () -> new EqualTokenItem(
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant().tab(CreativeModeTab.TAB_MISC)));

    private static final class CandyItem extends PropItem {
        private CandyItem(Properties properties) {
            super(properties);
        }

        @Override
        public String model() {
            return "roulette/candy";
        }
    }

    private RouletteModule() {}

    public static void init(IEventBus modBus) {
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        // serverconfig/changmin_villager_turret-roulette.toml 로 저장됩니다.
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, RouletteConfig.SPEC, changmin_villager_turret.MODID + "-roulette.toml");
        modBus.addListener((EntityAttributeCreationEvent event) -> event.put(COPY.get(), CopyEntity.createAttributes().build()));
        RouletteNetwork.register();
    }
}
