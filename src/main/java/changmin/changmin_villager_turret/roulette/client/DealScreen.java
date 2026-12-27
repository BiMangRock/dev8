package changmin.changmin_villager_turret.roulette.client;

import changmin.changmin_villager_turret.roulette.Deal;
import changmin.changmin_villager_turret.roulette.Deal.Pick;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.scene.Show;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;

/** 지금 걸린 것을 모두 보는 창. 싸우는 동안 J를 누르면 열립니다. */
public class DealScreen extends ContractWindow {

    private static final int BAD_X = 82;
    private static final int GOOD_X = 157;
    private static final int BUTTON_Y = 178;
    private static final int[] PIPS = {0, 0xFFFFD9A0, 0xFFFF9A3C, 0xFFFF4A4A};

    private final Deal deal;
    private boolean good;

    private DealScreen(Deal deal) {
        super(new TranslatableComponent("changmin_villager_turret.roulette.gui.deal"));
        this.deal = deal;
        this.good = deal.bad().isEmpty();
    }

    static void open() {
        Minecraft mc = Minecraft.getInstance();
        Live live = mc.player == null ? null : Live.near(mc.player);
        if (live != null) mc.setScreen(new DealScreen(live.deal()));
        else if (mc.player != null) mc.player.displayClientMessage(new TranslatableComponent("changmin_villager_turret.roulette.gui.nothing"), true);
    }

    private List<Pick> list() {
        return this.good ? this.deal.good() : this.deal.bad();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        for (boolean side : new boolean[]{false, true}) {
            if (!inside(mouseX, mouseY, this.left + (side ? GOOD_X : BAD_X), this.top + BUTTON_Y, 74, 22)) continue;
            this.good = side;
            this.click(1.0F);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (RouletteClient.DEAL_KEY.matches(key, scan)) {
            this.onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        this.background(pose);
        this.center(pose, this.title.getString(), this.left + 124, this.top + 11, CREAM, SHADE);
        this.text(pose, tr("signed", tr(this.deal.hard() ? "hard" : "easy"), this.deal.stamps()), this.left + 20, this.top + 28, RED);
        this.right(pose, this.good ? tr("good_points", this.deal.rewarded()) : tr("bad_points", this.deal.points()), this.left + 228, this.top + 28, INK);
        List<Pick> list = this.list();
        for (int i = 0; i < COLUMNS * ROWS; i++) {
            if (i < list.size()) this.pick(pose, list.get(i), this.cellX(i), this.cellY(i));
            else part(pose, Part.LOCKED, this.cellX(i), this.cellY(i), 0.35F);
        }
        this.big(pose, String.valueOf(list.size()), this.left + 51, this.top + 182, GOLD);
        for (boolean side : new boolean[]{false, true}) {
            int x = this.left + (side ? GOOD_X : BAD_X);
            boolean hot = inside(mouseX, mouseY, x, this.top + BUTTON_Y, 74, 22);
            part(pose, this.good == side ? Part.BUTTON_ON : hot ? Part.BUTTON : Part.BUTTON_OFF, x, this.top + BUTTON_Y);
            this.center(pose, tr(side ? "good_list" : "bad_list"), x + 37, this.top + 185, CREAM, SHADE);
        }
        super.render(pose, mouseX, mouseY, partialTick);
        int index = this.cellAt(mouseX, mouseY);
        if (index < 0 || index >= list.size()) return;
        if (this.deal.hidden()) this.renderTooltip(pose, new TextComponent("???"), mouseX, mouseY);
        else this.renderTooltip(pose, describe(list.get(index), this.font.split(list.get(index).fx().text(list.get(index).grade()), 180), this.good), mouseX, mouseY);
    }

    private static List<FormattedCharSequence> describe(Pick pick, List<FormattedCharSequence> text, boolean good) {
        Component name = pick.times() > 1 ? new TextComponent("").append(pick.fx().title()).append(" x" + pick.times()) : pick.fx().title();
        List<FormattedCharSequence> lines = new ArrayList<>();
        lines.add(name.copy().withStyle(ChatFormatting.GOLD).getVisualOrderText());
        lines.add(Show.grade(pick.grade()).withStyle(good ? ChatFormatting.GREEN : ChatFormatting.RED).getVisualOrderText());
        lines.addAll(text);
        return lines;
    }

    private void pick(PoseStack pose, Pick pick, int x, int y) {
        part(pose, this.good ? Part.NEXT : Part.OPEN, x, y);
        Fx fx = this.deal.hidden() ? Fx.QUESTION : pick.fx();
        icon(pose, fx, x, y, 1.0F);
        if (this.deal.hidden()) return;
        pips(pose, pick.grade(), this.good, x, y + 12);
        if (pick.times() > 1) number(pose, pick.times(), true, x + 16, y + 1, 0xFFFFFFFF, 0xFF1A0A10);
    }

    static void icon(PoseStack pose, Fx fx, int x, int y, float alpha) {
        bind(FxModels.SHEET, alpha);
        blit(pose, x, y, FxModels.u(fx), FxModels.v(fx), FxModels.ICON, FxModels.ICON, FxModels.SHEET_SIZE, FxModels.SHEET_SIZE);
    }

    /** 세기만큼 작은 점 */
    static void pips(PoseStack pose, int grade, boolean good, int x, int y) {
        for (int i = 0; i < grade; i++) {
            fill(pose, x + i * 4, y, x + i * 4 + 4, y + 4, 0xFF1A0A10);
            fill(pose, x + 1 + i * 4, y + 1, x + 3 + i * 4, y + 3, good ? 0xFFFFDC62 : PIPS[grade]);
        }
    }
}
