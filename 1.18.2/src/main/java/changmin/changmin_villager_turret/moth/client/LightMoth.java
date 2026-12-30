package changmin.changmin_villager_turret.moth.client;

import changmin.changmin_villager_turret.queen.client.Piece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import software.bernie.geckolib3.geo.render.built.GeoBone;

/** 빛나방 한 마리를 그립니다. 날개는 마리마다 다른 때에 퍼덕이도록 직접 움직입니다. */
final class LightMoth {

    /** 도안의 나방은 발밑에서 4칸 위에 떠 있습니다. */
    private static final double CENTER = 4.0D / 16.0D;

    private static final Piece PIECE = new Piece("moth_light", "fly", true);
    private static double clock;

    private LightMoth() {}

    /** 여러 마리를 그리기 전에 한 번 */
    static void ready(double ticks) {
        clock = Math.max(clock, ticks);
        PIECE.pose(clock);
    }

    /** pose는 나방의 한가운데. (dx, dy, dz) 쪽으로 납니다. */
    static void draw(PoseStack pose, MultiBufferSource buffer, double dx, double dy, double dz, float size, double flap) {
        if (size < 0.02F) return;
        float open = (float) (0.5D + 0.7D * Math.sin(flap));
        GeoBone right = PIECE.bone("moth_r"), left = PIECE.bone("moth_l");
        if (right != null) right.setRotationZ(open);
        if (left != null) left.setRotationZ(-open);
        pose.pushPose();
        // 모델의 앞은 -z입니다
        pose.mulPose(Vector3f.YP.rotation((float) Mth.atan2(-dx, -dz)));
        pose.mulPose(Vector3f.XP.rotation((float) Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
        pose.scale(size, size, size);
        pose.translate(0.0D, -CENTER, 0.0D);
        PIECE.draw(pose, buffer, LightTexture.FULL_BRIGHT, bone -> true, null);
        PIECE.drawGlow(pose, buffer, bone -> true);
        pose.popPose();
    }
}
