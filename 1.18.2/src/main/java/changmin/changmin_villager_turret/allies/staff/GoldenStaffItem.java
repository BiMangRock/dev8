package changmin.changmin_villager_turret.allies.staff;

import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.allies.client.GoldenStaffRenderer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.ChatFormatting;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.IItemRenderProperties;
import net.minecraftforge.common.Tags;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/** 황금 지팡이. 오른쪽 클릭으로 원하는 곳에 쏘아 땅이나 적을 황금으로 바꿉니다. */
public class GoldenStaffItem extends Item {

    private static final float BOLT_SPEED = 1.4F;

    public GoldenStaffItem(Properties properties) {
        super(properties);
    }

    /** 상자처럼 눌러서 열리는 블록을 겨눠도 지팡이가 먼저 나갑니다. 웅크리면 평소처럼 블록을 씁니다. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Player player = context.getPlayer();
        if (player == null || player.isSecondaryUseActive()) return InteractionResult.PASS;
        return cast(player, context.getHand(), stack) ? InteractionResult.sidedSuccess(context.getLevel().isClientSide) : InteractionResult.PASS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return cast(player, hand, stack) ? InteractionResultHolder.sidedSuccess(stack, level.isClientSide) : InteractionResultHolder.pass(stack);
    }

    private boolean cast(Player player, InteractionHand hand, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(this)) return false;
        Level level = player.level;
        if (!level.isClientSide) {
            GildBoltEntity bolt = new GildBoltEntity(level, player);
            Vec3 eye = player.getEyePosition();
            Vec3 look = player.getLookAngle();
            Vec3 start = eye.add(look.scale(0.4D)).add(0.0D, -0.1D, 0.0D);
            bolt.setPos(start.x, start.y, start.z);
            // 지팡이 끝에서 나가도 조준점에 맞도록 멀리 있는 점을 향해 쏩니다.
            Vec3 aim = eye.add(look.scale(24.0D)).subtract(start);
            bolt.shoot(aim.x, aim.y, aim.z, BOLT_SPEED, 0.0F);
            level.addFreshEntity(bolt);
            level.playSound(null, player.blockPosition(), SoundEvents.ILLUSIONER_CAST_SPELL, SoundSource.PLAYERS, 0.8F, 1.5F);
            stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        player.getCooldowns().addCooldown(this, AlliesConfig.STAFF_COOLDOWN_TICKS.get());
        return true;
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return AlliesConfig.SPEC.isLoaded() ? AlliesConfig.STAFF_USES.get() : super.getMaxDamage(stack);
    }

    @Override
    public boolean isValidRepairItem(ItemStack stack, ItemStack repair) {
        return repair.is(Tags.Items.INGOTS_GOLD);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(new TranslatableComponent(this.getDescriptionId() + ".tip").withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void initializeClient(Consumer<IItemRenderProperties> consumer) {
        consumer.accept(new IItemRenderProperties() {
            private GoldenStaffRenderer renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getItemStackRenderer() {
                if (this.renderer == null) this.renderer = new GoldenStaffRenderer();
                return this.renderer;
            }
        });
    }
}
