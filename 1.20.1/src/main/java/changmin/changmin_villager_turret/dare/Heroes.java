package changmin.changmin_villager_turret.dare;

import changmin.changmin_villager_turret.crane.CraneItems;
import changmin.changmin_villager_turret.dawn.DawnItems;
import changmin.changmin_villager_turret.feature.turret.goddess_of_flame.GoddessOfFlameEntity;
import changmin.changmin_villager_turret.feature.hero.healer_hero.HealerHeroEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.moth.MothItems;
import changmin.changmin_villager_turret.prism.PrismItems;
import changmin.changmin_villager_turret.queen.QueenItems;
import changmin.changmin_villager_turret.rewards.HeroTicketItem;
import changmin.changmin_villager_turret.rock.RockItems;
import changmin.changmin_villager_turret.seolya.SeolyaItems;
import changmin.changmin_villager_turret.swallow.SwallowItems;
import changmin.changmin_villager_turret.tide.TideItems;
import changmin.changmin_villager_turret.bloodmoon.BloodItems;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.function.Supplier;

/** 누가 영웅인지와, 뽑기에서 나오는 영웅 알 열 가지 */
public final class Heroes {

    public static final List<Supplier<? extends Item>> EGGS = List.of(QueenItems.EGG, MothItems.EGG, SwallowItems.EGG, CraneItems.EGG, DawnItems.EGG,
            RockItems.EGG, TideItems.EGG, BloodItems.EGG, PrismItems.EGG, SeolyaItems.EGG);

    private Heroes() {}

    public static boolean isHero(Entity entity) {
        return entity instanceof HealerHeroEntity || entity instanceof GoddessOfFlameEntity || entity instanceof AbstractTurretEntity turret && turret.ultimate() != null;
    }

    /** 영웅을 부르는 물건인지 */
    public static boolean calls(ItemStack stack) {
        return stack.getItem() instanceof HeroTicketItem || EGGS.stream().anyMatch(egg -> stack.is(egg.get()));
    }

    public static List<Mob> near(LivingEntity center, double range) {
        return center.level().getEntitiesOfClass(Mob.class, center.getBoundingBox().inflate(range), one -> one.isAlive() && isHero(one));
    }
}
