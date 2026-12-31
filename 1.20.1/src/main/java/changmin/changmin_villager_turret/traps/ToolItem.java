package changmin.changmin_villager_turret.traps;

import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.screens.wave.WaveDirector;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;

/** 한 번 쓰고 없어지는 도구: 신호탄, 수리 키트, 수수께끼 알 */
public abstract class ToolItem extends Item {

    ToolItem(Properties properties) {
        super(properties);
    }

    /** @return 썼으면 true. 못 썼으면 까닭을 알리고 false */
    abstract boolean use(ServerLevel level, ServerPlayer player, Vec3 ground);

    /** 터렛을 고치는 도구인지 */
    public boolean repairs() {
        return this instanceof RepairKit;
    }

    /** 쓸 땅. 못 쓰는 곳이면 null */
    Vec3 spot(ServerPlayer player, BlockPos clicked, UseOnContext context) {
        BlockPos pos = player.level().getBlockState(clicked).getCollisionShape(player.level(), clicked).isEmpty() ? clicked : clicked.relative(context.getClickedFace());
        return TrapKind.floor(player.level(), pos);
    }

    private InteractionResult use(ServerPlayer player, ItemStack stack, Vec3 ground) {
        if (ground == null || !use((ServerLevel) player.level(), player, ground)) return InteractionResult.FAIL;
        player.getCooldowns().addCooldown(this, 20);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        return InteractionResult.CONSUME;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (!(context.getPlayer() instanceof ServerPlayer player)) return context.getLevel().isClientSide ? InteractionResult.SUCCESS : InteractionResult.PASS;
        return use(player, context.getItemInHand(), spot(player, context.getClickedPos(), context));
    }

    static boolean refuse(Player player, String key, Object... args) {
        player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.tool." + key, args).withStyle(ChatFormatting.RED), true);
        return false;
    }

    /** 터렛 수리 키트 */
    static final class RepairKit extends ToolItem {

        RepairKit(Properties properties) {
            super(properties);
        }

        @Override
        boolean use(ServerLevel level, ServerPlayer player, Vec3 ground) {
            if (RepairKitEntity.broken(level, ground).isEmpty()) return refuse(player, "nothing_broken", Math.round(TrapsConfig.REPAIR_RANGE.get()));
            RepairKitEntity.place(level, ground, player.getYRot() + 180.0F);
            return true;
        }
    }

    /** 수수께끼 알 */
    static final class MysteryEgg extends ToolItem {

        MysteryEgg(Properties properties) {
            super(properties);
        }

        @Override
        boolean use(ServerLevel level, ServerPlayer player, Vec3 ground) {
            MysteryEggEntity.place(level, ground, player);
            return true;
        }
    }

    /** 신호탄. 땅을 누르지 않고 하늘에 대고 써도 됩니다. */
    static final class Signal extends ToolItem {

        private static final String RAIN_WAVE = "cvt_arrow_rain_wave";
        private static final String RAIN_AT = "cvt_arrow_rain_at";
        /** 웨이브가 없을 때 화살비를 다시 부르기까지(틱) */
        private static final long RAIN_REST = 1200L;

        private final int kind;

        /** @param kind {@link FlareEntity#ARROWS} 또는 돌골렘 등급 1~4 */
        Signal(int kind, Properties properties) {
            super(properties);
            this.kind = kind;
        }

        @Override
        Vec3 spot(ServerPlayer player, BlockPos clicked, UseOnContext context) {
            return FlareEntity.aimOf(player);
        }

        @Override
        public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            ItemStack stack = player.getItemInHand(hand);
            if (!(player instanceof ServerPlayer shooter)) return InteractionResultHolder.success(stack);
            return new InteractionResultHolder<>(super.use(shooter, stack, FlareEntity.aimOf(shooter)), stack);
        }

        @Override
        boolean use(ServerLevel level, ServerPlayer player, Vec3 ground) {
            if (this.kind == FlareEntity.ARROWS) {
                if (!mayRain(level, player)) return false;
            } else if (!player.getAbilities().instabuild && StoneGolemEntity.count(level, player.getUUID()) + TrapsConfig.GOLEM_COUNT[this.kind - 1].get() > TrapsConfig.GOLEM_LIMIT.get()) {
                return refuse(player, "too_many_golems", TrapsConfig.GOLEM_LIMIT.get());
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.PLAYERS, 1.0F, 0.7F);
            FlareEntity.fire(player, this.kind, ground);
            return true;
        }

        /** 화살비는 한 웨이브에 한 번. 웨이브가 없을 때는 1분에 한 번 */
        private static boolean mayRain(ServerLevel level, ServerPlayer player) {
            if (player.getAbilities().instabuild) return true;
            CompoundTag data = player.getPersistentData();
            String wave = level.getEntitiesOfClass(AbstractResourceVillagerEntity.class, player.getBoundingBox().inflate(WaveDirector.RANGE), WaveDirector::isActive).stream()
                    .min(Comparator.comparingDouble(player::distanceToSqr)).map(villager -> villager.getUUID() + "/" + WaveDirector.starts(villager)).orElse("");
            long rest = data.getLong(RAIN_AT) + RAIN_REST - level.getGameTime();
            if (!wave.isEmpty() && wave.equals(data.getString(RAIN_WAVE))) return refuse(player, "rain_used");
            if (wave.isEmpty() && data.contains(RAIN_AT) && rest > 0L && rest <= RAIN_REST) return refuse(player, "rain_rest", rest / 20L + 1L);
            data.putString(RAIN_WAVE, wave);
            data.putLong(RAIN_AT, level.getGameTime());
            return true;
        }
    }
}
