package changmin.changmin_villager_turret.roulette.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.effect.Look;
import changmin.changmin_villager_turret.roulette.effect.Looks;
import changmin.changmin_villager_turret.roulette.net.LookSync;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 룰렛 때문에 달라진 몹의 크기와, 머리 위에 뜨는 별과 그림 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class ClientLooks {

    private static final double SEEN = 40.0D;

    private ClientLooks() {}

    public static void receive(LookSync message) {
        if (message.look().isPlain()) Looks.seen().remove(message.entityId());
        else Looks.seen().put(message.entityId(), message.look());
        Entity entity = Minecraft.getInstance().level == null ? null : Minecraft.getInstance().level.getEntity(message.entityId());
        if (entity != null) entity.refreshDimensions();
    }

    /** 몹을 그리기 전에 크기를 바꿉니다. GeckoLib 몹은 UnitGeoRenderer가 부릅니다. */
    public static void scale(LivingEntity entity, PoseStack pose) {
        float scale = Looks.of(entity).scale();
        if (scale != 1.0F) pose.scale(scale, scale, scale);
    }

    @SubscribeEvent
    public static void beforeLiving(RenderLivingEvent.Pre<?, ?> event) {
        if (Looks.seen().isEmpty() || Looks.of(event.getEntity()).scale() == 1.0F) return;
        event.getPoseStack().pushPose();
        scale(event.getEntity(), event.getPoseStack());
    }

    @SubscribeEvent
    public static void afterLiving(RenderLivingEvent.Post<?, ?> event) {
        if (!Looks.seen().isEmpty() && Looks.of(event.getEntity()).scale() != 1.0F) event.getPoseStack().popPose();
    }

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || Looks.seen().isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) return;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        Vec3 camera = event.getCamera().getPosition();
        float partialTick = event.getPartialTick();
        for (Int2ObjectMap.Entry<Look> entry : Looks.seen().int2ObjectEntrySet()) {
            Entity entity = mc.level.getEntity(entry.getIntKey());
            Look look = entry.getValue();
            if (entity == null || !entity.isAlive() || look.stars() == 0 && look.icons() == 0 || entity.distanceToSqr(mc.player) > SEEN * SEEN) continue;
            // 똑같은 얼굴: 누가 위험한지 보이지 않습니다
            if (Live.has(entity, Fx.SAME_FACE)) continue;
            Vec3 at = entity.getPosition(partialTick).subtract(camera);
            PoseStack pose = event.getPoseStack();
            pose.pushPose();
            pose.translate(at.x, at.y + entity.getBbHeight() + 0.75D, at.z);
            pose.mulPose(event.getCamera().rotation());
            badges(look, entity, partialTick, pose, buffers);
            pose.popPose();
        }
        buffers.endBatch();
    }

    private static void badges(Look look, Entity entity, float partialTick, PoseStack pose, MultiBufferSource buffers) {
        if (look.stars() > 0) {
            Font font = Minecraft.getInstance().font;
            String stars = "\u2605".repeat(look.stars());
            pose.pushPose();
            pose.scale(-0.028F, -0.028F, 0.028F);
            int color = look.stars() >= 5 ? 0xFFFF5A4A : look.stars() >= 3 ? 0xFFFFB02E : 0xFFFFE27A;
            font.drawInBatch(stars, -font.width(stars) / 2.0F, 0.0F, color, false, pose.last().pose(), buffers, false, 0x60000000, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
        int count = Integer.bitCount(look.icons());
        int index = 0;
        for (Look.Badge badge : Look.Badge.values()) {
            if (!look.has(badge)) continue;
            pose.pushPose();
            pose.translate(((count - 1) / 2.0D - index++) * 0.42D, 0.3D + Mth.sin((entity.tickCount + partialTick) * 0.1F) * 0.03D, 0.0D);
            pose.mulPose(Vector3f.YP.rotationDegrees(180.0F));
            pose.scale(0.38F, 0.38F, 0.38F);
            FxModels.draw(badge.fx, pose, buffers, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggedOutEvent event) {
        Looks.seen().clear();
    }

    @SubscribeEvent
    public static void onUnload(WorldEvent.Unload event) {
        if (event.getWorld().isClientSide()) Looks.seen().clear();
    }
}
