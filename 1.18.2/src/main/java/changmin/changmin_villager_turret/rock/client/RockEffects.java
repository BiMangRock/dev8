package changmin.changmin_villager_turret.rock.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.rock.RockShow;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** 흩어지는 돌 조각과 먼지는 세상의 빛을 받고, 호박빛은 스스로 빛납니다. */
final class RockEffects {

    private static final RenderType SOLID = RenderType.entityCutoutNoCull(new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/swallow/dot.png"));
    private static final float[][] DUST = {{0.77F, 0.68F, 0.57F}, {0.69F, 0.6F, 0.5F}, {0.82F, 0.75F, 0.64F}};
    private static final float[][] AMBER = {{1.0F, 0.72F, 0.25F}, {1.0F, 0.86F, 0.45F}, {1.0F, 0.95F, 0.72F}};

    private RockEffects() {}

    /**
     * @param origin pose가 놓인 자리
     * @param now    주인이 나타난 뒤 흐른 틱
     */
    static void draw(RockShow show, PoseStack pose, MultiBufferSource buffer, Vec3 origin, double now, int light) {
        if (show.bits.isEmpty()) return;
        VertexConsumer out = buffer.getBuffer(SOLID);
        for (RockShow.Bit bit : show.bits) {
            double t = (now - bit.from()) / 20.0D, left = bit.life() - t;
            if (t < 0.0D || left <= 0.0D) continue;
            Vec3 at = bit.at(t);
            float size = (float) (bit.size() * Math.min(1.0D, left * 4.0D));
            pose.pushPose();
            pose.translate(at.x - origin.x, at.y - origin.y, at.z - origin.z);
            if (bit.kind() == RockShow.Kind.STREAK) streak(bit, pose, out, size);
            else {
                float spin = (float) (Math.min(t, bit.kind() == RockShow.Kind.DUST ? t : bit.landing()) * ((bit.look() & 7) - 3.5D)), start = bit.look() * 0.7F;
                pose.mulPose(Vector3f.XP.rotation(start + spin));
                pose.mulPose(Vector3f.ZP.rotation(start * 0.6F + spin * 0.7F));
                pose.scale(size, size, size);
                float[] tone = (bit.kind() == RockShow.Kind.AMBER ? AMBER : DUST)[bit.look() % 3];
                if (bit.kind() == RockShow.Kind.ROCK) RockShapes.ROCK[bit.look() % 3].draw(pose, out, true, 1.0F, 1.0F, 1.0F, light);
                else if (bit.kind() == RockShow.Kind.DUST) RockShapes.CUBE.draw(pose, out, true, tone[0], tone[1], tone[2], light);
                else RockShapes.CUBE.draw(pose, out, false, tone[0], tone[1], tone[2], LightTexture.FULL_BRIGHT);
            }
            pose.popPose();
        }
    }

    /** 날아가는 쪽으로 길쭉한 빛 */
    private static void streak(RockShow.Bit bit, PoseStack pose, VertexConsumer out, float size) {
        Vec3 way = bit.speed();
        pose.mulPose(Vector3f.YP.rotation((float) Math.atan2(way.x, way.z)));
        pose.mulPose(Vector3f.XP.rotation((float) -Math.atan2(way.y, way.horizontalDistance())));
        pose.scale(size, size, (float) bit.length() * size / (float) bit.size());
        float[] tone = AMBER[bit.look() % 3];
        RockShapes.CUBE.draw(pose, out, false, tone[0], tone[1], tone[2], LightTexture.FULL_BRIGHT);
    }
}
