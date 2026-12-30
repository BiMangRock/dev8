package changmin.changmin_villager_turret.screens.wave;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.screens.net.FoeRising;
import changmin.changmin_villager_turret.screens.net.ScreensNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** 웨이브 좀비가 땅에서 기어 나오는 동안 제자리에 붙잡아 둡니다. 그림은 screens/client/RisingGround가 그립니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class RisingFoes {

    /** 다 올라와서 걷기 시작할 때까지 */
    public static final int TICKS = 46;

    private static final UUID HOLD_ID = UUID.nameUUIDFromBytes("cvt_wave_rising".getBytes());
    /** 붙잡아 둔 좀비와 놓아줄 시각 */
    private static final Map<Mob, Long> HELD = new WeakHashMap<>();

    private RisingFoes() {}

    /** 월드에 막 넣은 좀비에게 부릅니다. 날아다니는 좀비는 그대로 나타납니다. */
    public static void start(Mob foe) {
        if (!(foe.level() instanceof ServerLevel level) || isFlying(foe.getType())) return;
        AttributeInstance speed = foe.getAttribute(Attributes.MOVEMENT_SPEED);
        // 저장되지 않는 값이라, 도중에 나갔다 들어와도 멈춰 있지 않습니다
        if (speed != null && speed.getModifier(HOLD_ID) == null) {
            speed.addTransientModifier(new AttributeModifier(HOLD_ID, "cvt_wave_rising", -1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
        HELD.put(foe, level.getGameTime() + TICKS);
        ScreensNetwork.sendToWatchers(foe, new FoeRising(foe.getId(), foe.getX(), foe.getY(), foe.getZ()));
    }

    private static boolean isFlying(EntityType<?> type) {
        return type == ModEntityTypes.ANGEL_ZOMBIE.get() || type == ModEntityTypes.RAGED_ANGEL_ZOMBIE.get() || type == ModEntityTypes.APOSTLE_OF_THE_END.get();
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || HELD.isEmpty() || !(event.level instanceof ServerLevel level)) return;
        for (Iterator<Map.Entry<Mob, Long>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Mob, Long> entry = it.next();
            Mob foe = entry.getKey();
            if (foe.level() != level || foe.isAlive() && level.getGameTime() < entry.getValue()) continue;
            AttributeInstance speed = foe.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.removeModifier(HOLD_ID);
            it.remove();
        }
    }
}
