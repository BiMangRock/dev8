package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.roulette.effect.Rules;
import changmin.changmin_villager_turret.signs.net.HarvestCue;
import changmin.changmin_villager_turret.signs.net.SignsNetwork;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** 자원 수확 주민이 전투 중에 떨어뜨리는 자원의 양을 줄입니다. (보상은 상자가 대신합니다) */
public final class HarvestDrops {

    /** 한 종류를 이만큼까지만 나눕니다. */
    private static final int MOST_PIECES = 5;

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
        List<ItemStack> given = new ArrayList<>();
        for (ItemEntity drop : drops) {
            ItemStack stack = Rules.harvested(villager, drop.getItem());
            int count = Math.min(stack.getMaxStackSize(), RewardLoot.randomRound(stack.getCount() * multiplier, villager.level().random));
            if (count <= 0) continue;
            stack = stack.copy();
            stack.setCount(count);
            given.add(stack);
        }
        if (given.isEmpty()) return;
        toss(villager, given);
        SignsNetwork.sendToWatchers(villager, new HarvestCue(villager.getId(), given));
        if (villager instanceof AnimatedUnit unit && unit.animationSet().actions().contains(UnitAnimationSet.CHEER)) unit.getAnimator().play(UnitAnimationSet.CHEER);
    }

    /** 하나씩 나누어 둘레로 포물선을 그리며 튀어나오게 합니다. */
    private static void toss(Entity villager, List<ItemStack> given) {
        List<ItemStack> pieces = new ArrayList<>();
        for (ItemStack stack : given) {
            int parts = Math.min(MOST_PIECES, stack.getCount());
            for (int i = 0; i < parts; i++) {
                ItemStack piece = stack.copy();
                piece.setCount(stack.getCount() / parts + (i < stack.getCount() % parts ? 1 : 0));
                pieces.add(piece);
            }
        }
        Level level = villager.level();
        double turn = level.random.nextDouble() * Math.PI * 2.0D;
        for (int i = 0; i < pieces.size(); i++) {
            double angle = turn + Math.PI * 2.0D * i / pieces.size(), out = 0.06D + level.random.nextDouble() * 0.04D;
            ItemEntity item = new ItemEntity(level, villager.getX(), villager.getY() + villager.getBbHeight() * 0.7D, villager.getZ(), pieces.get(i));
            item.setDeltaMovement(Math.cos(angle) * out, 0.3D + level.random.nextDouble() * 0.08D, Math.sin(angle) * out);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }
    }
}
