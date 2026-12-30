package changmin.changmin_villager_turret.rewards.client;

import changmin.changmin_villager_turret.rewards.RewardChestEntity;
import changmin.changmin_villager_turret.rewards.RewardsConfig;
import changmin.changmin_villager_turret.rewards.RewardsModule;
import changmin.changmin_villager_turret.rewards.RewardsNetwork;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** 보상 상자 창. 상자가 위에서 보이도록 화면 아래쪽에 뜹니다. */
class RewardChestScreen extends Screen {

    private static final String KEY = "changmin_villager_turret.rewards.chest.";
    private static final int WIDTH = 248;
    private static final int CARDS_WIDTH = 234;
    private static final int CARD_GAP = 3;
    private static final int CARD_HEIGHT = 82;
    private static final int CLOSED_HEIGHT = 74;
    private static final int OPEN_HEIGHT = 142;
    private static final double REACH_SQR = 8.0D * 8.0D;

    private final RewardChestEntity chest;
    private Button open;
    private Button upgrade;
    private Button useKey;
    private Button redraw;

    RewardChestScreen(RewardChestEntity chest) {
        super(chest.getName());
        this.chest = chest;
    }

    private boolean isOpened() {
        return this.chest.state() == RewardChestEntity.State.OPEN;
    }

    private int left() {
        return (this.width - WIDTH) / 2;
    }

    private int top() {
        return this.height - (this.isOpened() ? OPEN_HEIGHT : CLOSED_HEIGHT) - 6;
    }

    private int cardWidth() {
        return (CARDS_WIDTH + CARD_GAP) / this.chest.gifts() - CARD_GAP;
    }

    private int cardLeft(int index) {
        return this.left() + 7 + index * (this.cardWidth() + CARD_GAP);
    }

    private int cardTop() {
        return this.top() + 30;
    }

    @Override
    protected void init() {
        int x = this.left() + 8;
        this.open = this.addRenderableWidget(Button.builder(text("open"), b -> RewardsNetwork.sendChest(this.chest, RewardsNetwork.ChestAction.OPEN, 0))
                .bounds(x, this.height - 6 - 52, WIDTH - 16, 20).build());
        this.upgrade = this.addRenderableWidget(Button.builder(Component.empty(), b -> RewardsNetwork.sendChest(this.chest, RewardsNetwork.ChestAction.UPGRADE, 0))
                .bounds(x, this.height - 6 - 28, WIDTH - 16, 20).build());
        this.useKey = this.addRenderableWidget(Button.builder(Component.empty(), b -> RewardsNetwork.sendChest(this.chest, RewardsNetwork.ChestAction.USE_KEY, 0))
                .bounds(x, this.height - 6 - 26, WIDTH - 16, 20).build());
        this.redraw = this.addRenderableWidget(Button.builder(Component.empty(), b -> RewardsNetwork.sendChest(this.chest, RewardsNetwork.ChestAction.REDRAW, 0))
                .bounds(x + (WIDTH - 16) / 2 + 2, this.height - 6 - 26, (WIDTH - 16) / 2 - 2, 20).build());
        this.refresh();
    }

    @Override
    public void tick() {
        RewardChestEntity.State state = this.chest.state();
        if (!this.chest.isAlive() || state == RewardChestEntity.State.DONE || this.minecraft.player.distanceToSqr(this.chest) > REACH_SQR) {
            this.onClose();
            return;
        }
        this.refresh();
    }

    private void refresh() {
        boolean opened = this.isOpened();
        this.open.visible = !opened;
        this.upgrade.visible = !opened;
        this.useKey.visible = opened;

        this.redraw.visible = opened && this.chest.redrawsLeft() > 0;
        this.redraw.active = this.chest.canRedraw();
        this.redraw.setMessage(text("redraw", this.chest.redrawsLeft()));
        this.useKey.setWidth(this.redraw.visible ? (WIDTH - 16) / 2 - 2 : WIDTH - 16);

        int medals = this.count(RewardsModule.COURAGE_MEDAL.get());
        int cost = RewardsConfig.medalsPerUpgrade();
        this.upgrade.active = this.chest.canUpgrade() && this.has(medals, cost);
        this.upgrade.setMessage(this.chest.tier().isBest() ? text("best") : text("upgrade", cost, medals));

        int keys = this.count(RewardsModule.GOLDEN_KEY.get());
        this.useKey.active = this.chest.canUseKey() && this.has(keys, 1);
        this.useKey.setMessage(this.chest.isKeyUsed() ? text("key_used") : text("use_key", keys));
    }

    private int count(Item item) {
        return this.minecraft.player.getInventory().countItem(item);
    }

    private boolean has(int owned, int needed) {
        return owned >= needed || this.minecraft.player.getAbilities().instabuild;
    }

    private int cardAt(double mouseX, double mouseY) {
        if (!this.isOpened() || mouseY < this.cardTop() || mouseY >= this.cardTop() + CARD_HEIGHT) return -1;
        for (int i = 0; i < this.chest.gifts(); i++) {
            if (mouseX >= this.cardLeft(i) && mouseX < this.cardLeft(i) + this.cardWidth() && !this.chest.isTaken(i)) return i;
        }
        return -1;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int card = this.cardAt(mouseX, mouseY);
        if (button == 0 && card >= 0) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
            RewardsNetwork.sendChest(this.chest, RewardsNetwork.ChestAction.PICK, card);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** 화면을 어둡게 하지 않아서 상자가 열리는 모습이 그대로 보입니다. */
    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        int x = this.left();
        int y = this.top();
        RewardScreens.panel(gui, x, y, WIDTH, this.isOpened() ? OPEN_HEIGHT : CLOSED_HEIGHT);
        this.centered(gui, this.chest.getName(), x + WIDTH / 2, y + 7, RewardScreens.TEXT);

        int hovered = this.cardAt(mouseX, mouseY);
        if (this.isOpened()) {
            this.centered(gui, text("pick", this.chest.picksLeft()), x + WIDTH / 2, y + 18, RewardScreens.TEXT_SOFT);
            for (int i = 0; i < this.chest.gifts(); i++) this.renderCard(gui, i, i == hovered);
        }
        super.render(gui, mouseX, mouseY, partialTick);
        if (hovered >= 0) gui.renderTooltip(this.font, this.chest.gift(hovered), mouseX, mouseY);
    }

    private void renderCard(GuiGraphics gui, int index, boolean hovered) {
        int x = this.cardLeft(index);
        int y = this.cardTop();
        int width = this.cardWidth();
        int center = x + width / 2;
        boolean taken = this.chest.isTaken(index);
        RewardScreens.slot(gui, x, y, width, CARD_HEIGHT, taken ? 0xFF9A9A9A : hovered ? 0xFFFFF3C4 : 0xFFE4E4E4);
        if (taken) {
            this.centered(gui, text("taken"), center, y + CARD_HEIGHT / 2 - 4, 0xFFEDEDED);
            return;
        }
        ItemStack gift = this.chest.gift(index);
        RewardScreens.item(gui, gift, center - 20, y + 4, 2.5F);
        List<FormattedCharSequence> name = this.font.split(gift.getHoverName(), width - 6);
        for (int line = 0; line < Math.min(2, name.size()); line++) {
            FormattedCharSequence row = name.get(line);
            gui.drawString(this.font, row, center - this.font.width(row) / 2.0F, y + 48 + line * 10, RewardScreens.TEXT, false);
        }
        this.centered(gui, text("count", gift.getCount()), center, y + 70, 0xFF2E7D32);
    }

    private void centered(GuiGraphics gui, Component text, int x, int y, int color) {
        gui.drawString(this.font, text.getVisualOrderText(), x - this.font.width(text) / 2.0F, y, color, false);
    }

    private static Component text(String key, Object... args) {
        return Component.translatable(KEY + key, args);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
