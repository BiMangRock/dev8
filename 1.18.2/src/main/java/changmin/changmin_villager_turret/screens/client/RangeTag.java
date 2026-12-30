package changmin.changmin_villager_turret.screens.client;

import changmin.changmin_villager_turret.client.RangePreview;
import changmin.changmin_villager_turret.client.RangePreview.Shown;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiComponent;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.resources.language.I18n;

import java.util.Locale;

/** 바닥에 사거리가 보이는 동안 조준점 아래에 누구의 사거리인지 적습니다. */
final class RangeTag {

    private RangeTag() {}

    static void render(PoseStack pose, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.options.renderDebug) return;
        for (Shown shown : RangePreview.shown()) {
            if (!shown.main()) continue;
            Font font = mc.font;
            String name = shown.type().getDescription().getString();
            String range = I18n.get("changmin_villager_turret.signs.range", String.format(Locale.ROOT, "%.1f", shown.radius()).replace(".0", ""));
            int w = 29 + font.width(name) + font.width(range);
            int x = (width - w) / 2, y = height / 2 + 14;
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            HudParts.PLATE.stretch(pose, x, y, w, 16, 4);
            GuiComponent.fill(pose, x + 6, y + 5, x + 12, y + 11, 0xFF000000 | shown.color());
            font.drawShadow(pose, name, x + 16, y + 4, 0xFFFFFF);
            font.drawShadow(pose, range, x + w - 6 - font.width(range), y + 4, 0xFFE08A);
        }
    }
}
