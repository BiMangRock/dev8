package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.roulette.net.LookSync;
import changmin.changmin_villager_turret.roulette.net.RouletteNetwork;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 룰렛 때문에 달라진 몹의 모습. 서버의 것은 몹에게 저장되고, 화면의 것은 서버가 알려 준 대로 적어 둡니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class Looks {

    private static final String TAG = "cvt_roulette_look";
    /** 화면 쪽이 아는 것 */
    private static final Int2ObjectMap<Look> SEEN = new Int2ObjectOpenHashMap<>();

    private Looks() {}

    public static Look of(Entity entity) {
        if (entity.level() == null) return Look.PLAIN;
        if (entity.level().isClientSide) return SEEN.getOrDefault(entity.getId(), Look.PLAIN);
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(TAG)) return Look.PLAIN;
        CompoundTag tag = data.getCompound(TAG);
        return new Look(tag.getFloat("Scale"), tag.getInt("Stars"), tag.getInt("Icons"));
    }

    /** 모습을 바꾸고 보이는 사람들에게 알립니다. (서버) */
    static void set(LivingEntity entity, Look look) {
        Look old = of(entity);
        if (old.equals(look)) return;
        if (look.isPlain()) {
            entity.getPersistentData().remove(TAG);
        } else {
            CompoundTag tag = new CompoundTag();
            tag.putFloat("Scale", look.scale());
            tag.putInt("Stars", look.stars());
            tag.putInt("Icons", look.icons());
            entity.getPersistentData().put(TAG, tag);
        }
        if (old.scale() != look.scale()) entity.refreshDimensions();
        RouletteNetwork.sendToWatchers(entity, new LookSync(entity.getId(), look));
    }

    public static void proud(LivingEntity entity, boolean on) {
        set(entity, of(entity).proud(on));
    }

    /** 다시 들어온 사람의 화면은 자기 모습을 모르므로, 지우고 새로 알립니다. */
    public static void forget(LivingEntity entity) {
        entity.getPersistentData().remove(TAG);
    }

    static void scale(LivingEntity entity, double scale) {
        Look look = of(entity);
        set(entity, new Look((float) scale, look.stars(), look.icons()));
    }

    public static void badge(LivingEntity entity, Look.Badge badge, boolean on) {
        Look look = of(entity);
        set(entity, new Look(look.scale(), look.stars(), on ? look.icons() | badge.bit() : look.icons() & ~badge.bit()));
    }

    static void stars(LivingEntity entity, int stars) {
        Look look = of(entity);
        set(entity, new Look(look.scale(), stars, look.icons()));
    }

    // ── 화면 쪽 ──

    public static Int2ObjectMap<Look> seen() {
        return SEEN;
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        Look look = of(event.getTarget());
        if (!look.isPlain() && event.getEntity() instanceof ServerPlayer player) RouletteNetwork.send(player, new LookSync(event.getTarget().getId(), look));
    }

    /** 맞는 몸도 그림만큼 커지거나 작아집니다. */
    @SubscribeEvent
    public static void onSize(EntityEvent.Size event) {
        if (!(event.getEntity() instanceof LivingEntity)) return;
        float scale = of(event.getEntity()).scale();
        if (scale == 1.0F) return;
        event.setNewSize(event.getNewSize().scale(scale));
        event.setNewEyeHeight(event.getNewEyeHeight() * scale);
    }
}
