package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.banners.BannerKind;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.rewards.RewardLoot;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.Roulette;
import changmin.changmin_villager_turret.roulette.RouletteConfig;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Map;

/**
 * 다른 묶음이 자기 숫자를 정하기 전에 물어보는 곳. 룰렛이 걸리지 않은 곳에서는 늘 원래 값이 나옵니다.
 * 따로 적어 두지 않은 것은 서버와 화면 어디서나 부를 수 있습니다.
 */
public final class Rules {

    /** 두 배로 넓어진 땅은 반지름이 이만큼 */
    private static final double TWICE_AREA = Math.sqrt(2.0D);
    private static final double BANNER_BOOST = 1.6D;
    private static final Map<Item, Item> RICHER = Map.of(Items.COAL, Items.IRON_INGOT, Items.RAW_IRON, Items.GOLD_INGOT, Items.IRON_INGOT, Items.GOLD_INGOT,
            Items.RAW_COPPER, Items.IRON_INGOT, Items.COPPER_INGOT, Items.IRON_INGOT, Items.GOLD_INGOT, Items.EMERALD, Items.RAW_GOLD, Items.EMERALD,
            Items.REDSTONE, Items.GOLD_INGOT, Items.LAPIS_LAZULI, Items.EMERALD, Items.EMERALD, Items.DIAMOND);

    private Rules() {}

    // ── 웨이브 ──

    /** 좀비가 나오는 수의 배수 */
    public static double foes(Entity villager) {
        Live live = Live.near(villager);
        if (live == null) return 1.0D;
        double more = 1.0D + live.deal().sum(Fx.MORE_FOES, 0.2D, 0.5D, 1.0D);
        if (live.has(Fx.ONRUSH)) more *= 2.0D;
        if (live.has(Fx.COIN_FLIP)) more *= live.count("Coin") == 1 ? 0.5D : live.count("Coin") == 2 ? 2.0D : 1.0D;
        return more / (1.0D + live.deal().reversed(Fx.MORE_FOES, 0.2D, 0.5D, 1.0D));
    }

    /** 한꺼번에 있을 수 있는 좀비 수. 룰렛이 걸린 동안에는 너무 많아지지 않게 막습니다. */
    public static int mostFoes(Entity villager, int usual) {
        return Live.near(villager) == null ? usual : Math.min(usual, RouletteConfig.ZOMBIE_LIMIT.get());
    }

    /** 가짜로 끝난 척하는 동안인지 (서버) */
    public static boolean isCalm(Entity villager) {
        Battle battle = Roulette.battle(villager);
        return battle != null && Timeline.isCalm(battle);
    }

    /** 남아 있어도 깬 것으로 치는 좀비 수 */
    public static int leftover(Entity villager, int usual) {
        return Live.has(villager, Fx.LEAVE_NONE) ? 0 : usual;
    }

    // ── 자원 ──

    /** 자원 수확 주민이 떨어뜨리는 양의 배수 */
    public static double harvest(Entity villager) {
        Live live = Live.near(villager);
        if (live == null) return 1.0D;
        return (live.has(Fx.HUNGRY_MINER) ? 0.5D : 1.0D) * (1.0D + 0.5D * live.deal().times(Fx.GOOD_HARVEST));
    }

    /** 노다지: 가끔 한 단계 위의 자원으로 바뀝니다. */
    public static ItemStack harvested(Entity villager, ItemStack stack) {
        Live live = Live.near(villager);
        if (live != null && stack.is(Items.EMERALD)) stack = more(villager, live, stack);
        Item richer = RICHER.get(stack.getItem());
        if (live == null || richer == null || !live.has(Fx.BONANZA) || villager.level().random.nextDouble() > 0.35D) return stack;
        return new ItemStack(richer, Math.max(1, stack.getCount() / 2));
    }

    /** 이지에서 에메랄드 증가가 걸렸을 때의 배수 */
    public static double emeralds(Live live) {
        return live.deal().hard() ? 1.0D : 1.0D + live.deal().sum(Fx.MORE_EMERALDS, 0.3D, 1.0D, 2.0D);
    }

    static ItemStack more(Entity near, Live live, ItemStack emeralds) {
        ItemStack stack = emeralds.copy();
        stack.setCount(Math.min(stack.getMaxStackSize(), RewardLoot.randomRound(stack.getCount() * emeralds(live), near.level().random)));
        return stack;
    }

    // ── 배너와 조각상 ──

    /** 이 종류 배너의 효과의 배수. 한 종류만 세집니다. */
    public static double banner(Level level, Vec3 at, BannerKind kind) {
        Live live = Live.near(level, at);
        return live != null && live.has(Fx.WAVING_BANNER) && live.notes.contains("Banner") && live.count("Banner") == kind.ordinal() ? BANNER_BOOST : 1.0D;
    }

    /** 서리, 독, 불 배너의 반지름의 배수 */
    public static double landRadius(Level level, Vec3 at) {
        Live live = Live.near(level, at);
        return live == null ? 1.0D : Math.min(2.0D, Math.pow(TWICE_AREA, live.deal().times(Fx.WIDER_LAND)));
    }

    public static double statue(Level level, Vec3 at) {
        Live live = Live.near(level, at);
        return live != null && live.has(Fx.STATUE_NIGHT) ? 2.0D : 1.0D;
    }

    /** 크리퍼 조각상이 쉬는 시간의 배수 */
    public static double creeperRest(Level level, Vec3 at) {
        Live live = Live.near(level, at);
        return live != null && live.has(Fx.DANCING_CREEPER) ? 1.0D / 3.0D : 1.0D;
    }

    // ── 터렛 ──

    /** 레벨과 상관없이 움직이며 싸울 수 있는지 */
    public static boolean carriesAll(Entity turret) {
        return turret instanceof AbstractTurretEntity && Live.has(turret, Fx.ALL_CARRY);
    }

    /** 위험한 적보다 가까운 적부터 쏘는지 */
    public static boolean picksNearest(Entity turret) {
        return Live.has(turret, Fx.ODD_TARGET);
    }

    /** 맞은 자리에 남는 강화 효과가 나가는 간격 */
    public static int shotsPerField(Entity shooter, int usual) {
        return Live.has(shooter, Fx.UPGRADED_NIGHT) ? Math.max(1, usual / 2) : usual;
    }

    public static boolean isUpgradedNight(Entity shooter) {
        return Live.has(shooter, Fx.UPGRADED_NIGHT);
    }

    // ── 조합 공격 ──

    public static boolean hasColdCombos(Level level, Vec3 at) {
        Live live = Live.near(level, at);
        return live != null && live.has(Fx.COLD_COMBO);
    }

    /** 몸에 묻은 것이 남아 있는 시간의 배수 */
    public static double markTime(Entity body) {
        return Live.has(body, Fx.LASTING_MARKS) ? 2.0D : 1.0D;
    }

    // ── 사람 ──

    public static boolean isShopClosed(Entity store) {
        return Live.has(store, Fx.CLOSED_SHOP);
    }
}
