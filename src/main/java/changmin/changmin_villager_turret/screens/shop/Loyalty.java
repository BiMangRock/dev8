package changmin.changmin_villager_turret.screens.shop;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 단골 카드. 플레이어마다 상점에서 쓴 값을 에메랄드로 쳐서 쌓습니다. 모든 상점 주민이 같은 카드를 봅니다. */
public final class Loyalty extends SavedData {

    /**
     * @param need 이 등급이 되는 데 쓴 에메랄드
     * @param sale 깎아 주는 비율
     */
    public enum Grade {
        WOOD(0, 0.0D), COPPER(100, 0.03D), IRON(400, 0.05D), GOLD(1000, 0.10D), DIAMOND(2500, 0.15D);

        public final int need;
        public final double sale;

        Grade(int need, double sale) {
            this.need = need;
            this.sale = sale;
        }

        public boolean isTop() {
            return this == DIAMOND;
        }

        /** 희귀 장터가 늘 열려 있는지 */
        public boolean opensRare() {
            return this == DIAMOND;
        }

        /** 다음 등급. 가장 높은 등급이면 자기 자신 */
        public Grade next() {
            return values()[Math.min(this.ordinal() + 1, values().length - 1)];
        }

        /** @param spent 쓴 에메랄드 * {@link #UNIT} */
        public static Grade of(long spent) {
            Grade grade = WOOD;
            for (Grade each : values()) if (spent >= (long) each.need * UNIT) grade = each;
            return grade;
        }
    }

    /** 소수점까지 쌓으려고 에메랄드 하나를 이만큼으로 셉니다. */
    public static final int UNIT = 100;

    private final Map<UUID, Long> spent = new HashMap<>();

    public static Loyalty get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(Loyalty::load, Loyalty::new, changmin_villager_turret.MODID + "_loyalty");
    }

    public long spent(UUID player) {
        return this.spent.getOrDefault(player, 0L);
    }

    public Grade grade(UUID player) {
        return Grade.of(spent(player));
    }

    /** @return 등급이 올랐으면 true */
    public boolean add(UUID player, List<ItemStack> cost, int times) {
        long worth = cost.stream().mapToLong(stack -> (long) worth(stack.getItem()) * stack.getCount()).sum() * times;
        if (worth == 0L) return false;
        Grade before = grade(player);
        set(player, spent(player) + worth);
        return grade(player) != before;
    }

    public void set(UUID player, long spent) {
        this.spent.put(player, spent);
        this.setDirty();
    }

    /** 상점에서 내는 재료 하나의 값. 경험치 병, 썩은 살점, 토큰은 쌓이지 않습니다. */
    private static int worth(Item item) {
        if (item == Items.EMERALD || item == Items.GOLD_INGOT || item == Items.AMETHYST_BLOCK) return UNIT;
        if (item == Items.EMERALD_BLOCK || item == Items.GOLD_BLOCK) return 9 * UNIT;
        if (item == ModItems.CONDENSED_EMERALD.get()) return 81 * UNIT;
        if (item == Items.DIAMOND) return 4 * UNIT;
        if (item == Items.IRON_BLOCK) return 225;
        return item == Items.COBBLESTONE ? 6 : 0;
    }

    // ── 저장 ──

    @Override
    public CompoundTag save(CompoundTag tag) {
        this.spent.forEach((player, value) -> tag.putLong(player.toString(), value));
        return tag;
    }

    private static Loyalty load(CompoundTag tag) {
        Loyalty loyalty = new Loyalty();
        tag.getAllKeys().forEach(player -> loyalty.spent.put(UUID.fromString(player), tag.getLong(player)));
        return loyalty;
    }
}
