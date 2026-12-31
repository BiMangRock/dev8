package changmin.changmin_villager_turret.rewards;

import net.minecraftforge.registries.ForgeRegistries;
import changmin.changmin_villager_turret.guide.TurretAdvancements;
import changmin.changmin_villager_turret.api.BannerPower;
import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import changmin.changmin_villager_turret.roulette.reward.Payday;
import net.minecraft.core.BlockPos;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 언제 무엇을 주는지: 상자, 열쇠, 훈장, 깃발, 보스 전리품, 미니 동상, 황금 왕좌 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class WaveRewards {

    /** 미니 동상을 이미 준 터렛. 회수했다가 다시 놓아도 남습니다. */
    private static final String STATUE_GIVEN = "cvt_rewards_mini_statue";
    private static final double NEAR = 64.0D;
    private static final int LAST_STAGE = 5;

    private WaveRewards() {}

    // ───────────────────── 웨이브 ─────────────────────

    @SubscribeEvent
    public static void onWaveEnded(WaveEvent.Ended event) {
        if (!event.cleared()) return;
        AbstractResourceVillagerEntity villager = event.villager();
        ServerLevel level = event.level();

        UUID owner = TurretOwnership.getOwner(villager);
        ServerPlayer player = owner == null ? nearest(level, villager) : level.getServer().getPlayerList().getPlayer(owner);

        double multiplier = 1.0D + Math.min(RewardsConfig.STREAK_BONUS_MAX.get(), RewardsConfig.STREAK_BONUS.get() * Math.max(0, event.streak() - 1));
        if (event.golden()) multiplier *= RewardsConfig.GOLDEN_WAVE_MULTIPLIER.get();

        BlockPos base = villager.blockPosition();
        multiplier *= 1.0D + BannerPower.rewardBonus(level, base);
        multiplier *= changmin.changmin_villager_turret.dare.vow.Vows.multiplier(villager);

        RewardChestEntity chest = RewardChestEntity.create(level, ChestTier.forStage(event.stage()), owner, multiplier, BannerPower.luck(level, base));
        Payday.bless(villager, chest);
        place(chest, villager, player);

        List<ItemStack> extras = new ArrayList<>();
        if (event.flawless()) extras.add(new ItemStack(RewardsModule.GOLDEN_KEY.get()));
        if (event.early()) extras.add(new ItemStack(RewardsModule.COURAGE_MEDAL.get()));
        UUID winner = owner != null ? owner : player != null ? player.getUUID() : null;
        if (winner != null) {
            int clears = RewardProgress.get(level).addClear(winner);
            if (clears == 1) extras.add(new ItemStack(RewardsModule.VICTORY_FLAGS.get(0).get()));
            if (player != null) upgradeFlags(player, VictoryFlagBlock.stageFor(clears));
        }

        boolean near = player != null && player.level() == level && player.distanceToSqr(villager) <= NEAR * NEAR;
        for (ItemStack stack : extras) {
            if (near) RewardLoot.give(player, stack);
            else chest.addExtra(stack); // 멀리 있거나 나가 있으면 상자를 열 때 받음
        }
        level.addFreshEntity(chest);

        if (near) {
            player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.rewards.chest.dropped", chest.getName())
                    .withStyle(ChatFormatting.GOLD), true);
        }
    }

    /** 주민 옆, 사람이 있는 쪽 땅에 놓습니다. */
    private static void place(RewardChestEntity chest, AbstractResourceVillagerEntity villager, @Nullable Player player) {
        Vec3 to = player == null ? Vec3.directionFromRotation(0.0F, villager.yBodyRot) : player.position().subtract(villager.position());
        Direction side = Direction.getNearest(to.x, 0.0D, to.z);
        if (side.getAxis().isVertical()) side = Direction.SOUTH;
        for (Direction direction : List.of(side, side.getClockWise(), side.getCounterClockWise(), side.getOpposite())) {
            chest.moveTo(villager.getX() + direction.getStepX() * 2.0D, villager.getY() + 0.1D, villager.getZ() + direction.getStepZ() * 2.0D, direction.toYRot(), 0.0F);
            if (chest.level().noCollision(chest)) return;
        }
        chest.moveTo(villager.getX(), villager.getY(), villager.getZ(), side.toYRot(), 0.0F);
    }

    @Nullable
    private static ServerPlayer nearest(ServerLevel level, LivingEntity villager) {
        return level.getNearestPlayer(villager, NEAR) instanceof ServerPlayer player ? player : null;
    }

    /** 가지고 있는 깃발을 깬 횟수에 맞는 모습으로 바꿉니다. 세워 둔 깃발은 스스로 바뀝니다. */
    private static void upgradeFlags(ServerPlayer player, int stage) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof PropBlockItem item && item.getBlock() instanceof VictoryFlagBlock flag && flag.stage() < stage) {
                inventory.setItem(i, new ItemStack(RewardsModule.VICTORY_FLAGS.get(stage - 1).get(), stack.getCount()));
            }
        }
    }

    // ───────────────────── 보스 전리품 ─────────────────────

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide) return;
        if (dead instanceof ZombieBossEntity) {
            drop(event, RewardsModule.BOSS_HORN.get());
            if (dead.getRandom().nextDouble() < RewardsConfig.BOSS_HELMET_DROP.get()) drop(event, StatueKind.BOSS_HELMET.item());
        } else if (dead instanceof ApostleOfTheEndEntity) {
            drop(event, RewardsModule.APOSTLE_CROWN.get());
        } else if (TreasureZombies.isTreasure(dead)) {
            event.getDrops().clear();
            drop(event, RewardsModule.TREASURE_SACK.get());
            TurretAdvancements.awardNearby(dead, TurretAdvancements.TREASURE_HUNTER);
        }
    }

    private static void drop(LivingDropsEvent event, ItemLike item) {
        LivingEntity dead = event.getEntity();
        ItemEntity entity = new ItemEntity(dead.level(), dead.getX(), dead.getY() + 0.5D, dead.getZ(), new ItemStack(item));
        entity.setDefaultPickUpDelay();
        event.getDrops().add(entity);
    }

    // ───────────────────── 끝까지 키운 터렛의 미니 동상 ─────────────────────

    @SubscribeEvent
    public static void onTurretTick(LivingEvent.LivingTickEvent event) {
        LivingEntity turret = event.getEntity();
        if (turret.level().isClientSide || turret.tickCount % 100 != 0 || !TurretOwnership.isOwnable(turret)) return;
        RegistryObject<?> statue = RewardsModule.MINI_STATUES.get(ForgeRegistries.ENTITY_TYPES.getKey(turret.getType()).getPath());
        if (statue == null || !isFullyGrown(turret)) return;
        CompoundTag data = turret.getPersistentData();
        if (data.getBoolean(STATUE_GIVEN)) return;

        UUID owner = TurretOwnership.getOwner(turret);
        ServerLevel level = (ServerLevel) turret.level();
        ServerPlayer player = owner == null ? nearest(level, turret) : level.getServer().getPlayerList().getPlayer(owner);
        if (player == null) return; // 주인이 들어오면 줌
        data.putBoolean(STATUE_GIVEN, true);
        ItemStack stack = new ItemStack((ItemLike) statue.get());
        player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.rewards.mini_statue", turret.getType().getDescription(), stack.getHoverName())
                .withStyle(ChatFormatting.GOLD), false);
        RewardLoot.give(player, stack);
    }

    private static boolean isFullyGrown(LivingEntity turret) {
        if (turret instanceof AbstractResourceVillagerEntity villager) return villager.getTurretLevel() >= LAST_STAGE;
        return turret instanceof AbstractTurretEntity t && t.getTurretLevel() >= RewardsConfig.MINI_STATUE_LEVEL.get();
    }

    // ───────────────────── 조각상 여덟 개를 모으면 황금 왕좌 ─────────────────────

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER || event.player.tickCount % 40 != 0) return;
        if (!(event.player instanceof ServerPlayer player) || player.isCreative()) return;
        int statues = 0;
        for (ItemStack stack : player.getInventory().items) {
            StatueKind kind = StatueKind.of(stack);
            if (kind != null) statues |= 1 << kind.ordinal();
        }
        if (statues == 0 || !RewardProgress.get(player.serverLevel()).collect(player.getUUID(), statues)) return;
        player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.rewards.throne.earned").withStyle(ChatFormatting.GOLD), false);
        RewardLoot.give(player, new ItemStack(RewardsModule.GOLDEN_THRONE.get()));
    }
}
