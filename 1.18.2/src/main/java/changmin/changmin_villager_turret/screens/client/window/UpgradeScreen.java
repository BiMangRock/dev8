package changmin.changmin_villager_turret.screens.client.window;

import net.minecraft.client.gui.GuiComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.multiplayer.PlayerInfo;
import java.util.function.IntFunction;
import java.util.UUID;
import changmin.changmin_villager_turret.screens.net.FriendState;
import changmin.changmin_villager_turret.screens.net.ChangeFriend;
import changmin.changmin_villager_turret.feature.turret.common.TurretFriends.Person;
import changmin.changmin_villager_turret.feature.turret.common.TurretFriends;
import changmin.changmin_villager_turret.combat.carry.HeroPost;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity;
import changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity.Kind;
import changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity.Upgrade;
import changmin.changmin_villager_turret.screens.client.window.UpgradeBook.Entry;
import changmin.changmin_villager_turret.screens.client.window.UpgradeBook.Style;
import changmin.changmin_villager_turret.screens.menu.Payment;
import changmin.changmin_villager_turret.screens.menu.UpgradeMenu;
import changmin.changmin_villager_turret.screens.net.BuyUpgrade;
import changmin.changmin_villager_turret.screens.net.ScreensNetwork;
import changmin.changmin_villager_turret.screens.net.SwitchCarry;
import changmin.changmin_villager_turret.screens.net.UpgradeState;
import changmin.changmin_villager_turret.screens.wave.TurretStats;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 터렛 업그레이드 창.
 * 보통 터렛은 묶음별 칸, 골렘 터렛은 이어진 테크트리로 보이고, 마지막 쪽은 전투 기록입니다.
 */
public class UpgradeScreen extends TurretWindow<UpgradeMenu> {

    private enum Tab { MAIN, COMMON, RECORD, FRIENDS }

    /** 한 번 눌러 몇 번을 살지 */
    private enum Bundle {
        ONE(1, 13), TEN(10, 17), ALL(UpgradeMenu.MAX_TIMES, 25);

        private final int times;
        private final int width;

        Bundle(int times, int width) {
            this.times = times;
            this.width = width;
        }
    }

    private static final String[] ROMAN = {"I", "II", "III", "IV", "V"};

    private static final int DETAIL_X = 101;
    private static final int DETAIL_WIDTH = 198;
    private static final int DETAIL_BUTTON_Y = 201;

    // 친구
    private static final int FRIENDS_TOP = 48;
    private static final int FRIENDS_BOTTOM = 167;
    private static final int PERSON_HEIGHT = 22;
    private static final int HEAD_HEIGHT = 13;

    // 테크트리: 다섯 단계가 가로로 놓이고, 두 루트는 소환 II와 III 사이에서 갈라집니다.
    private static final int TREE_X = 101;
    private static final int TREE_STEP = 32;
    private static final int ROUTE_A_Y = 49;
    private static final int SUMMON_Y = 79;
    private static final int ROUTE_B_Y = 109;
    private static final int ENCHANT_Y = 141;

    /** 골렘 업그레이드 단계마다의 아이콘 */
    private static final Map<String, String[]> STAGE_ICONS = Map.ofEntries(
            Map.entry("shield", new String[]{"health", "invuln", "thorns", "weight", "giant_guard"}),
            Map.entry("destroy", new String[]{"damage", "flame", "knockback", "slam", "giant_break"}),
            Map.entry("enchant", new String[]{"damage", "flame", "knockback", "reduction", "enchant_all"}),
            Map.entry("potion", new String[]{"potion", "potion_weak", "throw_speed", "potion_wither", "potion_rage"}),
            Map.entry("frost", new String[]{"frost", "throw_speed", "freeze", "pierce", "blizzard"}),
            Map.entry("speed", same("move_speed")), Map.entry("firerate", same("throw_speed")),
            Map.entry("knockback", same("knockback")), Map.entry("health", same("health")));

    /**
     * 아래 설명 칸에 보일 내용
     *
     * @param room  앞으로 더 살 수 있는 횟수. 한꺼번에 살 수 없는 것이면 0
     * @param later 몇 번을 산 다음의 값
     */
    private record Detail(String title, String text, @Nullable String now, @Nullable String next, @Nullable String done, @Nullable String locked,
                          String offer, boolean warnRoute, int room, @Nullable IntFunction<String> later) {}

    /** 한 가지 방법으로 낼 때 살 횟수와 그 값의 합 */
    private record Quote(int times, List<ItemStack> cost, boolean enough) {}

    /** 친구 쪽의 한 줄. person이 없으면 제목이나 안내 */
    private record FriendRow(@Nullable Person person, String text, boolean friend) {
        private int height() {
            return this.person == null ? HEAD_HEIGHT : PERSON_HEIGHT + 1;
        }
    }

    private record Link(WindowArt art, int x, int y, int width, int height) {}

    private Tab tab = Tab.MAIN;
    /** 고른 칸. 보통 터렛은 항목 id, 골렘은 "id:단계(0부터)" */
    @Nullable
    private String selected;
    /** 루트를 고르기 전에 한 번 더 묻는 중인 단추 */
    @Nullable
    private String sure;
    @Nullable
    private UpgradeState state;
    private List<MerchantOffer> offers = List.of();
    private Bundle bundle = Bundle.ONE;
    @Nullable
    private FriendState friends;
    private int friendScroll;

    public UpgradeScreen(UpgradeMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    private static String[] same(String icon) {
        String[] icons = new String[GolemTurretEntity.MAX_LEVEL];
        Arrays.fill(icons, icon);
        return icons;
    }

    public static void receive(UpgradeState message) {
        if (Minecraft.getInstance().screen instanceof UpgradeScreen screen && screen.menu.containerId == message.containerId()) {
            screen.state = message;
        }
    }

    public static void receive(FriendState message) {
        if (Minecraft.getInstance().screen instanceof UpgradeScreen screen && screen.menu.containerId == message.containerId()) {
            screen.friends = message;
        }
    }

    // ── 창 전체 ──

    @Override
    protected void draw() {
        AbstractTurretEntity turret = this.menu.turret();
        background("upgrade");
        if (turret == null) return;
        this.offers = turret.previewOffers();
        if (this.selected == null) selectFirst(turret);

        center(turret.getType().getDescription().getString(), 86, 140, 11, WHITE, BROWN_SHADOW);
        model(turret, 8, 29, 84, 92);
        drawCarry();
        drawStatus(turret);
        drawPurse(turret);
        drawTabs(turret);
        if (this.tab == Tab.RECORD) {
            drawRecord(turret);
            return;
        }
        if (this.tab == Tab.FRIENDS) {
            drawFriends();
            return;
        }
        if (!(turret instanceof GolemTurretEntity golem)) drawGroups(turret);
        else if (this.tab == Tab.COMMON) drawCommon(golem);
        else drawTree(golem);
        Detail detail = turret instanceof GolemTurretEntity golem ? golemDetail(golem) : detail(turret);
        if (detail != null) drawDetail(detail);
    }

    /** 고정과 이동을 바꾸는 단추 */
    private void drawCarry() {
        if (this.state == null) return;
        boolean on = this.state.carryOn();
        // 영웅은 늘 움직이므로 이 단추는 지킬 자리의 범위만 넓힙니다
        String key = this.menu.turret() instanceof HeroPost.Holder ? "carry.hero." : "carry.";
        String label = tr(key + (on ? "on" : "off"));
        int width = width(label) + (this.state.carryUnlocked() ? 10 : 20);
        int x = 89 - width;
        int color = plainButton(x, 104, width, 15, this.state.carryUnlocked() ? () -> ScreensNetwork.sendToServer(new SwitchCarry(this.menu.containerId, !on)) : null);
        text(label, x + 5, 108, color, PLAIN_SHADOW);
        if (!this.state.carryUnlocked()) WindowArt.LOCK.draw(this.pose, x + width - 12, 107);
        String tip = !this.state.carryUnlocked() ? tr(key + "locked", this.state.carryLevel()) : tr(key + (on ? "on.tip" : "off.tip"), this.state.carryRange());
        area(x, 104, width, 15, null, tip);
    }

    private void drawStatus(AbstractTurretEntity turret) {
        int needed = Math.max(1, turret.getNeededXp());
        int xp = Math.min(turret.getXp(), needed);
        text(tr("level", turret.getTurretLevel()), 13, 133, INK);
        String progress = xp + "/" + needed;
        text(progress, 88 - width(progress), 133, SOFT);
        WindowArt.BAR_XP.draw(this.pose, 13, 144, Math.round(74.0F * xp / needed));
        text(tr("health"), 13, 152, INK);
        String health = Mth.ceil(turret.getHealth()) + "/" + Mth.ceil(turret.getMaxHealth());
        text(health, 88 - width(health), 152, SOFT);
        WindowArt.BAR_HP.draw(this.pose, 13, 162, Math.round(74.0F * Mth.clamp(turret.getHealth() / turret.getMaxHealth(), 0.0F, 1.0F)));
    }

    /** 가진 토큰과 재료 */
    private void drawPurse(AbstractTurretEntity turret) {
        List<Item> purse = new ArrayList<>(tokens(turret));
        purse.addAll(List.of(Items.IRON_INGOT, Items.GOLD_INGOT, Items.EMERALD));
        for (int i = 0; i < purse.size(); i++) {
            int x = 15 + i % 3 * 26;
            int y = i < 3 ? 174 : 198;
            int have = have(purse.get(i));
            stack(new ItemStack(purse.get(i)), have, x, y, false, true);
            if (have == 0) veil(x, y, 16, 16, 0x9ECDB483);
        }
    }

    private static List<Item> tokens(AbstractTurretEntity turret) {
        if (turret instanceof GolemTurretEntity golem) return List.of(golem.tokens());
        UpgradeBook.Page page = UpgradeBook.of(turret);
        return page.groups().isEmpty() ? List.of() : List.of(page.low(), page.mid(), page.high());
    }

    private void drawTabs(AbstractTurretEntity turret) {
        List<Tab> tabs = new ArrayList<>(List.of(Tab.MAIN));
        if (turret instanceof GolemTurretEntity g && g.upgrades().stream().anyMatch(u -> u.kind() == Kind.COMMON)) tabs.add(Tab.COMMON);
        tabs.add(Tab.RECORD);
        if (this.friends != null && !this.friends.owner().isEmpty()) tabs.add(Tab.FRIENDS);
        int width = tabs.size() > 3 ? 51 : 68;
        int x = 95;
        for (Tab each : tabs) {
            String label = tr(switch (each) {
                case MAIN -> turret instanceof GolemTurretEntity ? "tab.tree" : "tab.upgrades";
                case COMMON -> "tab.common";
                case RECORD -> "tab.record";
                case FRIENDS -> "tab.friends";
            });
            x = tab(x, 28, width, fit(label, width - 4), this.tab == each, () -> show(each));
        }
    }

    private void show(Tab next) {
        this.tab = next;
        this.friendScroll = 0;
        select(null);
    }

    private void select(@Nullable String key) {
        this.selected = key;
        this.sure = null;
    }

    /** 처음에는 지금 살 수 있는 칸을 골라 둡니다. */
    private void selectFirst(AbstractTurretEntity turret) {
        if (this.tab == Tab.RECORD || this.tab == Tab.FRIENDS) return;
        if (!(turret instanceof GolemTurretEntity golem)) {
            List<List<Entry>> groups = UpgradeBook.of(turret).groups();
            if (!groups.isEmpty()) select(groups.get(0).get(0).id());
            return;
        }
        List<Upgrade> lines = golem.upgrades().stream().filter(u -> (u.kind() == Kind.COMMON) == (this.tab == Tab.COMMON)).toList();
        Upgrade first = lines.stream().filter(u -> u.kind() == Kind.ROUTE && golem.up(u.id()) > 0 && golem.up(u.id()) < GolemTurretEntity.MAX_LEVEL).findFirst()
                .or(() -> lines.stream().filter(u -> stage(golem, u, golem.up(u.id()) + 1) == NodeState.OPEN).findFirst())
                .orElse(lines.get(0));
        select(key(first, Math.min(GolemTurretEntity.MAX_LEVEL - 1, golem.up(first.id()))));
    }

    // ── 값 ──

    /** 이 업그레이드를 살 수 있는 방법들 (토큰, 재료) */
    private List<List<ItemStack>> costs(String type) {
        List<List<ItemStack>> costs = new ArrayList<>();
        for (MerchantOffer offer : UpgradeMenu.matching(this.offers, type)) costs.add(Payment.costOf(offer));
        return costs;
    }

    private boolean affordable(String type) {
        return costs(type).stream().anyMatch(cost -> enough(cost, 1));
    }

    // ── 보통 터렛 ──

    private static String name(AbstractTurretEntity turret, String id) {
        return plain(nameKey(turret, id));
    }

    private static String nameKey(AbstractTurretEntity turret, String id) {
        return "changmin_villager_turret.upgrade." + turret.getType().getRegistryName().getPath() + "." + id;
    }

    private void drawGroups(AbstractTurretEntity turret) {
        List<List<Entry>> groups = UpgradeBook.of(turret).groups();
        if (groups.size() > 3) {
            int[][] places = {{101, 47}, {101, 87}, {203, 87}, {101, 127}};
            for (int i = 0; i < groups.size(); i++) {
                List<Entry> group = groups.get(i);
                int x = places[i][0];
                int y = places[i][1];
                text(name(turret, "group" + i), x, y, DIM);
                spine(x, y + 12, group.size(), 25.5F);
                for (int j = 0; j < group.size(); j++) entryNode(turret, group.get(j), Math.round(x + j * 25.5F), y + 12);
            }
            return;
        }
        for (int i = 0; i < groups.size(); i++) {
            List<Entry> group = groups.get(i);
            int y = groups.size() == 3 ? 50 + i * 39 : 60 + i * 52;
            int step = group.size() > 3 ? 38 : 50;
            List<String> lines = wrap(name(turret, "group" + i), 44);
            for (int j = 0; j < lines.size(); j++) text(lines.get(j), 101, y + 12 - lines.size() * 5 + j * 10, DIM);
            spine(150, y, group.size(), step);
            for (int j = 0; j < group.size(); j++) {
                entryNode(turret, group.get(j), 150 + j * step, y);
                center(name(turret, group.get(j).id()), 150 + j * step - 14, 50, y + 25, CREAM);
            }
        }
    }

    private void spine(int x, int y, int count, float step) {
        if (count > 1) WindowArt.LINK_OFF.link(this.pose, x + 11, y + 9, Math.round((count - 1) * step), 4);
    }

    private void entryNode(AbstractTurretEntity turret, Entry entry, int x, int y) {
        int level = entry.level().applyAsInt(turret);
        boolean switchable = entry.style() == Style.TOGGLE || entry.style() == Style.RADIO;
        NodeState state = entry.isMax(level) ? NodeState.MAX : level > 0 ? NodeState.OWN
                : entry.needLevel() > turret.getTurretLevel() ? NodeState.LOCK : NodeState.OPEN;
        boolean up = !switchable && state != NodeState.MAX || entry.style() == Style.TOGGLE && level == 0;
        String badge = switchable || entry.max() == 1 || level == 0 ? "" : String.valueOf(level);
        node(state, entry.icon(), x, y, entry.id().equals(this.selected), badge, name(turret, entry.id()),
                up && state != NodeState.LOCK && affordable(entry.offer().apply(turret)), flashing(entry.id()), () -> select(entry.id()));
    }

    @Nullable
    private Detail detail(AbstractTurretEntity turret) {
        Entry entry = UpgradeBook.of(turret).groups().stream().flatMap(List::stream).filter(e -> e.id().equals(this.selected)).findFirst().orElse(null);
        if (entry == null) return null;
        int level = entry.level().applyAsInt(turret);
        boolean full = entry.isMax(level) && entry.style() != Style.TOGGLE;
        String now = entry.value().apply(turret).apply(level);
        String next = full ? null : entry.value().apply(turret).apply(entry.style() == Style.TOGGLE && level > 0 ? 0 : level + 1);
        String done = !full ? null : tr(entry.style() == Style.RADIO ? "in_use" : entry.max() == 1 ? "learned" : "max");
        String locked = level == 0 && entry.needLevel() > turret.getTurretLevel() ? tr("need_level", entry.needLevel()) : null;
        return new Detail(name(turret, entry.id()), plain(nameKey(turret, entry.id()) + ".desc"), now, next, done, locked, entry.offer().apply(turret), false,
                room(entry, level), times -> entry.value().apply(turret).apply(level + times));
    }

    /** 앞으로 몇 번을 더 살 수 있는지. 켜고 끄는 것과 한 번 배우면 끝나는 것은 한꺼번에 사지 않습니다. */
    private static int room(Entry entry, int level) {
        boolean many = entry.style() == Style.LEVELS && entry.max() != 1 || entry.style() == Style.REPEAT && !entry.id().equals("xp_discount");
        return !many ? 0 : entry.max() == 0 ? UpgradeMenu.MAX_TIMES : Math.min(UpgradeMenu.MAX_TIMES, entry.max() - level);
    }

    // ── 골렘 터렛 ──

    private static String key(Upgrade upgrade, int stage) {
        return upgrade.id() + ":" + stage;
    }

    /** @param stage 1부터 */
    private static NodeState stage(GolemTurretEntity golem, Upgrade upgrade, int stage) {
        if (golem.up(upgrade.id()) >= stage) return stage == GolemTurretEntity.MAX_LEVEL ? NodeState.MAX : NodeState.OWN;
        if (upgrade.kind() == Kind.ROUTE && !golem.route().isEmpty() && !golem.route().equals(upgrade.route())) return NodeState.SHUT;
        return golem.up(upgrade.id()) == stage - 1 && golem.lockReason(upgrade, stage) == null ? NodeState.OPEN : NodeState.LOCK;
    }

    private static Upgrade find(GolemTurretEntity golem, Kind kind, @Nullable String route) {
        return golem.upgrades().stream().filter(u -> u.kind() == kind && (route == null || route.equals(u.route()))).findFirst().orElseThrow();
    }

    private void drawTree(GolemTurretEntity golem) {
        Upgrade summon = find(golem, Kind.SUMMON, null);
        Upgrade enchant = find(golem, Kind.ENCHANT, null);
        Upgrade routeA = find(golem, Kind.ROUTE, "A");
        Upgrade routeB = find(golem, Kind.ROUTE, "B");

        List<Link> links = new ArrayList<>();
        for (int i = 0; i < 4; i++) links.add(new Link(link(golem, summon, i + 2), column(i), SUMMON_Y + 9, TREE_STEP, 4));
        routeLinks(golem, summon, routeA, ROUTE_A_Y, links);
        routeLinks(golem, summon, routeB, ROUTE_B_Y, links);
        for (int i = 0; i < 5; i++) links.add(new Link(link(golem, enchant, i + 1), column(i), SUMMON_Y + 9, 4, ENCHANT_Y - SUMMON_Y));
        links.sort(Comparator.comparing(link -> link.art == WindowArt.LINK_ON)); // 배운 줄이 위로
        for (Link link : links) link.art.link(this.pose, link.x, link.y, link.width, link.height);

        stages(golem, summon, 0.0F, SUMMON_Y);
        stages(golem, routeA, 1.5F, ROUTE_A_Y);
        stages(golem, routeB, 1.5F, ROUTE_B_Y);
        stages(golem, enchant, 0.0F, ENCHANT_Y);

        routeName(golem, routeA, ROUTE_A_Y);
        routeName(golem, routeB, ROUTE_B_Y);
        int right = TREE_X + Math.round(4.9F * TREE_STEP) + 4;
        text(name(golem, summon.id()), right, SUMMON_Y + 7, CREAM);
        text(name(golem, enchant.id()), right, ENCHANT_Y + 7, CREAM);
    }

    private static int column(float index) {
        return Math.round(TREE_X + index * TREE_STEP + 9);
    }

    /** 이 단계로 이어지는 줄의 모양 */
    private static WindowArt link(GolemTurretEntity golem, Upgrade upgrade, int stage) {
        return golem.up(upgrade.id()) >= stage ? WindowArt.LINK_ON : stage(golem, upgrade, 1) == NodeState.SHUT ? WindowArt.LINK_SHUT : WindowArt.LINK_OFF;
    }

    private static void routeLinks(GolemTurretEntity golem, Upgrade summon, Upgrade route, int y, List<Link> links) {
        int top = Math.min(y, SUMMON_Y) + 9;
        int height = Math.abs(y - SUMMON_Y) + 4;
        links.add(new Link(link(golem, route, 1), column(1), top, 4, height));
        links.add(new Link(link(golem, route, 1), column(1), y + 9, TREE_STEP / 2, 4));
        for (int i = 0; i < 4; i++) links.add(new Link(link(golem, route, i + 2), column(i + 1.5F), y + 9, TREE_STEP, 4));
        for (int i = 0; i < 3; i++) { // 루트 단계가 다음 소환 단계를 엽니다.
            boolean on = golem.up(route.id()) > i && golem.up(summon.id()) >= i + 3;
            WindowArt off = stage(golem, route, 1) == NodeState.SHUT ? WindowArt.LINK_SHUT : WindowArt.LINK_OFF;
            links.add(new Link(on ? WindowArt.LINK_ON : off, column(i + 2), top, 4, height));
        }
    }

    private void routeName(GolemTurretEntity golem, Upgrade route, int y) {
        String[] words = name(golem, route.id()).split(" ");
        for (int i = 0; i < words.length; i++) {
            text(words[i], TREE_X + 12, y + 2 + i * 10, stage(golem, route, 1) == NodeState.SHUT ? SHUT : CREAM);
        }
    }

    private void stages(GolemTurretEntity golem, Upgrade upgrade, float column, int y) {
        for (int i = 0; i < GolemTurretEntity.MAX_LEVEL; i++) stageNode(golem, upgrade, i, Math.round(TREE_X + (column + i) * TREE_STEP), y);
    }

    private void stageNode(GolemTurretEntity golem, Upgrade upgrade, int index, int x, int y) {
        NodeState state = stage(golem, upgrade, index + 1);
        String icon = upgrade.kind() == Kind.SUMMON ? golem.getType().getRegistryName().getPath().startsWith("snow") ? "summon_snow" : "summon_iron"
                : STAGE_ICONS.get(upgrade.id())[index];
        node(state, icon, x, y, key(upgrade, index).equals(this.selected), ROMAN[index], name(golem, upgrade.id()) + " " + ROMAN[index],
                state == NodeState.OPEN && affordable(upgrade.id()), flashing(key(upgrade, index)), () -> select(key(upgrade, index)));
    }

    private void drawCommon(GolemTurretEntity golem) {
        List<Upgrade> lines = golem.upgrades().stream().filter(u -> u.kind() == Kind.COMMON).toList();
        for (int row = 0; row < lines.size(); row++) {
            Upgrade line = lines.get(row);
            int y = 51 + row * 29;
            text(name(golem, line.id()), 101, y + 7, CREAM);
            for (int i = 0; i < 4; i++) link(golem, line, i + 2).link(this.pose, 157 + i * 31, y + 9, 31, 4);
            for (int i = 0; i < GolemTurretEntity.MAX_LEVEL; i++) stageNode(golem, line, i, 148 + i * 31, y);
        }
    }

    @Nullable
    private Detail golemDetail(GolemTurretEntity golem) {
        if (this.selected == null) return null;
        String[] parts = this.selected.split(":");
        Upgrade upgrade = golem.upgrades().stream().filter(u -> u.id().equals(parts[0])).findFirst().orElse(null);
        if (upgrade == null) return null;
        int index = Integer.parseInt(parts[1]);
        NodeState state = stage(golem, upgrade, index + 1);
        String title = name(golem, upgrade.id());
        String done = state == NodeState.OWN || state == NodeState.MAX ? tr("learned") : null;
        String locked = null;
        if (done == null && state != NodeState.OPEN) {
            Component reason = golem.lockReason(upgrade, index + 1);
            locked = reason != null ? reason.getString() : tr("first", title + " " + ROMAN[index - 1]);
        }
        return new Detail(title + " " + ROMAN[index], plain(nameKey(golem, upgrade.id()) + "." + (index + 1)), null, null, done, locked,
                upgrade.id(), upgrade.kind() == Kind.ROUTE && golem.route().isEmpty(), 0, null);
    }

    // ── 설명과 사기 ──

    private void drawDetail(Detail detail) {
        text(detail.title, DETAIL_X, 174, INK);
        if (detail.room > 0 && detail.locked == null) {
            drawBundled(detail);
            return;
        }
        drawChange(detail.now, detail.next);
        paragraph(detail.text, DETAIL_X, 185, DETAIL_WIDTH, SOFT, 2);
        int y = DETAIL_BUTTON_Y;
        if (detail.done != null) {
            WindowArt.CHECK.draw(this.pose, DETAIL_X, y + 5);
            text(detail.done, DETAIL_X + 14, y + 5, GREEN);
            return;
        }
        if (detail.locked != null) {
            WindowArt.LOCK.draw(this.pose, DETAIL_X, y + 4);
            text(detail.locked, DETAIL_X + 13, y + 5, RED);
            return;
        }
        List<List<ItemStack>> costs = costs(detail.offer);
        if (detail.warnRoute) paragraph(tr("warn_route"), DETAIL_X, y - 3, 74, RED, 2);
        else if (flashing()) text(tr("upgraded"), DETAIL_X, y + 5, GREEN);
        else text(tr(costs.size() > 1 ? "pay_one" : "cost"), DETAIL_X, y + 5, SOFT);
        for (int i = 0; i < costs.size(); i++) payButton(detail, costs.get(i), i, 303 - (costs.size() - i) * 64, y);
    }

    /** 지금 값과 올린 뒤의 값 */
    private void drawChange(@Nullable String now, @Nullable String next) {
        if (now == null) return;
        int width = width(now) + (next == null ? 0 : width(next) + 17);
        int x = DETAIL_X + DETAIL_WIDTH - width;
        text(now, x, 174, SOFT);
        if (next == null) return;
        x += width(now) + 4;
        arrow(x, 174, SOFT);
        text(next, x + 13, 174, GREEN);
    }

    private void payButton(Detail detail, List<ItemStack> cost, int index, int x, int y) {
        boolean enough = enough(cost, 1);
        String key = this.selected + "/" + index;
        boolean asking = key.equals(this.sure);
        Runnable buy = () -> {
            if (detail.warnRoute && !asking) this.sure = key;
            else buy(detail.offer, index, 1);
        };
        if (asking) {
            center(tr("sure"), x, 62, y + 4, warnButton(x, y - 1, 62, 18, buy), 0x4A1512);
            return;
        }
        buyButton(x, y - 1, 62, 18, enough ? buy : null);
        int contents = cost.size() * 34 - 4;
        List<String> tips = new ArrayList<>();
        for (int i = 0; i < cost.size(); i++) {
            ItemStack stack = cost.get(i);
            int at = Math.round(x + (62 - contents) / 2.0F) + i * 32;
            item(stack, at, y);
            text(String.valueOf(stack.getCount()), at + 18, y + 4, enough ? WHITE : 0xFFD0C4, BUY_SHADOW);
            tips.add(tr("item_count", name(stack), stack.getCount()));
        }
        area(x, y - 1, 62, 18, enough ? buy : null, String.join(", ", tips));
    }

    private void buy(String offer, int pay, int times) {
        ScreensNetwork.sendToServer(new BuyUpgrade(this.menu.containerId, offer, pay, times));
        flash(this.selected);
        this.sure = null;
        String[] parts = this.selected.split(":");
        if (parts.length == 2 && Integer.parseInt(parts[1]) < GolemTurretEntity.MAX_LEVEL - 1) {
            this.selected = parts[0] + ":" + (Integer.parseInt(parts[1]) + 1);
        }
    }

    // ── 한꺼번에 사기 ──

    /** 상점처럼 1, 10, 모두 단추가 있고, 값은 살 만큼 다 더해서 보입니다. */
    private void drawBundled(Detail detail) {
        List<Quote> quotes = new ArrayList<>();
        for (List<ItemStack> cost : costs(detail.offer)) quotes.add(quote(detail, cost));
        int[] widths = quotes.stream().mapToInt(quote -> Math.max(62, contents(quote.cost) + 8)).toArray();
        int right = 301;
        int times = quotes.stream().filter(Quote::enough).mapToInt(Quote::times).max().orElse(1);
        for (int i = quotes.size() - 1; i >= 0; i--) {
            int x = right - widths[i];
            if (over(x, DETAIL_BUTTON_Y - 1, widths[i], 18)) times = quotes.get(i).times;
            quoteButton(detail, quotes.get(i), i, x, widths[i]);
            right = x - 2;
        }
        drawChange(detail.now, detail.later.apply(times));
        if (flashing(this.selected)) text(tr("upgraded"), DETAIL_X, 185, GREEN);
        else if (times > 1) text(tr("bundle.times", times), DETAIL_X, 185, SOFT);
        else paragraph(detail.text, DETAIL_X, 185, DETAIL_WIDTH, SOFT, 1);
        drawBundles();
    }

    private Quote quote(Detail detail, List<ItemStack> now) {
        List<ItemStack> total = now;
        if (!enough(now, 1)) return new Quote(1, now, false);
        int times = 1;
        while (times < Math.min(this.bundle.times, detail.room)) {
            List<ItemStack> next = sum(total, this.menu.turret().costLater(detail.offer, now, times));
            if (!enough(next, 1)) break;
            total = next;
            times++;
        }
        return new Quote(times, total, true);
    }

    private static List<ItemStack> sum(List<ItemStack> total, List<ItemStack> more) {
        List<ItemStack> sum = new ArrayList<>();
        for (ItemStack stack : total) sum.add(stack.copy());
        for (ItemStack stack : more) {
            sum.stream().filter(have -> have.is(stack.getItem())).findFirst().ifPresentOrElse(have -> have.grow(stack.getCount()), () -> sum.add(stack.copy()));
        }
        return sum;
    }

    private int contents(List<ItemStack> cost) {
        return cost.stream().mapToInt(stack -> 21 + width(String.valueOf(stack.getCount()))).sum() - 3;
    }

    private void quoteButton(Detail detail, Quote quote, int index, int x, int width) {
        Runnable buy = quote.enough ? () -> buy(detail.offer, index, quote.times) : null;
        buyButton(x, DETAIL_BUTTON_Y - 1, width, 18, buy);
        int at = x + (width - contents(quote.cost)) / 2;
        List<String> tips = new ArrayList<>();
        for (ItemStack stack : quote.cost) {
            String count = String.valueOf(stack.getCount());
            item(stack, at, DETAIL_BUTTON_Y);
            text(count, at + 18, DETAIL_BUTTON_Y + 4, quote.enough ? WHITE : 0xFFD0C4, BUY_SHADOW);
            at += 21 + width(count);
            tips.add(tr("item_count", name(stack), stack.getCount()));
        }
        if (quote.enough) area(x, DETAIL_BUTTON_Y - 1, width, 18, buy, String.join(", ", tips));
        else area(x, DETAIL_BUTTON_Y - 1, width, 18, this::refuse, String.join(", ", tips));
    }

    private void drawBundles() {
        int x = DETAIL_X;
        for (Bundle each : Bundle.values()) {
            boolean on = each == this.bundle;
            boolean all = each == Bundle.ALL;
            boolean over = area(x, DETAIL_BUTTON_Y + 1, each.width, 15, on ? null : click(() -> this.bundle = each),
                    all ? new String[] {tr("shop.bundle.all"), tr("shop.bundle.limit", each.times)} : new String[] {tr("shop.bundle", each.times)});
            (on ? WindowArt.TAB_ON : over ? WindowArt.TAB_HOVER : WindowArt.TAB).stretch(this.pose, x, DETAIL_BUTTON_Y + 1, each.width, 15, 3);
            center(all ? tr("shop.all") : String.valueOf(each.times), x, each.width, DETAIL_BUTTON_Y + 5, on ? INK : CREAM, on ? NONE : PLAIN_SHADOW);
            x += each.width + 1;
        }
    }

    // ── 친구 ──

    private List<FriendRow> friendRows() {
        List<FriendRow> rows = new ArrayList<>();
        rows.add(new FriendRow(null, tr("friends.mine", this.friends.friends().size(), TurretFriends.MAX), false));
        if (this.friends.friends().isEmpty()) rows.add(new FriendRow(null, tr("friends.none"), true));
        for (Person person : this.friends.friends()) rows.add(new FriendRow(person, tr("friends.can"), true));
        if (!this.friends.canEdit()) return rows;
        rows.add(new FriendRow(null, tr("friends.near"), false));
        if (this.friends.near().isEmpty()) rows.add(new FriendRow(null, tr("friends.near.none"), true));
        for (Person person : this.friends.near()) rows.add(new FriendRow(person, tr("friends.not_yet"), false));
        return rows;
    }

    private void drawFriends() {
        if (this.friends == null) return;
        List<FriendRow> rows = friendRows();
        // 끝까지 내렸을 때 맨 위에 올 줄
        int last = rows.size();
        for (int left = FRIENDS_BOTTOM - FRIENDS_TOP; last > 0 && left >= rows.get(last - 1).height(); last--) left -= rows.get(last - 1).height();
        this.friendScroll = Mth.clamp(this.friendScroll, 0, last);
        int width = last > 0 ? DETAIL_WIDTH - 5 : DETAIL_WIDTH;
        int y = FRIENDS_TOP;
        for (int i = this.friendScroll; i < rows.size() && y + rows.get(i).height() <= FRIENDS_BOTTOM; i++) {
            FriendRow row = rows.get(i);
            if (row.person == null) text(row.text, DETAIL_X, y + 3, row.friend ? CREAM : DIM);
            else drawPerson(row, DETAIL_X, y, width);
            y += row.height();
        }
        if (last > 0) {
            int track = FRIENDS_BOTTOM - FRIENDS_TOP;
            int thumb = Math.max(12, track * (rows.size() - last) / rows.size());
            rect(DETAIL_X + DETAIL_WIDTH - 3, FRIENDS_TOP, 3, track, 0x1A4541);
            rect(DETAIL_X + DETAIL_WIDTH - 3, FRIENDS_TOP + (track - thumb) * this.friendScroll / last, 3, thumb, 0xA9762A);
        }
        text(this.friends.canEdit() ? tr("friends.about") : tr("friends.owner", this.friends.owner()), DETAIL_X, 175, INK);
        WindowArt.CHECK.draw(this.pose, DETAIL_X, 190);
        text(tr("friends.yes"), DETAIL_X + 13, 190, SOFT);
        WindowArt.CROSS.draw(this.pose, DETAIL_X + 1, 204);
        text(tr("friends.no"), DETAIL_X + 13, 203, SOFT);
    }

    private void drawPerson(FriendRow row, int x, int y, int width) {
        Person person = row.person;
        rect(x, y, width, PERSON_HEIGHT, 0x1A4541);
        rect(x + 1, y + 1, width - 2, PERSON_HEIGHT - 2, 0x2A6A60);
        face(person.id(), x + 3, y + 3);
        text(fit(person.name(), width - 74), x + 23, y + 3, WHITE, 0x11302E);
        text(fit(row.text, width - 74), x + 23, y + 12, DIM);
        if (!this.friends.canEdit()) return;
        boolean full = !row.friend && this.friends.friends().size() >= TurretFriends.MAX;
        Runnable change = full ? null : click(() -> ScreensNetwork.sendToServer(new ChangeFriend(this.menu.containerId, person.id(), !row.friend)));
        int at = x + width - 47;
        int color = row.friend ? warnButton(at, y + 3, 44, 16, change) : button(WindowArt.BUY, WindowArt.BUY_HOVER, at, y + 3, 44, 16, change);
        center(tr(row.friend ? "friends.remove" : "friends.add"), at, 44, y + 7, color, row.friend ? 0x4A1512 : BUY_SHADOW);
        if (full) area(at, y + 3, 44, 16, null, tr("friends.full", TurretFriends.MAX));
    }

    /** 플레이어 스킨의 얼굴 */
    private void face(UUID id, int x, int y) {
        PlayerInfo info = this.minecraft.getConnection() == null ? null : this.minecraft.getConnection().getPlayerInfo(id);
        ResourceLocation skin = info == null ? DefaultPlayerSkin.getDefaultSkin(id) : info.getSkinLocation();
        WindowArt.bind(skin);
        GuiComponent.blit(this.pose, x, y, 16, 16, 8.0F, 8.0F, 8, 8, 64, 64);
        GuiComponent.blit(this.pose, x, y, 16, 16, 40.0F, 8.0F, 8, 8, 64, 64);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (this.tab != Tab.FRIENDS) return super.mouseScrolled(mouseX, mouseY, delta);
        this.friendScroll -= (int) Math.signum(delta);
        return true;
    }

    // ── 전투 기록 ──

    private void drawRecord(AbstractTurretEntity turret) {
        String[] heads = {tr("record.total"), tr("record.wave"), tr("record.best")};
        for (int i = 0; i < heads.length; i++) {
            List<String> lines = wrap(heads[i], 48);
            for (int j = 0; j < lines.size(); j++) center(lines.get(j), 148 + i * 51, 51, (lines.size() > 1 ? 50 : 55) + j * 10, DIM);
        }
        rect(101, 72, 198, 1, 0x1A4541);
        String[] rows = {TurretStats.DEALT, TurretStats.KILLS, TurretStats.HEALED, TurretStats.TAKEN};
        for (int i = 0; i < rows.length; i++) {
            int y = 79 + i * 21;
            text(tr("record." + rows[i]), 101, y, CREAM);
            recordValue(rows[i], "", 0, y, GOLD);
            recordValue(rows[i], TurretStats.WAVE, 1, y, CREAM);
            if (!rows[i].equals(TurretStats.TAKEN)) recordValue(rows[i], TurretStats.BEST, 2, y, CREAM);
            if (i < rows.length - 1) rect(101, y + 13, 198, 1, 0x1A4541);
        }
        text(turret.getType().getDescription().getString(), 101, 175, INK);
        paragraph(tr("record.note"), 101, 187, 198, SOFT, 3);
    }

    private void recordValue(String key, String prefix, int column, int y, int color) {
        double value = this.state == null ? 0.0D : this.state.record().getDouble(prefix + key);
        String shown = key.equals(TurretStats.KILLS) ? String.valueOf((long) value) : String.format(java.util.Locale.ROOT, "%.1f", value);
        center(shown, 148 + column * 51, 51, y, color);
    }
}
