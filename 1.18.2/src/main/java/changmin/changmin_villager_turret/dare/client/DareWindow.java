package changmin.changmin_villager_turret.dare.client;

import net.minecraft.network.chat.TranslatableComponent;
import changmin.changmin_villager_turret.api.ModSounds;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** 어려운 놀이들의 창. 매번 모두 다시 그리면서 누를 수 있는 자리도 함께 만듭니다. 좌표는 창 안의 좌표입니다. */
public abstract class DareWindow extends Screen {

    protected static final int WHITE = 0xFFFFFF;
    protected static final int CREAM = 0xFDF3D4;
    protected static final int GOLD = 0xFFE08A;
    protected static final int DARK = 0x140A1E;
    /** 심연의 색 */
    protected static final int LILAC = 0xE9C8FF;
    protected static final int DIM = 0xB69CCB;
    protected static final int NIGHT = 0xF21A0F28;
    protected static final int VIOLET = 0xFF8A4FD0;
    protected static final int GREEN = 0xFF3F8F43;

    private record Area(int x, int y, int width, int height, @Nullable Runnable action, List<String> tip) {
        private boolean contains(double px, double py) {
            return px >= this.x && px < this.x + this.width && py >= this.y && py < this.y + this.height;
        }
    }

    protected final int wide;
    protected final int tall;
    protected int left;
    protected int top;
    private double mouseX = -1.0D;
    private double mouseY = -1.0D;
    private List<Area> areas = new ArrayList<>();

    protected DareWindow(String title, int wide, int tall) {
        super(new TranslatableComponent("changmin_villager_turret.dare." + title));
        this.wide = wide;
        this.tall = tall;
    }

    protected abstract void draw(Pen pen);

    @Override
    protected void init() {
        this.left = (this.width - this.wide) / 2;
        this.top = (this.height - this.tall) / 2;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(PoseStack pose, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(pose);
        this.mouseX = mouseX - this.left;
        this.mouseY = mouseY - this.top;
        this.areas = new ArrayList<>();
        Pen pen = new Pen(pose);
        pen.push(this.left, this.top, 1.0F);
        this.draw(pen);
        this.tip(pen);
        pen.pop();
    }

    private void tip(Pen pen) {
        Area area = this.at(false);
        if (area == null) return;
        int width = area.tip.stream().mapToInt(pen::width).max().orElse(0) + 10;
        int height = area.tip.size() * 10 + 7;
        int x = Math.max(2 - this.left, Math.min(this.width - this.left - width - 2, area.x + (area.width - width) / 2));
        int y = area.y - height - 2 + this.top < 2 ? area.y + area.height + 2 : area.y - height - 2;
        pen.front();
        pen.frame(x, y, width, height, 0xFFB07A2A, 0xFF11302E);
        for (int i = 0; i < area.tip.size(); i++) pen.text(area.tip.get(i), x + 5, y + 5 + i * 10, i == 0 ? GOLD : CREAM, 0);
        pen.pop();
    }

    // ── 누르기 ──

    @Nullable
    private Area at(boolean clickable) {
        for (int i = this.areas.size() - 1; i >= 0; i--) {
            Area area = this.areas.get(i);
            if ((clickable ? area.action != null : !area.tip.isEmpty()) && area.contains(this.mouseX, this.mouseY)) return area;
        }
        return null;
    }

    /** @return 마우스가 올라와 있는지 */
    protected boolean area(int x, int y, int width, int height, @Nullable Runnable action, List<String> tip) {
        Area area = new Area(x, y, width, height, action, tip);
        this.areas.add(area);
        return area.contains(this.mouseX, this.mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        this.mouseX = mouseX - this.left;
        this.mouseY = mouseY - this.top;
        Area area = button == 0 ? this.at(true) : null;
        if (area == null) return super.mouseClicked(mouseX, mouseY, button);
        area.action.run();
        return true;
    }

    /** @param action null이면 눌리지 않는 단추 */
    protected void button(Pen pen, String label, int x, int y, int width, int height, int color, @Nullable Runnable action) {
        boolean over = this.area(x, y, width, height, action == null ? this::deny : () -> {
            sound(SoundEvents.UI_BUTTON_CLICK, 1.0F);
            action.run();
        }, List.of());
        int base = action == null ? 0xFF55505A : over ? mix(color, 0xFFFFFFFF, 0.18F) : color;
        pen.rect(x, y, width, height, 0xFF140A12);
        pen.rect(x + 1, y + 1, width - 2, height - 2, mix(base, 0xFFFFFFFF, 0.25F));
        pen.rect(x + 2, y + 2, width - 3, height - 3, mix(base, 0xFF000000, 0.35F));
        pen.rect(x + 2, y + 2, width - 4, height - 4, base);
        pen.fit(label, x + width / 2, y + (height - 8) / 2, width - 8, action == null ? 0xB9B2BC : WHITE, 0x1C1016);
    }

    protected static int mix(int a, int b, float t) {
        int out = 0xFF000000;
        for (int shift = 0; shift < 24; shift += 8) {
            int from = a >> shift & 255;
            out |= Math.round(from + ((b >> shift & 255) - from) * t) << shift;
        }
        return out;
    }

    protected void deny() {
        sound(ModSounds.SHOP_DENY.get(), 1.0F);
    }

    protected static void sound(SoundEvent sound, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch));
    }

    // ── 글 ──

    protected static String tr(String key, Object... args) {
        return I18n.get("changmin_villager_turret.dare." + key, args);
    }

    protected static float seconds() {
        return (Util.getMillis() % 3600000L) / 1000.0F;
    }

    protected static String clock(float ticks) {
        int left = Math.max(0, (int) Math.ceil(ticks / 20.0F));
        return String.format("%d:%02d", left / 60, left % 60);
    }

    /** 모서리가 밝은 보라색 판 */
    protected static void night(Pen pen, int x, int y, int width, int height) {
        pen.rect(x - 1, y - 1, width + 2, height + 2, 0xFF0A0512);
        pen.frame(x, y, width, height, VIOLET, NIGHT);
        for (int i = 0; i < 4; i++) pen.rect(i % 2 == 0 ? x : x + width - 2, i < 2 ? y : y + height - 2, 2, 2, 0xFF000000 | LILAC);
    }
}
