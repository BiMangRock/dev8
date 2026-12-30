package changmin.changmin_villager_turret.banners.client;

import net.minecraft.util.Mth;

/** 도안 페이지와 같은 무늬가 나오도록 옮겨 온 난수. 같은 자리는 늘 같은 값입니다. */
final class Noise {

    private Noise() {}

    /** 0 이상 1 미만 */
    static double hash(int x, int y, int z, int salt) {
        int h = x * 374761393 ^ y * 668265263 ^ z * 2147483647 ^ (salt + 7) * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        h ^= h >>> 16;
        h *= (int) 2246822519L;
        h ^= h >>> 13;
        return (h & 0xFFFFFFFFL) / 4294967296.0D;
    }

    static double hash(int x, int y, int z) {
        return hash(x, y, z, 0);
    }

    /** 칸 크기가 size인 부드러운 얼룩 */
    static double smooth(double x, double z, double size, int seed) {
        x /= size;
        z /= size;
        int i = Mth.floor(x), j = Mth.floor(z);
        double u = x - i, v = z - j;
        u = u * u * (3.0D - 2.0D * u);
        v = v * v * (3.0D - 2.0D * v);
        return Mth.lerp(v, Mth.lerp(u, hash(i, seed, j, 31), hash(i + 1, seed, j, 31)),
                Mth.lerp(u, hash(i, seed, j + 1, 31), hash(i + 1, seed, j + 1, 31)));
    }
}
