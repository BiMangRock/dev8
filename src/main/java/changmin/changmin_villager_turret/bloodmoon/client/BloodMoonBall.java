package changmin.changmin_villager_turret.bloodmoon.client;

import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static changmin.changmin_villager_turret.bloodmoon.client.BloodBrush.clamp;
import static changmin.changmin_villager_turret.bloodmoon.client.BloodBrush.noise;

/** 칸칸이 쌓은 달. 찬 만큼 붉게 켜집니다. */
final class BloodMoonBall {

    private static final int CELLS = 6;
    private static final double RADIUS = CELLS + 0.35D;
    /** 껍질의 칸마다: 자리(반지름 = 1)와 얼룩 */
    private static final List<double[]> SHELL = shell();

    private BloodMoonBall() {}

    private static List<double[]> shell() {
        List<double[]> cells = new ArrayList<>();
        for (int x = -CELLS; x <= CELLS; x++) for (int y = -CELLS; y <= CELLS; y++) for (int z = -CELLS; z <= CELLS; z++) {
            double far = Math.sqrt(x * x + y * y + z * z);
            if (far <= RADIUS && far > RADIUS - 1.35D) cells.add(new double[]{x / RADIUS, y / RADIUS, z / RADIUS, 0.42D + 0.58D * noise(x * 3 + y, z)});
        }
        return cells;
    }

    /**
     * @param radius 1/16블록
     * @param fill   찬 정도(0~1). 보는 쪽에서 보아 옆에서부터 찹니다
     * @param heat   터지기 직전의 밝기(0~1)
     * @param eye    보는 눈의 자리
     */
    static void draw(BloodBrush brush, Vec3 at, double radius, double fill, double heat, Vec3 eye) {
        double edge = 1.0D - 2.0D * fill;
        ball(brush, at, radius, eye, cell -> {
            boolean on = fill > 0.99D || fill > 0.02D && cell[0] > edge * Math.sqrt(Math.max(0.0D, 1.0D - cell[1] * cell[1]));
            if (!on) return cell[3] > 0.8D ? 0x4A2C4C : 0x2E1C38;
            return BloodBrush.mix(cell[3] > 0.8D ? 0xFF8A4A : cell[3] > 0.55D ? 0xE8402C : 0xC4222C, 0xFFF0B8, clamp(heat));
        });
    }

    /** 붉은 달을 가리는 검은 달 */
    static void shadow(BloodBrush brush, Vec3 at, double radius, Vec3 eye) {
        ball(brush, at, radius, eye, cell -> cell[3] > 0.8D ? 0x2C1426 : 0x1C0C1A);
    }

    private static void ball(BloodBrush brush, Vec3 at, double radius, Vec3 eye, java.util.function.ToIntFunction<double[]> colour) {
        if (radius < 0.1D) return;
        double x = eye.x - at.x, z = eye.z - at.z, far = Math.max(1.0E-4D, Math.hypot(x, z)), size = radius * 1.04D / RADIUS;
        Vec3 front = new Vec3(x / far, 0.0D, z / far), right = new Vec3(front.z, 0.0D, -front.x);
        double[] turn = BloodBrush.axes(right, new Vec3(0.0D, 1.0D, 0.0D), front);
        for (double[] cell : SHELL) {
            double a = cell[0] * radius / 16.0D, b = cell[2] * radius / 16.0D;
            brush.glow(at.x + right.x * a + front.x * b, at.y + cell[1] * radius / 16.0D, at.z + right.z * a + front.z * b, size, size, size, colour.applyAsInt(cell), turn);
        }
    }
}
