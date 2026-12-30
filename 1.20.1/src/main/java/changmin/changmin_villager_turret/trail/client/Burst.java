package changmin.changmin_villager_turret.trail.client;

import changmin.changmin_villager_turret.trail.Impact;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/** 맞은 순간의 터짐 하나. a는 맞은 뒤 지난 시간(초)입니다. */
final class Burst {

    private static final int[] HONEY = {0xC46A08, 0xFFB52E, 0xE58D12, 0xFFF6D0};
    private static final String[] SPLAT = {"..........", "...####...", "..######.#", ".########.", ".########.", "#########.", ".########.", "..######..", "...####.#.", ".#........"};
    private static final double[] DRIPS = {-0.17D, -0.06D, 0.08D, 0.2D};

    final Impact kind;
    final Vec3 at;
    final double born;
    private final int detail, seed;
    private final double size, floor;
    /** 꿀이 묻은 몹과, 몸통이 보는 쪽에서 잰 방향 */
    @Nullable
    private final LivingEntity host;
    private double side, lift;

    Burst(ClientLevel level, Impact kind, Vec3 at, double born, int detail, double size, int seed) {
        this.kind = kind;
        this.at = at;
        this.born = born;
        this.detail = detail;
        this.size = size;
        this.seed = seed;
        this.host = kind == Impact.HONEY && level.getEntity(detail) instanceof LivingEntity body ? body : null;
        if (this.host != null) {
            this.side = Math.atan2(at.z - this.host.getZ(), at.x - this.host.getX()) - Math.toRadians(this.host.yBodyRot);
            this.lift = Mth.clamp((at.y - this.host.getY()) / this.host.getBbHeight(), 0.54D, 0.72D);
        }
        HitResult ground = level.clip(new ClipContext(at.add(0.0D, 0.05D, 0.0D), at.add(0.0D, -4.0D, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, net.minecraft.client.Minecraft.getInstance().player));
        this.floor = ground.getType() == HitResult.Type.MISS ? at.y - 4.0D : ground.getLocation().y + 0.02D;
    }

    /** 같은 몹에 묻은 꿀인지 */
    boolean sharesHost(Burst other) {
        return this.host != null && this.host == other.host;
    }

    double life() {
        return switch (this.kind) {
            case ARROW -> 0.8D;
            case WAVE -> 1.2D;
            case SPLASH -> 1.1D;
            case SNOW -> 0.9D;
            case HONEY -> 1.8D;
        };
    }

    boolean isOver(double now) {
        return now - this.born > this.life() * 20.0D || this.kind == Impact.HONEY && (this.host == null || this.host.isRemoved());
    }

    static double rnd(double i, double k) {
        double s = Math.sin(i * 127.1D + k * 311.7D + 3.3D) * 43758.5453D;
        return s - Math.floor(s);
    }

    private static double clamp(double v) {
        return Mth.clamp(v, 0.0D, 1.0D);
    }

    /** 터져 나가는 조각의 자리 */
    private Vec3 fling(Vec3 from, int i, double a, double speed, double pull, double rise) {
        double h = rnd(i, 11 + this.seed) * Math.PI * 2.0D, v = speed * (0.5D + rnd(i, 12 + this.seed) * 0.7D);
        return new Vec3(from.x + Math.cos(h) * v * a, Math.max(this.floor + 0.04D, from.y + (rnd(i, 13 + this.seed) * rise + 0.2D) * speed * a - pull * a * a / 2.0D), from.z + Math.sin(h) * v * a);
    }

    private static Vec3 spoke(Brush brush, Vec3 o, double angle, double radius) {
        return o.add(brush.right.scale(Math.cos(angle) * radius)).add(brush.up.scale(Math.sin(angle) * radius));
    }

    // ───────────────────── 불투명한 조각 ─────────────────────

    void solid(Brush brush, double a, double lum, float partialTick) {
        double s = this.size;
        switch (this.kind) {
            case ARROW -> {
                int[] c = ShotLook.arrow(this.detail);
                for (int i = 0; i < 12; i++) brush.chip(this.fling(this.at, i, a, 1.9D * s, 5.0D, 1.0D), 0.085D * s * (1.0D - a / 0.8D), i + a * 9.0D, i * 1.7D + a * 7.0D, i % 2 == 0 ? c[2] : c[1], 1.0D);
            }
            case SNOW -> {
                for (int i = 0; i < 20; i++) brush.chip(this.fling(this.at, i, a, 2.1D * s, 5.0D, 1.0D), 0.13D * s * Math.min(1.0D - a * 0.6D, (0.9D - a) * 6.0D), i + a * 5.0D, i * 1.3D, i % 3 == 0 ? 0xD3F0FF : 0xFFFFFF, lum);
            }
            case HONEY -> this.honey(brush, a, lum, partialTick);
            default -> {}
        }
    }

    /** 몸에 묻은 꿀. 점 그림을 두 겹의 도톰한 덩이로 쌓고 아래로 흘려보냅니다. */
    private void honey(Brush brush, double a, double lum, float partialTick) {
        double grow = (1.0D - Math.exp(-a * 22.0D)) * clamp((1.8D - a) * 4.0D), wide = this.host.getBbWidth() / 0.6D;
        if (grow <= 0.02D) return;
        double face = Math.toRadians(Mth.rotLerp(partialTick, this.host.yBodyRotO, this.host.yBodyRot)) + this.side;
        // 몸통은 앞뒤로 얇고 양옆으로 넓습니다. 몸통이 보는 쪽은 +90도
        double depth = (0.1D + 0.15D * Math.abs(Math.cos(this.side))) * wide;
        Vec3 out = new Vec3(Math.cos(face), 0.0D, Math.sin(face)), across = new Vec3(-out.z, 0.0D, out.x), body = this.host.getPosition(partialTick);
        Vec3 o = body.add(0.0D, this.host.getBbHeight() * this.lift, 0.0D).add(out.scale(depth));
        double s = this.size * grow;
        this.splat(brush, o, across, out, 0.058D * s, 0.035D, HONEY[0], lum);
        this.splat(brush, o.add(out.scale(0.025D)).add(0.0D, 0.02D, 0.0D), across, out, 0.045D * s, 0.045D, HONEY[1], lum);
        for (int i = 0; i < 4; i++) {
            double h = Math.min(0.5D, a * (0.32D + rnd(i, this.seed) * 0.32D)) * s;
            Vec3 p = o.add(across.scale(DRIPS[i] * s)).add(out.scale(0.045D)).add(0.0D, -0.08D * s - h / 2.0D, 0.0D);
            brush.box(p, across.scale(0.028D * s), new Vec3(0.0D, h / 2.0D, 0.0D), out.scale(0.03D), HONEY[1 + i % 2], lum, 1.0D);
            brush.box(p.add(0.0D, -h / 2.0D, 0.0D), across.scale(0.04D * s), new Vec3(0.0D, 0.04D * s, 0.0D), out.scale(0.042D), HONEY[1 + i % 2], lum, 1.0D);
        }
        brush.box(o.add(across.scale(-0.09D * s)).add(out.scale(0.068D)).add(0.0D, 0.1D * s, 0.0D), across.scale(0.035D * s), new Vec3(0.0D, 0.018D * s, 0.0D), out.scale(0.012D), HONEY[3], lum, 1.0D);
    }

    private void splat(Brush brush, Vec3 o, Vec3 across, Vec3 out, double dot, double thick, int color, double lum) {
        for (int r = 0; r < SPLAT.length; r++) {
            String row = SPLAT[r];
            for (int c = 0; c < row.length(); c++) {
                if (row.charAt(c) != '#') continue;
                int end = c;
                while (end < row.length() && row.charAt(end) == '#') end++;
                // 가운데일수록 도톰합니다
                double bulge = thick * (1.15D - Math.abs(r - 4.5D) * 0.11D);
                brush.box(o.add(across.scale(((c + end) / 2.0D - 5.0D) * dot)).add(0.0D, (4.5D - r) * dot, 0.0D), across.scale((end - c) * dot / 2.0D), new Vec3(0.0D, dot / 2.0D, 0.0D), out.scale(bulge), color, lum, 1.0D);
                c = end;
            }
        }
    }

    // ───────────────────── 비치는 것 ─────────────────────

    void clear(Brush brush, double a, double lum) {
        double s = this.size;
        switch (this.kind) {
            case ARROW -> {
                int[] c = ShotLook.arrow(this.detail);
                if (a < 0.16D) brush.sprite(Brush.STAR, this.at, (0.7D + a * 5.0D) * s, c[0], 1.0D, 1.0D, 0.0D, 0.35D);
                else if (a < 0.32D) brush.sprite(Brush.STAR, this.at, (1.5D - (a - 0.16D) * 6.0D) * s, c[1], 1.0D, 0.8D, 0.5D, 0.35D);
                if (a < 0.45D) {
                    for (int i = 0; i < 8; i++) {
                        double h = i * Math.PI / 4.0D, r = (0.3D + a * 2.6D) * s, w = 0.4D * (1.0D - a / 0.45D) * s;
                        int color = c[i % 2];
                        brush.ribbon(Brush.WHITE, List.of(new Brush.Knot(spoke(brush, this.at, h, r).subtract(brush.look.scale(0.3D)), 0.06D * s, 1.0D, color), new Brush.Knot(spoke(brush, this.at, h, r + w).subtract(brush.look.scale(0.3D)), 0.06D * s, 1.0D, color)));
                    }
                }
            }
            case SNOW -> {
                if (a < 0.55D) for (int i = 0; i < 9; i++) brush.sprite(Brush.PUFF, spoke(brush, this.at, i * 0.698D, (1.0D - Math.exp(-a * 9.0D)) * 0.55D * s), 0.75D * (1.0D - a / 0.55D) * s, i % 2 == 0 ? 0xD3F0FF : 0xFFFFFF, lum, 1.0D, i * Math.PI / 2.0D, 0.25D);
            }
            case WAVE -> this.column(brush, a, lum);
            case SPLASH -> {
                if (a < 0.5D) for (int i = 0; i < 8; i++) brush.sprite(Brush.DROP, this.fling(this.at, i, a, 1.2D, 6.0D, 1.6D), 0.15D, i % 2 == 0 ? 0x2F9BEA : 0x8FE3FF, lum, 1.0D, 0.0D, 0.05D);
                brush.ring(new Vec3(this.at.x, this.floor + 0.02D, this.at.z), 0.2D + a * 0.5D, 0.07D, 0x8FE3FF, lum, 0.8D * (1.0D - a / 1.1D));
            }
            case HONEY -> {
                if (a < 0.7D) for (int i = 0; i < 12; i++) brush.sprite(Brush.DROP, this.fling(this.at, i, a, 1.7D, 5.5D, 1.0D), 0.2D * (1.0D - a * 0.6D) * s, HONEY[1 + i % 2], lum, 1.0D, 0.0D, 0.1D);
            }
        }
    }

    /** 돌며 솟았다가 내려앉는 물기둥 */
    private void column(Brush brush, double a, double lum) {
        double s = this.size, base = this.at.y;
        if (a < 0.95D) {
            double h = (a < 0.2D ? a * 11.0D : 2.2D * clamp((0.95D - a) / 0.55D)) * Math.sqrt(s);
            for (int i = 0; i < 12; i++) {
                double g = i / 12.0D * Math.PI * 2.0D + a * 4.0D, r = (0.5D + 0.06D * Math.sin(i * 3.0D)) * s, tall = h * (0.75D + rnd(i, this.seed) * 0.3D) / 2.0D, half = 0.11D * s;
                Vec3 out = new Vec3(Math.cos(g), 0.0D, Math.sin(g)), across = new Vec3(-out.z, 0.0D, out.x), p = new Vec3(this.at.x + out.x * r, base + tall, this.at.z + out.z * r);
                int color = i % 3 == 0 ? 0x2F9BEA : i % 3 == 1 ? 0x8FE3FF : 0x1B5FC4;
                brush.box(p, across.scale(half), new Vec3(0.0D, tall, 0.0D), out.scale(half), color, lum, 0.72D);
                brush.box(p.add(0.0D, tall + 0.03D, 0.0D), across.scale(half * 1.1D), new Vec3(0.0D, 0.04D, 0.0D), out.scale(half * 1.1D), 0xF2FDFF, lum, 0.95D);
            }
            for (int i = 0; i < 12; i++) brush.sprite(Brush.PUFF, new Vec3(this.at.x + (rnd(i, 5) - 0.5D) * 1.2D * s, base + h + rnd(i, 6) * 0.25D, this.at.z + (rnd(i, 7) - 0.5D) * 1.2D * s), 0.3D * clamp(h) * s, 0xF2FDFF, lum, 0.95D, i * Math.PI / 2.0D, 0.0D);
            for (int i = 0; i < 18; i++) brush.sprite(Brush.DROP, this.fling(new Vec3(this.at.x, base + 1.6D, this.at.z), i, a, 2.3D * s, 7.0D, 1.0D), 0.2D, i % 2 == 0 ? 0xF2FDFF : 0x8FE3FF, lum, 1.0D, 0.0D, 0.0D);
        }
        brush.ring(new Vec3(this.at.x, this.floor + 0.02D, this.at.z), (0.4D + a * 1.4D) * s, 0.18D, 0xF2FDFF, lum, 0.8D * (1.0D - a / 1.2D));
    }
}
