package changmin.changmin_villager_turret.dare.abyss;

import net.minecraft.network.chat.TranslatableComponent;
import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.dare.DareConfig;
import changmin.changmin_villager_turret.dare.DareModule;
import changmin.changmin_villager_turret.dare.DareRecords;
import changmin.changmin_villager_turret.dare.net.DareNetwork;
import changmin.changmin_villager_turret.dare.net.DareNews;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.registry.ModItems;
import changmin.changmin_villager_turret.rewards.RewardsModule;
import changmin.changmin_villager_turret.roulette.Deal;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.Roulette;
import changmin.changmin_villager_turret.roulette.effect.Rules;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import changmin.changmin_villager_turret.screens.wave.WaveDirector;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import java.util.Random;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * 심연 한 판의 진행 (서버). 자원 수확 주민 하나가 한 판을 맡고, 그동안 보통 웨이브의 시간은 멈춥니다.
 *
 *  쉬는 시간(저주 고르기) → 한 층 → 쉬는 시간 → … 5층마다 갈림길
 *
 * 상태는 주민의 persistentData에 있어서 다시 접속해도 이어집니다.
 */
public final class AbyssRun {

    public enum Step { REST, FIGHT, FORK }

    public static final int FORK_EVERY = 5;
    private static final int BOSS_EVERY = 10;
    private static final int CHOICES = 3;
    private static final int SYNC_INTERVAL = 10;
    /** 저주를 고르고 나면 이만큼만 더 기다립니다. */
    private static final int READY_TICKS = 100;
    private static final int FIRST_FOES_TICKS = 40;
    private static final double WOLF_BONUS = 1.5D;

    private static final String TAG = "cvt_abyss";
    private static final String RUNNER = "Runner";
    private static final String STEP = "Step";
    private static final String FLOOR = "Floor";
    private static final String LEFT = "Left";
    private static final String CURSES = "Curses";
    private static final String OFFER = "Offer";
    private static final String EXTRA = "Extra";

    private AbyssRun() {}

    // ── 묻기 ──

    /** 이 주민이 심연에 내려가 있는지 */
    public static boolean isOn(Entity villager) {
        return villager.getPersistentData().contains(TAG);
    }

    private static CompoundTag run(Entity villager) {
        return villager.getPersistentData().getCompound(TAG);
    }

    public static int floor(Entity villager) {
        return run(villager).getInt(FLOOR);
    }

    static Step step(Entity villager) {
        return Step.values()[run(villager).getInt(STEP)];
    }

    /** 깊이 내려갈수록 늘어나는 좀비 체력의 비율. 한도가 없습니다. */
    public static double extraHealth(Entity villager) {
        return DareConfig.FLOOR_HEALTH.get() * floor(villager);
    }

    public static int extraFoes(Entity villager) {
        return Math.min(20, floor(villager));
    }

    public static int bossLevel(Entity villager) {
        return Math.max(1, floor(villager) / 5);
    }

    private static List<Curse> curses(CompoundTag run) {
        return Arrays.stream(run.getIntArray(CURSES)).mapToObj(Curse::byId).toList();
    }

    /** 이 저주가 쌓여 있는지. 층이 끝나 쉬는 동안에도 압니다. */
    public static boolean has(Entity villager, Fx fx) {
        return isOn(villager) && curses(run(villager)).stream().anyMatch(curse -> curse.fx == fx);
    }

    /** 심연에서 쓰러진 터렛은 나갈 때까지 되살릴 수 없습니다. */
    public static boolean isLocked(ServerLevel level, UUID villager) {
        return level.getEntity(villager) instanceof AbstractResourceVillagerEntity one && one.isAlive() && has(one, Fx.REAL_LIFE);
    }

    @Nullable
    private static ServerPlayer runner(AbstractResourceVillagerEntity villager) {
        CompoundTag run = run(villager);
        return run.hasUUID(RUNNER) ? villager.level.getServer().getPlayerList().getPlayer(run.getUUID(RUNNER)) : null;
    }

    // ── 시작 ──

    static boolean canEnter(AbstractResourceVillagerEntity villager) {
        return villager.isAlive() && !isOn(villager) && !villager.isCombatPhase() && !WaveDirector.isActive(villager) && Live.of(villager) == null && !Roulette.isHeld(villager);
    }

    static void enter(AbstractResourceVillagerEntity villager, ServerPlayer player) {
        if (!canEnter(villager)) return;
        CompoundTag run = new CompoundTag();
        run.putUUID(RUNNER, player.getUUID());
        run.putInt(FLOOR, 1);
        run.putInt("Times", 1);
        villager.getPersistentData().put(TAG, run);
        villager.setTurretLevel(5);
        tell(villager, text("entered", player.getDisplayName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        sound(villager, SoundEvents.PORTAL_TRIGGER, 0.7F, 0.8F);
        rest(villager, run);
    }

    // ── 매 틱 ──

    /** 자원 수확 주민이 웨이브의 시간 대신 부릅니다. */
    public static void tick(AbstractResourceVillagerEntity villager) {
        if (!villager.isAlive()) return;
        CompoundTag run = run(villager);
        int left = run.getInt(LEFT) - 1;
        run.putInt(LEFT, left);
        if (villager.getPhaseTimer() != Math.max(0, left)) villager.setPhaseTimer(Math.max(0, left));
        switch (step(villager)) {
            case REST -> {
                if (left > 0) break;
                if (run.contains(OFFER)) pick(villager, run, villager.getRandom().nextInt(run.getIntArray(OFFER).length));
                startFloor(villager, run);
            }
            case FIGHT -> {
                if (left > 0) WaveDirector.tickFloor(villager);
                else endFloor(villager, run);
            }
            case FORK -> {
                if (left <= 0) leave(villager, run);
            }
        }
        if (villager.tickCount % SYNC_INTERVAL == 0) sync(villager);
    }

    /** 이번 층의 시간을 늘리거나 줄입니다. */
    public static void addTime(AbstractResourceVillagerEntity villager, int ticks) {
        CompoundTag run = run(villager);
        run.putInt(LEFT, Math.max(1, run.getInt(LEFT) + ticks));
        villager.setPhaseTimer(run.getInt(LEFT));
    }

    // ── 쉬는 시간: 저주 고르기 ──

    private static void rest(AbstractResourceVillagerEntity villager, CompoundTag run) {
        run.putInt(STEP, Step.REST.ordinal());
        run.putInt(LEFT, DareConfig.REST_SECONDS.get() * 20);
        villager.setCombatPhase(false);
        int[] offer = offer(villager, run);
        if (offer.length > 0) run.putIntArray(OFFER, offer);
        sync(villager);
    }

    private static int[] offer(AbstractResourceVillagerEntity villager, CompoundTag run) {
        ServerPlayer runner = runner(villager);
        int count = runner != null && runner.getInventory().contains(new ItemStack(DareModule.SHINING_TOKEN.get())) ? CHOICES + 1 : CHOICES;
        return pickNew(run, List.of(), count, villager.getRandom()).stream().mapToInt(Enum::ordinal).toArray();
    }

    /** 아직 걸리지 않은 저주 가운데 서로 다른 것들. 보상이 큰 것은 조금 드물게 나옵니다. */
    private static List<Curse> pickNew(CompoundTag run, List<Curse> without, int count, Random random) {
        List<Curse> pool = new ArrayList<>(List.of(Curse.values()));
        List<Curse> owned = curses(run);
        int floor = run.getInt(FLOOR);
        // 영웅이 없는 밤처럼 겹쳐도 뜻이 없는 것은 없으니, 이미 걸린 것만 뺍니다
        pool.removeIf(curse -> owned.contains(curse) || without.contains(curse) || curse.floor > floor);
        List<Curse> picked = new ArrayList<>();
        while (picked.size() < count && !pool.isEmpty()) {
            int total = pool.stream().mapToInt(AbyssRun::weight).sum();
            int roll = random.nextInt(total);
            for (Curse curse : pool) {
                roll -= weight(curse);
                if (roll >= 0) continue;
                picked.add(curse);
                pool.remove(curse);
                break;
            }
        }
        return picked;
    }

    private static int weight(Curse curse) {
        return curse.bonus >= 80 ? 2 : curse.bonus >= 40 ? 3 : 4;
    }

    public static void choose(ServerPlayer player, int villagerId, int index) {
        if (!(player.level.getEntity(villagerId) instanceof AbstractResourceVillagerEntity villager) || !isOn(villager)) return;
        CompoundTag run = run(villager);
        if (!isRunner(run, player) || step(villager) != Step.REST || !run.contains(OFFER) || index < 0 || index >= run.getIntArray(OFFER).length) return;
        pick(villager, run, index);
        run.putInt(LEFT, Math.min(run.getInt(LEFT), READY_TICKS));
        sync(villager);
    }

    private static boolean isRunner(CompoundTag run, ServerPlayer player) {
        return run.hasUUID(RUNNER) && run.getUUID(RUNNER).equals(player.getUUID());
    }

    private static void pick(AbstractResourceVillagerEntity villager, CompoundTag run, int index) {
        Curse curse = Curse.byId(run.getIntArray(OFFER)[index]);
        run.remove(OFFER);
        int[] old = run.getIntArray(CURSES);
        int[] more = Arrays.copyOf(old, old.length + 1);
        more[old.length] = curse.ordinal();
        run.putIntArray(CURSES, more);
        tell(villager, text("cursed", curse.title().withStyle(ChatFormatting.RED), curse.bonus).withStyle(ChatFormatting.GRAY));
        sound(villager, SoundEvents.WITCH_CELEBRATE, 0.8F, 0.7F);
    }

    // ── 한 층 ──

    private static void startFloor(AbstractResourceVillagerEntity villager, CompoundTag run) {
        List<Curse> curses = new ArrayList<>(curses(run));
        run.remove(EXTRA);
        if (curses.contains(Curse.THIS_CHOICE)) {
            List<Curse> extra = pickNew(run, List.of(Curse.THIS_CHOICE), 2, villager.getRandom());
            run.putIntArray(EXTRA, extra.stream().mapToInt(Enum::ordinal).toArray());
            curses.addAll(extra);
            extra.forEach(curse -> tell(villager, text("devil_picked", curse.title().withStyle(ChatFormatting.RED)).withStyle(ChatFormatting.GRAY)));
        }
        run.putInt(STEP, Step.FIGHT.ordinal());
        run.putInt(LEFT, DareConfig.FLOOR_SECONDS.get() * 20);
        villager.setPhaseTimer(run.getInt(LEFT));
        villager.setCombatPhase(true);
        villager.setResourceTimer(FIRST_FOES_TICKS);
        int floor = run.getInt(FLOOR);
        WaveDirector.beginFloor(villager, floor % BOSS_EVERY == 0);
        List<Deal.Pick> bad = curses.stream().map(curse -> new Deal.Pick(curse.fx, curse.grade)).toList();
        Roulette.startFloor(villager, Deal.of(false, floor, null, bad, List.of()), run.getUUID(RUNNER));
        tell(villager, text(floor % BOSS_EVERY == 0 ? "floor_boss" : "floor", floor).withStyle(ChatFormatting.LIGHT_PURPLE));
        play(villager, ModSounds.WAVE_START.get());
        sync(villager);
    }

    private static void endFloor(AbstractResourceVillagerEntity villager, CompoundTag run) {
        boolean cleared = villager.countWaveZombies() <= Rules.leftover(villager, ScreensConfig.CLEAR_LEFTOVER.get());
        Live live = Live.of(villager);
        boolean wolf = live != null && live.has(Fx.ESCAPED_WOLF) && !live.notes.getBoolean("WolfHurt");
        closeFloor(villager);
        if (!cleared) {
            lose(villager, run);
            return;
        }
        int floor = run.getInt(FLOOR);
        double share = (1.0D + curses(run).stream().mapToInt(curse -> curse.bonus).sum() / 100.0D) * run.getInt("Times") * (wolf ? WOLF_BONUS : 1.0D);
        for (Prize prize : Prize.values()) run.putDouble(prize.name(), run.getDouble(prize.name()) + prize.perFloor() * share);
        if (wolf) tell(villager, text("wolf_safe").withStyle(ChatFormatting.GREEN));
        remember(villager, run, floor);
        play(villager, ModSounds.WAVE_CLEAR.get());
        WaveDirector.cheer(villager);
        ((ServerLevel) villager.level).sendParticles(ParticleTypes.REVERSE_PORTAL, villager.getX(), villager.getY() + 1.5D, villager.getZ(), 80, 1.0D, 1.0D, 1.0D, 0.2D);
        tell(villager, text("cleared", floor).withStyle(ChatFormatting.GREEN));
        run.putInt(FLOOR, floor + 1);
        if (floor % FORK_EVERY != 0) {
            rest(villager, run);
            return;
        }
        run.putInt(STEP, Step.FORK.ordinal());
        run.putInt(LEFT, DareConfig.FORK_SECONDS.get() * 20);
        villager.setCombatPhase(false);
        sync(villager);
    }

    /** 걸린 것을 거두고 남은 좀비를 돌려보냅니다. */
    private static void closeFloor(AbstractResourceVillagerEntity villager) {
        Roulette.stopFloor(villager);
        WaveDirector.endFloor(villager);
        villager.setCombatPhase(false);
        for (Mob foe : villager.allFoes()) {
            ((ServerLevel) villager.level).sendParticles(ParticleTypes.POOF, foe.getX(), foe.getY(0.5D), foe.getZ(), 12, 0.3D, 0.5D, 0.3D, 0.02D);
            foe.discard();
        }
    }

    // ── 갈림길 ──

    public static void fork(ServerPlayer player, int villagerId, boolean deeper) {
        if (!(player.level.getEntity(villagerId) instanceof AbstractResourceVillagerEntity villager) || !isOn(villager)) return;
        CompoundTag run = run(villager);
        if (!isRunner(run, player) || step(villager) != Step.FORK) return;
        if (!deeper) {
            leave(villager, run);
            return;
        }
        run.putInt("Times", Math.min(DareConfig.MAX_DEPTH_MULTIPLIER.get(), run.getInt("Times") * 2));
        tell(villager, text("deeper", run.getInt("Times")).withStyle(ChatFormatting.RED));
        sound(villager, SoundEvents.PORTAL_TRIGGER, 0.6F, 0.6F);
        rest(villager, run);
    }

    /** 쌓인 보상을 들고 나갑니다. */
    private static void leave(AbstractResourceVillagerEntity villager, CompoundTag run) {
        List<ItemStack> gifts = new ArrayList<>();
        for (Prize prize : Prize.values()) for (int left = amount(run, prize); left > 0; left -= 64) gifts.add(new ItemStack(prize.item(), Math.min(64, left)));
        DareRecords.get((ServerLevel) villager.level).give(run.getUUID(RUNNER), gifts);
        tell(villager, text("left", run.getInt(FLOOR) - 1).withStyle(ChatFormatting.GOLD));
        play(villager, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE);
        WaveDirector.setCleared(villager, true);
        finish(villager);
    }

    private static void lose(AbstractResourceVillagerEntity villager, CompoundTag run) {
        tell(villager, text("lost", run.getInt(FLOOR)).withStyle(ChatFormatting.RED));
        play(villager, ModSounds.WAVE_FAIL.get());
        WaveDirector.setCleared(villager, false);
        finish(villager);
    }

    /** 자원 주민이 쓰러졌습니다. */
    public static void fallen(AbstractResourceVillagerEntity villager) {
        CompoundTag run = run(villager);
        Roulette.stopFloor(villager);
        WaveDirector.endFloor(villager);
        villager.setCombatPhase(false);
        lose(villager, run);
    }

    private static void finish(AbstractResourceVillagerEntity villager) {
        villager.getPersistentData().remove(TAG);
        for (ServerPlayer player : WaveDirector.playersNear(villager)) DareNetwork.tell(player, DareNews.Topic.ABYSS, new CompoundTag());
    }

    private static void remember(AbstractResourceVillagerEntity villager, CompoundTag run, int floor) {
        CompoundTag data = villager.getPersistentData();
        ServerPlayer runner = runner(villager);
        if (floor > data.getInt(AbyssGateEntity.BEST)) {
            data.putInt(AbyssGateEntity.BEST, floor);
            if (runner != null) data.putString(AbyssGateEntity.BEST_NAME, runner.getGameProfile().getName());
        }
        DareRecords.get((ServerLevel) villager.level).depth(run.getUUID(RUNNER), floor);
    }

    // ── 보상 ──

    private enum Prize {
        TOKENS, EMERALDS, MEDALS;

        private double perFloor() {
            return switch (this) {
                case TOKENS -> DareConfig.FLOOR_TOKENS.get();
                case EMERALDS -> DareConfig.FLOOR_EMERALDS.get();
                case MEDALS -> DareConfig.FLOOR_MEDALS.get();
            };
        }

        private net.minecraft.world.item.Item item() {
            return switch (this) {
                case TOKENS -> RewardsModule.UNIVERSAL_TOKEN_HIGH.get();
                case EMERALDS -> ModItems.CONDENSED_EMERALD.get();
                case MEDALS -> RewardsModule.COURAGE_MEDAL.get();
            };
        }
    }

    private static int amount(CompoundTag run, Prize prize) {
        return (int) Math.floor(run.getDouble(prize.name()) + 1.0E-6D);
    }

    // ── 알리기 ──

    static void sync(AbstractResourceVillagerEntity villager) {
        CompoundTag run = run(villager);
        CompoundTag news = new CompoundTag();
        news.putInt("Villager", villager.getId());
        news.putUUID(RUNNER, run.getUUID(RUNNER));
        for (String key : new String[]{STEP, FLOOR, LEFT, "Times"}) news.putInt(key, run.getInt(key));
        news.putInt("Total", (switch (step(villager)) {
            case REST -> DareConfig.REST_SECONDS.get();
            case FIGHT -> DareConfig.FLOOR_SECONDS.get();
            case FORK -> DareConfig.FORK_SECONDS.get();
        }) * 20);
        news.putIntArray(CURSES, run.getIntArray(CURSES));
        if (step(villager) == Step.FIGHT) news.putIntArray(EXTRA, run.getIntArray(EXTRA));
        if (run.contains(OFFER)) news.putIntArray(OFFER, run.getIntArray(OFFER));
        for (Prize prize : Prize.values()) news.putInt(prize.name(), amount(run, prize));
        if (villager.isCombatPhase()) news.putInt("Foes", villager.countWaveZombies());
        for (ServerPlayer player : WaveDirector.playersNear(villager)) DareNetwork.tell(player, DareNews.Topic.ABYSS, news);
    }

    private static MutableComponent text(String key, Object... args) {
        return new TranslatableComponent("changmin_villager_turret.dare.abyss." + key, args);
    }

    private static void tell(AbstractResourceVillagerEntity villager, Component text) {
        for (ServerPlayer player : WaveDirector.playersNear(villager)) player.displayClientMessage(text, false);
    }

    private static void play(AbstractResourceVillagerEntity villager, SoundEvent sound) {
        for (ServerPlayer player : WaveDirector.playersNear(villager)) player.playNotifySound(sound, SoundSource.NEUTRAL, 0.8F, 1.0F);
    }

    private static void sound(AbstractResourceVillagerEntity villager, SoundEvent sound, float volume, float pitch) {
        villager.level.playSound(null, villager.blockPosition(), sound, SoundSource.NEUTRAL, volume, pitch);
    }
}
