package changmin.changmin_villager_turret.feature.turret.villager_turret;

import software.bernie.geckolib.animatable.GeoEntity;
import changmin.changmin_villager_turret.trail.Impact;
import changmin.changmin_villager_turret.api.ModSounds;
import net.minecraft.sounds.SoundEvent;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.world.entity.EntityType;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import changmin.changmin_villager_turret.config.TurretConfig;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;

/**
 * 🏹 주민 터렛 전용 화살
 *
 * 예전에는 "turret_arrow", "poison_3" 같은 문자열 태그를 화살에 붙이고 맞을 때마다 parseInt로 다시 읽었습니다.
 * 이제는 필드로 바로 들고 다니므로 오타 위험과 문자열 파싱 비용이 사라집니다.
 *
 * 새 화살 모습으로 그리기 위해 바닐라 화살과 다른 엔티티 종류(turret_arrow)를 씁니다.
 *
 * 수명이 다하면 스스로 사라지므로, 월드 전체 엔티티를 1초마다 순회하던 정리 루프가 필요 없습니다.
 */
public class TurretArrow extends Arrow implements GeoEntity {

    private static final RawAnimation FLY = RawAnimation.begin().thenLoop("fly");

    /** 모습의 번호. 가장 레벨이 높은 강화를 따르고, 강공격은 8을 더합니다. */
    private static final EntityDataAccessor<Byte> LOOK = SynchedEntityData.defineId(TurretArrow.class, EntityDataSerializers.BYTE);
    private static final String[] MODELS = {"turret_arrow", "turret_arrow_poison", "turret_arrow_wither", "turret_arrow_slow", "turret_arrow_weak", "turret_arrow_power"};
    private static final int POWER = 5, BIG = 8;

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);

    /** 사격 모드: 0 일반, 1 부채꼴, 2 점사, 3 넉백, 4 동시 강공격 */
    private int shotMode = 0;
    private boolean passBlocks = false;
    private int poisonLevel = 0;
    private int witherLevel = 0;
    private int slownessLevel = 0;
    private int weaknessLevel = 0;
    private int maxLifeTicks = 200;
    /** 화면에서만 씁니다. 적에게 닿은 뒤 서버가 화살을 지우기를 기다리는 틱 */
    private int landed = 0;
    private Vec3 landing = Vec3.ZERO;

    public TurretArrow(EntityType<? extends Arrow> type, Level level) {
        super(type, level);
    }

    public TurretArrow(Level level, LivingEntity shooter) {
        super(ModEntityTypes.TURRET_ARROW.get(), level);
        this.setOwner(shooter);
        this.setPos(shooter.getX(), shooter.getEyeY() - 0.1D, shooter.getZ());
        this.maxLifeTicks = TurretConfig.arrowLifetime();
    }

    @Override
    public void tick() {
        if (this.landed > 0) {
            this.landed--;
            return;
        }
        super.tick();
        if (this.landed > 0) this.setPos(this.landing);
        // 수명 초과 시 자동 소멸 (서버 전용)
        if (!this.level().isClientSide && this.tickCount > this.maxLifeTicks) {
            this.discard();
        }
    }

    // ── 모습 ──
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(LOOK, (byte) 0);
    }

    private void restyle() {
        int[] levels = {0, this.poisonLevel, this.witherLevel, this.slownessLevel, this.weaknessLevel};
        int look = 0;
        for (int i = 1; i < levels.length; i++) if (levels[i] > levels[look]) look = i;
        boolean big = this.shotMode == 4;
        this.entityData.set(LOOK, (byte) ((look == 0 && big ? POWER : look) + (big ? BIG : 0)));
    }

    /** 0 기본, 1 독, 2 위더, 3 감속, 4 나약함, 5 강공격 */
    public int look() { return Math.min(this.entityData.get(LOOK) % BIG, POWER); }
    public float scale() { return this.entityData.get(LOOK) >= BIG ? 1.35F : 1.0F; }
    public String modelName() { return MODELS[this.look()]; }
    public boolean isStuck() { return this.inGround || this.landed > 0; }
    /** 맞은 화살이 바닐라처럼 뒤로 튕겨 보이지 않게 숨깁니다. */
    public boolean isSpent() { return this.landed > 0; }

    /** 맞은 자리에서 터지는 모습을 보냅니다. */
    public void burst(net.minecraft.world.entity.Entity target) {
        Impact.ARROW.at(this.level(), Impact.skin(this, target), this.look(), this.scale());
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        if (this.level().isClientSide) {
            this.landed = 5;
            this.landing = Impact.skin(this, result.getEntity());
            return;
        }
        this.burst(result.getEntity());
        this.openGuard(result.getEntity());
        super.onHitEntity(result);
    }

    @Override
    protected void onHitBlock(BlockHitResult result) {
        Impact.ARROW.at(this.level(), result.getLocation(), this.look(), this.scale() * 0.55D);
        super.onHitBlock(result);
    }

    // 점사(2)·넉백(3)·강공격(4) 화살은 맞힌 몹의 무적 시간을 리셋합니다.
    public boolean resetsInvulnerability() { return this.shotMode >= 2 && this.shotMode <= 4; }

    /** 점사는 다른 공격에 막 맞은 적에게도 모든 발이 들어갑니다. */
    void openGuard(net.minecraft.world.entity.Entity target) {
        if (this.shotMode == 2) target.invulnerableTime = 0;
    }

    public int getShotMode() { return shotMode; }
    public void setShotMode(int shotMode) { this.shotMode = shotMode; this.restyle(); }
    public boolean isPassBlocks() { return passBlocks; }
    public void setPassBlocks(boolean passBlocks) { this.passBlocks = passBlocks; }
    public int getPoisonLevel() { return poisonLevel; }
    public void setPoisonLevel(int poisonLevel) { this.poisonLevel = poisonLevel; this.restyle(); }
    public int getWitherLevel() { return witherLevel; }
    public void setWitherLevel(int witherLevel) { this.witherLevel = witherLevel; this.restyle(); }
    public int getSlownessLevel() { return slownessLevel; }
    public void setSlownessLevel(int slownessLevel) { this.slownessLevel = slownessLevel; this.restyle(); }
    public int getWeaknessLevel() { return weaknessLevel; }
    public void setWeaknessLevel(int weaknessLevel) { this.weaknessLevel = weaknessLevel; this.restyle(); }

    // 🛡️ 아군(플레이어·주민·터렛)은 맞히지 않고 그대로 통과합니다.
    @Override
    protected boolean canHitEntity(net.minecraft.world.entity.Entity entity) {
        return super.canHitEntity(entity) && !changmin.changmin_villager_turret.ally.IAlly.isAllyEntity(entity);
    }

    // ── 날아가는 동작 ──
    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "main", 0, event -> {
            event.getController().setAnimation(FLY);
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.factory;
    }

    @Override
    protected SoundEvent getDefaultHitGroundSoundEvent() {
        return ModSounds.PROJECTILE_ARROW_HIT.get();
    }
}
