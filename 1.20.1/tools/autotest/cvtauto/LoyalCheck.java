package cvtauto;

import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import changmin.changmin_villager_turret.roulette.Records;
import changmin.changmin_villager_turret.screens.menu.ShopMenu;
import changmin.changmin_villager_turret.screens.net.ShopAction;
import changmin.changmin_villager_turret.screens.net.ShopAction.Kind;
import changmin.changmin_villager_turret.screens.shop.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;

/** 상점 새 기능의 셈 시험. 상점 창을 연 채 "call cvtauto.LoyalCheck"로 부릅니다. 할인 없는 곳에서 시작합니다. */
public final class LoyalCheck {
    private static ServerPlayer p; private static ShopMenu m; private static TurretStoreEntity s;

    private static void check(String what, Object got, Object want) { System.out.println("SHOT " + (got.toString().equals(want.toString()) ? "ok " : "BAD ") + what + ": " + got + (got.toString().equals(want.toString()) ? "" : " (want " + want + ")")); }
    private static int have(Item i) { return changmin.changmin_villager_turret.screens.menu.Payment.count(p, i); }
    private static void bag(Object... stacks) { p.getInventory().clearContent(); for (int i = 0; i < stacks.length; i += 2) { int n = (int) stacks[i + 1]; while (n > 0) { p.getInventory().add(new ItemStack((Item) stacks[i], Math.min(64, n))); n -= 64; } } }
    private static void act(Kind k, int i, int o, int n) { m.handle(new ShopAction(m.containerId, k, i, o, n)); }
    private static long spent() { return Loyalty.get(p.serverLevel()).spent(p.getUUID()); }
    private static void spent(int n) { Loyalty.get(p.serverLevel()).set(p.getUUID(), n * 100L); }
    private static Item item(int tool, int tier) { return ShopCatalog.TOOLS.get(tool).result(tier).getItem(); }

    public static void run(MinecraftServer server) {
        p = server.getPlayerList().getPlayers().get(0); m = (ShopMenu) p.containerMenu;
        for (var e : p.serverLevel().getAllEntities()) if (e instanceof TurretStoreEntity t) s = t;
        spent(0);
        bag(Items.EMERALD, 200); act(Kind.TOOL, 0, 0, 3); check("가시 3번 값", have(Items.EMERALD), 188); check("가시 개수", have(item(0, 0)), 12); check("쌓임", spent(), 1200);
        act(Kind.TOOL, 7, 3, 1); check("4등급 신호탄 값", have(Items.EMERALD), 68); check("신호탄", have(item(7, 3)), 1); check("쌓임", spent(), 13200);
        act(Kind.TOOL, 7, 9, 1); act(Kind.TOOL, 99, 0, 1); act(Kind.WISH, 77, 0, 1); check("없는 번호", have(Items.EMERALD), 68);
        bag(Items.EMERALD, 100); act(Kind.TOOL, 8, 0, 1); check("구리 3% (16→16)", have(Items.EMERALD), 84);
        spent(1000); bag(Items.EMERALD, 100); act(Kind.TOOL, 8, 0, 1); check("금 10% (16→14)", have(Items.EMERALD), 86);
        act(Kind.TOOL, 8, 0, 10); check("모자라면 그대로", have(Items.EMERALD), 86);
        spent(0); bag(Items.EMERALD, 300); int[] want = {4, 8, 16, 32, 64, 62}; // 마지막은 100을 넘게 써서 구리 단골 3%
        long until = s.stock().until();
        int left = 300; for (int w : want) { act(Kind.ROLL, 0, 0, 1); left -= w; if (left < 0) left += w; check("새로 뽑기 " + w, have(Items.EMERALD), left); }
        check("때는 그대로", s.stock().until(), until);
        act(Kind.WISH, 1, 0, 1); String kept = s.stock().rare().get(1).name() + s.stock().rare().get(1).result(); bag(Items.EMERALD, 640); boolean same = true;
        for (int i = 0; i < 8; i++) { act(Kind.ROLL, 0, 0, 1); same &= (s.stock().rare().get(1).name() + s.stock().rare().get(1).result()).equals(kept); } check("찜한 물건 남음", same, true);
        ShopStock again = ShopStock.load(s.stock().save()); check("찜 저장", again.wish() + "/" + again.rollCost().getCount(), s.stock().wish() + "/" + s.stock().rollCost().getCount());
        var fresh = ShopStock.load(s.stock().save()); fresh.refresh(fresh.until() + 1, 0, p.getRandom()); check("새 물건 뒤에도 찜, 값은 처음", (fresh.rare().get(1).name() + fresh.rare().get(1).result()).equals(kept) + " " + fresh.rollCost().getCount() + " " + fresh.isRareOpen(), "true 4 false");
        s.stock().openRare(); bag(s.stock().rare().get(1).cost().getItem(), 64); act(Kind.RARE, 1, 0, 1); check("사면 찜이 풀림", s.stock().wish(), -1); act(Kind.WISH, 1, 0, 1); check("팔린 것은 못 찜", s.stock().wish(), -1);
        spent(0); bag(Items.EXPERIENCE_BOTTLE, 11, Items.ROTTEN_FLESH, 70); act(Kind.SELL_ALL, 0, 0, 1); check("한번에 팔기", have(Items.EMERALD) + " " + have(Items.EXPERIENCE_BOTTLE) + " " + have(Items.ROTTEN_FLESH), "4 3 6"); check("팔기는 안 쌓임", spent(), 0);
        bag(Items.EMERALD_BLOCK, 9); act(Kind.BARTER, 8, 0, 1); act(Kind.BARTER, 9, 0, 1); check("압축은 안 쌓임", spent() + " " + have(Items.EMERALD_BLOCK), "0 9");
        spent(2500); bag(Items.EMERALD_BLOCK, 9); act(Kind.BARTER, 8, 0, 1); act(Kind.BARTER, 9, 0, 1); check("다이아도 압축은 제값", have(Items.EMERALD_BLOCK), 9);
        spent(0); var r = Records.get(p.serverLevel()); System.out.println("SHOT perks free " + r.left(p.getUUID(), Records.Perk.FREE, p.level().getGameTime()));
        spent(880); bag(Items.EMERALD, 400, Items.DIAMOND, 20, Items.EXPERIENCE_BOTTLE, 40, Items.ROTTEN_FLESH, 100);
        var f = ShopStock.load(new net.minecraft.nbt.CompoundTag()); f.refresh(p.level().getGameTime(), 1, p.getRandom()); try { var q = TurretStoreEntity.class.getDeclaredField("stock"); q.setAccessible(true); q.set(s, f); } catch (ReflectiveOperationException x) { throw new RuntimeException(x); }
        m.broadcastChanges();
    }

    private LoyalCheck() {}
}
