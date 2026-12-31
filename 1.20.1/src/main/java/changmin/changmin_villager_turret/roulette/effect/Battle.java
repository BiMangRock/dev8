package changmin.changmin_villager_turret.roulette.effect;

import net.minecraft.util.RandomSource;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.roulette.Deal;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.Roller;
import changmin.changmin_villager_turret.roulette.scene.Scenery;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * 계약 하나가 걸린 싸움 (서버). 무엇이 걸렸는지는 {@link Live}가 알고, 여기서는 효과들이 함께 쓰는 것을 모아 둡니다:
 * 지금 싸우는 적과 터렛, 싸움터에 세운 것, 지난 시간.
 */
public final class Battle {

    private static final int FOES_INTERVAL = 5;
    private static final int TURRETS_INTERVAL = 10;
    private static final int SAVE_INTERVAL = 100;
    private static final int RELAY_TICKS = 1200;

    public final Live live;
    public final AbstractResourceVillagerEntity villager;
    public final ServerLevel level;
    public final RandomSource random;
    /** 싸움터에 세운 것. 걸린 것을 거둘 때마다 새로 씁니다. */
    public Scenery scenery;
    private List<Mob> foes = new ArrayList<>();
    private List<AbstractTurretEntity> turrets = List.of();

    public Battle(Live live) {
        this.live = live;
        this.villager = live.villager;
        this.level = (ServerLevel) live.villager.level();
        this.random = live.villager.getRandom();
        this.scenery = this.newScenery();
    }

    private Scenery newScenery() {
        return new Scenery(this.level, this.villager.position(), this.villager.getYRot());
    }

    // ── 진행 ──

    public void start() {
        this.refresh();
        Timeline.start(this);
        TurretTroubles.start(this);
        Curses.start(this);
        TurretPower.start(this);
        Helpers.start(this);
        PlayerEffects.start(this);
    }

    public void tick() {
        this.live.add("Age", 1);
        if (this.live.age() % FOES_INTERVAL == 0) this.foes = new ArrayList<>(this.villager.waveZombies());
        if (this.live.age() % TURRETS_INTERVAL == 0) this.refresh();
        this.foes.removeIf(foe -> !foe.isAlive() || foe.isRemoved());
        this.scenery.tick();
        FoePower.tick(this);
        FoeTricks.tick(this);
        FoeWeakness.tick(this);
        Curses.tick(this);
        Guests.tick(this);
        Field.tick(this);
        Timeline.tick(this);
        TurretTroubles.tick(this);
        TurretPower.tick(this);
        ComboPower.tick(this);
        Helpers.tick(this);
        PlayerEffects.tick(this);
        if (this.deal().special() == Fx.RELAY && this.live.age() % RELAY_TICKS == 0) this.relay();
        if (this.live.age() % SAVE_INTERVAL == 0) this.live.saveNotes();
    }

    /** 걸린 것을 모두 거둡니다. 주민이 멀어져 잠깐 사라질 때도 부르고, 다시 불러오면 이어집니다. */
    public void stop() {
        Curses.stop(this);
        this.scenery.end();
        this.scenery = this.newScenery();
        Guests.forget(this);
        Field.forget(this);
        ComboPower.forget(this);
        for (Mob foe : this.villager.waveZombies()) FoePower.release(foe);
        this.refresh();
        for (AbstractTurretEntity turret : this.turrets) TurretPower.release(turret);
        TurretTroubles.stop(this);
        TurretPower.dismiss(this);
        Helpers.stop(this);
        PlayerEffects.stop(this);
    }

    /** 릴레이: 1분마다 같은 횟수로 다시 돌립니다. */
    private void relay() {
        ServerPlayer signer = this.signer();
        Deal fresh = new Roller(this.random, this.deal().hard(), Battlefield.scan(this.villager, signer)).special(Fx.RELAY, this.deal().stamps());
        this.stop();
        this.live.change(fresh);
        this.start();
        this.tell(this.text("relay").withStyle(ChatFormatting.LIGHT_PURPLE));
        fresh.bad().forEach(pick -> this.tell(pick.fx().title().withStyle(ChatFormatting.RED)));
        fresh.good().forEach(pick -> this.tell(pick.fx().title().withStyle(ChatFormatting.GREEN)));
    }

    private void refresh() {
        this.turrets = this.level.getEntitiesOfClass(AbstractTurretEntity.class, this.villager.getBoundingBox().inflate(Live.RANGE), LivingEntity::isAlive);
    }

    // ── 걸린 것 ──

    public Deal deal() {
        return this.live.deal();
    }

    public boolean has(Fx fx) {
        return this.live.has(fx);
    }

    public int times(Fx fx) {
        return this.deal().times(fx);
    }

    public double sum(Fx fx, double weak, double normal, double strong) {
        return this.deal().sum(fx, weak, normal, strong);
    }

    // ── 시간과 확률 ──

    public int age() {
        return this.live.age();
    }

    /** 효과마다 다른 때에 돌아오는 주기 */
    public boolean every(Fx fx, double seconds) {
        int ticks = Math.max(1, (int) Math.round(seconds * 20.0D));
        return (this.age() + fx.ordinal() * 7) % ticks == 0;
    }

    public boolean chance(double chance) {
        return this.random.nextDouble() < chance;
    }

    /** 이번 싸움에서 한 번만 true */
    public boolean once(String note) {
        if (this.live.notes.getBoolean(note)) return false;
        this.live.notes.putBoolean(note, true);
        return true;
    }

    // ── 둘레의 것들 ──

    public List<Mob> foes() {
        return Collections.unmodifiableList(this.foes);
    }

    public List<AbstractTurretEntity> turrets() {
        this.turrets = this.turrets.stream().filter(turret -> turret.isAlive() && !turret.isRemoved()).toList();
        return this.turrets;
    }

    /** 터렛과 자원 수확 주민 */
    public List<LivingEntity> units() {
        List<LivingEntity> units = new ArrayList<>(this.turrets());
        units.add(this.villager);
        return units;
    }

    public List<ServerPlayer> players() {
        return this.level.players().stream().filter(player -> player.isAlive() && !player.isSpectator()
                && player.distanceToSqr(this.villager) <= Live.RANGE * Live.RANGE).toList();
    }

    /** 도장을 찍은 사람. 가까이에 살아 있을 때만 */
    @Nullable
    public ServerPlayer signer() {
        ServerPlayer signer = this.live.signer();
        return signer != null && signer.isAlive() && signer.level() == this.level && signer.distanceToSqr(this.villager) <= Live.RANGE * Live.RANGE * 4.0D ? signer : null;
    }

    @Nullable
    public <T> T any(List<T> list) {
        return list.isEmpty() ? null : list.get(this.random.nextInt(list.size()));
    }

    @Nullable
    public static <T extends Entity> T nearest(List<T> list, Vec3 at) {
        return list.stream().min(Comparator.comparingDouble(entity -> entity.distanceToSqr(at))).orElse(null);
    }

    /** 주민 둘레의 땅 위 */
    public Vec3 around(double from, double to) {
        double angle = this.random.nextDouble() * Math.PI * 2.0D;
        double radius = from + this.random.nextDouble() * (to - from);
        return this.surface(this.villager.getX() + Math.cos(angle) * radius, this.villager.getZ() + Math.sin(angle) * radius);
    }

    public Vec3 surface(double x, double z) {
        return new Vec3(x, this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)), z);
    }

    /** 이만큼 다치게 합니다. 준 피해는 주민의 것으로 칩니다. */
    public boolean strike(LivingEntity victim, double amount) {
        return Foes.hurt(victim, this.villager, this.villager, amount);
    }

    // ── 알리기 ──

    public MutableComponent text(String key, Object... args) {
        return Component.translatable(changmin_villager_turret.MODID + ".roulette.fight." + key, args);
    }

    /** 화면 아래 한 줄 */
    public void say(String key, ChatFormatting color, Object... args) {
        MutableComponent text = this.text(key, args).withStyle(color);
        this.players().forEach(player -> player.displayClientMessage(text, true));
    }

    public void tell(MutableComponent text) {
        this.players().forEach(player -> player.displayClientMessage(text, false));
    }

    public void sound(SoundEvent sound, Vec3 at, float volume, float pitch) {
        this.level.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, volume, pitch);
    }
}
