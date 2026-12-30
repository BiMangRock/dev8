package changmin.changmin_villager_turret.allies.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.world.item.ItemStack;

/** 손에 든 황금 지팡이. 각도와 크기는 models/item/golden_staff_held.json의 display에서 바꿉니다. */
public class GoldenStaffRenderer extends BlockEntityWithoutLevelRenderer {

    /** 도안에서 손으로 쥐는 높이 (32칸 = 1블록) */
    private static final double GRIP = 30.0D / 32.0D;

    private GoldProp staff;

    public GoldenStaffRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemTransforms.TransformType where, PoseStack poseStack, MultiBufferSource buffer, int light, int overlay) {
        if (this.staff == null) this.staff = new GoldProp("golden_staff", "idle", true);
        Minecraft mc = Minecraft.getInstance();
        double ticks = mc.level == null ? 0.0D : mc.level.getGameTime() % 24000L + mc.getFrameTime();
        poseStack.pushPose();
        // display의 가운데가 손이 쥐는 자리가 되게 옮깁니다.
        poseStack.translate(0.5D, 0.5D - GRIP, 0.5D);
        this.staff.draw(ticks, poseStack, buffer, light);
        poseStack.popPose();
    }
}
