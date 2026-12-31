package changmin.changmin_villager_turret.screens.client;

import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.client.event.RegisterGuiOverlaysEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import changmin.changmin_villager_turret.screens.ScreensModule;
import changmin.changmin_villager_turret.screens.client.window.ShopScreen;
import changmin.changmin_villager_turret.screens.client.window.UpgradeScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

/** 화면 쪽 등록 (렌더러 등). 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ScreensClient {

    /** 도안은 32칸이 1블록이라 절반으로 그립니다. */
    private static final float PROP_SCALE = 0.5F;

    static final KeyMapping HUD_KEY = new KeyMapping("key.changmin_villager_turret.hud", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_H, "key.categories.changmin_villager_turret");

    private ScreensClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ScreensModule.WAVE_PAD.get(), context -> new WavePadRenderer(context, PROP_SCALE));
        event.registerEntityRenderer(ScreensModule.COMMAND_FLAG.get(), context -> new FlyingGeoRenderer<>(context, "command_flag", PROP_SCALE));
        event.registerEntityRenderer(ScreensModule.RALLY_MARKER.get(), context -> new FlyingGeoRenderer<>(context, "rally_marker", PROP_SCALE));
        event.registerEntityRenderer(ScreensModule.ATTACK_MARK.get(), context -> new FlyingGeoRenderer<>(context, "attack_mark", PROP_SCALE));
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ScreensModule.UPGRADE_MENU.get(), UpgradeScreen::new);
            MenuScreens.register(ScreensModule.SHOP_MENU.get(), ShopScreen::new);
        });
    }

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(HUD_KEY);
    }

    @SubscribeEvent
    public static void registerOverlays(RegisterGuiOverlaysEvent event) {
        event.registerAbove(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id(), "turret_battle_hud",
                (screen, gui, partialTick, width, height) -> BattleHud.render(gui, width, height));
        event.registerAbove(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id(), "turret_boss_bar",
                (screen, gui, partialTick, width, height) -> BossBar.render(gui, width));
        event.registerAbove(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id(), "turret_hero_list",
                (screen, gui, partialTick, width, height) -> HeroHud.render(gui, width, height));
        event.registerAbove(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id(), "turret_range_tag",
                (screen, gui, partialTick, width, height) -> RangeTag.render(gui, width, height));
        event.registerAbove(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id(), "turret_wave_banner",
                (screen, gui, partialTick, width, height) -> BannerHud.render(gui, width, height));
        event.registerAbove(VanillaGuiOverlay.BOSS_EVENT_PROGRESS.id(), "turret_notice",
                (screen, gui, partialTick, width, height) -> NoticeHud.render(gui, width, height));
    }
}
