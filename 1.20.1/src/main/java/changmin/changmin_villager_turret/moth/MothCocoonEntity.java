package changmin.changmin_villager_turret.moth;

import net.minecraft.tags.DamageTypeTags;
import changmin.changmin_villager_turret.api.HeroSounds;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/** 아군을 감싼 고치. 안에 있는 아군 대신 피해를 받다가, 다 닳거나 시간이 지나면 터지며 둘레의 적을 밀어냅니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public class MothCocoonEntity extends Entity {

    public static final int RISE_TICKS = 14;
    public static final int BURST_TICKS = 14;
    private static final byte EVENT_KNOCK = 71;
    private static final double BURST_RADIUS = 3.2D;

    private static final EntityDataAccessor<Integer> HOST = SynchedEntityData.defineId(MothCocoonEntity.class, EntityDataSerializers.INT);
    /** 터지기 시작하는 틱 */
    private static final EntityDataAccessor<Integer> END_AT = SynchedEntityData.defineId(MothCocoonEntity.class, EntityDataSerializers.INT);
    private static final Map<LivingEntity, MothCocoonEntity> WRAPPED = new WeakHashMap<>();

    @Nullable
    private MothWitchEntity witch;
    @Nullable
    private LivingEntity inside;
    private double left;
    private boolean open;
    /** 화면 쪽: 마지막으로 맞은 틱 */
    private int knockedAt = -100;

    public MothCocoonEntity(EntityType<? extends MothCocoonEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    static void wrap(MothWitchEntity witch, LivingEntity ally) {
        MothCocoonEntity cocoon = new MothCocoonEntity(MothEntities.COCOON.get(), witch.level());
        cocoon.witch = witch;
        cocoon.inside = ally;
        cocoon.left = witch.cocoonHealth();
        cocoon.entityData.set(HOST, ally.getId());
        cocoon.entityData.set(END_AT, RISE_TICKS + MothConfig.COCOON_SECONDS.get() * 20);
        cocoon.moveTo(ally.getX(), ally.getY(), ally.getZ(), ally.getYRot(), 0.0F);
        witch.level().addFreshEntity(cocoon);
        WRAPPED.put(ally, cocoon);
        cocoon.playSound(HeroSounds.MOTH_COCOON.get(), 1.3F, 1.0F);
    }

    static boolean isWrapped(LivingEntity ally) {
        MothCocoonEntity cocoon = WRAPPED.get(ally);
        return cocoon != null && cocoon.isAlive() && !cocoon.open;
    }

    /** 감싼 몸. 화면 쪽에서도 씁니다. */
    @Nullable
    public Entity host() { return this.level().getEntity(this.entityData.get(HOST)); }
    public int endAt() { return this.entityData.get(END_AT); }
    public int knockedAt() { return this.knockedAt; }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !isWrapped(victim)) return;
        event.setCanceled(true);
        WRAPPED.get(victim).absorb(event.getAmount());
    }

    private void absorb(float amount) {
        this.left -= amount;
        this.level().broadcastEntityEvent(this, EVENT_KNOCK);
        this.playSound(SoundEvents.WOOL_HIT, 1.2F, 1.2F);
        if (this.left <= 0.0D) open();
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == EVENT_KNOCK) this.knockedAt = this.tickCount;
        else super.handleEntityEvent(id);
    }

    @Override
    public void tick() {
        super.tick();
        Entity host = host();
        if (host != null) this.setPos(host.position());
        if (!(this.level() instanceof ServerLevel server)) return;
        if (this.inside == null || !this.inside.isAlive()) {
            this.discard();
            return;
        }
        if (!this.open && this.tickCount >= endAt()) open();
        if (this.open && this.tickCount >= endAt() + BURST_TICKS) this.discard();
    }

    private void open() {
        if (this.open || !(this.level() instanceof ServerLevel server)) return;
        this.open = true;
        this.entityData.set(END_AT, this.tickCount);
        this.playSound(SoundEvents.WOOL_BREAK, 1.6F, 0.7F);
        this.playSound(SoundEvents.PHANTOM_FLAP, 1.0F, 1.5F);
        MothDust.burst(server, this.position().add(0.0D, 1.0D, 0.0D), 60, 0.8D);
        for (LivingEntity foe : Foes.around(server, this.position(), BURST_RADIUS, 3.5D, true)) {
            Foes.hurt(foe, this, this.witch, MothConfig.COCOON_DAMAGE.get());
            if (foe.isAlive() && !Foes.isBoss(foe)) Foes.fling(foe, this.position(), 0.6D, 0.3D);
        }
        if (this.inside != null) this.inside.heal(this.inside.getMaxHealth() * 0.15F);
    }

    @Override public AABB getBoundingBoxForCulling() { return this.getBoundingBox().inflate(3.0D); }
    @Override protected void defineSynchedData() { this.entityData.define(HOST, -1); this.entityData.define(END_AT, 100000); }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }
    @Override public boolean isAttackable() { return false; }
}
