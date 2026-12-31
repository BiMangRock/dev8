package changmin.changmin_villager_turret.dare.backroom;

import net.minecraft.network.chat.TranslatableComponent;
import changmin.changmin_villager_turret.allies.AlliesItems;
import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.dare.DareConfig;
import changmin.changmin_villager_turret.dare.DareRecords;
import changmin.changmin_villager_turret.dare.Heroes;
import changmin.changmin_villager_turret.dare.abyss.AbyssRun;
import changmin.changmin_villager_turret.dare.net.DareNetwork;
import changmin.changmin_villager_turret.dare.net.DareNews;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import changmin.changmin_villager_turret.potions.PotionKind;
import changmin.changmin_villager_turret.potions.PotionsModule;
import changmin.changmin_villager_turret.registry.ModItems;
import changmin.changmin_villager_turret.rewards.RewardLoot;
import changmin.changmin_villager_turret.rewards.RewardsModule;
import changmin.changmin_villager_turret.roulette.Roulette;
import changmin.changmin_villager_turret.screens.menu.Payment;
import changmin.changmin_villager_turret.screens.shop.ShopCatalog;
import changmin.changmin_villager_turret.screens.wave.WaveDirector;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/** 악마의 뒷방 (서버): 웨이브 내기, 토큰 슬롯머신, 영웅 뽑기. 값과 확률은 모두 여기서 다시 정합니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class Backroom {

    private static final double STORE_REACH = 10.0D;
    private static final int CHECK_INTERVAL = 10;
    /** 슬롯에 넣을 수 있는 토큰의 등급: 하급과 중급 */
    public static final int GRADES = 2;
    public static final int SLOTS = 3;

    private Backroom() {}

    // ── 뒷방 창 ──

    @Nullable
    private static TurretStoreEntity store(ServerPlayer player) {
        return player.level.getEntitiesOfClass(TurretStoreEntity.class, player.getBoundingBox().inflate(STORE_REACH), LivingEntity::isAlive).stream()
                .min(Comparator.comparingDouble(one -> one.distanceToSqr(player))).orElse(null);
    }

    public static void open(ServerPlayer player) {
        if (!DareConfig.BACKROOM.get() || store(player) == null) return;
        if (player.containerMenu != player.inventoryMenu) player.closeContainer();
        send(player);
    }

    private static void send(ServerPlayer player) {
        DareRecords records = DareRecords.get((ServerLevel) player.level);
        CompoundTag news = new CompoundTag();
        news.putInt("Dry", records.dry(player.getUUID()));
        news.putInt("Pity", DareConfig.HERO_PITY.get());
        news.putIntArray("Reel", new int[]{DareConfig.REEL_JACKPOT.get(), DareConfig.REEL_GREAT.get(), DareConfig.REEL_GOOD.get()});
        news.putIntArray("Hero", new int[]{DareConfig.HERO_EGG.get(), DareConfig.HERO_TICKET.get(), DareConfig.HERO_PRIZE.get()});
        AbstractResourceVillagerEntity villager = villager(player);
        // 0 걸 수 있음, 1 자원 주민이 없음, 2 이미 싸우는 중
        news.putInt("State", villager == null ? 1 : isOpen(villager) ? 0 : 2);
        CompoundTag bet = records.bet(player.getUUID());
        if (!bet.isEmpty()) news.put("Bet", bet.copy());
        DareNetwork.tell(player, DareNews.Topic.BACKROOM, news);
    }

    private static MutableComponent text(String key, Object... args) {
        return new TranslatableComponent("changmin_villager_turret.dare.room." + key, args);
    }

    private static void refuse(ServerPlayer player, String key) {
        player.displayClientMessage(text(key).withStyle(ChatFormatting.RED), true);
        player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 0.8F, 0.7F);
        send(player);
    }

    // ── 웨이브 내기 ──

    @Nullable
    private static AbstractResourceVillagerEntity villager(ServerPlayer player) {
        return player.level.getEntitiesOfClass(AbstractResourceVillagerEntity.class, player.getBoundingBox().inflate(WaveDirector.RANGE), LivingEntity::isAlive).stream()
                .min(Comparator.comparingDouble(one -> one.distanceToSqr(player))).orElse(null);
    }

    private static boolean isOpen(AbstractResourceVillagerEntity villager) {
        return !AbyssRun.isOn(villager) && (!WaveDirector.isActive(villager) || Roulette.isHeld(villager));
    }

    public static void bet(ServerPlayer player, int kind, int stake) {
        if (!DareConfig.BACKROOM.get() || store(player) == null || kind < 0 || kind >= Bet.values().length || Arrays.stream(Bet.STAKES).noneMatch(one -> one == stake)) return;
        DareRecords records = DareRecords.get((ServerLevel) player.level);
        CompoundTag old = records.bet(player.getUUID());
        if (!old.isEmpty()) {
            // 걸어 둔 주민이 사라져서 끝날 수 없는 내기는 돌려주고 새로 겁니다
            if (((ServerLevel) player.level).getEntity(old.getUUID("Villager")) != null) {
                refuse(player, "one_bet");
                return;
            }
            if (!old.getBoolean("Fighting")) records.give(player.getUUID(), List.of(new ItemStack(Items.EMERALD, old.getInt("Stake"))));
            records.bet(player.getUUID(), null);
        }
        AbstractResourceVillagerEntity villager = villager(player);
        if (villager == null || !isOpen(villager)) {
            refuse(player, villager == null ? "no_miner" : "too_late");
            return;
        }
        Bet bet = Bet.byId(kind);
        if (bet == Bet.NO_HERO && !Heroes.near(villager, WaveDirector.RANGE).isEmpty()) {
            refuse(player, "hero_here");
            return;
        }
        if (!Payment.pay(player, List.of(new ItemStack(Items.EMERALD)), stake)) {
            refuse(player, "poor");
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Villager", villager.getUUID());
        tag.putInt("Kind", kind);
        tag.putInt("Stake", stake);
        records.bet(player.getUUID(), tag);
        player.displayClientMessage(text("bet", new TranslatableComponent("changmin_villager_turret.dare." + bet.key()), stake, bet.prize(stake)).withStyle(ChatFormatting.GOLD), false);
        player.level.playSound(null, player.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.NEUTRAL, 0.8F, 0.9F);
        tell(player, tag);
        send(player);
    }

    private static void tell(ServerPlayer player, CompoundTag bet) {
        DareNetwork.tell(player, DareNews.Topic.BET, bet);
    }

    @SubscribeEvent
    public static void onVillagerTick(LivingEvent.LivingUpdateEvent event) {
        if (event.getEntity().level.isClientSide || !(event.getEntity() instanceof AbstractResourceVillagerEntity villager) || villager.tickCount % CHECK_INTERVAL != 0) return;
        DareRecords records = DareRecords.get((ServerLevel) villager.level);
        List<UUID> players = records.betters(villager.getUUID());
        if (players.isEmpty()) return;
        boolean fighting = WaveDirector.isActive(villager) && !Roulette.isHeld(villager) && !AbyssRun.isOn(villager);
        for (UUID id : players) {
            CompoundTag bet = records.bet(id);
            if (fighting && !bet.getBoolean("Fighting")) {
                bet.putBoolean("Fighting", true);
                records.setDirty();
            }
            ServerPlayer player = villager.level.getServer().getPlayerList().getPlayer(id);
            if (player != null) tell(player, bet);
        }
        if (fighting && !Heroes.near(villager, WaveDirector.RANGE).isEmpty()) broken(villager, Bet.NO_HERO);
    }

    /** 조건이 깨졌습니다. 내기는 바로 끝납니다. */
    private static void broken(AbstractResourceVillagerEntity villager, Bet kind) {
        if (!WaveDirector.isActive(villager) || Roulette.isHeld(villager) || AbyssRun.isOn(villager)) return;
        DareRecords records = DareRecords.get((ServerLevel) villager.level);
        for (UUID id : records.betters(villager.getUUID())) if (records.bet(id).getInt("Kind") == kind.ordinal()) settle(villager, records, id, false);
    }

    private static void settle(AbstractResourceVillagerEntity villager, DareRecords records, UUID id, boolean won) {
        CompoundTag bet = records.bet(id);
        int stake = bet.getInt("Stake");
        int prize = Bet.byId(bet.getInt("Kind")).prize(stake);
        records.bet(id, null);
        ServerPlayer player = villager.level.getServer().getPlayerList().getPlayer(id);
        if (won) {
            List<ItemStack> gifts = new ArrayList<>();
            for (int left = prize; left > 0; left -= 64) gifts.add(new ItemStack(Items.EMERALD, Math.min(64, left)));
            records.give(id, gifts);
        }
        if (player == null) return;
        player.displayClientMessage((won ? text("won", prize) : text("lost", stake)).withStyle(won ? ChatFormatting.GREEN : ChatFormatting.RED), false);
        player.playNotifySound(won ? SoundEvents.PLAYER_LEVELUP : SoundEvents.WITCH_CELEBRATE, SoundSource.NEUTRAL, 0.8F, won ? 1.2F : 0.7F);
        CompoundTag news = new CompoundTag();
        news.putInt("Kind", bet.getInt("Kind"));
        news.putInt("Stake", stake);
        news.putInt("Result", won ? 1 : 2);
        tell(player, news);
    }

    @SubscribeEvent
    public static void onWaveEnded(WaveEvent.Ended event) {
        AbstractResourceVillagerEntity villager = event.villager();
        DareRecords records = DareRecords.get((net.minecraft.server.level.ServerLevel) villager.level);
        for (UUID id : records.betters(villager.getUUID())) {
            Bet kind = Bet.byId(records.bet(id).getInt("Kind"));
            ServerPlayer player = villager.level.getServer().getPlayerList().getPlayer(id);
            // 도중에 나가거나 멀리 떠나면 건 것은 잃습니다
            boolean here = player != null && player.level == villager.level && player.distanceToSqr(villager) <= WaveDirector.RANGE * WaveDirector.RANGE * 2.25D;
            boolean kept = switch (kind) {
                case LEAVE_NONE -> villager.countWaveZombies() == 0;
                case LOSE_NONE -> event.flawless();
                default -> true;
            };
            settle(villager, records, id, here && event.cleared() && kept);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof AbstractTurretEntity turret) || turret.level.isClientSide) return;
        for (AbstractResourceVillagerEntity villager : around(turret)) broken(villager, Bet.LOSE_NONE);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (event.getAmount() > 0.0F && event.getEntity() instanceof AbstractResourceVillagerEntity villager && !villager.level.isClientSide) broken(villager, Bet.KEEP_MINER);
    }

    private static List<AbstractResourceVillagerEntity> around(Entity center) {
        return center.level.getEntitiesOfClass(AbstractResourceVillagerEntity.class, center.getBoundingBox().inflate(WaveDirector.RANGE), LivingEntity::isAlive);
    }

    // ── 토큰 슬롯머신 ──

    /** 슬롯에 넣을 수 있는 토큰 묶음들 (터렛마다 하급, 중급, 상급). 만능 토큰은 들어가지 않습니다. */
    public static final List<List<Supplier<? extends Item>>> TOKENS = tokens();

    private static List<List<Supplier<? extends Item>>> tokens() {
        List<List<Supplier<? extends Item>>> tokens = new ArrayList<>();
        for (ShopCatalog.Tokens one : ShopCatalog.TOKENS) tokens.add(List.of(one.low(), one.mid(), one.high()));
        tokens.add(List.of(AlliesItems.BAT_TOKEN_LOW, AlliesItems.BAT_TOKEN_MID, AlliesItems.BAT_TOKEN_HIGH));
        return tokens;
    }

    /** 나오는 것. 순서대로 대박, 큰 것, 좋은 것, 보통 */
    public static ItemStack reward(int grade, int rank) {
        Item low = RewardsModule.UNIVERSAL_TOKEN_LOW.get(), mid = RewardsModule.UNIVERSAL_TOKEN_MID.get(), high = RewardsModule.UNIVERSAL_TOKEN_HIGH.get();
        return switch (rank) {
            case 0 -> new ItemStack(high, grade == 0 ? 1 : 3);
            case 1 -> new ItemStack(grade == 0 ? mid : high);
            case 2 -> new ItemStack(grade == 0 ? low : mid, 3);
            default -> new ItemStack(grade == 0 ? low : mid);
        };
    }

    /** @param picks 넣은 토큰 세 개의 번호를 네 자리씩 묶은 것 */
    public static void reel(ServerPlayer player, int grade, int picks) {
        if (!DareConfig.BACKROOM.get() || store(player) == null || grade < 0 || grade >= GRADES) return;
        int[] counts = new int[TOKENS.size()];
        for (int i = 0; i < SLOTS; i++) {
            int index = picks >> i * 4 & 15;
            if (index >= counts.length) return;
            counts[index]++;
        }
        List<ItemStack> cost = new ArrayList<>();
        for (int i = 0; i < counts.length; i++) if (counts[i] > 0) cost.add(new ItemStack(TOKENS.get(i).get(grade).get(), counts[i]));
        if (!Payment.pay(player, cost, 1)) {
            refuse(player, "no_tokens");
            return;
        }
        int roll = player.getRandom().nextInt(100);
        int rank = 0;
        for (int chance : new int[]{DareConfig.REEL_JACKPOT.get(), DareConfig.REEL_GREAT.get(), DareConfig.REEL_GOOD.get()}) {
            roll -= chance;
            if (roll < 0) break;
            rank++;
        }
        ItemStack prize = reward(grade, rank);
        DareRecords.get((ServerLevel) player.level).give(player.getUUID(), List.of(prize));
        CompoundTag news = new CompoundTag();
        news.putString("Kind", "Reel");
        news.putInt("Rank", rank);
        news.put("Item", prize.save(new CompoundTag()));
        DareNetwork.tell(player, DareNews.Topic.PRIZE, news);
        player.level.playSound(null, player.blockPosition(), SoundEvents.LEVER_CLICK, SoundSource.NEUTRAL, 0.8F, 0.8F);
    }

    // ── 영웅 뽑기 ──

    public static void pull(ServerPlayer player, int count) {
        if (!DareConfig.BACKROOM.get() || store(player) == null || count != 1 && count != 10) return;
        if (!Payment.pay(player, List.of(new ItemStack(ModItems.CONDENSED_EMERALD.get())), count)) {
            refuse(player, "poor");
            return;
        }
        DareRecords records = DareRecords.get((ServerLevel) player.level);
        UUID id = player.getUUID();
        List<ItemStack> gifts = new ArrayList<>();
        int[] ranks = new int[count];
        for (int i = 0; i < count; i++) {
            int dry = records.dry(id) + 1;
            int roll = player.getRandom().nextInt(100);
            int egg = DareConfig.HERO_EGG.get(), ticket = egg + DareConfig.HERO_TICKET.get(), prize = ticket + DareConfig.HERO_PRIZE.get();
            ranks[i] = dry >= DareConfig.HERO_PITY.get() || roll < egg ? 0 : roll < ticket ? 1 : roll < prize ? 2 : 3;
            records.dry(id, ranks[i] == 0 ? 0 : dry);
            gifts.add(draw(player, ranks[i]));
        }
        records.give(id, gifts);
        CompoundTag news = new CompoundTag();
        news.putString("Kind", "Pull");
        news.putIntArray("Ranks", ranks);
        news.putInt("Dry", records.dry(id));
        ListTag items = new ListTag();
        gifts.forEach(gift -> items.add(gift.save(new CompoundTag())));
        news.put("Items", items);
        DareNetwork.tell(player, DareNews.Topic.PRIZE, news);
        for (int i = 0; i < count; i++) {
            if (ranks[i] != 0) continue;
            Component line = text("hero", player.getDisplayName(), gifts.get(i).getHoverName()).withStyle(ChatFormatting.GOLD);
            player.level.getServer().getPlayerList().getPlayers().forEach(one -> one.displayClientMessage(line, false));
        }
    }

    private static ItemStack draw(ServerPlayer player, int rank) {
        java.util.Random random = player.getRandom();
        return switch (rank) {
            case 0 -> new ItemStack(Heroes.EGGS.get(random.nextInt(Heroes.EGGS.size())).get());
            case 1 -> new ItemStack((random.nextBoolean() ? RewardsModule.HERO_TICKET_HEALER : RewardsModule.HERO_TICKET_GODDESS).get());
            case 2 -> random.nextBoolean() ? RewardLoot.newStatue(player) : new ItemStack(RewardsModule.GOLDEN_KEY.get());
            default -> {
                int roll = random.nextInt(4);
                yield roll == 0 ? new ItemStack(RewardsModule.UNIVERSAL_TOKEN_MID.get())
                        : roll == 1 ? new ItemStack(RewardsModule.UNIVERSAL_TOKEN_LOW.get(), 3)
                        : roll == 2 ? new ItemStack(TOKENS.get(random.nextInt(TOKENS.size())).get(1).get(), 2)
                        : new ItemStack(PotionsModule.item(PotionKind.values()[random.nextInt(PotionKind.values().length)]));
            }
        };
    }
}
