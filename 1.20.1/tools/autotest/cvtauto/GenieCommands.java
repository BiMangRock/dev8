package cvtauto;

import changmin.changmin_villager_turret.api.WaveMobs;
import changmin.changmin_villager_turret.genie.*;
import changmin.changmin_villager_turret.genie.wish.Mark;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** 자동 시험에서만 쓰는 명령어: 지니 램프 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class GenieCommands {
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        // cvt_genie_pick n: 모든 램프에 n번 카드를 고른 신호를 잇달아 다섯 번 보낸다 (두 번 받을 수 없는지 확인)
        e.getDispatcher().register(Commands.literal("cvt_genie_pick").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { var p = c.getSource().getServer().getPlayerList().getPlayers().get(0); for (var x : p.serverLevel().getAllEntities()) if (x instanceof GenieLampEntity l) for (int i = 0; i < 5; i++) l.pick(p, IntegerArgumentType.getInteger(c, "n")); System.out.println("SHOT picked x5"); return 1; })));
        // cvt_genie_list 이름: 지금 있는 몹과 아이템을 적는다
        e.getDispatcher().register(Commands.literal("cvt_genie_list").then(Commands.argument("tag", com.mojang.brigadier.arguments.StringArgumentType.word()).executes(c -> {
            System.out.println("SHOT time " + c.getSource().getLevel().getGameTime()); String tag = com.mojang.brigadier.arguments.StringArgumentType.getString(c, "tag"); var p = c.getSource().getServer().getPlayerList().getPlayers().get(0); Map<String, Integer> items = new TreeMap<>(), things = new TreeMap<>();
            for (var x : p.serverLevel().getAllEntities()) {
                String id = net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath();
                if (x instanceof ItemEntity i) items.merge(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(i.getItem().getItem()).getPath(), i.getItem().getCount(), Integer::sum);
                else if (x instanceof Mob m && !id.equals("slime")) { StringBuilder s = new StringBuilder(); for (Mark k : Mark.values()) if (k.isOn(m)) s.append(' ').append(k); System.out.printf(Locale.ROOT, "SHOT [%s] %s hp %.2f/%.2f at %.2f %.2f%s%s%n", tag, id, m.getHealth(), m.getMaxHealth(), m.getX(), m.getZ(), WaveMobs.isNotCounted(m) ? " uncounted" : "", s); }
                else if (x != p && !id.equals("slime")) things.merge(id, 1, Integer::sum);
            }
            System.out.println("SHOT [" + tag + "] ground " + items + " things " + things + " bag emerald " + p.getInventory().countItem(net.minecraft.world.item.Items.EMERALD) + " gold " + p.getInventory().countItem(net.minecraft.world.item.Items.GOLD_NUGGET) + "/" + p.getInventory().countItem(net.minecraft.world.item.Items.GOLD_INGOT)); return 1; })));
        // cvt_genie_hit n: 모든 좀비족이 가장 가까운 터렛을, 모든 터렛이 가장 가까운 좀비족을 n만큼 때리고 줄어든 체력을 적는다
        e.getDispatcher().register(Commands.literal("cvt_genie_hit").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { var p = c.getSource().getServer().getPlayerList().getPlayers().get(0); int n = IntegerArgumentType.getInteger(c, "n"); List<Mob> z = new ArrayList<>(), t = new ArrayList<>();
            for (var x : p.serverLevel().getAllEntities()) if (x instanceof Mob m) { if (changmin.changmin_villager_turret.zombieTribe.IZombieTribe.isZombieTribe(m)) z.add(m); else t.add(m); }
            if (!z.isEmpty() && !t.isEmpty()) { hit(z.get(0), t.get(0), n); hit(t.get(0), z.get(0), n); } return 1; })));
        // cvt_genie_wave skip: 자원 수확 주민의 웨이브 상태를 적고, skip이 1이면 이번 단계를 바로 끝낸다
        e.getDispatcher().register(Commands.literal("cvt_genie_wave").then(Commands.argument("skip", IntegerArgumentType.integer()).executes(c -> { var p = c.getSource().getServer().getPlayerList().getPlayers().get(0); for (var x : p.serverLevel().getAllEntities()) if (x instanceof changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity v) { System.out.println("SHOT wave counted " + v.countWaveZombies() + " active " + changmin.changmin_villager_turret.screens.wave.WaveDirector.isActive(v) + " cleared " + changmin.changmin_villager_turret.screens.wave.WaveDirector.lastCleared(v)); if (IntegerArgumentType.getInteger(c, "skip") == 1) v.skipPhase(); } return 1; })));
    }
    static void hit(Mob a, Mob b, float n) { b.invulnerableTime = 0; float h = b.getHealth(); b.hurt(a.damageSources().mobAttack(a), n); System.out.printf(Locale.ROOT, "SHOT hit %s -> %s %.1f took %.2f%n", net.minecraft.world.entity.EntityType.getKey(a.getType()).getPath(), net.minecraft.world.entity.EntityType.getKey(b.getType()).getPath(), n, h - b.getHealth()); }
}
