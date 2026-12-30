package changmin.changmin_villager_turret.api;

import changmin.changmin_villager_turret.banners.BannerKind;
import changmin.changmin_villager_turret.banners.Banners;
import changmin.changmin_villager_turret.banners.BannersConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 다른 묶음이 읽는 배너 효과. 배너가 없으면 모두 "변화 없음"을 돌려줍니다. 서버에서 부르세요. */
public final class BannerPower {

    private BannerPower() {}

    /** 행운: 평범한 보상이 희귀한 보상으로 바뀔 확률 (0 이상 1 미만) */
    public static double luck(Level level, BlockPos pos) {
        return Banners.share(level, Vec3.atCenterOf(pos), BannerKind.LUCK);
    }

    /** 도전: 보상에 더하는 비율. 0.5면 1.5배 */
    public static double rewardBonus(Level level, BlockPos pos) {
        return Banners.share(level, Vec3.atCenterOf(pos), BannerKind.DARE) * BannersConfig.DARE_REWARD.get();
    }

    /** 할인: 깎은 가격. 아무리 많이 모아도 1보다 작아지지 않습니다. */
    public static int price(Level level, BlockPos pos, int cost) {
        return price(cost, sale(level, pos));
    }

    /** 할인: 가격에서 깎는 비율 (0 이상 1 미만) */
    public static double sale(Level level, BlockPos pos) {
        return Banners.share(level, Vec3.atCenterOf(pos), BannerKind.SALE);
    }

    public static int price(int cost, double sale) {
        return cost <= 1 ? cost : Math.max(1, (int) Math.round(cost * (1.0D - sale)));
    }
}
