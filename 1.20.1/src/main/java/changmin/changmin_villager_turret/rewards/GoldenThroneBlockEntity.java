package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.roulette.Records;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 황금 비의 진행. 떨어지는 금화는 화면에서만 그리고, 받을 물건은 시작할 때 정해서 저장해 둡니다.
 * 그래서 도중에 나가거나 껐다 켜도 돌아오면 받을 수 있고, 두 번 받을 수는 없습니다.
 */
public class GoldenThroneBlockEntity extends PropBlockEntity {

    /** 떨어진 보상이 앉은 사람에게 다 모이는 때 */
    private static final int GIVE_TICKS = 250;
    /** 왕좌가 해를 달로 바꾸고 쉬는 모습이 되는 때 */
    private static final int END_TICKS = 284;
    private static final long DAY = 24000L;
    private static final long NEVER = Long.MIN_VALUE;
    private static final double GIVE_RANGE = 32.0D;

    private long usedDay = NEVER;
    /** 비가 시작된 때(게임 시간). 내리지 않으면 NEVER */
    private long rainStart = NEVER;
    private final List<ItemStack> rewards = new ArrayList<>();
    @Nullable
    private UUID receiver;
    /** 화면에서 마지막에 내려오는 큰 보물 */
    private ItemStack treasure = ItemStack.EMPTY;
    /** 화면: 지난번에 그린 모습이 쉬는 모습이었는지 */
    private boolean wasResting;

    public GoldenThroneBlockEntity(BlockPos pos, BlockState state) {
        super(RewardsModule.THRONE_ENTITY.get(), pos, state);
    }

    private static long day(Level level) {
        return Math.floorDiv(level.getDayTime(), DAY);
    }

    // ───────────────────── 화면에서 읽는 것 ─────────────────────

    public boolean isResting() {
        return this.level != null && this.usedDay == day(this.level) && !this.isRaining();
    }

    public boolean isRaining() {
        return this.level != null && this.rainStart != NEVER && this.level.getGameTime() - this.rainStart < END_TICKS;
    }

    /** 비가 시작되고 지난 시간(초) */
    public float rainSeconds(float partialTick) {
        return this.level == null ? 0.0F : (this.level.getGameTime() - this.rainStart + partialTick) / 20.0F;
    }

    public long rainSeed() {
        return this.rainStart;
    }

    public ItemStack treasure() {
        return this.treasure;
    }

    @Override
    public String baseClip() {
        return this.isResting() ? "rest" : "idle";
    }

    // ───────────────────── 시작 ─────────────────────

    /** 누가 앉았을 때 (서버) */
    void begin(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (this.isRaining()) return;
        if (!this.rewards.isEmpty()) return; // 지난번 보상을 아직 받지 않은 사람이 있음
        long today = day(level);
        RewardProgress progress = RewardProgress.get(level);
        boolean used = this.usedDay == today || progress.usedThroneOn(player.getUUID(), today);
        if (used && !Records.get(level).use(player.getUUID(), Records.Perk.THRONE, level.getGameTime())) {
            player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.rewards.throne.tomorrow").withStyle(ChatFormatting.YELLOW), true);
            return;
        }
        this.usedDay = today;
        progress.useThrone(player.getUUID(), today);
        this.receiver = player.getUUID();
        this.treasure = RewardLoot.pick(RewardsConfig.THRONE_TREASURES.get(), level.random);
        this.addReward(Items.GOLD_NUGGET, RewardsConfig.THRONE_NUGGETS.get());
        this.addReward(Items.EMERALD, RewardsConfig.THRONE_EMERALDS.get());
        this.addReward(RewardsModule.UNIVERSAL_TOKEN_LOW.get(), RewardsConfig.THRONE_TOKENS.get());
        this.rewards.add(this.treasure.copy());
        this.rainStart = level.getGameTime();
        this.sync();
        this.sound(SoundEvents.BEACON_ACTIVATE, 1.0F, 1.3F);
    }

    private void addReward(Item item, int count) {
        for (int left = count; left > 0; left -= item.getMaxStackSize()) {
            this.rewards.add(new ItemStack(item, Math.min(left, item.getMaxStackSize())));
        }
    }

    // ───────────────────── 매 틱 ─────────────────────

    static void tick(Level level, BlockPos pos, BlockState state, GoldenThroneBlockEntity throne) {
        if (level.isClientSide) {
            boolean resting = throne.isResting();
            if (throne.wasResting && !resting && !throne.isRaining()) throne.playLocally("wake");
            throne.wasResting = resting;
            return;
        }
        if (throne.rewards.isEmpty()) return;
        long elapsed = level.getGameTime() - throne.rainStart;
        if (elapsed >= 16 && elapsed < 160 && elapsed % 4 == 0) {
            throne.sound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 0.9F + level.random.nextFloat() * 0.8F);
        }
        if (elapsed >= GIVE_TICKS && elapsed % 10 == 0) throne.giveRewards((ServerLevel) level);
    }

    /** 받을 사람이 근처에 있을 때만 줍니다. 나갔으면 돌아올 때까지 왕좌가 가지고 있습니다. */
    private void giveRewards(ServerLevel level) {
        if (this.receiver == null) {
            this.dropRewards();
            return;
        }
        if (!(level.getPlayerByUUID(this.receiver) instanceof ServerPlayer player) || !player.isAlive()
                || player.distanceToSqr(this.worldPosition.getX() + 0.5D, this.worldPosition.getY(), this.worldPosition.getZ() + 0.5D) > GIVE_RANGE * GIVE_RANGE) return;
        List<ItemStack> stacks = List.copyOf(this.rewards);
        this.rewards.clear(); // 주기 전에 먼저 비움
        this.receiver = null;
        this.setChanged();
        stacks.forEach(stack -> RewardLoot.give(player, stack));
        player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.rewards.throne.got", this.treasure.getHoverName(), this.treasure.getCount())
                .withStyle(ChatFormatting.GOLD), true);
        this.sound(SoundEvents.PLAYER_LEVELUP, 1.0F, 1.2F);
    }

    /** 왕좌를 부수면 남은 보상을 떨어뜨립니다. */
    void dropRewards() {
        if (this.level == null) return;
        this.rewards.forEach(stack -> Block.popResource(this.level, this.worldPosition, stack));
        this.rewards.clear();
        this.receiver = null;
        this.setChanged();
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        if (this.level != null) this.level.playSound(null, this.worldPosition, sound, SoundSource.BLOCKS, volume, pitch);
    }

    /** 구름과 떨어지는 금화까지 덮는 크기. INFINITE_EXTENT_AABB는 보는 방향에 따라 아예 안 그려져서 쓰지 않습니다. */
    @Override
    public AABB getRenderBoundingBox() {
        return this.isRaining() ? new AABB(this.worldPosition).inflate(10.0D) : super.getRenderBoundingBox();
    }

    // ───────────────────── 저장과 동기화 ─────────────────────

    private void sync() {
        this.setChanged();
        if (this.level != null) this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), Block.UPDATE_CLIENTS);
    }

    private void writeShared(CompoundTag tag) {
        tag.putLong("UsedDay", this.usedDay);
        tag.putLong("RainStart", this.rainStart);
        tag.put("Treasure", this.treasure.save(new CompoundTag()));
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        this.writeShared(tag);
        ListTag list = new ListTag();
        this.rewards.forEach(stack -> list.add(stack.save(new CompoundTag())));
        tag.put("Rewards", list);
        if (this.receiver != null) tag.putUUID("Receiver", this.receiver);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        this.usedDay = tag.contains("UsedDay") ? tag.getLong("UsedDay") : NEVER;
        this.rainStart = tag.contains("RainStart") ? tag.getLong("RainStart") : NEVER;
        this.treasure = ItemStack.of(tag.getCompound("Treasure"));
        this.rewards.clear();
        ListTag list = tag.getList("Rewards", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) this.rewards.add(ItemStack.of(list.getCompound(i)));
        this.receiver = tag.hasUUID("Receiver") ? tag.getUUID("Receiver") : null;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        this.writeShared(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
