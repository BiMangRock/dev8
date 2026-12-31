package changmin.changmin_villager_turret.dare.abyss.client;

import changmin.changmin_villager_turret.dare.abyss.AbyssRun;
import changmin.changmin_villager_turret.dare.abyss.Curse;
import changmin.changmin_villager_turret.dare.client.DareWindow;
import changmin.changmin_villager_turret.dare.client.Pen;
import changmin.changmin_villager_turret.dare.net.DareAsk;
import changmin.changmin_villager_turret.dare.net.DareNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/** 심연의 창: 문을 눌렀을 때의 안내, 저주 고르기, 5층마다 나오는 갈림길 */
public class AbyssScreen extends DareWindow {

    private static final int CARD = 84;
    private static final int GAP = 6;

    /** 문을 눌러 열었을 때 받은 것 */
    @Nullable
    private final CompoundTag gate;

    private AbyssScreen(@Nullable CompoundTag gate) {
        super("abyss.title", 4 * CARD + 3 * GAP + 20, 190);
        this.gate = gate;
    }

    static void open() {
        Minecraft.getInstance().setScreen(new AbyssScreen(null));
    }

    public static void gate(CompoundTag data) {
        Minecraft.getInstance().setScreen(new AbyssScreen(data));
    }

    @Override
    protected void draw(Pen pen) {
        if (AbyssView.isOn()) {
            if (AbyssView.needsMe() && AbyssView.step() == AbyssRun.Step.REST) this.choose(pen);
            else if (AbyssView.needsMe()) this.fork(pen);
            else this.curses(pen);
        } else if (this.gate != null) {
            this.enter(pen);
        } else {
            this.onClose();
        }
    }

    private void title(Pen pen, String text, String side) {
        pen.big(text, this.wide / 2, 10, 1.5F, LILAC, DARK);
        if (!side.isEmpty()) pen.right(side, this.wide - 12, 13, GOLD, DARK);
    }

    // ── 들어가기 ──

    private void enter(Pen pen) {
        int x = this.wide / 2 - 115;
        night(pen, x, 0, 230, 172);
        this.title(pen, tr("abyss.title"), "");
        int best = this.gate.getInt("Best");
        String name = this.gate.getString("Name");
        pen.center(best == 0 ? tr("abyss.no_best") : name.isEmpty() ? tr("abyss.best", best) : tr("abyss.best_by", best, name), this.wide / 2, 30, GOLD, DARK);
        pen.center(tr("abyss.mine", this.gate.getInt("Mine")), this.wide / 2, 42, DIM, 0);
        for (int i = 1; i <= 5; i++) {
            pen.rect(x + 14, 53 + i * 14, 4, 4, VIOLET);
            pen.text(tr("abyss.rule" + i), x + 23, 51 + i * 14, CREAM, 0);
        }
        int state = this.gate.getInt("State");
        this.button(pen, tr(state == 1 ? "abyss.go" : "abyss.wait"), this.wide / 2 - 60, 142, 120, 20, 0xFF7A35C8, state != 1 ? null : () -> {
            DareNetwork.ask(DareAsk.Kind.ENTER, this.gate.getInt("Gate"), 0);
            this.onClose();
        });
    }

    // ── 저주 고르기 ──

    private void choose(Pen pen) {
        List<Curse> offer = AbyssView.offer();
        int width = offer.size() * CARD + (offer.size() - 1) * GAP + 20;
        int x = (this.wide - width) / 2;
        night(pen, x, 0, width, 178);
        pen.big(tr("abyss.pick", AbyssView.floor()), this.wide / 2, 9, 1.5F, LILAC, DARK);
        pen.center(tr("abyss.pick_left", (int) Math.ceil(AbyssView.left() / 20.0F)), this.wide / 2, 26, DIM, 0);
        for (int i = 0; i < offer.size(); i++) this.card(pen, offer.get(i), i, x + 10 + i * (CARD + GAP), 38);
        pen.center(tr("abyss.stays"), this.wide / 2, 165, DIM, 0);
    }

    private void card(Pen pen, Curse curse, int index, int x, int y) {
        boolean over = this.area(x, y, CARD, 122, () -> {
            sound(net.minecraft.sounds.SoundEvents.WITCH_CELEBRATE, 1.2F);
            DareNetwork.ask(DareAsk.Kind.CURSE, AbyssView.villager(), index);
            this.onClose();
        }, List.of());
        pen.frame(x, y, CARD, 122, over ? 0xFFFFE08A : 0xFF5A3A80, over ? 0xFF3D2158 : 0xFF251538);
        pen.rect(x + CARD / 2 - 18, y + 5, 36, 36, 0xFF120A1C);
        pen.icon(curse.fx, x + CARD / 2 - 16, y + 7, 32);
        List<String> name = pen.wrap(curse.title().getString(), CARD - 8);
        int line = y + 45;
        for (int i = 0; i < Math.min(2, name.size()); i++, line += 10) pen.center(name.get(i), x + CARD / 2, line, over ? GOLD : CREAM, DARK);
        line += 2;
        List<String> text = pen.wrap(curse.text().getString(), Math.round((CARD - 8) / 0.75F));
        pen.push(x + CARD / 2.0D, line, 0.75F);
        for (int i = 0; i < Math.min(5, text.size()); i++) pen.center(text.get(i), 0, i * 10, 0xCDB6E0, 0);
        pen.pop();
        pen.rect(x + 6, y + 106, CARD - 12, 12, GREEN);
        pen.center(tr("abyss.bonus", curse.bonus), x + CARD / 2, y + 108, WHITE, 0x1C2A1A);
    }

    // ── 갈림길 ──

    private void fork(Pen pen) {
        int x = this.wide / 2 - 135;
        night(pen, x, 0, 270, 168);
        pen.big(tr("abyss.fork", AbyssView.floor() - 1), this.wide / 2, 9, 1.5F, LILAC, DARK);
        pen.center(tr("abyss.fork_left", (int) Math.ceil(AbyssView.left() / 20.0F)), this.wide / 2, 26, DIM, 0);
        for (int side = 0; side < 2; side++) {
            boolean deeper = side == 1;
            int px = x + 9 + side * 128;
            boolean over = this.area(px, 38, 124, 120, () -> {
                sound(net.minecraft.sounds.SoundEvents.UI_BUTTON_CLICK.value(), 1.0F);
                DareNetwork.ask(DareAsk.Kind.FORK, AbyssView.villager(), deeper ? 1 : 0);
                this.onClose();
            }, List.of());
            int edge = deeper ? 0xFFC04050 : 0xFFE6B23C;
            pen.frame(px, 38, 124, 120, over ? 0xFFFFFFFF : edge, deeper ? 0xFF2C0C14 : 0xFF332610);
            pen.center(tr(deeper ? "abyss.deeper_title" : "abyss.leave_title"), px + 62, 44, deeper ? 0xFF9D98 : GOLD, DARK);
            if (deeper) {
                doorway(pen, px + 38, 57, 48, 46);
                pen.center(tr("abyss.deeper_times", AbyssView.times() * 2), px + 62, 110, CREAM, DARK);
                pen.fit(tr("abyss.deeper_risk"), px + 62, 126, 116, 0xFF8A86, 0);
                if (AbyssView.floor() + 4 >= 10 && (AbyssView.floor() + 4) % 10 == 0) pen.fit(tr("abyss.deeper_boss"), px + 62, 140, 116, 0xFF8A86, 0);
            } else {
                pen.item(new ItemStack(changmin.changmin_villager_turret.rewards.RewardsModule.TREASURE_SACK.get()), px + 42, 58, 40);
                List<ItemStack> prizes = AbyssView.prizes();
                pen.rect(px + 5, 108, 114, 24, 0xFF1C140A);
                for (int i = 0; i < prizes.size(); i++) {
                    pen.item(prizes.get(i), px + 8 + i * 37, 112, 16);
                    pen.text("x" + AbyssView.amount(AbyssView.PRIZES[i]), px + 25 + i * 37, 117, CREAM, DARK);
                }
                pen.fit(tr("abyss.leave_text"), px + 62, 140, 116, 0xD9C08A, 0);
            }
        }
    }

    /** 일렁이는 심연의 문 */
    private static void doorway(Pen pen, int x, int y, int width, int height) {
        pen.rect(x, y, width, height, 0xFF150C24);
        for (int i = 0; i < 26; i++) pen.rect(x + (i * 37 + 5) % (width - 3), y + (i * 23 + 3) % (height - 3), 3, 3, i % 3 == 0 ? 0xFF6A2BC0 : 0xFF2A1840);
        pen.rect(x + 8, y + 8, width - 16, height - 8, 0xFF4A12A0);
        for (int i = 0; i < 14; i++) {
            float wave = (float) Math.sin(seconds() * 1.6F + i * 1.7F);
            pen.rect(x + 9 + i * 13 % (width - 24), y + 10 + Math.round((i * 11 % (height - 18)) + wave * 2.0F), 6, 2, i % 2 == 0 ? 0xFF8B3BFF : 0xFF6A1FE0);
        }
    }

    // ── 지금까지 쌓인 것 ──

    private void curses(Pen pen) {
        List<Curse> curses = AbyssView.curses();
        int rows = Math.max(1, (curses.size() + 9) / 10);
        int x = this.wide / 2 - 115;
        night(pen, x, 0, 230, 62 + rows * 21);
        pen.big(tr("abyss.now", AbyssView.floor()), this.wide / 2, 10, 1.5F, LILAC, DARK);
        pen.center(tr(curses.isEmpty() ? "abyss.no_curses" : "abyss.curses", curses.size(), curses.stream().mapToInt(curse -> curse.bonus).sum()), this.wide / 2, 30, GOLD, DARK);
        for (int i = 0; i < curses.size(); i++) {
            int cx = x + 11 + i % 10 * 21;
            int cy = 46 + i / 10 * 21;
            List<String> tip = new ArrayList<>();
            tip.add(curses.get(i).title().getString());
            tip.addAll(pen.wrap(curses.get(i).text().getString(), 170));
            boolean over = this.area(cx, cy, 19, 19, null, tip);
            pen.frame(cx, cy, 19, 19, over ? 0xFFFFE08A : 0xFF5A3A80, 0xFF120A1C);
            pen.icon(curses.get(i).fx, cx + 1, cy + 1, 16);
        }
    }
}
