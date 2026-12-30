package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.roulette.effect.Rules;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collection;

/** 자원 수확 주민이 전투 중에 떨어뜨리는 자원의 양을 줄입니다. (보상은 상자가 대신합니다) */
public final class HarvestDrops {

    private HarvestDrops() {}

    /** harvest가 떨어뜨리려던 물건을 모아 두었다가 설정한 비율만큼만 떨어뜨립니다. */
    public static void drop(Entity villager, Runnable harvest) {
        Collection<ItemEntity> before = villager.captureDrops(new ArrayList<>());
        Collection<ItemEntity> drops;
        try {
            harvest.run();
        } finally {
            drops = villager.captureDrops(before);
        }
        double multiplier = RewardsConfig.HARVEST_MULTIPLIER.get() * Rules.harvest(villager);
        for (ItemEntity drop : drops) {
            ItemStack stack = Rules.harvested(villager, drop.getItem());
            drop.setItem(stack);
            int count = Math.min(stack.getMaxStackSize(), RewardLoot.randomRound(stack.getCount() * multiplier, villager.level().random));
            if (count <= 0) continue;
            stack.setCount(count);
            villager.level().addFreshEntity(drop);
        }
    }
}
