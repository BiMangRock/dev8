package changmin.changmin_villager_turret.screens.client.window;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.RangePreview;
import changmin.changmin_villager_turret.screens.client.window.GuideBook.Entry;
import changmin.changmin_villager_turret.screens.client.window.GuideBook.Tab;
import changmin.changmin_villager_turret.screens.menu.WindowMenu;
import changmin.changmin_villager_turret.signs.SignsClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 📖 가이드북의 그림 도감. 터렛, 영웅, 함정, 적을 그림으로 골라 보고, 도움말 쪽에서는 놀이 방법을 읽고 표시를 켜고 끕니다.
 * 설명은 아이템 설명(tooltip.*)을 그대로 쓰므로, 아이템 설명을 고치면 도감도 함께 바뀝니다.
 */
public class GuideScreen extends TurretWindow<GuideScreen.Menu> {

    /** 서버와 주고받을 것이 없는 창이라 이름만 있는 메뉴입니다. */
    public static final class Menu extends WindowMenu {

        private Menu(Inventory inventory) {
            super(null, 0, inventory);
        }

        @Override
        public boolean stillValid(Player player) {
            return true;
        }
    }

    private static final int PAPER = 0xECDDB7;
    private static final int PAPER_DARK = 0xD9C493;
    private static final int TABS_WIDTH = 205;
    private static final int LINES = 4;
    private static final int HELP_LINES = 11;

    /** 다시 열어도 보던 쪽이 나옵니다. */
    private static Tab tab = Tab.TURRET;
    private static final Map<Tab, Integer> CHOSEN = new EnumMap<>(Tab.class);

    private final Map<String, Entity> models = new HashMap<>();
    private int page;

    private GuideScreen(Menu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static void open() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.setScreen(new GuideScreen(new Menu(mc.player.getInventory()), mc.player.getInventory(), new TranslatableComponent("item.changmin_villager_turret.guide_book")));
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        this.models.values().forEach(entity -> entity.tickCount++);
    }

    // ── 창 전체 ──

    @Override
    protected void draw() {
        background("upgrade");
        center(guide("title"), 86, 140, 11, WHITE, BROWN_SHADOW);
        rect(8, 122, 84, 97, PAPER);
        // 언어마다 글자 길이가 달라서, 남는 자리를 다섯 단추에 고르게 나눕니다
        int spare = TABS_WIDTH;
        for (Tab next : Tab.values()) spare -= width(guide("tab." + next.id)) + 1;
        int x = 95;
        for (Tab next : Tab.values()) x = tab(x, 28, width(guide("tab." + next.id)) + spare / Tab.values().length, guide("tab." + next.id), tab == next, () -> show(next));
        if (tab == Tab.HELP) help();
        else catalog();
    }

    private void show(Tab next) {
        tab = next;
        this.page = 0;
        resetSpin();
    }

    private void choose(int index) {
        CHOSEN.put(tab, index);
        this.page = 0;
        resetSpin();
    }

    private static int chosen() {
        return CHOSEN.getOrDefault(tab, 0);
    }

    // ── 도감 ──

    private void catalog() {
        List<Entry> entries = GuideBook.of(tab);
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            int x = 104 + i % 6 * 33;
            int y = 51 + i / 6 * 38;
            int index = i;
            boolean on = i == chosen();
            boolean over = area(x, y, 26, 26, click(() -> choose(index)), entry.name());
            (on ? WindowArt.NODE_OWN : over ? WindowArt.NODE_OPEN_HOVER : WindowArt.NODE_OPEN).stretch(this.pose, x, y, 26, 26, 4);
            item(new ItemStack(entry.item()), x + 5, y + 5);
            if (on) WindowArt.SELECT.stretch(this.pose, x - 2, y - 2, 30, 30, 6);
        }
        Entry entry = entries.get(Math.min(chosen(), entries.size() - 1));
        portrait(entry);
        facts(entry);
        description(entry);
    }

    private Entity entity(Entry entry) {
        return this.models.computeIfAbsent(entry.id(), id -> entry.type().create(this.minecraft.level));
    }

    private void portrait(Entry entry) {
        if (entity(entry) instanceof LivingEntity living) model(living, 8, 29, 84, 92);
        else item(new ItemStack(entry.item()), 26, 42, 48);
    }

    private void facts(Entry entry) {
        List<String> name = wrap(entry.name(), 78);
        int top = name.size() > 1 ? 125 : 130;
        for (int i = 0; i < Math.min(2, name.size()); i++) center(i == 1 && name.size() > 2 ? fit(name.get(1) + " " + name.get(2), 78) : name.get(i), 8, 84, top + i * 10, INK);

        List<String[]> facts = new ArrayList<>();
        facts.add(new String[]{guide(tab == Tab.FOE ? "when" : "from"), tab == Tab.FOE ? guide("stage", entry.stage()) : guide("from." + entry.from())});
        if (entity(entry) instanceof LivingEntity living) facts.add(new String[]{guide("health"), String.valueOf(Math.round(living.getMaxHealth()))});
        double range = tab == Tab.FOE ? 0.0D : RangePreview.defaultRange(entry.type());
        if (tab == Tab.FOE) facts.add(new String[]{guide("kind"), guide(entry.boss() ? "kind.boss" : "kind.foe")});
        else if (range > 0.0D) facts.add(new String[]{guide("range"), guide("blocks", number(Math.round(range * 10.0D) / 10.0D))});
        for (int i = 0; i < facts.size(); i++) {
            int y = 148 + i * 24;
            text(facts.get(i)[0], 13, y, SOFT);
            rect(12, y + 9, 76, 12, PAPER_DARK);
            String value = facts.get(i)[1];
            text(fit(value, 72), 14, y + 11, INK);
            if (width(value) > 72) area(12, y + 9, 76, 12, null, value);
        }
    }

    private void description(Entry entry) {
        List<String> lines = new ArrayList<>();
        List<String> full = lines(entry, 198);
        boolean paged = full.size() > LINES;
        lines.addAll(paged ? lines(entry, 168) : full);
        int summary = wrap(entry.summary(), paged ? 168 : 198).size();
        int pages = pages(lines.size(), LINES);
        this.page = Math.min(this.page, pages - 1);
        for (int i = 0; i < LINES && this.page * LINES + i < lines.size(); i++) {
            int index = this.page * LINES + i;
            text(lines.get(index), 101, 175 + i * 11, index < summary ? INK : SOFT);
        }
        if (paged) pager(274, 199, pages);
    }

    private List<String> lines(Entry entry, int width) {
        List<String> lines = new ArrayList<>(wrap(entry.summary(), width));
        for (String line : entry.detail()) lines.addAll(wrap(line, width));
        return lines;
    }

    private static int pages(int lines, int each) {
        return Math.max(1, (lines + each - 1) / each);
    }

    /** 다음 쪽으로 넘기는 단추. 마지막에서는 처음으로 돌아갑니다. */
    private void pager(int x, int y, int pages) {
        int color = plainButton(x, y, 28, 16, () -> this.page = (this.page + 1) % pages);
        center((this.page + 1) + "/" + pages, x, 28, y + 4, color, PLAIN_SHADOW);
    }

    // ── 도움말 ──

    private void help() {
        List<String> topics = GuideBook.HELP;
        int chosen = Math.min(chosen(), topics.size() - 1);
        portrait(GuideBook.of(Tab.TURRET).get(0));
        for (int i = 0; i < topics.size(); i++) {
            int index = i;
            int y = 124 + i * 12;
            boolean over = area(8, y, 84, 12, i == chosen ? null : click(() -> choose(index)));
            if (i == chosen || over) rect(10, y, 80, 12, i == chosen ? PAPER_DARK : 0xE3D1A5);
            text(fit(help(topics.get(i), "title"), 76), 13, y + 2, i == chosen ? INK : SOFT);
        }

        List<String> lines = new ArrayList<>();
        for (String line : help(topics.get(chosen), "text").split("\n")) lines.addAll(line.isEmpty() ? List.of("") : wrap(line, 192));
        text(help(topics.get(chosen), "title"), 104, 51, GOLD, 0x11302E);
        int each = HELP_LINES - 2;
        int pages = pages(lines.size(), each);
        this.page = Math.min(this.page, pages - 1);
        for (int i = 0; i < each && this.page * each + i < lines.size(); i++) text(lines.get(this.page * each + i), 104, 66 + i * 11, CREAM, 0x11302E);
        if (pages > 1) pager(270, 47, pages);

        option("boss", SignsClientConfig.BOSS_BAR, 101, 190);
        option("hero", SignsClientConfig.HERO_LIST, 101, 204);
        option("damage", SignsClientConfig.DAMAGE_NUMBERS, 204, 190);
        option("foes", SignsClientConfig.FOE_BARS, 204, 204);
    }

    private static String help(String topic, String part) {
        return plain("guide.changmin_villager_turret.help." + topic + "." + part);
    }

    /** 표시 하나를 켜고 끄는 줄 */
    private void option(String id, ForgeConfigSpec.BooleanValue value, int x, int y) {
        area(x, y - 1, 98, 13, click(() -> {
            value.set(!value.get());
            value.save();
        }));
        (value.get() ? WindowArt.BOX_ON : WindowArt.BOX).draw(this.pose, x, y);
        text(guide("option." + id), x + 16, y + 2, INK);
    }

    // ── 글 ──

    private static String guide(String key, Object... args) {
        String full = "guide." + changmin_villager_turret.MODID + "." + key;
        return args.length == 0 ? plain(full) : I18n.get(full, args);
    }

}
