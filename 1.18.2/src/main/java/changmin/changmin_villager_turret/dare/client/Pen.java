package changmin.changmin_villager_turret.dare.client;

import net.minecraft.client.gui.GuiComponent;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.rewards.client.PropModel;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.client.FxModels;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** 창과 화면 표시를 그리는 붓. 게임 버전마다 다른 그리기 방법은 여기에만 있습니다. */
public final class Pen {

    private final PoseStack pose;
    public final Font font = Minecraft.getInstance().font;

    public Pen(PoseStack pose) {
        this.pose = pose;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
    }

    private PoseStack pose() {
        return this.pose;
    }

    public void push(double x, double y, float scale) {
        this.pose().pushPose();
        this.pose().translate(x, y, 0.0D);
        this.pose().scale(scale, scale, 1.0F);
    }

    /** 아이템보다 앞에 그립니다. */
    public void front() {
        this.pose().pushPose();
        this.pose().translate(0.0D, 0.0D, 300.0D);
    }

    public void pop() {
        this.pose().popPose();
    }

    // ── 네모 ──

    public void rect(int x, int y, int width, int height, int argb) {
        GuiComponent.fill(pose, x, y, x + width, y + height, argb);
        RenderSystem.enableBlend();
    }

    /** 테두리가 있는 판 */
    public void frame(int x, int y, int width, int height, int border, int fill) {
        this.rect(x, y, width, height, border);
        this.rect(x + 1, y + 1, width - 2, height - 2, fill);
    }

    // ── 글자 ──

    public int width(String text) {
        return this.font.width(text) - 1;
    }

    /** @param shadow 그림자 색. 0이면 없음 */
    public void text(String text, int x, int y, int color, int shadow) {
        if (shadow != 0) this.font.draw(this.pose, text, x + 1, y + 1, shadow);
        this.font.draw(this.pose, text, x, y, color);
        RenderSystem.enableBlend();
    }

    public void center(String text, int x, int y, int color, int shadow) {
        this.text(text, x - this.width(text) / 2, y, color, shadow);
    }

    public void right(String text, int x, int y, int color, int shadow) {
        this.text(text, x - this.width(text), y, color, shadow);
    }

    /** 크게 쓴 글자. 가운데가 x에 옵니다. */
    public void big(String text, int x, int y, float scale, int color, int shadow) {
        this.push(x, y, scale);
        this.center(text, 0, 0, color, shadow);
        this.pop();
    }

    /** 자리보다 길면 작게 줄여 가운데에 씁니다. */
    public void fit(String text, int x, int y, int width, int color, int shadow) {
        int wide = Math.max(1, this.width(text));
        if (wide <= width) {
            this.center(text, x, y, color, shadow);
            return;
        }
        float scale = (float) width / wide;
        this.big(text, x, y + Math.round(4.0F * (1.0F - scale)), scale, color, shadow);
    }

    public List<String> wrap(String text, int width) {
        return this.font.getSplitter().splitLines(text, width + 1, Style.EMPTY).stream().map(FormattedText::getString).toList();
    }

    // ── 그림 ──

    private void blit(ResourceLocation texture, int x, int y, int toWidth, int toHeight, float u, float v, int width, int height, int textureWidth, int textureHeight) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, texture);
        GuiComponent.blit(this.pose, x, y, toWidth, toHeight, u, v, width, height, textureWidth, textureHeight);
    }

    public void image(String name, int x, int y, int width, int height, int u, int v, int textureWidth, int textureHeight) {
        ResourceLocation texture = new ResourceLocation(changmin_villager_turret.MODID, "textures/gui/" + name + ".png");
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        blit(texture, x, y, width, height, u, v, width, height, textureWidth, textureHeight);
    }

    /** 창 부품(widgets.png) 하나를 늘려 그립니다. 모서리는 그대로입니다. */
    public void nine(int u, int v, int width, int height, int x, int y, int toWidth, int toHeight, int edge) {
        int[] fromX = {0, edge, width - edge, width};
        int[] fromY = {0, edge, height - edge, height};
        int[] toX = {0, edge, toWidth - edge, toWidth};
        int[] toY = {0, edge, toHeight - edge, toHeight};
        ResourceLocation texture = new ResourceLocation(changmin_villager_turret.MODID, "textures/gui/widgets.png");
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
            blit(texture, x + toX[i], y + toY[j], toX[i + 1] - toX[i], toY[j + 1] - toY[j], u + fromX[i], v + fromY[j], fromX[i + 1] - fromX[i], fromY[j + 1] - fromY[j], 256, 256);
        }
    }

    /** 효과 그림. 원래 크기는 16 */
    public void icon(Fx fx, int x, int y, int size) {
        this.push(x, y, size / 16.0F);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        blit(FxModels.SHEET, 0, 0, FxModels.ICON, FxModels.ICON, FxModels.u(fx), FxModels.v(fx), FxModels.ICON, FxModels.ICON, FxModels.SHEET_SIZE, FxModels.SHEET_SIZE);
        this.pop();
    }

    public void item(ItemStack stack, int x, int y, int size) {
        this.push(x, y, size / 16.0F);
        RenderSystem.enableDepthTest();
        // 이 버전의 아이템 그리기는 넘겨받은 자리를 보지 않아서 화면 자리를 직접 옮깁니다
        PoseStack view = RenderSystem.getModelViewStack();
        view.pushPose();
        view.mulPoseMatrix(this.pose.last().pose());
        RenderSystem.applyModelViewMatrix();
        Minecraft.getInstance().getItemRenderer().renderAndDecorateFakeItem(stack, 0, 0);
        view.popPose();
        RenderSystem.applyModelViewMatrix();
        this.pop();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
    }

    /** 도안 모델. 발이 (x, y)에 옵니다. size는 1블록의 크기 */
    public void model(String name, String clip, float seconds, boolean loop, int x, int y, float size, float yaw) {
        PropModel model = PropModel.get(name);
        if (model == null) return;
        PoseStack pose = this.pose();
        pose.pushPose();
        pose.translate(x, y, 150.0D);
        pose.scale(size, size, -size);
        pose.mulPose(Vector3f.ZP.rotationDegrees(180.0F));
        pose.mulPose(Vector3f.XP.rotationDegrees(-8.0F));
        pose.mulPose(Vector3f.YP.rotationDegrees(yaw));
        Lighting.setupForEntityInInventory();
        RenderSystem.enableDepthTest();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        pose.scale(PropModel.BLOCK, PropModel.BLOCK, PropModel.BLOCK);
        model.render(pose, buffers, clip, seconds, loop, LightTexture.FULL_BRIGHT, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, false);
        buffers.endBatch();
        Lighting.setupFor3DItems();
        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        pose.popPose();
    }

    /** 이 칸 밖은 그리지 않습니다. 화면 좌표입니다. */
    public static void clip(int x, int y, int width, int height) {
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        int bottom = Minecraft.getInstance().getWindow().getHeight();
        RenderSystem.enableScissor((int) (x * scale), (int) (bottom - (y + height) * scale), (int) (width * scale), (int) (height * scale));
    }

    public static void unclip() {
        RenderSystem.disableScissor();
    }
}
