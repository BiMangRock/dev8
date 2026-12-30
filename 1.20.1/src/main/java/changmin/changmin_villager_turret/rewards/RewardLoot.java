package changmin.changmin_villager_turret.rewards;

import net.minecraft.util.RandomSource;
import changmin.changmin_villager_turret.banners.BannerItem;
import changmin.changmin_villager_turret.banners.BannerKind;
import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 설정에 적힌 보상 글("이름 개수 무게")을 물건으로 바꿉니다. */
public final class RewardLoot {

    private static final Logger LOGGER = LogUtils.getLogger();
    /** 조각상 8개 가운데 하나 */
    private static final String ANY_STATUE = "statue";
    /** 보상 배너 9종 가운데 하나 */
    private static final String ANY_BANNER = "banner";

    /** 같은 줄은 한 번만 알립니다. 아직 게임에 없는 물건도 여기로 옵니다. */
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    private record Entry(String name, int count, int weight) {}

    private RewardLoot() {}

    /**
     * 상자의 칸들. 넷째 칸이 있으면 셋째처럼 드문 보상입니다.
     *
     * @param luck 첫째, 둘째 칸의 평범한 보상이 셋째 칸의 드문 보상으로 바뀔 확률(0~1)
     */
    static List<ItemStack> roll(ChestTier tier, int count, double multiplier, double luck, RandomSource random) {
        List<ItemStack> gifts = new ArrayList<>();
        for (String common : List.of(RewardsConfig.first(tier), RewardsConfig.second(tier))) {
            gifts.add(random.nextDouble() < luck ? pick(RewardsConfig.third(tier), random) : scaled(common, multiplier, random));
        }
        while (gifts.size() < count) gifts.add(pick(RewardsConfig.third(tier), random));
        return gifts;
    }

    /** 목록에서 무게대로 하나 */
    static ItemStack pick(List<? extends String> lines, RandomSource random) {
        List<Entry> entries = new ArrayList<>();
        int total = 0;
        for (String line : lines) {
            Entry entry = parse(line);
            if (entry == null || entry.weight() <= 0) continue;
            entries.add(entry);
            total += entry.weight();
        }
        if (total <= 0) return new ItemStack(Items.EMERALD, 8); // 설정이 비어 있어도 빈 칸은 주지 않음
        int roll = random.nextInt(total);
        for (Entry entry : entries) {
            roll -= entry.weight();
            if (roll < 0) return stack(entry, entry.count(), random);
        }
        throw new IllegalStateException("무게의 합이 맞지 않습니다: " + lines);
    }

    private static ItemStack scaled(String line, double multiplier, RandomSource random) {
        Entry entry = parse(line);
        if (entry == null) return new ItemStack(Items.EMERALD, 8);
        return stack(entry, randomRound(entry.count() * multiplier, random), random);
    }

    /** 2.3이면 70%는 2, 30%는 3 */
    public static int randomRound(double value, RandomSource random) {
        int whole = Mth.floor(value);
        return random.nextDouble() < value - whole ? whole + 1 : whole;
    }

    @Nullable
    private static Entry parse(String line) {
        String[] parts = line.trim().split("\\s+");
        try {
            Entry entry = new Entry(parts[0], parts.length > 1 ? Integer.parseInt(parts[1]) : 1, parts.length > 2 ? Integer.parseInt(parts[2]) : 1);
            if (entry.count() > 0 && (entry.name().equals(ANY_STATUE) || entry.name().equals(ANY_BANNER) || item(entry.name()) != null)) return entry;
        } catch (NumberFormatException e) {
            // 아래에서 함께 알림
        }
        if (WARNED.add(line)) LOGGER.warn("보상 설정을 읽을 수 없어 건너뜁니다: \"{}\"", line);
        return null;
    }

    private static ItemStack stack(Entry entry, int count, RandomSource random) {
        if (entry.name().equals(ANY_BANNER)) {
            BannerKind[] banners = BannerKind.values();
            return BannerItem.stackOf(banners[random.nextInt(banners.length)], count);
        }
        StatueKind[] kinds = StatueKind.values();
        Item item = entry.name().equals(ANY_STATUE) ? kinds[random.nextInt(kinds.length)].item() : item(entry.name());
        return new ItemStack(item, Mth.clamp(count, 1, item.getMaxStackSize()));
    }

    @Nullable
    private static Item item(String name) {
        ResourceLocation id = ResourceLocation.tryParse(name.contains(":") ? name : changmin_villager_turret.MODID + ":" + name);
        return id != null && ForgeRegistries.ITEMS.containsKey(id) ? ForgeRegistries.ITEMS.getValue(id) : null;
    }

    /** 아직 모으지 못한 조각상 하나. 다 모았으면 아무거나 하나 */
    public static ItemStack newStatue(ServerPlayer player) {
        RewardProgress progress = RewardProgress.get(player.serverLevel());
        List<StatueKind> kinds = new ArrayList<>(List.of(StatueKind.values()));
        if (!kinds.stream().allMatch(kind -> progress.hasCollected(player.getUUID(), kind))) kinds.removeIf(kind -> progress.hasCollected(player.getUUID(), kind));
        return new ItemStack(kinds.get(player.getRandom().nextInt(kinds.size())).item());
    }

    /** 인벤토리에 넣고, 자리가 없으면 발밑에 떨어뜨립니다. */
    public static void give(ServerPlayer player, ItemStack stack) {
        if (stack.isEmpty()) return;
        ItemStack copy = stack.copy();
        if (!player.getInventory().add(copy) || !copy.isEmpty()) player.drop(copy, false);
    }
}
