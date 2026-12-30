package changmin.changmin_villager_turret.swallow.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 밤제비 토큰의 설명. 다른 터렛 토큰과 같은 문구에 밤제비의 이름을 끼워 넣습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
public final class SwallowTooltips {

    private static final String TOKEN = "night_swallow_point_token_";
    private static final String PREFIX = "tooltip." + changmin_villager_turret.MODID + ".";

    private SwallowTooltips() {}

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ResourceLocation id = event.getItemStack().getItem().getRegistryName();
        if (id == null || !id.getNamespace().equals(changmin_villager_turret.MODID) || !id.getPath().startsWith(TOKEN)) return;
        String key = PREFIX + "token." + id.getPath().substring(TOKEN.length());
        event.getToolTip().add(new TranslatableComponent(key, new TranslatableComponent("entity.changmin_villager_turret.night_swallow")).withStyle(ChatFormatting.GRAY));
        if (!I18n.exists(key + ".detail")) return;
        if (!Screen.hasShiftDown()) {
            event.getToolTip().add(new TranslatableComponent(PREFIX + "hold_shift").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        for (String line : I18n.get(key + ".detail").split("\n")) event.getToolTip().add(new TextComponent(line).withStyle(ChatFormatting.DARK_AQUA));
    }
}
