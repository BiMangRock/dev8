package changmin.changmin_villager_turret.roulette.reward;

import changmin.changmin_villager_turret.util.Shuffle;
import net.minecraft.util.RandomSource;
import changmin.changmin_villager_turret.roulette.Records;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/** 악마가 주는 마법부여 책 */
final class Books {

    private static final int PICKED_LEVEL = 3;
    /** 고르는 창의 칸 수 */
    private static final int MOST = 84;

    private Books() {}

    /** 저주와, 상인도 팔지 않는 것은 뺍니다. */
    private static List<Enchantment> all() {
        return ForgeRegistries.ENCHANTMENTS.getValues().stream().filter(enchantment -> !enchantment.isCurse() && enchantment.isAllowedOnBooks()
                && (enchantment.isTradeable() || enchantment.isDiscoverable())).toList();
    }

    static ItemStack book(Enchantment enchantment, int level) {
        return EnchantedBookItem.createForEnchantment(new EnchantmentInstance(enchantment, level));
    }

    static ItemStack random(RandomSource random, int level) {
        Enchantment enchantment = any(all(), random);
        return book(enchantment, Math.min(level, enchantment.getMaxLevel()));
    }

    /** 레벨이 있는 마법부여 가운데 하나의 가장 높은 레벨 */
    static ItemStack top(RandomSource random) {
        Enchantment enchantment = any(all().stream().filter(one -> one.getMaxLevel() >= 3).toList(), random);
        return book(enchantment, enchantment.getMaxLevel());
    }

    /** 서로 다른 책 셋 */
    static List<ItemStack> three(RandomSource random) {
        List<Enchantment> list = new ArrayList<>(all());
        Shuffle.shuffle(list, random);
        return list.stream().limit(3).map(enchantment -> book(enchantment, 1 + random.nextInt(enchantment.getMaxLevel()))).toList();
    }

    static List<ItemStack> library() {
        return all().stream().sorted(Comparator.comparing(enchantment -> ForgeRegistries.ENCHANTMENTS.getKey(enchantment).toString())).limit(MOST)
                .map(enchantment -> book(enchantment, Math.min(PICKED_LEVEL, enchantment.getMaxLevel()))).toList();
    }

    /** 악마에게서 아직 못 받은 것 */
    static ItemStack missing(ServerPlayer player) {
        Records records = Records.get(player.serverLevel());
        List<Enchantment> left = all().stream().filter(enchantment -> !records.hasBook(player.getUUID(), ForgeRegistries.ENCHANTMENTS.getKey(enchantment).toString())).toList();
        Enchantment enchantment = any(left.isEmpty() ? all() : left, player.getRandom());
        return book(enchantment, 1 + player.getRandom().nextInt(enchantment.getMaxLevel()));
    }

    static void remember(ServerPlayer player, ItemStack book) {
        EnchantmentHelper.getEnchantments(book).keySet().forEach(enchantment -> Records.get(player.serverLevel()).addBook(player.getUUID(), ForgeRegistries.ENCHANTMENTS.getKey(enchantment).toString()));
    }

    /** 손에 든 것부터, 마법부여가 붙은 장비를 찾습니다. */
    private static List<ItemStack> gear(ServerPlayer player) {
        List<ItemStack> gear = new ArrayList<>(List.of(player.getMainHandItem(), player.getOffhandItem()));
        player.getArmorSlots().forEach(gear::add);
        IntStream.range(0, 9).mapToObj(player.getInventory()::getItem).forEach(gear::add);
        gear.removeIf(stack -> !stack.isEnchanted());
        return gear;
    }

    /** 장비의 마법부여 하나를 1레벨 올립니다. 올릴 것이 없으면 빈 물건 */
    static ItemStack upgrade(ServerPlayer player) {
        for (ItemStack stack : gear(player)) {
            Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(stack);
            List<Enchantment> low = enchantments.keySet().stream().filter(enchantment -> enchantments.get(enchantment) < enchantment.getMaxLevel()).toList();
            if (low.isEmpty()) continue;
            enchantments.merge(any(low, player.getRandom()), 1, Integer::sum);
            EnchantmentHelper.setEnchantments(enchantments, stack);
            return stack;
        }
        return ItemStack.EMPTY;
    }

    /** 장비의 마법부여 하나를 책으로 베낍니다. 베낄 것이 없으면 빈 물건 */
    static ItemStack copy(ServerPlayer player) {
        List<ItemStack> gear = gear(player);
        if (gear.isEmpty()) return ItemStack.EMPTY;
        Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(gear.get(0));
        Enchantment enchantment = any(List.copyOf(enchantments.keySet()), player.getRandom());
        return book(enchantment, enchantments.get(enchantment));
    }

    static <T> T any(List<T> list, RandomSource random) {
        return list.get(random.nextInt(list.size()));
    }
}
