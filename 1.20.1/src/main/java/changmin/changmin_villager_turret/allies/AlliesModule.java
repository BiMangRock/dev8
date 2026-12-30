package changmin.changmin_villager_turret.allies;

import changmin.changmin_villager_turret.allies.gold.GoldBlocks;
import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** 황금 박쥐, 황금 지팡이, 새 모습의 영웅. 이 묶음의 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class AlliesModule {

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, changmin_villager_turret.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, changmin_villager_turret.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, changmin_villager_turret.MODID);

    private AlliesModule() {}

    public static void init(IEventBus modBus) {
        GoldBlocks.init();
        AlliesItems.init();
        AlliesEntities.init();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        registerConfig(AlliesConfig.SPEC);
    }

    /** serverconfig/changmin_villager_turret-allies.toml 로 저장됩니다. */
    private static void registerConfig(ForgeConfigSpec spec) {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, spec, changmin_villager_turret.MODID + "-allies.toml");
    }
}
