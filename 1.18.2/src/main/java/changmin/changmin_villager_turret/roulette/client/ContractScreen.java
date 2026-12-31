package changmin.changmin_villager_turret.roulette.client;

import changmin.changmin_villager_turret.dare.client.Pen;
import changmin.changmin_villager_turret.dare.net.DareAsk;
import changmin.changmin_villager_turret.dare.net.DareNetwork;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Roller;
import changmin.changmin_villager_turret.roulette.net.OpenContract;
import changmin.changmin_villager_turret.roulette.net.RouletteNetwork;
import changmin.changmin_villager_turret.roulette.net.SignContract;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** 도장을 몇 번 찍을지 고르는 창. N번 찍기는 N-1번을 깨야 열립니다. */
public class ContractScreen extends ContractWindow {

    private static final int STEP_Y = 182;
    private static final int MINUS_X = 23;
    private static final int PLUS_X = 65;
    private static final int GO_X = 156;
    private static final int GO_Y = 178;
    private static final int[] TAB_Y = {30, 70};
    private static final int VOW_Y = 110;
    private static final int HOLD_TICKS = 8;

    private final int devilId;
    private final int[] best;
    private final int[] fresh;
    private boolean hard;
    private int selected;
    /** 자물쇠가 풀리는 그림이 시작된 때 */
    private long shownAt = Util.getMillis();
    /** 누르고 있는 빼기나 더하기 단추 */
    private int held;
    private int heldTicks;
    private boolean signed;

    private ContractScreen(OpenContract message) {
        super(new TranslatableComponent("changmin_villager_turret.roulette.gui.title"));
        this.devilId = message.devilId();
        this.best = new int[]{message.easy(), message.hard()};
        this.fresh = new int[]{message.freshEasy(), message.freshHard()};
        this.setMode(message.hardMode());
    }

    public static void open(OpenContract message) {
        Minecraft.getInstance().setScreen(new ContractScreen(message));
    }

    private int most() {
        return Roller.most(this.hard);
    }

    private int best() {
        return this.best[this.hard ? 1 : 0];
    }

    private boolean isLocked(int stamps) {
        return stamps > this.best() + 1;
    }

    private void setMode(boolean hard) {
        this.hard = hard;
        this.shownAt = Util.getMillis();
        this.select(this.best() + 1);
    }

    private void select(int stamps) {
        this.selected = Mth.clamp(stamps, 1, this.most());
    }

    @Override
    public void tick() {
        if (this.minecraft.level == null || this.minecraft.level.getEntity(this.devilId) == null || !this.minecraft.player.isAlive()) {
            this.onClose();
            return;
        }
        if (this.held != 0 && ++this.heldTicks > HOLD_TICKS) this.select(this.selected + this.held);
    }

    // ── 누르기 ──

    private int tabAt(double mouseX, double mouseY) {
        for (int i = 0; i < 2; i++) if (inside(mouseX, mouseY, this.left - 28, this.top + TAB_Y[i], 30, 36)) return i;
        return -1;
    }

    /** 서약 쪽으로 가는 갈피 */
    private boolean onVow(double mouseX, double mouseY) {
        return inside(mouseX, mouseY, this.left - 28, this.top + VOW_Y, 30, 36);
    }

    private int stepAt(double mouseX, double mouseY) {
        if (inside(mouseX, mouseY, this.left + MINUS_X, this.top + STEP_Y, 14, 14)) return -1;
        return inside(mouseX, mouseY, this.left + PLUS_X, this.top + STEP_Y, 14, 14) ? 1 : 0;
    }

    private boolean onGo(double mouseX, double mouseY) {
        return inside(mouseX, mouseY, this.left + GO_X, this.top + GO_Y, 74, 22);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int tab = this.tabAt(mouseX, mouseY);
        int cell = this.cellAt(mouseX, mouseY);
        int step = this.stepAt(mouseX, mouseY);
        if (this.onVow(mouseX, mouseY)) {
            this.click(1.0F);
            DareNetwork.ask(DareAsk.Kind.VOW_PAGE, 0, 0);
        } else if (tab >= 0) {
            if (this.hard != (tab == 1)) {
                this.setMode(tab == 1);
                this.click(1.0F);
            }
        } else if (step != 0) {
            this.held = step;
            this.heldTicks = 0;
            this.select(this.selected + step);
            this.click(1.3F);
        } else if (cell >= 0 && cell < this.most()) {
            this.select(cell + 1);
            this.click(1.3F);
        } else if (this.onGo(mouseX, mouseY)) {
            this.sign();
        } else {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        this.held = 0;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        this.select(this.selected + (delta > 0 ? 1 : -1));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        switch (key) {
            case GLFW.GLFW_KEY_LEFT -> this.select(this.selected - 1);
            case GLFW.GLFW_KEY_RIGHT -> this.select(this.selected + 1);
            case GLFW.GLFW_KEY_UP -> this.select(this.selected - COLUMNS);
            case GLFW.GLFW_KEY_DOWN -> this.select(this.selected + COLUMNS);
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER, GLFW.GLFW_KEY_SPACE -> this.sign();
            default -> {
                return super.keyPressed(key, scan, modifiers);
            }
        }
        return true;
    }

    private void sign() {
        if (this.signed || this.isLocked(this.selected)) {
            this.click(0.6F);
            return;
        }
        this.signed = true;
        this.click(0.8F);
        RouletteNetwork.sendToServer(new SignContract(this.devilId, this.hard, this.selected));
        this.onClose();
    }

    // ── 그리기 ──

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        float since = (Util.getMillis() - this.shownAt) / 1000.0F;
        for (int i = 0; i < 2; i++) if (this.hard != (i == 1)) part(pose, i == 0 ? Part.TAB_EASY : Part.TAB_HARD, this.left - 28, this.top + TAB_Y[i]);
        Pen pen = new Pen(pose);
        int vow = this.top + VOW_Y;
        pen.rect(this.left - 27, vow, 29, 36, 0xFF3A1A12);
        pen.rect(this.left - 28, vow + 1, 29, 34, 0xFF3A1A12);
        pen.rect(this.left - 27, vow + 1, 28, 34, this.onVow(mouseX, mouseY) ? 0xFFE9D9FF : 0xFFC9B3E6);
        pen.icon(Fx.ENDURE_STAMP, this.left - 21, vow + 5, 16);
        pen.center(tr("vow"), this.left - 13, vow + 23, 0x3A1A5A, 0);
        this.background(pose);
        part(pose, this.hard ? Part.TAB_HARD_ON : Part.TAB_EASY_ON, this.left - 24, this.top + TAB_Y[this.hard ? 1 : 0]);

        this.text(pose, tr(this.hard ? "hard_title" : "easy_title"), this.left + 20, this.top + 28, this.hard ? 0x2A2230 : RED);
        this.right(pose, this.best() >= this.most() ? tr("all_cleared") : tr("cleared", this.best()), this.left + 228, this.top + 28, INK);
        for (int i = 0; i < COLUMNS * ROWS; i++) this.cell(pose, i, since);
        for (int i = 0; i < this.selected - 1; i++) fill(pose, this.cellX(i), this.cellY(i), this.cellX(i) + 16, this.cellY(i) + 16, 0x33FFD65A);
        part(pose, Part.CURSOR, this.cellX(this.selected - 1) - 2, this.cellY(this.selected - 1) - 2);

        boolean locked = this.isLocked(this.selected);
        int step = this.stepAt(mouseX, mouseY);
        part(pose, step < 0 ? Part.MINUS_ON : Part.MINUS, this.left + MINUS_X, this.top + STEP_Y);
        part(pose, step > 0 ? Part.PLUS_ON : Part.PLUS, this.left + PLUS_X, this.top + STEP_Y);
        this.big(pose, String.valueOf(this.selected), this.left + 51, this.top + 182, locked ? 0xA89888 : GOLD);
        part(pose, Part.HORN, this.left + 86, this.top + 177);
        this.text(pose, tr("bad", this.selected), this.left + 98, this.top + 178, INK);
        part(pose, Part.STAR, this.left + 86, this.top + 192);
        this.text(pose, tr("good", Math.max(1, Math.round(this.selected * 0.95F))), this.left + 98, this.top + 193, INK);
        part(pose, locked ? Part.BUTTON_OFF : this.onGo(mouseX, mouseY) ? Part.BUTTON_ON : Part.BUTTON, this.left + GO_X, this.top + GO_Y);
        if (locked) {
            part(pose, Part.LOCK, this.left + 161, this.top + 185);
            this.center(pose, tr("first", this.selected - 1), this.left + 198, this.top + 185, 0xEFE2CC, -1);
        } else {
            this.center(pose, tr("stamp"), this.left + 193, this.top + 185, CREAM, SHADE);
        }
        super.render(pose, mouseX, mouseY, partialTick);
        this.tooltip(pose, mouseX, mouseY);
    }

    private void cell(PoseStack pose, int index, float since) {
        int n = index + 1;
        int x = this.cellX(index);
        int y = this.cellY(index);
        if (n > this.most()) {
            part(pose, Part.LOCKED, x, y, 0.35F);
            return;
        }
        int fresh = this.fresh[this.hard ? 1 : 0];
        float fall = Mth.clamp((since - 0.5F) / 0.6F, 0.0F, 1.0F);
        boolean opening = fresh > 0 && n == this.best() + 1 && fall < 1.0F;
        boolean last = this.hard && n == this.most();
        if (n <= this.best()) {
            part(pose, Part.OPEN, x, y);
            float pop = fresh == n ? Math.min(1.0F, since / 0.45F) : 1.0F;
            if (pop > 0.05F) {
                float size = 1.0F + 1.4F * (1.0F - pop);
                pose.pushPose();
                pose.translate(x + 8, y + 8, 0.0D);
                pose.scale(size, size, 1.0F);
                part(pose, this.hard ? Part.SEAL_HARD : Part.SEAL_EASY, -8, -8);
                pose.popPose();
            }
            number(pose, n, false, x + 16, y + 10, 0xFFFFFFFF, this.hard ? 0xFF0E0A12 : 0xFF5A0C18);
        } else if (this.isLocked(n) || opening) {
            part(pose, Part.LOCKED, x, y);
            if (last) part(pose, Part.CROWN, x, y, 0.75F);
            else number(pose, n, false, x + 8 + String.valueOf(n).length() * 2, y + 2, 0xFFE8D0A8, 0);
            part(pose, Part.LOCK, x + (last ? 9 : 5), y + 8 + (opening ? Math.round(fall * 26.0F) : 0), opening ? 1.0F - fall * 0.8F : 1.0F);
        } else {
            part(pose, Part.NEXT, x, y);
            if (last) part(pose, Part.CROWN, x, y);
            else this.center(pose, String.valueOf(n), x + 8, y + 4, 0x8C1A20, -1);
        }
    }

    private void tooltip(PoseStack pose, int mouseX, int mouseY) {
        int tab = this.tabAt(mouseX, mouseY);
        int n = this.cellAt(mouseX, mouseY) + 1;
        List<Component> lines = new ArrayList<>();
        if (tab >= 0) {
            lines.add(line(tab == 0 ? "easy" : "hard").withStyle(tab == 0 ? ChatFormatting.RED : ChatFormatting.LIGHT_PURPLE));
            lines.add(line(tab == 0 ? "easy_desc" : "hard_desc").withStyle(ChatFormatting.GRAY));
        } else if (this.onVow(mouseX, mouseY)) {
            lines.add(line("vow").withStyle(ChatFormatting.LIGHT_PURPLE));
            lines.add(line("vow_desc").withStyle(ChatFormatting.GRAY));
        } else if (n >= 1 && n <= this.most()) {
            lines.add(line("count", n).withStyle(ChatFormatting.GOLD));
            lines.add(n == this.most() ? line("count_all", n) : line("count_desc", n));
            if (this.hard && n == this.most()) lines.add(line("equal").withStyle(ChatFormatting.RED));
            if (n <= this.best()) lines.add(line("done").withStyle(ChatFormatting.GREEN));
            if (this.isLocked(n)) lines.add(line("locked", n - 1).withStyle(ChatFormatting.RED));
        }
        if (!lines.isEmpty()) this.renderComponentTooltip(pose, lines, mouseX, mouseY);
    }

    private static MutableComponent line(String key, Object... args) {
        return new TranslatableComponent("changmin_villager_turret.roulette.gui." + key, args);
    }
}
