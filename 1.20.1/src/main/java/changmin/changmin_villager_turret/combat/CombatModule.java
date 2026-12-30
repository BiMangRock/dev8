package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.ground.CombatBlocks;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** 강화 투사체, 강화+, 조합 공격, 땅 블록, 캐리 모드, 도발 보호막. 이 묶음의 등록과 설정은 모두 이 패키지 안에서 합니다. */
public final class CombatModule {

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, changmin_villager_turret.MODID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, changmin_villager_turret.MODID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, changmin_villager_turret.MODID);

    private CombatModule() {}

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        CombatEntities.init();
        CombatBlocks.init();
        registerConfig(CombatConfig.SPEC);
    }

    /** serverconfig/changmin_villager_turret-combat.toml 로 저장됩니다. */
    private static void registerConfig(ForgeConfigSpec spec) {
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, spec, changmin_villager_turret.MODID + "-combat.toml");
    }
}
