package changmin.changmin_villager_turret.guide;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.TranslatableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 📖 가이드북: 처음 접속한 플레이어에게 한 번만 지급합니다.
 *
 * 책은 GuideBookItem이고, 우클릭하면 그림 도감(screens/client/window/GuideScreen)이 열립니다.
 * 도감에 실리는 것은 GuideBook, 도움말 글은 언어 파일의 guide.changmin_villager_turret.help.* 에 있습니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GuideBookHandler {

    private static final String RECEIVED_KEY = "changmin_turret_guide_received";

    private GuideBookHandler() {}

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) return;

        TurretAdvancements.award(player, TurretAdvancements.ROOT);

        CompoundTag persisted = TurretAdvancements.getPersisted(player);
        if (persisted.getBoolean(RECEIVED_KEY)) return;

        ItemStack book = createGuideBook();
        if (!player.getInventory().add(book)) {
            player.drop(book, false);
        }
        player.displayClientMessage(new TranslatableComponent("guide.changmin_villager_turret.received"), false);

        persisted.putBoolean(RECEIVED_KEY, true);
        TurretAdvancements.savePersisted(player, persisted);
    }

    public static ItemStack createGuideBook() {
        return new ItemStack(ModItems.GUIDE_BOOK.get());
    }
}
