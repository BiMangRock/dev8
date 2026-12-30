package changmin.changmin_villager_turret.moth;

import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 달실 사슬. 적 하나를 묶고, 묶인 적이 나방에 맞을 때마다 초승달 문에서 사슬이 하나씩 더 날아와 꽂힙니다.
 * 끝날 때 꽂힌 사슬을 한꺼번에 잡아당깁니다.
 */
public class MothChainEntity extends Entity {

    /** 손을 떠난 사슬이 적에게 감기는 틱 */
    public static final int LATCH_TICKS = 6;
    /** 나방에 맞은 뒤 사슬이 꽂히기까지의 틱 */
    public static final int STRIKE_DELAY = 5;
    /** 끝나고 나서 그림이 사라질 때까지의 틱 */
    private static final int FADE_TICKS = 24;
    /** 한 번에 그리는 꽂힌 사슬의 수. 더 맞으면 가장 오래된 자리에 다시 꽂힙니다. */
    public static final int SLOTS = 8;

    private static final EntityDataAccessor<Integer> HOST = SynchedEntityData.defineId(MothChainEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WITCH = SynchedEntityData.defineId(MothChainEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STRIKES = SynchedEntityData.defineId(MothChainEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> END_AT = SynchedEntityData.defineId(MothChainEntity.class, EntityDataSerializers.INT);
    private static final Map<LivingEntity, MothChainEntity> BOUND = new WeakHashMap<>();

    @Nullable
    private MothWitchEntity witch;
    @Nullable
    private LivingEntity bound;
    private double power = 1.0D;
    private boolean done;
    /** 서버: 아직 꽂히지 않은 사슬이 꽂히는 틱 */
    private final java.util.ArrayDeque<Integer> coming = new java.util.ArrayDeque<>();
    /** 화면 쪽: 자리마다 사슬이 불려 온 틱. 비어 있으면 -1 */
    private final int[] calledAt = new int[SLOTS];
    private int seen;

    public MothChainEntity(EntityType<? extends MothChainEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        java.util.Arrays.fill(this.calledAt, -1);
    }

    static MothChainEntity cast(MothWitchEntity witch, LivingEntity foe) {
        MothChainEntity chain = new MothChainEntity(MothEntities.CHAIN.get(), witch.level());
        chain.witch = witch;
        chain.bound = foe;
        chain.power = witch.chainPower();
        chain.entityData.set(HOST, foe.getId());
        chain.entityData.set(WITCH, witch.getId());
        chain.entityData.set(END_AT, LATCH_TICKS + (int) Math.round(MothConfig.CHAIN_SECONDS.get() * 20.0D));
        Vec3 way = foe.position().subtract(witch.position());
        chain.moveTo(foe.getX(), foe.getY(), foe.getZ(), (float) Math.toDegrees(Math.atan2(way.z, way.x)) - 90.0F, 0.0F);
        witch.level().addFreshEntity(chain);
        chain.playSound(HeroSounds.MOTH_CHAIN.get(), 1.3F, 1.0F);
        return chain;
    }

    /** 나방이 이 적을 맞혔습니다. 사슬에 묶여 있으면 사슬이 하나 더 옵니다. */
    static void echo(LivingEntity foe) {
        MothChainEntity chain = BOUND.get(foe);
        if (chain == null || chain.done || chain.isRemoved() || !foe.isAlive()) return;
        chain.coming.add(chain.tickCount + STRIKE_DELAY);
        chain.entityData.set(STRIKES, chain.strikes() + 1);
        chain.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.0F + Math.min(chain.strikes(), 10) * 0.08F);
    }

    static boolean isBound(LivingEntity foe) {
        MothChainEntity chain = BOUND.get(foe);
        return chain != null && !chain.done && !chain.isRemoved();
    }

    @Nullable
    LivingEntity bound() { return this.done || this.isRemoved() ? null : this.bound; }
    /** 묶인 몸과 사슬을 쥔 마녀. 화면 쪽에서도 씁니다. */
    @Nullable
    public Entity host() { return this.level().getEntity(this.entityData.get(HOST)); }
    @Nullable
    public Entity holder() { return this.level().getEntity(this.entityData.get(WITCH)); }
    public int strikes() { return this.entityData.get(STRIKES); }
    public int endAt() { return this.entityData.get(END_AT); }
    public int calledAt(int slot) { return this.calledAt[slot]; }
    /** 잡아당기기까지 남은 틱 */
    int left() { return endAt() - this.tickCount; }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!STRIKES.equals(key) || !this.level().isClientSide || this.calledAt == null) return;
        for (; this.seen < strikes(); this.seen++) this.calledAt[this.seen % SLOTS] = this.tickCount;
    }

    @Override
    public void tick() {
        super.tick();
        Entity host = host();
        if (host != null && this.tickCount <= endAt()) this.setPos(host.position());
        if (!(this.level() instanceof ServerLevel server)) return;
        if (this.done) {
            if (this.tickCount >= endAt() + FADE_TICKS) this.discard();
            return;
        }
        if (this.bound == null || !this.bound.isAlive() || this.witch == null || !this.witch.isAlive()) {
            finish();
            return;
        }
        if (this.tickCount == LATCH_TICKS) latch(server);
        if (this.tickCount >= LATCH_TICKS) hold();
        while (!this.coming.isEmpty() && this.coming.peek() <= this.tickCount && this.bound.isAlive()) {
            this.coming.poll();
            strike(server, MothConfig.CHAIN_ECHO_DAMAGE.get() * this.power);
        }
        if (this.tickCount >= endAt()) pull(server);
    }

    private void latch(ServerLevel server) {
        BOUND.put(this.bound, this);
        strike(server, MothConfig.CHAIN_DAMAGE.get() * this.power);
    }

    private void strike(ServerLevel server, double damage) {
        Vec3 speed = this.bound.getDeltaMovement();
        Foes.hurt(this.bound, this, this.witch, damage);
        this.bound.setDeltaMovement(speed);
        MothDust.burst(server, MothShotEntity.chest(this.bound), 18, 0.3D);
        this.playSound(HeroSounds.MOTH_CHAIN_HIT.get(), 1.3F, 0.92F + this.random.nextFloat() * 0.16F);
    }

    /** 묶인 적은 걷지도 때리지도 못합니다. 보스는 느려지기만 합니다. */
    private void hold() {
        if (Foes.isBoss(this.bound)) {
            if (this.tickCount % 5 == 0) this.bound.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 12, 1, false, false));
            return;
        }
        Foes.hold(this.bound);
        // 나방에 맞아도 밀려나지 않습니다
        this.bound.setDeltaMovement(0.0D, Math.min(this.bound.getDeltaMovement().y, 0.0D), 0.0D);
    }

    /** 꽂힌 사슬이 많을수록 더 아프게 잡아당깁니다. */
    private void pull(ServerLevel server) {
        double damage = MothConfig.CHAIN_PULL_DAMAGE.get() * this.power * strikes();
        finish();
        MothDust.burst(server, MothShotEntity.chest(this.bound), 60, 0.6D);
        this.playSound(HeroSounds.MOTH_CHAIN_HIT.get(), 1.8F, 0.75F);
        this.playSound(SoundEvents.AMETHYST_CLUSTER_BREAK, 1.8F, 0.8F);
        Foes.hurt(this.bound, this, this.witch, damage);
    }

    private void finish() {
        this.done = true;
        this.entityData.set(END_AT, this.tickCount);
        if (this.bound != null) BOUND.remove(this.bound, this);
    }

    @Override public void remove(RemovalReason reason) {
        super.remove(reason);
        if (this.bound != null) BOUND.remove(this.bound, this);
    }

    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 80.0D * 80.0D; }
    @Override public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(12.0D, 6.0D, 12.0D); }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(HOST, -1);
        this.entityData.define(WITCH, -1);
        this.entityData.define(STRIKES, 0);
        this.entityData.define(END_AT, 100000);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
}
