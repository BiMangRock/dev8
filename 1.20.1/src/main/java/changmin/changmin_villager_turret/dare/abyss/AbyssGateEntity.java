package changmin.changmin_villager_turret.dare.abyss;

import changmin.changmin_villager_turret.dare.DareConfig;
import changmin.changmin_villager_turret.dare.DareModule;
import changmin.changmin_villager_turret.dare.DareRecords;
import changmin.changmin_villager_turret.dare.net.DareNetwork;
import changmin.changmin_villager_turret.dare.net.DareNews;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.screens.wave.WaveDirector;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;

/** 심연의 문. 5단계를 깬 자원 수확 주민 옆에 서고, 저장하지 않는 대신 주민이 있으면 다시 섭니다. */
public class AbyssGateEntity extends Entity {

    static final String BEST = "cvt_abyss_best";
    static final String BEST_NAME = "cvt_abyss_best_name";
    private static final String OPEN = "cvt_abyss_open";
    private static final String SPOT = "cvt_abyss_spot";

    private static final int LAST_STAGE = 5;
    private static final int KEEP_INTERVAL = 40;
    private static final double REACH = 8.0D;
    /** 주민을 이만큼 옮겨 놓으면 문도 자리를 새로 잡습니다. */
    private static final double FAR = 16.0D;

    private static final EntityDataAccessor<Integer> DEPTH = SynchedEntityData.defineId(AbyssGateEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> NAME = SynchedEntityData.defineId(AbyssGateEntity.class, EntityDataSerializers.STRING);
    /** 0 닫힘(싸우는 중), 1 열림, 2 누가 내려가 있음 */
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(AbyssGateEntity.class, EntityDataSerializers.INT);

    @Nullable
    private AbstractResourceVillagerEntity villager;

    public AbyssGateEntity(EntityType<? extends AbyssGateEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(DEPTH, 0);
        this.entityData.define(NAME, "");
        this.entityData.define(STATE, 1);
    }

    public int depth() { return this.entityData.get(DEPTH); }
    public String holder() { return this.entityData.get(NAME); }
    public int state() { return this.entityData.get(STATE); }

    // ── 세우기 ──

    /** 5단계 웨이브를 막아 냈습니다. */
    public static void open(AbstractResourceVillagerEntity villager) {
        CompoundTag data = villager.getPersistentData();
        if (!DareConfig.ABYSS.get() || data.getBoolean(OPEN)) return;
        data.putBoolean(OPEN, true);
        for (ServerPlayer player : WaveDirector.playersNear(villager)) {
            player.displayClientMessage(Component.translatable("changmin_villager_turret.dare.abyss.opened").withStyle(ChatFormatting.LIGHT_PURPLE), false);
        }
        keep(villager);
    }

    /** 자원 수확 주민이 매 틱 부릅니다. 문이 없으면 다시 세웁니다. */
    public static void keep(AbstractResourceVillagerEntity villager) {
        CompoundTag data = villager.getPersistentData();
        if (villager.tickCount % KEEP_INTERVAL != 0 || !villager.isAlive() || !DareConfig.ABYSS.get()) return;
        // 이 문이 생기기 전부터 5단계를 되풀이하던 주민
        if (!data.getBoolean(OPEN) && villager.getTurretLevel() >= LAST_STAGE && WaveDirector.repeat(villager) > 1) data.putBoolean(OPEN, true);
        if (!data.getBoolean(OPEN)) return;
        ServerLevel level = (ServerLevel) villager.level();
        if (!level.getEntitiesOfClass(AbyssGateEntity.class, villager.getBoundingBox().inflate(FAR + 4.0D), gate -> gate.villager == villager).isEmpty()) return;
        AbyssGateEntity gate = new AbyssGateEntity(DareModule.ABYSS_GATE.get(), level);
        gate.villager = villager;
        Vec3 spot = spot(villager, gate, data);
        Vec3 way = villager.position().subtract(spot);
        gate.moveTo(spot.x, spot.y, spot.z, (float) Math.toDegrees(Math.atan2(-way.x, way.z)), 0.0F);
        gate.read();
        level.addFreshEntity(gate);
        level.playSound(null, gate.blockPosition(), SoundEvents.PORTAL_TRIGGER, SoundSource.BLOCKS, 0.4F, 0.7F);
    }

    private static Vec3 spot(AbstractResourceVillagerEntity villager, AbyssGateEntity gate, CompoundTag data) {
        if (data.contains(SPOT)) {
            Vec3 old = Vec3.atBottomCenterOf(BlockPos.of(data.getLong(SPOT)));
            if (old.distanceToSqr(villager.position()) < FAR * FAR) return old;
        }
        BlockPos base = villager.blockPosition();
        Vec3 best = Vec3.atBottomCenterOf(base.offset(6, 0, 6));
        search:
        for (int radius = 6; radius <= 11; radius++) {
            for (int turn = 0; turn < 16; turn++) {
                double angle = Math.toRadians(villager.getYRot() + 180.0D + (turn % 2 == 0 ? turn : -turn - 1) * 11.25D);
                for (int up : new int[]{0, 1, -1, 2, -2, 3, -3}) {
                    BlockPos at = base.offset((int) Math.round(-Math.sin(angle) * radius), up, (int) Math.round(Math.cos(angle) * radius));
                    Vec3 stand = Vec3.atBottomCenterOf(at);
                    if (!villager.level().getBlockState(at.below()).isFaceSturdy(villager.level(), at.below(), net.minecraft.core.Direction.UP)) continue;
                    if (!villager.level().noCollision(gate.getType().getDimensions().makeBoundingBox(stand).move(0.0D, 0.05D, 0.0D))) continue;
                    best = stand;
                    break search;
                }
            }
        }
        data.putLong(SPOT, BlockPos.containing(best).asLong());
        return best;
    }

    // ── 매 틱 ──

    private void read() {
        CompoundTag data = this.villager.getPersistentData();
        this.entityData.set(DEPTH, data.getInt(BEST));
        this.entityData.set(NAME, data.getString(BEST_NAME));
        this.entityData.set(STATE, AbyssRun.isOn(this.villager) ? 2 : AbyssRun.canEnter(this.villager) ? 1 : 0);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            if (this.state() == 0) return;
            for (int i = 0; i < 2; i++) {
                double side = (this.random.nextDouble() - 0.5D) * 2.0D;
                double angle = Math.toRadians(this.getYRot());
                this.level().addParticle(ParticleTypes.PORTAL, this.getX() + Math.cos(angle) * side, this.getY() + 0.6D + this.random.nextDouble() * 2.6D, this.getZ() + Math.sin(angle) * side,
                        (this.random.nextDouble() - 0.5D) * 1.5D, this.random.nextDouble() - 0.5D, (this.random.nextDouble() - 0.5D) * 1.5D);
            }
            return;
        }
        if (this.villager == null || this.villager.isRemoved() || !this.villager.isAlive() || this.villager.distanceToSqr(this) > (FAR + 2.0D) * (FAR + 2.0D)) {
            this.discard();
            return;
        }
        if (this.tickCount % 10 == 0) this.read();
        if (this.tickCount % 160 == 0) this.level().playSound(null, this.blockPosition(), SoundEvents.PORTAL_AMBIENT, SoundSource.BLOCKS, 0.25F, 0.7F);
    }

    // ── 누르기 ──

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server && this.villager != null) {
            if (AbyssRun.isOn(this.villager)) AbyssRun.sync(this.villager);
            this.read();
            CompoundTag news = new CompoundTag();
            news.putInt("Gate", this.getId());
            news.putInt("State", this.state());
            news.putInt("Best", this.depth());
            news.putString("Name", this.holder());
            news.putInt("Mine", DareRecords.get(server.serverLevel()).depth(server.getUUID()));
            DareNetwork.tell(server, DareNews.Topic.GATE, news);
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    public static void enter(ServerPlayer player, int id) {
        if (player.level().getEntity(id) instanceof AbyssGateEntity gate && gate.villager != null && gate.distanceToSqr(player) < REACH * REACH) AbyssRun.enter(gate.villager, player);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(1.5D);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
