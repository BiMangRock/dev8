package changmin.changmin_villager_turret.rewards;

import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;

/** 영웅 소환권. 땅에 쓰면 영웅이 와서 웨이브 하나를 함께 싸우고 돌아갑니다. */
public class HeroTicketItem extends PropItem {

    @FunctionalInterface
    public interface Summoner {
        /** 자리가 없으면 null */
        @Nullable
        Mob summon(ServerLevel level, Vec3 pos, float yaw);
    }

    private final Summoner summoner;

    public HeroTicketItem(Properties properties, Summoner summoner) {
        super(properties.stacksTo(16));
        this.summoner = summoner;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        ServerLevel level = player.serverLevel();
        BlockPos clicked = context.getClickedPos();
        BlockPos pos = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty() ? clicked : clicked.relative(context.getClickedFace());
        Mob hero = this.summoner.summon(level, Vec3.atBottomCenterOf(pos), player.getYRot() + 180.0F);
        if (hero == null) {
            player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.rewards.ticket.no_room").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        TurretOwnership.setOwner(hero, player.getUUID(), player.getGameProfile().getName());
        if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS;
    }
}
