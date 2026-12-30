package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 쏘아 올린 신호탄. 하늘에서 터져 그림을 그리고, 그림을 보고 돌골렘이나 화살비가 내려옵니다. */
public class FlareEntity extends ToolProp {

    /** 화살비 신호탄의 종류 번호. 1~4는 돌골렘의 등급입니다. */
    public static final int ARROWS = 0;
    /** 터지는 틱, 그림이 남아 있는 틱 */
    public static final int BURST = 17;
    public static final int PICTURE = 54;
    private static final int CALL = BURST + 16;
    private static final int GAP = 3;
    /** 돌골렘이 떨어지기 시작하는 높이 */
    private static final double DROP = 11.0D;
    /** 앞쪽을 기준으로 골렘이 내려앉는 자리(옆, 앞) */
    private static final double[][] PLACES = {{0.0D, 0.6D}, {1.9D, -0.9D}, {-1.9D, -0.9D}, {0.2D, -2.6D}, {3.6D, 0.8D}};

    private int kind;
    private Vec3 burst = Vec3.ZERO;
    private Vec3 aim = Vec3.ZERO;
    private Vec3 from = Vec3.ZERO;

    public FlareEntity(EntityType<? extends FlareEntity> type, Level level) {
        super(type, level);
    }

    static void fire(ServerPlayer player, int kind, Vec3 aim) {
        FlareEntity flare = new FlareEntity(TrapsEntities.FLARE.get(), player.level());
        Vec3 way = Vec3.directionFromRotation(0.0F, player.getYRot());
        flare.kind = kind;
        flare.aim = aim;
        flare.from = player.getEyePosition().add(way.scale(0.7D)).add(-way.z * 0.35D, -0.2D, way.x * 0.35D);
        // 그림이 보이도록 쏜 사람에게서 조금 떨어진 앞쪽 하늘에서 터집니다
        double far = Mth.clamp(aim.subtract(player.position()).horizontalDistance(), 6.0D, 12.0D);
        flare.burst = player.position().add(way.scale(far)).add(0.0D, 6.5D, 0.0D);
        flare.ownedBy(player.getUUID(), player.getGameProfile().getName());
        flare.moveTo(flare.from.x, flare.from.y, flare.from.z, player.getYRot(), 0.0F);
        player.level().addFreshEntity(flare);
        flare.sound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.6F, 0.8F);
    }

    public int kind() {
        return this.kind;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 at = at(this.age());
        this.setPos(at.x, at.y, at.z);
    }

    /** 이 틱에 있을 자리. 처음에 빠르고 꼭대기에서 느려집니다. */
    public Vec3 at(double tick) {
        double k = Math.min(1.0D, tick / BURST);
        return new Vec3(Mth.lerp(k, this.from.x, this.burst.x), Mth.lerp(1.0D - (1.0D - k) * (1.0D - k), this.from.y, this.burst.y), Mth.lerp(k, this.from.z, this.burst.z));
    }

    @Override
    protected void work(ServerLevel level) {
        int age = this.age();
        if (age == BURST) {
            sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, 3.0F, 0.9F);
            sound(SoundEvents.FIREWORK_ROCKET_TWINKLE, 2.0F, 1.0F);
            if (this.kind == ARROWS) ArrowRainEntity.start(level, this.aim, this.owner, this.ownerName);
        }
        if (this.kind != ARROWS && age >= CALL && (age - CALL) % GAP == 0) {
            int index = (age - CALL) / GAP;
            if (index < TrapsConfig.GOLEM_COUNT[this.kind - 1].get()) dropGolem(level, index);
        }
        int golems = this.kind == ARROWS ? 0 : TrapsConfig.GOLEM_COUNT[this.kind - 1].get();
        if (age > Math.max(BURST + PICTURE, CALL + golems * GAP)) this.discard();
    }

    /** 아직 내려오지 않은 돌골렘의 수 */
    int waiting() {
        if (this.kind == ARROWS) return 0;
        int dropped = Math.max(0, (this.age() - CALL) / GAP + (this.age() >= CALL ? 1 : 0));
        return Math.max(0, TrapsConfig.GOLEM_COUNT[this.kind - 1].get() - dropped);
    }

    private void dropGolem(ServerLevel level, int index) {
        Vec3 way = Vec3.directionFromRotation(0.0F, this.getYRot());
        double[] place = PLACES[index % PLACES.length];
        double wide = (0.8D + this.kind * 0.1D) * (1 + index / PLACES.length);
        Vec3 spot = this.aim.add(way.scale(place[1] * wide)).add(-way.z * place[0] * wide, 0.0D, way.x * place[0] * wide);
        Vec3 floor = TrapKind.floorNear(level, BlockPos.containing(spot.x, this.aim.y + 0.1D, spot.z));
        // 벽 속이나 낭떠러지면 겨눈 자리에 내립니다
        Vec3 ground = floor == null ? this.aim : new Vec3(spot.x, floor.y, spot.z);
        StoneGolemEntity.drop(level, this.kind, ground, room(level, ground), this.getYRot(), this.owner, this.ownerName);
    }

    /** 천장에 걸리지 않고 떨어뜨릴 수 있는 높이 */
    private static double room(ServerLevel level, Vec3 ground) {
        BlockPos pos = BlockPos.containing(ground.x, ground.y + 0.1D, ground.z);
        for (int up = 1; up <= DROP + 3; up++) if (!level.getBlockState(pos.above(up)).getCollisionShape(level, pos.above(up)).isEmpty()) return Math.max(0.0D, up - 3.0D);
        return DROP;
    }

    /** 바라보는 땅. 너무 멀거나 하늘을 보면 앞쪽 땅입니다. */
    static Vec3 aimOf(ServerPlayer player) {
        var hit = player.pick(24.0D, 1.0F, false);
        Vec3 at = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS
                ? player.position().add(Vec3.directionFromRotation(0.0F, player.getYRot()).scale(8.0D)).add(0.0D, 1.0D, 0.0D) : hit.getLocation().subtract(player.getLookAngle().scale(0.1D));
        return Foes.ground(player.level(), at, player);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf data) {
        super.writeSpawnData(data);
        data.writeVarInt(this.kind);
        for (Vec3 at : new Vec3[]{this.from, this.burst}) {
            data.writeDouble(at.x);
            data.writeDouble(at.y);
            data.writeDouble(at.z);
        }
    }

    @Override
    public void readSpawnData(FriendlyByteBuf data) {
        super.readSpawnData(data);
        this.kind = data.readVarInt();
        this.from = new Vec3(data.readDouble(), data.readDouble(), data.readDouble());
        this.burst = new Vec3(data.readDouble(), data.readDouble(), data.readDouble());
    }

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport) {}
    @Override public net.minecraft.world.phys.AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(12.0D); }
}
