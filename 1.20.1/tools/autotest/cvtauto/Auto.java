package cvtauto;

import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import com.mojang.blaze3d.platform.NativeImage;
import java.nio.file.*;
import java.util.*;

/** 화면 찍기 자동 실행기. -Dcvt.auto=대본파일 일 때만 움직인다. */
@Mod.EventBusSubscriber(modid = "changmin_villager_turret", value = Dist.CLIENT)
public class Auto {
    static double mx, my;
    static final String FILE = System.getProperty("cvt.auto"); static List<String> lines; static int at, wait = 0, frames; static boolean made, gui; static long until, untilTick, t0, n0, q0, q1; static String bench; static final List<Long> times = new ArrayList<>(); static long last;
    @SubscribeEvent public static void frame(TickEvent.RenderTickEvent e) {
        if (FILE == null || e.phase != TickEvent.Phase.END) return; Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.level == null) { if (!made && mc.screen instanceof TitleScreen) { made = true; lines = new ArrayList<>(Files.readAllLines(Path.of(FILE)));
                mc.createWorldOpenFlows().createFreshLevel("fx" + System.currentTimeMillis(), new LevelSettings("fx", GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT), new net.minecraft.world.level.levelgen.WorldOptions(1, false, false), r -> r.registryOrThrow(net.minecraft.core.registries.Registries.WORLD_PRESET).getHolderOrThrow(net.minecraft.world.level.levelgen.presets.WorldPresets.FLAT).value().createWorldDimensions()); } return; }
            if (mc.player == null || !gui && mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen)) return; if (!gui && mc.screen != null) mc.setScreen(null);
            if (System.currentTimeMillis() < until || mc.level.getGameTime() < untilTick) return; if (wait-- > 0) return; wait = 0; if (at >= lines.size()) { mc.stop(); return; }
            String l = lines.get(at++).trim(); if (l.isEmpty() || l.startsWith("#")) return; String[] a = l.split(" ");
            switch (a[0]) {
                // ticks N: 게임 시간으로 N틱 기다리기, film 경로 장수 간격틱: 게임 시간에 맞춘 burst
                case "ticks" -> untilTick = mc.level.getGameTime() + Integer.parseInt(a[1]);
                case "film" -> { for (int k = Integer.parseInt(a[2]) - 1; k >= 0; k--) { lines.add(at, "ticks " + a[3]); lines.add(at, "shot " + a[1] + "_" + k + ".png"); } }
                case "wait" -> wait = Integer.parseInt(a[1]);
                case "ms" -> until = System.currentTimeMillis() + Long.parseLong(a[1]);
                case "burst" -> { int n = Integer.parseInt(a[2]), g = Integer.parseInt(a[3]); for (int k = n - 1; k >= 0; k--) { lines.add(at, "wait " + g); lines.add(at, "shot " + a[1] + "_" + k + ".png"); } }
                case "gui" -> { gui = !a[1].equals("0"); if (a[1].equals("inv")) mc.setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player, mc.level.enabledFeatures(), true)); if (!gui) mc.setScreen(null); }
                case "use" -> { for (var x : mc.level.entitiesForRendering()) if (net.minecraft.world.entity.EntityType.getKey(x.getType()).getPath().equals(a[1])) { mc.gameMode.interact(mc.player, x, net.minecraft.world.InteractionHand.MAIN_HAND); System.out.println("SHOT used " + a[1]); break; } }
                case "relog" -> AlliesCommands.relog(mc);
                // own: 지금 있는 터렛을 모두 내 것으로
                case "own" -> { var sv = mc.getSingleplayerServer(); sv.execute(() -> { var p = sv.getPlayerList().getPlayers().get(0); for (var x : p.serverLevel().getAllEntities()) if (changmin.changmin_villager_turret.feature.turret.common.TurretOwnership.isOwnable(x)) changmin.changmin_villager_turret.feature.turret.common.TurretOwnership.setOwner(x, p.getUUID(), "me"); }); wait = 3; }
                case "size" -> { mc.getWindow().setWindowed(Integer.parseInt(a[1]), Integer.parseInt(a[2])); wait = 20; }
                case "lang" -> { try { var lang = net.minecraft.client.resources.language.ClientLanguage.loadFrom(mc.getResourceManager(), java.util.List.of("en_us", a[1]), false);
                    var m = net.minecraft.client.resources.language.I18n.class.getDeclaredMethod("setLanguage", net.minecraft.locale.Language.class); m.setAccessible(true); m.invoke(null, lang); net.minecraft.locale.Language.inject(lang); } catch (ReflectiveOperationException x) { throw new RuntimeException(x); } }
                case "hud" -> mc.options.hideGui = a[1].equals("0");
                case "guiscale" -> { mc.options.guiScale().set(Integer.parseInt(a[1])); mc.resizeDisplay(); }
                // key 이름: 키 누르기 (예: key key.use, key key.changmin_villager_turret.hud)
                case "key" -> { for (var k : mc.options.keyMappings) if (k.getName().equals(a[1])) net.minecraft.client.KeyMapping.click(k.getKey()); wait = 3; }
                // click x y [버튼]: 열린 창 누르기 (GUI 칸), mouse x y: 마우스 옮기기
                case "click" -> { var w = mc.getWindow(); double x = Double.parseDouble(a[1]), y = Double.parseDouble(a[2]); mx = x; my = y; if (mc.screen != null) { mc.screen.mouseClicked(x, y, a.length > 3 ? Integer.parseInt(a[3]) : 0); if (mc.screen != null) mc.screen.mouseReleased(x, y, 0); } wait = 3; }
                case "useblock" -> { var b = new net.minecraft.core.BlockPos(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])); mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(b), net.minecraft.core.Direction.UP, b, false)); }
                // view 0|1|2: 1인칭, 뒤에서, 앞에서
                case "view" -> mc.options.setCameraType(CameraType.values()[Integer.parseInt(a[1])]);
                // call 클래스 이름: 그 클래스의 run(MinecraftServer)을 서버에서 실행
                case "call" -> { var m = Class.forName(a[1]).getMethod("run", net.minecraft.server.MinecraftServer.class); var sv = mc.getSingleplayerServer(); sv.execute(() -> { try { m.invoke(null, sv); } catch (Throwable x) { x.printStackTrace(); System.out.println("SHOT FAIL call " + x); } }); }
                case "sounds" -> SoundLog.print();
                // rejoin: 월드를 저장하고 나갔다가 다시 들어오기
                case "rejoin" -> { String name = mc.getSingleplayerServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName().toString(); mc.level.disconnect(); mc.clearLevel(); mc.setScreen(new TitleScreen()); mc.createWorldOpenFlows().loadLevel(new TitleScreen(), name); wait = 40; }
                // blk x y z: 서버의 진짜 블록과 화면의 블록
                case "blk" -> { var p = new net.minecraft.core.BlockPos(Integer.parseInt(a[1]), Integer.parseInt(a[2]), Integer.parseInt(a[3])); var sv = mc.getSingleplayerServer(); String seen = mc.level.getBlockState(p).toString(); sv.execute(() -> System.out.println("SHOT blk " + p.toShortString() + " server=" + sv.overworld().getBlockState(p) + " client=" + seen)); }
                // fps 프레임수: 한 장면의 평균 시간
                case "fps" -> { int n = Integer.parseInt(a[1]); long now = System.nanoTime(); if (n0 == 0) { n0 = now; lines.add(at, l); wait = n; } else { System.out.printf("SHOT fps %.2f ms/frame %s%n", (now - n0) / 1e6 / (n + 1), a.length > 2 ? a[2] : ""); n0 = 0; } }
                case "banner" -> { BannerCheck.run(mc, a); wait = 5; }
                case "potion" -> { PotionCheck.run(mc, a); wait = 3; }
                case "echo" -> System.out.println("SHOT " + l);
                case "fov" -> mc.options.fov().set((int) Double.parseDouble(a[1]));
                case "gfx" -> { mc.options.graphicsMode().set(GraphicsStatus.valueOf(a[1])); mc.levelRenderer.allChanged(); }
                case "init" -> { mc.options.hideGui = true; mc.options.pauseOnLostFocus = false; mc.options.framerateLimit().set(260); mc.options.enableVsync().set(false); mc.options.renderDistance().set(6); mc.options.fovEffectScale().set(0.0D); mc.options.bobView().set(false); mc.gui.getChat().clearMessages(true); }
                case "shot" -> { try (NativeImage i = Screenshot.takeScreenshot(mc.getMainRenderTarget())) { Path p = Path.of(a[1]); Files.createDirectories(p.getParent()); i.writeToFile(p);  } }
                // cam 초점x y z(1/16블록) 거리 도안yaw pitch
                case "cam" -> { double[] v = Arrays.stream(a).skip(1).mapToDouble(Double::parseDouble).toArray(); double y = Math.toRadians(v[4]), p = Math.toRadians(v[5]); double x = (v[0] + Math.sin(y) * Math.cos(p) * v[3]) / 16, h = (v[1] + Math.sin(p) * v[3]) / 16 - 60, z = (v[2] + Math.cos(y) * Math.cos(p) * v[3]) / 16; cmd(mc, String.format(Locale.ROOT, "tp @p %.4f %.4f %.4f %.3f %.3f", x, h - 1.62, z, 180 - v[4], v[5])); wait = 25; }
                default -> { cmd(mc, l); wait = 1; }
            }
        } catch (Throwable x) { x.printStackTrace(); mc.stop(); }
    }
    static void cmd(Minecraft mc, String s) { var sv = mc.getSingleplayerServer(); sv.execute(() -> { var o = new net.minecraft.commands.CommandSource() { public void sendSystemMessage(net.minecraft.network.chat.Component c) { System.out.println("CMD " + s + " => " + c.getString()); } public boolean acceptsSuccess() { return s.startsWith("data") || s.startsWith("execute"); } public boolean acceptsFailure() { return true; } public boolean shouldInformAdmins() { return false; } }; sv.getCommands().performPrefixedCommand(sv.createCommandSourceStack().withSource(o), s); }); }
}
