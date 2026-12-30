package changmin.changmin_villager_turret.genie.wish;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.genie.GenieConfig;
import changmin.changmin_villager_turret.screens.wave.TurretStats;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** 소원이 걸린 동안의 효과 (서버) */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class MarkEvents {

    /** 빨라진 터렛이 모아 둔 덤 시간. 1이 되면 한 틱을 더 움직입니다. */
    private static final Map<AbstractTurretEntity, Double> SPARE = new WeakHashMap<>();

    private MarkEvents() {}

    @SubscribeEvent
    public static void onUpdate(LivingEvent.LivingUpdateEvent event) {
        LivingEntity entity = event.getEntityLiving();
        if (entity.level.isClientSide || !entity.isAlive()) return;
        if (Mark.ICE.isOn(entity)) {
            stayFrozen(entity);
            event.setCanceled(true);
        } else if (entity instanceof AbstractTurretEntity turret && Mark.SPEED.isOn(turret)) {
            double spare = SPARE.getOrDefault(turret, 0.0D) + GenieConfig.SPEED_PERCENT.get() / 100.0D;
            for (; spare >= 1.0D; spare--) turret.aiStep();
            SPARE.put(turret, spare);
        }
    }

    /** 몸 전체의 시간을 멈춥니다. 맞은 뒤의 무적 시간만 흐르게 해서 얼어 있을 때도 계속 때릴 수 있습니다. */
    private static void stayFrozen(LivingEntity entity) {
        entity.setDeltaMovement(Vec3.ZERO);
        if (entity.invulnerableTime > 0) entity.invulnerableTime--;
        if (entity.hurtTime > 0) entity.hurtTime--;
    }

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntityLiving();
        if (victim.level.isClientSide) return;
        double amount = event.getAmount();
        AbstractTurretEntity turret = TurretStats.resolve(event.getSource().getEntity());
        if (turret != null && Mark.POWER.isOn(turret)) amount *= 1.0D + GenieConfig.POWER_PERCENT.get() / 100.0D;
        if (event.getSource().getEntity() instanceof LivingEntity attacker && Mark.MASK.isOn(attacker)) {
            amount *= 1.0D + GenieConfig.MASK_PERCENT.get() / 100.0D;
        }
        if (Mark.SHIELD.isOn(victim)) amount *= 1.0D - GenieConfig.SHIELD_PERCENT.get() / 100.0D;
        event.setAmount((float) amount);
    }

    /** 여우 가면: 다른 보상까지 모두 정해진 뒤에 배로 늘립니다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity victim = event.getEntityLiving();
        if (victim.level.isClientSide || !Mark.MASK.isOn(victim)) return;
        List<ItemEntity> extra = new ArrayList<>();
        for (int i = 1; i < GenieConfig.MASK_REWARD.get(); i++) {
            for (ItemEntity drop : event.getDrops()) {
                ItemStack copy = drop.getItem().copy();
                ItemEntity more = new ItemEntity(victim.level, drop.getX(), drop.getY(), drop.getZ(), copy);
                more.setDefaultPickUpDelay();
                extra.add(more);
            }
        }
        event.getDrops().addAll(extra);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onExperience(LivingExperienceDropEvent event) {
        LivingEntity victim = event.getEntityLiving();
        if (!victim.level.isClientSide && Mark.MASK.isOn(victim)) {
            event.setDroppedExperience(event.getDroppedExperience() * GenieConfig.MASK_REWARD.get());
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof LivingEntity entity && event.getPlayer() instanceof ServerPlayer player) {
            for (Mark mark : Mark.values()) mark.tell(entity, player);
        }
    }
}
