package changmin.changmin_villager_turret.screens.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.api.WaveMutation;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.screens.ScreensClientConfig;
import changmin.changmin_villager_turret.screens.net.HudState;
import changmin.changmin_villager_turret.screens.client.window.TurretWindow;
import com.mojang.blaze3d.shaders.FogShape;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.client.event.RenderNameplateEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class ScreensClientEvents {

    private static final float FOG_NEAR = 4.0F;
    private static final float FOG_FAR = 26.0F;

    private ScreensClientEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        BossBar.tick();
        while (ScreensClient.HUD_KEY.consumeClick()) {
            ScreensClientConfig.HUD_MODE.set(ScreensClientConfig.HUD_MODE.get().next());
        }
    }

    @SubscribeEvent
    public static void onBossBar(RenderGameOverlayEvent.BossInfo event) {
        BattleHud.countBossBar();
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggedOutEvent event) {
        BattleHud.receive(HudState.NONE);
        BannerHud.clear();
        NoticeHud.clear();
        RisingGround.clear();
    }

    /** 창 안의 터렛 그림에는 머리 위 이름표를 그리지 않습니다. */
    @SubscribeEvent
    public static void onNameplate(RenderNameplateEvent event) {
        if (TurretWindow.isDrawingModel()) event.setResult(Event.Result.DENY);
    }

    /** 안개 변이: 멀리 있는 좀비가 보이지 않게 안개를 가깝게 당깁니다. */
    @SubscribeEvent
    public static void onFog(EntityViewRenderEvent.RenderFogEvent event) {
        if (!BattleHud.hasMutation(WaveMutation.FOG) && !Live.has(event.getCamera().getEntity(), Fx.THICK_FOG) || event.getCamera().getFluidInCamera() != FogType.NONE) return;
        if (event.getFarPlaneDistance() <= FOG_FAR) return;
        event.setNearPlaneDistance(event.getMode() == FogRenderer.FogMode.FOG_SKY ? 0.0F : FOG_NEAR);
        event.setFarPlaneDistance(FOG_FAR);
        event.setFogShape(FogShape.SPHERE);
        event.setCanceled(true);
    }
}
