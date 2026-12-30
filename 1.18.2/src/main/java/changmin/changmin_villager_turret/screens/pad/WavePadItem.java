package changmin.changmin_villager_turret.screens.pad;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import changmin.changmin_villager_turret.screens.ScreensModule;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

public class WavePadItem extends Item {

    public WavePadItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (context.getClickedFace() != Direction.UP) return InteractionResult.PASS;
        BlockPos pos = context.getClickedPos().above();
        WavePadEntity pad = ScreensModule.WAVE_PAD.get().create(level);
        if (pad == null) return InteractionResult.FAIL;
        pad.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        if (!level.noCollision(pad, pad.getBoundingBox().deflate(0.01D))
                || !level.getEntitiesOfClass(WavePadEntity.class, pad.getBoundingBox()).isEmpty()) {
            if (level.isClientSide && context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.pad.no_room").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            pad.face(context.getHorizontalDirection().getOpposite().toYRot());
            level.addFreshEntity(pad);
            level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        int seconds = level == null ? 5 : (int) Math.ceil(ScreensConfig.PAD_SECONDS.get());
        lines.add(TurretTradeUtil.tr(this.getDescriptionId() + ".desc", seconds).withStyle(ChatFormatting.GRAY));
    }
}
