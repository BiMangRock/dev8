package changmin.changmin_villager_turret.rock;

import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** 돌팔매로 던진 돌. 겨눈 적을 따라가 부서집니다. */
public class RockStoneEntity extends RockProp {

    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(RockStoneEntity.class, EntityDataSerializers.FLOAT);
    private static final double SPEED = 0.95D;
    private static final int LONGEST = 40;
    /** 부서진 조각이 다 사라질 때까지 */
    private static final int REMAINS = 24;

    @Nullable
    private LivingEntity target;
    private Vec3 to = Vec3.ZERO;
    private boolean broken;

    public RockStoneEntity(EntityType<? extends RockStoneEntity> type, Level level) {
        super(type, level);
    }

    static void hurl(RockKidEntity hero, Vec3 from, LivingEntity target, float size, double damage) {
        RockStoneEntity stone = new RockStoneEntity(RockEntities.STONE.get(), hero.level());
        stone.target = target;
        stone.to = chest(target);
        stone.entityData.set(SIZE, size);
        stone.place(hero, from, hero.yBodyRot, damage);
    }

    static Vec3 chest(LivingEntity foe) {
        return foe.position().add(0.0D, foe.getBbHeight() * 0.62D, 0.0D);
    }

    public float size() { return this.entityData.get(SIZE); }

    @Override
    protected void work(ServerLevel level) {
        if (isEnded()) {
            if (age() > endedAt() + REMAINS) this.discard();
            return;
        }
        if (this.target != null && this.target.isAlive()) this.to = chest(this.target);
        Vec3 way = this.to.subtract(this.position());
        double left = way.length();
        boolean arrived = left <= SPEED;
        Vec3 next = arrived ? this.to : this.position().add(way.scale(SPEED / left));
        boolean blocked = level.clip(new ClipContext(this.position(), next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() != HitResult.Type.MISS;
        if (!blocked) this.setPos(next);
        if (!blocked && !arrived && age() < LONGEST) return;
        if (arrived && !blocked && this.target != null && Foes.isEnemy(this.target)) {
            // 작은 돌은 밀어내지 않습니다. 다섯 번 밀면 던질 수 없는 곳까지 가 버립니다
            Vec3 speed = this.target.getDeltaMovement();
            strike(this.target, this.damage);
            this.target.setDeltaMovement(speed);
            if (size() > 1.3F && this.hero != null && !Foes.isBoss(this.target) && this.target.isAlive()) Foes.fling(this.target, this.hero.position(), 0.42D, 0.2D);
        }
        sound(HeroSounds.ROCK_HIT.get(), 1.0F, 1.3F - size() * 0.3F);
        end();
    }

    @Override
    protected void appear(int age) {
        float size = size();
        if (!isEnded()) this.show.streak(this.position(), Vec3.ZERO, 0.12D, 0.08D * size, 0.2D);
        else if (!this.broken) {
            this.broken = true;
            this.show.chips(this.position(), 5 + (int) (size * 4.0F), 1.6D + size, 1.6D + size, 0.1D + 0.05D * size, 0.8D);
            this.show.sparks(this.position(), 6 + (int) (size * 6.0F), 1.6D + size, 0.08D, 0.45D);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SIZE, 1.0F);
    }
}
