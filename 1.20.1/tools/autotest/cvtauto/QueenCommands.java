package cvtauto;

import changmin.changmin_villager_turret.queen.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/** 자동 시험에서만 쓰는 명령어: cvt_queen 상태 보기, cvt_queen_xp 경험치 주기 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class QueenCommands {
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cvt_queen").executes(c -> {
            Map<String, Integer> n = new TreeMap<>();
            for (var x : c.getSource().getLevel().getAllEntities()) {
                n.merge(net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath(), 1, Integer::sum);
                if (x instanceof GoldenQueenEntity q) System.out.printf("SHOT queen lv %d xp %d/%d gold %d tier %d mount %d riding %s %s awake %s hp %.0f pos %.1f %.1f %.1f target %s%n", q.getTurretLevel(), q.getXp(), q.getNeededXp(), q.gold(), q.tier(), q.mount(), q.isRiding(), q.ride(), q.isAwake(), q.getHealth(), q.getX(), q.getY(), q.getZ(), q.getTarget() != null);
            }
            System.out.println("SHOT all " + n); return 1; }));
        e.getDispatcher().register(Commands.literal("cvt_queen_xp").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { for (var x : com.google.common.collect.Lists.newArrayList(c.getSource().getLevel().getAllEntities())) if (x instanceof GoldenQueenEntity q) for (int i = 0; i < IntegerArgumentType.getInteger(c, "n"); i++) q.addXp(1); return 1; })));
        e.getDispatcher().register(Commands.literal("cvt_queen_bribe").executes(c -> {
            try {
                var level = c.getSource().getLevel();
                var all = com.google.common.collect.Lists.newArrayList(level.getAllEntities());
                var m = BribedEntity.class.getDeclaredMethod("bribe", net.minecraft.server.level.ServerLevel.class, GoldenQueenEntity.class, net.minecraft.world.entity.LivingEntity.class);
                m.setAccessible(true);
                for (var q : all) if (q instanceof GoldenQueenEntity) for (var x : all) if (x instanceof net.minecraft.world.entity.Mob v && !(x instanceof GoldenQueenEntity)) m.invoke(null, level, q, v);
            } catch (ReflectiveOperationException x) { throw new RuntimeException(x); }
            return 1; }));
    }
}
