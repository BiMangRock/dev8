package changmin.changmin_villager_turret.guide.client;

import changmin.changmin_villager_turret.guide.GuideBookHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.TranslatableComponent;

/** 가이드북을 바닐라 책 화면으로 엽니다. */
public final class GuideBookScreen {

    private static final BookViewScreen.BookAccess PAGES = new BookViewScreen.BookAccess() {
        @Override
        public int getPageCount() {
            return GuideBookHandler.PAGE_COUNT;
        }

        @Override
        public FormattedText getPageRaw(int page) {
            return new TranslatableComponent("guide.changmin_villager_turret.page" + (page + 1));
        }
    };

    private GuideBookScreen() {}

    public static void open() {
        Minecraft.getInstance().setScreen(new BookViewScreen(PAGES));
    }
}
