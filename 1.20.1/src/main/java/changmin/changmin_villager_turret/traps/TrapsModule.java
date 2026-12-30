package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** 상점 도구: 함정, 함정 터렛, 신호탄, 수리 키트, 수수께끼 알. 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class TrapsModule {

    static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, changmin_villager_turret.MODID);
    static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, changmin_villager_turret.MODID);

    private TrapsModule() {}

    public static void init(IEventBus modBus) {
        TrapsEntities.init();
        TrapsItems.init();
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        // serverconfig/changmin_villager_turret-traps.toml 로 저장됩니다.
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, TrapsConfig.SPEC, changmin_villager_turret.MODID + "-traps.toml");
    }
}
