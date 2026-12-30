package cvtauto;

import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import changmin.changmin_villager_turret.screens.menu.ShopMenu;
import changmin.changmin_villager_turret.screens.net.ShopAction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** 상점 주민 시험. "call cvtauto.ShopCheck"를 부를 때마다 열린 상점에서 차례로 다른 물건을 사고 창을 닫습니다. 재료는 가방에 채워 둡니다. */
public final class ShopCheck {
    private static int step;

    public static void run(MinecraftServer server) {
        ServerPlayer p = server.getPlayerList().getPlayers().get(0);
        for (var e : p.serverLevel().getAllEntities()) if (e instanceof TurretStoreEntity s)
            System.out.println("SHOT shop stall=" + s.hasStall() + " crate=" + s.hasCrate() + " facing=" + s.stallFacing() + " base=" + s.baseAnimation() + " at " + s.position() + " body=" + s.yBodyRot);
        if (!(p.containerMenu instanceof ShopMenu m)) { System.out.println("SHOT shop 창이 안 열려 있음"); return; }
        int i = 9;
        for (var item : new net.minecraft.world.item.Item[]{Items.EMERALD, Items.COBBLESTONE, Items.SNOW_BLOCK, Items.CARVED_PUMPKIN, Items.ROTTEN_FLESH, Items.EMERALD_BLOCK, Items.DIAMOND, Items.GOLD_BLOCK, Items.IRON_BLOCK})
            p.getInventory().setItem(i++, new ItemStack(item, 64));
        Object[][] buys = {{"EGG", 0, 0}, {"TOKEN", 0, 0}, {"BARTER", 2, 0}, {"EGG", 10, 1}};
        Object[] b = buys[step++ % buys.length];
        m.handle(new ShopAction(m.containerId, ShopAction.Kind.valueOf((String) b[0]), (int) b[1], (int) b[2], 1));
        p.closeContainer();
        for (var e : p.serverLevel().getAllEntities()) if (e instanceof TurretStoreEntity s) System.out.println("SHOT shop sold=" + s.soldItem() + " paid=" + s.paidItem());
    }

    private ShopCheck() {}
}
