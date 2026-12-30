package changmin.changmin_villager_turret.rewards.client;

import changmin.changmin_villager_turret.rewards.RewardChestEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/** 보상 창 열기. 서버에서 읽히는 코드는 이 클래스를 화면 쪽에서만 부릅니다. */
public final class RewardScreens {

    static final int TEXT = 0xFF3F3F3F;
    static final int TEXT_SOFT = 0xFF6B6B6B;

    private RewardScreens() {}

    public static void openChest(RewardChestEntity chest) {
        RewardChestEntity.State state = chest.state();
        if (state == RewardChestEntity.State.CLOSED || state == RewardChestEntity.State.OPEN) Minecraft.getInstance().setScreen(new RewardChestScreen(chest));
    }

    public static void openTrades(Entity merchant) {
        Minecraft.getInstance().setScreen(new StatueTradeScreen(merchant));
    }

    /** 바닐라 창과 같은 색의 판 */
    static void panel(GuiGraphics gui, int x, int y, int width, int height) {
        gui.fill(x - 1, y, x + width + 1, y + height, 0xFF000000);
        gui.fill(x, y - 1, x + width, y + height + 1, 0xFF000000);
        gui.fill(x, y, x + width, y + height, 0xFFFFFFFF);
        gui.fill(x + 2, y + 2, x + width, y + height, 0xFF555555);
        gui.fill(x + 2, y + 2, x + width - 2, y + height - 2, 0xFFC6C6C6);
    }

    /** 안으로 들어간 칸 */
    static void slot(GuiGraphics gui, int x, int y, int width, int height, int color) {
        gui.fill(x, y, x + width, y + height, 0xFFFFFFFF);
        gui.fill(x, y, x + width - 1, y + height - 1, 0xFF373737);
        gui.fill(x + 1, y + 1, x + width - 1, y + height - 1, color);
    }

    /** 16칸짜리 아이템 그림을 scale배로 */
    static void item(GuiGraphics gui, ItemStack stack, int x, int y, float scale) {
        PoseStack view = gui.pose();
        view.pushPose();
        view.translate(x, y, 0.0D);
        view.scale(scale, scale, 1.0F);
        gui.renderFakeItem(stack, 0, 0);
        view.popPose();
    }
}
