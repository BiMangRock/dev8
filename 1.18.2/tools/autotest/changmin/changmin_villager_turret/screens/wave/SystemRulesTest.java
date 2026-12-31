package changmin.changmin_villager_turret.screens.wave;

import changmin.changmin_villager_turret.feature.turret.common.*;
import changmin.changmin_villager_turret.feature.turret.villager_turret.*;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.*;
import changmin.changmin_villager_turret.registry.*;
import changmin.changmin_villager_turret.effect.UndeadPoison;
import changmin.changmin_villager_turret.screens.menu.*;
import changmin.changmin_villager_turret.screens.net.FriendState;
import com.mojang.authlib.GameProfile;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;

import java.util.*;
import java.util.function.Consumer;

/** 독 경험치, 점사, 탱커 묶음, 화살 값, 거두기, 친구, 한꺼번에 사기를 확인합니다. 대본에 "call changmin.changmin_villager_turret.screens.wave.SystemRulesTest" */
public final class SystemRulesTest {

    private static ServerLevel level;
    private static ServerPlayer me;
    private static VillagerTurretEntity archer;
    private static Zombie foe;
    private static BeeSummonerTurretEntity summoner;
    private static float before;
    private static int step, wait, failed, xp;

    public static void run(MinecraftServer server) {
        NoDevil.run(server);
        level = server.overworld();
        me = server.getPlayerList().getPlayers().get(0);
        MinecraftForge.EVENT_BUS.addListener((Consumer<TickEvent.ServerTickEvent>) SystemRulesTest::tick);
    }

    private static void check(String name, boolean ok, Object seen) {
        if (!ok) failed++;
        System.out.println("SHOT " + (ok ? "OK   " : "FAIL ") + name + " [" + seen + "]");
    }

    private static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || step < 0 || wait-- > 0) return;
        try {
            step++;
            wait = 5;
            next();
        } catch (Throwable t) {
            t.printStackTrace();
            check("step " + step + " error", false, t);
        }
    }

    private static <T extends Entity> T put(EntityType<T> type, double x) {
        T e = type.create(level);
        e.moveTo(x, -60, 0, 0, 0);
        level.addFreshEntity(e);
        if (TurretOwnership.isOwnable(e)) TurretOwnership.setOwner(e, me.getUUID(), "me");
        return e;
    }

    private static Zombie zombie(double x, float health) {
        Zombie z = put(EntityType.ZOMBIE, x);
        z.setNoAi(true);
        z.setSilent(true);
        z.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        z.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(20, health));
        z.getAttribute(Attributes.ARMOR).setBaseValue(-10); // 투구 몫까지 없앱니다
        z.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        z.setHealth(health);
        return z;
    }

    private static void clear() {
        List<Entity> all = new ArrayList<>();
        level.getAllEntities().forEach(all::add);
        all.stream().filter(e -> !(e instanceof net.minecraft.world.entity.player.Player)).forEach(Entity::discard);
    }

    private static void give(Object... goods) {
        me.getInventory().clearContent();
        for (int i = 0; i < goods.length; i += 2) {
            for (int left = (int) goods[i + 1]; left > 0; left -= 64) me.getInventory().add(new ItemStack((Item) goods[i], Math.min(64, left)));
        }
    }

    private static int have(Item item) { return Payment.count(me, item); }

    private static UpgradeMenu open(AbstractTurretEntity turret) {
        me.teleportTo(turret.getX(), -60, 2);
        UpgradeMenu.open(me, turret);
        return (UpgradeMenu) me.containerMenu;
    }

    private static void next() {
        switch (step) {
            case 1 -> {
                clear();
                me.setGameMode(GameType.SURVIVAL);
                me.setInvulnerable(true);
                archer = put(ModEntityTypes.VILLAGER_TURRET.get(), 0);
                archer.setPoisonLevel(3);
                archer.setNoGravityEnabled(1);
                foe = zombie(6, 200);
                TurretShooter.shootSingleArrow(archer, foe, 0, 0);
                wait = 15;
            }
            case 2 -> {
                archer.setNoAi(true);
                check("vanilla zombie poisoned by arrow", foe.hasEffect(MobEffects.POISON), foe.getEffect(MobEffects.POISON));
                before = foe.getHealth();
                wait = 60;
            }
            case 3 -> {
                check("poison hurts", foe.getHealth() < before, before + " > " + foe.getHealth());
                xp = total(archer);
                foe.invulnerableTime = 0;
                foe.setHealth(2);
                UndeadPoison.apply(foe, new MobEffectInstance(MobEffects.POISON, 200, 0), archer);
                wait = 60;
            }
            case 4 -> {
                check("poison kill gives xp", foe.isDeadOrDying() && total(archer) > xp, foe.getHealth() + ", " + xp + " > " + total(archer));
                check("poison kill is in the record", TurretStats.copy(archer).getFloat(TurretStats.KILLS) == 1, TurretStats.copy(archer));
                summoner = put(ModEntityTypes.BEE_SUMMONER_TURRET.get(), 0);
                summoner.setNoAi(true);
                xp = total(summoner);
                foe = zombie(12, 3);
                UndeadPoison.apply(foe, new MobEffectInstance(MobEffects.WITHER, 200, 1), archer);
                foe.removeAllEffects();
                UndeadPoison.apply(foe, new MobEffectInstance(MobEffects.WITHER, 200, 1), summoner);
                before = total(archer);
                wait = 80;
            }
            case 5 -> {
                check("wither kill goes to the last one", foe.isDeadOrDying() && total(summoner) > xp && total(archer) == before, total(summoner) + ", " + total(archer));
                clear();
                archer = put(ModEntityTypes.VILLAGER_TURRET.get(), 0);
                archer.setTurretArrowCount(10);
                archer.setNoGravityEnabled(1);
                archer.setArrowPattern(2);
                archer.setDamageLevel(3);
                foe = zombie(6, 500);
                foe.invulnerableTime = 0;
                before = foe.getHealth();
                wait = 5;
            }
            case 6 -> {
                if (foe.getHealth() == before) step--; // 쏘기 시작할 때까지
                else wait = 40; // 10발은 20틱, 다음 공격은 60틱 뒤
            }
            case 7 -> {
                float dealt = before - foe.getHealth();
                double each = Math.ceil(archerDamage());
                check("burst: all 10 arrows hit", Math.abs(dealt - each * 10) < 0.5, dealt + " dealt, one arrow " + each);
                clear();
                archer = put(ModEntityTypes.VILLAGER_TURRET.get(), 0);
                archer.setNoAi(true);
                archer.setTurretArrowCount(4);
                give(Items.GOLD_INGOT, 100);
                UpgradeMenu menu = open(archer);
                check("arrow price is 4 gold", Payment.costOf(UpgradeMenu.matching(archer.previewOffers(), "arrow_count").get(1)).get(0).getCount() == 4, "");
                menu.buy("arrow_count", 1, 1);
                check("one arrow costs 4 gold", archer.getTurretArrowCount() == 5 && have(Items.GOLD_INGOT) == 96, archer.getTurretArrowCount() + ", " + have(Items.GOLD_INGOT));
                menu.buy("arrow_count", 1, 64);
                check("all the rest costs 5+6+7+8+9", archer.getTurretArrowCount() == 10 && have(Items.GOLD_INGOT) == 61, archer.getTurretArrowCount() + ", " + have(Items.GOLD_INGOT));
                menu.buy("arrow_count", 1, 64);
                check("nothing more at the top", have(Items.GOLD_INGOT) == 61, have(Items.GOLD_INGOT));
                archer.setTurretArrowCount(1);
                give(Items.GOLD_INGOT, 8);
                menu.buy("arrow_count", 1, 10);
                check("stops when gold runs out", archer.getTurretArrowCount() == 4 && have(Items.GOLD_INGOT) == 2, archer.getTurretArrowCount() + ", " + have(Items.GOLD_INGOT));
                predicted(menu, "damage", 0, 40);
                predicted(menu, "arrow_count", 0, 3);
            }
            case 8 -> {
                clear();
                var trident = put(ModEntityTypes.TRIDENT_TURRET.get(), 0);
                trident.setNoAi(true);
                archer = null;
                UpgradeMenu menu = open(trident);
                predicted(menu, "count", 0, 12);
                predicted(menu, "count", 1, 12);
                clear();
                TankerTurretEntity tanker = put(ModEntityTypes.TANKER_TURRET.get(), 0);
                tanker.setNoAi(true);
                give(Items.EMERALD, 128);
                menu = open(tanker);
                float max = tanker.getMaxHealth();
                menu.buy("hp_64", 0, 1);
                check("tanker pack gives 280", tanker.getMaxHealth() == max + 280 && have(Items.EMERALD) == 64, max + " > " + tanker.getMaxHealth());
                menu.buy("hp_1", 0, 64);
                check("64 singles give 256", tanker.getMaxHealth() == max + 280 + 256 && have(Items.EMERALD) == 0, tanker.getMaxHealth());
                check("sound comes back", !tanker.isSilent(), tanker.isSilent());
                me.closeContainer();
            }
            case 9 -> {
                clear();
                give();
                AbstractResourceVillagerEntity villager = put(ModEntityTypes.RESOURCE_VILLAGER.get(), 0);
                villager.getPersistentData().putBoolean("cvt_wave_active", true);
                me.teleportTo(0, -60, 1.5);
                me.setShiftKeyDown(true);
                me.interactOn(villager, InteractionHand.MAIN_HAND);
                check("no pick up in battle", villager.isAlive() && me.getInventory().isEmpty(), villager.isAlive());
                villager.getPersistentData().putBoolean("cvt_wave_active", false);
                me.interactOn(villager, InteractionHand.MAIN_HAND);
                check("pick up while resting", villager.isRemoved() && !me.getInventory().isEmpty(), villager.isRemoved());
                me.setShiftKeyDown(false);
                give();
            }
            case 10 -> {
                clear();
                archer = put(ModEntityTypes.VILLAGER_TURRET.get(), 0);
                archer.setNoAi(true);
                ServerPlayer guest = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes("guest".getBytes()), "Guest"));
                guest.moveTo(1, -60, 1);
                TurretFriends friends = TurretFriends.get(level.getServer());
                TurretFriends.Person person = new TurretFriends.Person(guest.getUUID(), "Guest");
                check("stranger cannot manage", !TurretOwnership.canManage(guest, archer), "");
                check("friend added once", friends.add(me.getUUID(), person) && !friends.add(me.getUUID(), person), friends.of(me.getUUID()));
                check("friend can upgrade, is not owner", TurretOwnership.canManage(guest, archer) && !TurretOwnership.isOwner(guest, archer), "");
                guest.setShiftKeyDown(true);
                guest.getInventory().clearContent();
                guest.interactOn(archer, InteractionHand.MAIN_HAND);
                check("friend cannot pick up", archer.isAlive(), archer.isAlive());
                FriendState seen = FriendState.of(0, guest, archer);
                check("friend cannot edit friends", !seen.canEdit() && seen.friends().size() == 1, seen);
                check("not yourself", !friends.add(me.getUUID(), new TurretFriends.Person(me.getUUID(), "me")), "");
                for (int i = 0; i < 10; i++) friends.add(me.getUUID(), new TurretFriends.Person(new UUID(1, i), "p" + i));
                check("up to 8 friends", friends.of(me.getUUID()).size() == 8, friends.of(me.getUUID()).size());
                CompoundTag saved = friends.save(new CompoundTag());
                try {
                    var load = TurretFriends.class.getDeclaredMethod("load", CompoundTag.class);
                    load.setAccessible(true);
                    TurretFriends loaded = (TurretFriends) load.invoke(null, saved);
                    check("saved and loaded", loaded.of(me.getUUID()).equals(friends.of(me.getUUID())), "");
                } catch (ReflectiveOperationException e) {
                    check("saved and loaded", false, e);
                }
                UpgradeMenu menu = open(archer);
                menu.changeFriend(guest.getUUID(), false);
                check("removed from the window", !TurretOwnership.canManage(guest, archer), friends.of(me.getUUID()).size());
                menu.changeFriend(new UUID(5, 5), true);
                check("someone far away is refused", friends.of(me.getUUID()).size() == 7, friends.of(me.getUUID()).size());
                for (TurretFriends.Person each : friends.of(me.getUUID())) friends.remove(me.getUUID(), each.id());
                me.closeContainer();
                clear();
                System.out.println("SHOT DONE failed=" + failed);
                step = -1;
            }
        }
    }

    /** 레벨이 올라도 셀 수 있게 모두 더한 경험치 */
    private static int total(AbstractTurretEntity turret) {
        return turret.getTurretLevel() * 1000 + turret.getXp();
    }

    private static double archerDamage() {
        double base = changmin.changmin_villager_turret.config.TurretConfig.arrowDamage() + 3 * changmin.changmin_villager_turret.config.TurretConfig.arrowDamagePerLevel();
        double speed = changmin.changmin_villager_turret.config.TurretConfig.arrowSpeed();
        return base * 0.6 * speed * 0.99;
    }

    /** 창이 미리 더한 값(costLater)과 서버가 실제로 받은 값이 같은지 */
    private static void predicted(UpgradeMenu menu, String type, int pay, int times) {
        AbstractTurretEntity turret = menu.turret();
        List<ItemStack> now = Payment.costOf(UpgradeMenu.matching(turret.previewOffers(), type).get(pay));
        Map<Item, Integer> sum = new LinkedHashMap<>();
        for (int i = 0; i < times; i++) for (ItemStack stack : turret.costLater(type, now, i)) sum.merge(stack.getItem(), stack.getCount(), Integer::sum);
        Object[] goods = sum.entrySet().stream().flatMap(e -> java.util.stream.Stream.of((Object) e.getKey(), (Object) e.getValue())).toArray();
        give(goods);
        menu.buy(type, pay, times);
        check("price of " + times + " " + type + " is right", sum.keySet().stream().allMatch(item -> have(item) == 0), sum);
        give(goods);
    }
}
