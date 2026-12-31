package changmin.changmin_villager_turret.feature.turret.common;

import java.util.List;
import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.api.Shouter;
import changmin.changmin_villager_turret.api.TurretLook;
import changmin.changmin_villager_turret.api.Ultimate;
import changmin.changmin_villager_turret.api.UnitVoice;
import changmin.changmin_villager_turret.combat.carry.CarryUnit;
import changmin.changmin_villager_turret.combat.carry.HeroPost;
import changmin.changmin_villager_turret.screens.menu.UpgradeMenu;
import changmin.changmin_villager_turret.feature.animation.TurretBodyControl;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.guide.TurretAdvancements;
import changmin.changmin_villager_turret.signs.net.LevelCue;
import changmin.changmin_villager_turret.signs.net.SignsNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;

/**
 * 🏗️ 거래(업그레이드) UI를 가진 모든 주민 터렛의 공통 부모 클래스
 *
 * 주민 터렛·삼지창·탱커·치유 토템·번개 마법사·플라즈마 마법사·벌 소환사 7종이
 * 똑같이 복사해 쓰던 코드를 한 곳으로 모았습니다.
 *   - Merchant(거래 화면) 필수 메서드
 *   - 거래 플레이어 / 거래 목록 필드
 *   - 밀리지 않는 고정형 터렛 설정
 *   - 레벨·경험치 공통 API (렌더러·타겟팅 등에서 터렛 종류 상관없이 사용 가능)
 *   - 레벨업 연출, 업그레이드 발전과제
 *
 * 새 터렛을 만들 때는 이 클래스를 상속하고 getOffers()/onTradeCompleted()와
 * 레벨 관련 4개 메서드만 구현하면 됩니다.
 */
public abstract class AbstractTurretEntity extends PathfinderMob implements IAlly, Merchant, AnimatedUnit, CarryUnit {

    private static final EntityDataAccessor<Integer> ANIMATION = SynchedEntityData.defineId(AbstractTurretEntity.class, EntityDataSerializers.INT);
    /** 영웅이 한가롭게 거니는 중인지 */
    private static final EntityDataAccessor<Boolean> AMBLING = SynchedEntityData.defineId(AbstractTurretEntity.class, EntityDataSerializers.BOOLEAN);

    /** 이 안에 있는 플레이어가 높은 레벨의 발전과제를 얻습니다. */
    private static final double VETERAN_RANGE = 16.0D;

    @Nullable
    protected Player tradingPlayer;
    @Nullable
    protected MerchantOffers offers;

    protected final UnitAnimator animator = new UnitAnimator(this, ANIMATION);

    protected AbstractTurretEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    // ── 새 모습의 동작 ──
    @Override
    public UnitAnimator getAnimator() {
        return this.animator;
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new TurretBodyControl(this);
    }

    /** 쓰러지는 동작이 끝난 뒤에 사라집니다. (바닐라는 1초) */
    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= UnitAnimationSet.TURRET_DEATH_TICKS && !this.level().isClientSide) {
            this.level().broadcastEntityEvent(this, (byte) 60); // 연기
            this.remove(Entity.RemovalReason.KILLED);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ANIMATION, 0);
        this.entityData.define(AMBLING, false);
    }

    public boolean isAmbling() { return this.entityData.get(AMBLING); }
    public void setAmbling(boolean ambling) { this.entityData.set(AMBLING, ambling); }

    /** 거닐 때는 느려진 만큼 걸음도 천천히 돌려야 발이 미끄러지지 않습니다. */
    @Override
    public double baseSpeed() {
        return isAmbling() && baseAnimation().equals("walk") ? HeroPost.AMBLE_PACE : 1.0D;
    }

    /** 몸을 적에게 돌리고 있어야 하는지 */
    protected boolean isFighting() {
        LivingEntity target = this.getTarget();
        return target != null && target.isAlive() || this.animator.isWindingUp();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide) {
            this.animator.tickServer();
            this.setAggressive(this.isFighting());
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && this.isAlive()) this.onDamaged();
        return damaged;
    }

    /** 실제로 피해를 입었을 때의 동작 */
    protected void onDamaged() {
        this.animator.playIfFree(UnitAnimationSet.HURT);
    }

    // ── 레벨·경험치 공통 API ──
    public abstract int getTurretLevel();

    /** 궁극기가 얼마나 찼는지. 서버에서만 맞는 값입니다. 궁극기가 없으면 null */
    @Nullable
    public Ultimate ultimate() { return null; }

    /** 레벨에 따라 모습이 바뀌는 터렛인지. 스스로 모습을 바꾸는 황금 여왕과 황금 박쥐는 아닙니다. */
    public boolean hasLevelLooks() { return true; }

    public abstract int getXp();
    public abstract int getNeededXp();
    public abstract void addXp(int amount);

    /** 업그레이드 구매 시 각 터렛이 처리할 내용 (예전 notifyTrade 본문) */
    protected abstract void onTradeCompleted(MerchantOffer offer);

    /**
     * 같은 업그레이드를 ahead번 더 산 다음의 값. 업그레이드 창이 여러 번 살 값을 미리 더할 때 씁니다.
     *
     * @param now 지금 값
     */
    public List<ItemStack> costLater(String type, List<ItemStack> now, int ahead) {
        return now;
    }

    /** 업그레이드 적용 후 거래 목록을 다시 만들고, 열려 있는 거래 화면을 새로고침합니다. */
    public void refreshTradeScreen() {
        this.overrideOffers(null);
        Player player = this.getTradingPlayer();
        if (player != null) {
            this.openTradingScreen(player, this.getDisplayName(), this.getVillagerXp());
        }
    }

    /** 바닐라 거래 창 대신 전용 업그레이드 창을 엽니다. */
    @Override
    public void openTradingScreen(Player player, Component title, int level) {
        if (player instanceof ServerPlayer serverPlayer) UpgradeMenu.open(serverPlayer, this);
    }

    /**
     * 현재 거래 목록을 캐시를 건드리지 않고 새로 만들어 돌려줍니다.
     * 클라이언트에서 이름표 ★(업그레이드 가능) 판정에 사용합니다.
     */
    public MerchantOffers previewOffers() {
        MerchantOffers saved = this.offers;
        this.offers = null;
        try {
            return this.getOffers();
        } finally {
            this.offers = saved;
        }
    }

    /**
     * 🎉 레벨업 연출: 파티클 + 터렛 옆에 솟는 "Lv.N!" 글자. 모습이 바뀌는 레벨에는 빛기둥도 섭니다. (signs/client/LevelUpArt)
     * 각 터렛의 addXp()에서 레벨이 오른 직후 호출됩니다.
     */
    protected void celebrateLevelUp(int newLevel) {
        if (!(this.level() instanceof ServerLevel serverLevel)) return;
        this.animator.playIfFree(UnitAnimationSet.CHEER);

        boolean grown = this.hasLevelLooks() && TurretLook.changesAt(newLevel);
        ModParticles.fountain(serverLevel, this, ModParticles.LEVELUP_STAR.get(), grown ? 26 : 12, grown ? 0.34D : 0.22D);
        ModParticles.fountain(serverLevel, this, ModParticles.LEVELUP_EMERALD.get(), grown ? 14 : 7, grown ? 0.26D : 0.16D);
        SignsNetwork.sendToWatchers(this, new LevelCue(this.getId(), newLevel, grown));

        if (newLevel < TurretAdvancements.VETERAN_LEVEL) return;
        for (ServerPlayer player : serverLevel.players()) {
            if (player.distanceToSqr(this) <= VETERAN_RANGE * VETERAN_RANGE) TurretAdvancements.award(player, TurretAdvancements.VETERAN);
        }
    }

    // ── Merchant 필수 구현 (모든 터렛 공통) ──
    @Override
    public final void notifyTrade(MerchantOffer offer) {
        this.onTradeCompleted(offer);
        if (!this.level().isClientSide && this.tradingPlayer instanceof ServerPlayer serverPlayer) {
            TurretAdvancements.award(serverPlayer, TurretAdvancements.FIRST_UPGRADE);
        }
    }

    @Override public void setTradingPlayer(@Nullable Player player) { this.tradingPlayer = player; }
    @Override @Nullable public Player getTradingPlayer() { return this.tradingPlayer; }
    @Override public void overrideOffers(@Nullable MerchantOffers offers) { this.offers = offers; }
    @Override public void notifyTradeUpdated(ItemStack stack) {}
    @Override public int getVillagerXp() { return 0; }
    @Override public void overrideXp(int xp) {}
    @Override public boolean showProgressBar() { return false; }
    @Override public SoundEvent getNotifyTradeSound() { return SoundEvents.VILLAGER_YES; }
    @Override public boolean isClientSide() { return this.level().isClientSide; }

    // ── 고정형 터렛: 다른 엔티티에 밀리지 않음 ──
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}

    // ── 터렛이 죽거나 사라지면(회수·언로드 포함) 열려 있던 업그레이드 화면을 닫음 ──
    // 거래 플레이어를 비우면 MerchantMenu.stillValid()가 false가 되어 서버가 화면을 닫습니다. (바닐라 주민의 stopTrading과 같은 방식)
    // 예전에는 화면이 남아 있어서, 없어진 터렛에 업그레이드를 사면 토큰만 사라졌습니다.
    protected void stopTrading() {
        this.setTradingPlayer(null);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        this.stopTrading();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        this.stopTrading();
        super.remove(reason);
    }

    // ── 설치한 터렛은 플레이어가 멀리 가도 사라지지 않음 ──
    // (바닐라 Mob은 기본적으로 32블록 밖에서 무작위로, 128블록 밖에서 즉시 디스폰됩니다)
    @Override public boolean removeWhenFarAway(double distanceToClosestPlayer) { return false; }

    // ── 목소리 ──
    private final Shouter shouter = new Shouter(this, voice());

    /** 이 유닛의 목소리. 따로 정하지 않으면 모든 터렛이 같이 쓰는 목소리입니다. 생성자에서 불리므로 상수만 돌려주세요. */
    protected UnitVoice voice() { return UnitVoice.COMMON; }

    /** 공격 기합. 너무 잦지 않게 가끔만 냅니다. */
    public void shout() { this.shouter.shout(); }

    /** 궁극기 외침 */
    public void cry() { this.shouter.cry(); }

    /** 영웅의 혼잣말은 터렛보다 뜸하게 냅니다. */
    @Override public int getAmbientSoundInterval() { return voice().isHero() ? UnitVoice.HERO_IDLE_TICKS : super.getAmbientSoundInterval(); }
    @Override protected SoundEvent getAmbientSound() { return voice().idle(); }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return voice().hurt(); }
    @Override protected SoundEvent getDeathSound() { return voice().death(); }
}
