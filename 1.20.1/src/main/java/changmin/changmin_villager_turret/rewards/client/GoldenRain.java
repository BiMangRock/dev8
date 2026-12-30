package changmin.changmin_villager_turret.rewards.client;

import net.minecraft.util.RandomSource;
import com.mojang.math.Axis;
import changmin.changmin_villager_turret.rewards.GoldenThroneBlockEntity;
import changmin.changmin_villager_turret.rewards.PropBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 황금 비 장면. 구름이 모이고, 금화와 보석이 떨어져 튀다가, 큰 보물이 내려오고, 모두 앉은 사람에게 모입니다.
 * 받는 물건은 서버가 따로 줍니다. 여기서는 그림만 그립니다. 시간은 초, 길이는 블록입니다.
 */
final class GoldenRain {

    /** 앉은 순간이 도안의 몇 초인지 */
    static final float SEATED = 1.4F;
    static final float RAIN = 2.4F;
    static final float CLOSE = 13.0F;

    private static final float FIRST_DROP = 2.3F;
    private static final float LAST_DROP = 9.0F;
    private static final float COLLECT = 11.6F;
    private static final float SKY = 5.6F;
    private static final float SEAT = 1.25F;
    private static final float FALL = 0.95F;
    private static final float BOUNCE = 0.36F;
    private static final float SECOND_BOUNCE = 0.22F;
    private static final float TREASURE_SIZE = 1.0F;
    private static final int STREAKS = 90;

    /** 떨어지는 것의 종류. flat은 바닥에 납작하게 눕습니다. */
    private enum Kind {
        COIN("drop_coin", 220, 0.6F, true),
        INGOT("drop_ingot", 24, 0.6F, true),
        DIAMOND("drop_diamond", 16, 0.62F, false),
        EMERALD("emerald", 10, 0.46F, false),
        CONDENSED("condensed_emerald", 2, 0.5F, false),
        TOKEN("universal_token_low", 2, 0.55F, false);

        private final String model;
        private final int count;
        private final float scale;
        private final boolean flat;

        Kind(String model, int count, float scale, boolean flat) {
            this.model = model;
            this.count = count;
            this.scale = scale;
            this.flat = flat;
        }
    }

    private record Drop(Kind kind, float start, float x, float ground, float z, float driftX, float driftZ,
                        float turn, float spinX, float spinZ, float lie, float delay) {}

    private record Cloud(float x, float z, float size, int index) {}

    private static final List<Cloud> CLOUDS = List.of(new Cloud(0.0F, 1.06F, 6.2F, 0), new Cloud(-2.4F, 0.38F, 4.2F, 1),
            new Cloud(2.3F, 0.63F, 4.6F, 2), new Cloud(-1.06F, -1.38F, 4.2F, 3), new Cloud(1.38F, -1.25F, 3.8F, 4), new Cloud(-0.63F, 2.7F, 4.6F, 5));

    private final long seed;
    private final ItemStack treasure;
    private final float treasureX;
    private final float treasureZ;
    private final float treasureGround;
    private final List<Drop> drops = new ArrayList<>();
    private final float[][] streaks = new float[STREAKS][];

    GoldenRain(GoldenThroneBlockEntity throne) {
        this.seed = throne.rainSeed();
        this.treasure = throne.treasure();
        RandomSource random = RandomSource.create(this.seed);
        Map<BlockPos, Float> grounds = new HashMap<>();
        float angle = PropBlockRenderer.angleOf(throne.getBlockState().getValue(PropBlock.FACING)) * Mth.DEG_TO_RAD;
        float sin = Mth.sin(angle);
        float cos = Mth.cos(angle);

        for (Kind kind : Kind.values()) {
            for (int i = 0; i < kind.count; i++) {
                float x, z;
                do { // 왕좌와 그 앞에 앉은 사람 자리는 비워 둠
                    float a = random.nextFloat() * Mth.TWO_PI;
                    float distance = 0.75F + 2.3F * Mth.sqrt(random.nextFloat());
                    x = Mth.sin(a) * distance;
                    z = Mth.cos(a) * distance * 0.9F - 0.25F;
                } while (Math.abs(x) < 0.7F && z > -0.8F && z < 0.7F);
                float when = random.nextFloat();
                if (!kind.flat) when = 0.15F + 0.8F * when;
                float worldX = x * cos + z * sin;
                float worldZ = z * cos - x * sin;
                float lift = kind.flat ? 0.02F + 0.03F * random.nextFloat() : 0.01F;
                this.drops.add(new Drop(kind, FIRST_DROP + (LAST_DROP - FIRST_DROP) * when, worldX,
                        ground(throne, worldX, worldZ, grounds) + lift, worldZ,
                        (random.nextFloat() - 0.5F) * 0.28F, (random.nextFloat() - 0.5F) * 0.28F, random.nextFloat() * Mth.TWO_PI,
                        (random.nextFloat() - 0.5F) * 14.0F, (random.nextFloat() - 0.5F) * 14.0F,
                        kind.flat ? (random.nextFloat() - 0.5F) * 0.3F : kind == Kind.DIAMOND ? 0.0F : -1.45F, random.nextFloat()));
            }
        }
        for (int i = 0; i < STREAKS; i++) {
            this.streaks[i] = new float[]{(random.nextFloat() - 0.5F) * 6.2F, (random.nextFloat() - 0.5F) * 5.6F, random.nextFloat(), 0.8F + random.nextFloat() * 0.5F};
        }
        this.treasureX = -1.45F * cos - 1.25F * sin;
        this.treasureZ = -1.25F * cos + 1.45F * sin;
        this.treasureGround = ground(throne, this.treasureX, this.treasureZ, grounds);
    }

    long seed() {
        return this.seed;
    }

    /** 이 자리의 바닥 높이 (왕좌 바닥 기준). 위로 2칸, 아래로 5칸까지 찾습니다. */
    private static float ground(GoldenThroneBlockEntity throne, float x, float z, Map<BlockPos, Float> known) {
        BlockPos origin = throne.getBlockPos();
        BlockPos column = new BlockPos(origin.getX() + Mth.floor(x + 0.5F), origin.getY(), origin.getZ() + Mth.floor(z + 0.5F));
        return known.computeIfAbsent(column, c -> {
            Level level = throne.getLevel();
            for (int dy = 2; dy >= -5; dy--) {
                BlockPos pos = c.above(dy);
                VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
                if (!shape.isEmpty()) return dy + (float) shape.max(net.minecraft.core.Direction.Axis.Y);
            }
            return -5.0F;
        });
    }

    /** 왕좌 블록 가운데 바닥이 (0,0,0) */
    void render(float time, PoseStack pose, MultiBufferSource buffers, int light) {
        int bright = LightTexture.pack(Math.max(13, LightTexture.block(light)), LightTexture.sky(light));
        this.renderClouds(time, pose, buffers, bright);
        for (Drop drop : this.drops) renderDrop(drop, time, pose, buffers, bright);
        this.renderTreasure(time, pose, buffers, bright);
        this.renderStreaks(time, pose, buffers);
    }

    private void renderClouds(float time, PoseStack pose, MultiBufferSource buffers, int light) {
        PropModel model = PropModel.get("golden_cloud");
        if (model == null) return;
        for (Cloud cloud : CLOUDS) {
            int i = cloud.index;
            float shown = ease(1.5F + i * 0.12F, 2.5F + i * 0.12F, time) * (1.0F - ease(10.6F + i * 0.08F, 11.6F + i * 0.08F, time));
            if (shown <= 0.01F) continue;
            float scale = PropModel.SCALE * cloud.size * (0.4F + 0.6F * shown);
            pose.pushPose();
            pose.translate(cloud.x * (1.7F - 0.7F * shown) + Mth.sin(time * 0.3F + i) * 0.06F,
                    SKY + 0.75F * (1.0F - shown) + i % 3 * 0.22F, cloud.z * (1.5F - 0.5F * shown));
            pose.scale(scale, scale, scale);
            model.renderStill(pose, buffers, light);
            pose.popPose();
        }
    }

    private static void renderDrop(Drop drop, float time, PoseStack pose, MultiBufferSource buffers, int light) {
        float t = time - drop.start;
        float collected = Mth.clamp((time - COLLECT - drop.delay * 0.8F) / 0.55F, 0.0F, 1.0F);
        PropModel model = PropModel.get(drop.kind.model);
        if (t < 0.0F || collected >= 1.0F || model == null) return;

        float scale = drop.kind.scale;
        float settled = 0.0F;
        float y;
        if (t < FALL) {
            float u = t / FALL;
            y = Mth.lerp(u * 0.45F + u * u * 0.55F, SKY - 0.2F, drop.ground);
        } else {
            float after = t - FALL;
            settled = Mth.clamp(after / (BOUNCE + SECOND_BOUNCE), 0.0F, 1.0F);
            float bounce = after < BOUNCE ? 0.4F * hop(after / BOUNCE)
                    : after < BOUNCE + SECOND_BOUNCE ? 0.12F * hop((after - BOUNCE) / SECOND_BOUNCE) : 0.0F;
            y = drop.ground + bounce;
        }
        float x = drop.x - drop.driftX * (1.0F - settled);
        float z = drop.z - drop.driftZ * (1.0F - settled);
        float spin = (1.0F - settled) * Math.max(0.0F, 1.6F - t);
        float rx = drop.lie * settled + drop.spinX * spin;
        if (drop.lie < -1.0F) y += 0.04F * settled; // 누운 보석은 두께만큼 띄움
        if (collected > 0.0F) {
            float u = collected * collected;
            x *= 1.0F - u;
            z *= 1.0F - u;
            y = Mth.lerp(u, y, SEAT) + 0.5F * Mth.sin(Mth.PI * collected);
            scale *= 1.0F - u * 0.75F;
            rx += collected * 5.0F;
        }
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotation(drop.turn));
        pose.mulPose(Axis.XP.rotation(rx));
        pose.mulPose(Axis.ZP.rotation(drop.spinZ * spin));
        pose.scale(PropModel.SCALE * scale, PropModel.SCALE * scale, PropModel.SCALE * scale);
        model.renderStill(pose, buffers, light);
        pose.popPose();
    }

    private void renderTreasure(float time, PoseStack pose, MultiBufferSource buffers, int light) {
        float down = ease(9.0F, 11.1F, time);
        float taken = ease(COLLECT + 0.9F, COLLECT + 1.4F, time);
        if (time < 9.0F || taken >= 1.0F || this.treasure.isEmpty()) return;
        float size = TREASURE_SIZE * (0.35F + 0.65F * down) * (1.0F - taken * 0.9F);
        float rest = this.treasureGround + 0.2F + TREASURE_SIZE / 2.0F;
        pose.pushPose();
        pose.translate(this.treasureX * (1.0F - taken), Mth.lerp(taken, Mth.lerp(down, SKY - 0.3F, rest) + 0.05F * Mth.sin(time * 2.0F), SEAT),
                this.treasureZ * (1.0F - taken));
        pose.mulPose(Axis.YP.rotation((1.0F - down) * 7.0F + time * 0.5F));
        PropItemRenderer.drawFloating(this.treasure, pose, buffers, size, light);
        pose.popPose();
    }

    /** 가늘게 내리는 금빛 */
    private void renderStreaks(float time, PoseStack pose, MultiBufferSource buffers) {
        float alpha = Mth.clamp((time - 2.2F) * 2.0F, 0.0F, 1.0F) * Mth.clamp((9.6F - time) * 2.0F, 0.0F, 1.0F);
        if (alpha <= 0.0F) return;
        VertexConsumer consumer = buffers.getBuffer(RenderType.lightning());
        Matrix4f matrix = pose.last().pose();
        for (float[] s : this.streaks) {
            float y = (1.0F - (time * s[3] * 0.9F + s[2]) % 1.0F) * SKY;
            streak(consumer, matrix, s[0] - 0.015F, s[1], s[0] + 0.015F, s[1], y, alpha);
            streak(consumer, matrix, s[0], s[1] - 0.015F, s[0], s[1] + 0.015F, y, alpha);
        }
    }

    /** 어느 쪽에서도 보이게 앞뒤로 한 번씩 */
    private static void streak(VertexConsumer consumer, Matrix4f matrix, float x0, float z0, float x1, float z1, float y, float alpha) {
        float top = y + 0.16F;
        float[][] corners = {{x0, y, z0}, {x1, y, z1}, {x1, top, z1}, {x0, top, z0}};
        for (int i = 0; i < 8; i++) {
            float[] c = corners[i < 4 ? i : 7 - i];
            consumer.vertex(matrix, c[0], c[1], c[2]).color(1.0F, 0.84F, 0.4F, alpha * 0.8F).endVertex();
        }
    }

    private static float hop(float u) {
        return 4.0F * u * (1.0F - u);
    }

    private static float ease(float from, float to, float time) {
        float u = Mth.clamp((time - from) / (to - from), 0.0F, 1.0F);
        return u * u * (3.0F - 2.0F * u);
    }
}
