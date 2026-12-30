package changmin.changmin_villager_turret.feature.turret.store;

import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;
import changmin.changmin_villager_turret.feature.animation.UnitAction;
import changmin.changmin_villager_turret.feature.animation.UnitAnimationSet;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.rewards.StatueEffects;
import changmin.changmin_villager_turret.roulette.effect.Rules;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import changmin.changmin_villager_turret.screens.menu.ShopMenu;
import changmin.changmin_villager_turret.screens.shop.ShopStock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.entity.PartEntity;

import javax.annotation.Nullable;

/**
 * 상점 주민. 우클릭하면 상점 창이 열립니다.
 * 앞에 놓인 가판대는 이 엔티티의 일부입니다. 놓을 자리가 막혀 있으면 가판대 없이 서 있습니다.
 */
public class TurretStoreEntity extends PathfinderMob implements AnimatedUnit {
    private static final String STOCK = "ShopStock";
    private static final String FACING = "StallFacing";

    private static final EntityDataAccessor<Integer> ANIMATION = SynchedEntityData.defineId(TurretStoreEntity.class, EntityDataSerializers.INT);
    /** 가판대가 보는 방향(0~3)과 아래 표시들 */
    private static final EntityDataAccessor<Integer> STALL = SynchedEntityData.defineId(TurretStoreEntity.class, EntityDataSerializers.INT);
    /** 방금 판 물건과 받은 값. 파는 동작에서 손에 들립니다. */
    private static final EntityDataAccessor<ItemStack> SOLD = SynchedEntityData.defineId(TurretStoreEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> PAID = SynchedEntityData.defineId(TurretStoreEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final int HAS_STALL = 4, HAS_CRATE = 8, ATTENDING = 16;

    private static final UnitAction GREET = new UnitAction("greet", 4.2D);
    private static final UnitAction SELL = new UnitAction("sell", 7.0D);
    private static final UnitAction SHRUG = new UnitAction("shrug", 2.6D);
    private static final UnitAction BYE = new UnitAction("bye", 2.6D);
    private static final UnitAction LEDGER = new UnitAction("ledger", 6.6D);
    private static final UnitAnimationSet ANIMATIONS = UnitAnimationSet.of(GREET, SELL, SHRUG, BYE, LEDGER, UnitAnimationSet.HURT);
    private static final int DEATH_TICKS = 96;

    /** 손님이 이 안에 들어오면 맞이하고, 더 멀어지면 배웅합니다. (블록) */
    private static final double NEAR = 7.0D, FAR = 9.0D;
    /** 같은 손님이 드나들 때마다 인사하지 않게 두는 사이(틱) */
    private static final int GREET_GAP = 600;

    private final UnitAnimator animator = new UnitAnimator(this, ANIMATION);
    private final StallPart stall = new StallPart(this);
    private final PartEntity<?>[] parts = {this.stall};

    /** 가판대 방향을 정했는지 */
    private boolean placed;
    private boolean soldSomething;
    private long nextGreet;
    private long sellingUntil;
    private long ledgerAt;

    private ShopStock stock = new ShopStock();

    private static final String NAME_KEY = "changmin_villager_turret.store.name";
    /** 예전 버전이 저장한 고정 이름. 불러올 때 번역 이름으로 바꿔 줍니다. */
    private static final String LEGACY_NAME = "상점";

    public TurretStoreEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        // 이름은 언어 파일을 따릅니다 (한국어: 상점 / 영어: Shop)
        this.setCustomName(new TranslatableComponent(NAME_KEY));
        this.setCustomNameVisible(true);
        this.setPersistenceRequired(); // 디스폰 방지
    }

    @Override
    protected void registerGoals() {
        // 손님을 바라보는 일은 customServerAiStep에서 합니다.
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0D) // 체력 30 설정
                .add(Attributes.MOVEMENT_SPEED, 0.0D); // 이동 속도 제로화
    }

    @Override
    public void travel(Vec3 travelVector) {
        // 화살이나 폭발에 맞아도 가판대째 미끄러지지 않게 합니다
        this.setDeltaMovement(0.0D, this.getDeltaMovement().y, 0.0D);
        super.travel(Vec3.ZERO);
    }

    @Override
    public boolean isPushable() {
        return false; // 밀쳐짐 방지
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!this.isAlive()) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer serverPlayer) {
            if (Rules.isShopClosed(this)) {
                this.animator.play(SHRUG);
                serverPlayer.displayClientMessage(new TranslatableComponent("changmin_villager_turret.roulette.fight.closed_shop").withStyle(ChatFormatting.RED), true);
                return InteractionResult.CONSUME;
            }
            this.refreshStock();
            ShopMenu.open(serverPlayer, this);
        }
        return InteractionResult.sidedSuccess(this.level.isClientSide);
    }

    // ── 가판대 ──

    /** 스폰알이나 명령어로 부르면 가판대가 가까운 플레이어 쪽을 향합니다. */
    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason, @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        Player player = level.getNearestPlayer(this, 16.0D);
        if (player != null) {
            this.setYRot((float) (Mth.atan2(player.getZ() - this.getZ(), player.getX() - this.getX()) * Mth.RAD_TO_DEG) - 90.0F);
        }
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    public Direction stallFacing() {
        return Direction.from2DDataValue(this.entityData.get(STALL) & 3);
    }

    public boolean hasStall() {
        return flag(HAS_STALL);
    }

    /** 가판대 옆의 궤짝도 놓을 자리가 있는지 */
    public boolean hasCrate() {
        return flag(HAS_CRATE);
    }

    private boolean flag(int bit) {
        return (this.entityData.get(STALL) & bit) != 0;
    }

    private void flag(int bit, boolean on) {
        int value = this.entityData.get(STALL);
        this.entityData.set(STALL, on ? value | bit : value & ~bit);
    }

    /** 가판대 기준의 상자(오른쪽, 위, 앞)를 월드 좌표로 바꿉니다. */
    private AABB stallBox(Direction facing, double side0, double side1, double y0, double y1, double front0, double front1) {
        Vec3 front = Vec3.atLowerCornerOf(facing.getNormal());
        Vec3 side = Vec3.atLowerCornerOf(facing.getClockWise().getNormal());
        return new AABB(this.position().add(front.scale(front0)).add(side.scale(side0)).add(0.0D, y0, 0.0D),
                this.position().add(front.scale(front1)).add(side.scale(side1)).add(0.0D, y1, 0.0D));
    }

    /** 판매대부터 천막까지. 눌러서 상점을 열거나 몸이 막히는 범위입니다. */
    public AABB stallBounds() {
        return stallBox(this.stallFacing(), -1.25D, 1.25D, 0.0D, 2.6D, 0.4D, 1.1D);
    }

    private boolean isFree(AABB box) {
        return !this.level.getBlockCollisions(this, box).iterator().hasNext();
    }

    private boolean stallFits(Direction facing) {
        return isFree(stallBox(facing, -1.24D, 1.24D, 0.3D, 2.85D, 0.35D, 1.2D));
    }

    private void updateStall() {
        if (!this.placed) {
            this.placed = true;
            Direction wanted = Direction.fromYRot(this.getYRot());
            Direction facing = wanted;
            for (Direction other : new Direction[]{wanted, wanted.getClockWise(), wanted.getCounterClockWise(), wanted.getOpposite()}) {
                if (stallFits(other)) {
                    facing = other;
                    break;
                }
            }
            this.entityData.set(STALL, this.entityData.get(STALL) & ~3 | facing.get2DDataValue());
            this.setYRot(facing.toYRot());
            this.setYBodyRot(facing.toYRot());
            this.setYHeadRot(facing.toYRot());
        }
        Direction facing = this.stallFacing();
        flag(HAS_STALL, stallFits(facing));
        // 도안의 궤짝은 상인의 오른쪽에 있습니다
        flag(HAS_CRATE, isFree(stallBox(facing, 1.3D, 1.8D, 0.3D, 0.65D, 0.4D, 1.0D)));
    }

    @Override
    public boolean isMultipartEntity() {
        return true;
    }

    @Override
    public PartEntity<?>[] getParts() {
        return this.parts;
    }

    @Override
    public void setId(int id) {
        super.setId(id);
        this.stall.setId(id + 1);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.hasStall() ? this.getBoundingBox().inflate(1.9D, 1.0D, 1.9D) : super.getBoundingBoxForCulling();
    }

    // ── 손님 맞이 ──

    private boolean isSelling() {
        return this.level.getGameTime() < this.sellingUntil;
    }

    /** 상점 창을 닫았을 때: 샀으면 물건을 건네고, 재료가 모자라 못 샀으면 어깨를 으쓱합니다. */
    public void onShopClosed(ItemStack sold, ItemStack paid, boolean refused) {
        if (!this.isAlive() || this.isSelling()) return;
        if (!sold.isEmpty()) {
            this.entityData.set(SOLD, sold.copy());
            this.entityData.set(PAID, paid.copy());
            this.soldSomething = true;
            this.sellingUntil = this.level.getGameTime() + (long) (SELL.seconds() * 20.0D);
            this.animator.play(SELL);
        } else if (refused) {
            this.animator.play(SHRUG);
        }
    }

    public ItemStack soldItem() {
        return this.entityData.get(SOLD);
    }

    public ItemStack paidItem() {
        return this.entityData.get(PAID);
    }

    private void attendCustomers() {
        long now = this.level.getGameTime();
        boolean before = flag(ATTENDING);
        Player customer = this.level.getNearestPlayer(this, before ? FAR : NEAR);
        if (customer != null) {
            this.ledgerAt = 0L;
            this.getLookControl().setLookAt(customer, 10.0F, 30.0F);
            if (!before && now >= this.nextGreet) this.animator.play(GREET);
            this.nextGreet = now + GREET_GAP;
        } else if (before) {
            if (this.soldSomething && !this.isSelling()) {
                this.animator.play(BYE);
                this.ledgerAt = now + (long) (BYE.seconds() * 20.0D) + UnitAnimator.TRANSITION_TICKS;
            }
            this.soldSomething = false;
        } else if (this.ledgerAt > 0L && now >= this.ledgerAt) {
            this.ledgerAt = 0L;
            this.animator.play(LEDGER);
        }
        flag(ATTENDING, customer != null);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        attendCustomers();
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level.isClientSide) {
            if (!this.placed || this.tickCount % 20 == 0) updateStall();
            this.animator.tickServer();
        }
        this.stall.follow();
    }

    /** 가판대가 있으면 몸은 늘 가판대 쪽을 보고, 손님 쪽으로는 조금만 돌립니다. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                TurretStoreEntity store = TurretStoreEntity.this;
                if (store.isDeadOrDying()) return;
                float target;
                if (store.hasStall()) {
                    float yaw = store.stallFacing().toYRot();
                    target = yaw + Mth.clamp(Mth.wrapDegrees(store.yHeadRot - yaw) * 0.5F, -18.0F, 18.0F);
                } else {
                    float diff = Mth.wrapDegrees(store.yHeadRot - store.yBodyRot);
                    target = store.yBodyRot + Math.signum(diff) * Math.max(0.0F, Math.abs(diff) - 45.0F);
                }
                store.yBodyRot += Mth.clamp(Mth.wrapDegrees(target - store.yBodyRot), -5.0F, 5.0F);
            }
        };
    }

    // ── 동작 ──

    @Override
    public UnitAnimator getAnimator() {
        return this.animator;
    }

    @Override
    public UnitAnimationSet animationSet() {
        return ANIMATIONS;
    }

    /** 손님이 없으면 가판대에 턱을 괴고 기다립니다. */
    @Override
    public String baseAnimation() {
        return this.hasStall() && !flag(ATTENDING) ? "lean" : "idle";
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ANIMATION, 0);
        this.entityData.define(STALL, 0);
        this.entityData.define(SOLD, ItemStack.EMPTY);
        this.entityData.define(PAID, ItemStack.EMPTY);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean result = super.hurt(source, amount);
        if (result && !this.level.isClientSide && this.isAlive()) {
            this.sellingUntil = 0L;
            this.animator.play(UnitAnimationSet.HURT);
        }
        return result;
    }

    @Override
    protected void tickDeath() {
        this.deathTime++;
        if (this.deathTime >= DEATH_TICKS && !this.level.isClientSide) {
            this.level.broadcastEntityEvent(this, (byte) 60); // 연기
            this.remove(RemovalReason.KILLED);
        }
    }

    /** 특가와 희귀 장터 물건 */
    public ShopStock stock() {
        return this.stock;
    }

    /** 때가 되었으면 새 물건을 들입니다. */
    public void refreshStock() {
        this.stock.refresh(this.level.getGameTime(), rareChance(), this.random);
    }

    /** 때를 기다리지 않고 새 물건을 들입니다. */
    public void rollStock() {
        this.stock.roll(rareChance(), this.random);
    }

    private double rareChance() {
        double bonus = this.level instanceof ServerLevel server ? StatueEffects.rareShopBonus(server, this.blockPosition()) : 0.0D;
        return ScreensConfig.RARE_CHANCE.get() + bonus;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put(STOCK, this.stock.save());
        if (this.placed) tag.putByte(FACING, (byte) this.stallFacing().get2DDataValue());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains(STOCK)) this.stock = ShopStock.load(tag.getCompound(STOCK));
        if (tag.contains(FACING)) {
            this.placed = true;
            this.entityData.set(STALL, this.entityData.get(STALL) & ~3 | tag.getByte(FACING) & 3);
        }
        // 예전 세이브의 한국어 고정 이름("상점")을 번역 이름으로 교체 (영어 클라이언트에서도 올바르게 표시)
        Component name = this.getCustomName();
        if (name != null && LEGACY_NAME.equals(name.getString())) {
            this.setCustomName(new TranslatableComponent(NAME_KEY));
        }
    }
}
