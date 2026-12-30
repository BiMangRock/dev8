package changmin.changmin_villager_turret.traps.client;

import changmin.changmin_villager_turret.queen.client.Piece;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import software.bernie.geckolib3.geo.render.built.GeoBone;

import java.util.function.Predicate;

/** 도안 모델을 한 자세로 잡아 그리는 도우미 */
public final class Shown {

    /** GeckoLib이 처음 자세에서 동작으로 넘어가는 틱. 새 모델은 이만큼 미리 돌려 두어야 동작이 늦지 않습니다. */
    private static final double LEAD = 3.0D;

    private Shown() {}

    /** 한 번만 하는 동작을 처음부터 보여 줄 모델 */
    static Piece once(String name) {
        Piece piece = new Piece(name, "use", false);
        piece.pose(0.0D);
        piece.pose(LEAD);
        return piece;
    }

    /** {@link #once}의 모델을 동작이 시작된 지 since틱 지난 자세로 그립니다. */
    static void once(Piece piece, double since, PoseStack pose, MultiBufferSource buffer, int light) {
        still(piece, LEAD + Math.max(0.0D, since), pose, buffer, light);
    }

    static void still(Piece piece, double ticks, PoseStack pose, MultiBufferSource buffer, int light) {
        still(piece, ticks, bone -> true, pose, buffer, light);
    }

    static void still(Piece piece, double ticks, Predicate<GeoBone> shown, PoseStack pose, MultiBufferSource buffer, int light) {
        piece.pose(ticks);
        piece.draw(pose, buffer, light, shown, null);
        piece.drawGlow(pose, buffer, shown);
    }

    /** 땅 밑에 숨은 가시는 땅에 놓이지 않은 함정에서는 그리지 않습니다. */
    public static boolean aboveGround(GeoBone bone) {
        return !bone.name.equals("spikes");
    }

    /** 엔티티가 보는 쪽으로 돌립니다. */
    static void face(PoseStack pose, float yaw) {
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - yaw));
    }

    /** 경사의 도안은 옆을 보고 있어서 앞으로 돌립니다. */
    static void ramp(PoseStack pose) {
        pose.mulPose(Vector3f.YP.rotationDegrees(90.0F));
    }
}
