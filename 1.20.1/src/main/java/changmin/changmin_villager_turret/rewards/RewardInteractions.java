package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretKillRewards;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import changmin.changmin_villager_turret.rewards.client.RewardScreens;
import net.minecraft.ChatFormatting;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

/** 보상을 손에 들고 터렛이나 상인을 우클릭할 때. 거래 창이 열리기 전에 먼저 처리합니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class RewardInteractions {

    private static final String[] GRADES = {"low", "mid", "high"};

    private RewardInteractions() {}

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        Player player = event.getEntity();
        Entity target = event.getTarget();
        ItemStack held = player.getItemInHand(event.getHand());
        if (target instanceof AbstractTurretEntity turret && held.getItem() instanceof UniversalTokenItem token) {
            finish(event, player);
            if (player instanceof ServerPlayer server) exchange(server, turret, held, token.grade());
        } else if (target instanceof TurretStoreEntity && StatueKind.of(held) != null) {
            finish(event, player);
            if (player.level().isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> RewardScreens.openTrades(target));
        }
    }

    private static void finish(PlayerInteractEvent.EntityInteract event, Player player) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(player.level().isClientSide));
    }

    /** 만능 토큰 → 이 터렛의 토큰. 웅크리면 들고 있는 것을 모두 바꿉니다. */
    private static void exchange(ServerPlayer player, AbstractTurretEntity turret, ItemStack held, int grade) {
        int count = player.isShiftKeyDown() ? held.getCount() : 1;
        ItemStack token = tokenFor(turret, grade);
        if (token.isEmpty()) {
            player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.rewards.token.no_use").withStyle(ChatFormatting.RED), true);
            return;
        }
        token.setCount(count);
        player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.rewards.token.changed", token.getHoverName(), count).withStyle(ChatFormatting.GREEN), true);
        if (!player.getAbilities().instabuild) held.shrink(count);
        RewardLoot.give(player, token);
        turret.level().playSound(null, turret.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
    }

    /** 하급은 터렛이 떨어뜨리는 것과, 중급과 상급은 상점에서 바꾼 것과 똑같은 물건이라 함께 쌓입니다. */
    private static ItemStack tokenFor(AbstractTurretEntity turret, int grade) {
        ItemStack low = TurretKillRewards.lowToken(turret);
        if (low.isEmpty() || grade == 0) return low;
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(low.getItem());
        ResourceLocation better = new ResourceLocation(id.getNamespace(), id.getPath().replaceFirst("low$", GRADES[grade]));
        Item item = ForgeRegistries.ITEMS.containsKey(better) ? ForgeRegistries.ITEMS.getValue(better) : null;
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }
}
