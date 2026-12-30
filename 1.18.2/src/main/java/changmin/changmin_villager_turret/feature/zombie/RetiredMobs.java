package changmin.changmin_villager_turret.feature.zombie;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.roulette.Fx;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;

/**
 * 옛 모습이라 게임에서 뺀 좀비. 코드와 그림은 그대로 두고 나오는 길만 막습니다.
 * 다시 넣으려면 아래 표에서 그 줄을 false로 바꾸면 됩니다. 웨이브, 룰렛, 현황판, 스폰 알이 모두 이 표를 봅니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public enum RetiredMobs {

    CREAKING(true),
    DEMON1(true),
    ZOMBIE_COMMANDER(true);

    public final boolean retired;

    RetiredMobs(boolean retired) {
        this.retired = retired;
    }

    private RegistryObject<? extends EntityType<?>> type() {
        return switch (this) {
            case CREAKING -> ModEntityTypes.CREAKING;
            case DEMON1 -> ModEntityTypes.DEMON1;
            case ZOMBIE_COMMANDER -> ModEntityTypes.ZOMBIE_COMMANDER;
        };
    }

    public static boolean isRetired(EntityType<?> type) {
        for (RetiredMobs mob : values()) if (mob.retired && mob.type().get() == type) return true;
        return false;
    }

    /** 뺀 좀비를 부르는 룰렛 효과인지 */
    public static boolean isRetired(Fx fx) {
        return switch (fx) {
            case CREAKING_WOODS -> CREAKING.retired;
            case COMMANDER_FLAG -> ZOMBIE_COMMANDER.retired;
            default -> false;
        };
    }

    /** 뺀 좀비의 스폰 알은 크리에이티브 목록에 없습니다. */
    @Nullable
    public CreativeModeTab eggTab() {
        return this.retired ? null : CreativeModeTab.TAB_MISC;
    }

    /** 예전에 저장된 월드에 남아 있던 것도 불러올 때 사라집니다. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onJoin(EntityJoinWorldEvent event) {
        if (isRetired(event.getEntity().getType())) event.setCanceled(true);
    }
}
