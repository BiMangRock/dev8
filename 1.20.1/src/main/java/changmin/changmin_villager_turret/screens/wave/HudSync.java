package changmin.changmin_villager_turret.screens.wave;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.resource_easy.ResourceVillagerEasyEntity;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import changmin.changmin_villager_turret.screens.net.HudState;
import changmin.changmin_villager_turret.screens.net.ScreensNetwork;
import changmin.changmin_villager_turret.screens.pad.WavePadEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** 0.5초마다 가까운 자원 수확 주민의 웨이브 상황을 플레이어 화면으로 보냅니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class HudSync {

    private static final int INTERVAL = 10;

    /** 현황판에 한 번에 보일 수 있는 주민 수. 더 많으면 가까운 주민부터 */
    private static final int MAX_ROWS = 5;

    /** 현황판이 떠 있는 플레이어. 멀어지면 한 번만 지우라고 알립니다. */
    private static final Set<UUID> SHOWN = new HashSet<>();

    private HudSync() {}

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER || event.player.tickCount % INTERVAL != 0) return;
        update((ServerPlayer) event.player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        SHOWN.remove(event.getEntity().getUUID());
    }

    public static void update(ServerPlayer player) {
        List<AbstractResourceVillagerEntity> villagers = villagersNear(player, WaveDirector.RANGE);
        if (villagers.isEmpty()) {
            if (SHOWN.remove(player.getUUID())) ScreensNetwork.send(player, HudState.NONE);
            return;
        }
        SHOWN.add(player.getUUID());
        ScreensNetwork.send(player, describe(player, villagers));
    }

    @Nullable
    public static AbstractResourceVillagerEntity nearestVillager(Entity from, double range) {
        List<AbstractResourceVillagerEntity> villagers = villagersNear(from, range);
        return villagers.isEmpty() ? null : villagers.get(0);
    }

    /** 가까운 순서 */
    private static List<AbstractResourceVillagerEntity> villagersNear(Entity from, double range) {
        List<AbstractResourceVillagerEntity> villagers = new ArrayList<>(from.level().getEntitiesOfClass(AbstractResourceVillagerEntity.class,
                from.getBoundingBox().inflate(range), villager -> villager.isAlive() && villager.distanceToSqr(from) <= range * range));
        villagers.sort(Comparator.comparingDouble(from::distanceToSqr));
        return villagers;
    }

    /** 걸어 다녀도 줄이 바뀌지 않도록 거리와 상관없는 순서로 늘어놓습니다. */
    private static List<HudState.Row> rows(List<AbstractResourceVillagerEntity> villagers) {
        if (villagers.size() < 2) return List.of();
        return villagers.stream().limit(MAX_ROWS).sorted(Comparator.comparing(Entity::getUUID)).map(HudSync::row).toList();
    }

    private static HudState.Row row(AbstractResourceVillagerEntity villager) {
        boolean combat = villager.isCombatPhase();
        return new HudState.Row(villager.getId(), combat, villager instanceof ResourceVillagerEasyEntity, WaveDirector.number(villager),
                villager.getTurretLevel(), villager.getPhaseTimer(), combat ? villager.countWaveZombies() : 0,
                List.copyOf(WaveDirector.mutations(villager)), WaveDirector.lastCleared(villager), WaveDirector.isRetry(villager), WaveDirector.isSpawnOver(villager));
    }

    private static HudState describe(Player player, List<AbstractResourceVillagerEntity> villagers) {
        AbstractResourceVillagerEntity villager = villagers.get(0);
        boolean combat = villager.isCombatPhase();
        AABB area = villager.getBoundingBox().inflate(WaveDirector.RANGE);
        double limit = ScreensConfig.DANGER_HEALTH.get();
        List<LivingEntity> hurt = !combat ? new ArrayList<>() : villager.level().getEntitiesOfClass(LivingEntity.class, area,
                e -> TurretOwnership.isOwnable(e) && e.isAlive() && e.getHealth() <= e.getMaxHealth() * limit);
        hurt.sort(Comparator.comparingDouble(e -> e.getHealth() / e.getMaxHealth()));
        List<HudState.Danger> danger = hurt.stream().limit(2)
                .map(e -> new HudState.Danger(BuiltInRegistries.ENTITY_TYPE.getId(e.getType()), e.getHealth() / e.getMaxHealth())).toList();

        return new HudState(true, combat, villager instanceof ResourceVillagerEasyEntity, WaveDirector.number(villager),
                villager.getTurretLevel(), villager.getPhaseTimer(), combat ? villager.countWaveZombies() : 0,
                List.copyOf(WaveDirector.mutations(villager)), WaveDirector.streak(villager), WaveDirector.lastCleared(villager), WaveDirector.isRetry(villager),
                danger, hurt.size() - danger.size(), WavePadEntity.standingTicks(player), WavePadEntity.requiredTicks(),
                villager.getId(), WaveDirector.isSpawnOver(villager), (int) Math.round(WaveDirector.extraHealth(villager) * 100.0D), rows(villagers));
    }
}
