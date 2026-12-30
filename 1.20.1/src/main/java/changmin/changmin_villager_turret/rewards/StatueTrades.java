package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumMap;
import java.util.Map;

/** 상인과 조각상 바꾸기. 어떤 조각상을 내는지는 화면과 서버가 {@link #payment}로 똑같이 정합니다. */
public final class StatueTrades {

    public enum Offer {
        /** 하나 = 에메랄드 */
        EMERALDS(1),
        /** 둘 = 원하는 조각상 하나 */
        STATUE(2),
        /** 다섯 = 영웅 소환권 */
        TICKET(5);

        public final int cost;

        Offer(int cost) {
            this.cost = cost;
        }
    }

    private static final double REACH_SQR = 8.0D * 8.0D;

    private StatueTrades() {}

    /** 낼 조각상. 가장 많이 겹친 것부터 냅니다. 모자라면 빈 표 */
    public static Map<StatueKind, Integer> payment(Inventory inventory, int cost) {
        Map<StatueKind, Integer> owned = new EnumMap<>(StatueKind.class);
        for (ItemStack stack : inventory.items) {
            StatueKind kind = StatueKind.of(stack);
            if (kind != null) owned.merge(kind, stack.getCount(), Integer::sum);
        }
        Map<StatueKind, Integer> pay = new EnumMap<>(StatueKind.class);
        for (int i = 0; i < cost; i++) {
            StatueKind most = null;
            for (Map.Entry<StatueKind, Integer> entry : owned.entrySet()) {
                if (entry.getValue() > 0 && (most == null || entry.getValue() > owned.get(most))) most = entry.getKey();
            }
            if (most == null) return new EnumMap<>(StatueKind.class);
            owned.merge(most, -1, Integer::sum);
            pay.merge(most, 1, Integer::sum);
        }
        return pay;
    }

    static void trade(ServerPlayer player, Entity merchant, Offer offer, StatueKind wanted) {
        if (!(merchant instanceof TurretStoreEntity) || !merchant.isAlive() || player.distanceToSqr(merchant) > REACH_SQR || player.isSpectator()) return;
        Map<StatueKind, Integer> pay = payment(player.getInventory(), offer.cost);
        if (pay.isEmpty()) return;
        pay.forEach((kind, count) -> player.getInventory()
                .clearOrCountMatchingItems(stack -> StatueKind.of(stack) == kind, count, player.inventoryMenu.getCraftSlots()));
        RewardLoot.give(player, switch (offer) {
            case EMERALDS -> new ItemStack(Items.EMERALD, RewardsConfig.tradeEmeralds());
            case STATUE -> new ItemStack(wanted.item());
            case TICKET -> new ItemStack(player.getRandom().nextBoolean() ? RewardsModule.HERO_TICKET_HEALER.get() : RewardsModule.HERO_TICKET_GODDESS.get());
        });
        merchant.level().playSound(null, merchant.blockPosition(), ModSounds.SHOP_TRADE.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
    }
}
