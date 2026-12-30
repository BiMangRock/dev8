package cvtauto;

import changmin.changmin_villager_turret.mounts.*;
import com.mojang.brigadier.arguments.*;
import net.minecraft.commands.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 자동 시험에서만 쓰는 명령어: 탈것과 호위무사 */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret")
public class MountsCommands {
    static Entity find(CommandSourceStack s, String id) { for (var x : s.getLevel().getAllEntities()) if (net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath().equals(id)) return x; return null; }
    @SubscribeEvent public static void register(RegisterCommandsEvent e) {
        // cvt_look 종류 거리 옆각도 위각도: 그 몹의 앞을 0도로 보고 카메라 놓기
        e.getDispatcher().register(Commands.literal("cvt_look").then(Commands.argument("who", StringArgumentType.word()).then(Commands.argument("dist", DoubleArgumentType.doubleArg()).then(Commands.argument("yaw", DoubleArgumentType.doubleArg()).then(Commands.argument("pitch", DoubleArgumentType.doubleArg()).executes(c -> {
            var x = find(c.getSource(), StringArgumentType.getString(c, "who")); if (x == null) { System.out.println("SHOT look none"); return 0; }
            double d = DoubleArgumentType.getDouble(c, "dist"), p = DoubleArgumentType.getDouble(c, "pitch"); float y = (x instanceof LivingEntity l ? l.yBodyRot : x.getYRot()) + (float) DoubleArgumentType.getDouble(c, "yaw");
            Vec3 at = x.position().add(0, x.getBbHeight() * 0.5, 0).add(Vec3.directionFromRotation(-(float) p, y).scale(d)); var me = c.getSource().getServer().getPlayerList().getPlayers().get(0);
            me.connection.teleport(at.x, at.y - 1.62, at.z, y + 180, (float) p); return 1; }))))));
        // cvt_mounts: 영웅과 호위무사의 상태를 적기
        e.getDispatcher().register(Commands.literal("cvt_mounts").executes(c -> { for (var x : c.getSource().getLevel().getAllEntities()) {
            if (x instanceof MountedHero h) System.out.printf("SHOT %s lv%d %s hp%.0f/%.0f size%.2fx%.2f eye%.2f pos%.1f,%.1f,%.1f%n", net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath(), h.getHeroLevel(), h.getMount().state(), ((LivingEntity) x).getHealth(), ((LivingEntity) x).getMaxHealth(), x.getBbWidth(), x.getBbHeight(), x.getEyeHeight(), x.getX(), x.getY(), x.getZ());
            else if (x instanceof HeroGuardEntity g) System.out.printf("SHOT   %s hp%.0f/%.0f target=%s pos%.1f,%.1f,%.1f%n", g.kind.id, g.getHealth(), g.getMaxHealth(), g.getTarget() == null ? "-" : net.minecraft.world.entity.EntityType.getKey(g.getTarget().getType()).getPath(), x.getX(), x.getY(), x.getZ()); } return 1; }));
        // cvt_goddess_xp 수: 여신에게 경험치 주기
        e.getDispatcher().register(Commands.literal("cvt_goddess_xp").then(Commands.argument("n", IntegerArgumentType.integer()).executes(c -> { for (var x : c.getSource().getLevel().getAllEntities()) if (x instanceof changmin.changmin_villager_turret.feature.turret.goddess_of_flame.GoddessOfFlameEntity g) g.addXp(IntegerArgumentType.getInteger(c, "n")); return 1; })));
    }
}
