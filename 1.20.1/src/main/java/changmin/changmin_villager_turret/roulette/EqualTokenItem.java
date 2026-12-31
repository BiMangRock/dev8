package changmin.changmin_villager_turret.roulette;

import changmin.changmin_villager_turret.dare.DareModule;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.rewards.PropItem;
import changmin.changmin_villager_turret.roulette.effect.Looks;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;
import net.minecraftforge.fml.common.Mod;

/** 악마와 대등한 자의 증표. 우클릭하면 머리에 작은 뿔이 돋고, 다시 쓰면 사라집니다. */
public class EqualTokenItem extends PropItem {

    private static final String HORNS = "cvt_roulette_horns";

    public EqualTokenItem(Properties properties) {
        super(properties);
    }

    @Override
    public String model() {
        return "roulette/equal_token";
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!level.isClientSide) {
            boolean on = !wants(player);
            CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
            kept.putBoolean(HORNS, on);
            player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
            Looks.proud(player, on);
            level.playSound(null, player.blockPosition(), on ? SoundEvents.WITCH_CELEBRATE : SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.7F, 1.4F);
        }
        player.getCooldowns().addCooldown(this, 10);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    private static boolean wants(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getBoolean(HORNS);
    }

    /** 증표를 지니고 있는 동안만 뿔이 보입니다. */
    @Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
    public static final class Events {

        private Events() {}

        @SubscribeEvent
        public static void onTick(TickEvent.PlayerTickEvent event) {
            if (event.phase != TickEvent.Phase.END || event.side != LogicalSide.SERVER) return;
            // 빛나는 증표를 지니면 뿔에 불이 붙습니다
            if (event.player.tickCount % 6 == 0 && Looks.of(event.player).isProud() && event.player.getInventory().contains(new ItemStack(DareModule.SHINING_TOKEN.get()))) flames(event.player);
            if (event.player.tickCount % 20 != 0) return;
            boolean shown = wants(event.player) && (event.player.getInventory().contains(new ItemStack(RouletteModule.EQUAL_TOKEN.get()))
                    || event.player.getInventory().contains(new ItemStack(DareModule.SHINING_TOKEN.get())));
            if (Looks.of(event.player).isProud() != shown) Looks.proud(event.player, shown);
        }

        private static void flames(Player player) {
            Vec3 side = Vec3.directionFromRotation(0.0F, player.yHeadRot + 90.0F).scale(0.24D);
            for (int way = -1; way <= 1; way += 2) {
                ((ServerLevel) player.level()).sendParticles(ParticleTypes.SMALL_FLAME, player.getX() + side.x * way, player.getY() + player.getBbHeight() + 0.42D, player.getZ() + side.z * way, 1, 0.02D, 0.03D, 0.02D, 0.002D);
            }
        }

        @SubscribeEvent
        public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
            Looks.forget(event.getEntity());
        }

        @SubscribeEvent
        public static void onChangeWorld(PlayerEvent.PlayerChangedDimensionEvent event) {
            Looks.forget(event.getEntity());
        }
    }
}
