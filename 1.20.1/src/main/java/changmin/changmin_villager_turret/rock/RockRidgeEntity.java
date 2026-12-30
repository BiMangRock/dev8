package changmin.changmin_villager_turret.rock;

import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** 활처럼 휜 산줄기. 서 있는 동안 앞쪽의 적과 적이 쏜 것이 넘어오지 못합니다. */
public class RockRidgeEntity extends RockProp {

    private static final EntityDataAccessor<Integer> STAND = SynchedEntityData.defineId(RockRidgeEntity.class, EntityDataSerializers.INT);
    /** 도안(16칸 = 1블록)을 이만큼 키웁니다. */
    public static final double SCALE = 1.6D;
    /** 가운데 봉우리를 원점에 맞추려고 앞으로 옮기는 칸 */
    public static final double SHIFT = 6.0D;
    /** 도안 봉우리의 자리(칸): 옆, 뒤로 물러난 정도 */
    private static final double[][] PEAKS = {{-47, -3}, {-38, 0.5}, {-28, 2.6}, {-19, 5}, {-10, 6}, {0, 6}, {10, 6}, {19, 4.6}, {28, 2.6}, {38, 0}, {47, -3.4}};
    private static final double HALF = 53.0D * SCALE / 16.0D;
    /** 산의 두께 절반과 적을 막는 높이(블록) */
    private static final double THICK = 1.1D;
    private static final double HIGH = 3.2D;
    public static final int RISE_TICKS = 18;
    public static final int SINK_TICKS = 16;
    private static final int REMAINS = 34;

    private boolean sinking;

    public RockRidgeEntity(EntityType<? extends RockRidgeEntity> type, Level level) {
        super(type, level);
        this.noCulling = true;
    }

    static RockRidgeEntity raise(RockKidEntity hero, Vec3 at, float yaw, int stand) {
        RockRidgeEntity ridge = new RockRidgeEntity(RockEntities.RIDGE.get(), hero.level());
        ridge.entityData.set(STAND, stand);
        ridge.place(hero, at, yaw, hero.ridgeDamage());
        ridge.sound(HeroSounds.ROCK_RIDGE.get(), 2.2F, 1.0F);
        for (LivingEntity foe : Foes.around(hero.level(), at.add(0.0D, -1.0D, 0.0D), HALF, 5.0D, true)) {
            Vec3 local = ridge.local(foe.position());
            double off = local.z - ridge.front(local.x);
            if (Math.abs(local.x) > HALF || off < -THICK - 0.8D || off > THICK + 1.4D) continue;
            ridge.strike(foe, ridge.damage);
            fling(foe, foe.position().subtract(ridge.ahead()), 0.7D, 0.5D);
        }
        return ridge;
    }

    /** 지금 가라앉기 시작합니다. */
    void sink() { if (age() < sinkAt()) this.entityData.set(STAND, age()); }

    /** 옆(x), 높이(y), 앞(z)으로 잰 자리 */
    private Vec3 local(Vec3 at) {
        Vec3 to = at.subtract(this.position()), way = ahead();
        return new Vec3(-to.x * way.z + to.z * way.x, to.y, to.x * way.x + to.z * way.z);
    }

    /** 옆으로 x인 곳에서 산의 가운데가 앞으로 나온 거리. 양 끝이 적 쪽으로 휘어 있습니다. */
    private double front(double x) {
        double u = Math.abs(x) * 16.0D / SCALE;
        for (int i = 6; i < PEAKS.length; i++) {
            if (u > PEAKS[i][0]) continue;
            double k = (u - PEAKS[i - 1][0]) / (PEAKS[i][0] - PEAKS[i - 1][0]);
            return (SHIFT - Mth.lerp(k, PEAKS[i - 1][1], PEAKS[i][1])) * SCALE / 16.0D;
        }
        return (SHIFT - PEAKS[10][1]) * SCALE / 16.0D;
    }

    /** 가라앉기 시작하는 때(age) */
    public int sinkAt() { return this.entityData.get(STAND); }

    @Override
    protected void work(ServerLevel level) {
        if (age() > sinkAt() + REMAINS) {
            this.discard();
            return;
        }
        if (age() == sinkAt()) sound(HeroSounds.ROCK_CRUMBLE.get(), 1.3F, 0.8F);
        if (age() < 3 || age() > sinkAt() + 4) return;
        AABB room = new AABB(this.position(), this.position()).inflate(HALF + 1.0D, 0.0D, HALF + 1.0D).expandTowards(0.0D, HIGH, 0.0D);
        for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class, room, Foes::isEnemy)) hold(foe);
        for (Projectile shot : level.getEntitiesOfClass(Projectile.class, room, shot -> Foes.isEnemy(shot.getOwner()))) stop(level, shot);
    }

    /** 산에 파고든 적을 앞쪽으로 밀어냅니다. 이미 뒤로 넘어간 적은 그대로 둡니다. */
    private void hold(LivingEntity foe) {
        Vec3 at = local(foe.position());
        double half = foe.getBbWidth() * 0.5D, off = at.z - front(at.x), deep = THICK + half - off;
        if (Math.abs(at.x) > HALF + half || deep <= 0.0D || off < -THICK) return;
        foe.move(MoverType.SELF, ahead().scale(Math.min(deep, 0.45D)));
        Vec3 speed = foe.getDeltaMovement(), way = ahead();
        double in = Math.min(0.0D, speed.x * way.x + speed.z * way.z);
        foe.setDeltaMovement(speed.subtract(way.scale(in)));
        foe.hurtMarked = true;
    }

    private void stop(ServerLevel level, Projectile shot) {
        Vec3 from = local(shot.position()), to = local(shot.position().add(shot.getDeltaMovement()));
        if (Math.abs(from.x) > HALF || from.z < to.z || from.z < front(from.x) - THICK || to.z > front(to.x) + THICK) return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.STONE.defaultBlockState()), shot.getX(), shot.getY(), shot.getZ(), 8, 0.1D, 0.1D, 0.1D, 0.1D);
        shot.playSound(SoundEvents.STONE_HIT, 1.0F, 1.0F);
        shot.discard();
    }

    @Override
    protected void appear(int age) {
        Vec3 way = ahead();
        if (age >= sinkAt()) this.sinking = true;
        for (int i = 0; i < PEAKS.length; i++) {
            int out = Math.abs(i - 5);
            Vec3 at = this.position().add(new Vec3(-way.z, 0.0D, way.x).scale(PEAKS[i][0] * SCALE / 16.0D)).add(way.scale((SHIFT - PEAKS[i][1] + 5.0D) * SCALE / 16.0D));
            if (age == 1 + out) {
                this.show.chips(at.add(0.0D, 0.1D, 0.0D), 7, 1.7D, 4.2D, 0.26D, 1.0D);
                this.show.dust(at, 7, 1.7D, 0.45D, 1.0D);
                this.show.sparks(at.add(0.0D, 0.3D, 0.0D), 4, 2.4D, 0.12D, 0.6D);
            }
            if (this.sinking && age == sinkAt() + 2 + (5 - out)) this.show.dust(at, 8, 1.6D, 0.45D, 1.0D);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(STAND, 140);
    }
}
