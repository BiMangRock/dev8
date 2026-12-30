package changmin.changmin_villager_turret.roulette.reward;

import changmin.changmin_villager_turret.util.Shuffle;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.util.RandomSource;
import changmin.changmin_villager_turret.allies.AlliesItems;
import changmin.changmin_villager_turret.banners.BannerItem;
import changmin.changmin_villager_turret.banners.BannerKind;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretKillRewards;
import changmin.changmin_villager_turret.potions.PotionKind;
import changmin.changmin_villager_turret.potions.PotionsModule;
import changmin.changmin_villager_turret.registry.ModItems;
import changmin.changmin_villager_turret.rewards.RewardLoot;
import changmin.changmin_villager_turret.rewards.RewardsModule;
import changmin.changmin_villager_turret.rewards.StatueKind;
import changmin.changmin_villager_turret.rewards.TreasureZombies;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.Records;
import changmin.changmin_villager_turret.roulette.RouletteConfig;
import changmin.changmin_villager_turret.screens.shop.ShopCatalog;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** 보상 하나를 실제로 줍니다. */
final class Gifts {

    private static final int DAY = 24000;
    private static final int PICNIC = 5;
    private static final int GRADUATION_LEVELS = 3;
    private static final int SHARED_XP = 12;
    /** 토큰 승급에서 한 묶음으로 치는 수 */
    private static final int TOKEN_BUNDLE = 16;
    /** 썩은 고기의 원래 값은 32개에 에메랄드 하나. 그 네 배 */
    private static final int MEAT_PER_EMERALD = 8;
    private static final List<Item> DIAMOND_ARMOR = List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);
    private static final List<Item> DEVIL_GEAR = List.of(Items.NETHERITE_SWORD, Items.NETHERITE_AXE, Items.NETHERITE_PICKAXE, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE,
            Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS);

    private final ServerPlayer player;
    private final RandomSource random;
    /** 받은 것들. 마지막에 채팅으로 한 번에 알려 줍니다. */
    private final List<ItemStack> got = new ArrayList<>();
    private final List<Component> also = new ArrayList<>();

    Gifts(ServerPlayer player) {
        this.player = player;
        this.random = player.getRandom();
    }

    /** 모델이 따로 없는 보상이 보일 모습 */
    static ItemStack icon(Gift gift) {
        return new ItemStack(switch (gift.fx()) {
            case MORE_EMERALDS -> Items.EMERALD;
            case BONUS_TOKENS -> token(gift.grade());
            case ONE_MEDAL -> RewardsModule.COURAGE_MEDAL.get();
            case PICK_ANOTHER -> RewardsModule.GOLDEN_KEY.get();
            case ONE_BANNER -> BannerItem.stackOf(BannerKind.values()[0], 1).getItem();
            case BOSS_RELIC -> StatueKind.BOSS_HELMET.item();
            case CONDENSED_LURE -> ModItems.CONDENSED_EMERALD.get();
            case GOLD_RAIN -> RewardsModule.GOLDEN_THRONE.get();
            case TOKEN_PROMOTION -> RewardsModule.UNIVERSAL_TOKEN_HIGH.get();
            case HERO_TICKET -> RewardsModule.HERO_TICKET_HEALER.get();
            case REVIVAL_BELL -> RewardsModule.REVIVAL_BELL.get();
            case TROPHY -> RewardsModule.BOSS_HORN.get();
            case DIAMOND_TREASURE -> RewardsModule.BRILLIANT_DIAMOND.get();
            case GOLDEN_BAT_EGG -> AlliesItems.GOLDEN_BAT_EGG.get();
            default -> Items.CHEST;
        });
    }

    private static Item token(int grade) {
        return grade == Fx.WEAK ? RewardsModule.UNIVERSAL_TOKEN_LOW.get() : grade == Fx.NORMAL ? RewardsModule.UNIVERSAL_TOKEN_MID.get() : RewardsModule.UNIVERSAL_TOKEN_HIGH.get();
    }

    private static int byGrade(Gift gift, int weak, int normal, int strong) {
        return gift.grade() == Fx.WEAK ? weak : gift.grade() == Fx.NORMAL ? normal : strong;
    }

    void grantAll(List<Gift> gifts) {
        for (Gift gift : gifts) {
            int before = this.got.stream().mapToInt(ItemStack::getCount).sum();
            if (!gift.isInChest()) this.grant(gift);
            if (this.got.stream().mapToInt(ItemStack::getCount).sum() == before) this.also.add(gift.fx().title());
        }
    }

    void give(ItemStack stack) {
        if (stack.isEmpty()) return;
        this.got(stack);
        RewardLoot.give(this.player, stack);
    }

    private void got(ItemStack stack) {
        for (ItemStack other : this.got) {
            if (!ItemStack.isSameItemSameTags(other, stack)) continue;
            other.grow(stack.getCount());
            return;
        }
        this.got.add(stack.copy());
    }

    void tell() {
        List<Component> names = new ArrayList<>(this.also);
        this.got.forEach(stack -> names.add(Component.literal("").append(stack.getHoverName()).append(stack.getCount() > 1 ? " \u00d7" + stack.getCount() : "")));
        if (!names.isEmpty()) this.player.sendSystemMessage(Payday.text("got", ComponentUtils.formatList(names, Component.literal(", "))).withStyle(ChatFormatting.GOLD));
    }

    private void grant(Gift gift) {
        int times = RewardLoot.randomRound(gift.amount(), this.random);
        switch (gift.fx()) {
            // 경험치와 에메랄드
            case MORE_XP -> {
                this.player.giveExperiencePoints((int) (gift.amount() * byGrade(gift, 80, 200, 450)));
                this.turrets().forEach(turret -> turret.addXp((int) Math.round(gift.amount() * byGrade(gift, 4, 8, 16))));
            }
            case MORE_EMERALDS -> this.many(Items.EMERALD, gift.amount() * byGrade(gift, 12, 24, 48));
            case KILL_COUNT, STAR_PRICE -> this.many(Items.EMERALD, gift.amount() * gift.tally() * (gift.fx() == Fx.KILL_COUNT ? 0.5D : 1.0D));
            case FAT_POCKET -> this.many(Items.EMERALD, 32 * gift.amount());
            case PRICEY_MEAT -> this.sellMeat(gift);
            case DEVIL_INTEREST -> this.many(Items.EMERALD, Math.min(RouletteConfig.INTEREST_LIMIT.get(), this.player.getInventory().countItem(Items.EMERALD) * 0.1D) * gift.amount());
            case CONDENSED_LURE -> this.many(ModItems.CONDENSED_EMERALD.get(), 5 * gift.amount());
            case XP_BOTTLES -> this.many(Items.EXPERIENCE_BOTTLE, 32 * gift.amount());
            // 다음 쉬는 시간의 혜택
            case REGULAR_STAMP -> this.perk(Records.Perk.SALE, times);
            case MARKET_INVITE -> this.perk(Records.Perk.RARE, times);
            case ON_CREDIT -> this.perk(Records.Perk.FREE, times);
            case GOLD_RAIN -> Records.get(this.player.serverLevel()).grant(this.player.getUUID(), Records.Perk.THRONE, this.now(), DAY, times);
            // 터렛
            case LATE_GRADUATION -> this.graduate(times);
            case EVEN_SHARE -> this.turrets().forEach(turret -> turret.addXp((int) Math.round(SHARED_XP * gift.amount())));
            case ALL_STEP_UP -> this.turrets().forEach(turret -> levelUp(turret, times));
            case TOKEN_SET -> {
                Map<EntityType<?>, ItemStack> tokens = new TreeMap<>(Comparator.comparing(type -> ForgeRegistries.ENTITY_TYPES.getKey(type).toString()));
                this.turrets().forEach(turret -> tokens.putIfAbsent(turret.getType(), TurretKillRewards.lowToken(turret)));
                tokens.values().forEach(token -> this.many(token, gift.amount()));
            }
            case TOKEN_PROMOTION -> this.each(times, this::promote);
            case TREASURE_PICNIC -> TreasureZombies.spawn(this.player.serverLevel(), this.player, (int) Math.round(PICNIC * gift.amount()));
            // 물건
            case BONUS_TOKENS -> this.many(token(gift.grade()), gift.amount() * byGrade(gift, 2, 1, 1));
            case ONE_MEDAL -> this.many(RewardsModule.COURAGE_MEDAL.get(), gift.amount());
            case STATUE_PROMISE -> this.each(times, () -> this.give(RewardLoot.newStatue(this.player)));
            case ONE_BANNER -> this.each(times, () -> this.give(BannerItem.stackOf(Books.any(List.of(BannerKind.values()), this.random), 1)));
            case BOSS_RELIC -> this.many(StatueKind.BOSS_HELMET.item(), gift.amount());
            case LIKE_NEW -> this.repair();
            case DIAMOND_PAIR -> this.each(times, () -> {
                List<Item> armor = new ArrayList<>(DIAMOND_ARMOR);
                Shuffle.shuffle(armor, this.random);
                armor.subList(0, 2).forEach(item -> this.give(new ItemStack(item)));
            });
            case BOW_AND_SWORD -> this.each(times, () -> this.give(EnchantmentHelper.enchantItem(this.random, new ItemStack(this.random.nextBoolean() ? Items.BOW : Items.DIAMOND_SWORD), 25, false)));
            case UNDYING_TOTEM -> this.each(times, () -> this.give(new ItemStack(Items.TOTEM_OF_UNDYING)));
            case NETHERITE_PAIR -> this.many(Items.NETHERITE_INGOT, 2 * gift.amount());
            case DEVIL_GEAR -> this.each(times, () -> this.give(this.devilGear()));
            case SKY_WINGS -> this.each(times, () -> this.give(this.player.getInventory().contains(new ItemStack(Items.ELYTRA)) || this.player.getInventory().armor.stream().anyMatch(stack -> stack.is(Items.ELYTRA))
                    ? new ItemStack(ModItems.CONDENSED_EMERALD.get(), 5) : new ItemStack(Items.ELYTRA)));
            case HERO_TICKET -> this.each(times, () -> this.give(new ItemStack((this.random.nextBoolean() ? RewardsModule.HERO_TICKET_HEALER : RewardsModule.HERO_TICKET_GODDESS).get())));
            case POTION_SET -> {
                for (PotionKind kind : PotionKind.values()) this.many(PotionsModule.item(kind), gift.amount());
            }
            case REVIVAL_BELL -> this.each(times, () -> this.give(new ItemStack(RewardsModule.REVIVAL_BELL.get())));
            case TROPHY -> this.each(times, () -> this.give(new ItemStack((this.random.nextBoolean() ? RewardsModule.BOSS_HORN : RewardsModule.APOSTLE_CROWN).get())));
            case DIAMOND_TREASURE -> this.each(times, () -> this.give(new ItemStack(Books.any(List.<ItemLike>of(RewardsModule.DIAMOND_CLUSTER.get(), RewardsModule.DIAMOND_THRONE.get(),
                    RewardsModule.BRILLIANT_DIAMOND.get()), this.random))));
            case GOLDEN_BAT_EGG -> this.each(times, () -> this.give(new ItemStack(AlliesItems.GOLDEN_BAT_EGG.get())));
            // 책
            case OLD_BOOK -> this.each(times, () -> this.book(Books.random(this.random, 1)));
            case TOP_BOOK -> this.each(times, () -> this.book(Books.top(this.random)));
            case FILL_GAP -> this.each(times, () -> this.book(Books.missing(this.player)));
            case THREE_BOOKS -> this.each(times, () -> BookChoice.offer(this.player, Books.three(this.random)));
            case DEVIL_LIBRARY -> this.each(times, () -> BookChoice.offer(this.player, Books.library()));
            case ENCHANT_UP -> this.each(times, () -> this.changed(Books.upgrade(this.player)));
            case TRANSCRIBE -> this.each(times, () -> this.orBook(Books.copy(this.player)));
            default -> {}
        }
    }

    // ── 주기 ──

    private void each(int times, Runnable action) {
        for (int i = 0; i < times; i++) action.run();
    }

    private void many(ItemLike item, double count) {
        this.many(new ItemStack(item), count);
    }

    /** 한 칸에 다 들어가지 않으면 나누어 줍니다. */
    private void many(ItemStack one, double count) {
        int left = RewardLoot.randomRound(count, this.random);
        if (one.isEmpty() || left <= 0) return;
        ItemStack all = one.copy();
        all.setCount(left);
        this.got(all);
        while (left > 0) {
            ItemStack part = one.copy();
            part.setCount(Math.min(left, part.getMaxStackSize()));
            left -= part.getCount();
            RewardLoot.give(this.player, part);
        }
    }

    private void perk(Records.Perk perk, int times) {
        Records.get(this.player.serverLevel()).grant(this.player.getUUID(), perk, this.now(), RouletteConfig.REST_SECONDS.get() * 20, times);
    }

    private long now() {
        return this.player.level().getGameTime();
    }

    private void sellMeat(Gift gift) {
        int meat = Math.min(gift.tally(), this.player.getInventory().countItem(Items.ROTTEN_FLESH));
        int emeralds = meat / MEAT_PER_EMERALD;
        if (emeralds == 0) return;
        this.player.getInventory().clearOrCountMatchingItems(stack -> stack.is(Items.ROTTEN_FLESH), emeralds * MEAT_PER_EMERALD, this.player.inventoryMenu.getCraftSlots());
        this.many(Items.EMERALD, emeralds * gift.amount());
    }

    // ── 터렛 ──

    private List<AbstractTurretEntity> turrets() {
        return this.player.level().getEntitiesOfClass(AbstractTurretEntity.class, this.player.getBoundingBox().inflate(Live.RANGE), LivingEntity::isAlive);
    }

    private void graduate(int times) {
        for (int i = 0; i < times; i++) {
            this.turrets().stream().min(Comparator.comparingInt(AbstractTurretEntity::getTurretLevel)).ifPresent(turret -> levelUp(turret, GRADUATION_LEVELS));
        }
    }

    /** 모자란 만큼의 경험치를 채워 줍니다. 토큰도 평소처럼 나옵니다. */
    private static void levelUp(AbstractTurretEntity turret, int levels) {
        for (int i = 0; i < levels; i++) {
            int before = turret.getTurretLevel();
            for (int tries = 0; tries < 4 && turret.getTurretLevel() == before; tries++) turret.addXp(Math.max(1, turret.getNeededXp() - turret.getXp()));
        }
    }

    /** 가방에서 가장 많은 하급이나 중급 토큰을 한 묶음까지 한 등급 올립니다. */
    private void promote() {
        ItemStack best = ItemStack.EMPTY;
        Item next = Items.AIR;
        for (ItemStack stack : this.player.getInventory().items) {
            Item better = better(stack);
            if (better == null || stack.getCount() <= best.getCount()) continue;
            best = stack;
            next = better;
        }
        if (best.isEmpty()) {
            this.give(new ItemStack(RewardsModule.UNIVERSAL_TOKEN_MID.get(), 2));
            return;
        }
        int count = Math.min(TOKEN_BUNDLE, best.getCount());
        best.shrink(count);
        this.many(next, count);
    }

    private static Item better(ItemStack stack) {
        if (stack.is(RewardsModule.UNIVERSAL_TOKEN_LOW.get())) return RewardsModule.UNIVERSAL_TOKEN_MID.get();
        if (stack.is(RewardsModule.UNIVERSAL_TOKEN_MID.get())) return RewardsModule.UNIVERSAL_TOKEN_HIGH.get();
        for (ShopCatalog.Tokens tokens : ShopCatalog.TOKENS) for (int grade = 0; grade < 2; grade++) if (stack.is(tokens.grade(grade))) return tokens.grade(grade + 1);
        return null;
    }

    // ── 장비와 책 ──

    private void repair() {
        List<ItemStack> gear = new ArrayList<>(this.player.getInventory().items.subList(0, 9));
        gear.addAll(this.player.getInventory().armor);
        gear.addAll(this.player.getInventory().offhand);
        gear.stream().filter(ItemStack::isDamaged).forEach(stack -> stack.setDamageValue(0));
    }

    private ItemStack devilGear() {
        ItemStack stack = EnchantmentHelper.enchantItem(this.random, new ItemStack(Books.any(DEVIL_GEAR, this.random)), 30, false);
        stack.setHoverName(Payday.text("devil_gear", this.player.getDisplayName(), new ItemStack(stack.getItem()).getHoverName())
                .withStyle(style -> style.withColor(ChatFormatting.DARK_RED).withItalic(false)));
        return stack;
    }

    private void book(ItemStack book) {
        Books.remember(this.player, book);
        this.give(book);
    }

    /** 베낄 마법부여가 없으면 낡은 책이라도 줍니다. */
    private void orBook(ItemStack book) {
        this.book(book.isEmpty() ? Books.random(this.random, 1) : book);
    }

    private void changed(ItemStack gear) {
        if (gear.isEmpty()) this.orBook(ItemStack.EMPTY);
        else this.got(gear);
    }
}
