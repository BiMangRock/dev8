package changmin.changmin_villager_turret.combat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;

/** 다른 묶음에서도 상자 많은 효과 모델을 같은 방식으로 그릴 수 있게 여는 문 */
public final class BoxModels {

    private BoxModels() {}

    /** 모델의 한 칸이 1/16블록. time은 초 */
    public static void draw(String model, String take, float time, PoseStack stack, MultiBufferSource buffers, int light) {
        FxRenderer.draw(BoxModel.get(model), take, time, stack.last().pose(), buffers, light);
    }
}
