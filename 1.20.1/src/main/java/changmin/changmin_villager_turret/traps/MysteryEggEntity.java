package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.api.ModSounds;
import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.screens.shop.ShopCatalog;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** 수수께끼 알. 흔들리다가 깨지고 상점에서 파는 터렛 가운데 하나가 나옵니다. 아주 드물게 영웅이 나옵니다. */
public class MysteryEggEntity extends ToolProp {

    private static final int[] SHAKES = {12, 23, 34};
    private static final int HATCH = 38;
    public static final int LIFE = 56;

    public MysteryEggEntity(EntityType<? extends MysteryEggEntity> type, Level level) {
        super(type, level);
    }

    static void place(ServerLevel level, Vec3 at, Player player) {
        MysteryEggEntity egg = new MysteryEggEntity(TrapsEntities.MYSTERY_EGG.get(), level);
        egg.ownedBy(player.getUUID(), player.getGameProfile().getName());
        egg.moveTo(at.x, at.y, at.z, player.getYRot() + 180.0F, 0.0F);
        level.addFreshEntity(egg);
        egg.sound(SoundEvents.TURTLE_LAY_EGG, 1.0F, 0.8F);
    }

    @Override
    protected void work(ServerLevel level) {
        for (int shake : SHAKES) if (this.age() == shake) sound(SoundEvents.TURTLE_EGG_CRACK, 1.0F, 0.8F);
        if (this.age() == HATCH) hatch(level);
        if (this.age() >= LIFE) this.discard();
    }

    private void hatch(ServerLevel level) {
        boolean hero = this.random.nextDouble() < TrapsConfig.HERO_CHANCE.get();
        EntityType<? extends LivingEntity> type = !hero ? ShopCatalog.EGGS.get(this.random.nextInt(ShopCatalog.EGGS.size())).entity().get()
                : this.random.nextBoolean() ? ModEntityTypes.HEALER_HERO.get() : ModEntityTypes.GODDESS_OF_FLAME.get();
        Entity born = type.create(level, null, null, BlockPos.containing(this.getX(), this.getY() + 0.1D, this.getZ()), MobSpawnType.SPAWN_EGG, false, false);
        if (born == null) return;
        born.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
        if (born instanceof LivingEntity living) {
            living.setYBodyRot(this.getYRot());
            living.setYHeadRot(this.getYRot());
        }
        if (TurretOwnership.isOwnable(born)) TurretOwnership.setOwner(born, this.owner, this.ownerName);
        level.addFreshEntityWithPassengers(born);
        sound(SoundEvents.TURTLE_EGG_HATCH, 1.2F, 0.8F);
        sound(hero ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : ModSounds.TURRET_COMMON_PLACE.get(), 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 0.6D, this.getZ(), 12, 0.3D, 0.4D, 0.3D, 0.04D);
        if (born instanceof LivingEntity) ModParticles.fountain(level, born, ModParticles.LEVELUP_STAR.get(), hero ? 30 : 12, hero ? 0.3D : 0.2D);
        Player player = level.getPlayerByUUID(this.owner);
        if (player != null) player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.mystery_egg." + (hero ? "hero" : "turret"), type.getDescription()).withStyle(hero ? ChatFormatting.GOLD : ChatFormatting.GREEN), true);
    }
}
