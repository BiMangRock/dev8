package changmin.changmin_villager_turret.bloodmoon.client;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static changmin.changmin_villager_turret.bloodmoon.client.BloodBrush.clamp;
import static changmin.changmin_villager_turret.bloodmoon.client.BloodBrush.noise;

/** 마검이 지나간 자리. 화면마다 칼날의 자리를 적어 두고, 그 사이를 두툼한 초승달 모양의 불로 채웁니다. */
final class BloodTrail {

    /** 칼자국이 남아 있는 틱 */
    private static final double LIFE = 3.4D;
    /** 이보다 느리게(블록/틱) 움직이면 남기지 않고, 이보다 빠르면 가장 짙게 남깁니다. */
    private static final double SLOW = 0.32D;
    private static final double FAST = 0.75D;
    /** 칼날을 따라 놓는 덩어리의 수와 그 길이(1/16블록) */
    private static final int ROWS = 5;
    private static final double LENGTH = 19.0D;

    private record Edge(double time, Vec3 grip, Vec3 tip, double strength) {}

    private final List<Edge> edges = new ArrayList<>();

    void add(double now, Vec3 grip, Vec3 tip) {
        this.edges.removeIf(edge -> now - edge.time > LIFE + 2.0D || edge.time > now);
        Edge last = this.edges.isEmpty() ? null : this.edges.get(this.edges.size() - 1);
        if (last != null && now - last.time < 0.05D) return;
        this.edges.add(new Edge(now, grip, tip, last == null ? 0.0D : clamp((tip.distanceTo(last.tip) / (now - last.time) - SLOW) / (FAST - SLOW))));
    }

    void draw(BloodBrush brush, double now) {
        for (int i = 0; i + 1 < this.edges.size(); i++) {
            Edge a = this.edges.get(Math.max(0, i - 1)), b = this.edges.get(i), c = this.edges.get(i + 1), d = this.edges.get(Math.min(this.edges.size() - 1, i + 2));
            if (b.strength + c.strength < 0.05D) continue;
            int steps = Math.max(1, (int) Math.ceil(b.tip.distanceTo(c.tip) * 16.0D / 4.0D));
            Vec3 before = b.tip;
            for (int n = 1; n <= steps; n++) {
                double k = n / (double) steps, age = (now - b.time - (c.time - b.time) * k) / LIFE;
                Vec3 tip = curve(a.tip, b.tip, c.tip, d.tip, k), step = tip.subtract(before);
                before = tip;
                if (age < 0.0D || age >= 1.0D || step.lengthSqr() < 1.0E-6D) continue;
                double thick = Math.pow(1.0D - age, 0.8D) * (b.strength + (c.strength - b.strength) * k);
                if (thick > 0.08D) row(brush, tip, curve(a.grip, b.grip, c.grip, d.grip, k), step, thick, age, i + n);
            }
        }
    }

    private static void row(BloodBrush brush, Vec3 tip, Vec3 grip, Vec3 step, double thick, double age, int seed) {
        Vec3 y = tip.subtract(grip).normalize(), x = step.subtract(y.scale(step.dot(y)));
        if (x.lengthSqr() < 1.0E-8D) return;
        x = x.normalize();
        double[] turn = BloodBrush.axes(x, y, x.cross(y));
        double length = LENGTH * thick / ROWS;
        for (int j = 0; j < ROWS; j++) {
            Vec3 at = tip.add(y.scale((1.5D - (j + 0.5D) * length) / 16.0D));
            double deep = (2.6D - 1.8D * j / ROWS) * (0.5D + 0.5D * thick);
            brush.glow(at.x, at.y, at.z, step.length() * 20.8D + 0.3D, length + 0.15D, deep, BloodBrush.fire(j / (double) ROWS * 0.75D + age * 0.55D + 0.1D * noise(seed >> 1, j)), turn);
        }
    }

    /** b와 c 사이를 a와 d까지 보고 둥글게 잇습니다. */
    private static Vec3 curve(Vec3 a, Vec3 b, Vec3 c, Vec3 d, double k) {
        double k2 = k * k, k3 = k2 * k;
        return a.scale((-k3 + 2.0D * k2 - k) / 2.0D).add(b.scale((3.0D * k3 - 5.0D * k2 + 2.0D) / 2.0D))
                .add(c.scale((-3.0D * k3 + 4.0D * k2 + k) / 2.0D)).add(d.scale((k3 - k2) / 2.0D));
    }
}
