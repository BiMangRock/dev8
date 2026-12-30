package changmin.changmin_villager_turret.banners;

import changmin.changmin_villager_turret.roulette.effect.Rules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** 지금 월드에 꽂혀 있는 배너들. 서버와 화면이 각자 자기 월드의 것만 봅니다. */
public final class Banners {

    /** 싱글플레이에서는 서버와 화면이 다른 스레드라 바깥 표만 잠급니다. 안쪽 목록은 그 월드의 스레드만 씁니다. */
    private static final Map<Level, List<BannerEntity>> LOADED = Collections.synchronizedMap(new WeakHashMap<>());

    private Banners() {}

    static void add(BannerEntity banner) {
        List<BannerEntity> list = LOADED.computeIfAbsent(banner.level(), level -> new ArrayList<>());
        if (!list.contains(banner)) list.add(banner);
    }

    static void remove(BannerEntity banner) {
        List<BannerEntity> list = LOADED.get(banner.level());
        if (list != null) list.remove(banner);
    }

    public static List<BannerEntity> in(Level level) {
        return LOADED.getOrDefault(level, List.of());
    }

    /** 이 자리에 닿는 같은 종류 배너의 개수. 따로 꽂은 것도 모두 더합니다. */
    public static long count(Level level, Vec3 at, BannerKind kind) {
        List<BannerEntity> list = in(level);
        if (list.isEmpty()) return 0L;
        double range = BannersConfig.BASE_RANGE.get();
        long total = 0L;
        for (BannerEntity banner : list) {
            if (banner.kind() == kind && !banner.isRemoved() && banner.distanceToSqr(at) <= range * range) total += banner.count();
        }
        return total;
    }

    /** 서리, 독, 불 배너가 바꾼 땅의 반지름 */
    public static double radius(BannerEntity banner) {
        return BannersConfig.radius(banner.count()) * Rules.landRadius(banner.level(), banner.position());
    }

    /** 이 자리에 닿는 배너의 효과 (0 이상 1 미만) */
    public static double share(Level level, Vec3 at, BannerKind kind) {
        long count = count(level, at, kind);
        return count == 0L ? 0.0D : Math.min(0.95D, BannersConfig.share(count) * Rules.banner(level, at, kind));
    }
}
