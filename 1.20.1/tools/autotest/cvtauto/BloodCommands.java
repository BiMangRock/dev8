package cvtauto;

import changmin.changmin_villager_turret.bloodmoon.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/** 자동 시험에서만 쓰는 명령어: cvt_blood 상태 보기, cvt_blood_xp 경험치 주기, cvt_blood_ready 이름: 그 기술만 바로 쓸 수 있게, cvt_blood_moon n: 달 채우기 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class BloodCommands {
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cvt_blood").executes(c -> {
            Map<String, Integer> n = new TreeMap<>(); StringBuilder foes = new StringBuilder();
            for (var x : c.getSource().getLevel().getAllEntities()) {
                n.merge(net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath(), 1, Integer::sum);
                if (x instanceof BloodMoonEntity w) System.out.printf("SHOT moon %.2f hero lv %d xp %d/%d hp %.1f/%.1f running %s pos %.1f %.1f %.1f target %s%n", w.moon(), w.getTurretLevel(), w.getXp(), w.getNeededXp(), w.getHealth(), w.getMaxHealth(), w.isRunning(), w.getX(), w.getY(), w.getZ(), w.getTarget() != null);
                else if (x instanceof net.minecraft.world.entity.Mob m) foes.append(String.format("%s %.1f @%.1f,%.1f%s; ", net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath(), m.getHealth(), m.getX(), m.getZ(), changmin.changmin_villager_turret.combat.Foes.isHeld(m) ? " held" : ""));
            }
            System.out.println("SHOT all " + n + " | " + foes); return 1; }));
        e.getDispatcher().register(Commands.literal("cvt_blood_xp").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { for (var x : com.google.common.collect.Lists.newArrayList(c.getSource().getLevel().getAllEntities())) if (x instanceof BloodMoonEntity w) for (int i = 0; i < IntegerArgumentType.getInteger(c, "n"); i++) w.addXp(1); return 1; })));
        e.getDispatcher().register(Commands.literal("cvt_blood_ready").then(Commands.argument("skill", StringArgumentType.word()).executes(c -> {
            try {
                for (var x : c.getSource().getLevel().getAllEntities()) if (x instanceof BloodMoonEntity w) {
                    var b = BloodMoonEntity.class.getDeclaredField("brain"); b.setAccessible(true); Object brain = b.get(w);
                    for (String k : List.of("slash", "wave", "chain", "glide", "eclipse")) { var f = brain.getClass().getDeclaredField(k + "In"); f.setAccessible(true); f.setInt(brain, k.equals(StringArgumentType.getString(c, "skill")) ? 0 : 100000); }
                }
            } catch (ReflectiveOperationException x) { throw new RuntimeException(x); }
            return 1; })));
        // cvt_blood_moon 백분율: 달을 그만큼 채운다
        e.getDispatcher().register(Commands.literal("cvt_blood_moon").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> {
            try {
                for (var x : c.getSource().getLevel().getAllEntities()) if (x instanceof BloodMoonEntity w) {
                    var b = BloodMoonEntity.class.getDeclaredField("brain"); b.setAccessible(true); var f = b.get(w).getClass().getDeclaredField("moon"); f.setAccessible(true); f.setDouble(b.get(w), IntegerArgumentType.getInteger(c, "n") / 100.0D);
                }
            } catch (ReflectiveOperationException x) { throw new RuntimeException(x); }
            return 1; })));
    }
}
