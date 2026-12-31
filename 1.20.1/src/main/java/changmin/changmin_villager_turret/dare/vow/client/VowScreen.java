package changmin.changmin_villager_turret.dare.vow.client;

import changmin.changmin_villager_turret.dare.client.DareWindow;
import changmin.changmin_villager_turret.dare.client.Pen;
import changmin.changmin_villager_turret.dare.net.DareAsk;
import changmin.changmin_villager_turret.dare.net.DareNetwork;
import changmin.changmin_villager_turret.dare.vow.Vow;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;

import java.util.List;

/** 스스로 거는 서약을 고르는 창. 악마의 계약서와 같은 종이를 씁니다. */
public class VowScreen extends DareWindow {

    private static final int INK = 0x5A2418;
    private static final int RED = 0xA01A2C;
    private static final int SOFT = 0x8A5A3A;

    private final int villager;
    private final int turrets;
    private int mask;

    private VowScreen(CompoundTag data) {
        super("vow.title", 248, 222);
        this.villager = data.getInt("Villager");
        this.turrets = data.getInt("Turrets");
        this.mask = data.getInt("Mask");
    }

    public static void open(CompoundTag data) {
        Minecraft.getInstance().setScreen(new VowScreen(data));
    }

    private boolean isShut(Vow vow) {
        return vow == Vow.FIVE_TURRETS && this.turrets > Vow.MOST_TURRETS;
    }

    @Override
    protected void draw(Pen pen) {
        pen.image("roulette_contract_gui", 0, 0, 248, 222, 0, 0, 256, 256);
        pen.center(tr("vow.title"), 124, 28, RED, 0);
        pen.rect(18, 43, 212, 122, 0xFFEFE2CC);
        Vow[] vows = Vow.values();
        for (int i = 0; i < vows.length; i++) this.cell(pen, vows[i], 21 + i % 2 * 104, 45 + i / 2 * 29);
        pen.center(tr("vow.reward"), 52, 180, 0xFFF3D4, 0);
        pen.big(tr("vow.times", Vow.times(this.mask)), 52, 190, 1.0F, 0xFFDC62, 0);
        int count = Vow.count(this.mask);
        pen.fit(count == 0 ? tr("vow.none") : tr("vow.count", count), 118, 181, 62, INK, 0);
        pen.fit(tr("vow.all", Vow.times((1 << vows.length) - 1)), 118, 193, 62, SOFT, 0);
        boolean over = this.area(152, 178, 74, 22, () -> {
            sound(SoundEvents.UI_BUTTON_CLICK.value(), 0.8F);
            DareNetwork.ask(DareAsk.Kind.VOWS, this.villager, this.mask);
            this.onClose();
        }, List.of());
        pen.image("roulette_contract_widgets", 152, 178, 74, 22, over ? 75 : 0, 22, 256, 128);
        pen.center(tr("vow.go"), 189, 185, 0xFFF3D4, 0x4A0814);
    }

    private void cell(Pen pen, Vow vow, int x, int y) {
        boolean on = vow.in(this.mask), shut = this.isShut(vow);
        String name = tr(vow.key());
        List<String> tip = new java.util.ArrayList<>(List.of(name));
        tip.addAll(pen.wrap(shut ? tr("vow.too_many_now", this.turrets) : tr(vow.key() + ".text"), 170));
        boolean over = this.area(x, y, 102, 27, shut ? this::deny : () -> {
            this.mask ^= vow.bit();
            sound(SoundEvents.UI_BUTTON_CLICK.value(), on ? 0.9F : 1.3F);
        }, tip);
        pen.frame(x, y, 102, 27, on ? 0xFFA01A2C : 0xFFC9A98A, on ? 0xFFFBE3B8 : over ? 0xFFFFF6E0 : 0xFFF6EBD4);
        pen.icon(vow.icon, x + 4, y + 5, 16);
        pen.text(name, x + 23, y + 4, shut ? 0xB0A090 : INK, 0);
        pen.text(tr("vow.bonus", vow.bonus), x + 23, y + 15, shut ? 0xB0A090 : on ? RED : SOFT, 0);
        if (on) pen.image("roulette_contract_widgets", x + 83, y + 6, 16, 16, 106, 0, 256, 128);
    }
}
