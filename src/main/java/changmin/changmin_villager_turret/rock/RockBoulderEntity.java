package changmin.changmin_villager_turret.rock;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;

/** 땅에서 끌어 올려 주먹으로 민 큰 바위. 곧게 굴러가며 길 위의 적을 옆으로 튕겨 냅니다. */
public class RockBoulderEntity extends RockProp {

    /** 주먹에 맞는 틱 */
    public static final int PUNCH_TICK = RockMove.ROLL.beatAt(1) - RockMove.ROLL.beatAt(0);
    /** 땅에서 다 올라오는 틱 */
    public static final double RISE_TICKS = 7.0D;
    public static final double RADIUS = 0.84D;
    private static final double SPEED = 0.47D;
    private static final double TOUCH = 1.25D;
    private static final int REMAINS = 26;

    private double gone;
    private final Set<LivingEntity> touched = new HashSet<>();
    private boolean broken;

    /** 화면: 지금까지 굴러간 거리 */
    public double rolled;
    public double rolledBefore;

    public RockBoulderEntity(EntityType<? extends RockBoulderEntity> type, Level level) {
        super(type, level);
    }

    static void lift(RockKidEntity hero, Vec3 at, float yaw) {
        RockBoulderEntity boulder = new RockBoulderEntity(RockEntities.BOULDER.get(), hero.level);
        boulder.place(hero, at, yaw, hero.boulderDamage());
        boulder.sound(SoundEvents.BASALT_BREAK, 1.6F, 0.5F);
    }

    @Override
    protected void work(ServerLevel level) {
        if (isEnded()) {
            if (age() > endedAt() + REMAINS) this.discard();
            return;
        }
        if (age() < PUNCH_TICK) {
            if (this.hero == null || !this.hero.isAlive()) crumble();
            return;
        }
        if (age() == PUNCH_TICK) {
            sound(SoundEvents.GENERIC_EXPLODE, 0.7F, 1.5F);
            sound(SoundEvents.ANVIL_LAND, 0.5F, 0.6F);
        }
        double reach = RockConfig.BOULDER_REACH.get(), step = SPEED * (1.0D - 0.35D * this.gone / reach);
        Vec3 next = this.position().add(ahead().scale(step)), ground = Foes.ground(level, next.add(0.0D, 0.6D, 0.0D), this);
        double drop = this.getY() - ground.y;
        boolean blocked = drop < -1.1D || !level.noCollision(this, AABB.ofSize(new Vec3(next.x, Math.max(ground.y, this.getY()) + 1.0D, next.z), 0.9D, 1.0D, 0.9D));
        if (blocked || (this.gone += step) > reach) {
            crumble();
            return;
        }
        this.setPos(next.x, drop > 0.5D ? this.getY() - 0.5D : ground.y, next.z);
        if (age() % 4 == 0) sound(SoundEvents.RAVAGER_STEP, 0.8F, 0.6F);
        for (LivingEntity foe : Foes.around(level, this.position(), TOUCH, 2.4D, true)) {
            if (!this.touched.add(foe)) continue;
            strike(foe, this.damage);
            sound(SoundEvents.ZOMBIE_ATTACK_IRON_DOOR, 0.5F, 0.8F);
            if (Foes.isBoss(foe)) {
                crumble();
                return;
            }
            // 가운데에서 비켜난 쪽으로, 조금 앞으로
            Vec3 way = ahead(), to = foe.position().subtract(this.position());
            double side = to.x * -way.z + to.z * way.x >= 0.0D ? 1.0D : -1.0D;
            Vec3 out = way.scale(0.55D).add(-way.z * side, 0.0D, way.x * side);
            fling(foe, foe.position().subtract(out), 0.6D, 0.45D);
        }
        for (RockCairnEntity cairn : level.getEntitiesOfClass(RockCairnEntity.class, this.getBoundingBox().inflate(0.5D), cairn -> !cairn.isEnded())) cairn.burst();
    }

    private void crumble() {
        sound(SoundEvents.STONE_BREAK, 1.8F, 0.5F);
        sound(SoundEvents.BASALT_BREAK, 1.5F, 0.6F);
        end();
    }

    @Override
    protected void appear(int age) {
        Vec3 here = this.position(), way = ahead();
        this.rolledBefore = this.rolled;
        if (isEnded()) {
            if (this.broken) return;
            this.broken = true;
            Vec3 heart = here.add(0.0D, RADIUS, 0.0D);
            this.show.chips(heart, 40, 3.2D, 3.4D, 0.3D, 1.1D);
            this.show.sparks(heart, 16, 2.6D, 0.11D, 0.5D);
            this.show.dust(here, 20, 2.0D, 0.34D, 0.9D);
            return;
        }
        this.rolled += Math.sqrt(Math.pow(this.getX() - this.xo, 2.0D) + Math.pow(this.getZ() - this.zo, 2.0D));
        if (age == 1) {
            this.show.chips(here, 18, 2.1D, 2.9D, 0.19D, 0.9D);
            this.show.dust(here, 16, 1.6D, 0.3D, 0.8D);
        }
        if (age == PUNCH_TICK) {
            Vec3 fist = here.subtract(way.scale(RADIUS)).add(0.0D, 1.05D, 0.0D);
            this.show.sparks(fist, 24, 2.5D, 0.11D, 0.45D);
            this.show.rays(fist, 14, 4.0D, 2.4D, 0.4D, 0.06D, 0.18D);
            this.show.chips(fist, 10, 1.9D, 1.9D, 0.15D, 0.8D);
        }
        if (age > PUNCH_TICK) {
            Vec3 tail = here.subtract(way.scale(0.4D));
            this.show.dust(tail, 2, 0.8D, 0.3D, 0.8D);
            this.show.chips(tail, 1, 0.8D, 1.6D, 0.14D, 0.6D);
        }
    }
}
