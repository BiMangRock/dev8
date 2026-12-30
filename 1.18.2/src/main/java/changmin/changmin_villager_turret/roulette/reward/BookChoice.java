package changmin.changmin_villager_turret.roulette.reward;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.rewards.RewardLoot;
import changmin.changmin_villager_turret.roulette.net.OfferBooks;
import changmin.changmin_villager_turret.roulette.net.RouletteNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 펼쳐 놓은 마법부여 책 가운데 하나를 고르게 합니다. 여러 번이면 하나씩 차례로 묻습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class BookChoice {

    private static final Map<UUID, Deque<List<ItemStack>>> WAITING = new HashMap<>();

    private BookChoice() {}

    static void offer(ServerPlayer player, List<ItemStack> books) {
        Deque<List<ItemStack>> queue = WAITING.computeIfAbsent(player.getUUID(), id -> new ArrayDeque<>());
        queue.add(books);
        if (queue.size() == 1) RouletteNetwork.send(player, new OfferBooks(books));
    }

    /** @param index 고르지 않고 창을 닫았으면 -1. 그때는 악마가 아무거나 하나 줍니다. */
    public static void pick(ServerPlayer player, int index) {
        Deque<List<ItemStack>> queue = WAITING.get(player.getUUID());
        if (queue == null) return;
        give(player, queue.poll(), index);
        if (queue.isEmpty()) WAITING.remove(player.getUUID());
        else RouletteNetwork.send(player, new OfferBooks(queue.peek()));
    }

    private static void give(ServerPlayer player, List<ItemStack> books, int index) {
        ItemStack book = books.get(index >= 0 && index < books.size() ? index : player.getRandom().nextInt(books.size()));
        Books.remember(player, book);
        RewardLoot.give(player, book);
        Payday.tell(player, book);
    }

    /** 고르다가 나가면 아무거나 하나씩 받습니다. */
    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Deque<List<ItemStack>> queue = WAITING.remove(event.getPlayer().getUUID());
        if (queue != null && event.getPlayer() instanceof ServerPlayer player) queue.forEach(books -> give(player, books, -1));
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        WAITING.clear();
    }
}
