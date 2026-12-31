package changmin.changmin_villager_turret.dare.devil;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.dare.DareConfig;
import changmin.changmin_villager_turret.dare.DareModule;
import changmin.changmin_villager_turret.dare.DareRecords;
import changmin.changmin_villager_turret.dare.net.DareNetwork;
import changmin.changmin_villager_turret.dare.net.DareNews;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.registry.ModItems;
import changmin.changmin_villager_turret.roulette.Records;
import changmin.changmin_villager_turret.roulette.Roller;
import changmin.changmin_villager_turret.roulette.RouletteModule;
import changmin.changmin_villager_turret.screens.wave.WaveDirector;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 악마의 본모습. 하드 도장을 끝까지 깬 사람이 증표로 부르고, 싸우는 동안 그 주민의 웨이브는 멈춥니다.
 * 저장하지 않으므로 나갔다 오면 결투는 없던 일이 됩니다. 공격은 {@link DevilAttacks}에 있습니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public class TrueDevilEntity extends Monster implements IZombieTribe {

    /** 화면에서도 쓰는 동작 이름. 번호로 보냅니다. */
    private static final List<String> CLIPS = List.of("idle", "appear", "fire", "slam", "cards", "roll", "dice", "contract", "double", "jackpot", "laugh", "ko", "down");
    private static final Map<String, Integer> LENGTHS = Map.of("appear", 32, "fire", 48, "slam", 48, "cards", 40, "roll", 40, "dice", 40, "contract", 120, "double", 52, "laugh", 48);
    /** 몸의 체력. 게임의 한도 때문에 설정한 체력은 받는 피해를 줄여서 맞춥니다. */
    private static final double BODY_HEALTH = 1000.0D;
    /** 룰렛 심장이 있는 높이와 크기 */
    private static final double HEART_UP = 3.55D;
    private static final double HEART_REACH = 0.85D;
    private static final int SYNC_INTERVAL = 5;
    private static final int LOST_TICKS = 200;
    static final int STUN_TICKS = 200;
    static final int LAST_TICKS = 400;
    private static final double LAST_HEALTH = 0.1D;
    private static final double ARENA = 9.0D;

    private static final EntityDataAccessor<Integer> CLIP = SynchedEntityData.defineId(TrueDevilEntity.class, EntityDataSerializers.INT);
    /** 심장이 빛나지 않는 가짜 */
    private static final EntityDataAccessor<Boolean> FAKE = SynchedEntityData.defineId(TrueDevilEntity.class, EntityDataSerializers.BOOLEAN);

    /** 결투하느라 웨이브가 멈춘 주민과 그 상대 */
    private static final Map<UUID, TrueDevilEntity> DUELS = new HashMap<>();

    @Nullable
    AbstractResourceVillagerEntity villager;
    @Nullable
    private UUID challenger;
    private DevilAttacks attacks;
    /** 가짜일 때의 진짜 */
    @Nullable
    private TrueDevilEntity original;
    private int life = Integer.MAX_VALUE;

    private int clipAt;
    private int phase = 1;
    private int stunned;
    /** 최후의 잭팟에서 남은 시간. -1이면 아직 */
    private int last = -1;
    private int downAt = -1;
    private int alone;
    private Vec3 hover = Vec3.ZERO;
    private boolean leaving;

    public TrueDevilEntity(EntityType<? extends TrueDevilEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.xpReward = 500;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, BODY_HEALTH).add(Attributes.KNOCKBACK_RESISTANCE, 1.0D)
                .add(Attributes.ATTACK_DAMAGE, 10.0D).add(Attributes.FOLLOW_RANGE, 64.0D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(CLIP, 0);
        this.entityData.define(FAKE, false);
    }

    @Override protected void registerGoals() {}

    // ── 부르기 ──

    /** 하드 도장을 끝까지 깨고 증표를 손에 들고 있는지 */
    public static boolean canCall(ServerPlayer player) {
        boolean token = player.getMainHandItem().is(RouletteModule.EQUAL_TOKEN.get()) || player.getMainHandItem().is(DareModule.SHINING_TOKEN.get());
        return token && Records.get(player.serverLevel()).best(player.getUUID(), true) >= Roller.most(true);
    }

    public static boolean isDueling(Entity villager) {
        TrueDevilEntity devil = DUELS.isEmpty() ? null : DUELS.get(villager.getUUID());
        return devil != null && !devil.isRemoved();
    }

    public static void start(AbstractResourceVillagerEntity villager, ServerPlayer challenger) {
        ServerLevel level = (ServerLevel) villager.level();
        TrueDevilEntity devil = DareModule.TRUE_DEVIL.get().create(level);
        if (devil == null || isDueling(villager)) return;
        devil.villager = villager;
        devil.challenger = challenger.getUUID();
        Vec3 way = challenger.position().subtract(villager.position()).multiply(1.0D, 0.0D, 1.0D);
        way = way.lengthSqr() < 0.01D ? Vec3.directionFromRotation(0.0F, villager.yBodyRot) : way.normalize();
        Vec3 at = devil.surface(villager.position().add(way.scale(ARENA + 1.0D)));
        float yaw = (float) Math.toDegrees(Mth.atan2(way.x, -way.z));
        devil.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        devil.setYHeadRot(yaw);
        devil.setYBodyRot(yaw);
        devil.hover = at;
        devil.setHealth(devil.getMaxHealth());
        devil.attacks = new DevilAttacks(devil, level);
        devil.play("appear");
        DUELS.put(villager.getUUID(), devil);
        level.addFreshEntity(devil);
        devil.attacks.open(at, yaw);
        level.playSound(null, devil.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.7F, 1.3F);
        devil.say("start", ChatFormatting.RED);
    }

    /** 진짜를 따라 하는 가짜 */
    TrueDevilEntity copy(Vec3 at, int ticks) {
        TrueDevilEntity fake = DareModule.TRUE_DEVIL.get().create(this.level());
        fake.original = this;
        fake.villager = this.villager;
        fake.entityData.set(FAKE, true);
        fake.life = ticks;
        fake.moveTo(at.x, at.y, at.z, this.getYRot(), 0.0F);
        fake.setHealth(this.getHealth());
        fake.hover = at;
        this.level().addFreshEntity(fake);
        return fake;
    }

    // ── 상태 ──

    public boolean isFake() { return this.entityData.get(FAKE); }
    public int phase() { return this.phase; }
    boolean isStunned() { return this.stunned > 0; }
    boolean isLast() { return this.last >= 0; }
    boolean isOver() { return this.leaving || this.downAt >= 0 || this.isRemoved(); }

    double share() {
        return Mth.clamp(this.getHealth() / this.getMaxHealth(), 0.0D, 1.0D);
    }

    @Nullable
    ServerPlayer challenger() {
        return this.challenger == null ? null : this.level().getServer().getPlayerList().getPlayer(this.challenger);
    }

    List<ServerPlayer> players() {
        return this.villager == null ? List.of() : WaveDirector.playersNear(this.villager).stream().filter(player -> player.isAlive() && !player.isSpectator()).toList();
    }

    void say(String key, ChatFormatting color, Object... args) {
        MutableComponent line = Component.translatable("changmin_villager_turret.dare.duel.say." + key, args).withStyle(color);
        if (this.villager != null) for (ServerPlayer player : WaveDirector.playersNear(this.villager)) player.displayClientMessage(line, false);
    }

    /** 이 자리의 땅 위 */
    Vec3 surface(Vec3 at) {
        return Foes.ground(this.level(), at.add(0.0D, 3.0D, 0.0D), this);
    }

    /** 주민 둘레의 아무 땅 */
    Vec3 around(double from, double to) {
        double angle = this.random.nextDouble() * Math.PI * 2.0D, far = from + this.random.nextDouble() * (to - from);
        return this.surface(this.villager.position().add(Math.cos(angle) * far, 0.0D, Math.sin(angle) * far));
    }

    // ── 동작 ──

    void play(String clip) {
        int serial = this.entityData.get(CLIP) / 100 + 1;
        this.entityData.set(CLIP, serial % 1000 * 100 + CLIPS.indexOf(clip));
        this.clipAt = this.tickCount;
    }

    public String clip() {
        String clip = CLIPS.get(this.entityData.get(CLIP) % 100);
        return clip.equals("idle") && this.isFake() ? "idle_fake" : clip;
    }

    public boolean isLooping() {
        return this.clip().startsWith("idle") || this.clip().equals("jackpot");
    }

    public float clipSeconds(float partialTick) {
        return Math.max(0.0F, this.tickCount - this.clipAt + partialTick) / 20.0F;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CLIP.equals(key) && this.level().isClientSide) this.clipAt = this.tickCount;
    }

    // ── 매 틱 ──

    @Override
    public void aiStep() {
        if (this.level().isClientSide) {
            super.aiStep();
            if (this.random.nextInt(3) == 0) this.level().addParticle(ParticleTypes.FLAME, this.getRandomX(0.9D), this.getY() + this.random.nextDouble() * 5.0D, this.getRandomZ(0.9D), 0.0D, 0.03D, 0.0D);
            return;
        }
        this.setDeltaMovement(Vec3.ZERO);
        super.aiStep();
        if (this.isFake()) {
            if (this.original == null || this.original.isOver() || this.tickCount > this.life) this.vanish();
            else this.look();
            return;
        }
        if (this.villager == null || this.villager.isRemoved() || !this.villager.isAlive()) {
            this.end();
            return;
        }
        if (this.downAt >= 0) {
            this.attacks.tick();
            if (this.tickCount - this.downAt >= 70) this.fallen();
            return;
        }
        ServerPlayer challenger = this.challenger();
        boolean here = challenger != null && challenger.level() == this.level() && challenger.distanceToSqr(this.villager) < 72.0D * 72.0D;
        this.alone = here ? 0 : this.alone + 1;
        if (challenger != null && !challenger.isAlive() || this.alone > LOST_TICKS) {
            this.lose();
            return;
        }
        Integer length = LENGTHS.get(this.clip());
        if (length != null && this.tickCount - this.clipAt >= length) this.play(this.isLast() ? "jackpot" : "idle");
        this.turnPhase();
        this.move();
        this.attacks.tick();
        if (this.stunned > 0 && --this.stunned == 0) this.play("idle");
        if (this.isLast() && --this.last <= 0) this.fall();
        if (this.tickCount % SYNC_INTERVAL == 0) this.sync(false);
    }

    private void turnPhase() {
        int next = this.share() > 0.6D ? 1 : this.share() > 0.3D ? 2 : 3;
        if (next <= this.phase) return;
        this.phase = next;
        this.say("phase" + next, ChatFormatting.RED);
        this.level().playSound(null, this.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 2.5F, 0.5F);
        ((ServerLevel) this.level()).sendParticles(ParticleTypes.LAVA, this.getX(), this.getY() + 3.0D, this.getZ(), 60, 1.2D, 1.6D, 1.2D, 0.0D);
        if (!this.isStunned()) this.play("laugh");
    }

    /** 주민 둘레를 천천히 떠다닙니다. 기절하면 땅에 주저앉습니다. */
    private void move() {
        if (this.isStunned()) return;
        if (this.tickCount % 160 == 0 && !this.isLast()) this.hover = this.around(ARENA - 1.0D, ARENA + 2.0D);
        Vec3 way = this.hover.subtract(this.position());
        double far = way.length();
        if (far > 0.05D) {
            Vec3 step = way.scale(Math.min(1.0D, 0.18D / far));
            this.setPos(this.getX() + step.x, this.getY() + step.y, this.getZ() + step.z);
        }
        this.look();
    }

    private void look() {
        ServerPlayer player = (this.original != null ? this.original : this).challenger();
        Entity at = player != null ? player : this.villager;
        if (at == null) return;
        float yaw = (float) Math.toDegrees(Mth.atan2(-(at.getX() - this.getX()), at.getZ() - this.getZ()));
        float turned = Mth.approachDegrees(this.getYRot(), yaw, 5.0F);
        this.setYRot(turned);
        this.setYBodyRot(turned);
        this.setYHeadRot(turned);
    }

    void hoverAt(Vec3 at) {
        this.hover = at;
        this.setPos(at.x, at.y, at.z);
    }

    // ── 꽝과 최후의 잭팟 ──

    void stun() {
        this.stunned = STUN_TICKS;
        this.play("ko");
        this.say("ko", ChatFormatting.GREEN);
        this.level().playSound(null, this.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 1.2F, 0.6F);
    }

    /** 체력이 10%가 되면 한 번, 20초 동안 모든 것을 쏟아붓습니다. */
    private void lastStand() {
        this.last = LAST_TICKS;
        this.stunned = 0;
        this.play("jackpot");
        this.attacks.jackpot();
        this.say("jackpot", ChatFormatting.GOLD);
        this.level().playSound(null, this.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.0F, 1.6F);
    }

    // ── 맞기 ──

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(source, amount);
        if (this.isOver() || !(source.getEntity() instanceof LivingEntity attacker) || !Foes.isAlly(attacker) || this.clip().equals("appear")) return false;
        if (this.isFake()) {
            // 터렛은 속지 않습니다
            if (attacker instanceof ServerPlayer) this.burst();
            return false;
        }
        if (this.isLast()) {
            if (this.tickCount % 10 == 0) this.level().playSound(null, this.blockPosition(), SoundEvents.SHIELD_BLOCK, SoundSource.HOSTILE, 0.8F, 1.4F);
            return false;
        }
        boolean heart = !this.isStunned() && this.hitsHeart(source);
        float scaled = (float) (amount * (heart ? 2.0D : 1.0D) * BODY_HEALTH / DareConfig.DEVIL_HEALTH.get());
        float floor = (float) (this.getMaxHealth() * LAST_HEALTH);
        boolean ending = this.getHealth() - scaled <= floor;
        if (ending) scaled = Math.max(0.01F, this.getHealth() - floor);
        boolean hit = super.hurt(source, scaled);
        if (hit && heart) {
            Vec3 at = this.heart();
            ((ServerLevel) this.level()).sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 14, 0.3D, 0.3D, 0.3D, 0.3D);
            this.level().playSound(null, this.blockPosition(), SoundEvents.ARROW_HIT_PLAYER, SoundSource.HOSTILE, 0.8F, 0.8F);
        }
        if (hit && ending) this.lastStand();
        return hit;
    }

    private Vec3 heart() {
        return this.position().add(0.0D, HEART_UP, 0.0D).add(Vec3.directionFromRotation(0.0F, this.yBodyRot).scale(0.5D));
    }

    /** 가슴의 룰렛 심장을 맞혔는지. 손으로 때리면 보고 있는 곳, 쏘면 날아온 곳으로 봅니다. */
    private boolean hitsHeart(DamageSource source) {
        Vec3 heart = this.heart();
        AABB box = new AABB(heart, heart).inflate(HEART_REACH);
        Entity direct = source.getDirectEntity();
        if (direct == null) return false;
        if (direct == source.getEntity()) {
            Vec3 eye = direct.getEyePosition();
            return direct instanceof ServerPlayer && box.clip(eye, eye.add(direct.getLookAngle().scale(8.0D))).isPresent();
        }
        Vec3 at = direct.position();
        Vec3 way = direct.getDeltaMovement();
        return box.inflate(0.3D).contains(at) || way.lengthSqr() > 0.01D && box.clip(at.subtract(way), at.add(way.normalize().scale(4.0D))).isPresent();
    }

    /** 가짜를 때리면 폭발합니다. */
    private void burst() {
        Vec3 at = this.position().add(0.0D, 2.0D, 0.0D);
        ServerLevel level = (ServerLevel) this.level();
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, at.x, at.y, at.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        level.playSound(null, this.blockPosition(), SoundEvents.GENERIC_EXPLODE, SoundSource.HOSTILE, 1.5F, 0.8F);
        if (this.original != null && this.original.attacks != null) this.original.attacks.blast(this.position(), 5.0D, 9.0D);
        this.discard();
    }

    private void vanish() {
        ((ServerLevel) this.level()).sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 2.5D, this.getZ(), 40, 0.8D, 1.8D, 0.8D, 0.02D);
        this.discard();
    }

    // ── 끝 ──

    /** 20초를 버텨 냈습니다. */
    private void fall() {
        this.downAt = this.tickCount;
        this.play("down");
        this.attacks.close();
        this.sync(true);
        this.say("down", ChatFormatting.GOLD);
        this.level().playSound(null, this.blockPosition(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 1.0F, 0.8F);
    }

    private void fallen() {
        ServerLevel level = (ServerLevel) this.level();
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, this.getX(), this.getY() + 1.5D, this.getZ(), 2, 0.5D, 0.5D, 0.5D, 0.0D);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, this.getX(), this.getY() + 2.0D, this.getZ(), 200, 1.0D, 1.5D, 1.0D, 0.6D);
        DareRecords records = DareRecords.get(level);
        boolean first = records.duels(this.challenger) == 0;
        records.won(this.challenger);
        records.give(this.challenger, first ? List.of(new ItemStack(DareModule.SHINING_TOKEN.get()), new ItemStack(DareModule.IMP_BELL.get()))
                : List.of(new ItemStack(ModItems.CONDENSED_EMERALD.get(), DareConfig.DEVIL_AGAIN.get())));
        for (ServerPlayer player : this.players()) player.playNotifySound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        this.say(first ? "won" : "won_again", ChatFormatting.GOLD);
        this.end();
    }

    private void lose() {
        if (this.isOver()) return;
        this.say("lost", ChatFormatting.RED);
        for (ServerPlayer player : this.players()) player.playNotifySound(ModSounds.WAVE_FAIL.get(), SoundSource.NEUTRAL, 0.8F, 1.0F);
        this.level().playSound(null, this.blockPosition(), SoundEvents.WITCH_CELEBRATE, SoundSource.HOSTILE, 2.0F, 0.5F);
        this.vanish();
        this.end();
    }

    private void end() {
        this.leaving = true;
        if (this.attacks != null) this.attacks.close();
        this.sync(true);
        this.discard();
    }

    @Override
    public void remove(RemovalReason reason) {
        super.remove(reason);
        if (this.level().isClientSide || this.isFake() || this.villager == null) return;
        this.leaving = true;
        DUELS.remove(this.villager.getUUID(), this);
        if (this.attacks != null) this.attacks.close();
    }

    @Override
    public void die(DamageSource source) {
        // /kill로 없앤 때. 이긴 것으로 치지 않습니다
        this.end();
    }

    // ── 알리기 ──

    private void sync(boolean gone) {
        if (this.villager == null) return;
        CompoundTag news = new CompoundTag();
        if (!gone) {
            news.putInt("Devil", this.getId());
            news.putFloat("Health", (float) this.share());
            news.putInt("Phase", this.phase);
            news.putInt("Stun", this.stunned);
            news.putInt("Last", this.last);
            this.attacks.write(news);
        }
        for (ServerPlayer player : WaveDirector.playersNear(this.villager)) DareNetwork.tell(player, DareNews.Topic.DUEL, news);
    }

    // ── 자원 주민은 결투로 죽지 않습니다 ──

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        if (DUELS.isEmpty() || !(event.getEntity() instanceof AbstractResourceVillagerEntity villager) || !isDueling(villager) || event.getAmount() < villager.getHealth()) return;
        event.setCanceled(true);
        villager.setHealth(villager.getMaxHealth() * 0.5F);
        DUELS.get(villager.getUUID()).lose();
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (DUELS.isEmpty() || !(event.getEntity() instanceof ServerPlayer player)) return;
        for (TrueDevilEntity devil : List.copyOf(DUELS.values())) if (player.getUUID().equals(devil.challenger)) devil.lose();
    }

    // ── 몸 ──

    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return false; }
    @Override public boolean fireImmune() { return true; }
    @Override public boolean isInWall() { return false; }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(4.0D);
    }
}
