package cvtauto;

import changmin.changmin_villager_turret.feature.turret.common.*;
import changmin.changmin_villager_turret.roulette.*;
import changmin.changmin_villager_turret.roulette.effect.*;
import changmin.changmin_villager_turret.roulette.scene.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/**
 * 자동 시험에서만 쓰는 명령어.
 * cvt_r deal|force &lt;easy|hard&gt; &lt;횟수&gt; &lt;특별 칸 또는 -&gt; [fx:세기:번 ...] / click ROLE / sign easy 3 / best easy 4 / skip / summon / state / foes / tp x y z yaw pitch
 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class RouletteCommands {
    static AbstractResourceVillagerEntity villager(ServerLevel level) {
        for (var x : level.getAllEntities()) if (x instanceof AbstractResourceVillagerEntity v && v.isAlive()) return v;
        throw new IllegalStateException("주민 없음");
    }

    static Deal deal(String[] a) {
        List<Deal.Pick> bad = new ArrayList<>(), good = new ArrayList<>();
        for (int i = 4; i < a.length; i++) {
            String[] p = a[i].split(":");
            for (String one : p[0].split(",")) {
                Fx fx = Fx.valueOf(one.toUpperCase(Locale.ROOT));
                int grade = p.length > 1 ? Integer.parseInt(p[1]) : fx.onlyGrade();
                (fx.isBad() ? bad : good).add(new Deal.Pick(fx, fx.onlyGrade() == 0 ? Math.max(1, grade) : fx.onlyGrade(), p.length > 2 ? Integer.parseInt(p[2]) : 1));
            }
        }
        return Deal.of(a[1].equals("hard"), Integer.parseInt(a[2]), a[3].equals("-") ? null : Fx.valueOf(a[3].toUpperCase(Locale.ROOT)), bad, good);
    }

    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cvt_r").then(Commands.argument("a", StringArgumentType.greedyString()).executes(c -> {
            try { run(c.getSource().getLevel(), StringArgumentType.getString(c, "a").split(" ")); } catch (Exception x) { x.printStackTrace(); throw new RuntimeException(x); }
            return 1; })));
    }

    static void run(ServerLevel level, String[] a) throws Exception {
        ServerPlayer player = level.players().get(0);
        switch (a[0]) {
            case "deal" -> Roulette.start(villager(level), deal(a), player);
            case "force" -> System.out.println("SHOT force " + Roulette.show(villager(level)).force(player, deal(a)));
            case "special" -> { Deal deal = new Roller(net.minecraft.util.RandomSource.create(7), a[1].equals("hard"), Battlefield.scan(villager(level), player)).special(Fx.valueOf(a[3].toUpperCase(Locale.ROOT)), Integer.parseInt(a[2])); System.out.println("SHOT special " + deal + " " + Roulette.show(villager(level)).force(player, deal)); }
            case "summon" -> { System.out.println("SHOT before " + Live.in(level).size() + " lives, show " + Roulette.show(villager(level)) + ", player " + player.isAlive() + " " + player.position() + " villager " + villager(level).position()); System.out.println("SHOT summon " + Roulette.summon(villager(level))); }
            case "sign" -> { for (var x : level.getAllEntities()) if (x instanceof RouletteProp p && p.role() == RouletteProp.Role.DEVIL) Roulette.sign(player, new changmin.changmin_villager_turret.roulette.net.SignContract(p.getId(), a[1].equals("hard"), Integer.parseInt(a[2]))); }
            case "best" -> Records.get(level).setBest(player.getUUID(), a[1].equals("hard"), Integer.parseInt(a[2]));
            case "click" -> { for (var x : com.google.common.collect.Lists.newArrayList(level.getAllEntities())) if (x instanceof RouletteProp p && p.role().name().equals(a[1]) && (a.length < 3 || p.model().contains(a[2]))) { p.interact(player, net.minecraft.world.InteractionHand.MAIN_HAND); break; } }
            case "gift" -> {
                var type = Class.forName("changmin.changmin_villager_turret.roulette.reward.Gift"); var make = type.getDeclaredConstructors()[0]; make.setAccessible(true);
                var save = type.getDeclaredMethod("save", List.class); save.setAccessible(true); var tag = new net.minecraft.nbt.CompoundTag();
                Fx fx = Fx.valueOf(a[1].toUpperCase(Locale.ROOT));
                tag.put("Gifts", (net.minecraft.nbt.Tag) save.invoke(null, List.of(make.newInstance(fx, fx.onlyGrade() == 0 ? 2 : fx.onlyGrade(), 1.0D, 20))));
                Records.get(level).owe(player.getUUID(), tag);
            }
            case "hand" -> player.getMainHandItem().use(level, player, net.minecraft.world.InteractionHand.MAIN_HAND);
            case "gifts" -> gifts(level, player);
            case "off" -> RouletteConfig.ENABLED.set(false);
            case "on" -> RouletteConfig.ENABLED.set(true);
            case "skip" -> villager(level).skipPhase();
            case "tp" -> { player.stopRiding(); player.connection.teleport(d(a[1]), d(a[2]), d(a[3]), (float) d(a[4]), (float) d(a[5])); }
            case "note" -> Live.of(villager(level)).notes.putInt(a[1], Integer.parseInt(a[2]));
            case "flag" -> Live.of(villager(level)).notes.putBoolean(a[1], true);
            case "count" -> { Map<String, Integer> n = new TreeMap<>(); for (var x : level.getAllEntities()) n.merge(x instanceof RouletteProp p ? "prop:" + p.model() : net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath(), 1, Integer::sum); System.out.println("SHOT count " + n); }
            case "state" -> {
                System.out.println("SHOT player dead " + player.isDeadOrDying() + " hp " + player.getHealth() + " age " + player.tickCount + " fx " + player.getActiveEffects());
                for (var x : level.getAllEntities()) if (x instanceof AbstractResourceVillagerEntity v) {
                    Live live = Live.of(v);
                    System.out.printf("SHOT state lv %d combat %s timer %d hp %.0f foes %d held %s live %s notes %s%n", v.getTurretLevel(), v.isCombatPhase(), v.getPhaseTimer(), v.getHealth(), v.waveZombies().size(), Roulette.isHeld(v), live == null ? null : live.deal(), live == null ? null : live.notes);
                }
                Records r = Records.get(level);
                System.out.println("SHOT records easy " + r.best(player.getUUID(), false) + " hard " + r.best(player.getUUID(), true) + " kept " + r.kept(player.getUUID()) + " owed " + r.isOwed(player.getUUID()));
                Map<String, Integer> inv = new TreeMap<>(); for (var s : player.getInventory().items) if (!s.isEmpty()) inv.merge(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem()).getPath(), s.getCount(), Integer::sum);
                System.out.println("SHOT inv " + inv + " xp " + player.totalExperience);
            }
            case "foes" -> { for (var x : level.getAllEntities()) if (x instanceof Mob m && !(x instanceof AbstractTurretEntity) && !(x instanceof AbstractResourceVillagerEntity)) System.out.printf("SHOT foe %s hp %.0f/%.0f speed %.3f at %.1f %.1f %.1f size %.2f %s tag %s%n", net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath(), m.getHealth(), m.getMaxHealth(), m.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED), m.getX(), m.getY(), m.getZ(), m.getBbHeight(), Looks.of(m), m.getPersistentData()); }
            case "turrets" -> { for (var x : level.getAllEntities()) if (x instanceof AbstractTurretEntity m) System.out.printf("SHOT turret %s lv %d xp %d/%d hp %.0f/%.0f %s tag %s%n", net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath(), m.getTurretLevel(), m.getXp(), m.getNeededXp(), m.getHealth(), m.getMaxHealth(), Looks.of(m), m.getPersistentData()); }
            default -> throw new IllegalArgumentException(a[0]);
        }
    }

    /** 보상 48가지를 하나씩 꺼내 받고, 가진 것이 어떻게 바뀌는지 적습니다. */
    static void gifts(ServerLevel level, ServerPlayer player) throws Exception {
        var take = Class.forName("changmin.changmin_villager_turret.roulette.reward.Payday").getDeclaredMethod("take", ServerPlayer.class); take.setAccessible(true);
        var type = Class.forName("changmin.changmin_villager_turret.roulette.reward.Gift");
        var make = type.getDeclaredConstructors()[0]; make.setAccessible(true);
        var save = type.getDeclaredMethod("save", List.class); save.setAccessible(true);
        for (Fx fx : Fx.values()) {
            if (!fx.isReward(true)) continue;
            for (double amount : new double[]{1.0D, 3.0D}) {
                try {
                    player.getInventory().clearContent(); player.setExperienceLevels(0); player.setExperiencePoints(0); player.totalExperience = 0;
                    var sword = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD); sword.enchant(net.minecraft.world.item.enchantment.Enchantments.SHARPNESS, 3); sword.setDamageValue(900);
                    player.getInventory().add(sword);
                    player.getInventory().add(net.minecraft.world.item.EnchantedBookItem.createForEnchantment(new net.minecraft.world.item.enchantment.EnchantmentInstance(net.minecraft.world.item.enchantment.Enchantments.POWER_ARROWS, 2)));
                    player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EMERALD, 50));
                    player.getInventory().add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ROTTEN_FLESH, 64));
                    player.getInventory().add(new net.minecraft.world.item.ItemStack(changmin.changmin_villager_turret.rewards.RewardsModule.UNIVERSAL_TOKEN_LOW.get(), 40));
                    var tag = new net.minecraft.nbt.CompoundTag();
                    tag.put("Gifts", (net.minecraft.nbt.Tag) save.invoke(null, List.of(make.newInstance(fx, fx.onlyGrade() == 0 ? 2 : fx.onlyGrade(), amount, 20))));
                    Records.get(level).owe(player.getUUID(), tag);
                    take.invoke(null, player);
                    List<String> inv = new ArrayList<>();
                    for (var s : player.getInventory().items) if (!s.isEmpty()) inv.add(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem()).getPath() + (s.getCount() > 1 ? "*" + s.getCount() : "") + (s.isDamaged() ? "!" + s.getDamageValue() : "") + (s.isEnchanted() || s.is(net.minecraft.world.item.Items.ENCHANTED_BOOK) ? net.minecraft.world.item.enchantment.EnchantmentHelper.getEnchantments(s).entrySet().stream().map(x -> net.minecraftforge.registries.ForgeRegistries.ENCHANTMENTS.getKey(x.getKey()).getPath() + x.getValue()).toList() : ""));
                    System.out.println("GIFT " + fx + " x" + amount + " " + inv + " xp " + player.totalExperience);
                } catch (Exception x) { System.out.println("GIFT FAIL " + fx + " " + x + " " + x.getCause()); if (x.getCause() != null) x.getCause().printStackTrace(); }
            }
        }
        System.out.println("GIFT world " + Lists(level));
    }

    static Map<String, Integer> Lists(ServerLevel level) { Map<String, Integer> n = new TreeMap<>(); for (var x : level.getAllEntities()) n.merge(net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath(), 1, Integer::sum); return n; }

    static double d(String s) { return Double.parseDouble(s); }
}
