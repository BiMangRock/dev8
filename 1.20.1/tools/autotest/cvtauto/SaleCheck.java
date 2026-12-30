package cvtauto;

import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import changmin.changmin_villager_turret.roulette.Records;
import changmin.changmin_villager_turret.screens.menu.ShopMenu;
import changmin.changmin_villager_turret.screens.net.ShopAction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import java.util.TreeMap;

/** 룰렛의 단골 도장과 외상 장부를 하나씩 더해 가며, 여러 개 살 때 내는 재료와 받는 개수를 찍습니다. "call cvtauto.SaleCheck" */
public final class SaleCheck {
    private static final Item[] MONEY = {Items.EMERALD, Items.COBBLESTONE, Items.ROTTEN_FLESH, Items.DIAMOND, Items.GOLD_BLOCK};

    public static void run(MinecraftServer server) {
        ServerPlayer p = server.getPlayerList().getPlayers().get(0);
        p.setGameMode(GameType.SURVIVAL);
        for (var e : com.google.common.collect.Lists.newArrayList(p.serverLevel().getAllEntities())) if (e instanceof TurretStoreEntity store) {
            Records records = Records.get(p.serverLevel());
            long now = p.level().getGameTime();
            buy(p, store, "그냥");
            records.grant(p.getUUID(), Records.Perk.SALE, now, 9999, 1);
            buy(p, store, "도장1");
            records.grant(p.getUUID(), Records.Perk.SALE, now, 9999, 4);
            buy(p, store, "도장5");
            records.grant(p.getUUID(), Records.Perk.FREE, now, 9999, 2);
            buy(p, store, "외상2");
            ShopMenu.open(p, store);
        }
    }

    private static void buy(ServerPlayer p, TurretStoreEntity store, String name) {
        Object[][] buys = {{"EGG", 0, 1}, {"EGG", 0, 10}, {"EGG", 5, 10}, {"BARTER", 0, 10}, {"BARTER", 1, 10}, {"DEAL", 0, 64}, {"EGG", 0, 64}};
        for (Object[] b : buys) {
            p.getInventory().clearContent();
            for (int i = 0; i < MONEY.length; i++) for (int k = 0; k < 3; k++) p.getInventory().setItem(i * 3 + k, new ItemStack(MONEY[i], 64));
            var before = count(p);
            ShopMenu.open(p, store);
            ((ShopMenu) p.containerMenu).handle(new ShopAction(p.containerMenu.containerId, ShopAction.Kind.valueOf((String) b[0]), (int) b[1], 0, (int) b[2]));
            var change = count(p);
            before.forEach((item, n) -> change.merge(item, -n, Integer::sum));
            change.values().removeIf(n -> n == 0);
            System.out.println("SHOT sale " + name + " " + b[0] + b[1] + " x" + b[2] + " " + change + " free " + Records.get(p.serverLevel()).left(p.getUUID(), Records.Perk.FREE, p.level().getGameTime()));
            p.closeContainer();
        }
    }

    private static TreeMap<String, Integer> count(ServerPlayer p) {
        var n = new TreeMap<String, Integer>();
        for (ItemStack i : p.getInventory().items) if (!i.isEmpty()) n.merge(i.getItem().toString(), i.getCount(), Integer::sum);
        return n;
    }

    private SaleCheck() {}
}
