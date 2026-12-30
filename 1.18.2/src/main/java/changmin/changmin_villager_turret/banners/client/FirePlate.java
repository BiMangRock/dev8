package changmin.changmin_villager_turret.banners.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 불 배너의 땅 "갈라진 돌판". 1/8블록 칸마다 높이와 재질을 정하고, 같은 칸끼리 묶어 한 덩어리로 굽습니다.
 * 좌표의 단위는 1/16블록이고 배너가 가운데(0, 0)입니다. 굽는 일은 화면 스레드 밖에서 합니다.
 */
final class FirePlate {

    /** 블록 한 칸마다의 땅. 배열은 [(z + reach) * width + (x + reach)] */
    record Land(double radius, int reach, int[] height, boolean[] cut, int[] light) {
        static final int NONE = Integer.MIN_VALUE;

        int index(int bx, int bz) {
            return (bz + this.reach) * (2 * this.reach + 1) + bx + this.reach;
        }
    }

    /** 불길 하나. 크기는 1/16블록에 곱하는 배율 */
    record Flame(float x, float y, float z, float size, boolean tall) {}

    record Baked(BufferBuilder buffer, List<Flame> flames, int quads) {}

    /** 배너에서 이만큼 떨어진 땅까지 그을립니다. */
    static final int MARGIN = 3;

    private static final int CELL = 2;
    private static final float MISSING = 1.0E6F;
    private static final int TILES = 4;

    private enum Stuff {
        ROCK("rock", "wall_rock"), ASH("ash", "wall_rock"), CHAR("char", "wall_char"), HOT("hot", "wall_hot"),
        SCORCH1("scorch1", "wall_char"), SCORCH2("scorch2", "wall_char"),
        LAVA_HOT("lava_hot", null), LAVA_MID("lava_mid", null), LAVA_COOL("lava_cool", null);

        final String texture;
        final String wall;

        Stuff(String texture, String wall) {
            this.texture = texture;
            this.wall = wall;
        }

        boolean lava() {
            return this.wall == null;
        }
    }

    private record Seed(double x, double z, int ring, int id, double h, double turn) {}

    private record Cell(Stuff stuff, int height, double glow) {}

    /** 아틀라스에 올려야 하는 그림 */
    static List<ResourceLocation> textures() {
        List<ResourceLocation> list = new ArrayList<>();
        for (Stuff stuff : Stuff.values()) {
            for (int i = 0; i < TILES * TILES; i++) list.add(texture(stuff.texture + "_" + i / TILES + "_" + i % TILES));
        }
        for (String wall : new String[]{"wall_rock", "wall_char", "wall_hot"}) list.add(texture(wall));
        return list;
    }

    private static ResourceLocation texture(String name) {
        return new ResourceLocation(changmin_villager_turret.MODID, "block/scorch/" + name);
    }

    // ───────────────────── 돌판 나누기 ─────────────────────

    /** 고리 모양으로 뿌린 돌판의 가운데 점. 개수가 늘어도 안쪽 돌판의 자리는 그대로입니다. */
    private static List<Seed> seeds(double radius) {
        double[] rings = {50, 92, 142, 200, 264, 330};
        List<Seed> seeds = new ArrayList<>();
        double from = 0.0D;
        for (int g = 0; from < radius + 80.0D; g++) {
            from = g < rings.length ? rings[g] : from + 66.0D;
            int n = g == 0 ? 6 : g == 1 ? 8 : 5 + 3 * g;
            for (int i = 0; i < n; i++) {
                double a = (i + 0.5D * (g % 2) + (Noise.hash(i, 41, g) - 0.5D) * 0.5D) / n * Math.PI * 2.0D + 0.3D;
                double q = from + (Noise.hash(i, 42, g) - 0.5D) * 26.0D;
                seeds.add(new Seed(Math.cos(a) * q, Math.sin(a) * q, g, seeds.size(), Noise.hash(i, 43, g), Noise.hash(i, 44, g) * 6.28D));
            }
        }
        return seeds;
    }

    private static double clamp(double x) {
        return Mth.clamp(x, 0.0D, 1.0D);
    }

    /** 이 칸이 돌판인지 용암인지, 땅에서 얼마나 솟거나 파였는지 */
    private static Cell crack(List<Seed> seeds, double wx, double wz, double radius) {
        double x = wx + (Noise.smooth(wx, wz, 20, 51) - 0.5D) * 15.0D + (Noise.smooth(wx, wz, 7, 52) - 0.5D) * 5.0D;
        double z = wz + (Noise.smooth(wx, wz, 20, 53) - 0.5D) * 15.0D + (Noise.smooth(wx, wz, 7, 54) - 0.5D) * 5.0D;
        double k = Math.hypot(wx, wz) / radius, dw = Math.hypot(x, z), moat = Math.min(31.0D, radius * 0.52D);
        if (dw < 12.5D) return new Cell(Stuff.ROCK, dw > 10.0D ? 2 : 4, 1.0D);
        if (dw < moat) return new Cell(Stuff.LAVA_HOT, -7, 0.0D);

        Seed a = null, b = null;
        double da = Double.MAX_VALUE, db = Double.MAX_VALUE;
        for (Seed s : seeds) {
            double q = (x - s.x) * (x - s.x) + (z - s.z) * (z - s.z);
            if (q < da) {
                b = a;
                db = da;
                a = s;
                da = q;
            } else if (q < db) {
                b = s;
                db = q;
            }
        }
        double e = Math.min((db - da) / (2.0D * Math.hypot(a.x - b.x, a.z - b.z)), dw - moat);
        double v = Noise.hash(Math.min(a.id, b.id), 45, Math.max(a.id, b.id));
        double live = clamp(1.12D - k * 1.05D);
        boolean same = a.ring == b.ring;
        // 틈의 너비와, 용암이 이어지는 끝
        double w = same ? Mth.lerp(Math.pow(live, 1.4D), 1.6D, 9.5D) * Mth.lerp(v, 0.7D, 1.25D)
                : v < 0.3D ? 0.0D : Mth.lerp(live, 0.8D, 4.6D) * Mth.lerp(v, 0.6D, 1.2D);
        double end = same ? 0.74D + v * 0.2D : 0.42D + v * 0.3D;
        if (e < w && k < 0.97D) {
            if (k < end) return new Cell(k < 0.34D ? Stuff.LAVA_HOT : k < end - 0.16D ? Stuff.LAVA_MID : Stuff.LAVA_COOL, -7, 0.0D);
            return new Cell(Stuff.HOT, -5, 0.3D);
        }
        double tilt = ((x - a.x) * Math.cos(a.turn) + (z - a.z) * Math.sin(a.turn)) * 0.075D, rim = e - w;
        double up = Mth.lerp(live, 1.0D, 6.0D) * (0.45D + a.h * 0.8D);
        int h = Math.max(1, (int) Math.floor(up + tilt * (0.3D + live) - (rim < 2.0D ? 2 : rim < 4.0D ? 1 : 0) + 0.5D));
        boolean hot = w > 0.0D && k < end;
        Stuff stuff = hot && rim < 1.8D ? Stuff.HOT : Noise.smooth(wx, wz, 13, 55) * 0.55D + k > 1.0D ? Stuff.CHAR
                : Noise.smooth(wx, wz, 17, 56) * 0.5D + k > 0.82D ? Stuff.ASH : Stuff.ROCK;
        return new Cell(stuff, h, hot ? clamp(1.0D - rim / 16.0D) * live : 0.0D);
    }

    /** 이 블록의 땅을 파내고 돌판을 넣을지 */
    static boolean isCut(int bx, int bz, double radius) {
        return Math.hypot(bx, bz) * 16.0D + 12.0D < radius * 16.0D * 0.97D;
    }

    // ───────────────────── 굽기 ─────────────────────

    private final Land land;
    private final double radius;
    private final int n;
    private final float[] height;
    private final float[] ground;
    private final float[] glow;
    private final boolean[] inside;
    private final Stuff[] stuff;
    private final BufferBuilder out = new BufferBuilder(1 << 20);
    private final Function<ResourceLocation, TextureAtlasSprite> atlas;
    private final Map<String, TextureAtlasSprite> sprites = new HashMap<>();
    private int quads;

    private FirePlate(Land land, Function<ResourceLocation, TextureAtlasSprite> atlas) {
        this.land = land;
        this.atlas = atlas;
        this.radius = land.radius * 16.0D;
        this.n = land.reach * 16 + 8;
        int size = this.n * this.n;
        this.height = new float[size];
        this.ground = new float[size];
        this.glow = new float[size];
        this.inside = new boolean[size];
        this.stuff = new Stuff[size];
    }

    static Baked bake(Land land, Function<ResourceLocation, TextureAtlasSprite> atlas) {
        FirePlate plate = new FirePlate(land, atlas);
        plate.fill();
        plate.out.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.BLOCK);
        plate.tops();
        plate.walls();
        plate.out.end();
        return new Baked(plate.out, plate.flames(), plate.quads);
    }

    static Function<ResourceLocation, TextureAtlasSprite> blockAtlas() {
        return Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
    }

    private static int blockOf(double at) {
        return Mth.floor((at + 8.0D) / 16.0D);
    }

    private void fill() {
        List<Seed> seeds = seeds(this.radius);
        for (int j = 0; j < this.n; j++) {
            for (int i = 0; i < this.n; i++) {
                int q = j * this.n + i;
                double x = -this.n + 1 + CELL * i, z = -this.n + 1 + CELL * j;
                int column = this.land.index(blockOf(x), blockOf(z));
                int y = this.land.height[column];
                if (y == Land.NONE) {
                    this.height[q] = this.ground[q] = MISSING;
                    continue;
                }
                this.height[q] = this.ground[q] = y;
                boolean cut = this.inside[q] = this.land.cut[column];
                double edge = this.radius + (Noise.smooth(x, z, 30, 81) - 0.5D) * 26.0D + (Noise.smooth(x, z, 9, 82) - 0.5D) * 14.0D;
                double o = Math.hypot(x, z) - edge;
                if (cut || o < -9.0D) {
                    Cell cell = crack(seeds, x, z, this.radius);
                    boolean flat = !cut && cell.height < 1;
                    this.stuff[q] = flat ? Stuff.HOT : cell.stuff;
                    this.height[q] = y + (flat ? 1 : cell.height);
                    this.glow[q] = (float) cell.glow;
                } else if (o < 0.0D) {
                    this.stuff[q] = o + Noise.smooth(x, z, 8, 83) * 9.0D > 2.0D ? Stuff.SCORCH2 : Stuff.CHAR;
                    this.height[q] = y + (o < -5.0D ? 2 : 1);
                } else if (o < 13.0D && Noise.smooth(x, z, 11, 84) > 0.22D + o * 0.045D) {
                    this.stuff[q] = o > 5.0D ? Stuff.SCORCH1 : Stuff.SCORCH2;
                    this.height[q] = y + 1;
                }
            }
        }
    }

    private int glowStep(int q) {
        return Math.round(this.glow[q] * 3.0F);
    }

    /** 윗면: 블록 한 칸 안에서 같은 높이, 같은 재질끼리 묶습니다. */
    private void tops() {
        boolean[] done = new boolean[this.n * this.n];
        for (int j = 0; j < this.n; j++) {
            for (int i = 0; i < this.n; i++) {
                int q = j * this.n + i;
                Stuff s = this.stuff[q];
                if (s == null || done[q]) continue;
                int maxI = (i >> 3 << 3) + 8, maxJ = (j >> 3 << 3) + 8, w = 1, h = 1;
                while (i + w < maxI && this.joins(q, q + w, done)) w++;
                grow:
                for (; j + h < maxJ; h++) {
                    for (int a = 0; a < w; a++) if (!this.joins(q, q + h * this.n + a, done)) break grow;
                }
                for (int a = 0; a < w; a++) for (int b = 0; b < h; b++) done[q + b * this.n + a] = true;
                float x0 = -this.n + i * CELL, z0 = -this.n + j * CELL, x1 = x0 + w * CELL, z1 = z0 + h * CELL, y = this.height[q];
                float u0 = i % 8 * CELL, v0 = j % 8 * CELL, u1 = u0 + w * CELL, v1 = v0 + h * CELL;
                int light = s.lava() ? LightTexture.FULL_BRIGHT : this.light(i, j, this.glowStep(q) / 3.0F * 0.76F);
                this.quad(s.texture + "_" + (i >> 3) % TILES + "_" + (j >> 3) % TILES,
                        new float[]{x0, y, z0, x0, y, z1, x1, y, z1, x1, y, z0},
                        new float[]{u0, v0, u0, v1, u1, v1, u1, v0}, 1.0F, 1.0F, light);
            }
        }
    }

    private boolean joins(int q, int p, boolean[] done) {
        return this.stuff[p] == this.stuff[q] && !done[p] && this.height[p] == this.height[q] && this.glowStep(p) == this.glowStep(q);
    }

    private record Wall(Stuff stuff, float top, float low, boolean hot) {}

    private Wall wall(int i, int j, int dx, int dz) {
        int ni = i + dx, nj = j + dz;
        if (i < 0 || j < 0 || i >= this.n || j >= this.n || ni < 0 || nj < 0 || ni >= this.n || nj >= this.n) return null;
        int q = j * this.n + i, p = nj * this.n + ni;
        if (this.stuff[q] == null || this.height[p] >= this.height[q]) return null;
        Stuff next = this.stuff[p];
        boolean hot = next != null && next.lava() || next == Stuff.HOT && this.height[p] < this.height[q] - 2.0F;
        return new Wall(this.stuff[q], this.height[q], this.height[p], hot);
    }

    /** 옆면: 낮은 이웃 쪽으로 벽을 세웁니다. 용암에 닿는 벽은 아래로 갈수록 달아오릅니다. */
    private void walls() {
        int[][] sides = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        for (int[] side : sides) {
            int dx = side[0], dz = side[1], ax = dz != 0 ? 1 : 0, az = 1 - ax;
            for (int j = 0; j < this.n; j++) {
                for (int i = 0; i < this.n; i++) {
                    Wall wall = this.wall(i, j, dx, dz);
                    if (wall == null) continue;
                    int first = dz != 0 ? i % 8 : j % 8;
                    if (first > 0 && wall.equals(this.wall(i - ax, j - az, dx, dz))) continue;
                    int w = 1;
                    while (first + w < 8 && wall.equals(this.wall(i + ax * w, j + az * w, dx, dz))) w++;
                    this.wall(i, j, dx, dz, ax, az, first * CELL, w * CELL, wall);
                }
            }
        }
    }

    private void wall(int i, int j, int dx, int dz, int ax, int az, float u0, float width, Wall wall) {
        int q = j * this.n + i, p = (j + dz) * this.n + i + dx;
        float solid = this.inside[q] ? this.ground[q] - 16.0F : this.ground[q];
        boolean dug = this.inside[p];
        float bottom = dug ? wall.low : Math.max(wall.low, solid);
        if (bottom >= wall.top) return;
        // 파낸 칸 옆에는 남은 블록의 옆면이 드러나므로 벽을 조금 앞으로 내어 덮습니다
        float out = dug ? 0.08F : 0.0F, u1 = u0 + width;
        boolean lava = wall.stuff.lava();
        float x0 = -this.n + i * CELL + (dx > 0 ? CELL : 0) + dx * out, z0 = -this.n + j * CELL + (dz > 0 ? CELL : 0) + dz * out;
        float x1 = x0 + ax * width, z1 = z0 + az * width;
        float shade = lava ? 1.0F : dz != 0 ? 0.8F : 0.62F, foot = wall.hot || lava ? 1.0F : 0.8F;
        int light = lava ? LightTexture.FULL_BRIGHT : this.light(i, j, wall.hot ? 0.9F : 0.15F);
        String texture = lava ? wall.stuff.texture + "_0_0" : wall.hot ? "wall_hot" : wall.stuff.wall;
        for (float y = wall.top; y > bottom; y -= 16.0F) {
            float low = Math.max(bottom, y - 16.0F);
            float v0 = wall.hot ? Math.max(0.0F, 16.0F - (y - bottom)) : 0.0F;
            float v1 = wall.hot ? 16.0F - Math.min(16.0F, low - bottom) : y - low;
            this.quad(texture, new float[]{x0, y, z0, x0, low, z0, x1, low, z1, x1, y, z1},
                    new float[]{u0, v0, u0, v1, u1, v1, u1, v0}, shade, foot, light);
        }
    }

    /** 이 블록의 밝기와 용암 빛 가운데 밝은 쪽 */
    private int light(int i, int j, float lamp) {
        int level = this.land.light[this.land.index(blockOf(-this.n + 1 + CELL * i), blockOf(-this.n + 1 + CELL * j))];
        return LightTexture.pack(Math.max(LightTexture.block(level), Math.round(lamp * 15.0F)), LightTexture.sky(level));
    }

    /** foot: 가운데 두 꼭짓점(벽의 아래쪽)에 곱하는 밝기 */
    private void quad(String texture, float[] at, float[] uv, float shade, float foot, int light) {
        TextureAtlasSprite sprite = this.sprites.computeIfAbsent(texture, name -> this.atlas.apply(texture(name)));
        for (int k = 0; k < 4; k++) {
            float c = k == 1 || k == 2 ? shade * foot : shade;
            this.out.vertex(at[k * 3] / 16.0F, at[k * 3 + 1] / 16.0F, at[k * 3 + 2] / 16.0F).color(c, c, c, 1.0F)
                    .uv(sprite.getU(uv[k * 2]), sprite.getV(uv[k * 2 + 1])).uv2(light).normal(0.0F, 1.0F, 0.0F).endVertex();
        }
        this.quads++;
    }

    // ───────────────────── 불길 ─────────────────────

    /** 한가운데에 크게 모으고, 바깥으로 갈수록 작고 드뭅니다. 반지름이 커져도 수는 늘지 않습니다. */
    private List<Flame> flames() {
        List<Flame> flames = new ArrayList<>();
        double blocks = this.land.radius, big = Mth.clamp((blocks - 1.0D) / 7.0D, 0.3D, 1.0D), c = Math.min(24.0D, this.radius * 0.42D);
        double[][] middle = {{-2.35D, 1.0D}, {-0.75D, 0.78D}, {-1.55D, 0.55D}, {0.35D, 0.5D}, {2.75D, 0.56D}};
        for (double[] m : middle) this.flame(flames, m[0], c, 0.5D * m[1] * Mth.lerp(big, 0.7D, 1.1D), true);
        if (blocks < 4.4D) return flames;
        int i = 0;
        for (Seed s : seeds(this.radius)) {
            if (s.ring != 1 || s.id % 2 != 0) continue;
            double a = Math.atan2(s.z, s.x) + 0.38D, d = Math.min(this.radius * (0.55D + 0.1D * (i % 3)), 170.0D), m = 1.0D - i * 0.1D;
            this.flame(flames, a, d, 0.62D * m, false);
            if (i % 2 == 0) this.flame(flames, a + 11.0D / d, d + 5.0D, 0.4D * m, false);
            if (i == 1 && blocks > 6.0D) this.flame(flames, a - 6.0D / d, d - 6.0D, 0.3D, true);
            i++;
        }
        return flames;
    }

    private void flame(List<Flame> flames, double angle, double distance, double size, boolean tall) {
        if (distance >= this.radius * 0.9D) return;
        double x = Math.cos(angle) * distance, z = Math.sin(angle) * distance;
        float y = this.height[Mth.floor((z + this.n) / CELL) * this.n + Mth.floor((x + this.n) / CELL)];
        if (y < MISSING) flames.add(new Flame((float) x, y - 1.0F, (float) z, (float) size, tall));
    }
}
