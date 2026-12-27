package cvtauto;
public class Jump { public static void run(net.minecraft.server.MinecraftServer s) { for (var x : s.overworld().getAllEntities()) if (x instanceof changmin.changmin_villager_turret.feature.zombie.assassin2.Assassin2Entity a) a.performAirJump(); } }
