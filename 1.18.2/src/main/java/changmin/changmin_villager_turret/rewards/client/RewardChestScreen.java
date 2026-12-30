package changmin.changmin_villager_turret.rewards.client;

import changmin.changmin_villager_turret.rewards.RewardChestEntity;
import changmin.changmin_villager_turret.rewards.RewardsConfig;
import changmin.changmin_villager_turret.rewards.RewardsModule;
import changmin.changmin_villager_turret.rewards.RewardsNetwork;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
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
        this.open = this.addRenderableWidget(new Button(x, this.height - 6 - 52, WIDTH - 16, 20, text("open"),
                b -> RewardsNetwork.sendChest(this.chest, RewardsNetwork.ChestAction.OPEN, 0)));
        this.upgrade = this.addRenderableWidget(new Button(x, this.height - 6 - 28, WIDTH - 16, 20, TextComponent.EMPTY,
                b -> RewardsNetwork.sendChest(this.chest, RewardsNetwork.ChestAction.UPGRADE, 0)));
        this.useKey = this.addRenderableWidget(new Button(x, this.height - 6 - 26, WIDTH - 16, 20, TextComponent.EMPTY,
                b -> RewardsNetwork.sendChest(this.chest, RewardsNetwork.ChestAction.USE_KEY, 0)));
        this.redraw = this.addRenderableWidget(new Button(x + (WIDTH - 16) / 2 + 2, this.height - 6 - 26, (WIDTH - 16) / 2 - 2, 20, TextComponent.EMPTY,
                b -> RewardsNetwork.sendChest(this.chest, RewardsNetwork.ChestAction.REDRAW, 0)));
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
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        int x = this.left();
        int y = this.top();
        RewardScreens.panel(pose, x, y, WIDTH, this.isOpened() ? OPEN_HEIGHT : CLOSED_HEIGHT);
        this.centered(pose, this.chest.getName(), x + WIDTH / 2, y + 7, RewardScreens.TEXT);

        int hovered = this.cardAt(mouseX, mouseY);
        if (this.isOpened()) {
            this.centered(pose, text("pick", this.chest.picksLeft()), x + WIDTH / 2, y + 18, RewardScreens.TEXT_SOFT);
            for (int i = 0; i < this.chest.gifts(); i++) this.renderCard(pose, i, i == hovered);
        }
        super.render(pose, mouseX, mouseY, partialTick);
        if (hovered >= 0) this.renderTooltip(pose, this.chest.gift(hovered), mouseX, mouseY);
    }

    private void renderCard(PoseStack pose, int index, boolean hovered) {
        int x = this.cardLeft(index);
        int y = this.cardTop();
        int width = this.cardWidth();
        int center = x + width / 2;
        boolean taken = this.chest.isTaken(index);
        RewardScreens.slot(pose, x, y, width, CARD_HEIGHT, taken ? 0xFF9A9A9A : hovered ? 0xFFFFF3C4 : 0xFFE4E4E4);
        if (taken) {
            this.centered(pose, text("taken"), center, y + CARD_HEIGHT / 2 - 4, 0xFFEDEDED);
            return;
        }
        ItemStack gift = this.chest.gift(index);
        RewardScreens.item(gift, center - 20, y + 4, 2.5F);
        List<FormattedCharSequence> name = this.font.split(gift.getHoverName(), width - 6);
        for (int line = 0; line < Math.min(2, name.size()); line++) {
            FormattedCharSequence row = name.get(line);
            this.font.draw(pose, row, center - this.font.width(row) / 2.0F, y + 48 + line * 10, RewardScreens.TEXT);
        }
        this.centered(pose, text("count", gift.getCount()), center, y + 70, 0xFF2E7D32);
    }

    private void centered(PoseStack pose, Component text, int x, int y, int color) {
        this.font.draw(pose, text, x - this.font.width(text) / 2.0F, y, color);
    }

    private static Component text(String key, Object... args) {
        return new TranslatableComponent(KEY + key, args);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
