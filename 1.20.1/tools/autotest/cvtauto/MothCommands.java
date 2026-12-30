package cvtauto;

import changmin.changmin_villager_turret.moth.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/** 자동 시험에서만 쓰는 명령어: cvt_moth 상태 보기, cvt_moth_xp 경험치 주기, cvt_moth_ready 이름: 그 기술만 바로 쓸 수 있게 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class MothCommands {
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cvt_moth").executes(c -> {
            Map<String, Integer> n = new TreeMap<>(); StringBuilder foes = new StringBuilder();
            for (var x : c.getSource().getLevel().getAllEntities()) {
                n.merge(net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath(), 1, Integer::sum);
                if (x instanceof MothWitchEntity w) System.out.printf("SHOT witch lv %d xp %d/%d hp %.1f/%.1f flying %s pos %.1f %.1f %.1f target %s%n", w.getTurretLevel(), w.getXp(), w.getNeededXp(), w.getHealth(), w.getMaxHealth(), w.isFlying(), w.getX(), w.getY(), w.getZ(), w.getTarget() != null);
                else if (x instanceof net.minecraft.world.entity.Mob m) foes.append(String.format("%s %.1f @%.1f,%.1f%s; ", net.minecraft.world.entity.EntityType.getKey(m.getType()).getPath(), m.getHealth(), m.getX(), m.getZ(), changmin.changmin_villager_turret.combat.Foes.isHeld(m) ? " held" : ""));
            }
            System.out.println("SHOT all " + n + " | " + foes); return 1; }));
        e.getDispatcher().register(Commands.literal("cvt_moth_xp").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { for (var x : com.google.common.collect.Lists.newArrayList(c.getSource().getLevel().getAllEntities())) if (x instanceof MothWitchEntity w) for (int i = 0; i < IntegerArgumentType.getInteger(c, "n"); i++) w.addXp(1); return 1; })));
        e.getDispatcher().register(Commands.literal("cvt_moth_ready").then(Commands.argument("skill", StringArgumentType.word()).executes(c -> {
            try {
                for (var x : c.getSource().getLevel().getAllEntities()) if (x instanceof MothWitchEntity w) {
                    var b = MothWitchEntity.class.getDeclaredField("brain"); b.setAccessible(true); Object brain = b.get(w);
                    for (String k : List.of("moths", "lantern", "powder", "cocoon", "chain", "moon", "flit")) { var f = brain.getClass().getDeclaredField(k + "In"); f.setAccessible(true); f.setInt(brain, k.equals(StringArgumentType.getString(c, "skill")) ? 0 : 100000); }
                }
            } catch (ReflectiveOperationException x) { throw new RuntimeException(x); }
            return 1; })));
    }
}
