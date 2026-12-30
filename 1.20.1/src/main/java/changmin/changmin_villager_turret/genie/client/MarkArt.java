package changmin.changmin_villager_turret.genie.client;

import changmin.changmin_villager_turret.util.WalkPose;
import com.mojang.math.Axis;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.genie.wish.Mark;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

/** 소원이 걸린 터렛과 적에 덧그리는 것: 둘레를 도는 칼날과 깃털과 방패, 하트, 여우 가면 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class MarkArt {

    /** 여우 가면을 쓴 바닐라 좀비는 이만큼 커 보입니다. */
    private static final float MASKED_SIZE = 1.32F;
    private static final double VIEW = 64.0D;
    /** 나타나고 사라지는 데 걸리는 틱 */
    private static final float FADE = 8.0F;
    /** 얼음이 굳는 동안은 화면에서도 마저 움직여 제자리에 섭니다. */
    private static final int SETTLE_TICKS = 5;
    private static final int HEARTS = 14;
    private static final float HEART_RISE_TICKS = 38.0F;

    private MarkArt() {}

    @SubscribeEvent
    public static void onRender(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS || mc.level == null || ClientMarks.ALL.isEmpty()) return;
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffer = mc.renderBuffers().bufferSource();
        PoseStack pose = event.getPoseStack();
        float partialTick = event.getPartialTick();
        // 엔티티보다 먼저 그려야 비치는 얼음 너머로도 보입니다. 이때는 아직 빛의 방향이 정해지지 않아 직접 정합니다.
        if (mc.level.effects().constantAmbientLight()) Lighting.setupNetherLevel(pose.last().pose());
        else Lighting.setupLevel(pose.last().pose());
        for (var entry : ClientMarks.ALL.int2ObjectEntrySet()) {
            Entity entity = mc.level.getEntity(entry.getIntKey());
            if (!(entity instanceof LivingEntity living) || !living.isAlive() || living.isInvisible()
                    || living.distanceToSqr(camera) > VIEW * VIEW) continue;
            Vec3 at = living.getPosition(partialTick).subtract(camera);
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(living.getEyePosition()));
            for (Map.Entry<Mark, ClientMarks.Span> mark : entry.getValue().entrySet()) {
                pose.pushPose();
                pose.translate(at.x, at.y, at.z);
                draw(mark.getKey(), mark.getValue(), living, mc.level, partialTick, pose, buffer, light);
                pose.popPose();
            }
        }
        buffer.endBatch();
    }

    private static void draw(Mark mark, ClientMarks.Span span, LivingEntity entity, ClientLevel level, float partialTick,
                             PoseStack pose, MultiBufferSource buffer, int light) {
        float age = level.getGameTime() - span.from() + partialTick;
        float left = span.until() - level.getGameTime() - partialTick;
        if (left <= 0.0F) return;
        float size = Math.min(1.0F, Math.min(age, left) / FADE);
        switch (mark) {
            case POWER -> orbit("power_blade", 4, 0.56F, 2.6F, 1.25F, 0.0F, age, size, entity, pose, buffer, light);
            case SPEED -> orbit("wind_feather", 5, 0.44F, 5.4F, 1.4F, 0.15F, age, size, entity, pose, buffer, light);
            case SHIELD -> orbit("ward_shield", 4, 0.50F, 1.3F, 1.5F, 0.3F, age, size, entity, pose, buffer, light);
            case HEARTS -> hearts(age, entity, pose, buffer, light);
            case MASK -> mask(entity, partialTick, pose, buffer, light);
            case ICE -> {}
        }
    }

    /** @param extra 여러 소원이 함께 걸렸을 때 겹치지 않도록 바깥으로 더 벌리는 거리 */
    private static void orbit(String model, int count, float height, float speed, float scale, float extra, float age, float size,
                              LivingEntity entity, PoseStack pose, MultiBufferSource buffer, int light) {
        float seconds = age / 20.0F;
        float radius = (0.55F + entity.getBbWidth() * 0.65F + extra) * (0.4F + 0.6F * size);
        for (int i = 0; i < count; i++) {
            float angle = seconds * speed + i * Mth.TWO_PI / count;
            pose.pushPose();
            pose.translate(Mth.cos(angle) * radius, height + 0.09F * Mth.sin(seconds * 3.0F + i * 2.0F), Mth.sin(angle) * radius);
            pose.mulPose(Axis.YP.rotation(-angle - Mth.HALF_PI));
            pose.scale(scale * size, scale * size, scale * size);
            StillArt.draw(model, pose, buffer, light);
            pose.popPose();
        }
    }

    private static void hearts(float age, LivingEntity entity, PoseStack pose, MultiBufferSource buffer, int light) {
        for (int i = 0; i < HEARTS; i++) {
            float rise = (age - i * 2.6F) / HEART_RISE_TICKS;
            if (rise <= 0.0F || rise >= 1.0F) continue;
            float angle = i * 1.9F + rise * 3.0F;
            float radius = 0.25F + entity.getBbWidth() * 0.5F + 0.2F * (i % 3);
            float size = (0.9F + 0.5F * (i % 2)) * (float) Math.pow(Mth.sin(rise * Mth.PI), 0.6D);
            pose.pushPose();
            pose.translate(Mth.cos(angle) * radius, 0.12F + 2.3F * rise, Mth.sin(angle) * radius);
            pose.mulPose(Axis.YP.rotation(-angle - Mth.HALF_PI));
            pose.scale(size, size, size);
            StillArt.draw("heart_bit", pose, buffer, light);
            pose.popPose();
        }
    }

    /** 가면 모델의 목 높이는 21/16칸입니다. */
    private static void mask(LivingEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float grown = entity instanceof Zombie ? MASKED_SIZE : 1.0F;
        float size = grown * (entity.isBaby() ? 0.75F : 1.0F);
        double neck = (entity.getEyeHeight() - 0.24D * (entity.isBaby() ? 0.75D : 1.0D)) * grown;
        pose.translate(0.0D, neck, 0.0D);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - Mth.rotLerp(partialTick, entity.yHeadRotO, entity.yHeadRot)));
        pose.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(partialTick, entity.xRotO, entity.getXRot())));
        pose.scale(size, size, size);
        pose.translate(0.0D, -21.0D / 16.0D, 0.0D);
        StillArt.draw("fox_mask", pose, buffer, light);
    }

    @SubscribeEvent
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
        if (event.getEntity() instanceof Zombie zombie && ClientMarks.age(zombie, Mark.MASK) >= 0) {
            event.getPoseStack().scale(MASKED_SIZE, MASKED_SIZE, MASKED_SIZE);
        }
    }

    /** 언 적은 화면에서도 멈춰 있습니다. */
    @SubscribeEvent
    public static void onUpdate(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (!entity.level().isClientSide || !entity.isAlive() || ClientMarks.age(entity, Mark.ICE) < SETTLE_TICKS) return;
        entity.yBodyRotO = entity.yBodyRot;
        entity.yHeadRotO = entity.yHeadRot;
        entity.oAttackAnim = entity.attackAnim;
        WalkPose.stop(entity.walkAnimation);
        if (entity.hurtTime > 0) entity.hurtTime--;
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase == TickEvent.Phase.END && mc.level != null && mc.level.getGameTime() % 20 == 0) ClientMarks.forgetFinished(mc.level.getGameTime());
    }

    /** 멀어져서 사라진 엔티티는 다시 보일 때 서버가 새로 알려 줍니다. */
    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide) ClientMarks.ALL.remove(event.getEntity().getId());
    }

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientMarks.ALL.clear();
    }
}
