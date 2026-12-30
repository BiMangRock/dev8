package cvtauto;
public class OpenBook { public static void run(net.minecraft.server.MinecraftServer s) { var mc = net.minecraft.client.Minecraft.getInstance(); mc.execute(() -> mc.gameMode.useItem(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND)); } }
