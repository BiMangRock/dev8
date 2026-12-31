package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.Roulette;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.UUID;

/**
 * 적의 능력치와 크기와 별. 0.5초마다 지금 걸린 것에 맞춰 다시 셈하므로, 릴레이로 바뀌거나 끝나면 저절로 돌아옵니다.
 * 적마다 정해진 것(별, 특성, 남은 방어막)은 적에게 저장합니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class FoePower {

    static final int MAX_STARS = 5;

    /** 적에게 저장하는 것: Stars, Shield, 그리고 {@link FoeTricks}의 특성들 */
    private static final String TAG = "cvt_roulette_foe";
    private static final int INTERVAL = 10;
    private static final double MIN_SCALE = 0.4D;
    private static final double MAX_SCALE = 3.5D;
    private static final double STAR_HEALTH = 0.2D;
    private static final double STAR_DAMAGE = 0.1D;
    private static final double CLOCK_STEP = 0.06D;
    private static final double MEAL_STEP = 0.1D;

    private static final UUID SPEED_ID = id("speed");
    private static final UUID HEALTH_ID = id("health");
    private static final UUID STEADY_ID = id("steady");

    private static final List<List<Item>> ARMOR = List.of(
            List.of(Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS),
            List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS),
            List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS));
    private static final List<EquipmentSlot> SLOTS = List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET);
    /** 별이 있어야 뜻이 있는 것들. 이때는 별을 달고 나오는 적이 섞입니다. */
    private static final List<Fx> NEED_STARS = List.of(Fx.STAR_LEGACY, Fx.DEVIL_SCALE, Fx.STAR_PRICE);

    private FoePower() {}

    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("cvt_roulette_foe_" + name).getBytes());
    }

    static CompoundTag tag(Entity foe) {
        CompoundTag data = foe.getPersistentData();
        if (!data.contains(TAG)) data.put(TAG, new CompoundTag());
        return data.getCompound(TAG);
    }

    /** 적어 둔 표시가 켜져 있는지. 새로 적지는 않습니다. */
    static boolean is(Entity unit, String mark) {
        return unit.getPersistentData().getCompound(TAG).getBoolean(mark);
    }

    static boolean isTagged(Entity unit) {
        return unit.getPersistentData().contains(TAG);
    }

    static void forget(Entity unit) {
        unit.getPersistentData().remove(TAG);
    }

    /** 이 자리에 걸린 계약의 적인지 */
    static boolean isMet(Entity foe) {
        return foe.getPersistentData().getCompound(TAG).contains("Born");
    }

    // ── 별 ──

    public static int stars(Entity foe) {
        return foe.getPersistentData().getCompound(TAG).getInt("Stars");
    }

    static void addStars(LivingEntity foe, int stars) {
        int now = Math.min(MAX_STARS, stars(foe) + stars);
        tag(foe).putInt("Stars", now);
        Looks.stars(foe, now);
    }

    // ── 처음 만났을 때 ──

    /** 웨이브의 적이 월드에 나타나는 순간. 다시 불러온 적은 이미 정해져 있습니다. */
    @SubscribeEvent
    public static void onJoin(EntityJoinWorldEvent event) {
        if (event.getWorld().isClientSide() || !(event.getEntity() instanceof Mob foe) || isMet(foe)) return;
        Battle battle = Roulette.battle(foe);
        if (battle != null && battle.villager.owns(foe)) meet(battle, foe);
    }

    private static void meet(Battle battle, Mob foe) {
        CompoundTag tag = tag(foe);
        tag.putInt("Born", battle.age());
        int stars = battle.has(Fx.STAR_START) ? (int) battle.sum(Fx.STAR_START, 1.0D, 2.0D, 3.0D) : 0;
        if (NEED_STARS.stream().anyMatch(battle::has)) stars = Math.max(stars, battle.random.nextInt(4));
        if (stars > 0) addStars(foe, stars);
        int shield = (int) battle.sum(Fx.FOE_SHIELD, 1.0D, 2.0D, 3.0D);
        if (shield > 0) {
            tag.putInt("Shield", shield);
            Looks.badge(foe, Look.Badge.BARRIER, true);
        }
        if (battle.has(Fx.FOE_ARMOR)) wear(foe, (int) Math.min(3.0D, battle.sum(Fx.FOE_ARMOR, 1.0D, 2.0D, 3.0D)));
        FoeTricks.meet(battle, foe, tag);
        FoeWeakness.meet(battle, foe, tag);
        apply(battle, foe);
    }

    private static void wear(Mob foe, int grade) {
        if (!(foe instanceof Zombie)) return;
        for (int i = 0; i < SLOTS.size(); i++) {
            ItemStack worn = foe.getItemBySlot(SLOTS.get(i));
            ArmorItem better = (ArmorItem) ARMOR.get(grade - 1).get(i);
            if (worn.getItem() instanceof ArmorItem old && old.getDefense() >= better.getDefense()) continue;
            foe.setItemSlot(SLOTS.get(i), new ItemStack(better));
            foe.setDropChance(SLOTS.get(i), 0.0F);
        }
    }

    // ── 매 틱 ──

    static void tick(Battle battle) {
        if (battle.age() % INTERVAL != 0) return;
        for (Mob foe : battle.foes()) {
            if (!isMet(foe)) meet(battle, foe);
            else apply(battle, foe);
        }
    }

    private static void apply(Battle battle, Mob foe) {
        CompoundTag tag = tag(foe);
        boolean boss = Foes.isBoss(foe);
        int stars = tag.getInt("Stars");
        double clock = battle.times(Fx.ENDLESS_CLOCK) * CLOCK_STEP * (battle.age() / 1200);
        double speed = 1.0D + battle.sum(Fx.FAST_FOES, 0.15D, 0.3D, 0.5D) + clock;
        double health = 1.0D + battle.sum(Fx.TOUGH_FOES, 0.2D, 0.5D, 1.0D) + stars * STAR_HEALTH;
        double scale = 1.0D + battle.sum(Fx.BIG_FOES, 0.3D, 0.7D, 1.5D);
        double steady = battle.sum(Fx.UNMOVED, 0.4D, 0.75D, 1.0D);

        if (battle.has(Fx.GIANT_MARCH) && !boss) {
            speed *= 0.65D;
            health *= 1.6D;
            scale = Math.max(2.0D, scale);
        }
        if (battle.has(Fx.STARVING_PACK)) speed *= 1.0D + MEAL_STEP * 0.5D * battle.live.count("Meals");
        if (Curses.isHyped(battle, tag)) speed *= 2.0D;
        int pumped = Curses.workout(battle, tag);
        if (pumped > 0) scale *= 1.0D + 0.02D * pumped;
        if (battle.has(Fx.RAGE_END) && foe.getHealth() < foe.getMaxHealth() * 0.5F) speed *= 2.0D;
        if (Guests.isRallied(battle)) speed *= 1.2D;
        if (tag.getBoolean("Tiny") && battle.has(Fx.TINY_SQUAD)) {
            scale *= 0.45D;
            speed *= 1.5D;
        }
        if (tag.getBoolean("Half")) {
            scale *= 0.6D;
            health *= 0.4D;
        }
        if (tag.getBoolean("Angry")) speed *= 1.4D;
        if (tag.getBoolean("Plague")) speed *= 1.15D;
        if (battle.has(Fx.BEANSPROUT)) scale *= Math.min(2.0D, 1.0D + 0.05D * tag.getInt("Fed"));
        if (stars > 0) scale *= 1.0D + 0.04D * stars;

        modify(foe, Attributes.MOVEMENT_SPEED, SPEED_ID, speed - 1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        modify(foe, Attributes.KNOCKBACK_RESISTANCE, STEADY_ID, steady, AttributeModifier.Operation.ADDITION);
        health(foe, HEALTH_ID, health - 1.0D);
        double most = boss || foe.getBbWidth() > 1.2F && Looks.of(foe).scale() == 1.0F ? 1.6D : MAX_SCALE;
        Looks.scale(foe, Math.round(Math.max(MIN_SCALE, Math.min(most, scale)) * 100.0D) / 100.0D);
    }

    /** 적이 주는 피해의 배수 */
    static double damage(Battle battle, Entity foe) {
        CompoundTag tag = foe.getPersistentData().getCompound(TAG);
        double power = 1.0D + battle.sum(Fx.STRONG_FOES, 0.15D, 0.3D, 0.6D) + tag.getInt("Stars") * STAR_DAMAGE
                + battle.times(Fx.ENDLESS_CLOCK) * CLOCK_STEP * (battle.age() / 1200);
        if (battle.has(Fx.GIANT_MARCH)) power *= 2.0D;
        if (battle.has(Fx.STARVING_PACK)) power *= 1.0D + MEAL_STEP * battle.live.count("Meals");
        if (battle.has(Fx.BEANSPROUT)) power *= 1.0D + 0.03D * Math.min(20, tag.getInt("Fed"));
        power *= 1.0D + 0.04D * Curses.workout(battle, tag);
        if (Guests.isRallied(battle)) power *= 1.25D;
        if (tag.getBoolean("Angry")) power *= 1.5D;
        if (tag.getBoolean("Plague")) power *= 1.3D;
        if (tag.getBoolean("Half")) power *= 0.6D;
        return power;
    }

    static void modify(LivingEntity unit, Attribute attribute, UUID id, double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = unit.getAttribute(attribute);
        if (instance == null) return;
        AttributeModifier old = instance.getModifier(id);
        if (Math.abs((old == null ? 0.0D : old.getAmount()) - amount) < 1.0E-6D) return;
        if (old != null) instance.removeModifier(id);
        // 저장하지 않는 방식이라 다시 접속해도 흔적이 남지 않습니다
        if (amount != 0.0D) instance.addTransientModifier(new AttributeModifier(id, "cvt_roulette", amount, operation));
    }

    /** 최대 체력을 바꿉니다. 남은 체력의 비율은 그대로입니다. */
    static void health(LivingEntity unit, UUID id, double share) {
        AttributeInstance health = unit.getAttribute(Attributes.MAX_HEALTH);
        if (health == null || !unit.isAlive()) return;
        AttributeModifier old = health.getModifier(id);
        if (Math.abs((old == null ? 0.0D : old.getAmount()) - share) < 1.0E-6D) return;
        float ratio = unit.getHealth() / unit.getMaxHealth();
        if (old != null) health.removeModifier(id);
        // 저장되는 방식으로 넣어야 다시 접속할 때 늘어난 체력이 잘리지 않습니다
        if (share != 0.0D) health.addPermanentModifier(new AttributeModifier(id, "cvt_roulette", share, AttributeModifier.Operation.MULTIPLY_TOTAL));
        unit.setHealth(ratio * unit.getMaxHealth());
    }

    /** 계약이 끝났을 때 */
    static void release(Mob foe) {
        if (!isTagged(foe)) return;
        modify(foe, Attributes.MOVEMENT_SPEED, SPEED_ID, 0.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        modify(foe, Attributes.KNOCKBACK_RESISTANCE, STEADY_ID, 0.0D, AttributeModifier.Operation.ADDITION);
        health(foe, HEALTH_ID, 0.0D);
        FoeTricks.release(foe);
        forget(foe);
        Looks.set(foe, Look.PLAIN);
    }
}
