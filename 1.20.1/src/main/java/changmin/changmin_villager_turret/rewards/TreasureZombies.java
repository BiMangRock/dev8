package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.api.ModSounds;
import net.minecraft.sounds.SoundSource;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 가끔 나와서 도망 다니는 보물 좀비. 사라지기 전에 잡으면 보물 자루를 떨어뜨립니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class TreasureZombies {

    /** 보물 좀비에 남은 시간(틱) */
    private static final String TICKS_LEFT = "cvt_rewards_treasure";
    /** 자원 수확 주민에 적어 두는, 보물 좀비가 나올 때까지 남은 시간(틱) */
    private static final String COMES_IN = "cvt_rewards_treasure_in";
    private static final int STEP = 10;

    private TreasureZombies() {}

    static boolean isTreasure(Entity entity) {
        return entity.getPersistentData().contains(TICKS_LEFT);
    }

    @SubscribeEvent
    public static void onWaveStarted(WaveEvent.Started event) {
        AbstractResourceVillagerEntity villager = event.villager();
        if (villager.getRandom().nextDouble() < RewardsConfig.TREASURE_CHANCE.get()) {
            villager.getPersistentData().putInt(COMES_IN, 400 + villager.getRandom().nextInt(800)); // 20~60초 뒤
        }
    }

    @SubscribeEvent
    public static void onWaveEnded(WaveEvent.Ended event) {
        event.villager().getPersistentData().remove(COMES_IN);
    }

    @SubscribeEvent
    public static void onLivingUpdate(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.tickCount % STEP != 0 || !(entity.level() instanceof ServerLevel level)) return;
        CompoundTag data = entity.getPersistentData();
        if (data.contains(COMES_IN) && entity instanceof AbstractResourceVillagerEntity) {
            int left = data.getInt(COMES_IN) - STEP;
            data.putInt(COMES_IN, left);
            if (left <= 0) {
                data.remove(COMES_IN);
                spawn(level, entity, RewardsConfig.TREASURE_COUNT.get());
            }
        } else if (data.contains(TICKS_LEFT) && entity.isAlive()) {
            int left = data.getInt(TICKS_LEFT) - STEP;
            data.putInt(TICKS_LEFT, left);
            level.sendParticles(ParticleTypes.WAX_ON, entity.getX(), entity.getY() + 1.0D, entity.getZ(), 4, 0.3D, 0.5D, 0.3D, 0.0D);
            if (left <= 0) {
                level.sendParticles(ParticleTypes.POOF, entity.getX(), entity.getY() + 0.8D, entity.getZ(), 16, 0.3D, 0.5D, 0.3D, 0.02D);
                entity.discard();
            }
        }
    }

    public static void spawn(ServerLevel level, LivingEntity villager, int count) {
        for (int i = 0; i < count; i++) {
            Zombie zombie = EntityType.ZOMBIE.create(level);
            if (zombie == null) return;
            double angle = villager.getRandom().nextDouble() * Math.PI * 2.0D;
            double x = villager.getX() + Math.cos(angle) * 9.0D;
            double z = villager.getZ() + Math.sin(angle) * 9.0D;
            zombie.moveTo(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z)), z, 0.0F, 0.0F);
            zombie.setCustomName(TurretTradeUtil.tr("changmin_villager_turret.rewards.treasure_zombie").withStyle(ChatFormatting.GOLD));
            zombie.setCustomNameVisible(true);
            zombie.setGlowingTag(true);
            zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.3D);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(30.0D);
            zombie.setHealth(30.0F);
            wear(zombie, EquipmentSlot.HEAD, Items.GOLDEN_HELMET);
            wear(zombie, EquipmentSlot.CHEST, Items.GOLDEN_CHESTPLATE);
            wear(zombie, EquipmentSlot.OFFHAND, RewardsModule.TREASURE_SACK.get());
            zombie.getPersistentData().putInt(TICKS_LEFT, RewardsConfig.TREASURE_SECONDS.get() * 20);
            level.addFreshEntity(zombie);
        }
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(villager) <= 64.0D * 64.0D) {
                player.playNotifySound(ModSounds.WAVE_TREASURE.get(), SoundSource.NEUTRAL, 1.0F, 1.0F);
                player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.rewards.treasure_zombie.appeared").withStyle(ChatFormatting.GOLD), true);
            }
        }
    }

    private static void wear(Zombie zombie, EquipmentSlot slot, net.minecraft.world.item.Item item) {
        zombie.setItemSlot(slot, new ItemStack(item));
        zombie.setDropChance(slot, 0.0F);
    }

    /** 싸우지 않고 도망만 다니게 합니다. 월드를 다시 열어도 똑같이 붙습니다. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Zombie zombie) || !isTreasure(zombie)) return;
        zombie.goalSelector.removeAllGoals(goal -> true);
        zombie.targetSelector.removeAllGoals(goal -> true);
        zombie.goalSelector.addGoal(0, new FloatGoal(zombie));
        zombie.goalSelector.addGoal(1, new AvoidEntityGoal<>(zombie, LivingEntity.class, 12.0F, 1.0D, 1.3D, IAlly::isAllyEntity));
        zombie.goalSelector.addGoal(2, new RandomStrollGoal(zombie, 1.0D, 10));
    }
}
