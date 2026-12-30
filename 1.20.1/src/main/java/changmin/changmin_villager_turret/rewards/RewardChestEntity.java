package changmin.changmin_villager_turret.rewards;

import net.minecraft.tags.DamageTypeTags;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.rewards.client.RewardScreens;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 웨이브를 깨면 떨어지는 보상 상자. 열면 셋 중 하나를 고릅니다. 악마의 룰렛이 넷으로 늘리거나 다시 뽑게 하기도 합니다.
 *
 * 고르기, 열쇠, 훈장은 모두 서버가 확인합니다. 내용과 고른 칸은 상자에 저장되어서
 * 껐다 켜도 내용이 바뀌지 않고, 고른 칸을 다시 받을 수 없습니다.
 */
public class RewardChestEntity extends Entity {

    public enum State { DROPPING, CLOSED, OPEN, DONE }

    /** 룰렛으로 한 칸이 늘었을 때의 칸 수 */
    private static final int MOST_GIFTS = 4;
    private static final int GIFTS = 3;
    private static final int DROP_TICKS = 22;
    private static final int CLOSE_TICKS = 36;
    private static final double REACH_SQR = 8.0D * 8.0D;

    private static final EntityDataAccessor<Integer> TIER = SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TAKEN = SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PICKS = SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> KEY_USED = SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> OWNER = SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Integer> COUNT = SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.INT);
    /** 마음에 안 들 때 통째로 다시 뽑을 수 있는 횟수 */
    private static final EntityDataAccessor<Integer> REDRAWS = SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.INT);
    private static final List<EntityDataAccessor<ItemStack>> GIFT = List.of(
            SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.ITEM_STACK),
            SynchedEntityData.defineId(RewardChestEntity.class, EntityDataSerializers.ITEM_STACK));

    /** 이어서 깬 보너스 */
    private double multiplier = 1.0D;
    /** 악마의 룰렛: 에메랄드에만 곱하는 수 */
    private double emeralds = 1.0D;
    /** 평범한 보상이 드문 보상으로 바뀔 확률 */
    private double luck;
    /** 주인이 없을 때 떨어진 열쇠, 훈장, 깃발. 상자를 열 때 함께 줍니다. */
    private final List<ItemStack> extras = new ArrayList<>();
    /** 지금 상태가 된 때 (tickCount) */
    private int stateSince;

    public RewardChestEntity(EntityType<? extends RewardChestEntity> type, Level level) {
        super(type, level);
    }

    static RewardChestEntity create(ServerLevel level, ChestTier tier, @Nullable UUID owner, double multiplier, double luck) {
        RewardChestEntity chest = new RewardChestEntity(RewardsModule.REWARD_CHEST.get(), level);
        chest.entityData.set(TIER, tier.ordinal());
        chest.entityData.set(OWNER, Optional.ofNullable(owner));
        chest.multiplier = multiplier;
        chest.luck = luck;
        return chest;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(TIER, 0);
        this.entityData.define(STATE, State.DROPPING.ordinal());
        this.entityData.define(TAKEN, 0);
        this.entityData.define(PICKS, 1);
        this.entityData.define(KEY_USED, false);
        this.entityData.define(OWNER, Optional.empty());
        this.entityData.define(COUNT, GIFTS);
        this.entityData.define(REDRAWS, 0);
        GIFT.forEach(gift -> this.entityData.define(gift, ItemStack.EMPTY));
    }

    // ───────────────────── 조회 ─────────────────────

    public ChestTier tier() { return ChestTier.byId(this.entityData.get(TIER)); }
    public State state() { return State.values()[this.entityData.get(STATE)]; }
    public ItemStack gift(int index) { return this.entityData.get(GIFT.get(index)); }
    public boolean isTaken(int index) { return (this.entityData.get(TAKEN) & 1 << index) != 0; }
    public int picksLeft() { return this.entityData.get(PICKS); }
    public boolean isKeyUsed() { return this.entityData.get(KEY_USED); }
    public float stateSeconds(float partialTick) { return Math.max(0.0F, this.tickCount - this.stateSince + partialTick) / 20.0F; }

    /** 칸의 수 */
    public int gifts() { return this.entityData.get(COUNT); }
    public int redrawsLeft() { return this.entityData.get(REDRAWS); }

    private int giftsLeft() {
        return this.gifts() - Integer.bitCount(this.entityData.get(TAKEN));
    }

    public boolean canOpen(Player player) {
        Optional<UUID> owner = this.entityData.get(OWNER);
        return owner.isEmpty() || owner.get().equals(player.getUUID()) || player.hasPermissions(2);
    }

    /** 열쇠를 써도 되는지 (아이템을 가졌는지는 따로 확인) */
    public boolean canUseKey() {
        return this.state() == State.OPEN && !this.isKeyUsed() && this.giftsLeft() > this.picksLeft();
    }

    public boolean canUpgrade() {
        return this.state() == State.CLOSED && !this.tier().isBest();
    }

    /** 아직 아무것도 고르지 않았을 때만 */
    public boolean canRedraw() {
        return this.state() == State.OPEN && this.redrawsLeft() > 0 && this.entityData.get(TAKEN) == 0;
    }

    /**
     * 악마의 룰렛에서 나온 혜택. 닫혀 있을 때만 부릅니다.
     *
     * @param tiers   오를 등급
     * @param wider   칸이 넷인지
     * @param redraws 다시 뽑을 수 있는 횟수
     * @param picks   더 고를 수 있는 개수
     * @param emeralds 에메랄드가 나온 칸의 개수에 곱하는 수
     */
    public void bless(int tiers, boolean wider, int redraws, int picks, double emeralds) {
        this.entityData.set(TIER, ChestTier.byId(this.entityData.get(TIER) + tiers).ordinal());
        if (wider) this.entityData.set(COUNT, MOST_GIFTS);
        this.emeralds = emeralds;
        this.entityData.set(REDRAWS, redraws);
        this.entityData.set(PICKS, Math.min(this.gifts(), this.picksLeft() + picks));
    }

    void addExtra(ItemStack stack) {
        this.extras.add(stack);
    }

    // ───────────────────── 고르기 (서버) ─────────────────────

    /** 창에서 누른 단추. 화면이 보낸 값은 믿지 않고 여기서 모두 다시 확인합니다. */
    void act(ServerPlayer player, RewardsNetwork.ChestAction action, int index) {
        if (!this.isAlive() || player.isSpectator() || player.level() != this.level()
                || player.distanceToSqr(this) > REACH_SQR || !this.canOpen(player)) return;
        switch (action) {
            case OPEN -> this.open(player);
            case UPGRADE -> this.upgrade(player);
            case USE_KEY -> this.useKey(player);
            case PICK -> this.pick(player, index);
            case REDRAW -> this.redraw();
        }
    }

    private void open(ServerPlayer player) {
        if (this.state() != State.CLOSED) return;
        this.fill();
        this.setState(State.OPEN);
        this.extras.forEach(stack -> RewardLoot.give(player, stack));
        this.extras.clear();
        this.sound(SoundEvents.CHEST_OPEN, 0.9F);
        this.sound(SoundEvents.PLAYER_LEVELUP, 1.4F);
    }

    private void fill() {
        List<ItemStack> gifts = RewardLoot.roll(this.tier(), this.gifts(), this.multiplier, this.luck, this.random);
        for (int i = 0; i < gifts.size(); i++) {
            ItemStack gift = gifts.get(i);
            if (gift.is(Items.EMERALD)) gift.setCount(Math.min(gift.getMaxStackSize(), RewardLoot.randomRound(gift.getCount() * this.emeralds, this.random)));
            this.entityData.set(GIFT.get(i), gift);
        }
    }

    private void redraw() {
        if (!this.canRedraw()) return;
        this.entityData.set(REDRAWS, this.redrawsLeft() - 1);
        this.fill();
        this.sound(SoundEvents.ENCHANTMENT_TABLE_USE, 1.3F);
        this.sparkle(ParticleTypes.ENCHANT, 40);
    }

    private void upgrade(ServerPlayer player) {
        if (!this.canUpgrade() || !take(player, RewardsModule.COURAGE_MEDAL.get(), RewardsConfig.medalsPerUpgrade())) return;
        this.entityData.set(TIER, this.tier().next().ordinal());
        this.sound(SoundEvents.ANVIL_USE, 1.6F);
        this.sparkle(ParticleTypes.TOTEM_OF_UNDYING, 40);
    }

    private void useKey(ServerPlayer player) {
        if (!this.canUseKey() || !take(player, RewardsModule.GOLDEN_KEY.get(), 1)) return;
        this.entityData.set(KEY_USED, true);
        this.entityData.set(PICKS, this.picksLeft() + 1);
        this.sound(SoundEvents.CHAIN_PLACE, 1.5F);
    }

    private void pick(ServerPlayer player, int index) {
        if (this.state() != State.OPEN || index < 0 || index >= this.gifts() || this.isTaken(index) || this.picksLeft() <= 0) return;
        this.entityData.set(TAKEN, this.entityData.get(TAKEN) | 1 << index); // 주기 전에 먼저 적어 둠
        this.entityData.set(PICKS, this.picksLeft() - 1);
        ItemStack gift = this.gift(index).copy();
        Component message = TurretTradeUtil.tr("changmin_villager_turret.rewards.chest.got", gift.getHoverName(), gift.getCount());
        RewardLoot.give(player, gift);
        player.displayClientMessage(message, true);
        this.sound(SoundEvents.ITEM_PICKUP, 0.8F);
        if (this.picksLeft() <= 0) {
            this.setState(State.DONE);
            this.sound(SoundEvents.CHEST_CLOSE, 0.9F);
        }
    }

    /** 가진 개수가 모자라면 아무것도 빼지 않고 false. 크리에이티브는 빼지 않습니다. */
    static boolean take(Player player, Item item, int count) {
        if (player.getAbilities().instabuild) return true;
        if (player.getInventory().countItem(item) < count) return false;
        player.getInventory().clearOrCountMatchingItems(stack -> stack.is(item), count, player.inventoryMenu.getCraftSlots());
        return true;
    }

    // ───────────────────── 움직임 ─────────────────────

    private void setState(State state) {
        this.entityData.set(STATE, state.ordinal());
        this.stateSince = this.tickCount;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key) && this.level().isClientSide) this.stateSince = this.tickCount;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.isNoGravity()) this.setDeltaMovement(this.getDeltaMovement().add(0.0D, -0.04D, 0.0D));
        this.move(MoverType.SELF, this.getDeltaMovement());
        this.setDeltaMovement(this.onGround() ? this.getDeltaMovement().multiply(0.5D, 0.0D, 0.5D) : this.getDeltaMovement().scale(0.98D));
        if (this.level().isClientSide) return;

        int ticks = this.tickCount - this.stateSince;
        if (this.state() == State.DROPPING && ticks >= DROP_TICKS) {
            this.setState(State.CLOSED);
            this.sound(SoundEvents.CHEST_LOCKED, 0.7F);
        } else if (this.state() == State.DONE && ticks >= CLOSE_TICKS) {
            this.sparkle(ParticleTypes.POOF, 20);
            this.discard();
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (!this.canOpen(player)) {
            if (!this.level().isClientSide) {
                player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.rewards.chest.not_owner").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        if (this.level().isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RewardScreens.openChest(this));
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    private void sound(SoundEvent sound, float pitch) {
        this.level().playSound(null, this.blockPosition(), sound, SoundSource.BLOCKS, 0.8F, pitch);
    }

    private void sparkle(net.minecraft.core.particles.ParticleOptions particle, int count) {
        if (this.level() instanceof ServerLevel server) {
            server.sendParticles(particle, this.getX(), this.getY() + 0.6D, this.getZ(), count, 0.5D, 0.4D, 0.5D, 0.08D);
        }
    }

    @Override
    protected Component getTypeName() {
        return Component.translatable("changmin_villager_turret.rewards." + this.tier().model());
    }

    /** 크리에이티브 플레이어가 때릴 때만 치울 수 있습니다. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || !(source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || source.getEntity() instanceof Player player && player.isCreative())) return false;
        this.discard();
        return true;
    }

    @Override public boolean isPickable() { return true; }
    @Override public boolean isAttackable() { return true; }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.NONE; }

    /** 떠 있는 선물까지 보이게 합니다. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(1.5D, 2.0D, 1.5D);
    }

    // ───────────────────── 저장 ─────────────────────

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Tier", this.entityData.get(TIER));
        tag.putInt("State", this.entityData.get(STATE));
        tag.putInt("Taken", this.entityData.get(TAKEN));
        tag.putInt("Picks", this.picksLeft());
        tag.putBoolean("KeyUsed", this.isKeyUsed());
        tag.putInt("Count", this.gifts());
        tag.putInt("Redraws", this.redrawsLeft());
        tag.putDouble("Multiplier", this.multiplier);
        tag.putDouble("Emeralds", this.emeralds);
        tag.putDouble("Luck", this.luck);
        this.entityData.get(OWNER).ifPresent(id -> tag.putUUID("Owner", id));
        ListTag gifts = new ListTag();
        for (int i = 0; i < this.gifts(); i++) gifts.add(this.gift(i).save(new CompoundTag()));
        tag.put("Gifts", gifts);
        ListTag extraList = new ListTag();
        this.extras.forEach(stack -> extraList.add(stack.save(new CompoundTag())));
        tag.put("Extras", extraList);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(TIER, tag.getInt("Tier"));
        this.entityData.set(STATE, Math.max(0, Math.min(State.values().length - 1, tag.getInt("State"))));
        this.entityData.set(TAKEN, tag.getInt("Taken"));
        this.entityData.set(PICKS, tag.contains("Picks") ? tag.getInt("Picks") : 1);
        this.entityData.set(KEY_USED, tag.getBoolean("KeyUsed"));
        this.entityData.set(COUNT, tag.contains("Count") ? Math.max(GIFTS, Math.min(MOST_GIFTS, tag.getInt("Count"))) : GIFTS);
        this.entityData.set(REDRAWS, tag.getInt("Redraws"));
        this.multiplier = tag.contains("Multiplier") ? tag.getDouble("Multiplier") : 1.0D;
        this.emeralds = tag.contains("Emeralds") ? tag.getDouble("Emeralds") : 1.0D;
        this.luck = tag.getDouble("Luck");
        this.entityData.set(OWNER, tag.hasUUID("Owner") ? Optional.of(tag.getUUID("Owner")) : Optional.empty());
        ListTag gifts = tag.getList("Gifts", Tag.TAG_COMPOUND);
        for (int i = 0; i < this.gifts(); i++) this.entityData.set(GIFT.get(i), ItemStack.of(gifts.getCompound(i)));
        this.extras.clear();
        ListTag extraList = tag.getList("Extras", Tag.TAG_COMPOUND);
        for (int i = 0; i < extraList.size(); i++) this.extras.add(ItemStack.of(extraList.getCompound(i)));
        this.stateSince = this.tickCount;
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
