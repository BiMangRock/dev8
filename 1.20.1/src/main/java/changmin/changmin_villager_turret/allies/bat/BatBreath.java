package changmin.changmin_villager_turret.allies.bat;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageType;
import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.allies.gold.GoldRules;
import changmin.changmin_villager_turret.allies.gold.GoldenGround;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** 황금 브레스 한 번. 한쪽에서 다른 쪽으로 부채꼴을 훑으며 적과 땅을 황금으로 바꿉니다. (서버) */
final class BatBreath {

    /** 불길이 나오는 때(초). 동작이 이어지는 3틱을 더합니다. */
    static final double FROM = 0.95D;
    static final double TO = 3.35D;
    private static final int END_TICK = 79;
    private static final int BOSS_HIT_TICKS = 10;
    private static final double PATCH_RADIUS = 2.4D;

    private final GoldenBatEntity bat;
    private final double x;
    private final double z;
    private final double forwardX;
    private final double forwardZ;
    private final double length;
    private final double open;
    private final Set<Integer> done = new HashSet<>();
    private int tick = 0;

    BatBreath(GoldenBatEntity bat, float yaw) {
        this.bat = bat;
        this.x = bat.getX();
        this.z = bat.getZ();
        this.forwardX = -Mth.sin(yaw * Mth.DEG_TO_RAD);
        this.forwardZ = Mth.cos(yaw * Mth.DEG_TO_RAD);
        this.length = bat.breathLength();
        this.open = bat.stage().breathOpen;
        int from = (int) (FROM * 20.0D);
        GoldenGround.sweep((ServerLevel) bat.level(), bat.blockPosition().below(), (int) Math.ceil(this.length) + 1, AlliesConfig.BAT_GROUND_SECONDS.get() * 20,
                (px, pz) -> depth(px, pz), (px, pz) -> from + (int) (reachedAt(px, pz) * (TO - FROM) * 20.0D));
    }

    Vec3 ahead(double distance) {
        return new Vec3(this.x + this.forwardX * distance, 0.0D, this.z + this.forwardZ * distance);
    }

    private double along(double px, double pz) {
        return (px - this.x) * this.forwardX + (pz - this.z) * this.forwardZ;
    }

    private double across(double px, double pz) {
        return (px - this.x) * -this.forwardZ + (pz - this.z) * this.forwardX;
    }

    /** 부채꼴 가장자리에서 안쪽으로 들어온 칸 수. 밖이면 음수 */
    private double depth(double px, double pz) {
        double along = along(px, pz);
        double width = 0.7D + Math.max(0.0D, along) * this.open;
        double far = Math.hypot(px - this.x, pz - this.z);
        return Math.min(Math.min(this.length - far, width - Math.abs(across(px, pz))), along + 0.8D);
    }

    /** 불길이 이 자리에 닿는 때. 0이 시작, 1이 끝 */
    private double reachedAt(double px, double pz) {
        double width = 0.7D + Math.max(0.0D, along(px, pz)) * this.open;
        double side = Mth.clamp(across(px, pz) / Math.max(1.0D, width), -1.0D, 1.0D);
        double share = Mth.clamp(Math.hypot(px - this.x, pz - this.z) / this.length, 0.0D, 1.0D);
        double eased = 0.5D - Math.sin(Math.asin(1.0D - 2.0D * share) / 3.0D);
        return 0.25D * (1.0D - side) + 0.46D * eased;
    }

    /** @return 아직 뿜는 중이면 true */
    boolean tick() {
        this.tick++;
        double seconds = this.tick / 20.0D;
        if (seconds >= FROM && seconds <= TO) {
            if (this.tick % 6 == 0) this.bat.playSound(SoundEvents.BLAZE_SHOOT, 0.7F, 0.6F + this.bat.getRandom().nextFloat() * 0.2F);
            touch((seconds - FROM) / (TO - FROM));
        }
        return this.tick < END_TICK;
    }

    private void touch(double progress) {
        ServerLevel level = (ServerLevel) this.bat.level();
        AABB area = new AABB(this.x, this.bat.getY(), this.z, this.x, this.bat.getY(), this.z).inflate(this.length, 4.0D, this.length);
        for (LivingEntity target : level.getEntitiesOfClass(LivingEntity.class, area, this.bat::isPrey)) {
            if (this.done.contains(target.getId()) || depth(target.getX(), target.getZ()) < -target.getBbWidth() * 0.5D) continue;
            if (progress < reachedAt(target.getX(), target.getZ()) || !this.bat.hasLineOfSight(target)) continue;
            if (GoldRules.canGild(target)) {
                this.done.add(target.getId());
                GoldenGround.patch(level, target.blockPosition().below(), PATCH_RADIUS, AlliesConfig.BAT_GROUND_SECONDS.get() * 20);
                this.bat.gild(target);
            } else if (this.tick % BOSS_HIT_TICKS == 0) {
                target.hurt(breath(this.bat), this.bat.bossDamage() * 0.75F);
            }
        }
    }

    /** 마법 피해로 칩니다. 종류는 data/changmin_villager_turret/damage_type/golden_breath.json, 마법인지는 태그가 정합니다. */
    private static DamageSource breath(GoldenBatEntity bat) {
        return new DamageSource(bat.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BREATH), bat);
    }

    private static final ResourceKey<DamageType> BREATH = ResourceKey.create(Registries.DAMAGE_TYPE,
            new ResourceLocation(changmin_villager_turret.MODID, "golden_breath"));
}
