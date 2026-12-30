package changmin.changmin_villager_turret.effects.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.trail.client.ShotTrails;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

/** 입자마다 크기(반지름, 블록), 보이는 시간(틱), 떠오름을 정합니다. 떠오름이 음수면 위로 올라갑니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class EffectParticles {

    private EffectParticles() {}

    @SubscribeEvent
    public static void onRegister(RegisterParticleProvidersEvent event) {
        sheet(ModParticles.HEAL_HEART, 0.25F, 18, -0.08F, true);
        sheet(ModParticles.HEAL_PLUS, 0.18F, 16, -0.03F, true);
        sheet(ModParticles.HEAL_LEAF, 0.3F, 24, 0.0F, true);
        sheet(ModParticles.PURIFY_SMOKE, 0.35F, 20, -0.06F, false);
        sheet(ModParticles.HOLY_FLAME, 0.25F, 14, -0.05F, true);
        sheet(ModParticles.LIGHTNING_SPARK, 0.2F, 9, 0.0F, true);
        sheet(ModParticles.LIGHTNING_GLOW, 0.25F, 9, 0.0F, true);
        sheet(ModParticles.LIGHTNING_BURST, 1.0F, 14, 0.0F, true);
        sheet(ModParticles.PLASMA_SPARK, 0.22F, 14, 0.0F, true);
        sheet(ModParticles.PLASMA_BURST, 1.1F, 18, 0.0F, true);
        sheet(ModParticles.FLAME, 0.35F, 20, -0.02F, true);
        sheet(ModParticles.FLAME_BURST, 1.1F, 18, 0.0F, true);
        sheet(ModParticles.LEVELUP_STAR, 0.24F, 24, 0.25F, true);
        sheet(ModParticles.LEVELUP_EMERALD, 0.24F, 24, 0.25F, true);
        sheet(ModParticles.RECALL_POOF, 0.55F, 16, -0.02F, false);
        sheet(ModParticles.TAUNT_MARK, 0.28F, 18, 0.0F, true);
        sheet(ModParticles.THORN_SPARK, 0.3F, 10, 0.0F, true);
        sheet(ModParticles.THORN_SLASH, 0.9F, 10, 0.0F, true);
        sheet(ModParticles.SHADOW_PUFF, 0.5F, 14, 0.0F, false);
        Minecraft.getInstance().particleEngine.register(ModParticles.SHOT_IMPACT.get(), (ParticleProvider<SimpleParticleType>) (type, level, x, y, z, kind, detail, size) -> {
            ShotTrails.impact(level, x, y, z, kind, detail, size);
            return null;
        });
        Minecraft.getInstance().particleEngine.register(ModParticles.RANGE_DOT.get(), sprites ->
                (type, level, x, y, z, red, green, blue) -> new RangeDotParticle(level, x, y, z, red, green, blue, sprites));
    }

    private static void sheet(RegistryObject<SimpleParticleType> particle, float size, int lifetime, float gravity, boolean bright) {
        Minecraft.getInstance().particleEngine.register(particle.get(), sprites ->
                (type, level, x, y, z, xd, yd, zd) -> new SheetParticle(level, x, y, z, xd, yd, zd, sprites, size, lifetime, gravity, bright));
    }
}
