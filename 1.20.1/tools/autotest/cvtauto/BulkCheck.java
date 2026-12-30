package cvtauto;

import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import changmin.changmin_villager_turret.registry.ModItems;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;

import java.util.TreeMap;

/** 묶음 구매 시험. "call cvtauto.BulkCheck"를 부르면 가방에 든 것과 바닥에 떨어진 것을 찍고 재료를 다시 채웁니다. 네 번째부터는 가방을 거의 가득 채웁니다. */
public final class BulkCheck {
    private static int step;

    public static void run(MinecraftServer server) {
        ServerPlayer p = server.getPlayerList().getPlayers().get(0);
        p.setGameMode(GameType.SURVIVAL);
        var n = new TreeMap<String, Integer>();
        for (ItemStack i : p.getInventory().items) if (!i.isEmpty()) n.merge(i.getItem().toString(), i.getCount(), Integer::sum);
        int dropped = 0;
        for (var e : p.serverLevel().getAllEntities()) {
            if (e instanceof ItemEntity i) { dropped += i.getItem().getCount(); i.discard(); }
            if (e instanceof TurretStoreEntity s) System.out.println("SHOT bulk deals " + s.stock().deals().stream().map(d -> d.result() + "<" + d.cost() + " left " + d.left()).toList());
        }
        System.out.println("SHOT bulk " + step + " bag=" + n + " dropped=" + dropped);
        p.getInventory().clearContent();
        Item[] items = {Items.EMERALD, Items.COBBLESTONE, Items.ROTTEN_FLESH, Items.ROTTEN_FLESH, Items.EXPERIENCE_BOTTLE, Items.DIAMOND, Items.GOLD_BLOCK, Items.IRON_BLOCK, Items.AMETHYST_BLOCK,
                ModItems.TURRET_POINT_TOKEN_LOW.get(), ModItems.TURRET_POINT_TOKEN_LOW.get(), ModItems.TRIDENT_POINT_TOKEN_MID.get()};
        for (int i = 0; i < items.length; i++) p.getInventory().setItem(i, new ItemStack(items[i], 64));
        if (step++ >= 3) for (int i = items.length; i < 34; i++) p.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
        p.inventoryMenu.broadcastChanges();
        p.containerMenu.broadcastChanges();
    }

    private BulkCheck() {}
}
