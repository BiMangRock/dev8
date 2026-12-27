package changmin.changmin_villager_turret.rewards.client;

import changmin.changmin_villager_turret.rewards.RewardsConfig;
import changmin.changmin_villager_turret.rewards.RewardsModule;
import changmin.changmin_villager_turret.rewards.RewardsNetwork;
import changmin.changmin_villager_turret.rewards.StatueKind;
import changmin.changmin_villager_turret.rewards.StatueTrades;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.EnumMap;
import java.util.Map;

/** 상인과 조각상 바꾸기. 어떤 조각상을 내는지 미리 보여 줍니다. */
class StatueTradeScreen extends Screen {

    private static final String KEY = "changmin_villager_turret.rewards.trade.";
    private static final int WIDTH = 236;
    private static final int HEIGHT = 158;
    private static final int ROW = 30;
    private static final int BUTTON_WIDTH = 56;
    private static final double REACH_SQR = 8.0D * 8.0D;

    private final Entity merchant;
    private final Map<StatueTrades.Offer, Button> buttons = new EnumMap<>(StatueTrades.Offer.class);
    private StatueKind wanted = StatueKind.GOLDEN_APPLE;

    StatueTradeScreen(Entity merchant) {
        super(text("title"));
        this.merchant = merchant;
    }

    private int left() { return (this.width - WIDTH) / 2; }
    private int top() { return (this.height - HEIGHT) / 2; }
    private int rowTop(StatueTrades.Offer offer) { return this.top() + 22 + offer.ordinal() * ROW; }
    private int kindLeft(StatueKind kind) { return this.left() + 20 + kind.ordinal() * 25; }
    private int kindsTop() { return this.top() + 126; }

    @Override
    protected void init() {
        this.buttons.clear();
        for (StatueTrades.Offer offer : StatueTrades.Offer.values()) {
            this.buttons.put(offer, this.addRenderableWidget(new Button(this.left() + WIDTH - BUTTON_WIDTH - 8, this.rowTop(offer) + 3, BUTTON_WIDTH, 20,
                    text("swap"), b -> RewardsNetwork.sendTrade(this.merchant, offer, this.wanted))));
        }
        this.tick();
    }

    @Override
    public void tick() {
        if (!this.merchant.isAlive() || this.minecraft.player.distanceToSqr(this.merchant) > REACH_SQR) {
            this.onClose();
            return;
        }
        this.buttons.forEach((offer, button) -> button.active = !this.payment(offer).isEmpty());
    }

    private Map<StatueKind, Integer> payment(StatueTrades.Offer offer) {
        return StatueTrades.payment(this.minecraft.player.getInventory(), offer.cost);
    }

    private ItemStack result(StatueTrades.Offer offer) {
        return switch (offer) {
            case EMERALDS -> new ItemStack(Items.EMERALD, RewardsConfig.tradeEmeralds());
            case STATUE -> new ItemStack(this.wanted.item());
            case TICKET -> new ItemStack(System.currentTimeMillis() / 1500 % 2 == 0 ? RewardsModule.HERO_TICKET_HEALER.get() : RewardsModule.HERO_TICKET_GODDESS.get());
        };
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(pose);
        int x = this.left();
        RewardScreens.panel(pose, x, this.top(), WIDTH, HEIGHT);
        this.font.draw(pose, this.title, x + (WIDTH - this.font.width(this.title)) / 2.0F, this.top() + 8, RewardScreens.TEXT);

        ItemStack pointed = ItemStack.EMPTY;
        for (StatueTrades.Offer offer : StatueTrades.Offer.values()) {
            int y = this.rowTop(offer);
            RewardScreens.slot(pose, x + 7, y, WIDTH - 14, ROW - 3, 0xFFDCDCDC);
            Map<StatueKind, Integer> pay = this.payment(offer);
            int itemX = x + 12;
            if (pay.isEmpty()) {
                this.font.draw(pose, text("need", offer.cost), itemX, y + 9, 0xFF9C2B2B);
            }
            for (Map.Entry<StatueKind, Integer> entry : pay.entrySet()) {
                ItemStack stack = new ItemStack(entry.getKey().item(), entry.getValue());
                if (this.draw(stack, itemX, y + 5, mouseX, mouseY)) pointed = stack;
                itemX += 17;
            }
            this.font.draw(pose, "→", x + 106, y + 9, RewardScreens.TEXT);
            ItemStack result = this.result(offer);
            if (this.draw(result, x + 124, y + 5, mouseX, mouseY)) pointed = result;
        }

        this.font.draw(pose, text("wanted"), x + 8, this.kindsTop() - 12, RewardScreens.TEXT_SOFT);
        for (StatueKind kind : StatueKind.values()) {
            int kindX = this.kindLeft(kind);
            RewardScreens.slot(pose, kindX, this.kindsTop(), 22, 22, kind == this.wanted ? 0xFFFFE08A : 0xFFDCDCDC);
            ItemStack stack = new ItemStack(kind.item());
            if (this.draw(stack, kindX + 3, this.kindsTop() + 3, mouseX, mouseY)) pointed = stack;
        }
        super.render(pose, mouseX, mouseY, partialTick);
        if (!pointed.isEmpty()) this.renderTooltip(pose, pointed, mouseX, mouseY);
    }

    /** 마우스가 올라가 있으면 true */
    private boolean draw(ItemStack stack, int x, int y, int mouseX, int mouseY) {
        this.itemRenderer.renderAndDecorateFakeItem(stack, x, y);
        this.itemRenderer.renderGuiItemDecorations(this.font, stack, x, y);
        return mouseX >= x && mouseX < x + 16 && mouseY >= y && mouseY < y + 16;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (StatueKind kind : StatueKind.values()) {
            int x = this.kindLeft(kind);
            if (button == 0 && mouseX >= x && mouseX < x + 22 && mouseY >= this.kindsTop() && mouseY < this.kindsTop() + 22) {
                this.wanted = kind;
                this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static Component text(String key, Object... args) {
        return new TranslatableComponent(KEY + key, args);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
