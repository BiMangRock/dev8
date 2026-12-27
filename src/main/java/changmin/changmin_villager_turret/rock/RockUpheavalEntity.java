package changmin.changmin_villager_turret.rock;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 땅 튕기기로 솟아오른 땅. 그 위의 적을 멀리 튕겨 냅니다. */
public class RockUpheavalEntity extends RockProp {

    static final double RADIUS = 2.3D;
    /** 튕겨 난 적이 땅에 떨어지기까지의 틱과 솟구치는 빠르기 */
    private static final int FLIGHT = 14;
    private static final double UP = 0.6D;
    private static final int LIFE = 46;

    /** 바우가 땅을 친 자리까지의 거리. 그 사이로 땅이 갈라집니다. */
    private float crack;

    public RockUpheavalEntity(EntityType<? extends RockUpheavalEntity> type, Level level) {
        super(type, level);
    }

    static void burst(RockKidEntity hero, Vec3 at) {
        RockUpheavalEntity ground = new RockUpheavalEntity(RockEntities.UPHEAVAL.get(), hero.level);
        Vec3 way = at.subtract(hero.position());
        ground.crack = (float) Math.max(0.0D, way.horizontalDistance() - 0.8D);
        ground.place(hero, at, way.horizontalDistance() < 0.1D ? hero.yBodyRot : RockBrain.yaw(way), hero.slamDamage());
        ground.toss();
    }

    private void toss() {
        sound(SoundEvents.GENERIC_EXPLODE, 0.7F, 1.3F);
        sound(SoundEvents.BASALT_BREAK, 1.8F, 0.6F);
        for (LivingEntity foe : Foes.around(this.level, this.position().add(0.0D, -1.0D, 0.0D), RADIUS, 4.0D, true)) {
            strike(foe, this.damage);
            RockCairnEntity cairn = this.hero == null ? null : RockCairnEntity.behind(this.hero, foe);
            if (cairn == null) fling(foe, this.hero == null ? this.position() : this.hero.position(), 0.62D, UP);
            else {
                // 돌탑이 있는 곳에 떨어지게 셈합니다. 떠 있는 몸은 틱마다 0.91배로 느려지고, 되돌아오려고 버둥거리는 만큼 조금 더 보냅니다
                double far = cairn.position().subtract(foe.position()).horizontalDistance() + 1.2D;
                fling(foe, foe.position().scale(2.0D).subtract(cairn.position()), far * 0.09D / (1.0D - Math.pow(0.91D, FLIGHT)), UP);
            }
        }
    }

    @Override
    protected void work(ServerLevel level) {
        if (age() >= LIFE) this.discard();
    }

    @Override
    protected void appear(int age) {
        if (age != 1) return;
        Vec3 here = this.position();
        for (int i = 0; i < 6; i++) {
            Vec3 at = here.subtract(ahead().scale(this.crack * i / 6.0D));
            this.show.chips(at, 4, 0.7D, 2.7D, 0.17D, 0.6D);
            this.show.dust(at, 3, 0.8D, 0.2D, 0.5D);
        }
        this.show.chips(here.add(0.0D, 0.2D, 0.0D), 26, 2.5D, 4.4D, 0.2D, 1.1D);
        this.show.hoop(here, 22, 0.6D, 2.4D, 2.2D, 0.2D, 0.8D);
        this.show.sparks(here.add(0.0D, 0.3D, 0.0D), 16, 2.6D, 0.11D, 0.6D);
        this.show.rays(here.add(0.0D, 0.4D, 0.0D), 12, 5.0D, 6.0D, 0.5D, 0.06D, 0.2D);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf data) {
        super.writeSpawnData(data);
        data.writeFloat(this.crack);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf data) {
        super.readSpawnData(data);
        this.crack = data.readFloat();
    }
}
