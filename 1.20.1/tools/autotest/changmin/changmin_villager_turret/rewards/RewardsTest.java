package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.golem.GuardianIronGolem;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** 보상 규칙을 게임 안 서버에서 확인합니다. 대본에 "call changmin.changmin_villager_turret.rewards.RewardsTest" */
public final class RewardsTest {

    private static final BlockPos BASE = new BlockPos(0, -60, 0);
    private static ServerLevel level;
    private static ServerPlayer player;
    private static AbstractResourceVillagerEntity villager;
    private static int step, wait, failed;

    public static void run(MinecraftServer server) {
        level = server.overworld();
        player = server.getPlayerList().getPlayers().get(0);
        MinecraftForge.EVENT_BUS.addListener((Consumer<TickEvent.ServerTickEvent>) RewardsTest::tick);
    }

    private static void check(String name, boolean ok, Object seen) {
        if (!ok) failed++;
        System.out.println("SHOT " + (ok ? "OK   " : "FAIL ") + name + " [" + seen + "]");
    }

    private static int has(Item item) { return player.getInventory().countItem(item); }

    private static <T extends Entity> List<T> all(Class<T> type) {
        return level.getEntitiesOfClass(type, new AABB(BASE).inflate(40), Entity::isAlive);
    }

    @SuppressWarnings("unchecked")
    private static <T extends Mob> T spawn(EntityType<?> type, double x, double z) {
        T mob = (T) type.create(level);
        mob.moveTo(x, -60, z, 0, 0);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        TurretOwnership.setOwner(mob, player.getUUID(), "Dev");
        level.addFreshEntity(mob);
        return mob;
    }

    private static void started(int number, int stage) {
        MinecraftForge.EVENT_BUS.post(new WaveEvent.Started(villager, number, stage, false));
    }

    private static void ended(int stage, boolean cleared, boolean flawless, boolean early, int streak, boolean golden) {
        MinecraftForge.EVENT_BUS.post(new WaveEvent.Ended(villager, 1, stage, early, cleared, flawless, streak, golden));
    }

    private static void statue(StatueKind kind, int x) {
        level.setBlockAndUpdate(BASE.offset(x, 0, 4), RewardsModule.STATUES.get(kind).get().defaultBlockState());
    }

    private static RewardChestEntity chest;
    private static Mob turret;
    private static Zombie zombie;
    private static float before;

    private static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || step < 0 || wait-- > 0) return;
        try {
            step++;
            wait = 5;
            next();
        } catch (Throwable t) {
            t.printStackTrace();
            check("단계 " + step + " 오류", false, t);
        }
    }

    private static void next() {
        switch (step) {
            case 1 -> {
                player.setGameMode(GameType.SURVIVAL);
                player.getInventory().clearContent();
                player.teleportTo(0.5, -60, 8.5);
                villager = spawn(ModEntityTypes.RESOURCE_VILLAGER.get(), 0.5, 0.5);
                turret = spawn(ModEntityTypes.VILLAGER_TURRET.get(), 4.5, 0.5);
            }
            // ── 상자 ──
            case 2 -> {
                ended(4, false, true, true, 0, false);
                check("못 깬 웨이브는 상자 없음", all(RewardChestEntity.class).isEmpty(), "");
                ended(4, true, true, true, 3, true);
                List<RewardChestEntity> chests = all(RewardChestEntity.class);
                check("4단계는 황금 상자", chests.size() == 1 && chests.get(0).tier() == ChestTier.GOLD, chests);
                chest = chests.get(0);
                check("열쇠", has(RewardsModule.GOLDEN_KEY.get()) == 1, "");
                check("훈장", has(RewardsModule.COURAGE_MEDAL.get()) == 1, "");
                check("처음 깬 깃발", has(RewardsModule.VICTORY_FLAGS.get(0).get().asItem()) == 1, "");
                wait = 40;
            }
            case 3 -> {
                check("떨어진 뒤 닫힌 상태", chest.state() == RewardChestEntity.State.CLOSED, chest.state());
                chest.act(player, RewardsNetwork.ChestAction.PICK, 0);
                check("열기 전에는 못 고름", has(RewardsModule.UNIVERSAL_TOKEN_MID.get()) == 0, "");
                chest.act(player, RewardsNetwork.ChestAction.UPGRADE, 0);
                check("훈장이 모자라면 못 올림", chest.tier() == ChestTier.GOLD && has(RewardsModule.COURAGE_MEDAL.get()) == 1, "");
                chest.act(player, RewardsNetwork.ChestAction.OPEN, 0);
                // 연속 3번(+20%), 황금 변이(x2): 2개 → 4.8개
                int count = chest.gift(0).getCount();
                check("이어서 깬 보너스와 황금 변이", count == 4 || count == 5, chest.gift(0));
                CompoundTag saved = chest.saveWithoutId(new CompoundTag());
                chest.discard();
                chest = RewardsModule.REWARD_CHEST.get().create(level);
                chest.load(saved);
                chest.setUUID(UUID.randomUUID());
                level.addFreshEntity(chest);
                check("저장했다 불러도 내용이 같음", chest.gift(0).getCount() == count && chest.state() == RewardChestEntity.State.OPEN, chest.gift(2));
                chest.act(player, RewardsNetwork.ChestAction.PICK, 0);
                chest.act(player, RewardsNetwork.ChestAction.PICK, 0);
                chest.act(player, RewardsNetwork.ChestAction.PICK, 1);
                chest.act(player, RewardsNetwork.ChestAction.USE_KEY, 0);
                check("하나만 고를 수 있음", has(RewardsModule.UNIVERSAL_TOKEN_MID.get()) == count && has(RewardsModule.GOLDEN_KEY.get()) == 1,
                        has(RewardsModule.UNIVERSAL_TOKEN_MID.get()));
                saved = chest.saveWithoutId(new CompoundTag());
                RewardChestEntity again = RewardsModule.REWARD_CHEST.get().create(level);
                again.load(saved);
                again.act(player, RewardsNetwork.ChestAction.PICK, 0);
                again.act(player, RewardsNetwork.ChestAction.PICK, 1);
                check("다시 불러와도 두 번 못 받음", has(RewardsModule.UNIVERSAL_TOKEN_MID.get()) == count, "");
                wait = 45;
            }
            case 4 -> {
                check("고르면 상자가 사라짐", all(RewardChestEntity.class).isEmpty(), "");
                RewardChestEntity other = RewardChestEntity.create(level, ChestTier.IRON, UUID.randomUUID(), 1, 0);
                player.server.getPlayerList().deop(player.getGameProfile());
                check("남의 상자는 못 엶", !other.canOpen(player) || player.hasPermissions(2), player.hasPermissions(2) ? "치트 허용이라 확인 못 함" : "");
                RewardChestEntity mine = RewardChestEntity.create(level, ChestTier.IRON, player.getUUID(), 1, 0);
                mine.moveTo(player.position());
                CompoundTag tag = mine.saveWithoutId(new CompoundTag());
                tag.putInt("State", RewardChestEntity.State.CLOSED.ordinal());
                mine.load(tag);
                player.getInventory().add(new ItemStack(RewardsModule.COURAGE_MEDAL.get(), 2));
                mine.act(player, RewardsNetwork.ChestAction.UPGRADE, 0);
                check("훈장 3개로 한 단계", mine.tier() == ChestTier.GOLD && has(RewardsModule.COURAGE_MEDAL.get()) == 0, mine.tier());
            }
            // ── 조각상 ──
            case 5 -> {
                turret.setHealth(turret.getMaxHealth() * 0.5F);
                before = turret.getHealth();
                turret.heal(2);
                check("천사상 없이 치유 2", Math.abs(turret.getHealth() - before - 2) < 0.01, turret.getHealth() - before);
                for (StatueKind kind : StatueKind.values()) statue(kind, kind.ordinal() * 2 - 8);
            }
            case 6 -> {
                before = turret.getHealth();
                turret.heal(2);
                check("황금 천사상 치유 +30%", Math.abs(turret.getHealth() - before - 2.6) < 0.01, turret.getHealth() - before);
                before = turret.getHealth();
                ended(1, true, false, false, 1, false);
                check("황금사과 회복", turret.getHealth() > before, turret.getHealth() - before);
                started(2, 1);
                List<GuardianIronGolem> golems = all(GuardianIronGolem.class);
                check("잠든 철골렘이 깨어남", golems.size() == 1, golems);
                if (!golems.isEmpty()) check("철골렘 체력", golems.get(0).getMaxHealth() == 100, golems.get(0).getMaxHealth());
                golems.forEach(Entity::discard);
                turret.hurt(turret.damageSources().generic(), 10000);
                check("다이아 심장이 한 번 살림", turret.isAlive() && turret.getHealth() > 0, turret.getHealth() + "/" + turret.getMaxHealth());
                turret.invulnerableTime = 0;
                check("상인상", StatueEffects.rareShopBonus(level, BASE) == 0.25 && StatueEffects.rareShopBonus(level, BASE.offset(100, 0, 0)) == 0, "");
                zombie = EntityType.ZOMBIE.create(level);
                zombie.moveTo(8.5, -60, -6.5);
                zombie.setNoAi(true);
                level.addFreshEntity(zombie);
            }
            case 7 -> {
                zombie.invulnerableTime = 0; // 햇빛에 탄 직후면 피해가 깎임
                before = zombie.getHealth();
                zombie.hurt(turret.damageSources().mobAttack(turret), 4);
                float with = before - zombie.getHealth();
                level.removeBlock(BASE.offset(StatueKind.LEGEND_SWORD.ordinal() * 2 - 8, 0, 4), false);
                zombie.invulnerableTime = 0;
                zombie.invulnerableTime = 0; // 햇빛에 탄 직후면 피해가 깎임
                before = zombie.getHealth();
                zombie.hurt(turret.damageSources().mobAttack(turret), 4);
                float without = before - zombie.getHealth();
                check("전설의 검 +15%", Math.abs(with / without - 1.15) < 0.01, with + " / " + without);
                Mob boss = ModEntityTypes.ZOMBIE_BOSS.get().create(level);
                boss.moveTo(10.5, -60, -6.5);
                boss.setNoAi(true);
                level.addFreshEntity(boss);
                before = boss.getHealth();
                boss.hurt(turret.damageSources().mobAttack(turret), 20);
                with = before - boss.getHealth();
                level.removeBlock(BASE.offset(StatueKind.BOSS_HELMET.ordinal() * 2 - 8, 0, 4), false);
                boss.invulnerableTime = 0;
                before = boss.getHealth();
                boss.hurt(turret.damageSources().mobAttack(turret), 20);
                without = before - boss.getHealth();
                check("보스 투구 +25%", Math.abs(with / without - 1.25) < 0.02, with + " / " + without);
                boss.invulnerableTime = 0;
                boss.hurt(player.damageSources().playerAttack(player), 1000000);
                BlockPos creeper = BASE.offset(StatueKind.CREEPER.ordinal() * 2 - 8, 0, 4);
                zombie.setHealth(20);
                zombie.setNoAi(false);
                zombie.moveTo(creeper.getX() + 0.5, -60, creeper.getZ() + 2.5);
                wait = 60;
            }
            case 8 -> {
                check("크리퍼가 터뜨림", zombie.getHealth() < 20 || !zombie.isAlive(), zombie.getHealth());
                zombie.discard();
                check("보스 뿔", count(RewardsModule.BOSS_HORN.get()) == 1, count(RewardsModule.BOSS_HORN.get()));
                // ── 부활의 종 ──
                BlockPos heart = BASE.offset(StatueKind.DIAMOND_HEART.ordinal() * 2 - 8, 0, 4);
                level.removeBlock(heart, false);
                bell();
                check("되살릴 터렛이 없으면 종이 그대로", !((RevivalBellBlockEntity) level.getBlockEntity(BASE.offset(6, 0, 0))).isRinging(), "");
                turret.hurt(turret.damageSources().fellOutOfWorld(), 100000);
                check("터렛이 쓰러짐", !turret.isAlive(), "");
                bell();
                wait = 70;
            }
            case 9 -> {
                List<LivingEntity> back = level.getEntitiesOfClass(LivingEntity.class, new AABB(BASE).inflate(30), e -> e.getType() == ModEntityTypes.VILLAGER_TURRET.get() && e.isAlive());
                check("종이 되살림", back.size() == 1 && back.get(0).getHealth() == back.get(0).getMaxHealth()
                        && player.getUUID().equals(TurretOwnership.getOwner(back.get(0))), back);
                check("종은 사라짐", level.getBlockState(BASE.offset(6, 0, 0)).isAir(), "");
                turret = (Mob) back.get(0);
                turret.setNoAi(true);
                // ── 토큰 ──
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RewardsModule.UNIVERSAL_TOKEN_HIGH.get(), 3));
                player.teleportTo(turret.getX(), -60, turret.getZ() + 2);
                player.interactOn(turret, InteractionHand.MAIN_HAND);
                check("상급 토큰 1개로 바꿈", player.getMainHandItem().getCount() == 2 && player.getInventory().items.stream().anyMatch(s -> net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem()).getPath().equals("turret_point_token_high")),
                        player.getInventory().items.stream().filter(s -> !s.isEmpty()).toList());
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RewardsModule.UNIVERSAL_TOKEN_LOW.get(), 3));
                player.setShiftKeyDown(true);
                player.interactOn(turret, InteractionHand.MAIN_HAND);
                player.setShiftKeyDown(false);
                check("웅크리면 모두 바꿈", has(RewardsModule.UNIVERSAL_TOKEN_LOW.get()) == 0 && player.containerMenu == player.inventoryMenu,
                        player.getInventory().items.stream().filter(s -> !s.isEmpty()).toList());
                // ── 보물 좀비 ──
                TreasureZombies.spawn(level, villager, 1);
                wait = 20;
            }
            case 10 -> {
                List<Zombie> found = level.getEntitiesOfClass(Zombie.class, new AABB(BASE).inflate(40), TreasureZombies::isTreasure);
                check("보물 좀비", found.size() == 1, found);
                if (!found.isEmpty()) found.get(0).hurt(player.damageSources().playerAttack(player), 1000);
                wait = 5;
            }
            case 11 -> {
                check("보물 자루 하나만 떨어뜨림", count(RewardsModule.TREASURE_SACK.get()) == 1, count(RewardsModule.TREASURE_SACK.get()));
                player.getInventory().clearContent();
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(RewardsModule.TREASURE_SACK.get()));
                player.getMainHandItem().use(level, player, InteractionHand.MAIN_HAND);
                check("자루에서 에메랄드 6~12, 토큰 2", has(Items.EMERALD) >= 6 && has(Items.EMERALD) <= 12 && has(RewardsModule.UNIVERSAL_TOKEN_LOW.get()) == 2, has(Items.EMERALD));
                // ── 소환권 ──
                summon(RewardsModule.HERO_TICKET_HEALER.get(), -6);
                summon(RewardsModule.HERO_TICKET_GODDESS.get(), -10);
                check("영웅 둘", heroes() == 2, heroes());
            }
            case 12 -> {
                ended(5, true, false, false, 1, false);
                check("웨이브가 끝나면 영웅이 돌아감", heroes() == 0, heroes());
                // ── 조각상 교환, 왕좌, 깃발 ──
                player.getInventory().clearContent();
                Mob shop = spawn(ModEntityTypes.TURRET_STORE.get(), player.getX() + 2, player.getZ());
                player.getInventory().add(new ItemStack(StatueKind.CREEPER.item(), 3));
                StatueTrades.trade(player, shop, StatueTrades.Offer.TICKET, StatueKind.CREEPER);
                check("모자라면 안 바뀜", has(StatueKind.CREEPER.item()) == 3, "");
                StatueTrades.trade(player, shop, StatueTrades.Offer.STATUE, StatueKind.GOLDEN_APPLE);
                check("둘로 하나", has(StatueKind.CREEPER.item()) == 1 && has(StatueKind.GOLDEN_APPLE.item()) == 1, "");
                StatueTrades.trade(player, shop, StatueTrades.Offer.EMERALDS, StatueKind.CREEPER);
                check("하나로 에메랄드 16", has(Items.EMERALD) == 16, has(Items.EMERALD));
                shop.discard();
                player.getInventory().clearContent();
                for (StatueKind kind : StatueKind.values()) player.getInventory().add(new ItemStack(kind.item()));
                wait = 45;
            }
            case 13 -> {
                Item throne = RewardsModule.GOLDEN_THRONE.get().asItem();
                check("여덟 개를 모으면 황금 왕좌", has(throne) == 1, has(throne));
                wait = 45;
            }
            case 14 -> {
                Item throne = RewardsModule.GOLDEN_THRONE.get().asItem();
                check("왕좌는 한 번만", has(throne) == 1, has(throne));
                player.getInventory().add(new ItemStack(RewardsModule.VICTORY_FLAGS.get(0).get()));
                BlockPos pos = BASE.offset(10, 0, 0);
                level.setBlockAndUpdate(pos, RewardsModule.VICTORY_FLAGS.get(0).get().defaultBlockState());
                ((VictoryFlagBlockEntity) level.getBlockEntity(pos)).setOwner(player.getUUID());
                while (RewardProgress.get(level).clears(player.getUUID()) < 10) ended(1, true, false, false, 1, false);
                check("10번 깨면 가진 깃발이 2단계", has(RewardsModule.VICTORY_FLAGS.get(1).get().asItem()) == 1, "");
                all(RewardChestEntity.class).forEach(Entity::discard);
                wait = 105;
            }
            case 15 -> {
                Block flag = level.getBlockState(BASE.offset(10, 0, 0)).getBlock();
                check("세워 둔 깃발도 2단계", flag == RewardsModule.VICTORY_FLAGS.get(1).get(), flag);
                // ── 자원 줄이기, 미니 동상 ──
                level.getEntitiesOfClass(ItemEntity.class, new AABB(BASE).inflate(40)).forEach(Entity::discard);
                for (int i = 0; i < 400; i++) HarvestDrops.drop(villager, () -> villager.spawnAtLocation(new ItemStack(Items.IRON_INGOT, 1)));
                int iron = level.getEntitiesOfClass(ItemEntity.class, new AABB(BASE).inflate(40)).stream().mapToInt(e -> e.getItem().getCount()).sum();
                check("자원 절반쯤", iron > 150 && iron < 250, iron + "/400");
                level.getEntitiesOfClass(ItemEntity.class, new AABB(BASE).inflate(40)).forEach(Entity::discard);
                for (int i = 0; i < 9; i++) villager.skipPhase(); // 5단계까지
                wait = 105;
            }
            case 16 -> {
                Item mini = RewardsModule.MINI_STATUES.get("resource_villager").get().asItem();
                check("끝까지 키우면 미니 동상", has(mini) == 1, has(mini));
                wait = 105;
            }
            case 17 -> {
                Item mini = RewardsModule.MINI_STATUES.get("resource_villager").get().asItem();
                check("미니 동상은 한 번만", has(mini) == 1, has(mini));
                // ── 진짜 웨이브 ──
                all(RewardChestEntity.class).forEach(Entity::discard);
                check("행운 100%면 평범한 칸도 드문 보상", RewardLoot.roll(ChestTier.WOOD, 3, 1, 1, level.random).stream().allMatch(s -> s.is(RewardsModule.COURAGE_MEDAL.get())), "");
                if (villager.isCombatPhase()) villager.skipPhase();
                System.out.println("SHOT 전투 중? " + villager.isCombatPhase());
                villager.skipPhase();
                wait = 20;
            }
            case 18 -> {
                System.out.println("SHOT 전투 중? " + villager.isCombatPhase());
                all(RewardChestEntity.class).forEach(Entity::discard);
                level.getEntitiesOfClass(Mob.class, new AABB(BASE).inflate(60), e -> e instanceof net.minecraft.world.entity.monster.Enemy).forEach(Entity::discard);
                villager.skipPhase();
                wait = 20;
            }
            case 19 -> {
                System.out.println("SHOT 전투 중? " + villager.isCombatPhase());
                check("진짜 웨이브가 끝나면 상자", all(RewardChestEntity.class).size() == 1, all(RewardChestEntity.class));
                System.out.println("SHOT 끝. 실패 " + failed + "개");
                step = -1;
                net.minecraft.client.Minecraft.getInstance().execute(net.minecraft.client.Minecraft.getInstance()::stop);
            }
        }
    }

    private static int count(Item item) {
        return has(item) + level.getEntitiesOfClass(ItemEntity.class, new AABB(BASE).inflate(40)).stream()
                .map(ItemEntity::getItem).filter(s -> s.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static int heroes() {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(BASE).inflate(40), e -> e.isAlive() && changmin.changmin_villager_turret.allies.hero.AllySummons.isGuest(e)).size();
    }

    private static void bell() {
        BlockPos pos = BASE.offset(6, 0, 0);
        if (level.getBlockState(pos).isAir()) level.setBlockAndUpdate(pos, RewardsModule.REVIVAL_BELL.get().defaultBlockState());
        level.getBlockState(pos).use(level, player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(pos), net.minecraft.core.Direction.UP, pos, false));
    }

    private static void summon(Item item, int x) {
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos floor = new BlockPos(x, -61, -4);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(floor), net.minecraft.core.Direction.UP, floor, false)));
        if (!stack.isEmpty()) return;
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }
}
