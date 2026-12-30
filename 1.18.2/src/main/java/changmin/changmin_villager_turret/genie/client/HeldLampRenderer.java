package changmin.changmin_villager_turret.genie.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.world.item.ItemStack;

/** 손에 들거나 떨어뜨린 램프를 입체로 그립니다. 가방 안에서는 그림 아이콘이 보입니다. */
public final class HeldLampRenderer extends BlockEntityWithoutLevelRenderer {

    private static HeldLampRenderer instance;

    private HeldLampRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static HeldLampRenderer get() {
        if (instance == null) instance = new HeldLampRenderer();
        return instance;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemTransforms.TransformType view, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5D, 0.0D, 0.5D);
        StillArt.draw("genie_lamp", pose, buffer, light);
        pose.popPose();
    }
}
