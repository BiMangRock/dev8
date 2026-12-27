package changmin.changmin_villager_turret.roulette.client;

import changmin.changmin_villager_turret.roulette.net.OfferBooks;
import changmin.changmin_villager_turret.roulette.net.PickBook;
import changmin.changmin_villager_turret.roulette.net.RouletteNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** 악마가 펼쳐 놓은 마법부여 책 가운데 하나를 고르는 창 */
public class BookScreen extends ContractWindow {

    private final List<ItemStack> books;
    private int chosen = -1;
    private boolean picked;

    private BookScreen(List<ItemStack> books) {
        super(new TranslatableComponent("changmin_villager_turret.roulette.gui.books"));
        this.books = books;
    }

    public static void open(OfferBooks message) {
        Minecraft.getInstance().setScreen(new BookScreen(message.books()));
    }

    private boolean onGo(double mouseX, double mouseY) {
        return inside(mouseX, mouseY, this.left + 156, this.top + 178, 74, 22);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int cell = this.cellAt(mouseX, mouseY);
        if (cell >= 0 && cell < this.books.size()) {
            this.chosen = cell;
            this.click(1.2F);
            return true;
        }
        if (this.onGo(mouseX, mouseY) && this.chosen >= 0) {
            this.picked = true;
            this.click(0.8F);
            RouletteNetwork.sendToServer(new PickBook(this.chosen));
            this.onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** 고르지 않고 닫으면 악마가 아무거나 하나 줍니다. */
    @Override
    public void removed() {
        if (!this.picked) RouletteNetwork.sendToServer(new PickBook(-1));
        super.removed();
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        this.background(pose);
        this.center(pose, this.title.getString(), this.left + 124, this.top + 11, CREAM, SHADE);
        this.text(pose, tr("books_desc"), this.left + 20, this.top + 28, INK);
        for (int i = 0; i < COLUMNS * ROWS; i++) part(pose, i < this.books.size() ? Part.NEXT : Part.LOCKED, this.cellX(i), this.cellY(i), i < this.books.size() ? 1.0F : 0.35F);
        for (int i = 0; i < this.books.size(); i++) this.itemRenderer.renderAndDecorateItem(this.books.get(i), this.cellX(i), this.cellY(i));
        if (this.chosen >= 0) part(pose, Part.CURSOR, this.cellX(this.chosen) - 2, this.cellY(this.chosen) - 2);
        part(pose, this.chosen < 0 ? Part.BUTTON_OFF : this.onGo(mouseX, mouseY) ? Part.BUTTON_ON : Part.BUTTON, this.left + 156, this.top + 178);
        this.center(pose, tr("take"), this.left + 193, this.top + 185, CREAM, SHADE);
        super.render(pose, mouseX, mouseY, partialTick);
        int cell = this.cellAt(mouseX, mouseY);
        if (cell >= 0 && cell < this.books.size()) this.renderTooltip(pose, this.books.get(cell), mouseX, mouseY);
    }
}
