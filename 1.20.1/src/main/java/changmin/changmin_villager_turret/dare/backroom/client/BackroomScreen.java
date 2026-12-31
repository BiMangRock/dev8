package changmin.changmin_villager_turret.dare.backroom.client;

import changmin.changmin_villager_turret.dare.Heroes;
import changmin.changmin_villager_turret.dare.backroom.Backroom;
import changmin.changmin_villager_turret.dare.backroom.Bet;
import changmin.changmin_villager_turret.dare.client.DareWindow;
import changmin.changmin_villager_turret.dare.client.Pen;
import changmin.changmin_villager_turret.dare.net.DareAsk;
import changmin.changmin_villager_turret.dare.net.DareNetwork;
import changmin.changmin_villager_turret.registry.ModItems;
import changmin.changmin_villager_turret.rewards.RewardsModule;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** 악마의 뒷방 창. 쪽은 웨이브 내기, 토큰 슬롯, 영웅 뽑기 셋입니다. 좌표는 도안과 같습니다. */
public class BackroomScreen extends DareWindow {

    private static final int INK = 0x3A2617;
    private static final int SOFT = 0x73532F;
    private static final int RED = 0xA3302B;
    private static final int LEAF = 0x2F6B2D;
    private static final int BROWN = 0x2A120A;
    /** 바퀴 셋이 차례로 멈추는 때(초) */
    private static final float[] STOPS = {1.0F, 1.5F, 2.1F};
    private static final float PULL_SECONDS = 0.9F;
    private static final float POP_SECONDS = 0.14F;

    private static final String[] TABS = {"bet", "reel", "pull"};
    private static int tab;
    private static int stakeIndex = 2;
    private static int betIndex;
    private static int grade;

    private CompoundTag data;
    /** 넣은 토큰의 번호. 비었으면 -1 */
    private final int[] picks = {-1, -1, -1};
    @Nullable
    private ItemStack reeled;
    private int reelRank;
    private float reelAt = -100.0F;
    private boolean reelWaiting;
    private int stopped;

    private List<ItemStack> pulled = List.of();
    private int[] ranks = {};
    private float pullAt = -100.0F;
    private boolean pullWaiting;
    private int shown;

    private BackroomScreen(CompoundTag data) {
        super("room.title", 308, 226);
        this.data = data;
    }

    public static void open(CompoundTag data) {
        if (Minecraft.getInstance().screen instanceof BackroomScreen screen) {
            screen.data = data;
            screen.reelWaiting = false;
            screen.pullWaiting = false;
            return;
        }
        Minecraft.getInstance().setScreen(new BackroomScreen(data));
    }

    public static void prize(CompoundTag news) {
        if (!(Minecraft.getInstance().screen instanceof BackroomScreen screen)) return;
        if (news.getString("Kind").equals("Reel")) {
            screen.reelWaiting = false;
            screen.reeled = ItemStack.of(news.getCompound("Item"));
            screen.reelRank = news.getInt("Rank");
            screen.reelAt = time();
            screen.stopped = 0;
            return;
        }
        screen.pullWaiting = false;
        ListTag items = news.getList("Items", Tag.TAG_COMPOUND);
        List<ItemStack> stacks = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) stacks.add(ItemStack.of(items.getCompound(i)));
        screen.pulled = stacks;
        screen.ranks = news.getIntArray("Ranks");
        screen.data.putInt("Dry", news.getInt("Dry"));
        screen.pullAt = time();
        screen.shown = 0;
    }

    private static float time() {
        return net.minecraft.Util.getMillis() / 1000.0F % 100000.0F;
    }

    private int have(Item item) {
        return this.minecraft.player.getInventory().countItem(item);
    }

    private boolean isRich(Item item, int count) {
        return this.minecraft.player.getAbilities().instabuild || this.have(item) >= count;
    }

    // ── 부품 ──

    private static void slot(Pen pen, int x, int y) {
        pen.nine(110, 150, 18, 18, x, y, 20, 20, 2);
    }

    private static void card(Pen pen, int x, int y, int width, int height, boolean on) {
        pen.rect(x, y, width, height, 0xFF24160E);
        pen.rect(x + 1, y + 1, width - 2, height - 2, on ? 0xFFE9B94A : 0xFFC9B07C);
        pen.rect(x + 2, y + 2, width - 4, height - 4, on ? 0xFFFBF0D2 : 0xFFECDCB4);
    }

    /** @param item 값으로 내는 것. 없으면 null */
    private void press(Pen pen, String label, int x, int y, int width, int height, boolean buy, @Nullable Item item, @Nullable Runnable action) {
        boolean over = this.area(x, y, width, height, action == null ? this::deny : () -> {
            sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F);
            action.run();
        }, List.of());
        int u = action == null ? 124 : (buy ? 0 : 124) + (over ? 62 : 0), v = action == null ? 88 : 66;
        pen.nine(u, v, 60, 20, x, y, width, height, 4);
        int wide = pen.width(label) + (item == null ? 0 : 15), left = x + (width - wide) / 2;
        if (item != null) {
            pen.item(new ItemStack(item), left, y + height / 2 - 7, 13);
            left += 15;
        }
        pen.text(label, left, y + (height - 8) / 2, WHITE, buy ? 0x1C2A1A : 0x4A2A15);
    }

    @Override
    protected void draw(Pen pen) {
        pen.image("backroom", 0, 0, 308, 226, 0, 0, 512, 256);
        pen.fit(tr("room.title"), 155, 9, 98, 0xFFDC62, 0x1A0A10);
        for (int i = 0; i < TABS.length; i++) {
            int index = i, x = 9 + i * 66;
            boolean over = this.area(x, 27, 64, 17, tab == i ? null : () -> {
                tab = index;
                sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F);
            }, List.of());
            pen.nine(tab == i ? 140 : over ? 70 : 0, 0, 68, 17, x, 27, 64, 17, 3);
            pen.fit(tr("room.tab." + TABS[i]), x + 32, 32, 58, tab == i ? INK : CREAM, tab == i ? 0 : BROWN);
        }
        Item money = tab == 2 ? ModItems.CONDENSED_EMERALD.get() : Items.EMERALD;
        pen.frame(248, 27, 52, 15, 0xFF0E060C, 0xFF2A1420);
        pen.item(new ItemStack(money), 250, 28, 13);
        pen.right(String.valueOf(this.have(money)), 296, 31, GOLD, 0);
        switch (tab) {
            case 0 -> this.bets(pen);
            case 1 -> this.reel(pen);
            default -> this.pull(pen);
        }
    }

    // ── 웨이브 내기 ──

    private void bets(Pen pen) {
        boolean placed = this.data.contains("Bet");
        CompoundTag bet = this.data.getCompound("Bet");
        if (placed) betIndex = bet.getInt("Kind");
        Bet[] bets = Bet.values();
        for (int i = 0; i < bets.length; i++) {
            int y = 48 + i * 41, index = i;
            boolean on = i == betIndex;
            this.area(10, y, 184, 38, placed ? null : () -> {
                betIndex = index;
                sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.2F);
            }, List.of());
            card(pen, 10, y, 184, 38, on);
            slot(pen, 15, y + 9);
            pen.icon(bets[i].icon, 17, y + 11, 16);
            pen.text(tr(bets[i].key()), 40, y + 9, INK, 0);
            pen.text(tr(bets[i].key() + ".text"), 40, y + 22, SOFT, 0);
            pen.right(tr("room.times", number(bets[i].times)), 188, y + 9, on ? RED : 0xA9762A, 0);
        }
        pen.nine(0, 170, 24, 24, 198, 48, 101, 72, 3);
        Pen.clip(this.left + 200, this.top + 50, 97, 68);
        pen.model("roulette/devil", "idle", seconds(), true, 226, 128, 24.0F, 20.0F);
        Pen.unclip();
        List<String> line = pen.wrap(tr(placed ? "room.watching" : "room.dare"), 48);
        for (int i = 0; i < Math.min(4, line.size()); i++) pen.text(line.get(i), 251, 60 + i * 11, CREAM, 0);

        card(pen, 198, 124, 101, 92, false);
        pen.text(tr("room.stake"), 204, 129, INK, 0);
        int stake = placed ? bet.getInt("Stake") : Bet.STAKES[stakeIndex];
        for (int i = 0; i < Bet.STAKES.length; i++) {
            int index = i, x = 203 + i * 23;
            boolean on = Bet.STAKES[i] == stake;
            this.area(x, 141, 22, 15, placed ? null : () -> {
                stakeIndex = index;
                sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.3F);
            }, List.of());
            pen.nine(on ? 140 : 0, 0, 68, 17, x, 141, 22, 15, 3);
            pen.center(String.valueOf(Bet.STAKES[i]), x + 11, 145, on ? INK : CREAM, on ? 0 : BROWN);
        }
        pen.text(tr("room.win"), 204, 163, SOFT, 0);
        pen.item(new ItemStack(Items.EMERALD), 258, 159, 14);
        pen.right(String.valueOf(bets[betIndex].prize(stake)), 294, 163, LEAF, 0);
        pen.text(tr("room.lose"), 204, 178, SOFT, 0);
        pen.right(tr("room.lose_count", stake), 294, 178, RED, 0);
        int state = this.data.getInt("State");
        String label = placed ? tr("room.placed") : state == 1 ? tr("room.need_miner") : state == 2 ? tr("room.fighting") : tr("room.go", stake);
        this.press(pen, label, 203, 193, 91, 19, true, placed || state != 0 ? null : Items.EMERALD,
                placed || state != 0 || !this.isRich(Items.EMERALD, stake) ? null : () -> DareNetwork.ask(DareAsk.Kind.BET, betIndex, stake));
    }

    private static String number(double value) {
        return new java.text.DecimalFormat("0.#").format(value);
    }

    // ── 토큰 슬롯머신 ──

    private static ItemStack token(int index, int grade) {
        return new ItemStack(Backroom.TOKENS.get(index).get(grade).get());
    }

    /** 이 토큰을 slot번 칸 말고 다른 칸에 넣고도 남은 수 */
    private int spare(int index, int slot) {
        int have = this.have(token(index, grade).getItem());
        for (int i = 0; i < this.picks.length; i++) if (i != slot && this.picks[i] == index) have--;
        return have;
    }

    private void fill() {
        Arrays.fill(this.picks, -1);
        for (int slot = 0; slot < this.picks.length; slot++) {
            int best = -1;
            for (int i = 0; i < Backroom.TOKENS.size(); i++) if (this.spare(i, slot) > 0 && (best < 0 || this.spare(i, slot) > this.spare(best, slot))) best = i;
            this.picks[slot] = best;
        }
    }

    /** 누를 때마다 가진 토큰 가운데 다음 것으로 */
    private void turn(int slot) {
        int from = this.picks[slot];
        for (int i = 1; i <= Backroom.TOKENS.size() + 1; i++) {
            int next = (from + 1 + i) % (Backroom.TOKENS.size() + 1) - 1;
            if (next >= 0 && this.spare(next, slot) < 1) continue;
            this.picks[slot] = next;
            break;
        }
        sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.4F);
    }

    private boolean isReeling() {
        return this.reelWaiting || time() - this.reelAt < STOPS[2] + 0.2F;
    }

    private void reel(Pen pen) {
        // 토큰을 다른 곳에 썼으면 칸에서도 뺍니다
        if (!this.reelWaiting) for (int i = 0; i < 3; i++) if (this.picks[i] >= 0 && this.spare(this.picks[i], i) < 1) this.picks[i] = -1;
        pen.rect(12, 58, 172, 130, 0xFF1A060A);
        pen.rect(13, 59, 170, 128, 0xFFC43A44);
        pen.rect(14, 60, 168, 126, 0xFF7D1826);
        pen.rect(16, 62, 164, 2, 0xFFE9B94A);
        pen.rect(16, 182, 164, 2, 0xFFE9B94A);
        pen.frame(40, 46, 116, 18, 0xFF1A060A, 0xFFE9B94A);
        pen.rect(41, 47, 114, 1, 0xFFFFF0A8);
        pen.fit(tr("room.machine"), 98, 51, 110, 0x5A1018, 0);
        boolean moving = this.isReeling();
        for (int i = 0; i < 11; i++) pen.rect(21 + i * 15, 67, 4, 4, (i + (moving ? (int) (time() * 10.0F) : 0)) % 2 == 0 ? 0xFFFF7A4A : 0xFFFFF0A8);
        for (int i = 0; i < 3; i++) this.drum(pen, i, 22 + i * 51);
        pen.frame(15, 107, 5, 9, 0xFF1A060A, 0xFFFFDC62);
        pen.frame(176, 107, 5, 9, 0xFF1A060A, 0xFFFFDC62);

        int filled = 0;
        for (int i = 0; i < 3; i++) {
            int slot = i, x = 22 + i * 22;
            boolean set = this.picks[i] >= 0;
            if (set) filled++;
            List<String> tip = set ? List.of(token(this.picks[i], grade).getHoverName().getString()) : List.of(tr("room.put"));
            this.area(x, 155, 20, 20, moving ? null : () -> this.turn(slot), tip);
            slot(pen, x, 155);
            if (set) pen.item(token(this.picks[i], grade), x + 2, 157, 16);
        }
        pen.text(tr("room.filled", filled), 92, 161, filled == 3 ? GOLD : CREAM, 0x3A0A12);

        float since = time() - this.reelAt;
        int dip = this.reelWaiting || since < 0.35F ? 26 : 0;
        pen.frame(183, 110, 10, 18, 0xFF1A060A, 0xFF6B6F78);
        pen.frame(186, 80 + dip, 5, 34 - dip, 0xFF1A060A, 0xFFA9B0BA);
        pen.frame(182, 68 + dip, 13, 13, 0xFF1A060A, 0xFFE03A44);
        pen.rect(184, 70 + dip, 3, 3, 0xFFFFB0B0);
        boolean ready = filled == 3 && !moving;
        Runnable go = () -> {
            this.reelWaiting = true;
            DareNetwork.ask(DareAsk.Kind.REEL, grade, this.picks[0] | this.picks[1] << 4 | this.picks[2] << 8);
        };
        this.area(182, 66, 14, 62, ready ? go : null, List.of());
        this.press(pen, tr("room.reel"), 12, 193, 84, 20, true, null, ready ? go : null);
        this.press(pen, tr("room.fill"), 100, 193, 92, 20, false, null, moving ? null : this::fill);
        this.odds(pen);
    }

    private void drum(Pen pen, int index, int x) {
        pen.rect(x - 2, 76, 50, 72, 0xFF1A060A);
        pen.rect(x - 1, 77, 48, 70, 0xFFE9B94A);
        pen.rect(x, 78, 46, 68, 0xFFEFE2C4);
        float since = time() - this.reelAt;
        boolean spinning = this.reelWaiting || since < STOPS[index];
        Pen.clip(this.left + x, this.top + 78, 46, 68);
        if (spinning) {
            float roll = time() * (11.0F + index);
            int first = (int) Math.floor(roll);
            for (int k = -1; k < 3; k++) {
                int which = Math.floorMod(first - k + index * 3, Backroom.TOKENS.size());
                pen.item(token(which, Math.floorMod(which + first, 3)), x + 11, Math.round(66 + (k + roll - first) * 34.0F), 24);
            }
        } else {
            if (this.stopped <= index && this.reeled != null && since < 5.0F) {
                this.stopped = index + 1;
                sound(SoundEvents.NOTE_BLOCK_HAT.value(), 0.7F + index * 0.15F);
                if (index == 2) sound(this.reelRank < 2 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.ITEM_PICKUP, this.reelRank == 0 ? 1.4F : 1.0F);
            }
            ItemStack stack = this.reeled == null ? new ItemStack(universal(2)) : this.reeled;
            float pop = this.reeled == null ? 0.0F : Math.max(0.0F, 1.0F - (since - STOPS[index]) * 5.0F);
            pen.item(stack, x + 7, 96 + Math.round(pop * 8.0F), 32);
            pen.item(token((index * 2 + 1) % Backroom.TOKENS.size(), 0), x + 11, 63, 24);
            pen.item(token((index * 2 + 4) % Backroom.TOKENS.size(), 0), x + 11, 137, 24);
        }
        Pen.unclip();
        pen.front();
        pen.rect(x, 78, 46, 14, 0x661A060A);
        pen.rect(x, 132, 46, 14, 0x661A060A);
        if (!spinning && index == 2 && this.reeled != null && since < 5.0F) {
            String text = this.reeled.getHoverName().getString() + " x" + this.reeled.getCount();
            int wide = Math.min(166, pen.width(text) + 12);
            pen.frame(98 - wide / 2, 127, wide, 16, 0xFFE9B94A, 0xF01A060A);
            pen.fit(text, 98, 131, wide - 8, this.reelRank < 2 ? GOLD : CREAM, 0);
        }
        pen.pop();
    }

    private static Item universal(int grade) {
        return (grade == 0 ? RewardsModule.UNIVERSAL_TOKEN_LOW : grade == 1 ? RewardsModule.UNIVERSAL_TOKEN_MID : RewardsModule.UNIVERSAL_TOKEN_HIGH).get();
    }

    /** 오른쪽 표. 위의 두 갈피로 넣을 토큰의 등급을 바꿉니다. */
    private void odds(Pen pen) {
        card(pen, 200, 48, 99, 168, false);
        for (int i = 0; i < Backroom.GRADES; i++) {
            int which = i, x = 204 + i * 46;
            this.area(x, 51, 45, 15, grade == i || this.isReeling() ? null : () -> {
                grade = which;
                Arrays.fill(this.picks, -1);
                sound(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F);
            }, List.of());
            pen.nine(grade == i ? 140 : 0, 0, 68, 17, x, 51, 45, 15, 3);
            pen.fit(tr("room.grade" + i), x + 22, 55, 41, grade == i ? INK : CREAM, grade == i ? 0 : BROWN);
        }
        int[] chances = this.data.getIntArray("Reel");
        int rest = 100 - Arrays.stream(chances).sum();
        int[] colors = {0xA02A9A, 0xB07A10, 0x4A5A66, SOFT};
        for (int i = 0; i < 4; i++) {
            ItemStack prize = Backroom.reward(grade, i);
            int y = 71 + i * 27;
            slot(pen, 205, y);
            pen.item(prize, 207, y + 2, 16);
            pen.fit(tr("room.universal" + universalGrade(prize), prize.getCount()), 262, y + 1, 66, INK, 0);
            pen.text((i < chances.length ? chances[i] : Math.max(0, rest)) + "%", 229, y + 12, colors[i], 0);
        }
        List<String> lines = pen.wrap(tr("room.universal_text"), 88);
        for (int i = 0; i < Math.min(3, lines.size()); i++) pen.text(lines.get(i), 206, 182 + i * 10, SOFT, 0);
    }

    private static int universalGrade(ItemStack stack) {
        return stack.is(universal(0)) ? 0 : stack.is(universal(1)) ? 1 : 2;
    }

    // ── 영웅 뽑기 ──

    private void pull(Pen pen) {
        pen.rect(8, 44, 186, 128, 0xFF24132E);
        for (int i = 0; i < 5; i++) pen.rect(10 + i * 37, 44, 1, 128, 0xFF321C3F);
        for (int i = 0; i < 9; i++) {
            int width = Math.min(21, 194 - (8 + i * 21));
            pen.rect(8 + i * 21, 44, width, 6, i % 2 == 0 ? 0xFFA92536 : 0xFF7D1826);
            pen.rect(8 + i * 21, 50, width, 2, 0xFFE9B94A);
        }
        float since = time() - this.pullAt;
        boolean waiting = this.pullWaiting || since < PULL_SECONDS;
        if (waiting || this.pulled.isEmpty()) this.stand(pen, waiting);
        else if (this.pulled.size() == 1) this.one(pen, since - PULL_SECONDS);
        else this.ten(pen, since - PULL_SECONDS);

        card(pen, 200, 48, 99, 124, false);
        pen.text(tr("room.chance"), 206, 54, INK, 0);
        pen.rect(205, 66, 89, 1, 0xFFC9B07C);
        int[] chances = this.data.getIntArray("Hero");
        int rest = 100 - Arrays.stream(chances).sum();
        ItemStack[] samples = {new ItemStack(Heroes.EGGS.get(0).get()), new ItemStack(RewardsModule.HERO_TICKET_HEALER.get()), new ItemStack(RewardsModule.GOLDEN_KEY.get()), new ItemStack(universal(1))};
        int[] colors = {RED, 0xA02A9A, 0xB07A10, SOFT};
        for (int i = 0; i < 4; i++) {
            int y = 70 + i * 25;
            slot(pen, 205, y);
            pen.item(samples[i], 207, y + 2, 16);
            pen.fit(tr("room.prize" + i), 262, y + 1, 66, INK, 0);
            pen.text((i < chances.length ? chances[i] : Math.max(0, rest)) + "%", 229, y + 11, colors[i], 0);
        }
        int pity = Math.max(1, this.data.getInt("Pity")), dry = Math.min(pity, this.data.getInt("Dry"));
        card(pen, 10, 176, 184, 40, false);
        pen.text(tr("room.until"), 16, 181, INK, 0);
        pen.right(dry + " / " + pity, 188, 181, RED, 0);
        pen.rect(16, 192, 172, 8, 0xFF3A2617);
        pen.rect(17, 193, 170 * dry / pity, 6, 0xFFE9B94A);
        pen.rect(17, 193, 170 * dry / pity, 2, 0xFFFFF0A8);
        pen.text(tr("room.pity", pity - dry), 16, 204, SOFT, 0);
        Item money = ModItems.CONDENSED_EMERALD.get();
        for (int i = 0; i < 2; i++) {
            int count = i == 0 ? 1 : 10;
            this.press(pen, tr("room.pull" + count), 200, 176 + i * 21, 99, 19, true, money, waiting || !this.isRich(money, count) ? null : () -> {
                this.pullWaiting = true;
                this.pulled = List.of();
                DareNetwork.ask(DareAsk.Kind.PULL, count, 0);
                sound(SoundEvents.ENCHANTMENT_TABLE_USE, 0.8F);
            });
        }
    }

    /** 알 하나가 받침 위에서 돌아가며 보입니다. 뽑는 동안에는 빠르게 바뀝니다. */
    private void stand(Pen pen, boolean fast) {
        int index = (int) (time() * (fast ? 14.0F : 0.6F)) % Heroes.EGGS.size();
        int bob = Math.round(Mth.sin(time() * (fast ? 24.0F : 2.4F)) * (fast ? 2.0F : 3.0F));
        glow(pen, 101, 108, 0xFFC850);
        pen.item(new ItemStack(Heroes.EGGS.get(index).get()), 77, 86 + bob, 48);
        pen.frame(66, 146, 70, 8, 0xFF1A060A, 0xFFE9B94A);
        pen.frame(74, 153, 54, 16, 0xFF1A060A, 0xFF7D1826);
        pen.fit(tr("room.prize0"), 101, 157, 50, 0xFFDC62, 0);
    }

    private static void glow(Pen pen, int x, int y, int color) {
        for (int r = 48; r >= 20; r -= 7) for (int k = -r; k <= r; k += 4) {
            int half = (int) Math.sqrt(r * r - k * k);
            pen.rect(x - half, y + k, half * 2, 4, 0x14000000 | color);
        }
    }

    private void one(Pen pen, float since) {
        ItemStack prize = this.pulled.get(0);
        boolean hero = this.ranks.length > 0 && this.ranks[0] == 0;
        this.cheer(1);
        glow(pen, 101, 100, hero ? 0xFFDC62 : this.ranks[0] == 1 ? 0xD070FF : 0x80A0C0);
        float pop = Math.min(1.0F, since / 0.25F);
        int size = Math.round(52.0F * pop * (1.0F + 0.25F * Mth.sin(pop * Mth.PI)));
        if (size > 2) pen.item(prize, 101 - size / 2, 98 - size / 2, size);
        String name = prize.getHoverName().getString() + (prize.getCount() > 1 ? " x" + prize.getCount() : "");
        pen.fit(name, 101, 132, 178, hero ? 0xFFDC62 : CREAM, 0x1A060A);
        if (hero) this.praise(pen);
    }

    private void ten(Pen pen, float since) {
        int now = Math.min(this.pulled.size(), 1 + (int) (since / POP_SECONDS));
        this.cheer(now);
        boolean hero = false;
        for (int i = 0; i < now; i++) {
            int x = 16 + i % 5 * 35, y = 58 + i / 5 * 38, rank = i < this.ranks.length ? this.ranks[i] : 3;
            hero |= rank == 0;
            pen.frame(x, y, 32, 34, rank == 0 ? 0xFFFFDC62 : rank == 1 ? 0xFFC46AE8 : rank == 2 ? 0xFFE9B94A : 0xFF5A4066, rank == 0 ? 0xFF6A4A10 : 0xFF33203F);
            ItemStack prize = this.pulled.get(i);
            this.area(x, y, 32, 34, null, List.of(prize.getHoverName().getString()));
            pen.item(prize, x + 4, y + 4, 24);
            if (prize.getCount() > 1) {
                pen.front();
                pen.right(String.valueOf(prize.getCount()), x + 30, y + 24, WHITE, 0x1A060A);
                pen.pop();
            }
        }
        if (hero && now == this.pulled.size()) this.praise(pen);
    }

    /** 하나씩 나올 때마다 소리를 냅니다. */
    private void cheer(int now) {
        if (now <= this.shown) return;
        this.shown = now;
        int rank = now - 1 < this.ranks.length ? this.ranks[now - 1] : 3;
        sound(rank == 0 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : rank == 1 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.ITEM_PICKUP, rank == 0 ? 1.0F : 0.9F + now * 0.05F);
    }

    private void praise(Pen pen) {
        pen.front();
        String text = tr("room.praise");
        int wide = Math.min(180, pen.width(text) + 12);
        pen.nine(0, 170, 24, 24, 101 - wide / 2, 148, wide, 18, 3);
        pen.fit(text, 101, 153, wide - 8, GOLD, 0);
        pen.pop();
    }
}
