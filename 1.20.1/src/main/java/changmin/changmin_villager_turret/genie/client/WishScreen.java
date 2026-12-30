package changmin.changmin_villager_turret.genie.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.genie.GenieLampEntity;
import changmin.changmin_villager_turret.genie.net.GenieNetwork;
import changmin.changmin_villager_turret.genie.net.OfferWishes;
import changmin.changmin_villager_turret.genie.net.PickWish;
import changmin.changmin_villager_turret.genie.wish.Wish;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/**
 * 소원 고르는 창. 뒤의 지니가 보이도록 화면 아래쪽에 뜨고 게임을 멈추지 않습니다.
 * 닫아도 지니는 기다리고, 지니를 다시 누르면 열립니다. 좌표는 도안의 layout.json과 같습니다.
 */
public class WishScreen extends Screen {

    /** genie_wish_widgets.png 안의 부품 */
    private enum Part {
        CARD_GOOD(3, 4, 94, 154), CARD_GOOD_HOT(3, 164, 94, 154), CARD_BIG(103, 4, 94, 154), CARD_BIG_HOT(103, 164, 94, 154),
        CARD_PRANK(203, 4, 94, 154), CARD_PRANK_HOT(203, 164, 94, 154),
        TAG_COMMON(320, 8, 30, 14), TAG_RARE(320, 26, 30, 14), TAG_JACKPOT(320, 44, 30, 14), TAG_PRANK(320, 62, 30, 14),
        BUTTON(320, 90, 80, 20), BUTTON_HOT(320, 114, 80, 20), BUTTON_PRANK(320, 138, 80, 20), BUTTON_PRANK_HOT(320, 162, 80, 20);

        private final int u;
        private final int v;
        private final int width;
        private final int height;

        Part(int u, int v, int width, int height) {
            this.u = u;
            this.v = v;
            this.width = width;
            this.height = height;
        }

        private static Part card(Wish wish, boolean hot) {
            return switch (wish.grade) {
                case COMMON -> hot ? CARD_GOOD_HOT : CARD_GOOD;
                case RARE, JACKPOT -> hot ? CARD_BIG_HOT : CARD_BIG;
                case PRANK -> hot ? CARD_PRANK_HOT : CARD_PRANK;
            };
        }

        private static Part tag(Wish wish) {
            return switch (wish.grade) {
                case COMMON -> TAG_COMMON;
                case RARE -> TAG_RARE;
                case JACKPOT -> TAG_JACKPOT;
                case PRANK -> TAG_PRANK;
            };
        }

        private static Part button(Wish wish, boolean hot) {
            if (wish.isPrank()) return hot ? BUTTON_PRANK_HOT : BUTTON_PRANK;
            return hot ? BUTTON_HOT : BUTTON;
        }
    }

    private static final ResourceLocation WINDOW = gui("genie_wish");
    private static final ResourceLocation WIDGETS = gui("genie_wish_widgets");
    private static final int WINDOW_WIDTH = 312;
    private static final int WINDOW_HEIGHT = 190;
    private static final int WINDOW_TEXTURE_WIDTH = 512;
    private static final int WINDOW_TEXTURE_HEIGHT = 256;
    private static final int WIDGETS_WIDTH = 512;
    private static final int WIDGETS_HEIGHT = 330;
    private static final int BOTTOM_GAP = 4;
    private static final int[] CARD_X = {12, 110, 208};
    private static final int CARD_Y = 31;
    private static final int CARD_WIDTH = 92;
    private static final int CARD_HEIGHT = 143;
    private static final int TEXT_WIDTH = 82;
    private static final int LINE = 11;

    private static final int CREAM = 0xFDF3D4;
    private static final int INK = 0x3A2617;
    private static final int SOFT = 0x6B4A30;
    private static final int WHITE = 0xFFFFFF;
    private static final int BUTTON_SHADOW = 0x2B1A12;

    private final int lampId;
    private final List<Wish> wishes;
    private int left;
    private int top;
    private boolean picked;

    private WishScreen(OfferWishes offer) {
        super(Component.translatable("changmin_villager_turret.genie.title"));
        this.lampId = offer.lampId();
        this.wishes = offer.wishes();
    }

    /** 다른 창을 보고 있으면 방해하지 않습니다. 지니를 누르면 그때 열립니다. */
    public static void open(OfferWishes offer) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen == null) mc.setScreen(new WishScreen(offer));
    }

    @Override
    protected void init() {
        this.left = (this.width - WINDOW_WIDTH) / 2;
        this.top = Math.max(0, this.height - WINDOW_HEIGHT - BOTTOM_GAP);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void tick() {
        if (this.minecraft.level == null || !(this.minecraft.level.getEntity(this.lampId) instanceof GenieLampEntity)
                || !this.minecraft.player.isAlive()) this.onClose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int card = button == 0 ? this.cardAt(mouseX, mouseY) : -1;
        if (card < 0) return super.mouseClicked(mouseX, mouseY, button);
        this.pick(card);
        return true;
    }

    /** 숫자 1, 2, 3으로도 고릅니다. E를 누르면 닫힙니다. */
    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (this.minecraft.options.keyInventory.matches(key, scan)) {
            this.onClose();
            return true;
        }
        for (int i = 0; i < this.wishes.size(); i++) {
            if (this.minecraft.options.keyHotbarSlots[i].matches(key, scan)) {
                this.pick(i);
                return true;
            }
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private void pick(int card) {
        if (this.picked) return;
        this.picked = true;
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        GenieNetwork.sendToServer(new PickWish(this.lampId, card));
        this.onClose();
    }

    private int cardX(int card) {
        return this.left + (this.wishes.size() == CARD_X.length ? CARD_X[card]
                : (WINDOW_WIDTH - this.wishes.size() * (CARD_X[1] - CARD_X[0])) / 2 + 3 + card * (CARD_X[1] - CARD_X[0]));
    }

    private int cardAt(double mouseX, double mouseY) {
        int y = this.top + CARD_Y;
        for (int i = 0; i < this.wishes.size(); i++) {
            int x = this.cardX(i);
            if (mouseX >= x && mouseX < x + CARD_WIDTH && mouseY >= y && mouseY < y + CARD_HEIGHT) return i;
        }
        return -1;
    }

    // ── 그리기 ──

    @Override
    public void render(GuiGraphics gui, int mouseX, int mouseY, float partialTick) {
        bind(WINDOW);
        gui.blit(WINDOW, this.left, this.top, 0, 0, WINDOW_WIDTH, WINDOW_HEIGHT, WINDOW_TEXTURE_WIDTH, WINDOW_TEXTURE_HEIGHT);
        this.center(gui, this.title.getString(), this.left + 156, this.top + 9, CREAM, INK);
        int hot = this.cardAt(mouseX, mouseY);
        for (int i = 0; i < this.wishes.size(); i++) this.card(gui, this.wishes.get(i), this.cardX(i), this.top + CARD_Y, i == hot);
        super.render(gui, mouseX, mouseY, partialTick);
    }

    private void card(GuiGraphics gui, Wish wish, int x, int top, boolean hot) {
        int y = hot ? top - 2 : top;
        int middle = x + CARD_WIDTH / 2;
        part(gui, Part.card(wish, hot), x - 1, y - 10);
        bind(gui("wish/" + wish.id));
        gui.blit(gui("wish/" + wish.id), x + 30, y + 13, 32, 32, 0.0F, 0.0F, 16, 16, 16, 16);
        part(gui, Part.tag(wish), x + 4, y + 4);
        String grade = I18n.get("changmin_villager_turret.genie.grade." + wish.grade.id);
        this.center(gui, grade, x + 19, y + 7, wish.grade == Wish.Grade.JACKPOT ? INK : WHITE, -1);
        this.center(gui, I18n.get(wish.nameKey()), middle, y + 68, INK, -1);
        List<FormattedText> lines = this.font.getSplitter().splitLines(I18n.get(wish.textKey(), wish.textNumbers()), TEXT_WIDTH, Style.EMPTY);
        for (int i = 0; i < Math.min(3, lines.size()); i++) this.center(gui, lines.get(i).getString().trim(), middle, y + 84 + i * LINE, SOFT, -1);
        part(gui, Part.button(wish, hot), x + 6, y + 117);
        this.center(gui, I18n.get("changmin_villager_turret.genie." + (wish.isPrank() ? "pick_prank" : "pick")), middle, y + 123, WHITE, BUTTON_SHADOW);
    }

    private void center(GuiGraphics gui, String text, int middle, int y, int color, int shadow) {
        int x = middle - (this.font.width(text) - 1) / 2;
        if (shadow != -1) gui.drawString(this.font, text, x + 1, y + 1, shadow, false);
        gui.drawString(this.font, text, x, y, color, false);
    }

    private static void part(GuiGraphics gui, Part part, int x, int y) {
        bind(WIDGETS);
        gui.blit(WIDGETS, x, y, part.u, part.v, part.width, part.height, WIDGETS_WIDTH, WIDGETS_HEIGHT);
    }

    private static void bind(ResourceLocation texture) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private static ResourceLocation gui(String name) {
        return new ResourceLocation(changmin_villager_turret.MODID, "textures/gui/" + name + ".png");
    }
}
