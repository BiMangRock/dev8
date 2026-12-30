package changmin.changmin_villager_turret.signs.client;

import changmin.changmin_villager_turret.client.RangePreview.Shown;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 바닥을 따라 그리는 사거리: 이어진 테두리, 옅은 바닥 색, 닿는 적의 발밑 표시 */
final class RangeArt {

    /** 땅이 바뀌었을 수 있으니 이만큼마다 다시 잽니다(틱). */
    private static final long REBUILD_TICKS = 20L;
    private static final int UP = 2;
    private static final int DOWN = 4;
    /** 가장자리 칸을 이만큼으로 잘라 둥글게 만듭니다. */
    private static final int SLICES = 6;
    private static final double LIFT = 0.02D;
    private static final int DASHES = 24;

    private static final Map<Integer, Patch> PATCHES = new HashMap<>();
    private static final Map<Long, Double> HEIGHTS = new HashMap<>();

    /** 한 사거리의 모양. 바닥 네모는 x0, z0, x1, z1, y가 이어집니다. */
    private record Patch(Vec3 center, double radius, long builtAt, float[] floor, double[] rim) {}

    private RangeArt() {}

    static void clear() {
        PATCHES.clear();
    }

    static void draw(WorldPaint paint, List<Shown> shown, ClientLevel level, float partialTick) {
        if (shown.isEmpty()) {
            PATCHES.clear();
            return;
        }
        long now = level.getGameTime();
        PATCHES.keySet().removeIf(id -> shown.stream().noneMatch(one -> one.id() == id));
        for (Shown one : shown) {
            Patch patch = PATCHES.get(one.id());
            if (patch == null || patch.center.distanceToSqr(one.center()) > 1.0E-4D || patch.radius != one.radius() || now - patch.builtAt > REBUILD_TICKS) {
                patch = build(level, one, now);
                PATCHES.put(one.id(), patch);
            }
            draw(paint, patch, one, (now % 100000L + partialTick) * 0.006D);
            if (one.main()) foes(paint, one, level, partialTick);
        }
    }

    private static void draw(WorldPaint paint, Patch patch, Shown one, double turn) {
        float strength = one.main() ? 1.0F : 0.45F;
        int color = one.color();
        double cx = patch.center.x, cz = patch.center.z, r = patch.radius;
        for (int i = 0; i < patch.floor.length; i += 5) {
            paint.floor(patch.floor[i], patch.floor[i + 1], patch.floor[i + 2], patch.floor[i + 3], patch.floor[i + 4], color, 0.2F * strength);
        }
        int parts = patch.rim.length;
        for (int i = 0; i < parts; i++) {
            double y = patch.rim[i];
            if (Double.isNaN(y)) continue;
            double from = Mth.TWO_PI * i / parts, to = Mth.TWO_PI * (i + 1) / parts;
            paint.arc(cx, cz, y + LIFT, r - 0.14D, r, from, to, color, strength);
            paint.wall(cx + Math.cos(from) * r, cz + Math.sin(from) * r, cx + Math.cos(to) * r, cz + Math.sin(to) * r, y, 0.55D, color, 0.5F * strength, false);
            if (one.main() && Mth.positiveModulo((i + 0.5D) / parts - turn / Mth.TWO_PI, 1.0D) * DASHES % 1.0D < 0.55D) {
                paint.arc(cx, cz, y + LIFT, r - 0.32D, r - 0.22D, from, to, 0xFFFFFF, 0.75F);
            }
        }
    }

    private static void foes(WorldPaint paint, Shown one, ClientLevel level, float partialTick) {
        Vec3 center = one.center();
        double turn = (level.getGameTime() % 1000L + partialTick) * 0.05D;
        for (LivingEntity foe : Foes.around(level, center, one.radius(), 6.0D, true)) {
            Vec3 at = foe.getPosition(partialTick);
            paint.mark(at.x, at.z, at.y + 0.05D, foe.getBbWidth() * 0.6D + 0.3D, turn, 0xFF5544, 0.95F);
        }
    }

    // ── 모양 재기 ──

    private static Patch build(ClientLevel level, Shown one, long now) {
        HEIGHTS.clear();
        Vec3 c = one.center();
        double r = one.radius();
        List<Float> floor = new ArrayList<>();
        // 가장 가까운 몇 개만 바닥까지 칠합니다
        if (one.filled()) {
            for (int x = Mth.floor(c.x - r); x <= Mth.floor(c.x + r); x++) {
                for (int z = Mth.floor(c.z - r); z <= Mth.floor(c.z + r); z++) cell(level, c, r, x, z, floor);
            }
        }
        int parts = Mth.clamp((int) (r * 14.0D), 48, 240);
        double[] rim = new double[parts];
        for (int i = 0; i < parts; i++) {
            double angle = Mth.TWO_PI * (i + 0.5D) / parts;
            rim[i] = height(level, c, Mth.floor(c.x + Math.cos(angle) * (r - 0.05D)), Mth.floor(c.z + Math.sin(angle) * (r - 0.05D)));
        }
        float[] flat = new float[floor.size()];
        for (int i = 0; i < flat.length; i++) flat[i] = floor.get(i);
        return new Patch(c, r, now, flat, rim);
    }

    private static void cell(ClientLevel level, Vec3 c, double r, int x, int z, List<Float> out) {
        double nearX = Mth.clamp(c.x, x, x + 1.0D) - c.x, nearZ = Mth.clamp(c.z, z, z + 1.0D) - c.z;
        if (nearX * nearX + nearZ * nearZ >= r * r) return;
        double y = height(level, c, x, z);
        if (Double.isNaN(y)) return;
        double farX = Math.max(Math.abs(x - c.x), Math.abs(x + 1.0D - c.x)), farZ = Math.max(Math.abs(z - c.z), Math.abs(z + 1.0D - c.z));
        if (farX * farX + farZ * farZ <= r * r) {
            add(out, x, z, x + 1.0D, z + 1.0D, y);
            return;
        }
        for (int i = 0; i < SLICES; i++) {
            double z0 = z + i / (double) SLICES, z1 = z + (i + 1) / (double) SLICES, dz = (z0 + z1) / 2.0D - c.z;
            double half = r * r - dz * dz;
            if (half <= 0.0D) continue;
            half = Math.sqrt(half);
            double x0 = Math.max(x, c.x - half), x1 = Math.min(x + 1.0D, c.x + half);
            if (x1 > x0) add(out, x0, z0, x1, z1, y);
        }
    }

    private static void add(List<Float> out, double x0, double z0, double x1, double z1, double y) {
        out.add((float) x0);
        out.add((float) z0);
        out.add((float) x1);
        out.add((float) z1);
        out.add((float) (y + LIFT * 0.5D));
    }

    /** 이 칸에서 발을 디딜 땅의 높이. 없으면 NaN */
    private static double height(ClientLevel level, Vec3 c, int x, int z) {
        return HEIGHTS.computeIfAbsent(BlockPos.asLong(x, 0, z), key -> {
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int top = Mth.floor(c.y + 0.01D) + UP;
            boolean open = false;
            for (int y = top; y >= top - UP - DOWN; y--) {
                VoxelShape shape = level.getBlockState(pos.set(x, y, z)).getCollisionShape(level, pos);
                if (shape.isEmpty()) open = true;
                else if (open) return y + shape.max(Direction.Axis.Y);
            }
            return Double.NaN;
        });
    }
}
