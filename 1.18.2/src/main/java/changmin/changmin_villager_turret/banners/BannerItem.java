package changmin.changmin_villager_turret.banners;

import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import net.minecraft.ChatFormatting;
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
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/** 배너 아이템. 많이 겹친 배너를 뽑으면 개수를 적은 묶음 하나로 돌아옵니다. */
public class BannerItem extends Item {

    private static final String BUNDLE = "BannerCount";

    private final BannerKind kind;

    public BannerItem(BannerKind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public BannerKind kind() {
        return this.kind;
    }

    /** 아이템 하나에 든 배너 수 (보통 1) */
    public static int bundled(ItemStack stack) {
        CompoundTag tag = stack.getTag();
        return tag == null ? 1 : Math.max(1, tag.getInt(BUNDLE));
    }

    /** 배너 count개를 아이템 한 칸에 담습니다. */
    public static ItemStack stackOf(BannerKind kind, int count) {
        Item item = BannersModule.item(kind);
        if (count <= item.getMaxStackSize()) return new ItemStack(item, count);
        ItemStack bundle = new ItemStack(item);
        bundle.getOrCreateTag().putInt(BUNDLE, count);
        return bundle;
    }

    @Override
    public Component getName(ItemStack stack) {
        int count = bundled(stack);
        return count == 1 ? super.getName(stack) : TurretTradeUtil.tr("changmin_villager_turret.banner.bundle", super.getName(stack), count);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos pos = new BlockPlaceContext(context).getClickedPos();
        BlockPos below = pos.below();
        boolean blocked = !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                || !level.getBlockState(below).isFaceSturdy(level, below, Direction.UP)
                || !level.getEntitiesOfClass(BannerEntity.class, new AABB(pos)).isEmpty();
        if (blocked) {
            if (level.isClientSide && player != null) {
                player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.banner.no_room").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide) {
            BannerEntity banner = BannersModule.REWARD_BANNER.get().create(level);
            if (banner == null) return InteractionResult.FAIL;
            banner.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
            banner.plant(this.kind, bundled(context.getItemInHand()), context.getHorizontalDirection().getOpposite().toYRot());
            if (player != null) TurretOwnership.setOwner(banner, player.getUUID(), player.getGameProfile().getName());
            level.addFreshEntity(banner);
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 0.9F);
            if (player == null || !player.getAbilities().instabuild) context.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(TurretTradeUtil.tr(this.getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        long total = (long) bundled(stack) * stack.getCount();
        lines.add(TurretTradeUtil.tr("changmin_villager_turret.banner.together", total, effect(this.kind, (int) Math.min(Integer.MAX_VALUE, total)))
                .withStyle(ChatFormatting.GOLD));
        lines.add(TurretTradeUtil.tr("changmin_villager_turret.banner.stack_hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** "경험치 +23%"처럼 개수에 맞는 효과를 적은 글 */
    public static Component effect(BannerKind kind, int count) {
        String key = "changmin_villager_turret.banner.effect." + kind.id;
        if (kind.isArea()) return TurretTradeUtil.tr(key, String.format(Locale.ROOT, "%.1f", BannersConfig.radius(count)));
        double share = BannersConfig.share(count);
        double reward = BannersConfig.SPEC.isLoaded() ? BannersConfig.DARE_REWARD.get() : 2.0D;
        return TurretTradeUtil.tr(key, percent(share), percent(share * reward));
    }

    private static String percent(double share) {
        double value = Math.floor(share * 1000.0D + 1.0E-6D) / 10.0D;
        return String.format(Locale.ROOT, value == Math.rint(value) ? "%.0f%%" : "%.1f%%", value);
    }
}
