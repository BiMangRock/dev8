package changmin.changmin_villager_turret.roulette.reward;

import changmin.changmin_villager_turret.roulette.Fx;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;

import java.util.List;
import java.util.Map;

/**
 * 웨이브를 깨고 받을 것 하나. 얼마나 잡았는지는 싸움이 끝날 때 적어 둡니다.
 *
 * @param amount 겹친 수. 악마에게 맡겼다가 받으면 1.5배씩 커집니다.
 * @param tally  종류마다 다른 수: 잡은 수, 별의 수, 고기의 수
 */
record Gift(Fx fx, int grade, double amount, int tally) {

    /** 모델이 따로 있는 것. 나머지는 받을 물건을 그대로 보여 줍니다. */
    private static final Map<Fx, String> MODELS = Map.ofEntries(
            Map.entry(Fx.MORE_XP, "xp_orbs"), Map.entry(Fx.KILL_COUNT, "kill_abacus"), Map.entry(Fx.REGULAR_STAMP, "stamp_card"), Map.entry(Fx.REDRAW, "redraw_chest"),
            Map.entry(Fx.ONE_OF_FOUR, "four_tray"), Map.entry(Fx.TREASURE_PICNIC, "picnic_basket"), Map.entry(Fx.MARKET_INVITE, "market_invite"),
            Map.entry(Fx.STATUE_PROMISE, "veiled_statue"), Map.entry(Fx.FAT_POCKET, "emerald_pouch"), Map.entry(Fx.PRICEY_MEAT, "pricey_meat"),
            Map.entry(Fx.STAR_PRICE, "star_price"), Map.entry(Fx.DEVIL_INTEREST, "devil_bank"), Map.entry(Fx.ON_CREDIT, "credit_ledger"),
            Map.entry(Fx.XP_BOTTLES, "xp_crate"), Map.entry(Fx.LATE_GRADUATION, "grad_cap"), Map.entry(Fx.EVEN_SHARE, "xp_pie"), Map.entry(Fx.TOKEN_SET, "token_case"),
            Map.entry(Fx.ALL_STEP_UP, "rank_up"), Map.entry(Fx.LIKE_NEW, "mended_gear"), Map.entry(Fx.DIAMOND_PAIR, "diamond_set"), Map.entry(Fx.BOW_AND_SWORD, "bow_and_sword"),
            Map.entry(Fx.UNDYING_TOTEM, "undying_totem"), Map.entry(Fx.NETHERITE_PAIR, "netherite_ingots"), Map.entry(Fx.DEVIL_GEAR, "devil_gear"),
            Map.entry(Fx.SKY_WINGS, "sky_wings"), Map.entry(Fx.OLD_BOOK, "old_book"), Map.entry(Fx.THREE_BOOKS, "three_books"), Map.entry(Fx.ENCHANT_UP, "enchant_up"),
            Map.entry(Fx.TRANSCRIBE, "transcribe"), Map.entry(Fx.FILL_GAP, "gap_shelf"), Map.entry(Fx.TOP_BOOK, "tome_five"), Map.entry(Fx.DEVIL_LIBRARY, "devil_library"),
            Map.entry(Fx.POTION_SET, "potion_rack"));

    /** 받을 물건을 그대로 보여 주는 것이면 null */
    String model() {
        return MODELS.get(this.fx);
    }

    /** 웨이브가 끝날 때 떨어진 보상 상자에 이미 넣은 것. 맡길 수 없습니다. */
    boolean isInChest() {
        return this.fx == Fx.REDRAW || this.fx == Fx.ONE_OF_FOUR || this.fx == Fx.BETTER_CHEST || this.fx == Fx.PICK_ANOTHER;
    }

    Gift times(double multiplier) {
        return new Gift(this.fx, this.grade, this.amount * multiplier, this.tally);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Fx", this.fx.id());
        tag.putInt("Grade", this.grade);
        tag.putDouble("Amount", this.amount);
        tag.putInt("Tally", this.tally);
        return tag;
    }

    static ListTag save(List<Gift> gifts) {
        ListTag list = new ListTag();
        gifts.forEach(gift -> list.add(gift.save()));
        return list;
    }

    static List<Gift> load(ListTag list) {
        return list.stream().map(CompoundTag.class::cast).map(tag -> new Gift(Fx.byName(tag.getString("Fx")), tag.getInt("Grade"), tag.getDouble("Amount"), tag.getInt("Tally"))).toList();
    }
}
