package changmin.changmin_villager_turret.screens.client.window;

import changmin.changmin_villager_turret.screens.shop.Loyalty;
import changmin.changmin_villager_turret.screens.shop.Loyalty.Grade;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** 상점 창의 단골 카드: 차양 끝의 작은 꼬리표, 카드 쪽, 등급이 오른 순간의 축하 */
final class LoyalPage {

    private static final int CHIP_X = 260;
    private static final int CHIP_Y = 4;
    private static final int CHIP_WIDTH = 50;
    /** 등급마다 카드에 적는 글자색 */
    private static final int[] CARD_INK = {0x4A2A15, 0x4A1C0C, 0x2B333B, 0x5A3608, 0x0C4650};
    private static final int CARD_WIDTH = 132;
    private static final int CARD_HEIGHT = 80;
    private static final int BAR_WIDTH = 126;
    private static final float CHEER_SECONDS = 2.6F;
    private static final int[] CONFETTI = {0xFFE08A, 0x7CF0A4, 0xFDF3D4};

    private final ShopScreen screen;
    private long spent;
    private Grade grade = Grade.WOOD;
    private float upAt = -CHEER_SECONDS;

    LoyalPage(ShopScreen screen) {
        this.screen = screen;
    }

    /** @param first 창을 처음 열었을 때. 이때는 축하하지 않습니다 */
    void receive(long spent, boolean first) {
        this.spent = spent;
        Grade now = Grade.of(spent);
        if (!first && now.compareTo(this.grade) > 0) this.upAt = TurretWindow.seconds();
        this.grade = now;
    }

    private static String name(Grade grade) {
        return TurretWindow.tr("shop.loyal.grade" + grade.ordinal());
    }

    private void icon(Grade grade, int x, int y) {
        ResourceLocation texture = WindowArt.gui("loyal_icon_" + grade.ordinal());
        WindowArt.bind(texture);
        this.screen.gui.blit(texture, x, y, 0.0F, 0.0F, 16, 16, 16, 16);
    }

    /** 다음 등급까지 찬 비율. 가장 높은 등급이면 1 */
    private float filled() {
        if (this.grade.isTop()) return 1.0F;
        double from = this.grade.need, to = this.grade.next().need;
        return (float) Mth.clamp((this.spent / (double) Loyalty.UNIT - from) / (to - from), 0.0D, 1.0D);
    }

    void drawChip(boolean open, Runnable toggle) {
        boolean over = this.screen.area(CHIP_X, CHIP_Y, CHIP_WIDTH, 17, this.screen.click(toggle), TurretWindow.tr("shop.loyal.see"));
        (open || over ? ShopParts.CHIP_HOVER : ShopParts.CHIP).widen(this.screen.gui, CHIP_X, CHIP_Y, CHIP_WIDTH);
        icon(this.grade, CHIP_X + 2, CHIP_Y - 1);
        this.screen.center(this.screen.fit(name(this.grade), 30), CHIP_X + 19, 29, CHIP_Y + 2, TurretWindow.INK);
        this.screen.rect(CHIP_X + 21, CHIP_Y + 11, 25, 3, TurretWindow.INK);
        this.screen.rect(CHIP_X + 21, CHIP_Y + 11, Math.round(25 * filled()), 3, this.grade.isTop() ? 0x2A9AA6 : 0x4F9B4A);
    }

    void draw() {
        drawCard();
        ShopScreen s = this.screen;
        s.text(TurretWindow.tr("shop.loyal.spent"), 18, 146, TurretWindow.CREAM);
        String spent = String.valueOf(this.spent / Loyalty.UNIT);
        s.text(spent, 146 - s.width(spent), 146, TurretWindow.GOLD);
        boolean top = this.grade.isTop();
        int bar = Math.round(BAR_WIDTH * filled());
        if (bar > 0) {
            s.rect(19, 158, bar, 7, top ? 0x52CDD2 : 0x4F9B4A);
            s.rect(19, 158, bar, 1, top ? 0xA8F0EE : 0x7CC56B);
        }
        long left = this.grade.next().need - this.spent / Loyalty.UNIT;
        s.text(top ? TurretWindow.tr("shop.loyal.top") : TurretWindow.tr("shop.loyal.left", name(this.grade.next()), left), 18, 172, top ? 0x9BF0EE : TurretWindow.CREAM);
        s.paragraph(TurretWindow.tr(top ? "shop.loyal.top_rare" : "shop.loyal.about"), 18, 189, 128, TurretWindow.DIM, 3);

        s.text(TurretWindow.tr("shop.loyal.gifts"), 161, 49, TurretWindow.SOFT);
        for (Grade each : Grade.values()) drawRow(each, 62 + each.ordinal() * 31);
    }

    private void drawCard() {
        ShopScreen s = this.screen;
        int ink = CARD_INK[this.grade.ordinal()], y = 56 + Math.round(Mth.sin(TurretWindow.seconds() * 1.6F) * 1.3F);
        s.rect(22, 140, 120, 3, 0x11302E);
        ResourceLocation texture = WindowArt.gui("loyal_card_" + this.grade.ordinal());
        WindowArt.bind(texture);
        s.gui.blit(texture, 16, y, 0.0F, 0.0F, CARD_WIDTH, CARD_HEIGHT, CARD_WIDTH, CARD_HEIGHT);
        s.text(TurretWindow.tr("shop.loyal.card"), 30, y + 12, ink);
        s.text(TurretWindow.tr("shop.loyal.regular", name(this.grade)), 67, y + 32, ink);
        s.text(this.grade.sale > 0.0D ? TurretWindow.tr("shop.sale", percent(this.grade)) : TurretWindow.tr("shop.loyal.first"), 67, y + 51, ink);
    }

    private static long percent(Grade grade) {
        return Math.round(grade.sale * 100.0D);
    }

    private void drawRow(Grade grade, int y) {
        ShopScreen s = this.screen;
        boolean got = grade.compareTo(this.grade) <= 0;
        if (grade == this.grade) {
            s.rect(158, y, 145, 30, 0xF8EDCD);
            s.rect(158, y, 3, 30, 0xB98322);
        }
        RenderSystem.enableBlend();
        icon(grade, 163, y + 7);
        if (!got) s.veil(163, y + 7, 16, 16, 0x70CDB483);
        s.text(name(grade), 186, y + 5, TurretWindow.INK);
        s.text(TurretWindow.tr("shop.loyal.gift" + grade.ordinal()), 186, y + 17, got ? TurretWindow.GREEN : TurretWindow.SOFT);
        if (got) {
            WindowArt.CHECK.draw(s.gui, 291, y + 5);
            return;
        }
        String need = String.valueOf(grade.need);
        s.text(need, 300 - s.width(need), y + 5, TurretWindow.SOFT);
        s.item(new ItemStack(Items.EMERALD), 300 - s.width(need) - 12, y + 3, 10);
    }

    /** 등급이 오른 순간. 다른 쪽을 보고 있어도 위에 뜹니다. */
    void drawCheer() {
        float time = TurretWindow.seconds() - this.upAt;
        if (time < 0.0F || time > CHEER_SECONDS) return;
        ShopScreen s = this.screen;
        String text = TurretWindow.tr("shop.loyal.up", name(this.grade));
        int width = s.width(text) + 36, x = 156 - width / 2, y = Math.round(96.0F - 6.0F * Math.min(1.0F, time * 5.0F));
        s.gui.pose().pushPose();
        s.gui.pose().translate(0.0D, 0.0D, 390.0D);
        for (int i = 0; i < 14; i++) {
            double turn = i * 2.4D, far = 14.0D + 70.0D * Math.min(1.0D, time * 1.6D);
            int size = Math.round((i % 3 == 0 ? 2 : 3) * Mth.clamp((CHEER_SECONDS - time) * 2.0F, 0.0F, 1.0F));
            if (size > 0) s.rect((int) Math.round(156.0D + Math.sin(turn) * far * 1.5D), (int) Math.round(y + 13 + Math.cos(turn) * far * 0.6D + time * time * 8.0D), size, size, CONFETTI[i % 3]);
        }
        WindowArt.TIP.stretch(s.gui, x, y, width, 26, 3);
        icon(this.grade, x + 7, y + 5);
        s.text(text, x + 28, y + 9, TurretWindow.GOLD);
        s.gui.pose().popPose();
    }
}
