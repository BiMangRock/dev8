package changmin.changmin_villager_turret.genie;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.genie.client.HeldLampRenderer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** 땅에 놓고 문지르는 램프. 이미 정해진 소원과 빈 횟수는 아이템에도 남아서, 다시 놓아도 소원이 바뀌지 않습니다. */
public class GenieLampItem extends Item {

    private static final String LAMP = "Lamp";

    public GenieLampItem(Properties properties) {
        super(properties);
    }

    static ItemStack of(GenieLampEntity lamp) {
        ItemStack stack = new ItemStack(GenieModule.LAMP_ITEM.get());
        CompoundTag memory = lamp.memory();
        if (!memory.isEmpty()) stack.addTagElement(LAMP, memory);
        return stack;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (context.getClickedFace() != Direction.UP || player == null) return InteractionResult.PASS;
        BlockPos pos = context.getClickedPos().above();
        GenieLampEntity lamp = GenieModule.LAMP.get().create(level);
        if (lamp == null) return InteractionResult.FAIL;
        lamp.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        if (!level.noCollision(lamp, lamp.getBoundingBox().deflate(0.01D))
                || !level.getEntitiesOfClass(GenieLampEntity.class, lamp.getBoundingBox()).isEmpty()) return InteractionResult.FAIL;
        if (!level.isClientSide) {
            lamp.place(player, context.getHorizontalDirection().getOpposite().toYRot(), context.getItemInHand().getTagElement(LAMP));
            level.addFreshEntity(lamp);
            level.playSound(null, pos, SoundEvents.ARMOR_EQUIP_GOLD, SoundSource.PLAYERS, 1.0F, 1.2F);
            lamp.hint(player);
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(TurretTradeUtil.tr(this.getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        if (level == null) return;
        CompoundTag memory = stack.getTagElement(LAMP);
        int left = GenieConfig.WISHES_PER_LAMP.get() - (memory == null ? 0 : memory.getInt(GenieLampEntity.USED));
        lines.add(TurretTradeUtil.tr(this.getDescriptionId() + ".left", Math.max(1, left)).withStyle(ChatFormatting.GOLD));
    }

    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return HeldLampRenderer.get();
            }
        });
    }
}
