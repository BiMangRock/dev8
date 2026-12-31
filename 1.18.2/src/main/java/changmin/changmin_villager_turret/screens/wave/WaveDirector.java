package changmin.changmin_villager_turret.screens.wave;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.dare.abyss.AbyssGateEntity;
import changmin.changmin_villager_turret.dare.abyss.AbyssRun;
import changmin.changmin_villager_turret.api.WaveMutation;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.roulette.effect.Rules;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import changmin.changmin_villager_turret.screens.net.ScreensNetwork;
import changmin.changmin_villager_turret.screens.net.WaveBanner;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Supplier;
import java.util.UUID;

/**
 * 웨이브 진행 (자원 수확 주민 하나가 웨이브 하나를 맡습니다)
 *
 *  - 시작: 웨이브 번호 +1, 변이 1~2개, 주변 터렛의 "이번 웨이브" 기록 초기화
 *  - 전투 중: 변이 효과
 *  - 마지막 30초: 새 좀비가 나오지 않습니다.
 *  - 5단계 반복: 반복할 때마다 좀비의 체력과 수가 늘고, 5번마다 보스 웨이브가 옵니다.
 *  - 주민이 쓰러지면: 웨이브 실패. 날씨가 돌아오고 남은 좀비도 떠납니다.
 *  - 못 막으면: 쉬고 나서(또는 RE 발판에 서면) 같은 단계, 같은 번호의 웨이브를 다시 합니다.
 *  - 끝: 남은 좀비가 3마리 이하면 깬 것. 보상은 {@link WaveEvent.Ended}를 듣는 쪽이 줍니다.
 *
 * 상태는 주민의 persistentData에 저장되어 재접속해도 이어집니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class WaveDirector {

    public static final double RANGE = 64.0D;

    private static final String ACTIVE = "cvt_wave_active";
    private static final String NUMBER = "cvt_wave_num";
    private static final String MUTATIONS = "cvt_wave_muts";
    private static final String STREAK = "cvt_wave_combo";
    private static final String LOST = "cvt_wave_lost";
    private static final String EARLY = "cvt_wave_early";
    private static final String WEATHER = "cvt_wave_weather";
    private static final String DAY_TIME = "cvt_wave_day_time";
    private static final String RESULT = "cvt_wave_result";
    private static final String BOSS = "cvt_wave_boss";
    private static final String RETRY = "cvt_wave_retry";
    private static final String STARTS = "cvt_wave_starts";

    /** 웨이브를 막아 냈을 때 함께 기뻐하는 거리 */
    private static final double CHEER_RANGE = 16.0D;

    /** 주민이 쓰러지기 시작하고 이만큼 지나면 남은 좀비가 떠납니다. */
    public static final int LEAVE_TICKS = 24;
    private static final int LAST_STAGE = 5;

    private static final long MIDNIGHT = 18000L;
    /** 영원히 이어지는 효과 대신 쓰는 긴 시간 (1.18.2에는 무한 시간이 없음) */
    private static final int LONG = 20 * 60 * 30;

    private static final UUID RUSH_ID = UUID.nameUUIDFromBytes("cvt_wave_rush".getBytes());
    private static final UUID BLOOD_ID = UUID.nameUUIDFromBytes("cvt_wave_blood".getBytes());
    private static final UUID HORDE_ID = UUID.nameUUIDFromBytes("cvt_wave_horde".getBytes());
    private static final UUID ELITE_HEALTH_ID = UUID.nameUUIDFromBytes("cvt_wave_elite_health".getBytes());
    private static final UUID REPEAT_ID = UUID.nameUUIDFromBytes("cvt_wave_repeat".getBytes());
    private static final UUID ELITE_DAMAGE_ID = UUID.nameUUIDFromBytes("cvt_wave_elite_damage".getBytes());

    /** 쓰러지는 중이라 곧 남은 좀비를 보낼 주민 */
    private static final Set<UUID> FALLEN = new HashSet<>();

    private WaveDirector() {}

    // ── 조회 ──

    public static boolean isActive(Entity villager) {
        return villager.getPersistentData().getBoolean(ACTIVE);
    }

    /** 지금 웨이브 번호. 쉬는 시간에는 방금 끝난 웨이브 */
    public static int number(Entity villager) {
        return villager.getPersistentData().getInt(NUMBER);
    }

    public static int streak(Entity villager) {
        return villager.getPersistentData().getInt(STREAK);
    }

    /** 심연에서 나올 때, 안내판에 막았다고 나올지 */
    public static void setCleared(Entity villager, boolean cleared) {
        villager.getPersistentData().putBoolean(RESULT, cleared);
    }

    /** 방금 끝난 웨이브를 깼는지 */
    public static boolean lastCleared(Entity villager) {
        return villager.getPersistentData().getBoolean(RESULT);
    }

    /** 방금 웨이브를 못 막아서, 다음에 같은 단계를 다시 하는지 */
    public static boolean isRetry(Entity villager) {
        return villager.getPersistentData().getBoolean(RETRY);
    }

    /** 이 주민이 웨이브를 시작한 횟수. 같은 단계를 다시 해도 늘어납니다. */
    public static int starts(Entity villager) {
        return villager.getPersistentData().getInt(STARTS);
    }

    public static Set<WaveMutation> mutations(Entity villager) {
        Set<WaveMutation> set = EnumSet.noneOf(WaveMutation.class);
        if (!isActive(villager)) return set;
        ListTag list = villager.getPersistentData().getList(MUTATIONS, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            WaveMutation mutation = WaveMutation.byId(list.getString(i));
            if (mutation != null) set.add(mutation);
        }
        return set;
    }

    /** 소환 수와 최대 수 배율 (물량 공세 2배, 정예 절반) */
    public static double countMultiplier(Entity villager) {
        Set<WaveMutation> mutations = mutations(villager);
        double multiplier = Rules.foes(villager);
        if (mutations.contains(WaveMutation.HORDE)) return 2.0D * multiplier;
        if (mutations.contains(WaveMutation.ELITE)) return 0.5D * multiplier;
        return multiplier;
    }

    // ── 5단계 반복 ──

    /** 5단계를 몇 번째 하는 중인지 (처음이 1). 5단계 전에는 0 */
    public static int repeat(AbstractResourceVillagerEntity villager) {
        return villager.getTurretLevel() < LAST_STAGE ? 0 : Math.max(1, number(villager) - LAST_STAGE + 1);
    }

    /** 반복으로 늘어난 좀비 체력의 비율 */
    public static double extraHealth(AbstractResourceVillagerEntity villager) {
        if (AbyssRun.isOn(villager)) return AbyssRun.extraHealth(villager);
        return Math.min(ScreensConfig.REPEAT_HEALTH_MAX.get(), ScreensConfig.REPEAT_HEALTH.get() * Math.max(0, repeat(villager) - 1));
    }

    /** 반복으로 늘어난, 한꺼번에 있을 수 있는 좀비 수 */
    public static int extraFoes(AbstractResourceVillagerEntity villager) {
        if (AbyssRun.isOn(villager)) return AbyssRun.extraFoes(villager);
        return Math.min(ScreensConfig.REPEAT_COUNT_MAX.get(), ScreensConfig.REPEAT_COUNT.get() * Math.max(0, repeat(villager) - 1));
    }

    private static boolean isBossWave(AbstractResourceVillagerEntity villager) {
        int every = ScreensConfig.BOSS_EVERY.get();
        int repeat = repeat(villager);
        return every > 0 && repeat > 0 && repeat % every == 0;
    }

    /** 이번 웨이브에 아직 나오지 않은 보스가 있으면 꺼냅니다. */
    public static boolean takeBoss(Entity villager) {
        CompoundTag data = villager.getPersistentData();
        boolean waiting = data.getBoolean(BOSS);
        data.remove(BOSS);
        return waiting;
    }

    /** 끝나기 직전이라 새 좀비가 더 나오지 않는지 */
    public static boolean isSpawnOver(AbstractResourceVillagerEntity villager) {
        return villager.isCombatPhase() && villager.getPhaseTimer() <= ScreensConfig.STOP_SPAWN_SECONDS.get() * 20;
    }

    public static List<ServerPlayer> playersNear(Entity villager) {
        List<ServerPlayer> players = new ArrayList<>();
        for (ServerPlayer player : ((ServerLevel) villager.level).players()) {
            if (player.distanceToSqr(villager) <= RANGE * RANGE) players.add(player);
        }
        return players;
    }

    private static void playToAll(Entity villager, Supplier<SoundEvent> sound) {
        for (ServerPlayer player : playersNear(villager)) player.playNotifySound(sound.get(), SoundSource.NEUTRAL, 0.8F, 1.0F);
    }

    // ── 진행 ──

    /** 쉬는 시간을 끝내고 다음 웨이브(못 막았으면 같은 웨이브)를 바로 시작합니다. (시작 발판) */
    public static boolean startEarly(AbstractResourceVillagerEntity villager) {
        if (villager.isCombatPhase() || isActive(villager) || AbyssRun.isOn(villager)) return false;
        villager.getPersistentData().putBoolean(EARLY, true);
        villager.skipPhase();
        return true;
    }

    /** 자원 수확 주민이 매 틱 부릅니다. (서버) */
    public static void tick(AbstractResourceVillagerEntity villager) {
        if (!villager.isAlive()) return; // 쓰러지는 동안 새 웨이브가 시작되지 않게 합니다
        ServerLevel level = (ServerLevel) villager.level;
        boolean combat = villager.isCombatPhase();
        boolean active = isActive(villager);
        if (combat && !active) {
            start(level, villager);
        } else if (!combat && active) {
            end(level, villager);
        } else if (combat) {
            tickEffects(level, villager);
        }
    }

    private static void start(ServerLevel level, AbstractResourceVillagerEntity villager) {
        CompoundTag data = villager.getPersistentData();
        Random random = villager.getRandom();
        int number = Math.max(1, data.getInt(NUMBER) + (data.getBoolean(RETRY) ? 0 : 1));
        data.remove(RETRY);
        data.putInt(NUMBER, number);
        data.putInt(STARTS, data.getInt(STARTS) + 1);
        data.putBoolean(ACTIVE, true);
        data.putBoolean(LOST, false);

        List<WaveMutation> chosen = roll(random);
        ListTag list = new ListTag();
        for (WaveMutation mutation : chosen) list.add(StringTag.valueOf(mutation.id));
        data.put(MUTATIONS, list);

        data.putBoolean(WEATHER, false);
        data.remove(DAY_TIME);
        chosen.forEach(mutation -> changeSky(level, villager, mutation));
        boolean boss = isBossWave(villager);
        data.putBoolean(BOSS, boss);

        for (AbstractTurretEntity turret : level.getEntitiesOfClass(AbstractTurretEntity.class, villager.getBoundingBox().inflate(RANGE))) {
            TurretStats.resetWave(turret);
        }
        WaveBanner banner = new WaveBanner(boss ? WaveBanner.Kind.BOSS : WaveBanner.Kind.START, villager.getTurretLevel(), repeat(villager), chosen);
        for (ServerPlayer player : playersNear(villager)) ScreensNetwork.send(player, banner);
        playToAll(villager, ModSounds.WAVE_START);
        if (!mutations(villager).isEmpty()) playToAll(villager, ModSounds.WAVE_MUTATION);
        MinecraftForge.EVENT_BUS.post(new WaveEvent.Started(villager, number, villager.getTurretLevel(), data.getBoolean(EARLY)));
    }

    // ── 심연의 한 층 ──

    /** 웨이브 번호와 기록은 그대로 두고, 싸우는 데 필요한 것만 켭니다. */
    public static void beginFloor(AbstractResourceVillagerEntity villager, boolean boss) {
        CompoundTag data = villager.getPersistentData();
        data.putInt(STARTS, data.getInt(STARTS) + 1);
        data.putBoolean(ACTIVE, true);
        data.put(MUTATIONS, new ListTag());
        data.putBoolean(WEATHER, false);
        data.remove(DAY_TIME);
        data.putBoolean(BOSS, boss);
        for (AbstractTurretEntity turret : villager.level.getEntitiesOfClass(AbstractTurretEntity.class, villager.getBoundingBox().inflate(RANGE))) TurretStats.resetWave(turret);
    }

    public static void tickFloor(AbstractResourceVillagerEntity villager) {
        tickEffects((ServerLevel) villager.level, villager);
    }

    public static void endFloor(AbstractResourceVillagerEntity villager) {
        CompoundTag data = villager.getPersistentData();
        if (!data.getBoolean(ACTIVE)) return;
        data.putBoolean(ACTIVE, false);
        data.remove(BOSS);
        restoreSky((ServerLevel) villager.level, villager);
    }

    private static void announce(Entity villager, WaveMutation mutation) {
        Component line = TurretTradeUtil.tr(mutation.langKey()).withStyle(mutation.color)
                .append(new TextComponent(": ").withStyle(ChatFormatting.GRAY))
                .append(TurretTradeUtil.tr(mutation.langKey() + ".desc").withStyle(ChatFormatting.GRAY));
        for (ServerPlayer player : playersNear(villager)) player.sendMessage(line, Util.NIL_UUID);
    }

    /** 싸우는 도중에 변이를 하나 더 붙입니다. 붙일 것이 없으면 false */
    public static boolean addMutation(AbstractResourceVillagerEntity villager) {
        Set<WaveMutation> now = mutations(villager);
        List<WaveMutation> pool = new ArrayList<>(List.of(WaveMutation.values()));
        pool.removeIf(mutation -> now.contains(mutation) || now.stream().anyMatch(other -> other.conflictsWith(mutation)));
        if (!isActive(villager) || pool.isEmpty()) return false;
        WaveMutation picked = pool.get(villager.getRandom().nextInt(pool.size()));
        ServerLevel level = (ServerLevel) villager.level;
        CompoundTag data = villager.getPersistentData();
        ListTag list = data.getList(MUTATIONS, Tag.TAG_STRING);
        list.add(StringTag.valueOf(picked.id));
        data.put(MUTATIONS, list);
        changeSky(level, villager, picked);
        announce(villager, picked);
        playToAll(villager, ModSounds.WAVE_MUTATION);
        return true;
    }

    private static List<WaveMutation> roll(Random random) {
        List<WaveMutation> chosen = new ArrayList<>();
        if (!ScreensConfig.MUTATIONS.get()) return chosen;
        int count = random.nextDouble() < ScreensConfig.SECOND_MUTATION_CHANCE.get() ? 2 : 1;
        List<WaveMutation> pool = new ArrayList<>(List.of(WaveMutation.values()));
        while (chosen.size() < count && !pool.isEmpty()) {
            WaveMutation picked = pool.remove(random.nextInt(pool.size()));
            if (chosen.stream().noneMatch(other -> other.conflictsWith(picked))) chosen.add(picked);
        }
        return chosen;
    }

    private static void end(ServerLevel level, AbstractResourceVillagerEntity villager) {
        CompoundTag data = villager.getPersistentData();
        boolean golden = mutations(villager).contains(WaveMutation.GOLDEN);
        boolean early = data.getBoolean(EARLY);
        data.putBoolean(ACTIVE, false);
        data.putBoolean(EARLY, false);
        restoreSky(level, villager);

        boolean cleared = villager.countWaveZombies() <= Rules.leftover(villager, ScreensConfig.CLEAR_LEFTOVER.get());
        int streak = cleared ? data.getInt(STREAK) + 1 : 0;
        data.putInt(STREAK, streak);
        data.putBoolean(RESULT, cleared);
        if (cleared) {
            level.sendParticles(ParticleTypes.FIREWORK, villager.getX(), villager.getY() + 2.0D, villager.getZ(), 40, 0.6D, 0.8D, 0.6D, 0.15D);
            WaveBanner banner = new WaveBanner(WaveBanner.Kind.CLEAR, villager.getTurretLevel(), 0, List.of());
            for (ServerPlayer player : playersNear(villager)) ScreensNetwork.send(player, banner);
            cheer(villager);
        }
        playToAll(villager, cleared ? ModSounds.WAVE_CLEAR : ModSounds.WAVE_FAIL);
        if (!cleared && ScreensConfig.RETRY.get()) {
            data.putBoolean(RETRY, true);
            WaveBanner banner = new WaveBanner(WaveBanner.Kind.RETRY, villager.getTurretLevel(), 0, List.of());
            for (ServerPlayer player : playersNear(villager)) ScreensNetwork.send(player, banner);
        }
        if (cleared && villager.getTurretLevel() >= LAST_STAGE) AbyssGateEntity.open(villager);
        MinecraftForge.EVENT_BUS.post(new WaveEvent.Ended(villager, data.getInt(NUMBER), villager.getTurretLevel(), early,
                cleared, !data.getBoolean(LOST), streak, golden));
    }

    /** 웨이브를 막아 낸 자원 주민과 가까운 터렛들이 만세를 합니다. */
    public static void cheer(AbstractResourceVillagerEntity villager) {
        for (LivingEntity one : villager.level.getEntitiesOfClass(LivingEntity.class, villager.getBoundingBox().inflate(CHEER_RANGE), LivingEntity::isAlive)) {
            if (!(one instanceof AbstractTurretEntity || one instanceof AbstractResourceVillagerEntity) || !(one instanceof AnimatedUnit unit)) continue;
            if (unit.animationSet().actions().contains(UnitAnimationSet.CHEER)) unit.getAnimator().playIfFree(UnitAnimationSet.CHEER);
        }
    }

    /** 자원 주민이 싸우다 쓰러졌습니다. 웨이브를 실패로 끝냅니다. 이미 끝났으면 아무 일도 없습니다. */
    public static void fail(AbstractResourceVillagerEntity villager) {
        if (!(villager.level instanceof ServerLevel level) || !isActive(villager) && !AbyssRun.isOn(villager)) return;
        if (AbyssRun.isOn(villager)) {
            AbyssRun.fallen(villager);
            FALLEN.add(villager.getUUID());
            return;
        }
        CompoundTag data = villager.getPersistentData();
        boolean golden = mutations(villager).contains(WaveMutation.GOLDEN);
        boolean early = data.getBoolean(EARLY);
        int number = data.getInt(NUMBER);
        data.putBoolean(ACTIVE, false);
        data.putBoolean(EARLY, false);
        data.remove(BOSS);
        data.putInt(STREAK, 0);
        data.putBoolean(RESULT, false);
        // 되살아나면 같은 웨이브를 다시 합니다
        data.putInt(NUMBER, number - 1);
        restoreSky(level, villager);
        FALLEN.add(villager.getUUID());
        WaveBanner banner = new WaveBanner(WaveBanner.Kind.FAIL, villager.getTurretLevel(), 0, List.of());
        for (ServerPlayer player : playersNear(villager)) ScreensNetwork.send(player, banner);
        playToAll(villager, ModSounds.WAVE_FAIL);
        MinecraftForge.EVENT_BUS.post(new WaveEvent.Ended(villager, number, villager.getTurretLevel(), early, false, false, 0, golden));
    }

    /** 실패한 웨이브의 남은 좀비가 연기와 함께 사라집니다. */
    public static void sendAway(AbstractResourceVillagerEntity villager) {
        if (!FALLEN.remove(villager.getUUID())) return;
        for (Mob foe : villager.allFoes()) {
            ((ServerLevel) villager.level).sendParticles(ParticleTypes.POOF, foe.getX(), foe.getY(0.5D), foe.getZ(), 12, 0.3D, 0.5D, 0.3D, 0.02D);
            foe.discard();
        }
    }

    // ── 날씨와 밤 ──

    /** 이 주민 말고, 지금 싸우는 중인 다른 자원 주민들 */
    private static List<? extends AbstractResourceVillagerEntity> othersFighting(ServerLevel level, Entity villager) {
        return level.getEntities(EntityTypeTest.forClass(AbstractResourceVillagerEntity.class),
                other -> other != villager && other.isAlive() && isActive(other));
    }

    /** 변이에 맞춰 날씨나 시간을 바꿉니다. 다른 주민의 뇌우와 핏빛 달은 그대로 둡니다. */
    private static void changeSky(ServerLevel level, AbstractResourceVillagerEntity villager, WaveMutation mutation) {
        CompoundTag data = villager.getPersistentData();
        if (mutation == WaveMutation.STORM || mutation == WaveMutation.BLIZZARD) {
            boolean storm = mutation == WaveMutation.STORM || mutations(villager).contains(WaveMutation.STORM)
                    || othersFighting(level, villager).stream().anyMatch(other -> mutations(other).contains(WaveMutation.STORM));
            level.setWeatherParameters(0, 24000, true, storm);
            data.putBoolean(WEATHER, true);
        } else if (mutation == WaveMutation.BLOOD_MOON) {
            // 이미 핏빛 달이면 그 달이 뜨기 전 시간을 같이 씁니다
            data.putLong(DAY_TIME, othersFighting(level, villager).stream().map(Entity::getPersistentData)
                    .filter(other -> other.contains(DAY_TIME)).map(other -> other.getLong(DAY_TIME)).findFirst().orElse(level.getDayTime()));
        }
    }

    /** 바꿔 둔 날씨와 시간을 되돌립니다. 다른 주민이 아직 쓰고 있으면 그 주민의 웨이브가 끝날 때 돌아옵니다. */
    private static void restoreSky(ServerLevel level, AbstractResourceVillagerEntity villager) {
        CompoundTag data = villager.getPersistentData();
        if (data.getBoolean(WEATHER)) {
            boolean wet = false;
            boolean storm = false;
            for (AbstractResourceVillagerEntity other : othersFighting(level, villager)) {
                if (!other.getPersistentData().getBoolean(WEATHER)) continue;
                wet = true;
                storm |= mutations(other).contains(WaveMutation.STORM);
            }
            if (wet) level.setWeatherParameters(0, 24000, true, storm);
            else level.setWeatherParameters(6000, 0, false, false);
            data.putBoolean(WEATHER, false);
        }
        if (data.contains(DAY_TIME)) {
            if (othersFighting(level, villager).stream().noneMatch(other -> other.getPersistentData().contains(DAY_TIME))) {
                level.setDayTime(data.getLong(DAY_TIME) + 1200L);
            }
            data.remove(DAY_TIME);
        }
    }

    private static void tickEffects(ServerLevel level, AbstractResourceVillagerEntity villager) {
        int time = villager.tickCount;
        if (time % 20 != 0) return;
        Set<WaveMutation> mutations = mutations(villager);
        List<ServerPlayer> players = playersNear(villager);

        // 멀리 가 있던 동안 다른 웨이브가 끝나 하늘이 개었어도, 이 웨이브의 비는 이어집니다
        boolean storm = mutations.contains(WaveMutation.STORM);
        if (villager.getPersistentData().getBoolean(WEATHER) && (!level.getLevelData().isRaining() || storm && !level.getLevelData().isThundering())) {
            level.setWeatherParameters(0, 24000, true, storm);
        }

        // 안개: 1.18.2에는 "어둠" 효과가 없어서 화면 쪽(screens/client/WaveFog)이 안개를 가깝게 그립니다.
        if (mutations.contains(WaveMutation.BLIZZARD)) {
            for (ServerPlayer player : players) {
                level.sendParticles(ParticleTypes.SNOWFLAKE, player.getX(), player.getY() + 2.0D, player.getZ(), 30, 6.0D, 2.0D, 6.0D, 0.05D);
                if (!player.isCreative() && !player.isSpectator() && level.canSeeSky(player.blockPosition().above())) {
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0, false, false));
                    player.setTicksFrozen(Math.min(player.getTicksFrozen() + 60, 200));
                }
            }
        }
        if (mutations.contains(WaveMutation.BLOOD_MOON)) level.setDayTime(MIDNIGHT);
        if (mutations.contains(WaveMutation.STORM) && time % 160 == 0) {
            List<Mob> zombies = villager.waveZombies();
            if (!zombies.isEmpty()) strengthenByLightning(level, zombies.get(villager.getRandom().nextInt(zombies.size())));
        }
    }

    private static void strengthenByLightning(ServerLevel level, Mob zombie) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(zombie.getX(), zombie.getY(), zombie.getZ());
            bolt.setVisualOnly(true);
            level.addFreshEntity(bolt);
        }
        zombie.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, LONG, 0));
        zombie.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, LONG, 0));
        zombie.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
    }

    // ── 좀비에 변이 적용 ──

    /** 웨이브 좀비를 월드에 넣기 전에 부릅니다. */
    public static void prepare(Mob zombie, Entity villager) {
        Set<WaveMutation> mutations = mutations(villager);
        double extra = villager instanceof AbstractResourceVillagerEntity resource && isActive(villager) ? extraHealth(resource) : 0.0D;
        if (mutations.isEmpty() && extra <= 0.0D) return;
        if (extra > 0.0D) modify(zombie, Attributes.MAX_HEALTH, REPEAT_ID, extra);
        if (mutations.contains(WaveMutation.RUSH)) modify(zombie, Attributes.MOVEMENT_SPEED, RUSH_ID, 0.30D);
        if (mutations.contains(WaveMutation.BLOOD_MOON)) modify(zombie, Attributes.ATTACK_DAMAGE, BLOOD_ID, 0.30D);
        if (mutations.contains(WaveMutation.HORDE)) modify(zombie, Attributes.MAX_HEALTH, HORDE_ID, -0.50D);
        if (mutations.contains(WaveMutation.ELITE)) {
            modify(zombie, Attributes.MAX_HEALTH, ELITE_HEALTH_ID, 0.80D);
            modify(zombie, Attributes.ATTACK_DAMAGE, ELITE_DAMAGE_ID, 0.30D);
        }
        if (mutations.contains(WaveMutation.UNDYING)) {
            zombie.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, LONG, 0, false, false));
        }
        if (mutations.contains(WaveMutation.OMEN) && zombie.getRandom().nextFloat() < 0.3F) {
            MobEffect[] gifts = {MobEffects.DAMAGE_BOOST, MobEffects.MOVEMENT_SPEED, MobEffects.DAMAGE_RESISTANCE};
            zombie.addEffect(new MobEffectInstance(gifts[zombie.getRandom().nextInt(gifts.length)], LONG, 1));
        }
        if (mutations.contains(WaveMutation.GOLDEN)) {
            wearIfEmpty(zombie, EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
            wearIfEmpty(zombie, EquipmentSlot.CHEST, new ItemStack(Items.GOLDEN_CHESTPLATE));
        }
        zombie.setHealth(zombie.getMaxHealth());
    }

    private static void wearIfEmpty(Mob mob, EquipmentSlot slot, ItemStack stack) {
        if (!mob.getItemBySlot(slot).isEmpty()) return;
        mob.setItemSlot(slot, stack);
        mob.setDropChance(slot, 0.0F);
    }

    private static void modify(Mob mob, Attribute attribute, UUID id, double amount) {
        AttributeInstance instance = mob.getAttribute(attribute);
        if (instance != null && instance.getModifier(id) == null) {
            instance.addPermanentModifier(new AttributeModifier(id, "cvt_wave_mutation", amount, AttributeModifier.Operation.MULTIPLY_TOTAL));
        }
    }

    // ── 터렛 손실 ──

    /** 터렛을 잃으면 근처 웨이브의 "하나도 잃지 않음"이 깨집니다. 자원 주민을 잃으면 그 웨이브는 실패입니다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntityLiving() instanceof AbstractResourceVillagerEntity villager) fail(villager);
        if (!(event.getEntityLiving() instanceof AbstractTurretEntity dead) || dead.level.isClientSide) return;
        for (AbstractResourceVillagerEntity villager : dead.level.getEntitiesOfClass(AbstractResourceVillagerEntity.class,
                dead.getBoundingBox().inflate(RANGE), WaveDirector::isActive)) {
            villager.getPersistentData().putBoolean(LOST, true);
        }
    }
}
