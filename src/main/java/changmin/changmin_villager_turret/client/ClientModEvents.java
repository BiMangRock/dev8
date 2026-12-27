package changmin.changmin_villager_turret.client;

import changmin.changmin_villager_turret.feature.turret.golem.GuardianSnowball;
import changmin.changmin_villager_turret.feature.turret.golem.GolemTurretRenderer;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.hero.healer_hero.HealerHeroRenderer;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretRenderer;
import changmin.changmin_villager_turret.feature.turret.goddess_of_flame.GoddessOfFlameRenderer;
import changmin.changmin_villager_turret.feature.turret.healer.HealerRenderer;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardRenderer;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaOrbRenderer;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaWizardRenderer;
import changmin.changmin_villager_turret.feature.turret.resource_villager1.ResourceVillagerRenderer;
import changmin.changmin_villager_turret.feature.turret.store.TurretStoreRenderer;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretRenderer;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretRenderer;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretRenderer;
import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndRenderer;
import changmin.changmin_villager_turret.feature.zombie.angel_zombie.AngelZombieRenderer;
import changmin.changmin_villager_turret.feature.zombie.angel_zombie.ShockwaveRenderer;
import changmin.changmin_villager_turret.feature.zombie.assassin2.Assassin2Renderer;
import changmin.changmin_villager_turret.feature.zombie.creaking.CreakingRenderer;
import changmin.changmin_villager_turret.feature.zombie.demon1.Demon1Renderer;
import changmin.changmin_villager_turret.feature.zombie.healer_zombie.HealerZombieRenderer;
import changmin.changmin_villager_turret.feature.zombie.raged_angel_zombie.RagedAngelZombieRenderer;
import changmin.changmin_villager_turret.feature.zombie.raged_angel_zombie.RagedShockwaveRenderer;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossRenderer;
import changmin.changmin_villager_turret.feature.zombie.zombie_commander.ZombieCommanderRenderer;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 🎨 모든 엔티티 렌더러 등록 (클라이언트 전용)
 *
 * 예전에는 렌더러 등록이 메인 클래스의 clientSetup(FMLClientSetupEvent)과 registry/ClientModEvents 두 곳에 나뉘어 있었습니다.
 * FMLClientSetupEvent는 여러 모드가 동시에(병렬로) 처리하는 단계라 EntityRenderers.register를 부르면 안전하지 않고,
 * 메인 클래스가 클라이언트 전용 클래스를 참조하면 데디케이티드 서버에서 문제가 될 수 있습니다.
 * 이제는 Forge 전용 이벤트(EntityRenderersEvent.RegisterRenderers) 한 곳에서만 등록합니다.
 *
 * 새 엔티티를 추가하면 여기에 렌더러를, registry/ModEvents에 능력치를 등록하세요.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientModEvents {

    private ClientModEvents() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntityTypes.ZOMBIE_BOSS.get(), ZombieBossRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.VILLAGER_TURRET.get(), VillagerTurretRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.RESOURCE_VILLAGER.get(), context -> new ResourceVillagerRenderer<>(context, "resource_villager"));
        event.registerEntityRenderer(ModEntityTypes.HEALER_TURRET.get(), HealerRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.TRIDENT_TURRET.get(), TridentTurretRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.TANKER_TURRET.get(), TankerTurretRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.LIGHTNING_WIZARD.get(), LightningWizardRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.LIGHTNING_PROJECTILE.get(), context -> new FlyingGeoRenderer<>(context, "lightning_projectile", 1.0F));
        event.registerEntityRenderer(ModEntityTypes.PLASMA_WIZARD.get(), PlasmaWizardRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.PLASMA_ORB.get(), PlasmaOrbRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.ASSASSIN2.get(), Assassin2Renderer::new);
        event.registerEntityRenderer(ModEntityTypes.BEE_SUMMONER_TURRET.get(), BeeSummonerTurretRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.SUMMONED_BEE.get(), context -> new UnitGeoRenderer<>(context, "summoned_bee", 0.4F));
        event.registerEntityRenderer(ModEntityTypes.ANGEL_ZOMBIE.get(), AngelZombieRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.ANGEL_ZOMBIE_ARROW.get(), context -> new FlyingGeoRenderer<>(context, "angel_zombie_arrow", 1.0F));
        event.registerEntityRenderer(ModEntityTypes.SHOCKWAVE.get(), ShockwaveRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.APOSTLE_OF_THE_END.get(), ApostleOfTheEndRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.RAGED_ANGEL_ZOMBIE.get(), RagedAngelZombieRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.RAGED_SHOCKWAVE.get(), RagedShockwaveRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.SWORD_GHOUL.get(), context -> new FlyingGeoRenderer<>(context, "sword_ghoul", 1.0F));
        event.registerEntityRenderer(ModEntityTypes.CREAKING.get(), CreakingRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.DEMON1.get(), Demon1Renderer::new);
        event.registerEntityRenderer(ModEntityTypes.DEMON1_BAT.get(), context -> new FlyingGeoRenderer<>(context, "demon1_bat", 1.0F));
        event.registerEntityRenderer(ModEntityTypes.GODDESS_OF_FLAME.get(), GoddessOfFlameRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.GODDESS_FIREBALL.get(), context -> new FlyingGeoRenderer<>(context, "goddess_fireball", 1.0F));
        event.registerEntityRenderer(ModEntityTypes.ZOMBIE_COMMANDER.get(), ZombieCommanderRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.COMMANDER_MAGGOT.get(), context -> new UnitGeoRenderer<>(context, "commander_maggot", 0.3F));
        event.registerEntityRenderer(ModEntityTypes.COMMANDER_PROJECTILE.get(), context -> new FlyingGeoRenderer<>(context, "commander_projectile", 1.0F));
        event.registerEntityRenderer(ModEntityTypes.HEALER_ZOMBIE.get(), HealerZombieRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.HEALER_HERO.get(), HealerHeroRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.LOVE_PROJECTILE.get(), context -> new FlyingGeoRenderer<>(context, "love", 1.0F));
        event.registerEntityRenderer(ModEntityTypes.TURRET_STORE.get(), TurretStoreRenderer::new);
        event.registerEntityRenderer(ModEntityTypes.RESOURCE_VILLAGER_EASY.get(), context -> new ResourceVillagerRenderer<>(context, "resource_villager_easy"));
        event.registerEntityRenderer(ModEntityTypes.IRON_GOLEM_TURRET.get(), context -> new GolemTurretRenderer<>(context, "iron_golem_turret"));
        event.registerEntityRenderer(ModEntityTypes.SNOW_GOLEM_TURRET.get(), context -> new GolemTurretRenderer<>(context, "snow_golem_turret"));
        event.registerEntityRenderer(ModEntityTypes.GUARDIAN_IRON_GOLEM.get(), context -> new UnitGeoRenderer<>(context, "guardian_iron_golem", 0.9F));
        event.registerEntityRenderer(ModEntityTypes.GUARDIAN_SNOW_GOLEM.get(), context -> new UnitGeoRenderer<>(context, "guardian_snow_golem", 0.5F));
        event.registerEntityRenderer(ModEntityTypes.GUARDIAN_SNOWBALL.get(), context -> new FlyingGeoRenderer<>(context, GuardianSnowball::modelName, 1.0F));
        event.registerEntityRenderer(ModEntityTypes.SUMMON_GROUND.get(), context -> new FlyingGeoRenderer<>(context, "summon_ground", 0.5F));
        event.registerEntityRenderer(ModEntityTypes.TURRET_ARROW.get(), context -> new FlyingGeoRenderer<>(context, "turret_arrow", 1.0F));
        event.registerEntityRenderer(ModEntityTypes.ZOMBIE_BOSS_ARROW.get(), context -> new FlyingGeoRenderer<>(context, "zombie_boss_arrow", 1.0F));
        event.registerEntityRenderer(ModEntityTypes.TURRET_TRIDENT.get(), context -> new FlyingGeoRenderer<>(context, "turret_trident", 1.0F));
        event.registerEntityRenderer(ModEntityTypes.LIGHTNING_SHOCK.get(), context -> new FlyingGeoRenderer<>(context, "lightning_shock", 1.0F));
    }
}
