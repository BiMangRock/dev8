package changmin.changmin_villager_turret.screens.flag;

import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.screens.ScreensConfig;
import changmin.changmin_villager_turret.screens.ScreensModule;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/** 지휘 깃발. 땅에 쓰면 모으기, 적에게 쓰면 집중 공격 */
public class CommandFlagItem extends Item {

    private static final int COOLDOWN = 10;

    public CommandFlagItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player)) return InteractionResult.SUCCESS;
        LivingEntity enemy = enemyInSight(player);
        if (enemy != null) {
            attack(player, enemy);
        } else if (context.getClickedFace() == Direction.UP) {
            plant(player, context.getClickLocation());
        } else {
            return InteractionResult.PASS;
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand) {
        if (!(target instanceof Enemy)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer serverPlayer) attack(serverPlayer, target);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResultHolder.success(stack);
        LivingEntity enemy = enemyInSight(player);
        if (player.isShiftKeyDown()) recall(serverPlayer);
        else if (enemy != null) attack(serverPlayer, enemy);
        else return InteractionResultHolder.pass(stack);
        return InteractionResultHolder.consume(stack);
    }

    private static void plant(ServerPlayer player, Vec3 at) {
        ServerLevel level = player.serverLevel();
        flagsOf(player).forEach(Entity::discard);
        CommandFlagEntity flag = ScreensModule.COMMAND_FLAG.get().create(level);
        RallyMarkerEntity marker = ScreensModule.RALLY_MARKER.get().create(level);
        if (flag == null || marker == null) return;
        flag.setOwner(player.getUUID());
        flag.setPos(at);
        flag.face(player.getYRot() + 180.0F);
        level.addFreshEntity(flag);
        marker.setPos(at.add(0.0D, 0.02D, 0.0D));
        level.addFreshEntity(marker);
        level.playSound(null, flag.blockPosition(), SoundEvents.WOOD_PLACE, SoundSource.PLAYERS, 1.0F, 0.7F);
        int following = flag.rally();
        if (following > 0) tell(player, "rally", ChatFormatting.AQUA, following);
        else tell(player, "no_mover", ChatFormatting.YELLOW);
        player.getCooldowns().addCooldown(ScreensModule.COMMAND_FLAG_ITEM.get(), COOLDOWN);
    }

    private static void attack(ServerPlayer player, LivingEntity enemy) {
        int turrets = FocusOrders.attack(player, enemy);
        if (turrets < 0) {
            tell(player, "no_turret", ChatFormatting.YELLOW);
            return;
        }
        flagsOf(player).forEach(flag -> flag.showAttack(ScreensConfig.FOCUS_SECONDS.get() * 20));
        tell(player, "attack", ChatFormatting.RED, enemy.getDisplayName(), turrets);
        player.getCooldowns().addCooldown(ScreensModule.COMMAND_FLAG_ITEM.get(), COOLDOWN);
    }

    private static void recall(ServerPlayer player) {
        FocusOrders.cancel(player.getUUID());
        List<CommandFlagEntity> flags = flagsOf(player);
        flags.forEach(CommandFlagEntity::recall);
        if (!flags.isEmpty()) tell(player, "recall", ChatFormatting.GRAY);
    }

    private static List<CommandFlagEntity> flagsOf(ServerPlayer player) {
        return player.serverLevel().getEntities(ScreensModule.COMMAND_FLAG.get(), flag -> player.getUUID().equals(flag.getOwner()))
                .stream().map(CommandFlagEntity.class::cast).toList();
    }

    /** 바라보는 쪽에 있는 적. 손이 닿지 않아도 됩니다. */
    @Nullable
    private static LivingEntity enemyInSight(Player player) {
        double range = ScreensConfig.FLAG_RANGE.get();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(range));
        end = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getLocation();
        AABB box = player.getBoundingBox().expandTowards(end.subtract(eye)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, box,
                entity -> entity instanceof Enemy && entity instanceof LivingEntity && entity.isAlive(), 0.3F);
        return hit == null ? null : (LivingEntity) hit.getEntity();
    }

    private static void tell(ServerPlayer player, String key, ChatFormatting color, Object... args) {
        player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.flag." + key, args).withStyle(color), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        for (String key : List.of("rally", "attack", "recall")) {
            lines.add(TurretTradeUtil.tr(this.getDescriptionId() + "." + key).withStyle(ChatFormatting.GRAY));
        }
    }
}
