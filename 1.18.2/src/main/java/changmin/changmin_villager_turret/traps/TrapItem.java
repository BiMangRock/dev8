package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.UUID;

/** 바닥에 대고 쓰면 보는 쪽을 앞으로 해서 함정을 놓습니다. */
public class TrapItem extends Item {

    /** 쓰던 함정에 남은 횟수나 시간 */
    static final String LEFT = "TrapLeft";

    private final TrapKind kind;

    public TrapItem(TrapKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPos clicked = context.getClickedPos();
        boolean open = context.getLevel().getBlockState(clicked).getCollisionShape(context.getLevel(), clicked).isEmpty();
        BlockPos pos = open ? clicked : clicked.relative(context.getClickedFace());
        Vec3 tile = TrapKind.floor(context.getLevel(), pos);
        Player player = context.getPlayer();
        if (tile == null) return InteractionResult.FAIL;
        if (!(context.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        if (TrapKind.at(level, tile) != null) {
            if (player != null) player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.trap.taken").withStyle(ChatFormatting.RED), true);
            return InteractionResult.FAIL;
        }
        Entity trap = set(level, this.kind, tile, Direction.fromYRot(context.getRotation()).toYRot(), 1.0D, null);
        if (trap == null) return InteractionResult.FAIL;
        CompoundTag tag = context.getItemInHand().getTag();
        if (tag != null && tag.contains(LEFT)) {
            if (trap instanceof Trap placed) placed.left = tag.getInt(LEFT);
            else if (trap instanceof DecoyDummyEntity dummy) dummy.setHealth(tag.getInt(LEFT));
        }
        if (player != null) {
            TurretOwnership.setOwner(trap, player.getUUID(), player.getGameProfile().getName());
            if (!player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    /** @param maker 던져 놓은 함정 터렛. 플레이어가 놓았으면 null */
    @Nullable
    static Entity set(ServerLevel level, TrapKind kind, Vec3 tile, float yaw, double power, @Nullable UUID maker) {
        Entity entity = kind.type().create(level);
        if (entity instanceof Trap trap) {
            trap.place(tile, yaw);
            if (maker != null) trap.madeBy(maker, power);
        } else if (entity instanceof DecoyDummyEntity dummy) {
            dummy.moveTo(tile.x, tile.y, tile.z, yaw, 0.0F);
            dummy.setYBodyRot(yaw);
            dummy.setYHeadRot(yaw);
            dummy.stuff(power);
            if (maker != null) dummy.madeBy(maker);
        } else return null;
        level.addFreshEntity(entity);
        level.playSound(null, tile.x, tile.y, tile.z, kind == TrapKind.STICKY ? SoundEvents.HONEY_BLOCK_PLACE : SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.9F, 0.9F);
        return entity;
    }
}
