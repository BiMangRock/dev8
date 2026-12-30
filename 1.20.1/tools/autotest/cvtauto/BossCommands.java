package cvtauto;

import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import changmin.changmin_villager_turret.feature.zombie.Apostle_of_the_End.ApostleOfTheEndEntity;
import com.mojang.brigadier.arguments.*;
import net.minecraft.commands.*;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.world.entity.*;
import net.minecraftforge.event.*;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/** 자동 시험에서만 쓰는 명령어: 보스에게 정한 동작 시키기, 틱마다 자리 적기 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class BossCommands {
    static final Map<Entity, Integer> TRACE = new HashMap<>(); static final Set<Entity> SEEN = new HashSet<>();
    static Object call(Object o, String name) throws Exception { for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) for (var m : c.getDeclaredMethods()) if (m.getName().equals(name) && m.getParameterCount() == 0) { m.setAccessible(true); return m.invoke(o); } throw new NoSuchMethodException(name); }
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        // cvt_foe <누구> <표적> <동작>: 스스로 판단하는 것을 끄고 동작 하나만 시킨다
        e.getDispatcher().register(Commands.literal("cvt_foe").then(Commands.argument("who", EntityArgument.entity()).then(Commands.argument("target", EntityArgument.entity()).then(Commands.argument("act", StringArgumentType.word()).executes(c -> {
            Mob foe = (Mob) EntityArgument.getEntity(c, "who"); LivingEntity target = (LivingEntity) EntityArgument.getEntity(c, "target"); String act = StringArgumentType.getString(c, "act");
            try {
                foe.goalSelector.removeAllGoals(g -> true); foe.targetSelector.removeAllGoals(g -> true); foe.setTarget(target); foe.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
                if (act.equals("summon")) { var f = ApostleOfTheEndEntity.class.getDeclaredField("pendingAngels"); f.setAccessible(true); f.setInt(foe, 1); }
                else if (!act.equals("none")) call(foe, act);
            } catch (Exception x) { System.out.println("SHOT FAIL " + x); }
            return 1; })))));
        e.getDispatcher().register(Commands.literal("cvt_boss_level").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { for (var x : c.getSource().getLevel().getAllEntities()) if (x instanceof ZombieBossEntity b) b.setBossLevel(IntegerArgumentType.getInteger(c, "n")); return 1; })));
        // cvt_hit <누구> <피해>: 보통 피해를 주고 체력이 깎였는지 적는다
        e.getDispatcher().register(Commands.literal("cvt_hit").then(Commands.argument("who", EntityArgument.entity()).then(Commands.argument("amount", FloatArgumentType.floatArg()).executes(c -> { LivingEntity x = (LivingEntity) EntityArgument.getEntity(c, "who"); float before = x.getHealth(); x.invulnerableTime = 0; x.hurt(x.damageSources().generic(), FloatArgumentType.getFloat(c, "amount")); System.out.println("SHOT hit " + before + " -> " + x.getHealth()); return 1; }))));
        e.getDispatcher().register(Commands.literal("cvt_trace").then(Commands.argument("who", EntityArgument.entity()).then(Commands.argument("ticks", IntegerArgumentType.integer()).executes(c -> { TRACE.put(EntityArgument.getEntity(c, "who"), IntegerArgumentType.getInteger(c, "ticks")); return 1; }))));
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.level.isClientSide || TRACE.isEmpty() || e.level.dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
        TRACE.entrySet().removeIf(t -> { Entity x = t.getKey(); int shots = 0; for (var s : ((net.minecraft.server.level.ServerLevel) e.level).getAllEntities()) if (!(s instanceof LivingEntity) && SEEN.add(s)) shots++;
            System.out.printf(Locale.ROOT, "SHOT trace %s %d y=%.2f z=%.2f x=%.2f ground=%b new=%d%n", net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath(), t.getValue(), x.getY() + 60, x.getZ(), x.getX(), x.onGround(), shots); t.setValue(t.getValue() - 1); return t.getValue() <= 0 || x.isRemoved(); });
    }
}
