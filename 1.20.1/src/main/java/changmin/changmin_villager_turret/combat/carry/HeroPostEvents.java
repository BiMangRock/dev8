package changmin.changmin_villager_turret.combat.carry;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 경비 임명장으로 영웅이 지킬 자리를 정하거나(우클릭) 풉니다(웅크리고 우클릭). */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class HeroPostEvents {

    private static final String KEY = "changmin_villager_turret.post.";

    private HeroPostEvents() {}

    /** 주인이 아닌 사람을 막는 일이 먼저이므로 늦게 받습니다. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        ItemStack held = player.getItemInHand(event.getHand());
        if (!(event.getTarget() instanceof HeroPost.Holder holder) || !held.is(ModItems.GUARD_LINKER.get())) return;
        LivingEntity hero = (LivingEntity) event.getTarget();
        if (!hero.isAlive()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
        if (hero.level() instanceof ServerLevel level) player.displayClientMessage(use(level, player, held, hero, holder.heroPost()), true);
    }

    private static Component use(ServerLevel level, Player player, ItemStack held, LivingEntity hero, HeroPost post) {
        Component name = hero.getType().getDescription();
        if (player.isShiftKeyDown()) return TurretTradeUtil.tr(KEY + (post.release() ? "freed" : "already_free"), name);
        CompoundTag tag = held.getTag();
        if (tag == null || !tag.getBoolean("HasCoords")) return TurretTradeUtil.tr(KEY + "unset");
        BlockPos pos = new BlockPos(tag.getInt("TargetX"), tag.getInt("TargetY"), tag.getInt("TargetZ"));
        if (hero.position().distanceTo(Vec3.atCenterOf(pos)) > HeroPost.PIN_LIMIT) return TurretTradeUtil.tr(KEY + "far", (int) HeroPost.PIN_LIMIT);
        post.pin(pos);
        hero.playSound(SoundEvents.VILLAGER_YES, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, hero.getX(), hero.getY(1.0D), hero.getZ(), 15, 0.3D, 0.2D, 0.3D, 0.05D);
        if (!player.getAbilities().instabuild) held.shrink(1);
        return TurretTradeUtil.tr(KEY + "pinned", name, pos.getX(), pos.getY(), pos.getZ());
    }
}
