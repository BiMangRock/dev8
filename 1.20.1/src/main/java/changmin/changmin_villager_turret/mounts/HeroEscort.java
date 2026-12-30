package changmin.changmin_villager_turret.mounts;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** 영웅 한 명이 거느리는 호위무사 둘. 없으면 부르고, 쓰러지면 한참 뒤에 다시 부릅니다. 서버에서만 움직입니다. */
public final class HeroEscort {

    private static final int INTERVAL = 10;
    private static final String TAG = "GuardWait";

    private final PathfinderMob hero;
    private final MountedHero leader;
    private final GuardKind[] kinds;
    private final HeroGuardEntity[] guards = new HeroGuardEntity[2];
    /** 다시 부르기까지 남은 틱 */
    private final int[] wait = {20, 30};

    public <T extends PathfinderMob & MountedHero> HeroEscort(T hero, GuardKind striker, GuardKind shield) {
        this.hero = hero;
        this.leader = hero;
        this.kinds = new GuardKind[]{striker, shield};
    }

    public void tickServer() {
        if (this.hero.tickCount % INTERVAL != 0 || !this.hero.isAlive() || !(this.hero.level() instanceof ServerLevel level)) return;
        boolean grown = this.leader.getHeroLevel() >= MountsConfig.GUARD_LEVEL.get();
        for (int i = 0; i < this.guards.length; i++) {
            HeroGuardEntity guard = this.guards[i];
            if (guard != null) {
                if (guard.isAlive()) {
                    guard.growWith(this.leader.getHeroLevel());
                    continue;
                }
                this.guards[i] = null;
                this.wait[i] = guard.isDeadOrDying() ? MountsConfig.GUARD_RETURN_SECONDS.get() * 20 : 40;
            }
            if (!grown) continue;
            if (this.wait[i] > 0) {
                this.wait[i] -= INTERVAL;
            } else {
                this.guards[i] = call(level, i);
            }
        }
    }

    @Nullable
    private HeroGuardEntity call(ServerLevel level, int index) {
        HeroGuardEntity guard = MountsModule.type(this.kinds[index]).create(level);
        if (guard == null) return null;
        guard.follow(this.hero, index == 0 ? 1 : -1);
        Vec3 spot = guard.post();
        guard.moveTo(spot.x, spot.y, spot.z, this.hero.yBodyRot, 0.0F);
        if (!level.noCollision(guard)) guard.moveTo(this.hero.getX(), this.hero.getY(), this.hero.getZ(), this.hero.yBodyRot, 0.0F);
        guard.setYHeadRot(this.hero.yBodyRot);
        guard.setYBodyRot(this.hero.yBodyRot);
        guard.growWith(this.leader.getHeroLevel());
        guard.setHealth(guard.getMaxHealth());
        if (!level.addFreshEntity(guard)) return null;
        guard.arrive();
        return guard;
    }

    /** 영웅이 받을 피해를 가까이 있는 방패가 막아 줍니다. 막은 뒤의 피해를 돌려줍니다. */
    float shield(float amount, @Nullable Vec3 from) {
        for (HeroGuardEntity guard : this.guards) {
            if (guard == null || !guard.kind.shield || guard.distanceToSqr(this.hero) > 36.0D || !guard.tryBlock(from)) continue;
            return amount * (1.0F - MountsConfig.GUARD_BLOCK.get().floatValue());
        }
        return amount;
    }

    public void save(CompoundTag tag) {
        int[] left = new int[2];
        for (int i = 0; i < 2; i++) left[i] = this.guards[i] == null ? this.wait[i] : this.guards[i].isDeadOrDying() ? MountsConfig.GUARD_RETURN_SECONDS.get() * 20 : 20;
        tag.putIntArray(TAG, left);
    }

    public void load(CompoundTag tag) {
        int[] left = tag.getIntArray(TAG);
        for (int i = 0; i < Math.min(left.length, 2); i++) this.wait[i] = Mth.clamp(left[i], 20, 72000);
    }
}
