package changmin.changmin_villager_turret.banners;

import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** 보상 배너 9종. 뒤의 셋은 둘레 땅을 바꿉니다. */
public enum BannerKind {
    XP("xp"), SALE("sale"), LUCK("luck"), VALOR("valor"), GUARD("guard"), DARE("dare"),
    FROST("frost"), POISON("poison"), FIRE("fire");

    /** 겉모습이 바뀌는 개수 (도안에서 정함) */
    private static final int[] STAGES = {5, 15, 40};

    public final String id;

    BannerKind(String id) {
        this.id = id;
    }

    public boolean isArea() {
        return this.ordinal() >= FROST.ordinal();
    }

    /** 아이템과 언어 키에 쓰는 이름 */
    public String itemName() {
        return "banner_" + this.id;
    }

    /** 개수에 맞는 모델 이름 */
    public String model(int count) {
        int stage = 1;
        for (int from : STAGES) if (count >= from) stage++;
        return "banner_" + this.id + "_" + stage;
    }

    @Nullable
    public static BannerKind byId(String id) {
        for (BannerKind kind : values()) if (kind.id.equals(id)) return kind;
        return null;
    }

    public static BannerKind byIndex(int index) {
        BannerKind[] all = values();
        return all[Math.floorMod(index, all.length)];
    }

    /** 영역 한가운데(center)에서 볼 때 이 자리가 반지름 안인지. 높이는 땅을 바꾸는 범위만큼만 봅니다. */
    public static boolean inArea(Vec3 center, double radius, Vec3 at) {
        double dx = at.x - center.x;
        double dz = at.z - center.z;
        return dx * dx + dz * dz <= radius * radius && Math.abs(at.y - center.y) <= BannersConfig.CLIMB + 1.0D;
    }
}
