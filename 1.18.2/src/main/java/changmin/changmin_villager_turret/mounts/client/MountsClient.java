package changmin.changmin_villager_turret.mounts.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.mounts.GuardKind;
import changmin.changmin_villager_turret.mounts.HeroGuardEntity;
import changmin.changmin_villager_turret.mounts.MountsModule;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

/** 화면 쪽 등록 (렌더러 등). 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class MountsClient {

    private MountsClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        guard(event, MountsModule.PETAL_FAIRY, GuardKind.PETAL_FAIRY);
        guard(event, MountsModule.LEAF_FAIRY, GuardKind.LEAF_FAIRY);
        guard(event, MountsModule.EMBER_BLADE, GuardKind.EMBER_BLADE);
        guard(event, MountsModule.EMBER_SHIELD, GuardKind.EMBER_SHIELD);
    }

    private static void guard(EntityRenderersEvent.RegisterRenderers event, RegistryObject<EntityType<HeroGuardEntity>> type, GuardKind kind) {
        event.registerEntityRenderer(type.get(), context -> new HeroGuardRenderer(context, kind));
    }
}
