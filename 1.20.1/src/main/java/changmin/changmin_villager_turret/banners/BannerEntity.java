package changmin.changmin_villager_turret.banners;

import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import java.util.Set;

/** 꽂힌 배너. 같은 배너를 대고 누르면 하나로 합쳐지고, 웅크린 채 때리면 뽑힙니다. */
public class BannerEntity extends ClipEntity {

    private static final EntityDataAccessor<Integer> KIND = SynchedEntityData.defineId(BannerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COUNT = SynchedEntityData.defineId(BannerEntity.class, EntityDataSerializers.INT);
    /** 꽂은 때(초). 영역이 겹치면 나중에 꽂은 배너의 땅이 보입니다. */
    private static final EntityDataAccessor<Integer> PLANTED = SynchedEntityData.defineId(BannerEntity.class, EntityDataSerializers.INT);

    private static final String IDLE = "idle";
    private static final String ADD = "add";
    private static final int ADD_TICKS = 20;

    public BannerEntity(EntityType<? extends BannerEntity> type, Level level) {
        super(type, level);
    }

    @Override protected String firstClip() { return IDLE; }
    @Override protected Set<String> loops() { return Set.of(IDLE); }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(KIND, 0);
        this.entityData.define(COUNT, 1);
        this.entityData.define(PLANTED, 0);
    }

    public BannerKind kind() { return BannerKind.byIndex(this.entityData.get(KIND)); }
    public int count() { return this.entityData.get(COUNT); }
    public int planted() { return this.entityData.get(PLANTED); }

    /** 새로 꽂을 때, 월드에 넣기 전에 부릅니다. */
    public void plant(BannerKind kind, int count, float yaw) {
        this.entityData.set(KIND, kind.ordinal());
        this.entityData.set(COUNT, Math.max(1, count));
        this.entityData.set(PLANTED, (int) (this.level().getGameTime() / 20L));
        this.face(yaw);
        this.play(ADD);
    }

    @Override
    public void onAddedToWorld() {
        super.onAddedToWorld();
        Banners.add(this);
    }

    @Override
    public void onRemovedFromWorld() {
        super.onRemovedFromWorld();
        Banners.remove(this);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.clip().equals(ADD) && this.clipTicks() >= ADD_TICKS) this.play(IDLE);
    }

    // ── 합치기와 뽑기 ──

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        boolean same = stack.getItem() instanceof BannerItem item && item.kind() == this.kind();
        if (!same && hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (this.level() instanceof ServerLevel server) {
            if (same) this.merge(server, player, stack);
            this.tell(player);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    /** 하나씩, 웅크리고 있으면 손에 든 것을 모두 합칩니다. */
    private void merge(ServerLevel server, Player player, ItemStack stack) {
        int items = player.isSecondaryUseActive() ? stack.getCount() : 1;
        long total = (long) this.count() + (long) items * BannerItem.bundled(stack);
        this.entityData.set(COUNT, (int) Math.min(Integer.MAX_VALUE, total));
        if (!player.getAbilities().instabuild) stack.shrink(items);
        this.play(ADD);
        this.playSound(SoundEvents.WOOD_PLACE, 1.0F, 1.2F);
        server.sendParticles(ParticleTypes.HAPPY_VILLAGER, this.getX(), this.getY() + 1.6D, this.getZ(), 10, 0.5D, 0.7D, 0.5D, 0.0D);
    }

    private void tell(Player player) {
        player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.banner.status",
                BannersModule.item(this.kind()).getDescription(), this.count(), BannerItem.effect(this.kind(), this.count())).withStyle(ChatFormatting.GOLD), true);
    }

    @Override public boolean isPickable() { return !this.isRemoved(); }
    @Override public ItemStack getPickResult() { return new ItemStack(BannersModule.item(this.kind())); }

    /** 싸우다 잘못 때려 뽑히지 않도록 웅크렸을 때만 뽑힙니다. 몬스터나 화살, 폭발에는 부서지지 않습니다. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.level().isClientSide || this.isRemoved() || !(source.getDirectEntity() instanceof Player player)) return false;
        if (!player.isShiftKeyDown() || !TurretOwnership.canManage(player, this)) {
            String key = player.isShiftKeyDown() ? "not_owner" : "pull_hint";
            player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.banner." + key).withStyle(ChatFormatting.YELLOW), true);
            return false;
        }
        this.playSound(SoundEvents.WOOD_BREAK, 1.0F, 0.9F);
        if (!player.getAbilities().instabuild || this.count() > 1) this.spawnAtLocation(BannerItem.stackOf(this.kind(), this.count()));
        this.discard();
        return true;
    }

    // ── 저장 ──

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Kind", this.kind().id);
        tag.putInt("Count", this.count());
        tag.putInt("Planted", this.planted());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        BannerKind kind = BannerKind.byId(tag.getString("Kind"));
        if (kind != null) this.entityData.set(KIND, kind.ordinal());
        this.entityData.set(COUNT, Math.max(1, tag.getInt("Count")));
        this.entityData.set(PLANTED, tag.getInt("Planted"));
    }

    /** 40개짜리 모델은 높이가 거의 4칸이라 충돌 상자보다 큽니다. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(1.5D);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0D * 128.0D;
    }
}
