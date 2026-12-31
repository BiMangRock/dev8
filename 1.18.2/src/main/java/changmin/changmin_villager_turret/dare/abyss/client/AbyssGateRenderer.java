package changmin.changmin_villager_turret.dare.abyss.client;

import net.minecraft.network.chat.TranslatableComponent;
import changmin.changmin_villager_turret.dare.abyss.AbyssGateEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherPortalBlock;
import net.minecraft.world.level.block.state.BlockState;

/** 심연의 문. 우는 흑요석으로 두른 차원문 모양이고, 위에 가장 깊은 층이 새겨집니다. */
public class AbyssGateRenderer extends EntityRenderer<AbyssGateEntity> {

    private static final float BLOCK = 0.75F;
    private static final int WIDE = 4;
    private static final int TALL = 5;
    private static final double LABEL_REACH = 24.0D;

    public AbyssGateRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(AbyssGateEntity gate, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        BlockState portal = Blocks.NETHER_PORTAL.defaultBlockState().setValue(NetherPortalBlock.AXIS, Direction.Axis.X);
        int lit = LightTexture.pack(Math.max(11, LightTexture.block(light)), LightTexture.sky(light));
        pose.pushPose();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - gate.getYRot()));
        pose.pushPose();
        pose.scale(BLOCK, BLOCK, BLOCK);
        pose.translate(-WIDE / 2.0D, 0.0D, -0.5D);
        for (int x = 0; x < WIDE; x++) {
            for (int y = 0; y < TALL; y++) {
                boolean frame = x == 0 || x == WIDE - 1 || y == 0 || y == TALL - 1;
                if (!frame && gate.state() == 0) continue;
                pose.pushPose();
                pose.translate(x, y, 0.0D);
                blocks.renderSingleBlock(frame ? (x + y * 3) % 4 == 1 ? Blocks.OBSIDIAN.defaultBlockState() : Blocks.CRYING_OBSIDIAN.defaultBlockState() : portal,
                        pose, buffers, frame ? lit : LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
        pose.popPose();
        pose.popPose();
        if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.distanceToSqr(gate) < LABEL_REACH * LABEL_REACH) this.label(gate, pose, buffers);
    }

    private void label(AbyssGateEntity gate, PoseStack pose, MultiBufferSource buffers) {
        Component top = new TranslatableComponent("changmin_villager_turret.dare.abyss.title");
        Component best = gate.depth() == 0 ? new TranslatableComponent("changmin_villager_turret.dare.abyss.no_best")
                : new TranslatableComponent("changmin_villager_turret.dare.abyss.best_by", gate.depth(), gate.holder());
        Font font = this.getFont();
        pose.pushPose();
        pose.translate(0.0D, TALL * BLOCK + 0.55D, 0.0D);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.scale(-0.03F, -0.03F, 0.03F);
        font.drawInBatch(top, -font.width(top) / 2.0F, -6.0F, 0xFFE9C8FF, false, pose.last().pose(), buffers, false, 0x90140A1E, LightTexture.FULL_BRIGHT);
        font.drawInBatch(best, -font.width(best) / 2.0F, 4.0F, 0xFFFFE08A, false, pose.last().pose(), buffers, false, 0x90140A1E, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(AbyssGateEntity gate) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
