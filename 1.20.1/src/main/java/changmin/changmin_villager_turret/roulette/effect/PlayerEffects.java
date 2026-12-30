package changmin.changmin_villager_turret.roulette.effect;

import net.minecraftforge.registries.ForgeRegistries;
import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.allies.AlliesItems;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.rewards.RewardLoot;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/** 사람과 영웅에게 걸리는 것. 빌려준 검과 지팡이는 웨이브가 끝나면 돌려받습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class PlayerEffects {

    private static final String LOAN = "cvt_roulette_loan";
    private static final int STAFF_USES = 3;
    private static final int SLEEP_TICKS = 1200;
    private static final double TAG_REACH = 18.0D;
    private static final double MAGNET_REACH = 14.0D;

    private PlayerEffects() {}

    static void start(Battle battle) {
        ServerPlayer signer = battle.signer();
        if (signer == null) return;
        if (battle.has(Fx.DEVIL_SWORD) && battle.once("Sword")) {
            ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
            sword.enchant(Enchantments.SHARPNESS, 5);
            sword.enchant(Enchantments.FIRE_ASPECT, 2);
            sword.enchant(Enchantments.SWEEPING_EDGE, 3);
            sword.setHoverName(battle.text("sword").withStyle(style -> style.withColor(ChatFormatting.RED).withItalic(false)));
            lend(battle, signer, sword);
        }
        if (battle.has(Fx.STAFF_RENTAL) && battle.once("Staff")) {
            ItemStack staff = new ItemStack(AlliesItems.GOLDEN_STAFF.get());
            staff.setDamageValue(Math.max(0, AlliesConfig.STAFF_USES.get() - STAFF_USES * battle.times(Fx.STAFF_RENTAL)));
            staff.setHoverName(battle.text("staff").withStyle(style -> style.withColor(ChatFormatting.GOLD).withItalic(false)));
            lend(battle, signer, staff);
        }
    }

    private static void lend(Battle battle, ServerPlayer player, ItemStack stack) {
        stack.getOrCreateTag().putUUID(LOAN, battle.villager.getUUID());
        RewardLoot.give(player, stack);
        battle.sound(SoundEvents.ARMOR_EQUIP_NETHERITE, player.position(), 1.0F, 1.0F);
    }

    // ── 매 틱 ──

    static void tick(Battle battle) {
        if (battle.age() % 20 == 0) {
            if (battle.has(Fx.DEVIL_TAG)) chase(battle);
            sleep(battle);
            for (ServerPlayer player : battle.players()) {
                if (battle.has(Fx.LIGHT_SHOES)) {
                    bless(player, MobEffects.MOVEMENT_SPEED, 1);
                    bless(player, MobEffects.JUMP, 1);
                }
                if (battle.has(Fx.RUMBLING) && !player.isCreative()) player.causeFoodExhaustion(0.35F * battle.times(Fx.RUMBLING));
            }
        }
        if (battle.has(Fx.MAGNET_HAND) && battle.age() % 2 == 0) pull(battle);
    }

    private static void bless(ServerPlayer player, MobEffect effect, int power) {
        player.addEffect(new MobEffectInstance(effect, 50, power, true, false, true));
    }

    /** 가까운 좀비가 사람을 쫓아옵니다. */
    private static void chase(Battle battle) {
        List<ServerPlayer> players = battle.players().stream().filter(player -> !player.isCreative()).toList();
        for (Mob foe : battle.foes()) {
            ServerPlayer player = Battle.nearest(players, foe.position());
            if (player != null && player.distanceToSqr(foe) < TAG_REACH * TAG_REACH && !Foes.isBoss(foe)) foe.setTarget(player);
        }
    }

    /** 떨어진 토큰과 에메랄드가 날아옵니다. */
    private static void pull(Battle battle) {
        for (ServerPlayer player : battle.players()) {
            for (ItemEntity item : battle.level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(MAGNET_REACH), PlayerEffects::isTreasure)) {
                Vec3 way = player.position().add(0.0D, 0.6D, 0.0D).subtract(item.position());
                if (way.lengthSqr() < 1.0D) continue;
                item.setDeltaMovement(way.normalize().scale(0.45D).add(0.0D, 0.04D, 0.0D));
                item.hurtMarked = true;
                if (battle.age() % 6 == 0) battle.level.sendParticles(ParticleTypes.WAX_ON, item.getX(), item.getY() + 0.2D, item.getZ(), 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    private static boolean isTreasure(ItemEntity entity) {
        if (!entity.isAlive() || entity.hasPickUpDelay()) return false;
        Item item = entity.getItem().getItem();
        return item == Items.EMERALD || item == Items.EMERALD_BLOCK || ForgeRegistries.ITEMS.getKey(item).getNamespace().equals(changmin_villager_turret.MODID)
                && ForgeRegistries.ITEMS.getKey(item).getPath().contains("token");
    }

    // ── 영웅 ──

    /** 늦잠을 자거나, 이번 웨이브에는 나오지 않습니다. */
    private static void sleep(Battle battle) {
        boolean all = battle.has(Fx.LONELY_NIGHT);
        boolean late = battle.has(Fx.SLEEPY_HERO) && battle.age() < SLEEP_TICKS * battle.times(Fx.SLEEPY_HERO);
        for (Mob hero : heroes(battle)) {
            boolean asleep = FoePower.is(hero, "Asleep");
            if ((all || late) && !asleep) {
                FoePower.tag(hero).putBoolean("Asleep", true);
                hero.setNoAi(true);
                hero.setInvulnerable(true);
                Looks.badge(hero, all ? Look.Badge.CAGE : Look.Badge.NAP, true);
            } else if (!all && !late && asleep) {
                wake(hero);
                battle.sound(SoundEvents.PLAYER_LEVELUP, hero.position(), 0.6F, 1.4F);
            }
            if (all || late) battle.level.sendParticles(ParticleTypes.CLOUD, hero.getX() + 0.3D, hero.getY() + hero.getBbHeight() + 0.2D, hero.getZ(), 1, 0.05D, 0.05D, 0.05D, 0.01D);
        }
    }

    private static List<Mob> heroes(Battle battle) {
        return battle.level.getEntitiesOfClass(Mob.class, battle.villager.getBoundingBox().inflate(Live.RANGE), Battlefield::isHero);
    }

    static void wake(Mob hero) {
        if (!FoePower.is(hero, "Asleep")) return;
        hero.setNoAi(false);
        hero.setInvulnerable(false);
        FoePower.forget(hero);
        Looks.set(hero, Look.PLAIN);
    }

    static void stop(Battle battle) {
        heroes(battle).forEach(PlayerEffects::wake);
    }

    // ── 쓰러질 때 ──

    /** 그 자리에서 다시 일어났으면 true */
    static boolean standUp(Battle battle, ServerPlayer player) {
        CompoundTag used = battle.live.notes.getCompound("Hearts");
        String id = player.getStringUUID();
        if (used.getInt(id) >= battle.times(Fx.SECOND_HEART)) return false;
        used.putInt(id, used.getInt(id) + 1);
        battle.live.notes.put("Hearts", used);
        player.setHealth(player.getMaxHealth() * 0.5F);
        player.removeAllEffects();
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1));
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 3));
        player.level().broadcastEntityEvent(player, (byte) 35);
        return true;
    }

    // ── 빌려준 물건과 무거운 신발 ──

    private static boolean isLent(ItemStack stack) {
        return stack.hasTag() && stack.getTag().hasUUID(LOAN);
    }

    private static boolean isOver(Player player, ItemStack stack) {
        UUID villager = stack.getTag().getUUID(LOAN);
        return Live.in(player.level()).stream().noneMatch(live -> live.villager != null && live.villager.getUUID().equals(villager));
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        Player player = event.player;
        if (player.isSprinting() && !player.isCreative() && Live.has(player, Fx.HEAVY_SHOES)) player.setSprinting(false);
        if (event.phase != TickEvent.Phase.END || player.level().isClientSide || player.tickCount % 20 != 0) return;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!isLent(stack) || !isOver(player, stack)) continue;
            player.getInventory().setItem(i, ItemStack.EMPTY);
            player.level().playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, player.getSoundSource(), 0.5F, 1.4F);
        }
    }

    /** 빌린 물건은 버릴 수 없습니다. */
    @SubscribeEvent
    public static void onToss(ItemTossEvent event) {
        if (!isLent(event.getEntity().getItem())) return;
        event.setCanceled(true);
        if (!isOver(event.getPlayer(), event.getEntity().getItem())) event.getPlayer().getInventory().add(event.getEntity().getItem());
    }

    /** 쓰러지며 떨어뜨린 빌린 물건은 사라집니다. */
    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player) event.getDrops().removeIf(item -> isLent(item.getItem()));
    }

    static void onFall(Battle battle, ServerPlayer player) {
        if (player != battle.live.signer()) return;
        battle.live.notes.putBoolean("Fell", true);
        if (battle.has(Fx.ONE_LIFE)) battle.say("one_life", ChatFormatting.RED);
    }
}
