package changmin.changmin_villager_turret.roulette;

import changmin.changmin_villager_turret.dare.devil.TrueDevilEntity;
import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.roulette.effect.Battle;
import changmin.changmin_villager_turret.roulette.effect.Battlefield;
import changmin.changmin_villager_turret.roulette.net.DealSync;
import changmin.changmin_villager_turret.roulette.net.RouletteNetwork;
import changmin.changmin_villager_turret.roulette.net.SignContract;
import changmin.changmin_villager_turret.roulette.reward.Payday;
import changmin.changmin_villager_turret.roulette.scene.Show;
import changmin.changmin_villager_turret.roulette.scene.Stage;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.UUID;

/** 악마의 룰렛의 진행. 웨이브가 시작되면 장면을 열고, 도장을 찍으면 계약을 걸고, 웨이브가 끝나면 거둡니다. (서버) */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class Roulette {

    private static final int SYNC_INTERVAL = 10;

    /** 주민마다 지금 열려 있는 처음 장면 */
    private static final Map<UUID, Show> SHOWS = new HashMap<>();
    /** 웨이브의 시간을 멈춘 주민 */
    private static final Set<UUID> HELD = new HashSet<>();
    /** 보상을 주는 장면처럼 웨이브를 멈추지 않는 것들 */
    private static final List<Stage> STAGES = new ArrayList<>();
    /** 청크가 내려가는 도중에 세상을 건드리면 안 되므로, 치우는 일은 다음 틱에 합니다. */
    private static final List<Runnable> LATER = new ArrayList<>();
    private static final Map<Live, Battle> BATTLES = new HashMap<>();
    /** 빈 목록을 이미 알린 플레이어에게 되풀이해서 보내지 않습니다. */
    private static final Map<UUID, Integer> TOLD = new HashMap<>();

    private Roulette() {}

    // ── 다른 묶음이 묻는 것 ──

    /** 악마의 장면이 끝날 때까지 이 주민의 웨이브는 흐르지 않습니다. */
    public static boolean isHeld(Entity villager) {
        return !HELD.isEmpty() && HELD.contains(villager.getUUID()) || TrueDevilEntity.isDueling(villager);
    }

    @Nullable
    public static Battle battle(@Nullable Live live) {
        return live == null ? null : BATTLES.get(live);
    }

    /** 이 엔티티의 자리에서 벌어지는 싸움 (서버) */
    @Nullable
    public static Battle battle(Entity near) {
        return BATTLES.isEmpty() || near.level().isClientSide ? null : BATTLES.get(Live.near(near));
    }

    @Nullable
    public static Show show(Entity villager) {
        return SHOWS.get(villager.getUUID());
    }

    public static void open(Stage stage) {
        STAGES.add(stage);
    }

    // ── 시작 ──

    @SubscribeEvent
    public static void onWaveStarted(WaveEvent.Started event) {
        if (RouletteConfig.ENABLED.get()) summon(event.villager());
    }

    /** 가까운 플레이어 앞에 악마를 부릅니다. */
    public static boolean summon(AbstractResourceVillagerEntity villager) {
        if (Live.near(villager) != null || SHOWS.containsKey(villager.getUUID())) return false;
        ServerLevel level = (ServerLevel) villager.level();
        ServerPlayer viewer = level.players().stream()
                .filter(player -> player.isAlive() && !player.isSpectator() && player.distanceToSqr(villager) <= Live.RANGE * Live.RANGE)
                .min(Comparator.comparingDouble(player -> player.distanceToSqr(villager))).orElse(null);
        if (viewer == null || SHOWS.values().stream().anyMatch(show -> show.level == level && show.isNear(viewer.position()))) return false;
        HELD.add(villager.getUUID());
        SHOWS.put(villager.getUUID(), new Show(viewer, hard -> new Roller(viewer.getRandom(), hard, Battlefield.scan(villager, viewer)),
                result -> begin(villager, result)));
        return true;
    }

    private static void begin(AbstractResourceVillagerEntity villager, Show.Result result) {
        HELD.remove(villager.getUUID());
        if (result.duel() && villager.isAlive()) TrueDevilEntity.start(villager, result.signer());
        if (result.deal() == null || result.signer() == null || !villager.isAlive()) return;
        start(villager, result.deal(), result.signer());
    }

    /** 계약을 바로 겁니다. */
    public static void start(AbstractResourceVillagerEntity villager, Deal deal, ServerPlayer signer) {
        Live old = Live.of(villager);
        if (old != null) stop(old);
        Records.get(signer.serverLevel()).setLast(signer.getUUID(), deal.fxIds());
        Live live = Live.start(villager, deal, signer.getUUID());
        Battle battle = new Battle(live);
        BATTLES.put(live, battle);
        battle.start();
        sync((ServerLevel) villager.level());
    }

    /** 심연의 한 층에 저주를 겁니다. 도장 기록과 보상은 건드리지 않습니다. */
    public static void startFloor(AbstractResourceVillagerEntity villager, Deal deal, UUID runner) {
        stopFloor(villager);
        Live live = Live.start(villager, deal, runner);
        Battle battle = new Battle(live);
        BATTLES.put(live, battle);
        battle.start();
        sync((ServerLevel) villager.level());
    }

    public static void stopFloor(AbstractResourceVillagerEntity villager) {
        Live live = Live.of(villager);
        if (live == null) return;
        stop(live);
        sync((ServerLevel) villager.level());
    }

    public static void sign(ServerPlayer player, SignContract message) {
        for (Show show : List.copyOf(SHOWS.values())) if (show.level == player.level()) show.sign(player, message.devilId(), message.hard(), message.stamps());
    }

    // ── 끝 ──

    /** 보상 상자가 놓인 다음에 거둡니다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onWaveEnded(WaveEvent.Ended event) {
        Live live = Live.of(event.villager());
        if (live == null) return;
        Battle battle = BATTLES.get(live);
        stop(live);
        if (battle != null) Payday.settle(battle, event);
        sync(event.level());
    }

    private static void stop(Live live) {
        Battle battle = BATTLES.remove(live);
        live.finish();
        if (battle != null) battle.stop();
    }

    // ── 매 틱 ──

    @SubscribeEvent
    public static void onWorldTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        List<Runnable> later = List.copyOf(LATER);
        LATER.clear();
        later.forEach(Runnable::run);
        for (Iterator<Map.Entry<UUID, Show>> it = SHOWS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Show> entry = it.next();
            if (entry.getValue().level != level) continue;
            Entity villager = level.getEntity(entry.getKey());
            if (villager == null || !villager.isAlive()) entry.getValue().end();
            else entry.getValue().tick();
            if (!entry.getValue().isOver()) continue;
            HELD.remove(entry.getKey());
            it.remove();
        }
        for (Stage stage : List.copyOf(STAGES)) if (stage.level == level) stage.tick();
        STAGES.removeIf(Stage::isOver);
        for (Live live : List.copyOf(Live.in(level))) {
            Battle battle = BATTLES.computeIfAbsent(live, Battle::new);
            if (live.villager.isAlive()) battle.tick();
            else stop(live);
        }
        if (level.getGameTime() % SYNC_INTERVAL == 0) sync(level);
    }

    private static void sync(ServerLevel level) {
        List<DealSync.Entry> entries = Live.in(level).stream().map(DealSync.Entry::of).toList();
        for (ServerPlayer player : level.players()) {
            Integer told = TOLD.put(player.getUUID(), entries.size());
            if (!entries.isEmpty() || told == null || told != 0) RouletteNetwork.send(player, new DealSync(entries));
        }
    }

    // ── 불러오기와 치우기 ──

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof AbstractResourceVillagerEntity villager) Live.restore(villager);
    }

    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof AbstractResourceVillagerEntity villager)) return;
        Show show = SHOWS.remove(villager.getUUID());
        if (show != null) LATER.add(show::end);
        HELD.remove(villager.getUUID());
        Live live = Live.of(villager);
        if (live == null) return;
        live.save();
        Battle battle = BATTLES.remove(live);
        if (battle != null) LATER.add(battle::stop);
        live.forget();
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        TOLD.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onChangeWorld(PlayerEvent.PlayerChangedDimensionEvent event) {
        TOLD.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        SHOWS.clear();
        HELD.clear();
        STAGES.clear();
        LATER.clear();
        BATTLES.clear();
        TOLD.clear();
    }
}
