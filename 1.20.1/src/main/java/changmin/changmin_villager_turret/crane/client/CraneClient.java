package changmin.changmin_villager_turret.crane.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.crane.CraneEntities;
import changmin.changmin_villager_turret.crane.CraneFeather;
import changmin.changmin_villager_turret.swallow.client.SwallowFeatherParticle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 화면 쪽 등록. 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CraneClient {

    private CraneClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(CraneEntities.CLOUD_CRANE.get(), CloudCraneRenderer::new);
    }

    @SubscribeEvent
    public static void registerParticles(RegisterParticleProvidersEvent event) {
        ParticleEngine engine = Minecraft.getInstance().particleEngine;
        engine.register(CraneFeather.WHITE.get(), SwallowFeatherParticle::of);
        engine.register(CraneFeather.LILAC.get(), SwallowFeatherParticle::of);
        engine.register(CraneFeather.NAVY.get(), SwallowFeatherParticle::of);
    }
}
