package cvtauto;

import changmin.changmin_villager_turret.api.BannerPower;
import changmin.changmin_villager_turret.banners.*;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** 배너 시험 명령. 대본에서 "banner 이름 ..." 으로 부르고 결과는 "SHOT banner"로 찍힌다. */
final class BannerCheck {
    static Entity find(ServerLevel l, String type) { for (Entity e : l.getAllEntities()) if (net.minecraft.world.entity.EntityType.getKey(e.getType()).getPath().equals(type)) return e; return null; }
    static void say(String s) { System.out.println("SHOT banner " + s); }
    static void run(Minecraft mc, String[] a) {
        if (a[1].equals("place")) { // place 종류 개수 x y z : 진짜 클릭으로 꽂기 (x y z는 누를 땅)
            mc.player.getInventory().setItem(mc.player.getInventory().selected, BannerItem.stackOf(BannerKind.byId(a[2]), Integer.parseInt(a[3])));
            var sv = mc.getSingleplayerServer(); int slot = mc.player.getInventory().selected; ItemStack give = mc.player.getMainHandItem().copy(); sv.execute(() -> sv.getPlayerList().getPlayers().get(0).getInventory().setItem(slot, give));
            BlockPos p = new BlockPos(Integer.parseInt(a[4]), Integer.parseInt(a[5]), Integer.parseInt(a[6]));
            say("place " + mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(p).add(0, .5, 0), Direction.UP, p, false))); return;
        }
        if (a[1].equals("dig")) { BlockPos p = new BlockPos(Integer.parseInt(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4])); say("dig " + mc.gameMode.startDestroyBlock(p, Direction.UP)); return; }
        var sv = mc.getSingleplayerServer();
        sv.execute(() -> { try { server(sv.overworld(), sv.getPlayerList().getPlayers().get(0), a); } catch (Throwable t) { t.printStackTrace(); say("FAILED " + t); } });
    }
    static void server(ServerLevel l, ServerPlayer p, String[] a) {
        switch (a[1]) {
            case "hp" -> { for (Entity e : l.getAllEntities()) if (e instanceof LivingEntity v && !(e instanceof net.minecraft.world.entity.player.Player)) say(String.format("hp %s %s %.2f/%.2f speed=%.4f fire=%d at %.1f %.1f %.1f", a.length > 2 ? a[2] : "", net.minecraft.world.entity.EntityType.getKey(e.getType()).getPath(), v.getHealth(), v.getMaxHealth(), v.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue(), v.getRemainingFireTicks(), v.getX(), v.getY(), v.getZ())); }
            // hit 때리는쪽 맞는쪽 피해
            case "hit" -> { LivingEntity by = (LivingEntity) find(l, a[2]), to = (LivingEntity) find(l, a[3]); to.invulnerableTime = 0; float h = to.getHealth(); to.hurt(by.damageSources().indirectMagic(by, by), Float.parseFloat(a[4])); say(String.format("hit %s > %s %s => %.3f", a[2], a[3], a[4], h - to.getHealth())); }
            case "xp" -> { AbstractTurretEntity t = (AbstractTurretEntity) find(l, a[2]); int sum = 0, n = Integer.parseInt(a[3]); for (int i = 0; i < n; i++) sum += BannerEffects.xp(t, 1); say("xp 1씩 " + n + "번 => " + sum); }
            case "power" -> { BlockPos b = new BlockPos(0, -60, 0); say(String.format("power luck=%.4f reward=%.4f price64=%d price3=%d price1=%d", BannerPower.luck(l, b), BannerPower.rewardBonus(l, b), BannerPower.price(l, b, 64), BannerPower.price(l, b, 3), BannerPower.price(l, b, 1))); }
            // 상점 창을 진짜로 열고 사 본다: 줄어든 재료와 늘어난 물건을 찍는다
            case "shop" -> {
                TurretStoreEntity s = (TurretStoreEntity) find(l, "turret_store"); p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL); p.teleportTo(s.getX(), s.getY(), s.getZ() + 2); s.mobInteract(p, InteractionHand.MAIN_HAND);
                var m = (changmin.changmin_villager_turret.screens.menu.ShopMenu) p.containerMenu;
                Object[][] buys = {{"EGG", 0, 0}, {"EGG", 10, 0}, {"EGG", 10, 1}, {"TOKEN", 0, 0}, {"TOKEN", 1, 0}, {"BARTER", 2, 0}, {"BARTER", 7, 0}, {"BARTER", 8, 0}, {"BARTER", 9, 0}, {"SHOT", 0, 0}, {"SHOT", 1, 0}, {"DEAL", 0, 0}};
                for (Object[] b : buys) {
                    p.getInventory().clearContent();
                    var ids = "cobblestone snow_block carved_pumpkin emerald rotten_flesh emerald_block diamond gold_block iron_block amethyst_block experience_bottle changmin_villager_turret:condensed_emerald changmin_villager_turret:turret_point_token_low changmin_villager_turret:turret_point_token_mid".split(" ");
                    for (int i = 0; i < ids.length; i++) p.getInventory().setItem(i, new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(ids[i])), 64));
                    Map<String, Integer> n = new TreeMap<>(); for (ItemStack i : p.getInventory().items) if (!i.isEmpty()) n.merge(i.getItem().toString(), -i.getCount(), Integer::sum);
                    m.handle(new changmin.changmin_villager_turret.screens.net.ShopAction(m.containerId, changmin.changmin_villager_turret.screens.net.ShopAction.Kind.valueOf((String) b[0]), (int) b[1], (int) b[2], 1));
                    for (ItemStack i : p.getInventory().items) if (!i.isEmpty()) n.merge(i.getItem().toString(), i.getCount(), Integer::sum);
                    n.values().removeIf(v -> v == 0); say("shop " + b[0] + b[1] + "/" + b[2] + " " + n);
                }
            }
            // chest: 웨이브를 깬 것으로 알리고, 나온 상자에 적힌 행운과 배수, 상자마다 배너가 나오는 비율을 찍는다
            case "chest" -> {
                var v = (changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity) find(l, "resource_villager");
                net.minecraftforge.common.MinecraftForge.EVENT_BUS.post(new changmin.changmin_villager_turret.api.WaveEvent.Ended(v, 1, 3, false, true, false, 1, false));
                for (Entity e : l.getAllEntities()) if (net.minecraft.world.entity.EntityType.getKey(e.getType()).getPath().contains("chest")) { var t = new net.minecraft.nbt.CompoundTag(); e.saveWithoutId(t); say(String.format("chest luck=%.4f multiplier=%.4f", t.getDouble("Luck"), t.getDouble("Multiplier"))); e.discard(); }
                try {
                    Class<?> tier = Class.forName("changmin.changmin_villager_turret.rewards.ChestTier");
                    var roll = Class.forName("changmin.changmin_villager_turret.rewards.RewardLoot").getDeclaredMethod("roll", tier, double.class, double.class, Random.class); roll.setAccessible(true);
                    for (Object t : tier.getEnumConstants()) for (double luck : new double[]{0, 0.4}) {
                        int third = 0, changed = 0, n = 6000; Set<String> kinds = new TreeSet<>();
                        for (int i = 0; i < n; i++) { List<ItemStack> g = (List<ItemStack>) roll.invoke(null, t, 1.0, luck, l.random); for (int k = 0; k < 3; k++) if (g.get(k).getItem() instanceof BannerItem) { kinds.add(g.get(k).getItem().toString()); if (k == 2) third++; else changed++; } }
                        say(String.format("chest %s luck %.1f: third %.3f, first two %.3f, kinds %d", t, luck, third / (double) n, changed / (double) n, kinds.size()));
                    }
                } catch (ReflectiveOperationException x) { throw new RuntimeException(x); }
            }
            // merge 개수 웅크림(0,1)
            case "merge" -> { BannerEntity b = (BannerEntity) find(l, "reward_banner"); p.setShiftKeyDown(a[3].equals("1")); ItemStack s = BannerItem.stackOf(b.kind(), Integer.parseInt(a[2])); p.setItemInHand(InteractionHand.MAIN_HAND, s); int n = b.count(); b.interact(p, InteractionHand.MAIN_HAND); say("merge " + n + " => " + b.count() + " left " + s.getCount()); p.setShiftKeyDown(false); }
            case "pull" -> { BannerEntity b = (BannerEntity) find(l, "reward_banner"); p.setShiftKeyDown(false); boolean plain = b.hurt(p.damageSources().playerAttack(p), 1); p.setShiftKeyDown(true); boolean sneak = b.hurt(p.damageSources().playerAttack(p), 1); p.setShiftKeyDown(false); say("pull plain=" + plain + " sneak=" + sneak + " removed=" + b.isRemoved()); }
            case "drops" -> { for (Entity e : l.getAllEntities()) if (e instanceof net.minecraft.world.entity.item.ItemEntity i) say("drop " + i.getItem().getHoverName().getString() + " x" + i.getItem().getCount() + " " + i.getItem().getTag()); }
            case "list" -> { for (BannerEntity b : Banners.in(l)) say(String.format("list %s %d %s r=%.2f share=%.5f", b.kind(), b.count(), b.kind().model(b.count()), BannersConfig.radius(b.count()), BannersConfig.share(b.count()))); }
            default -> say("모르는 명령 " + a[1]);
        }
    }
}
