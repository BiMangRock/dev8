package changmin.changmin_villager_turret.banners.client;

import com.mojang.math.Axis;
import changmin.changmin_villager_turret.banners.BannerEntity;
import changmin.changmin_villager_turret.combat.client.BoxModels;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.logging.LogUtils;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** 불 배너 하나의 돌판과 불길. 돌판은 땅이나 개수가 바뀔 때만 다시 굽고, 평소에는 그래픽카드에 둔 것을 그대로 그립니다. */
final class FireView {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double PLATE_DISTANCE = 128.0D;
    private static final double FLAME_DISTANCE = 64.0D;
    private static final double SMALL_FLAME_DISTANCE = 32.0D;
    private static final float FLAME_SECONDS = 4.0F;

    private final BlockPos center;
    @Nullable
    private VertexBuffer plate;
    private List<FirePlate.Flame> flames = List.of();
    private AABB bounds;
    private int landHash;
    private boolean asked;
    @Nullable
    private CompletableFuture<FirePlate.Baked> baking;

    FireView(BannerEntity banner) {
        this.center = banner.blockPosition();
        this.bounds = new AABB(this.center);
    }

    void update(FirePlate.Land land) {
        if (this.baking != null) {
            if (!this.baking.isDone()) return;
            this.finish();
        }
        int hash = 31 * (31 * (31 * Double.hashCode(land.radius()) + Arrays.hashCode(land.height())) + Arrays.hashCode(land.cut())) + Arrays.hashCode(land.light());
        if (this.asked && hash == this.landHash) return;
        this.asked = true;
        this.landHash = hash;
        this.bounds = new AABB(this.center).inflate(land.reach(), 6.0D, land.reach());
        var atlas = FirePlate.blockAtlas();
        this.baking = CompletableFuture.supplyAsync(() -> FirePlate.bake(land, atlas), Util.backgroundExecutor());
    }

    private void finish() {
        try {
            FirePlate.Baked baked = this.baking.join();
            if (this.plate == null) this.plate = new VertexBuffer(VertexBuffer.Usage.STATIC);
            this.plate.bind();
            this.plate.upload(baked.buffer());
            VertexBuffer.unbind();
            this.flames = baked.flames();
        } catch (RuntimeException e) {
            LOGGER.error("불 배너의 땅을 만들지 못했습니다", e);
        }
        this.baking = null;
    }

    void close() {
        if (this.plate != null) this.plate.close();
        this.plate = null;
        this.flames = List.of();
    }

    void draw(RenderLevelStageEvent event, MultiBufferSource buffers) {
        if (this.baking != null && this.baking.isDone()) this.finish();
        Vec3 camera = event.getCamera().getPosition();
        double x = this.center.getX() + 0.5D - camera.x, y = this.center.getY() - camera.y, z = this.center.getZ() + 0.5D - camera.z;
        double distance = Math.sqrt(x * x + y * y + z * z);
        if (this.plate == null || distance > PLATE_DISTANCE || !event.getFrustum().isVisible(this.bounds)) return;
        PoseStack stack = event.getPoseStack();
        stack.pushPose();
        stack.translate(x, y, z);
        RenderType type = RenderType.solid();
        type.setupRenderState();
        RenderSystem.disableCull();
        this.plate.bind();
        this.plate.drawWithShader(stack.last().pose(), event.getProjectionMatrix(), GameRenderer.getRendertypeSolidShader());
        VertexBuffer.unbind();
        RenderSystem.enableCull();
        type.clearRenderState();
        if (distance < FLAME_DISTANCE) this.drawFlames(stack, buffers, distance < SMALL_FLAME_DISTANCE);
        stack.popPose();
    }

    private void drawFlames(PoseStack stack, MultiBufferSource buffers, boolean small) {
        float seconds = (Minecraft.getInstance().level.getGameTime() % 24000L + Minecraft.getInstance().getFrameTime()) / 20.0F;
        for (int i = 0; i < this.flames.size(); i++) {
            FirePlate.Flame flame = this.flames.get(i);
            if (!flame.tall() && !small) continue;
            stack.pushPose();
            stack.translate(flame.x() / 16.0F, flame.y() / 16.0F, flame.z() / 16.0F);
            stack.mulPose(Axis.YP.rotation(i * 2.1F));
            float scale = flame.size() / 16.0F;
            stack.scale(scale, scale, scale);
            BoxModels.draw(flame.tall() ? "flame_tall" : "flame_patch", "idle", (seconds + i * 1.37F) % FLAME_SECONDS, stack, buffers, LightTexture.FULL_BRIGHT);
            stack.popPose();
        }
    }
}
