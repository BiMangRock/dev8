package cvtauto;

import changmin.changmin_villager_turret.prism.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/** 자동 시험에서만 쓰는 명령어: cvt_prism 상태 보기, cvt_prism_xp 경험치 주기, cvt_prism_ready 이름: 그 기술만 바로 쓸 수 있게 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class PrismCommands {
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cvt_prism").executes(c -> {
            Map<String, Integer> n = new TreeMap<>(); StringBuilder foes = new StringBuilder();
            for (var x : c.getSource().getLevel().getAllEntities()) {
                n.merge(net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath(), 1, Integer::sum);
                if (x instanceof PrismMageEntity w) System.out.printf("SHOT hero lv %d xp %d/%d hp %.1f/%.1f running %s lights %d pos %.1f %.1f %.1f target %s%n", w.getTurretLevel(), w.getXp(), w.getNeededXp(), w.getHealth(), w.getMaxHealth(), w.isRunning(), w.lights(), w.getX(), w.getY(), w.getZ(), w.getTarget() != null);
                else if (x instanceof net.minecraft.world.entity.Mob m) foes.append(String.format("%s %.1f @%.1f,%.1f%s; ", net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath(), m.getHealth(), m.getX(), m.getZ(), changmin.changmin_villager_turret.combat.Foes.isHeld(m) ? " held" : ""));
            }
            System.out.println("SHOT all " + n + " | " + foes); return 1; }));
        e.getDispatcher().register(Commands.literal("cvt_prism_xp").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { for (var x : com.google.common.collect.Lists.newArrayList(c.getSource().getLevel().getAllEntities())) if (x instanceof PrismMageEntity w) for (int i = 0; i < IntegerArgumentType.getInteger(c, "n"); i++) w.addXp(1); return 1; })));
        e.getDispatcher().register(Commands.literal("cvt_prism_ready").then(Commands.argument("skill", StringArgumentType.word()).executes(c -> {
            try {
                for (var x : c.getSource().getLevel().getAllEntities()) if (x instanceof PrismMageEntity w) {
                    var b = PrismMageEntity.class.getDeclaredField("brain"); b.setAccessible(true); Object brain = b.get(w);
                    for (String k : List.of("split", "prisms", "flash", "ultimate", "drift")) { var f = brain.getClass().getDeclaredField(k + "In"); f.setAccessible(true); f.setInt(brain, k.equals(StringArgumentType.getString(c, "skill")) ? 0 : 100000); }
                }
            } catch (ReflectiveOperationException x) { throw new RuntimeException(x); }
            return 1; })));
        // cvt_prism_turn n: 다음 궁극기 차례, cvt_prism_lights n: 켜진 색 조각 수
        e.getDispatcher().register(Commands.literal("cvt_prism_turn").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> {
            try { for (var x : c.getSource().getLevel().getAllEntities()) if (x instanceof PrismMageEntity w) { var b = PrismMageEntity.class.getDeclaredField("brain"); b.setAccessible(true); var f = b.get(w).getClass().getDeclaredField("turn"); f.setAccessible(true); f.setInt(b.get(w), IntegerArgumentType.getInteger(c, "n")); } } catch (ReflectiveOperationException x) { throw new RuntimeException(x); }
            return 1; })));
        e.getDispatcher().register(Commands.literal("cvt_prism_lights").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> {
            try { var m = PrismMageEntity.class.getDeclaredMethod("setLights", int.class); m.setAccessible(true); for (var x : c.getSource().getLevel().getAllEntities()) if (x instanceof PrismMageEntity w) m.invoke(w, IntegerArgumentType.getInteger(c, "n")); } catch (ReflectiveOperationException x) { throw new RuntimeException(x); }
            return 1; })));
    }
}
