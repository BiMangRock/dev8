package changmin.changmin_villager_turret.tide.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector4f;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.geo.render.built.GeoBone;

import java.util.ArrayList;
import java.util.List;

/** 닻 끝이 지나간 자리에 남는 물줄기와 왼손의 자리. 화면에 그린 자세를 그대로 적어 두었다가 씁니다. */
final class TideStream {

    /** 물줄기가 남아 있는 틱 */
    static final double LIFE = 6.0D;
    /** 닻 끝이 이보다 빨라야(블록/틱) 물이 흩날립니다. */
    private static final double SLOW = 0.45D;
    private static final double FAST = 0.75D;

    /** 닻고리와 닻 끝(월드), 굵기 */
    record Drip(double time, Vec3 inner, Vec3 outer, double strength, int seed) {}

    final List<Drip> drips = new ArrayList<>();
    Vec3 hand = Vec3.ZERO;

    private Drip before;
    private Matrix4f away = new Matrix4f();
    private Vec3 at = Vec3.ZERO;
    private double now;
    private boolean on;
    private int seed;

    void begin(PoseStack pose, Vec3 at, double now, boolean on) {
        this.away = pose.last().pose().copy();
        this.away.invert();
        this.at = at;
        this.now = now;
        this.on = on;
        this.drips.removeIf(drip -> now - drip.time > LIFE || drip.time > now);
    }

    void seen(GeoBone bone, PoseStack pose) {
        if (bone.name.equals("left_hand")) this.hand = point(bone, pose, 6.0F);
        if (!bone.name.equals("anchor")) return;
        Drip last = this.before;
        if (last != null && this.now - last.time < 0.05D) return;
        Vec3 inner = point(bone, pose, 26.0F), outer = point(bone, pose, 50.0F);
        double gap = last == null ? 0.0D : this.now - last.time, far = last == null ? 0.0D : outer.distanceTo(last.outer);
        double strength = !this.on || gap > 4.0D || gap <= 0.0D ? 0.0D : Math.min(1.0D, Math.max(0.0D, (far / gap - SLOW) / (FAST - SLOW)));
        this.before = new Drip(this.now, inner, outer, strength, 0);
        if (strength < 0.05D) return;
        // 화면이 느려도 끊겨 보이지 않게 사이를 채웁니다
        int steps = (int) Math.min(12.0D, Math.ceil(far / 0.16D));
        for (int i = 1; i <= steps; i++) {
            double k = i / (double) steps;
            this.drips.add(new Drip(last.time + gap * k, last.inner.lerp(inner, k), last.outer.lerp(outer, k), strength, this.seed++));
        }
    }

    /** 뼈의 회전축에서 아래로 far(1/32블록)만큼 나간 자리 */
    private Vec3 point(GeoBone bone, PoseStack pose, float far) {
        Matrix4f place = this.away.copy();
        place.multiply(pose.last().pose());
        Vector4f spot = new Vector4f(bone.rotationPointX / 16.0F, (bone.rotationPointY - far) / 16.0F, bone.rotationPointZ / 16.0F, 1.0F);
        spot.transform(place);
        return this.at.add(spot.x(), spot.y(), spot.z());
    }
}
