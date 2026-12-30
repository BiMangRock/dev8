package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 화살비. 절반은 적이 있는 자리에, 절반은 둘레에 고르게 떨어집니다. 땅에 꽂힌 화살은 잠시 뒤 사라집니다. */
public class ArrowRainEntity extends ToolProp {

    /** 첫 화살이 꽂히는 틱, 화살과 화살 사이, 떨어지는 틱, 꽂힌 채 남는 틱 */
    private static final int FIRST = 26;
    private static final double GAP = 1.1D;
    public static final int FALL = 9;
    public static final int STAY = 60;
    private static final double HIT = 1.1D;

    /** 화살이 꽂히는 자리 */
    private List<Vec3> arrows = List.of();

    public ArrowRainEntity(EntityType<? extends ArrowRainEntity> type, Level level) {
        super(type, level);
    }

    static void start(ServerLevel level, Vec3 center, UUID owner, String ownerName) {
        ArrowRainEntity rain = new ArrowRainEntity(TrapsEntities.ARROW_RAIN.get(), level);
        double radius = TrapsConfig.RAIN_RADIUS.get();
        List<LivingEntity> foes = Foes.around(level, center, radius + 1.0D, 5.0D, true);
        List<Vec3> arrows = new ArrayList<>();
        for (int i = 0; i < TrapsConfig.RAIN_ARROWS.get(); i++) {
            double turn = level.random.nextDouble() * Math.PI * 2.0D;
            Vec3 at;
            if (i % 2 == 0 && !foes.isEmpty()) at = foes.get(i / 2 % foes.size()).position().add(Math.cos(turn) * 0.5D, 0.0D, Math.sin(turn) * 0.5D);
            else {
                double far = radius * Math.sqrt(level.random.nextDouble());
                at = center.add(Math.cos(turn) * far, 0.0D, Math.sin(turn) * far);
            }
            Vec3 floor = TrapKind.floorNear(level, BlockPos.containing(at.x, at.y + 0.1D, at.z));
            arrows.add(floor == null ? at : new Vec3(at.x, floor.y, at.z));
        }
        rain.arrows = arrows;
        rain.ownedBy(owner, ownerName);
        rain.moveTo(center.x, center.y, center.z, 0.0F, 0.0F);
        level.addFreshEntity(rain);
    }

    public List<Vec3> arrows() {
        return this.arrows;
    }

    /** 이 화살이 꽂히는 틱 */
    public static int lands(int index) {
        return FIRST + (int) (index * GAP);
    }

    @Override
    protected void work(ServerLevel level) {
        for (int i = 0; i < this.arrows.size(); i++) if (lands(i) == this.age()) strike(level, this.arrows.get(i), i);
        if (this.age() > lands(this.arrows.size()) + STAY + 10) this.discard();
    }

    private void strike(ServerLevel level, Vec3 at, int index) {
        for (LivingEntity foe : Foes.around(level, at, HIT, 2.5D, true)) Foes.hurt(foe, this, level.getPlayerByUUID(this.owner), TrapsConfig.RAIN_DAMAGE.get());
        BlockPos below = BlockPos.containing(at.x, at.y - 0.2D, at.z);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(below)), at.x, at.y + 0.1D, at.z, 6, 0.1D, 0.05D, 0.1D, 0.08D);
        if (index % 2 == 0) level.playSound(null, at.x, at.y, at.z, SoundEvents.ARROW_HIT, this.getSoundSource(), 0.8F, 0.8F + this.random.nextFloat() * 0.3F);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf data) {
        super.writeSpawnData(data);
        data.writeVarInt(this.arrows.size());
        for (Vec3 at : this.arrows) {
            data.writeFloat((float) (at.x - this.getX()));
            data.writeFloat((float) (at.y - this.getY()));
            data.writeFloat((float) (at.z - this.getZ()));
        }
    }

    @Override
    public void readSpawnData(FriendlyByteBuf data) {
        super.readSpawnData(data);
        List<Vec3> arrows = new ArrayList<>();
        for (int i = data.readVarInt(); i > 0; i--) arrows.add(this.position().add(data.readFloat(), data.readFloat(), data.readFloat()));
        this.arrows = arrows;
    }

    @Override public net.minecraft.world.phys.AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(10.0D, 26.0D, 10.0D); }
}
