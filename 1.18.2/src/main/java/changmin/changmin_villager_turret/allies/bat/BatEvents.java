package changmin.changmin_villager_turret.allies.bat;

import changmin.changmin_villager_turret.allies.AlliesEntities;
import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BatEvents {

    private BatEvents() {}

    @SubscribeEvent
    public static void attributes(EntityAttributeCreationEvent event) {
        event.put(AlliesEntities.GOLDEN_BAT.get(), GoldenBatEntity.createAttributes().build());
    }
}
