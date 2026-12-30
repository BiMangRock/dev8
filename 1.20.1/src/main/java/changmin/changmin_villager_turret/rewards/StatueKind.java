package changmin.changmin_villager_turret.rewards;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/** 세워 두면 효과가 있는 조각상 8개. 순서는 저장에 쓰이니 바꾸지 않습니다. */
public enum StatueKind {
    /** 웨이브가 끝나면 터렛 체력 회복 */
    GOLDEN_APPLE("statue_golden_apple"),
    /** 터렛 하나가 쓰러질 때 웨이브마다 한 번 버팀 */
    DIAMOND_HEART("statue_diamond_heart"),
    /** 웨이브가 시작될 때 깨어나 잠깐 함께 싸움 */
    SLEEPING_GOLEM("statue_sleeping_golem"),
    /** 보스에게 주는 피해 증가 */
    BOSS_HELMET("statue_boss_helmet"),
    /** 근처 터렛 공격력 증가 */
    LEGEND_SWORD("statue_legend_sword"),
    /** 가까이 온 적을 가끔 터뜨려 밀어냄 */
    CREEPER("statue_creeper"),
    /** 터렛이 받는 치유 증가 (황금 천사상) */
    GOLDEN_TOTEM("statue_golden_totem"),
    /** 상인이 희귀 물건을 더 자주 가져옴 */
    MERCHANT_BUST("statue_merchant_bust");

    private final String id;

    StatueKind(String id) {
        this.id = id;
    }

    public String id() {
        return this.id;
    }

    public Item item() {
        return RewardsModule.STATUES.get(this).get().asItem();
    }

    @Nullable
    public static StatueKind of(ItemStack stack) {
        return stack.getItem() instanceof PropBlockItem item && item.getBlock() instanceof StatueBlock statue ? statue.kind() : null;
    }
}
