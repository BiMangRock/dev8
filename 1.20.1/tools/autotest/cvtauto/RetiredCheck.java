package cvtauto;

import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.zombie.RetiredMobs;
import changmin.changmin_villager_turret.roulette.*;
import net.minecraft.commands.Commands;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/** 자동 시험에서만 쓰는 명령어: 뺀 좀비가 웨이브와 룰렛에 나오지 않는지 봅니다. cvt_retired 뽑기 시험, cvt_retired_wave 웨이브 한 무리와 다음 단계, cvt_retired_list 지금 있는 것 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class RetiredCheck {
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cvt_retired").executes(c -> { try { draw(c.getSource().getLevel()); } catch (Exception x) { x.printStackTrace(); } return 1; }));
        e.getDispatcher().register(Commands.literal("cvt_retired_wave").executes(c -> { wave(c.getSource().getLevel()); return 1; }));
        e.getDispatcher().register(Commands.literal("cvt_retired_list").executes(c -> { list(c.getSource().getLevel()); return 1; }));
    }

    private static AbstractResourceVillagerEntity villager(ServerLevel level) {
        for (var x : level.getAllEntities()) if (x instanceof AbstractResourceVillagerEntity v) return v;
        throw new IllegalStateException("villager");
    }

    private static void list(ServerLevel level) {
        Map<String, Integer> n = new TreeMap<>(); for (var x : level.getAllEntities()) n.merge(net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath(), 1, Integer::sum);
        System.out.println("SHOT all " + n);
    }

    private static void draw(ServerLevel level) throws Exception {
        var v = villager(level); var make = AbstractResourceVillagerEntity.class.getDeclaredMethod("createRandomZombieByLevel", int.class); make.setAccessible(true);
        for (int stage = 1; stage <= 5; stage++) {
            Map<String, Integer> n = new TreeMap<>();
            for (int i = 0; i < 4000; i++) { Mob m = (Mob) make.invoke(v, stage); n.merge(m == null ? "NULL" : net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath(), 1, Integer::sum); }
            System.out.println("SHOT stage " + stage + " " + n);
        }
        for (boolean hard : new boolean[]{false, true}) {
            int most = Roller.most(hard), wrong = 0, short_ = 0, empty = 0; Set<Fx> seen = new HashSet<>();
            for (int n = 1; n <= most; n++) for (int k = 0; k < 4; k++) {
                var roller = new Roller(net.minecraft.util.RandomSource.create(n * 1000L + k), hard, new Roller.Scene(1 + (n + k) % 5, false, Set.of(), EnumSet.allOf(Fx.Home.class), true, true, true, Set.of(), Set.of()));
                Deal deal = roller.roll(n, 0.0D); if (deal.bad().size() != n) short_++; if (deal.good().isEmpty()) empty++;
                for (var p : deal.bad()) { seen.add(p.fx()); if (RetiredMobs.isRetired(p.fx())) wrong++; }
                for (int cell : roller.cells(false, deal.bad(), null)) if (RetiredMobs.isRetired(Fx.byId(cell))) wrong++;
            }
            System.out.println("SHOT roll hard " + hard + " most " + most + " seen " + seen.size() + " retired " + wrong + " short " + short_ + " empty " + empty);
        }
    }

    private static void wave(ServerLevel level) {
        var v = villager(level); v.callWave(); Map<String, Integer> n = new TreeMap<>();
        for (Mob m : v.waveZombies()) n.merge(net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath(), 1, Integer::sum);
        System.out.println("SHOT wave lv " + v.getTurretLevel() + " combat " + v.isCombatPhase() + " foes " + v.countWaveZombies() + " " + n); v.waveZombies().forEach(Mob::discard); v.skipPhase();
        System.out.println("SHOT next lv " + v.getTurretLevel() + " combat " + v.isCombatPhase() + " timer " + v.getPhaseTimer() + " foes " + v.countWaveZombies());
    }
}
