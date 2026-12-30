package changmin.changmin_villager_turret.allies.gold;

import net.minecraft.tags.DamageTypeTags;
import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.ally.IAlly;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.network.NetworkHooks;

/**
 * 황금으로 굳은 몹. 정해 둔 시간이 지나거나 플레이어가 부수면 깨지면서 금이 나옵니다.
 * 굳기 전의 모습은 화면 쪽에서 본뜨고, 다시 접속했을 때를 위해 어떤 몹이었는지를 함께 저장합니다.
 * IAlly라서 터렛의 투사체는 그냥 지나갑니다.
 */
public class GoldenStatueEntity extends Entity implements IAlly, IEntityAdditionalSpawnData {

    /** 깨지는 동작 길이 2.6초 + 여유 */
    private static final int BREAK_TICKS = 56;
    private static final int SHAKE_TICKS = 40;
    private static final byte EVENT_HIT = 60;
    /** 굳은 동안의 몇 할이 지나면 금이 가는지 (5분이면 3분과 4분 30초) */
    private static final double FIRST_CRACK = 0.6D;
    private static final double SECOND_CRACK = 0.9D;

    private static final EntityDataAccessor<Byte> CRACK = SynchedEntityData.defineId(GoldenStatueEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> BROKEN = SynchedEntityData.defineId(GoldenStatueEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(GoldenStatueEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(GoldenStatueEntity.class, EntityDataSerializers.FLOAT);

    /** 본뜰 몹: 종류와 저장 내용, 걷던 자세 */
    private CompoundTag form = new CompoundTag();
    private long hardenedAt;
    private long breaksAt;
    private int hits = 0;
    private int extraGold = 0;
    private int brokenTicks = 0;

    // 화면 쪽에서만 씁니다.
    private int sourceId = -1;
    private int ageOffset = 0;
    private int hitShake = 0;

    public GoldenStatueEntity(EntityType<? extends GoldenStatueEntity> type, Level level) {
        super(type, level);
    }

    // ── 굳기 ──
    void takeForm(Mob mob, int extraGold) {
        this.extraGold = extraGold;
        this.sourceId = mob.getId();
        this.hardenedAt = mob.level().getGameTime();
        this.breaksAt = this.hardenedAt + AlliesConfig.STATUE_SECONDS.get() * 20L;
        CompoundTag nbt = mob.saveWithoutId(new CompoundTag());
        for (String heavy : new String[]{"Brain", "Attributes", "ForgeData", "ForgeCaps", "UUID", "Passengers", "ActiveEffects", "Motion", "Leash"}) nbt.remove(heavy);
        this.form.putString("Id", EntityType.getKey(mob.getType()).toString());
        this.form.put("Mob", nbt);
        this.form.putFloat("BodyYaw", mob.yBodyRot);
        this.form.putFloat("HeadYaw", mob.yHeadRot);
        this.form.putFloat("WalkPosition", mob.walkAnimation.position());
        this.form.putFloat("WalkSpeed", mob.walkAnimation.speed());
        this.entityData.set(WIDTH, mob.getBbWidth());
        this.entityData.set(HEIGHT, mob.getBbHeight());
        this.moveTo(mob.getX(), mob.getY(), mob.getZ(), mob.yBodyRot, 0.0F);
        this.setDeltaMovement(0.0D, Math.min(0.0D, mob.getDeltaMovement().y), 0.0D);
    }

    /** 플레이어의 물건을 주워 든 몹이었다면 그 물건은 바로 돌려줍니다. */
    void dropKeepsakes(Mob mob) {
        CompoundTag nbt = this.form.getCompound("Mob");
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            ListTag chances = nbt.getList(slot.getType() == EquipmentSlot.Type.HAND ? "HandDropChances" : "ArmorDropChances", Tag.TAG_FLOAT);
            if (chances.getFloat(slot.getIndex()) > 1.0F && !mob.getItemBySlot(slot).isEmpty()) this.spawnAtLocation(mob.getItemBySlot(slot).copy());
        }
    }

    public boolean isBroken() { return this.entityData.get(BROKEN); }
    public long breaksAt() { return this.breaksAt; }
    /** 0 매끈함, 1과 2 금이 감, 3 곧 깨짐 */
    public int crack() { return this.entityData.get(CRACK); }
    public CompoundTag form() { return this.form; }
    public int sourceId() { return this.sourceId; }
    public int brokenTicks() { return this.brokenTicks; }
    public int hitShake() { return this.hitShake; }
    /** 굳기 시작한 뒤 지난 틱 (화면 쪽) */
    public float goldAge(float partialTick) { return this.ageOffset + this.tickCount + partialTick; }

    // ── 매 틱 ──
    @Override
    public void tick() {
        super.tick();
        if (!this.isNoGravity()) this.setDeltaMovement(this.getDeltaMovement().add(0.0D, -0.04D, 0.0D));
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.5D, 0.98D, 0.5D));
        if (this.isBroken()) this.brokenTicks++;
        if (this.hitShake > 0) this.hitShake--;
        if (!(this.level() instanceof ServerLevel server)) return;
        if (this.isBroken()) {
            if (this.brokenTicks >= BREAK_TICKS) this.discard();
            return;
        }
        long left = this.breaksAt - server.getGameTime();
        if (left <= 0) {
            breakApart();
            return;
        }
        double passed = 1.0D - left / (double) Math.max(1L, this.breaksAt - this.hardenedAt);
        int byHits = Math.min(2, this.hits * 3 / AlliesConfig.STATUE_HITS.get());
        int crack = left <= SHAKE_TICKS ? 3 : Math.max(byHits, passed >= SECOND_CRACK ? 2 : passed >= FIRST_CRACK ? 1 : 0);
        if (crack != this.crack()) {
            this.entityData.set(CRACK, (byte) crack);
            this.playSound(SoundEvents.AMETHYST_CLUSTER_HIT, 1.0F, 0.6F + crack * 0.1F);
            flecks(server, 8);
        }
    }

    /** 깨지면서 금이 나옵니다. */
    public void breakApart() {
        if (this.isBroken() || !(this.level() instanceof ServerLevel server)) return;
        this.entityData.set(BROKEN, true);
        this.playSound(SoundEvents.AMETHYST_BLOCK_BREAK, 1.4F, 0.7F);
        this.playSound(SoundEvents.METAL_BREAK, 1.2F, 1.1F);
        flecks(server, 24);
        int gold = GoldBudget.take(server, AlliesConfig.GOLD_PER_MOB.get() + this.extraGold);
        for (int i = 0; i < gold; i++) {
            ItemEntity nugget = new ItemEntity(server, this.getX(), this.getY(0.6D), this.getZ(), new ItemStack(Items.GOLD_NUGGET));
            double angle = this.random.nextDouble() * Math.PI * 2.0D;
            nugget.setDeltaMovement(new Vec3(Math.cos(angle) * 0.07D, 0.26D, Math.sin(angle) * 0.07D));
            nugget.setDefaultPickUpDelay();
            server.addFreshEntity(nugget);
        }
    }

    private void flecks(ServerLevel server, int count) {
        server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.GOLD_BLOCK.defaultBlockState()),
                this.getX(), this.getY(0.55D), this.getZ(), count, this.getBbWidth() * 0.35D, this.getBbHeight() * 0.25D, this.getBbWidth() * 0.35D, 0.12D);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            this.discard();
            return true;
        }
        if (this.level().isClientSide || this.isBroken() || !(source.getEntity() instanceof Player player)) return false;
        this.hits++;
        this.level().broadcastEntityEvent(this, EVENT_HIT);
        this.playSound(SoundEvents.AMETHYST_BLOCK_HIT, 1.2F, 0.8F);
        flecks((ServerLevel) this.level(), 6);
        if (player.isCreative() || this.hits >= AlliesConfig.STATUE_HITS.get()) breakApart();
        return true;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_HIT) this.hitShake = 5;
        else super.handleEntityEvent(id);
    }

    @Override public boolean isPickable() { return !this.isBroken(); }
    @Override public boolean isPushable() { return false; }
    /** 이름표를 붙이지 않습니다. 남은 시간은 금이 가는 모습으로만 압니다. */
    @Override public boolean shouldShowName() { return false; }

    // ── 크기 ──
    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.fixed(this.entityData.get(WIDTH), this.entityData.get(HEIGHT));
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (WIDTH.equals(key) || HEIGHT.equals(key)) this.refreshDimensions();
    }

    // ── 저장과 전송 ──
    @Override
    protected void defineSynchedData() {
        this.entityData.define(CRACK, (byte) 0);
        this.entityData.define(BROKEN, false);
        this.entityData.define(WIDTH, 0.6F);
        this.entityData.define(HEIGHT, 1.95F);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Form", this.form);
        tag.putLong("HardenedAt", this.hardenedAt);
        tag.putLong("BreaksAt", this.breaksAt);
        tag.putInt("Hits", this.hits);
        tag.putInt("ExtraGold", this.extraGold);
        tag.putFloat("Width", this.entityData.get(WIDTH));
        tag.putFloat("Height", this.entityData.get(HEIGHT));
        tag.putBoolean("Broken", this.isBroken());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.form = tag.getCompound("Form");
        this.hardenedAt = tag.getLong("HardenedAt");
        this.breaksAt = tag.getLong("BreaksAt");
        this.hits = tag.getInt("Hits");
        this.extraGold = tag.getInt("ExtraGold");
        this.entityData.set(WIDTH, tag.getFloat("Width"));
        this.entityData.set(HEIGHT, tag.getFloat("Height"));
        this.entityData.set(BROKEN, tag.getBoolean("Broken"));
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf buffer) {
        buffer.writeVarInt(this.sourceId + 1);
        buffer.writeVarInt((int) Math.min(Integer.MAX_VALUE, this.level().getGameTime() - this.hardenedAt));
        buffer.writeNbt(this.form);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf buffer) {
        this.sourceId = buffer.readVarInt() - 1;
        this.ageOffset = buffer.readVarInt();
        CompoundTag tag = buffer.readNbt();
        this.form = tag == null ? new CompoundTag() : tag;
        StatueForms.onSpawned(this);
    }
}
