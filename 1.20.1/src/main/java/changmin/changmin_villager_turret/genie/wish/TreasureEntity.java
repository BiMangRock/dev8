package changmin.changmin_villager_turret.genie.wish;

import changmin.changmin_villager_turret.genie.GenieModule;
import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Set;
import java.util.UUID;

/**
 * 지니가 준 보물. 데구루루 떨어져 있다가 닿으면 주워집니다.
 * 10초 동안은 소원을 빈 사람만 주울 수 있고, 그 뒤에는 보통 아이템으로 바뀝니다.
 */
public class TreasureEntity extends ClipEntity {

    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(TreasureEntity.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Boolean> FLOATING = SynchedEntityData.defineId(TreasureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int PICKUP_DELAY = 15;
    private static final int LIFE = 200;
    private static final double REACH = 0.8D;

    @Nullable
    private UUID owner;
    private int age;

    public TreasureEntity(EntityType<? extends TreasureEntity> type, Level level) {
        super(type, level);
    }

    /** 위로 튀어 올랐다가 떨어집니다. */
    static void toss(ServerLevel level, Vec3 pos, ItemStack stack, @Nullable Player owner) {
        double angle = level.random.nextDouble() * Math.PI * 2.0D;
        double out = 0.04D + level.random.nextDouble() * 0.07D;
        create(level, pos, stack, owner, new Vec3(Math.cos(angle) * out, 0.15D + level.random.nextDouble() * 0.15D, Math.sin(angle) * out), false);
    }

    /** 하늘에서 떨어집니다. */
    static void drop(ServerLevel level, Vec3 pos, ItemStack stack, @Nullable UUID owner) {
        TreasureEntity treasure = create(level, pos, stack, null, new Vec3(0.0D, -0.1D, 0.0D), false);
        treasure.owner = owner;
    }

    /** 천천히 내려옵니다. */
    static void floatDown(ServerLevel level, Vec3 pos, ItemStack stack, @Nullable Player owner) {
        create(level, pos, stack, owner, new Vec3(0.0D, -0.04D, 0.0D), true);
    }

    private static TreasureEntity create(ServerLevel level, Vec3 pos, ItemStack stack, @Nullable Player owner, Vec3 speed, boolean floating) {
        TreasureEntity treasure = new TreasureEntity(GenieModule.TREASURE.get(), level);
        treasure.entityData.set(ITEM, stack);
        treasure.entityData.set(FLOATING, floating);
        treasure.owner = owner == null ? null : owner.getUUID();
        treasure.setPos(pos);
        treasure.face(level.random.nextFloat() * 360.0F);
        treasure.setDeltaMovement(speed);
        treasure.play(floating ? "idle" : "roll");
        level.addFreshEntity(treasure);
        return treasure;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ITEM, ItemStack.EMPTY);
        this.entityData.define(FLOATING, false);
    }

    @Override protected String firstClip() { return "idle"; }
    @Override protected Set<String> loops() { return Set.of("idle", "roll"); }

    public String model() {
        ItemStack stack = this.entityData.get(ITEM);
        if (stack.is(Items.EMERALD)) return "emerald_drop";
        if (stack.is(Items.GOLD_NUGGET)) return "gold_coin";
        return stack.is(Items.GOLD_INGOT) ? "gold_bar" : "token_drop";
    }

    public boolean isFloating() {
        return this.entityData.get(FLOATING);
    }

    /** 떨어지는 길은 서버와 화면이 같은 셈으로 따로 계산합니다. */
    @Override
    public void tick() {
        super.tick();
        Vec3 speed = this.getDeltaMovement();
        if (!this.isFloating()) speed = speed.add(0.0D, -0.035D, 0.0D);
        this.setDeltaMovement(speed);
        this.move(MoverType.SELF, speed);
        if (this.onGround()) {
            boolean bounce = speed.y < -0.16D;
            this.setDeltaMovement(speed.x * 0.5D, bounce ? -speed.y * 0.34D : 0.0D, speed.z * 0.5D);
            if (!this.level().isClientSide && !bounce && this.clip().equals("roll")) this.play("idle");
        }
        if (!this.level().isClientSide) this.waitForPickup();
    }

    private void waitForPickup() {
        this.age++;
        if (this.getY() < this.level().getMinBuildHeight() - 16 || this.age >= LIFE) {
            this.becomeItem();
            return;
        }
        if (this.age < PICKUP_DELAY) return;
        AABB reach = this.getBoundingBox().inflate(REACH, 0.5D, REACH);
        for (Player player : this.level().getEntitiesOfClass(Player.class, reach, p -> p.isAlive() && !p.isSpectator())) {
            if (this.owner != null && !this.owner.equals(player.getUUID())) continue;
            ItemStack stack = this.entityData.get(ITEM).copy();
            boolean all = player.getInventory().add(stack);
            if (all || stack.isEmpty()) {
                this.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP, this.getSoundSource(),
                        0.2F, 1.6F + this.random.nextFloat() * 0.8F);
                this.discard();
                return;
            }
        }
    }

    private void becomeItem() {
        ItemEntity item = new ItemEntity(this.level(), this.getX(), this.getY(), this.getZ(), this.entityData.get(ITEM).copy());
        this.level().addFreshEntity(item);
        this.discard();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("Item", this.entityData.get(ITEM).save(new CompoundTag()));
        tag.putInt("Age", this.age);
        if (this.owner != null) tag.putUUID("Owner", this.owner);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.entityData.set(ITEM, ItemStack.of(tag.getCompound("Item")));
        this.age = tag.getInt("Age");
        if (tag.hasUUID("Owner")) this.owner = tag.getUUID("Owner");
        if (this.entityData.get(ITEM).isEmpty()) this.discard();
    }
}
