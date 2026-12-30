package changmin.changmin_villager_turret.signs.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.RangePreview;
import changmin.changmin_villager_turret.screens.client.HeroHud;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 월드 안에 그리는 표시들을 한 번에 그립니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class SignsView {

    private SignsView() {}

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        WorldPaint paint = new WorldPaint(event.getPoseStack(), buffers, event.getCamera());
        if (!mc.options.hideGui) {
            RangeArt.draw(paint, RangePreview.shown(), mc.level, event.getPartialTick());
            readyHeroes(paint, mc, event.getPartialTick());
            FoeBars.draw(paint, mc.level, event.getPartialTick());
            HarvestArt.draw(paint, mc.level, event.getPartialTick());
        }
        StatusArt.draw(paint, mc.level, event.getPartialTick());
        LandingArt.draw(paint, mc.level, event.getPartialTick());
        LevelUpArt.draw(paint, mc.level, event.getPartialTick());
        DamageNumbers.draw(paint);
        buffers.endBatch();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.level == null || mc.isPaused()) return;
        StatusArt.tick(mc.level);
        LandingArt.tick(mc.level);
    }

    /** 궁극기가 준비된 영웅의 발밑 표시 */
    private static void readyHeroes(WorldPaint paint, Minecraft mc, float partialTick) {
        double turn = (mc.level.getGameTime() % 1000L + partialTick) * 0.05D;
        for (int id : HeroHud.ready()) {
            if (!(mc.level.getEntity(id) instanceof LivingEntity hero) || !hero.isAlive()) continue;
            Vec3 at = hero.getPosition(partialTick);
            paint.mark(at.x, at.z, at.y + 0.04D, 0.95D + Math.sin(turn * 5.0D) * 0.05D, turn, UnitColors.of(hero.getType()), 0.9F);
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggedOutEvent event) {
        DamageNumbers.clear();
        LevelUpArt.clear();
        FoeBars.clear();
        StatusArt.clear();
        LandingArt.clear();
        HarvestArt.clear();
        RangeArt.clear();
        HeroHud.clear();
    }
}
