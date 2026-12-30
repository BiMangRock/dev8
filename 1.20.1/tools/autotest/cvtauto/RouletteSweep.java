package cvtauto;

import changmin.changmin_villager_turret.feature.turret.common.*;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.roulette.*;
import changmin.changmin_villager_turret.roulette.effect.*;
import changmin.changmin_villager_turret.roulette.scene.*;
import com.google.common.collect.Lists;
import net.minecraft.commands.Commands;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;
import java.util.stream.*;

/** 효과를 하나씩 걸어 싸움을 빨리 감고, 무엇이 달라졌는지와 끝난 뒤에 남은 것이 없는지 적습니다. cvt_sweep 처음 끝 [틱] */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class RouletteSweep {
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cvt_sweep").then(Commands.argument("a", StringArgumentType.greedyString()).executes(c -> {
            String[] a = StringArgumentType.getString(c, "a").split(" ");
            ServerLevel level = c.getSource().getLevel();
            if (a[0].matches("\\d+")) for (int i = Integer.parseInt(a[0]); i <= Math.min(Fx.values().length - 1, Integer.parseInt(a[1])); i++) one(level, Fx.values()[i], a.length > 2 ? Integer.parseInt(a[2]) : 400);
            else for (String n : a[0].split(",")) one(level, n.equals("none") ? null : Fx.valueOf(n.toUpperCase(Locale.ROOT)), a.length > 1 ? Integer.parseInt(a[1]) : 400);
            return 1; })));
    }

    static final String[] UNITS = {"villager_turret", "healer_turret", "tanker_turret", "trident_turret", "lightning_wizard", "plasma_wizard", "bee_summoner_turret", "iron_golem_turret", "snow_golem_turret", "turret_store", "healer_hero"};

    static void clear(ServerLevel level) {
        for (Entity x : Lists.newArrayList(level.getAllEntities())) if (!(x instanceof ServerPlayer)) x.discard();
        tick(level, 2);
    }

    static void tick(ServerLevel level, int n) {
        for (int i = 0; i < n; i++) { ForgeEventFactory.onPreLevelTick(level, () -> true); level.tick(() -> true); ForgeEventFactory.onPostLevelTick(level, () -> true); }
    }

    static void one(ServerLevel level, Fx fx, int ticks) {
        try {
            clear(level);
            level.setWeatherParameters(6000, 0, false, false);
            ServerPlayer player = level.players().get(0);
            for (int i = 0; i < UNITS.length; i++) {
                CompoundTag tag = new CompoundTag(); tag.putString("id", "changmin_villager_turret:" + UNITS[i]);
                Entity unit = EntityType.loadEntityRecursive(tag, level, x -> x);
                double a = i * Math.PI * 2 / UNITS.length; unit.moveTo(Math.cos(a) * 5, -60, 12 + Math.sin(a) * 5, 0, 0);
                level.addFreshEntity(unit);
            }
            CompoundTag tag = new CompoundTag(); tag.putString("id", "changmin_villager_turret:resource_villager"); tag.putInt("TotalTicksAlive", 16800); tag.putInt("ResourceTimer", 20);
            AbstractResourceVillagerEntity villager = (AbstractResourceVillagerEntity) EntityType.loadEntityRecursive(tag, level, x -> x);
            villager.moveTo(0, -60, 12, 0, 0); level.addFreshEntity(villager);
            tick(level, 3);
            for (Entity x : level.getAllEntities()) if (x instanceof LivingEntity l && !(x instanceof ServerPlayer)) l.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 99999, 2, false, false));
            Deal deal = Deal.of(fx != null && fx.isReward(true) && !fx.isReward(false), 1, null, fx != null && fx.isBad() ? List.of(new Deal.Pick(fx, fx.onlyGrade() == 0 ? 3 : fx.onlyGrade())) : List.of(),
                    fx == null || fx.isBad() ? List.of() : List.of(new Deal.Pick(fx, fx.onlyGrade() == 0 ? 3 : fx.onlyGrade())));
            Roulette.start(villager, deal, player);
            int turrets0 = turrets(level).size();
            Map<String, Integer> most = new TreeMap<>(); Set<String> badges = new TreeSet<>(); double speed = 0, hp = 0, size = 0; int seen = 0, most0 = 0; Set<UUID> all = new HashSet<>(); double stars = 0;
            Set<String> tunits = new TreeSet<>(); double thp = 0; int tn = 0, moved = 0; Set<String> items = new TreeSet<>(), foeTags = new TreeSet<>();
            double hurt = 0;
            for (int t = 0; t < ticks; t += 10) {
                tick(level, 10);
                Map<String, Integer> now = new HashMap<>();
                for (Entity x : level.getAllEntities()) {
                    now.merge(x instanceof RouletteProp p ? "prop:" + p.model().replace("roulette/", "") : net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath(), 1, Integer::sum);
                    if (x instanceof LivingEntity l) for (Look.Badge b : Look.Badge.values()) if (Looks.of(l).has(b)) badges.add(b.name());
                }
                now.forEach((k, v) -> most.merge(k, v, Math::max));
                if (villager.isAlive()) for (Mob foe : villager.waveZombies()) if (all.add(foe.getUUID()) || t % 100 == 0) {
                    seen++; speed += foe.getAttributeValue(Attributes.MOVEMENT_SPEED); hp += foe.getMaxHealth(); size += foe.getBbHeight(); stars += Looks.of(foe).stars();
                    for (EquipmentSlot s : EquipmentSlot.values()) if (!foe.getItemBySlot(s).isEmpty()) items.add(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(foe.getItemBySlot(s).getItem()).getPath());
                    foeTags.addAll(foe.getPersistentData().getCompound("cvt_roulette_foe").getAllKeys());
                }
                for (var u : turrets(level)) { thp += u.getMaxHealth(); tn++; hurt += u.getMaxHealth() - u.getHealth(); tunits.add(String.format("%.1f", Looks.of(u).scale())); }
            }
            Live live = Live.of(villager);
            for (String k : List.of("villager_turret", "healer_turret", "tanker_turret", "trident_turret", "lightning_wizard", "plasma_wizard", "bee_summoner_turret", "iron_golem_turret", "snow_golem_turret", "resource_villager", "player", "experience_orb")) most.remove(k);
            CompoundTag notes = live == null ? null : live.notes.copy();
            int lv = turrets(level).stream().mapToInt(x -> x.getTurretLevel() * 1000 + x.getXp()).sum();
            System.out.printf("SWEEP %s foes %d avg speed %.3f hp %.1f size %.2f stars %.2f | turrets %d>%d maxhp %.1f hurt %.0f scale %s lvxp %d | badges %s items %s tags %s | most %s | timer %d notes %s effects %s%n", fx, all.size(), speed / Math.max(1, seen), hp / Math.max(1, seen), size / Math.max(1, seen), stars / Math.max(1, seen),
                    turrets0, turrets(level).size(), thp / Math.max(1, tn), hurt / Math.max(1, tn), tunits, lv, badges, items, foeTags, most, villager.getPhaseTimer(), notes, player.getActiveEffects().stream().map(x -> net.minecraftforge.registries.ForgeRegistries.MOB_EFFECTS.getKey(x.getEffect()).getPath() + x.getAmplifier() + ":" + x.getDuration()).toList());
            if (villager.isAlive()) { for (Mob foe : villager.waveZombies()) foe.discard(); villager.skipPhase(); }
            tick(level, 3);
            List<String> left = new ArrayList<>();
            for (Entity x : level.getAllEntities()) {
                if (x instanceof LivingEntity l && !l.isAlive()) continue;
                if (x instanceof RouletteProp p) left.add(p.model());
                if (x instanceof CopyEntity) left.add("copy");
                if (x instanceof LivingEntity l && !Looks.of(l).isPlain()) left.add(net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath() + Looks.of(l));
                if (TurretOwnership.isVisitor(x)) left.add("visitor " + net.minecraft.world.entity.EntityType.getKey(x.getType()));
                if (x instanceof AbstractTurretEntity t && t.isNoAi()) left.add("noai");
                if (x instanceof LivingEntity l) for (var at : List.of(Attributes.MAX_HEALTH, Attributes.MOVEMENT_SPEED, Attributes.ATTACK_DAMAGE)) if (l.getAttribute(at) != null) for (var m : l.getAttribute(at).getModifiers()) if (m.getName().contains("roulette")) left.add(net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath() + ":" + m.getName());
                for (String k : x.getPersistentData().getAllKeys()) if (k.startsWith("cvt_roulette") && !(x instanceof ServerPlayer)) left.add(net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath() + "#" + k);
            }
            if (Live.of(villager) != null) left.add("live");
            if (!left.isEmpty()) System.out.println("SWEEP LEFT " + fx + " " + left);
        } catch (Throwable x) { System.out.println("SWEEP FAIL " + fx + " " + x); x.printStackTrace(); }
    }

    static List<AbstractTurretEntity> turrets(ServerLevel level) {
        List<AbstractTurretEntity> list = new ArrayList<>(); for (Entity x : level.getAllEntities()) if (x instanceof AbstractTurretEntity t && t.isAlive()) list.add(t); return list;
    }
}
