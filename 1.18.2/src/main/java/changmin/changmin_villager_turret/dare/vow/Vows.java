package changmin.changmin_villager_turret.dare.vow;

import net.minecraft.network.chat.TranslatableComponent;
import changmin.changmin_villager_turret.api.WaveEvent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.dare.Heroes;
import changmin.changmin_villager_turret.dare.abyss.AbyssRun;
import changmin.changmin_villager_turret.dare.net.DareNetwork;
import changmin.changmin_villager_turret.dare.net.DareNews;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import changmin.changmin_villager_turret.potions.TurretPotionItem;
import changmin.changmin_villager_turret.roulette.Roulette;
import changmin.changmin_villager_turret.roulette.effect.Look;
import changmin.changmin_villager_turret.roulette.effect.Looks;
import changmin.changmin_villager_turret.screens.wave.WaveDirector;
import changmin.changmin_villager_turret.traps.ToolItem;
import changmin.changmin_villager_turret.traps.TrapItem;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 서약 (서버). 웨이브를 맡은 자원 수확 주민에게 적어 두고, 웨이브가 끝나면 지웁니다.
 * 건 제한은 웨이브 동안 여기서 모두 막으므로 어길 수 없습니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class Vows {

    private static final String TAG = "cvt_vows";
    private static final int CHECK_INTERVAL = 10;

    /** 서약을 지키며 싸우고 있는 주민들 */
    private static final Set<AbstractResourceVillagerEntity> SWORN = Collections.newSetFromMap(new WeakHashMap<>());

    private Vows() {}

    // ── 묻기 ──

    private static int mask(Entity villager) {
        return villager.getPersistentData().getInt(TAG);
    }

    /** 이 자리에서 지금 지키고 있는 서약인지 (서버) */
    public static boolean has(Entity near, Vow vow) {
        if (SWORN.isEmpty() || near.level.isClientSide) return false;
        for (AbstractResourceVillagerEntity villager : SWORN) {
            if (vow.in(mask(villager)) && isKept(villager) && villager.level == near.level && villager.distanceToSqr(near) <= WaveDirector.RANGE * WaveDirector.RANGE) return true;
        }
        return false;
    }

    private static boolean isKept(AbstractResourceVillagerEntity villager) {
        return !villager.isRemoved() && villager.isAlive() && WaveDirector.isActive(villager) && !AbyssRun.isOn(villager);
    }

    /** 보상 상자에서 나오는 개수의 배수 */
    public static double multiplier(Entity villager) {
        return 1.0D + Vow.bonus(mask(villager)) / 100.0D;
    }

    public static int turrets(LivingEntity villager) {
        return villager.level.getEntitiesOfClass(AbstractTurretEntity.class, villager.getBoundingBox().inflate(WaveDirector.RANGE), LivingEntity::isAlive).size();
    }

    // ── 고르기 ──

    /** 웨이브가 시작되기 전이거나, 악마가 와서 시간이 멈춰 있을 때만 */
    private static boolean isOpen(AbstractResourceVillagerEntity villager) {
        return !AbyssRun.isOn(villager) && (!WaveDirector.isActive(villager) || Roulette.isHeld(villager));
    }

    @Nullable
    private static AbstractResourceVillagerEntity nearest(ServerPlayer player) {
        return player.level.getEntitiesOfClass(AbstractResourceVillagerEntity.class, player.getBoundingBox().inflate(WaveDirector.RANGE), LivingEntity::isAlive).stream()
                .min(Comparator.comparing((AbstractResourceVillagerEntity one) -> !Roulette.isHeld(one)).thenComparingDouble(one -> one.distanceToSqr(player))).orElse(null);
    }

    public static void open(ServerPlayer player) {
        AbstractResourceVillagerEntity villager = nearest(player);
        if (villager == null || !isOpen(villager)) {
            player.displayClientMessage(text("not_now").withStyle(ChatFormatting.RED), true);
            return;
        }
        CompoundTag news = new CompoundTag();
        news.putInt("Villager", villager.getId());
        news.putInt("Mask", mask(villager));
        news.putInt("Turrets", turrets(villager));
        DareNetwork.tell(player, DareNews.Topic.VOW_PAGE, news);
    }

    public static void take(ServerPlayer player, int villagerId, int wanted) {
        if (!(player.level.getEntity(villagerId) instanceof AbstractResourceVillagerEntity villager) || !villager.isAlive()
                || villager.distanceToSqr(player) > WaveDirector.RANGE * WaveDirector.RANGE || !isOpen(villager)) {
            player.displayClientMessage(text("not_now").withStyle(ChatFormatting.RED), true);
            return;
        }
        int mask = wanted & (1 << Vow.values().length) - 1;
        if (Vow.FIVE_TURRETS.in(mask) && turrets(villager) > Vow.MOST_TURRETS) mask &= ~Vow.FIVE_TURRETS.bit();
        if (mask == mask(villager)) return;
        if (mask == 0) villager.getPersistentData().remove(TAG);
        else villager.getPersistentData().putInt(TAG, mask);
        MutableComponent line = mask == 0 ? text("dropped") : text("taken", player.getDisplayName(), Vow.count(mask), Vow.times(mask));
        for (ServerPlayer one : WaveDirector.playersNear(villager)) one.displayClientMessage(line.withStyle(ChatFormatting.LIGHT_PURPLE), false);
        villager.level.playSound(null, player.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.9F, 0.7F);
        sync(villager);
    }

    // ── 진행 ──

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingUpdateEvent event) {
        if (event.getEntity().level.isClientSide || !(event.getEntity() instanceof AbstractResourceVillagerEntity villager)) return;
        int mask = mask(villager);
        if (mask == 0) return;
        boolean kept = isKept(villager);
        if (kept) SWORN.add(villager);
        if (kept && Vow.NO_HEROES.in(mask)) {
            for (Mob hero : Heroes.near(villager, WaveDirector.RANGE)) {
                Foes.hold(hero);
                hero.setTarget(null);
                if (!Looks.of(hero).has(Look.Badge.CAGE)) Looks.badge(hero, Look.Badge.CAGE, true);
            }
        }
        if (villager.tickCount % CHECK_INTERVAL != 0) return;
        // 쉬는 시간에 걸어 두고 터렛을 더 놓았으면 그 서약은 풀립니다
        if (kept && Vow.FIVE_TURRETS.in(mask) && turrets(villager) > Vow.MOST_TURRETS) {
            mask &= ~Vow.FIVE_TURRETS.bit();
            villager.getPersistentData().putInt(TAG, mask);
            for (ServerPlayer one : WaveDirector.playersNear(villager)) one.displayClientMessage(text("too_many").withStyle(ChatFormatting.RED), false);
        }
        sync(villager);
    }

    private static void sync(AbstractResourceVillagerEntity villager) {
        CompoundTag news = new CompoundTag();
        news.putInt("Mask", mask(villager));
        news.putInt("Turrets", turrets(villager));
        for (ServerPlayer player : WaveDirector.playersNear(villager)) DareNetwork.tell(player, DareNews.Topic.VOWS, news);
    }

    /** 보상 상자가 배수를 읽은 다음에 지웁니다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onWaveEnded(WaveEvent.Ended event) {
        AbstractResourceVillagerEntity villager = event.villager();
        int mask = mask(villager);
        SWORN.remove(villager);
        if (mask == 0) return;
        if (Vow.NO_HEROES.in(mask)) Heroes.near(villager, WaveDirector.RANGE * 1.5D).forEach(hero -> Looks.badge(hero, Look.Badge.CAGE, false));
        MutableComponent line = event.cleared() ? text("kept", Vow.times(mask)).withStyle(ChatFormatting.GOLD) : text("lost").withStyle(ChatFormatting.RED);
        for (ServerPlayer player : WaveDirector.playersNear(villager)) player.displayClientMessage(line, false);
        villager.getPersistentData().remove(TAG);
        for (ServerPlayer player : WaveDirector.playersNear(villager)) DareNetwork.tell(player, DareNews.Topic.VOWS, new CompoundTag());
    }

    // ── 막기 ──

    /** 이 물건을 지금 쓰지 못하게 하는 서약. 없으면 null */
    @Nullable
    private static Vow forbids(Player player, ItemStack stack, @Nullable Entity target) {
        if (SWORN.isEmpty() || stack.isEmpty()) return null;
        if (stack.getItem() instanceof PotionItem || stack.getItem() instanceof TurretPotionItem) return check(player, Vow.NO_POTIONS);
        if (stack.getItem() instanceof ToolItem tool && tool.repairs()) {
            Vow vow = check(player, Vow.NO_REPAIR);
            return vow != null ? vow : check(player, Vow.NO_TRAPS);
        }
        if (stack.getItem() instanceof TrapItem || stack.getItem() instanceof ToolItem) return check(player, Vow.NO_TRAPS);
        if (Heroes.calls(stack)) {
            Vow vow = check(player, Vow.NO_HEROES);
            return vow != null || !(stack.getItem() instanceof SpawnEggItem) ? vow : full(player);
        }
        if (stack.getItem() instanceof SpawnEggItem egg && egg.getType(stack.getTag()).getDescriptionId().contains(changmin_villager_turret.MODID)) return target == null ? full(player) : null;
        if (target != null && stack.is(Items.IRON_INGOT) && player.isShiftKeyDown() && TurretOwnership.isOwnable(target)) return check(player, Vow.NO_REPAIR);
        return null;
    }

    @Nullable
    private static Vow check(Player player, Vow vow) {
        return has(player, vow) ? vow : null;
    }

    /** 터렛이 이미 다섯이면 더 놓을 수 없습니다. */
    @Nullable
    private static Vow full(Player player) {
        if (!has(player, Vow.FIVE_TURRETS)) return null;
        for (AbstractResourceVillagerEntity villager : SWORN) {
            if (Vow.FIVE_TURRETS.in(mask(villager)) && villager.level == player.level && villager.distanceToSqr(player) <= WaveDirector.RANGE * WaveDirector.RANGE
                    && turrets(villager) >= Vow.MOST_TURRETS) return Vow.FIVE_TURRETS;
        }
        return null;
    }

    private static boolean stop(PlayerInteractEvent event, @Nullable Entity target) {
        if (event.getWorld().isClientSide || !(event.getEntity() instanceof ServerPlayer player)) return false;
        Vow vow = target instanceof TurretStoreEntity ? check(player, Vow.NO_SHOP) : forbids(player, event.getItemStack(), target);
        if (vow == null) return false;
        refuse(player, vow);
        // 화면에서는 이미 쓴 것처럼 보였을 수 있어서 가방을 다시 알려 줍니다
        player.containerMenu.sendAllDataToRemote();
        return true;
    }

    private static void refuse(ServerPlayer player, Vow vow) {
        player.displayClientMessage(new TranslatableComponent("changmin_villager_turret.dare." + vow.key() + ".no").withStyle(ChatFormatting.RED), true);
        player.playNotifySound(SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.7F, 0.8F);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUse(PlayerInteractEvent.RightClickItem event) {
        if (!stop(event, null)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!stop(event, null)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (!stop(event, event.getTarget())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        LivingEntity unit = event.getEntityLiving();
        if ((unit instanceof AbstractTurretEntity || unit instanceof AbstractResourceVillagerEntity) && has(unit, Vow.NO_HEALING)) event.setCanceled(true);
    }

    /** 맨손으로: 무기를 들고 때리거나 쏜 것은 다치게 하지 못합니다. */
    @SubscribeEvent
    public static void onAttack(LivingAttackEvent event) {
        if (SWORN.isEmpty() || !(event.getSource().getEntity() instanceof ServerPlayer player) || !Foes.isEnemy(event.getEntity()) || !has(player, Vow.BARE_HANDS)) return;
        if (event.getSource().getDirectEntity() == player && player.getMainHandItem().isEmpty()) return;
        event.setCanceled(true);
        refuse(player, Vow.BARE_HANDS);
    }

    static MutableComponent text(String key, Object... args) {
        return new TranslatableComponent("changmin_villager_turret.dare.vow.say." + key, args);
    }

    /** 화면과 시험에서 쓰는 목록 */
    public static List<Vow> of(int mask) {
        return java.util.Arrays.stream(Vow.values()).filter(vow -> vow.in(mask)).toList();
    }
}
