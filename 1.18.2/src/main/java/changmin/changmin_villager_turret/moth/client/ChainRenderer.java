package changmin.changmin_villager_turret.moth.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.GlowRenderType;
import changmin.changmin_villager_turret.moth.MothChainEntity;
import changmin.changmin_villager_turret.moth.MothWitchEntity;
import changmin.changmin_villager_turret.moth.client.MothLight.Sheet;
import changmin.changmin_villager_turret.queen.client.Piece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.geo.render.built.GeoBone;

import java.util.function.DoubleFunction;

import static changmin.changmin_villager_turret.moth.client.MothLight.clamp;
import static changmin.changmin_villager_turret.moth.client.MothLight.ease;
import static changmin.changmin_villager_turret.moth.client.MothLight.mix;
import static changmin.changmin_villager_turret.moth.client.MothLight.out;

/** 달실 사슬의 그림: 손에서 나간 사슬, 몸을 두른 고리, 초승달 문에서 날아와 꽂힌 사슬. 도안 페이지의 chainScene과 같은 식입니다. */
final class ChainRenderer extends EntityRenderer<MothChainEntity> {

    private static final ResourceLocation TEXTURE = new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/moth_chain.png");
    /** 사슬 고리 하나의 길이(블록) */
    private static final double PITCH = 5.2D / 16.0D;
    private static final double LATCH = MothChainEntity.LATCH_TICKS / 20.0D;
    /** 나방이 맞은 뒤 사슬이 꽂히기까지의 초 */
    private static final double LAND = MothChainEntity.STRIKE_DELAY / 20.0D;
    private static final int MOTHS = 12;

    /** 사슬 조각 모음. 뼈 하나씩만 골라 여러 번 그립니다. */
    private static final Piece KIT = new Piece("moth_chain", "still", true);
    private static double clock;

    ChainRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(MothChainEntity chain) {
        return TEXTURE;
    }

    @Override
    public void render(MothChainEntity chain, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        Entity host = chain.host();
        Vec3 here = chain.getPosition(partialTick), feet = host == null ? here : host.getPosition(partialTick);
        double time = chain.level.getGameTime() % 240000L + partialTick;
        clock = Math.max(clock, time);
        KIT.pose(clock);
        double t = (chain.tickCount + partialTick) / 20.0D, end = t - chain.endAt() / 20.0D;
        float wide = host == null ? 0.6F : host.getBbWidth(), tall = host == null ? 1.95F : host.getBbHeight();
        pose.pushPose();
        pose.translate(feet.x - here.x, feet.y - here.y, feet.z - here.z);
        Vec3 chest = new Vec3(0.0D, tall * 0.7D, 0.0D);
        double hit = 0.0D;
        for (int i = 0; i < MothChainEntity.SLOTS; i++) {
            double landed = chain.calledAt(i) < 0 ? -1.0D : t - chain.calledAt(i) / 20.0D - LAND;
            if (landed > 0.0D) hit = Math.max(hit, Math.exp(-landed * 9.0D));
        }
        // 그림의 종류를 자주 바꾸면 느려지므로 몸을 모두 그린 다음에 빛나는 곳을 그립니다
        int lit = LightTexture.pack(Math.max(9, LightTexture.block(light)), LightTexture.sky(light));
        draw(new Brush(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), lit), chain, partialTick, feet, chest, t, end, hit, wide, tall);
        draw(new Brush(pose, buffer.getBuffer(GlowRenderType.glow(GlowRenderType.maskOf(TEXTURE))), LightTexture.FULL_BRIGHT), chain, partialTick, feet, chest, t, end, hit, wide, tall);
        double glow = hit;
        MothLight.add(pose, feet, 0.0F, 1.0F, sheet -> {
            double y = chest.y * 16.0D, latch = t - LATCH, burst = clamp(1.0D - end / 0.5D);
            if (latch > 0.0D) sheet.board(Sheet.HALO, 0.0D, y, 0.0D, 34.0D + 26.0D * glow, t, MothLight.LILAC, (0.3D + 0.5D * Math.max(glow, Math.exp(-latch * 6.0D))) * (1.0D - clamp(end * 8.0D)), 8.0D);
            if (end > 0.0D) {
                sheet.board(Sheet.HALO, 0.0D, y, 0.0D, 50.0D + 90.0D * out(end / 0.3D), end * 2.0D, MothLight.GOLD, burst, 0.0D);
                sheet.board(Sheet.HALO, 0.0D, y, 0.0D, 26.0D + 50.0D * out(end / 0.3D), -end * 3.0D, MothLight.WHITE, burst, 0.0D);
            }
        });
        if (end > 0.1D) scatter(pose, buffer, chest, end, t, time);
        pose.popPose();
    }

    private static void draw(Brush brush, MothChainEntity chain, float partialTick, Vec3 feet, Vec3 chest, double t, double end, double hit, float wide, float tall) {
        if (chain.holder() instanceof MothWitchEntity witch) thrown(brush, MothWitchRenderer.hand(witch, partialTick).subtract(feet), chest, t, end);
        for (int i = 0; i < MothChainEntity.SLOTS; i++) {
            if (chain.calledAt(i) >= 0) strike(brush, chain, feet, chest, i, t - chain.calledAt(i) / 20.0D, end, wide, tall);
        }
        bands(brush, t, end, hit, wide, tall);
    }

    /** 손에서 나가 적에게 감기는 사슬. 끝나면 손 쪽부터 사라집니다. */
    private static void thrown(Brush brush, Vec3 hand, Vec3 chest, double t, double end) {
        double go = clamp(t / LATCH), gone = clamp((end - 0.1D) / 0.35D), taut = ease((t - LATCH) / 0.35D);
        if (gone >= 1.0D) return;
        double sag = mix(0.0D, -5.0D, taut) * (1.0D - ease((end + 0.3D) / 0.3D)) / 16.0D;
        double hum = t > LATCH && end < 0.0D ? Math.sin(t * 60.0D) * 0.5D / 16.0D * Math.exp(-((t - LATCH) % 0.65D) * 6.0D) : 0.0D;
        // 날아갈 때 옆으로 물결치는 쪽
        Vec3 way = chest.subtract(hand), side = way.cross(new Vec3(0.0D, 1.0D, 0.0D)).normalize();
        DoubleFunction<Vec3> at = q -> hand.add(way.scale(q))
                .add(side.scale((1.0D - taut) * 9.0D / 16.0D * Math.sin(q * 9.0D - t * 26.0D) * q * (1.0D - q * go)))
                .add(0.0D, (sag + (1.0D - taut) * 10.0D / 16.0D) * Math.sin(Math.PI * q) + hum * Math.sin(Math.PI * q * 3.0D), 0.0D);
        links(brush, at, way.length(), gone, go, 0.25D * (1.0D - taut));
        if (go < 1.0D) brush.draw("head", at.apply(go), at.apply(go + 0.02D), t * 14.0D, 1.25D);
    }

    /** 몸을 두른 고리 두 개 */
    private static void bands(Brush brush, double t, double end, double hit, float wide, float tall) {
        if (t < LATCH || end >= 0.12D) return;
        double k = clamp((t - LATCH) / 0.22D), size = mix(1.9D, 0.74D, ease(k)) * (1.0D - 0.12D * hit) * clamp(k * 4.0D) * Math.max(1.0D, wide / 0.6D);
        for (int i = 0; i < 2; i++) {
            int way = i == 0 ? 1 : -1;
            brush.pose.pushPose();
            brush.pose.translate(0.0D, tall * (i == 0 ? 0.77D : 0.48D), 0.0D);
            brush.pose.mulPose(Vector3f.YP.rotation((float) ((1.0D - ease(k)) * 7.0D * way + i * 2)));
            brush.pose.mulPose(Vector3f.ZP.rotation(0.16F * way));
            brush.part("band", size);
            brush.pose.popPose();
        }
    }

    /** 나방이 맞을 때마다 초승달 문이 열리고 사슬이 꽂힙니다. */
    private static void strike(Brush brush, MothChainEntity chain, Vec3 feet, Vec3 chest, int slot, double w, double end, float wide, float tall) {
        if (w < 0.0D || end > 0.5D) return;
        double far = 1.0D + Math.max(0.0D, tall - 2.0D) * 0.4D, angle = slot * 2.4D - 0.9D - Math.toRadians(chain.getYRot()), r = (3.0D + slot % 3 * 0.45D) * far;
        Vec3 gate = chest.add(Math.sin(angle) * r, (2.2D + slot % 2 * 0.45D) * far, Math.cos(angle) * r);
        // 벽이나 천장에 막히면 그 앞에서 열립니다
        Vec3 wall = chain.level.clip(new ClipContext(feet.add(chest), feet.add(gate), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, chain)).getLocation().subtract(feet);
        Vec3 dir = chest.subtract(gate).normalize(), from = wall.distanceToSqr(gate) > 0.01D ? wall.add(dir.scale(0.3D)) : gate, tip = chest.add(dir.scale(13.0D / 16.0D * Math.max(1.0D, wide / 0.7D)));
        double open = ease(w / 0.16D) * (1.0D - ease((end - 0.12D) / 0.3D)), s = clamp((w - 0.11D) / 0.14D), gone = clamp((end - 0.1D) / 0.3D), length = from.distanceTo(tip);
        if (open > 0.01D) brush.draw("gate", from, chest, (1.0D - ease(w / 0.4D)) * 5.0D, 1.05D * open * (1.0D + 0.25D * Math.exp(-w * 9.0D)));
        if (s <= 0.0D || gone >= 1.0D) return;
        double shake = w > LAND ? Math.exp(-(w - LAND) * 9.0D) * 2.4D / 16.0D : 0.0D;
        DoubleFunction<Vec3> at = u -> from.add(dir.scale(length * u)).add(0.0D, Math.sin(w * 70.0D + u * 12.0D) * shake * Math.sin(Math.PI * u), 0.0D);
        links(brush, at, length, gone, s * 0.96D, 0.0D);
        if (gone <= 0.0D) brush.draw("head", at.apply(s), at.apply(s + 0.02D), slot, 0.95D);
    }

    /** 길의 low~high 구간에 고리를 하나 걸러 돌려 가며 놓습니다. */
    private static void links(Brush brush, DoubleFunction<Vec3> path, double length, double low, double high, double wave) {
        int count = Math.max(1, (int) (length / PITCH));
        for (int i = 0; i <= count; i++) {
            double q = i / (double) count;
            if (q < low || q > high) continue;
            brush.draw("link", path.apply(q), path.apply(q + 0.01D), i % 2 * Math.PI / 2.0D + Math.PI / 4.0D + wave * Math.sin(i * 0.8D), 1.0D);
        }
    }

    /** 터진 사슬이 빛나방이 되어 흩어집니다. */
    private static void scatter(PoseStack pose, MultiBufferSource buffer, Vec3 chest, double end, double t, double time) {
        LightMoth.ready(time);
        for (int i = 0; i < MOTHS; i++) {
            double k = (end - 0.12D - i * 0.02D) / 0.9D;
            if (k <= 0.0D || k >= 1.0D) continue;
            Vec3 at = loose(i, k), next = loose(i, k + 0.02D).subtract(at);
            pose.pushPose();
            pose.translate(at.x, chest.y - 0.1D + at.y, at.z);
            LightMoth.draw(pose, buffer, next.x, next.y, next.z, 1.4F * clamp((1.0D - k) * 3.0D), t * 28.0D + i);
            pose.popPose();
        }
    }

    private static Vec3 loose(int i, double k) {
        double w = i * 2.4D + k * 2.0D, r = 46.0D / 16.0D * k;
        return new Vec3(Math.cos(w) * r, r * (0.6D + i % 3 * 0.3D), Math.sin(w) * r);
    }

    /** 조각 하나를 원하는 자리와 쪽으로 그리는 붓 */
    private record Brush(PoseStack pose, VertexConsumer out, int light) {

        void draw(String part, Vec3 at, Vec3 toward, double roll, double size) {
            double x = at.x - toward.x, y = toward.y - at.y, z = at.z - toward.z;
            this.pose.pushPose();
            this.pose.translate(at.x, at.y, at.z);
            // 모델의 앞은 -z입니다
            this.pose.mulPose(Vector3f.YP.rotation((float) Mth.atan2(x, z)));
            this.pose.mulPose(Vector3f.XP.rotation((float) Mth.atan2(y, Math.sqrt(x * x + z * z))));
            this.pose.mulPose(Vector3f.ZP.rotation((float) roll));
            part(part, size);
            this.pose.popPose();
        }

        void part(String part, double size) {
            GeoBone bone = KIT.bone(part);
            if (bone == null || size < 0.02D) return;
            float scale = (float) size * Piece.MODEL_SCALE;
            this.pose.pushPose();
            this.pose.scale(scale, scale, scale);
            Piece.walk(bone, this.pose, this.out, this.light, OverlayTexture.NO_OVERLAY, each -> true, null);
            this.pose.popPose();
        }
    }
}
