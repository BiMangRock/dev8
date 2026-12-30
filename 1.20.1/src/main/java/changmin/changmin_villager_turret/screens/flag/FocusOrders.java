package changmin.changmin_villager_turret.screens.flag;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import changmin.changmin_villager_turret.screens.ScreensModule;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 집중 공격 명령. 정한 시간이 지나거나 적이 쓰러지면 끝납니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class FocusOrders {

    /** 터렛이 스스로 다른 적을 고르더라도 곧 다시 명령을 따르게 하는 간격 */
    private static final int REPEAT_TICKS = 5;

    private static final class Order {
        private final LivingEntity target;
        private final AttackMarkEntity mark;
        private int left;

        private Order(LivingEntity target, AttackMarkEntity mark, int left) {
            this.target = target;
            this.mark = mark;
            this.left = left;
        }
    }

    private static final Map<UUID, Order> ORDERS = new HashMap<>();

    private FocusOrders() {}

    static List<AbstractTurretEntity> turretsOf(UUID owner, Entity around, double range) {
        return around.level().getEntitiesOfClass(AbstractTurretEntity.class, around.getBoundingBox().inflate(range),
                turret -> turret.isAlive() && owner.equals(TurretOwnership.getOwner(turret)));
    }

    /** @return 이 적을 지금 노릴 수 있는 터렛 수 */
    static int attack(ServerPlayer player, LivingEntity target) {
        cancel(player.getUUID());
        List<AbstractTurretEntity> turrets = ableTurrets(player.getUUID(), target);
        if (turretsOf(player.getUUID(), target, ScreensConfig.FLAG_RANGE.get()).isEmpty()) return -1;
        AttackMarkEntity mark = ScreensModule.ATTACK_MARK.get().create(target.level());
        if (mark == null) return -1;
        mark.follow(target);
        target.level().addFreshEntity(mark);
        ORDERS.put(player.getUUID(), new Order(target, mark, ScreensConfig.FOCUS_SECONDS.get() * 20));
        turrets.forEach(turret -> turret.setTarget(target));
        return turrets.size();
    }

    static void cancel(UUID player) {
        Order old = ORDERS.remove(player);
        if (old != null) old.mark.discard();
    }

    /** 자기 사거리 안에 있는 터렛만 따릅니다. 멀리 있는 적을 노리느라 가까운 적을 놓치지 않게 합니다. */
    private static List<AbstractTurretEntity> ableTurrets(UUID owner, LivingEntity target) {
        List<AbstractTurretEntity> able = new ArrayList<>();
        for (AbstractTurretEntity turret : turretsOf(owner, target, ScreensConfig.FLAG_RANGE.get())) {
            if (turret instanceof HealerTurretEntity || turret.isAllyWith(target)) continue;
            double range = turret.getAttributeValue(Attributes.FOLLOW_RANGE);
            if (turret.distanceToSqr(target) <= range * range && turret.hasLineOfSight(target)) able.add(turret);
        }
        return able;
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || ORDERS.isEmpty()) return;
        ORDERS.entrySet().removeIf(entry -> {
            Order order = entry.getValue();
            if (order.target.level() != level) return false;
            if (!order.target.isAlive()) {
                order.mark.finish();
                return true;
            }
            if (--order.left <= 0 || order.target.isRemoved()) {
                order.mark.discard();
                return true;
            }
            if (order.left % REPEAT_TICKS == 0) {
                for (AbstractTurretEntity turret : ableTurrets(entry.getKey(), order.target)) {
                    if (turret.getTarget() != order.target) turret.setTarget(order.target);
                }
            }
            return false;
        });
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ORDERS.clear();
    }
}
