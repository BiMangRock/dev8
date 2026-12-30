package changmin.changmin_villager_turret.rewards;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** 보물 자루. 우클릭하면 에메랄드와 만능 토큰이 나옵니다. */
public class TreasureSackItem extends PropItem {

    public TreasureSackItem(Properties properties) {
        super(properties.stacksTo(16));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            int min = RewardsConfig.SACK_EMERALD_MIN.get();
            int max = Math.max(min, RewardsConfig.SACK_EMERALD_MAX.get());
            if (!player.getAbilities().instabuild) stack.shrink(1);
            RewardLoot.give(server, new ItemStack(Items.EMERALD, min + level.random.nextInt(max - min + 1)));
            RewardLoot.give(server, new ItemStack(RewardsModule.UNIVERSAL_TOKEN_LOW.get(), RewardsConfig.SACK_TOKENS.get()));
            if (level.random.nextDouble() < RewardsConfig.SACK_MID_CHANCE.get()) {
                RewardLoot.give(server, new ItemStack(RewardsModule.UNIVERSAL_TOKEN_MID.get()));
            }
            level.playSound(null, player.blockPosition(), SoundEvents.BUNDLE_DROP_CONTENTS, SoundSource.PLAYERS, 1.0F, 1.0F);
            level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.5F, 1.6F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
