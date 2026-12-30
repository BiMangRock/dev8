package changmin.changmin_villager_turret.roulette.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;

/**
 * 계약서 모양의 창. 도장 횟수 창과 지금 걸린 것을 보는 창이 함께 씁니다.
 * 자리는 도안의 contract_gui.json과 같고, 게임을 멈추지 않습니다.
 */
abstract class ContractWindow extends Screen {

    /** roulette_contract_widgets.png 안의 부품 */
    enum Part {
        OPEN(0, 0, 16, 16), NEXT(17, 0, 16, 16), LOCKED(34, 0, 16, 16), CURSOR(85, 0, 20, 20), SEAL_EASY(106, 0, 16, 16), SEAL_HARD(123, 0, 16, 16),
        LOCK(140, 0, 7, 8), CROWN(163, 0, 16, 16), BUTTON(0, 22, 74, 22), BUTTON_ON(75, 22, 74, 22), BUTTON_OFF(150, 22, 74, 22),
        MINUS(0, 46, 14, 14), MINUS_ON(15, 46, 14, 14), PLUS(30, 46, 14, 14), PLUS_ON(45, 46, 14, 14),
        TAB_EASY(0, 62, 30, 36), TAB_EASY_ON(31, 62, 30, 36), TAB_HARD(62, 62, 30, 36), TAB_HARD_ON(93, 62, 30, 36), HORN(130, 46, 9, 9), STAR(140, 46, 9, 9);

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
    }

    static final int COLUMNS = 12;
    static final int ROWS = 7;
    static final int INK = 0x5A2418;
    static final int CREAM = 0xFFF3D4;
    static final int GOLD = 0xFFDC62;
    static final int RED = 0xA01A2C;
    static final int SHADE = 0x4A0814;

    private static final ResourceLocation WINDOW = new ResourceLocation(changmin_villager_turret.MODID, "textures/gui/roulette_contract_gui.png");
    private static final ResourceLocation WIDGETS = new ResourceLocation(changmin_villager_turret.MODID, "textures/gui/roulette_contract_widgets.png");
    private static final int WIDTH = 248;
    private static final int HEIGHT = 222;
    private static final int GRID_X = 22;
    private static final int GRID_Y = 46;
    private static final int CELL = 17;
    /** 3x5칸 숫자. 도장 위에 작게 적습니다. */
    private static final int[][] DIGITS = {{7, 5, 5, 5, 7}, {2, 6, 2, 2, 7}, {7, 1, 7, 4, 7}, {7, 1, 7, 1, 7}, {5, 5, 7, 1, 1}, {7, 4, 7, 1, 7}, {7, 4, 7, 5, 7},
            {7, 1, 1, 2, 2}, {7, 5, 7, 5, 7}, {7, 5, 7, 1, 7}, {0, 5, 2, 5, 0}};

    int left;
    int top;

    ContractWindow(Component title) {
        super(title);
    }

    static String tr(String key, Object... args) {
        return I18n.get("changmin_villager_turret.roulette.gui." + key, args);
    }

    @Override
    protected void init() {
        this.left = (this.width - WIDTH) / 2;
        this.top = Math.max(0, (this.height - HEIGHT) / 2);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (this.minecraft.options.keyInventory.matches(key, scan)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    static boolean inside(double mouseX, double mouseY, int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    int cellX(int index) {
        return this.left + GRID_X + index % COLUMNS * CELL;
    }

    int cellY(int index) {
        return this.top + GRID_Y + index / COLUMNS * CELL;
    }

    /** 0부터. 칸 밖이면 -1 */
    int cellAt(double mouseX, double mouseY) {
        for (int i = 0; i < COLUMNS * ROWS; i++) if (inside(mouseX, mouseY, this.cellX(i), this.cellY(i), 16, 16)) return i;
        return -1;
    }

    void click(float pitch) {
        this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, pitch));
    }

    // ── 그리기 ──

    void background(GuiGraphics gui) {
        bind(WINDOW, 1.0F);
        gui.blit(WINDOW, this.left, this.top, 0, 0, WIDTH, HEIGHT, 256, 256);
    }

    static void bind(ResourceLocation texture, float alpha) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, alpha);
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    static void part(GuiGraphics gui, Part part, int x, int y) {
        part(gui, part, x, y, 1.0F);
    }

    static void part(GuiGraphics gui, Part part, int x, int y, float alpha) {
        bind(WIDGETS, alpha);
        gui.blit(WIDGETS, x, y, part.u, part.v, part.width, part.height, 256, 128);
    }

    void text(GuiGraphics gui, String text, int x, int y, int color) {
        gui.drawString(this.font, text, x, y, color, false);
    }

    void right(GuiGraphics gui, String text, int x, int y, int color) {
        gui.drawString(this.font, text, x - this.font.width(text), y, color, false);
    }

    /** @param shade 그림자 색. 없으면 -1 */
    void center(GuiGraphics gui, String text, int x, int y, int color, int shade) {
        int start = x - this.font.width(text) / 2;
        if (shade >= 0) gui.drawString(this.font, text, start + 1, y + 1, shade, false);
        gui.drawString(this.font, text, start, y, color, false);
    }

    /** 두 배로 큰 글자 */
    void big(GuiGraphics gui, String text, int x, int y, int color) {
        gui.pose().pushPose();
        gui.pose().translate(x, y, 0.0D);
        gui.pose().scale(2.0F, 2.0F, 1.0F);
        gui.drawString(this.font, text, -this.font.width(text) / 2.0F, 0.0F, color, false);
        gui.pose().popPose();
    }

    /** 작은 숫자. outline이 0이 아니면 테두리를 두릅니다. times면 앞에 x를 붙입니다. */
    static void number(GuiGraphics gui, int number, boolean times, int right, int y, int color, int outline) {
        String digits = (times ? "x" : "") + number;
        int x = right - digits.length() * 4;
        if (outline != 0) {
            for (int[] way : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) digits(gui, digits, x + way[0], y + way[1], outline);
        }
        digits(gui, digits, x, y, color);
    }

    private static void digits(GuiGraphics gui, String digits, int x, int y, int color) {
        for (int i = 0; i < digits.length(); i++) {
            int[] rows = DIGITS[digits.charAt(i) == 'x' ? 10 : digits.charAt(i) - '0'];
            for (int row = 0; row < 5; row++) {
                for (int column = 0; column < 3; column++) {
                    if ((rows[row] >> 2 - column & 1) != 0) gui.fill(x + i * 4 + column, y + row, x + i * 4 + column + 1, y + row + 1, color);
                }
            }
        }
    }
}
