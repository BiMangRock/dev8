package changmin.changmin_villager_turret.swallow.client;

import changmin.changmin_villager_turret.queen.client.BoneMesh;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector4f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.geo.render.built.GeoBone;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 칼을 든 영웅 하나가 지나간 자취: 몸의 잔상과 날이 그린 띠. 화면에 그린 자세를 그대로 적어 두었다가 씁니다. 때는 틱입니다. */
public final class SwallowTrail {

    /** 띠를 남기는 날 하나. 뼈의 회전축에서 inner부터 outer(1/32블록)까지 */
    public record Blade(String bone, float inner, float outer, float[] innerColor, float[] outerColor) {}


    private static final double GHOST_LIFE = 6.6D;
    private static final double GHOST_GAP = 1.1D;
    private static final int GHOSTS = 8;
    private static final double BLADE_LIFE = 3.2D;
    /** 날이 이보다 빨라야(블록/틱) 띠가 보입니다. */
    private static final double SLOW = 0.45D;
    private static final double FAST = 1.2D;
    /** 화면이 느려도 띠가 꺾여 보이지 않게, 적어 둔 자리 사이를 이만큼 잘라 둥글게 잇습니다. */
    private static final int SMOOTH = 5;

    private record Ghost(double time, Vec3 at, Map<GeoBone, Matrix4f> bones) {}
    /** 날의 안쪽 끝과 바깥쪽 끝(월드), 진하기 */
    private record Edge(double time, Vec3 inner, Vec3 outer, double strength) {}

    private final Deque<Ghost> ghosts = new ArrayDeque<>();
    private final RenderType ghostType;
    private final List<Blade> kinds;
    private final List<List<Edge>> blades;

    // 이번 화면에서 적는 중인 것
    private Matrix4f away = new Matrix4f();
    private Vec3 at = Vec3.ZERO;
    private double now;
    private boolean swinging;
    private Map<GeoBone, Matrix4f> body;

    public SwallowTrail(RenderType ghostType, List<Blade> kinds) {
        this.ghostType = ghostType;
        this.kinds = kinds;
        this.blades = kinds.stream().<List<Edge>>map(kind -> new ArrayList<>()).toList();
    }

    /**
     * @param rushing  빠르게 지나가는 중이면 잔상을 남깁니다
     * @param swinging 단검을 휘두르는 중이면 띠를 남깁니다
     */
    public void begin(PoseStack pose, Vec3 at, double now, boolean rushing, boolean swinging) {
        this.away = pose.last().pose().copy();
        this.away.invert();
        this.at = at;
        this.now = now;
        this.swinging = swinging;
        this.ghosts.removeIf(ghost -> now - ghost.time > GHOST_LIFE || ghost.time > now);
        for (List<Edge> blade : this.blades) blade.removeIf(edge -> now - edge.time > BLADE_LIFE || edge.time > now);
        boolean due = rushing && (this.ghosts.isEmpty() || now - this.ghosts.getLast().time >= GHOST_GAP);
        this.body = due ? new LinkedHashMap<>() : null;
    }

    public void seen(GeoBone bone, PoseStack pose) {
        int side = side(bone.name);
        boolean blade = this.swinging && side >= 0, solid = this.body != null && !bone.childCubes.isEmpty() && !this.body.containsKey(bone);
        if (!blade && !solid) return;
        Matrix4f place = this.away.copy();
        place.multiply(pose.last().pose());
        if (solid) this.body.put(bone, place);
        if (!blade) return;
        List<Edge> edges = this.blades.get(side);
        Edge last = edges.isEmpty() ? null : edges.get(edges.size() - 1);
        if (last != null && this.now - last.time < 0.05D) return;
        Vec3 inner = point(bone, place, this.kinds.get(side).inner), outer = point(bone, place, this.kinds.get(side).outer);
        double speed = last == null ? 0.0D : outer.distanceTo(last.outer) / (this.now - last.time);
        edges.add(new Edge(this.now, inner, outer, SwallowInk.clamp((speed - SLOW) / (FAST - SLOW))));
    }

    private int side(String bone) {
        for (int i = 0; i < this.kinds.size(); i++) if (this.kinds.get(i).bone.equals(bone)) return i;
        return -1;
    }

    /** 손잡이에서 날 쪽으로 far(1/16)만큼 나간 자리 */
    private Vec3 point(GeoBone bone, Matrix4f place, float far) {
        Vector4f spot = new Vector4f(bone.rotationPointX / 16.0F, (bone.rotationPointY - far) / 16.0F, bone.rotationPointZ / 16.0F, 1.0F);
        spot.transform(place);
        return this.at.add(spot.x(), spot.y(), spot.z());
    }

    public void end() {
        if (this.body == null || this.body.isEmpty()) return;
        this.ghosts.addLast(new Ghost(this.now, this.at, this.body));
        while (this.ghosts.size() > GHOSTS) this.ghosts.removeFirst();
        this.body = null;
    }

    /** pose는 지금 몸이 있는 자리 */
    public void drawGhosts(PoseStack pose, MultiBufferSource buffer) {
        for (Ghost ghost : this.ghosts) {
            double age = this.now - ghost.time;
            // 몸에 바싹 붙은 잔상은 몸을 가려서 그리지 않습니다
            if (age < 0.6D || ghost.at.distanceToSqr(this.at) < 0.3D) continue;
            float alpha = 0.6F * SwallowInk.clamp(1.0D - age / GHOST_LIFE);
            VertexConsumer out = buffer.getBuffer(this.ghostType);
            pose.pushPose();
            pose.translate(ghost.at.x - this.at.x, ghost.at.y - this.at.y, ghost.at.z - this.at.z);
            ghost.bones.forEach((bone, place) -> {
                pose.pushPose();
                pose.last().pose().multiply(place);
                BoneMesh.draw(bone, pose, out, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, alpha);
                pose.popPose();
            });
            pose.popPose();
        }
    }

    public void drawBlades(SwallowInk ink, Vec3 origin) {
        for (int side = 0; side < this.blades.size(); side++) {
            List<Edge> edges = this.blades.get(side);
            float[] inner = this.kinds.get(side).innerColor, outer = this.kinds.get(side).outerColor;
            double[][] before = null;
            double alphaBefore = 0.0D;
            for (int i = 0; i + 1 < edges.size(); i++) {
                Edge a = edges.get(Math.max(0, i - 1)), b = edges.get(i), c = edges.get(i + 1), d = edges.get(Math.min(edges.size() - 1, i + 2));
                for (int n = before == null ? 0 : 1; n <= SMOOTH; n++) {
                    double k = n / (double) SMOOTH, left = SwallowInk.clamp(1.0D - (this.now - b.time - (c.time - b.time) * k) / BLADE_LIFE);
                    Vec3 out = curve(a.outer, b.outer, c.outer, d.outer, k), in = curve(a.inner, b.inner, c.inner, d.inner, k).lerp(out, 1.0D - left);
                    double[][] edge = {local(in, origin), local(out, origin)};
                    double alpha = left * (b.strength + (c.strength - b.strength) * k);
                    if (before != null) ink.ribbon(before[0], before[1], edge[1], edge[0], inner, outer, alphaBefore, alpha);
                    before = edge;
                    alphaBefore = alpha;
                }
            }
        }
    }

    private static double[] local(Vec3 spot, Vec3 origin) {
        return new double[]{(spot.x - origin.x) * 16.0D, (spot.y - origin.y) * 16.0D, (spot.z - origin.z) * 16.0D};
    }

    /** b와 c 사이를 a와 d까지 보고 둥글게 잇습니다. */
    private static Vec3 curve(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double k) {
        double k2 = k * k, k3 = k2 * k;
        return a.scale((-k3 + 2.0D * k2 - k) / 2.0D).add(b.scale((3.0D * k3 - 5.0D * k2 + 2.0D) / 2.0D))
                .add(c.scale((-3.0D * k3 + 4.0D * k2 + k) / 2.0D)).add(d.scale((k3 - k2) / 2.0D));
    }
}
