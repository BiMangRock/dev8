package changmin.changmin_villager_turret.rewards.client;

import changmin.changmin_villager_turret.rewards.GoldenThroneBlockEntity;
import changmin.changmin_villager_turret.rewards.PropBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;

import java.util.Map;
import java.util.WeakHashMap;

/** 황금 왕좌와 황금 비 */
class GoldenThroneRenderer extends PropBlockRenderer<GoldenThroneBlockEntity> {

    private final Map<GoldenThroneBlockEntity, GoldenRain> rains = new WeakHashMap<>();

    GoldenThroneRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(GoldenThroneBlockEntity throne, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!throne.isRaining()) {
            this.rains.remove(throne);
            super.render(throne, partialTick, pose, buffers, light, overlay);
            return;
        }
        PropModel model = PropModel.get("golden_throne");
        if (model == null || throne.getLevel() == null) return;
        GoldenRain rain = this.rains.get(throne);
        if (rain == null || rain.seed() != throne.rainSeed()) {
            rain = new GoldenRain(throne);
            this.rains.put(throne, rain);
        }

        float time = throne.rainSeconds(partialTick) + GoldenRain.SEATED;
        String clip = time < GoldenRain.RAIN ? "open" : time < GoldenRain.CLOSE ? "rain" : "close";
        float start = time < GoldenRain.RAIN ? GoldenRain.SEATED : time < GoldenRain.CLOSE ? GoldenRain.RAIN : GoldenRain.CLOSE;
        pose.pushPose();
        pose.translate(0.5D, 0.0D, 0.5D);
        pose.pushPose();
        pose.mulPose(Vector3f.YP.rotationDegrees(angleOf(throne.getBlockState().getValue(PropBlock.FACING))));
        pose.scale(PropModel.FINE_SCALE, PropModel.FINE_SCALE, PropModel.FINE_SCALE);
        model.render(pose, buffers, clip, time - start, clip.equals("rain"), light, overlay, true);
        pose.popPose();
        rain.render(time, pose, buffers, light);
        pose.popPose();
    }

    /** 앉아서 하늘을 보면 왕좌는 화면 밖이지만 비는 보여야 합니다. */
    @Override
    public boolean shouldRenderOffScreen(GoldenThroneBlockEntity throne) {
        return true;
    }
}
