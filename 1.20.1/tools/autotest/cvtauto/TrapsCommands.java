package cvtauto;

import changmin.changmin_villager_turret.screens.shop.Loyalty;
import changmin.changmin_villager_turret.traps.*;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.*;

/** 자동 시험에서만 쓰는 명령어: cvt_traps 상태 보기, cvt_trap_xp 함정 터렛에 경험치 주기, cvt_loyal 단골 카드에 쌓인 값 정하기(에메랄드) */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class TrapsCommands {
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("cvt_traps").executes(c -> {
            Map<String, Integer> n = new TreeMap<>(); StringBuilder s = new StringBuilder();
            for (var x : c.getSource().getLevel().getAllEntities()) {
                String id = net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath(); n.merge(id, 1, Integer::sum);
                if (x instanceof Trap t) { try { var f = Trap.class.getDeclaredField("left"); f.setAccessible(true); s.append(String.format("%s left %d @%.1f,%.1f,%.1f; ", id, f.getInt(t), x.getX(), x.getY(), x.getZ())); } catch (ReflectiveOperationException q) { throw new RuntimeException(q); } }
                else if (x instanceof TrapTurretEntity t) System.out.printf("SHOT trapper lv %d xp %d/%d hp %.1f/%.1f%n", t.getTurretLevel(), t.getXp(), t.getNeededXp(), t.getHealth(), t.getMaxHealth());
                else if (x instanceof Mob m) s.append(String.format("%s %.1f/%.1f @%.1f,%.1f,%.1f%s; ", id, m.getHealth(), m.getMaxHealth(), m.getX(), m.getY(), m.getZ(), m.getTarget() == null ? "" : " -> " + net.minecraft.world.entity.EntityType.getKey(m.getTarget().getType()).getPath()));
            }
            System.out.println("SHOT all " + n + " | " + s); return 1; }));
        e.getDispatcher().register(Commands.literal("cvt_trap_xp").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { for (var x : com.google.common.collect.Lists.newArrayList(c.getSource().getLevel().getAllEntities())) if (x instanceof TrapTurretEntity t) for (int i = 0; i < IntegerArgumentType.getInteger(c, "n"); i++) t.addXp(1); return 1; })));
        e.getDispatcher().register(Commands.literal("cvt_use").executes(c -> { var p = c.getSource().getServer().getPlayerList().getPlayers().get(0); var h = net.minecraft.world.InteractionHand.MAIN_HAND; p.getCooldowns().removeCooldown(p.getMainHandItem().getItem()); var hit = p.pick(20, 1, false);
            var r = hit instanceof net.minecraft.world.phys.BlockHitResult b && hit.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK ? p.getMainHandItem().useOn(new net.minecraft.world.item.context.UseOnContext(p, h, b)) : net.minecraft.world.InteractionResult.PASS;
            if (r == net.minecraft.world.InteractionResult.PASS) r = p.getMainHandItem().use(p.level(), p, h).getResult(); System.out.println("SHOT use " + p.getMainHandItem() + " " + r); return 1; }));
        e.getDispatcher().register(Commands.literal("cvt_pack").executes(c -> { var p = c.getSource().getServer().getPlayerList().getPlayers().get(0); for (var x : com.google.common.collect.Lists.newArrayList(c.getSource().getLevel().getAllEntities())) if (x instanceof Trap || x instanceof DecoyDummyEntity) { p.setShiftKeyDown(true); System.out.println("SHOT pack " + net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath() + " " + x.interact(p, net.minecraft.world.InteractionHand.MAIN_HAND) + " " + p.getInventory().items.stream().filter(i -> !i.isEmpty()).map(i -> i + "" + i.getTag()).toList()); } p.setShiftKeyDown(false); return 1; }));
        e.getDispatcher().register(Commands.literal("cvt_loyal").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { var p = c.getSource().getServer().getPlayerList().getPlayers().get(0); Loyalty.get(p.serverLevel()).set(p.getUUID(), IntegerArgumentType.getInteger(c, "n") * (long) Loyalty.UNIT); return 1; })));
    }
}
