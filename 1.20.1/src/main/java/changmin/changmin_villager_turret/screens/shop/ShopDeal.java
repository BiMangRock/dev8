package changmin.changmin_villager_turret.screens.shop;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * 수량이 정해진 물건 하나 (특가와 희귀 장터).
 *
 * @param index       종류별 번호. EGG는 터렛, TOKEN은 (토큰 줄 * 2 + 단계), BARTER는 거래 번호
 * @param price       EGG에서 몇 번째 값에 붙은 특가인지
 * @param name        RARE의 언어 키 이름
 * @param normalCount 특가가 아닐 때 받는 개수
 * @param normalCost  특가가 아닐 때 내는 개수
 */
public record ShopDeal(Kind kind, int index, int price, String name, ItemStack result, int normalCount, ItemStack cost, int normalCost, int left) {

    public enum Kind { EGG, TOKEN, BARTER, RARE }

    public boolean is(Kind kind, int index) {
        return this.kind == kind && this.index == index && this.left > 0;
    }

    ShopDeal sold(int amount) {
        return new ShopDeal(this.kind, this.index, this.price, this.name, this.result, this.normalCount, this.cost, this.normalCost, this.left - amount);
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Kind", this.kind.name());
        tag.putInt("Index", this.index);
        tag.putInt("Price", this.price);
        tag.putString("Name", this.name);
        tag.put("Result", this.result.save(new CompoundTag()));
        tag.putInt("NormalCount", this.normalCount);
        tag.put("Cost", this.cost.save(new CompoundTag()));
        tag.putInt("NormalCost", this.normalCost);
        tag.putInt("Left", this.left);
        return tag;
    }

    static ShopDeal load(CompoundTag tag) {
        return new ShopDeal(Kind.valueOf(tag.getString("Kind")), tag.getInt("Index"), tag.getInt("Price"), tag.getString("Name"),
                ItemStack.of(tag.getCompound("Result")), tag.getInt("NormalCount"), ItemStack.of(tag.getCompound("Cost")), tag.getInt("NormalCost"), tag.getInt("Left"));
    }
}
