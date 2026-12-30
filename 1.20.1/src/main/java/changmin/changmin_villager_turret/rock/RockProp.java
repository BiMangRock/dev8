package changmin.changmin_villager_turret.rock;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/** 바우의 스킬이 세상에 내놓는 돌(던진 돌, 솟은 땅, 돌탑, 바위, 산줄기)이 함께 쓰는 몸통. 저장하지 않습니다. */
public abstract class RockProp extends Entity implements IEntityAdditionalSpawnData {

    private static final EntityDataAccessor<Integer> ENDED = SynchedEntityData.defineId(RockProp.class, EntityDataSerializers.INT);
    private static final String FLUNG_UNTIL = "cvt_rock_flung";

    @Nullable
    protected RockKidEntity hero;
    protected double damage;
    /** 화면에 나타나기 전에 이미 흐른 틱 */
    private int early;
    /** 화면에서만 채웁니다. */
    public final RockShow show = new RockShow(this);

    protected RockProp(EntityType<? extends RockProp> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    /** 바우가 내놓습니다. 앞은 yaw 쪽입니다. */
    protected void place(RockKidEntity hero, Vec3 at, float yaw, double damage) {
        this.hero = hero;
        this.damage = damage;
        this.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        hero.level().addFreshEntity(this);
    }

    /** 나타난 뒤 흐른 틱 */
    public int age() { return this.tickCount + this.early; }

    /** 끝나기 시작한 때(age). 아직이면 0 */
    public int endedAt() { return this.entityData.get(ENDED); }

    public boolean isEnded() { return endedAt() > 0; }

    protected void end() { if (!isEnded()) this.entityData.set(ENDED, Math.max(1, age())); }

    /** 앞쪽 */
    public Vec3 ahead() {
        float yaw = this.getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0.0D, Mth.cos(yaw));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel server) work(server);
        else {
            this.show.tick();
            appear(age());
        }
    }

    /** 서버에서 매 틱 하는 일 */
    protected abstract void work(ServerLevel level);

    /** 화면에서 매 틱 뿌리는 돌 조각과 먼지 */
    protected abstract void appear(int age);

    // ── 튕겨 난 적 ──

    /** 이 적은 바우가 튕겨 냈습니다. 날아가는 동안 돌탑에 부딪히면 돌탑이 터집니다. */
    static void markFlung(LivingEntity foe) {
        foe.getPersistentData().putLong(FLUNG_UNTIL, foe.level().getGameTime() + 24L);
    }

    static boolean isFlung(LivingEntity foe) {
        return foe.getPersistentData().getLong(FLUNG_UNTIL) >= foe.level().getGameTime();
    }

    protected void strike(LivingEntity foe, double damage) {
        Foes.hurt(foe, this, this.hero, damage);
    }

    /** 바깥으로 튕겨 냅니다. 보스는 튕기지 않습니다. */
    protected static void fling(LivingEntity foe, Vec3 from, double out, double up) {
        if (!foe.isAlive() || Foes.isBoss(foe)) return;
        Foes.fling(foe, from, out, up);
        markFlung(foe);
    }

    protected void sound(SoundEvent sound, float volume, float pitch) {
        this.playSound(sound, volume, pitch * (0.94F + this.random.nextFloat() * 0.12F));
    }

    // ── 몸통 ──

    @Override protected void defineSynchedData() { this.entityData.define(ENDED, 0); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public void writeSpawnData(FriendlyByteBuf data) { data.writeVarInt(this.tickCount); }
    @Override public void readSpawnData(FriendlyByteBuf data) { this.early = data.readVarInt(); }
    @Override public boolean isAttackable() { return false; }
    @Override public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(6.0D, 4.0D, 6.0D); }
}
