package changmin.changmin_villager_turret.screens;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.carry.CarryMode;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 자원 수확 주민은 업그레이드 창이 없어서, 빈손으로 우클릭하면 고정과 이동이 바뀝니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class ResourceCarrySwitch {

    private static final String KEY = "changmin_villager_turret.carry.";

    private ResourceCarrySwitch() {}

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getPlayer();
        if (event.getHand() != InteractionHand.MAIN_HAND || player.isShiftKeyDown() || !event.getItemStack().isEmpty()) return;
        if (!(event.getTarget() instanceof AbstractResourceVillagerEntity villager) || !villager.isAlive()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(player.level.isClientSide));
        if (player.level.isClientSide || !TurretOwnership.canManage(player, villager)) return;
        player.displayClientMessage(change(villager), true);
    }

    private static Component change(AbstractResourceVillagerEntity villager) {
        boolean on = !CarryMode.isOn(villager);
        if (!CarryMode.setOn(villager, on)) return new TranslatableComponent(KEY + "locked", CarryMode.unlockLevel(villager));
        return on ? new TranslatableComponent(KEY + "on", (int) CarryMode.range(villager)) : new TranslatableComponent(KEY + "off");
    }
}
