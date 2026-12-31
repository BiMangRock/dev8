package changmin.changmin_villager_turret.dare.devil;

import net.minecraft.network.chat.TranslatableComponent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.dare.DareModule;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;

/** 꼬마 악마의 방울. 우클릭하면 꼬마 악마를 부르고, 다시 쓰면 돌려보냅니다. */
public class ImpBellItem extends Item {

    private static final String CALLED = "cvt_dare_imp";

    public ImpBellItem(Properties properties) {
        super(properties);
    }

    private static CompoundTag kept(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) {
            CompoundTag kept = kept(player);
            boolean on = !kept.getBoolean(CALLED);
            kept.putBoolean(CALLED, on);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
            level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.6F, on ? 1.8F : 1.2F);
            player.displayClientMessage(new TranslatableComponent("changmin_villager_turret.dare.imp." + (on ? "come" : "go")).withStyle(ChatFormatting.LIGHT_PURPLE), true);
        }
        player.getCooldowns().addCooldown(this, 20);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(new TranslatableComponent(this.getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }

    @Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
    public static final class Events {

        private Events() {}

        /** 방울을 지니고 있는 동안만 곁에 있습니다. */
        @SubscribeEvent
        public static void onTick(TickEvent.PlayerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER || event.player.tickCount % 20 != 0 || !(event.player instanceof ServerPlayer player)) return;
            boolean called = kept(player).getBoolean(CALLED);
            boolean wanted = called && player.isAlive() && !player.isSpectator() && player.getInventory().contains(new ItemStack(DareModule.IMP_BELL.get()));
            List<ImpEntity> imps = player.level.getEntitiesOfClass(ImpEntity.class, player.getBoundingBox().inflate(48.0D), imp -> imp.isOf(player));
            if (wanted && imps.isEmpty()) ImpEntity.call(player);
            if (!wanted) for (ImpEntity imp : imps) {
                imp.smoke();
                imp.discard();
            }
        }
    }
}
