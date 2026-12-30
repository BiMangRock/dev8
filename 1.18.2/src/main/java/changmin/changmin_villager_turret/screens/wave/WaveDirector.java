package changmin.changmin_villager_turret.screens.wave;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.api.WaveMutation;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.roulette.effect.Rules;
import changmin.changmin_villager_turret.screens.ScreensConfig;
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
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.EnumSet;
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

    private static final long MIDNIGHT = 18000L;
    /** 영원히 이어지는 효과 대신 쓰는 긴 시간 (1.18.2에는 무한 시간이 없음) */
    private static final int LONG = 20 * 60 * 30;

    private static final UUID RUSH_ID = UUID.nameUUIDFromBytes("cvt_wave_rush".getBytes());
    private static final UUID BLOOD_ID = UUID.nameUUIDFromBytes("cvt_wave_blood".getBytes());
    private static final UUID HORDE_ID = UUID.nameUUIDFromBytes("cvt_wave_horde".getBytes());
    private static final UUID ELITE_HEALTH_ID = UUID.nameUUIDFromBytes("cvt_wave_elite_health".getBytes());
    private static final UUID ELITE_DAMAGE_ID = UUID.nameUUIDFromBytes("cvt_wave_elite_damage".getBytes());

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

    /** 방금 끝난 웨이브를 깼는지 */
    public static boolean lastCleared(Entity villager) {
        return villager.getPersistentData().getBoolean(RESULT);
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

    /** 쉬는 시간을 끝내고 다음 웨이브를 바로 시작합니다. (시작 발판) */
    public static boolean startEarly(AbstractResourceVillagerEntity villager) {
        if (villager.isCombatPhase() || isActive(villager)) return false;
        villager.getPersistentData().putBoolean(EARLY, true);
        villager.skipPhase();
        return true;
    }

    /** 자원 수확 주민이 매 틱 부릅니다. (서버) */
    public static void tick(AbstractResourceVillagerEntity villager) {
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
        int number = data.getInt(NUMBER) + 1;
        data.putInt(NUMBER, number);
        data.putBoolean(ACTIVE, true);
        data.putBoolean(LOST, false);

        List<WaveMutation> chosen = roll(random);
        ListTag list = new ListTag();
        for (WaveMutation mutation : chosen) list.add(StringTag.valueOf(mutation.id));
        data.put(MUTATIONS, list);

        boolean storm = chosen.contains(WaveMutation.STORM);
        boolean weather = storm || chosen.contains(WaveMutation.BLIZZARD);
        if (weather) level.setWeatherParameters(0, 24000, true, storm);
        data.putBoolean(WEATHER, weather);
        if (chosen.contains(WaveMutation.BLOOD_MOON)) data.putLong(DAY_TIME, level.getDayTime());
        else data.remove(DAY_TIME);

        for (AbstractTurretEntity turret : level.getEntitiesOfClass(AbstractTurretEntity.class, villager.getBoundingBox().inflate(RANGE))) {
            TurretStats.resetWave(turret);
        }
        for (WaveMutation mutation : chosen) announce(villager, mutation);
        playToAll(villager, ModSounds.WAVE_START);
        if (!mutations(villager).isEmpty()) playToAll(villager, ModSounds.WAVE_MUTATION);
        MinecraftForge.EVENT_BUS.post(new WaveEvent.Started(villager, number, villager.getTurretLevel(), data.getBoolean(EARLY)));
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
        if (picked == WaveMutation.STORM || picked == WaveMutation.BLIZZARD) {
            level.setWeatherParameters(0, 24000, true, picked == WaveMutation.STORM);
            data.putBoolean(WEATHER, true);
        }
        if (picked == WaveMutation.BLOOD_MOON) data.putLong(DAY_TIME, level.getDayTime());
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
        if (data.getBoolean(WEATHER)) level.setWeatherParameters(6000, 0, false, false);
        if (data.contains(DAY_TIME)) {
            level.setDayTime(data.getLong(DAY_TIME) + 1200L);
            data.remove(DAY_TIME);
        }

        boolean cleared = villager.countWaveZombies() <= Rules.leftover(villager, ScreensConfig.CLEAR_LEFTOVER.get());
        int streak = cleared ? data.getInt(STREAK) + 1 : 0;
        data.putInt(STREAK, streak);
        data.putBoolean(RESULT, cleared);
        if (cleared) {
            level.sendParticles(ParticleTypes.FIREWORK, villager.getX(), villager.getY() + 2.0D, villager.getZ(), 40, 0.6D, 0.8D, 0.6D, 0.15D);
        }
        playToAll(villager, cleared ? ModSounds.WAVE_CLEAR : ModSounds.WAVE_FAIL);
        MinecraftForge.EVENT_BUS.post(new WaveEvent.Ended(villager, data.getInt(NUMBER), villager.getTurretLevel(), early,
                cleared, !data.getBoolean(LOST), streak, golden));
    }

    private static void tickEffects(ServerLevel level, AbstractResourceVillagerEntity villager) {
        int time = villager.tickCount;
        if (time % 20 != 0) return;
        Set<WaveMutation> mutations = mutations(villager);
        List<ServerPlayer> players = playersNear(villager);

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
        if (mutations.isEmpty()) return;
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

    /** 터렛을 잃으면 근처 웨이브의 "하나도 잃지 않음"이 깨집니다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntityLiving() instanceof AbstractTurretEntity dead) || dead.level.isClientSide) return;
        for (AbstractResourceVillagerEntity villager : dead.level.getEntitiesOfClass(AbstractResourceVillagerEntity.class,
                dead.getBoundingBox().inflate(RANGE), WaveDirector::isActive)) {
            villager.getPersistentData().putBoolean(LOST, true);
        }
    }
}
