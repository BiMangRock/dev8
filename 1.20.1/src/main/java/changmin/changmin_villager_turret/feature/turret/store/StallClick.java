package changmin.changmin_villager_turret.feature.turret.store;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Optional;

/** 상인이 아니라 가판대를 우클릭해도 상점이 열립니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class StallClick {

    private StallClick() {}

    @SubscribeEvent
    public static void onUse(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (!event.isUseItem() || player == null || minecraft.level == null || minecraft.gameMode == null || player.isSpectator()) return;
        if (minecraft.hitResult != null && minecraft.hitResult.getType() == HitResult.Type.ENTITY) return;

        Vec3 eye = player.getEyePosition();
        double reach = minecraft.gameMode.getPickRange();
        if (minecraft.hitResult != null && minecraft.hitResult.getType() == HitResult.Type.BLOCK) {
            reach = Math.min(reach, minecraft.hitResult.getLocation().distanceTo(eye));
        }
        Vec3 end = eye.add(player.getViewVector(1.0F).scale(reach));
        for (TurretStoreEntity store : minecraft.level.getEntitiesOfClass(TurretStoreEntity.class, player.getBoundingBox().inflate(reach + 1.5D))) {
            if (!store.isAlive() || !store.hasStall()) continue;
            Optional<Vec3> hit = store.stallBounds().clip(eye, end);
            if (hit.isEmpty()) continue;
            event.setCanceled(true);
            event.setSwingHand(true);
            if (event.getHand() == InteractionHand.MAIN_HAND) minecraft.gameMode.interact(player, store, InteractionHand.MAIN_HAND);
            return;
        }
    }
}
