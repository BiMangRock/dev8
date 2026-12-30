package changmin.changmin_villager_turret.seolya;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** 영웅 설야. 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class SeolyaModule {

    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, changmin_villager_turret.MODID);
    static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, changmin_villager_turret.MODID);

    private SeolyaModule() {}

    public static void init(IEventBus modBus) {
        SeolyaEntities.init();
        SeolyaItems.init();
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        // serverconfig/changmin_villager_turret-seolya.toml 로 저장됩니다.
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, SeolyaConfig.SPEC, changmin_villager_turret.MODID + "-seolya.toml");
    }
}
