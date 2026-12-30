package changmin.changmin_villager_turret.screens.menu;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 전용 창 공통. 칸은 보이지 않지만, 사고 난 뒤 가방 내용이 화면으로 전해지도록 넣어 둡니다. */
public abstract class WindowMenu extends AbstractContainerMenu {

    protected final Player player;

    protected WindowMenu(MenuType<?> type, int id, Inventory inventory) {
        super(type, id);
        this.player = inventory.player;
        for (int i = 0; i < 36; i++) this.addSlot(new HiddenSlot(inventory, i));
        this.addSlot(new HiddenSlot(inventory, Inventory.SLOT_OFFHAND));
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    private static final class HiddenSlot extends Slot {

        private HiddenSlot(Inventory inventory, int index) {
            super(inventory, index, -10000, -10000);
        }

        @Override public boolean isActive() { return false; }
        @Override public boolean mayPickup(Player player) { return false; }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
    }
}
