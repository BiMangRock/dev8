package changmin.changmin_villager_turret.screens.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.screens.net.FoeRising;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.RenderLivingEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import net.minecraft.util.RandomSource;
import java.util.Set;

/** 웨이브 좀비가 초록 소환진 위로 흙을 헤치고 기어 나오는 모습 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class RisingGround {

    /** 소환진이 사라질 때까지 (초) */
    private static final double LENGTH = 3.0D;
    /** 몸이 올라오기 시작하는 때와 걸리는 시간 (초) */
    private static final double RISE_FROM = 0.6D;
    private static final double RISE_TIME = 1.6D;
    private static final double SEEN = 64.0D;

    private record Rise(Vec3 at, long since) {
        double seconds(ClientLevel level, float partialTick) {
            return (level.getGameTime() - this.since + partialTick) / 20.0D;
        }
    }

    private static final Int2ObjectMap<Rise> RISES = new Int2ObjectOpenHashMap<>();
    /** 지금 땅속으로 내려 그리는 중인 몹. 그리고 나서 꼭 되돌립니다. */
    private static final Set<LivingEntity> SUNK = new HashSet<>();

    private RisingGround() {}

    public static void receive(FoeRising message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != null) RISES.put(message.entityId(), new Rise(new Vec3(message.x(), message.y(), message.z()), level.getGameTime()));
    }

    static void clear() {
        RISES.clear();
    }

    // ── 몸 ──

    /** 몹을 그리기 전에 땅속으로 내립니다. GeckoLib 몹은 UnitGeoRenderer가 부릅니다. */
    public static boolean sink(LivingEntity foe, float partialTick, PoseStack pose) {
        if (RISES.isEmpty() || !(foe.level() instanceof ClientLevel level)) return false;
        Rise rise = RISES.get(foe.getId());
        if (rise == null) return false;
        double up = ease((rise.seconds(level, partialTick) - RISE_FROM) / RISE_TIME);
        if (up >= 1.0D) return false;
        pose.translate(0.0D, -(foe.getBbHeight() * 1.15D + 0.2D) * (1.0D - up), 0.0D);
        return true;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void before(RenderLivingEvent.Pre<?, ?> event) {
        if (RISES.isEmpty() || event.isCanceled()) return;
        event.getPoseStack().pushPose();
        if (sink(event.getEntity(), event.getPartialTick(), event.getPoseStack())) SUNK.add(event.getEntity());
        else event.getPoseStack().popPose();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void after(RenderLivingEvent.Post<?, ?> event) {
        if (SUNK.remove(event.getEntity())) event.getPoseStack().popPose();
    }

    // ── 흙 ──

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || RISES.isEmpty() || mc.level == null || mc.isPaused()) return;
        RISES.values().removeIf(rise -> rise.seconds(mc.level, 0.0F) > LENGTH || rise.seconds(mc.level, 0.0F) < 0.0D);
        for (Rise rise : RISES.values()) dig(mc.level, rise);
    }

    private static void dig(ClientLevel level, Rise rise) {
        long ticks = level.getGameTime() - rise.since;
        if (ticks < 8 || ticks > 42 || ticks % 2 != 0) return;
        BlockState ground = level.getBlockState(BlockPos.containing(rise.at.x, rise.at.y - 0.2D, rise.at.z));
        if (ground.getRenderShape() == RenderShape.INVISIBLE) ground = Blocks.DIRT.defaultBlockState();
        RandomSource random = level.random;
        for (int i = 0; i < 3; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0D, x = Math.cos(angle), z = Math.sin(angle);
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), rise.at.x + x * 0.4D, rise.at.y + 0.1D, rise.at.z + z * 0.4D,
                    x * 0.12D, 0.15D + random.nextDouble() * 0.15D, z * 0.12D);
        }
        if (ticks % 12 == 8) {
            level.playLocalSound(rise.at.x, rise.at.y, rise.at.z, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 0.35F, 0.6F + random.nextFloat() * 0.3F, false);
        }
    }

    // ── 소환진 ──

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || RISES.isEmpty() || mc.level == null) return;
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(Type.CIRCLE);
        Vec3 eye = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        for (Rise rise : RISES.values()) {
            if (rise.at.distanceToSqr(eye) > SEEN * SEEN) continue;
            double t = rise.seconds(mc.level, event.getPartialTick());
            pose.pushPose();
            pose.translate(rise.at.x - eye.x, rise.at.y - eye.y + 0.02D, rise.at.z - eye.z);
            double shown = Mth.clamp(t / 0.5D, 0.0D, 1.0D) * Mth.clamp((LENGTH - t) * 2.0D, 0.0D, 1.0D);
            // 흙구멍은 돌지 않고, 소환진만 천천히 돕니다
            flat(out, pose.last().pose(), 0.65D * Mth.clamp((t - 0.3D) * 3.0D, 0.0D, 1.0D), 0.5F, 1.0F, Mth.clamp((t - 0.3D) * 5.0D, 0.0D, 1.0D) * Mth.clamp((LENGTH - t) * 1.5D, 0.0D, 1.0D));
            pose.translate(0.0D, 0.01D, 0.0D);
            pose.mulPose(Axis.YP.rotationDegrees((float) (t * 50.0D)));
            flat(out, pose.last().pose(), 1.1D * Mth.clamp(t * 2.5D, 0.0D, 1.0D), 0.0F, 0.5F, shown);
            pose.popPose();
        }
        buffers.endBatch(Type.CIRCLE);
    }

    private static void flat(VertexConsumer out, Matrix4f at, double half, float u0, float u1, double alpha) {
        if (alpha <= 0.01D || half <= 0.01D) return;
        float h = (float) half, a = (float) alpha;
        out.vertex(at, -h, 0.0F, -h).color(1.0F, 1.0F, 1.0F, a).uv(u0, 0.0F).endVertex();
        out.vertex(at, -h, 0.0F, h).color(1.0F, 1.0F, 1.0F, a).uv(u0, 1.0F).endVertex();
        out.vertex(at, h, 0.0F, h).color(1.0F, 1.0F, 1.0F, a).uv(u1, 1.0F).endVertex();
        out.vertex(at, h, 0.0F, -h).color(1.0F, 1.0F, 1.0F, a).uv(u1, 0.0F).endVertex();
    }

    private static double ease(double k) {
        k = Mth.clamp(k, 0.0D, 1.0D);
        return k * k * (3.0D - 2.0D * k);
    }

    private static final class Type extends RenderType {

        /** 왼쪽 반은 소환진, 오른쪽 반은 흙구멍 */
        static final RenderType CIRCLE = create("changmin_villager_turret_rising", DefaultVertexFormat.POSITION_COLOR_TEX, VertexFormat.Mode.QUADS, 4096, false, false,
                CompositeState.builder()
                        .setShaderState(new ShaderStateShard(GameRenderer::getPositionColorTexShader))
                        .setTextureState(new TextureStateShard(new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/rising_circle.png"), false, false))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .setLayeringState(VIEW_OFFSET_Z_LAYERING)
                        .setWriteMaskState(COLOR_WRITE)
                        .createCompositeState(false));

        private Type(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }
}
