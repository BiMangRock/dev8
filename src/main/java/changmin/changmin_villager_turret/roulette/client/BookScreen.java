package changmin.changmin_villager_turret.roulette.client;

import changmin.changmin_villager_turret.roulette.net.OfferBooks;
import changmin.changmin_villager_turret.roulette.net.PickBook;
import changmin.changmin_villager_turret.roulette.net.RouletteNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.List;

/** 악마가 펼쳐 놓은 마법부여 책 가운데 하나를 고르는 창 */
public class BookScreen extends ContractWindow {

    /** 이만큼까지는 크게 한 줄씩 펼쳐 놓습니다. */
    private static final int WIDE = 4;
    private static final int WIDE_WIDTH = 199;
    private static final int WIDE_HEIGHT = 116;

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
        int cell = this.bookAt(mouseX, mouseY);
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
        this.text(pose, tr("books_desc"), this.left + 20, this.top + 28, INK);
        if (this.isWide()) this.rows(pose, mouseX, mouseY);
        else this.grid(pose);
        if (this.chosen >= 0) this.detail(pose, this.books.get(this.chosen));
        part(pose, this.chosen < 0 ? Part.BUTTON_OFF : this.onGo(mouseX, mouseY) ? Part.BUTTON_ON : Part.BUTTON, this.left + 156, this.top + 178);
        this.center(pose, tr("take"), this.left + 193, this.top + 185, CREAM, SHADE);
        super.render(pose, mouseX, mouseY, partialTick);
        int cell = this.bookAt(mouseX, mouseY);
        if (cell >= 0 && cell < this.books.size()) this.renderTooltip(pose, this.books.get(cell), mouseX, mouseY);
    }

    private boolean isWide() {
        return this.books.size() <= WIDE;
    }

    private int rowHeight() {
        return WIDE_HEIGHT / this.books.size();
    }

    private int bookAt(double mouseX, double mouseY) {
        if (!this.isWide()) return this.cellAt(mouseX, mouseY);
        for (int i = 0; i < this.books.size(); i++) if (inside(mouseX, mouseY, this.cellX(0), this.cellY(0) + i * this.rowHeight(), WIDE_WIDTH + 4, this.rowHeight() - 2)) return i;
        return -1;
    }

    private void grid(PoseStack pose) {
        for (int i = 0; i < COLUMNS * ROWS; i++) part(pose, i < this.books.size() ? Part.NEXT : Part.LOCKED, this.cellX(i), this.cellY(i), i < this.books.size() ? 1.0F : 0.35F);
        for (int i = 0; i < this.books.size(); i++) this.itemRenderer.renderAndDecorateItem(this.books.get(i), this.cellX(i), this.cellY(i));
        if (this.chosen >= 0) part(pose, Part.CURSOR, this.cellX(this.chosen) - 2, this.cellY(this.chosen) - 2);
    }

    /** 몇 권 안 될 때: 책 그림과 이름을 크게 한 줄씩 */
    private void rows(PoseStack pose, int mouseX, int mouseY) {
        int height = this.rowHeight() - 2;
        for (int i = 0; i < this.books.size(); i++) {
            int x = this.cellX(0);
            int y = this.cellY(0) + i * this.rowHeight();
            boolean lit = i == this.chosen || i == this.bookAt(mouseX, mouseY);
            fill(pose, x, y, x + WIDE_WIDTH + 4, y + height, i == this.chosen ? 0xFF8C5A12 : 0xFF4A2A1C);
            fill(pose, x + 1, y + 1, x + WIDE_WIDTH + 3, y + height - 1, i == this.chosen ? 0xFFFFDC62 : lit ? 0xFFE8C98C : 0xFFB98A5E);
            fill(pose, x + 2, y + 2, x + WIDE_WIDTH + 2, y + height - 1, i == this.chosen ? 0xFFFFF3D4 : lit ? 0xFFF3DFB4 : 0xFFE6CB9A);
            this.itemRenderer.renderAndDecorateItem(this.books.get(i), x + 9, y + (height - 16) / 2);
            List<String> names = names(this.books.get(i));
            int shown = Math.min(names.size(), height / 10);
            for (int line = 0; line < shown; line++) this.text(pose, names.get(line), x + 34, y + (height - shown * 10) / 2 + 1 + line * 10, INK);
        }
    }

    /** 왼쪽 아래 칸에 고른 책의 이름. 길면 작게 적습니다. */
    private void detail(PoseStack pose, ItemStack book) {
        List<String> names = names(book);
        int shown = Math.min(names.size(), 2);
        for (int line = 0; line < shown; line++) {
            float scale = Math.min(1.0F, 54.0F / this.font.width(names.get(line)));
            pose.pushPose();
            pose.translate(this.left + 51, this.top + 195 - shown * 5 + line * 10 + 4.0F * (1.0F - scale), 0.0D);
            pose.scale(scale, scale, 1.0F);
            this.center(pose, names.get(line), 0, 0, GOLD, SHADE);
            pose.popPose();
        }
    }

    private static List<String> names(ItemStack book) {
        return EnchantmentHelper.getEnchantments(book).entrySet().stream().map(entry -> entry.getKey().getFullname(entry.getValue()).getString()).toList();
    }
}
