package changmin.changmin_villager_turret.roulette.client;

import changmin.changmin_villager_turret.dare.abyss.client.AbyssView;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.roulette.Deal;
import changmin.changmin_villager_turret.roulette.Deal.Pick;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.net.DealSync;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiComponent;
import net.minecraft.client.resources.language.I18n;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** 화면 왼쪽 위에 지금 걸린 것을 그림으로 보여 줍니다. 위는 나쁜 것, 아래는 좋은 것 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class RouletteHud {

    private static final int X = 6;
    private static final int Y = 6;
    private static final int STEP = 19;
    private static final int SHOWN = 5;
    private static final int BAD = 0xFF6E1420;
    private static final int GOOD = 0xFF8A6414;

    private static int drawnBottom;

    private RouletteHud() {}

    /** 방금 그린 표시의 맨 아래. 아무것도 없으면 0 */
    public static int bottom() { return drawnBottom; }

    public static void receive(DealSync message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null) Live.see(mc.level, message.lives());
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || Minecraft.getInstance().player == null) return;
        while (RouletteClient.DEAL_KEY.consumeClick()) if (!AbyssView.openByKey()) DealScreen.open();
    }

    static void render(PoseStack pose, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        drawnBottom = 0;
        if (mc.player == null || mc.options.renderDebug || AbyssView.covers()) return;
        Live live = Live.near(mc.player);
        if (live == null || mc.screen instanceof DealScreen) return;
        Deal deal = live.deal();
        int y = Y;
        if (deal.special() != null) {
            DealScreen.icon(pose, deal.special(), X, y, 1.0F);
            text(mc.font, pose, deal.special().title().getString(), X + 20, y + 4, 0xE9B8FF);
            y += STEP;
        }
        if (!deal.bad().isEmpty()) {
            row(mc.font, pose, deal, deal.bad(), false, y);
            y += STEP;
        }
        if (!deal.good().isEmpty()) {
            row(mc.font, pose, deal, deal.good(), true, y);
            y += STEP;
        }
        if (live.notes.contains("BetLeft")) {
            text(mc.font, pose, I18n.get("changmin_villager_turret.roulette.gui.bet", live.count("BetNeed"), live.count("BetLeft") / 20), X, y + 1, 0xFFDC62);
            y += 11;
        }
        text(mc.font, pose, I18n.get("changmin_villager_turret.roulette.gui.key", RouletteClient.DEAL_KEY.getTranslatedKeyMessage().getString()), X, y + 1, 0xBBAEB0);
        drawnBottom = y + 10;
    }

    private static void row(Font font, PoseStack pose, Deal deal, List<Pick> picks, boolean good, int y) {
        int shown = Math.min(SHOWN, picks.size());
        for (int i = 0; i < shown; i++) {
            Pick pick = picks.get(i);
            int x = X + i * STEP;
            GuiComponent.fill(pose, x - 1, y - 1, x + 17, y + 17, good ? GOOD : BAD);
            GuiComponent.fill(pose, x, y, x + 16, y + 16, 0xFF1C1016);
            DealScreen.icon(pose, deal.hidden() ? Fx.QUESTION : pick.fx(), x, y, 1.0F);
            if (!deal.hidden()) DealScreen.pips(pose, pick.grade(), good, x, y + 12);
        }
        if (picks.size() > shown) text(font, pose, "+" + (picks.size() - shown), X + shown * STEP + 1, y + 4, 0xFFFFFF);
    }

    private static void text(Font font, PoseStack pose, String text, int x, int y, int color) {
        font.drawShadow(pose, text, x, y, color);
    }
}
