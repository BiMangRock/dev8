package cvtauto;
public class OpenAdv { public static void run(net.minecraft.server.MinecraftServer s) { var mc = net.minecraft.client.Minecraft.getInstance(); mc.execute(() -> mc.setScreen(new net.minecraft.client.gui.screens.advancements.AdvancementsScreen(mc.player.connection.getAdvancements()))); } }
