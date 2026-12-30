package changmin.changmin_villager_turret.rewards.client;

import net.minecraftforge.registries.ForgeRegistries;
import com.mojang.math.Axis;
import changmin.changmin_villager_turret.rewards.GoldLanternBlock;
import changmin.changmin_villager_turret.rewards.PropBlock;
import changmin.changmin_villager_turret.rewards.PropBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Set;

/** 세워 둔 보물, 조각상, 동상, 깃발, 종 */
class PropBlockRenderer<T extends PropBlockEntity> implements BlockEntityRenderer<T> {

    /** 이름이 statue_, mini_statue_로 시작하지 않지만 두 배 촘촘한 도안 */
    private static final Set<String> FINE = Set.of("gold_coin_pile", "gold_guardian_statue", "golden_throne");
    /** 매달았을 때 고리가 천장에 닿게 내리는 높이 */
    private static final double HANGING_OFFSET = -0.16D;

    PropBlockRenderer(BlockEntityRendererProvider.Context context) {}

    static float scaleOf(String name) {
        return name.contains("statue_") || FINE.contains(name) ? PropModel.FINE_SCALE : PropModel.SCALE;
    }

    /** 도안의 앞(-Z)이 이 방향을 보게 하는 각도 */
    static float angleOf(Direction facing) {
        return 180.0F - facing.toYRot();
    }

    @Override
    public void render(T prop, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = prop.getBlockState();
        String name = ForgeRegistries.BLOCKS.getKey(state.getBlock()).getPath();
        PropModel model = PropModel.get(name);
        if (model == null) return;

        String clip = prop.clip();
        float seconds = clip == null ? 0.0F : prop.clipSeconds(partialTick);
        if (clip != null && seconds >= model.length(clip)) {
            prop.clearClip();
            clip = null;
        }
        boolean loop = clip == null;
        if (loop) {
            clip = prop.baseClip();
            seconds = prop.baseSeconds(partialTick);
        }

        float scale = scaleOf(name);
        pose.pushPose();
        pose.translate(0.5D, 0.0D, 0.5D);
        if (state.hasProperty(GoldLanternBlock.HANGING) && state.getValue(GoldLanternBlock.HANGING)) pose.translate(0.0D, HANGING_OFFSET, 0.0D);
        pose.mulPose(Axis.YP.rotationDegrees(angleOf(state.getValue(PropBlock.FACING))));
        pose.scale(scale, scale, scale);
        model.render(pose, buffers, clip, seconds, loop, light, overlay, true);
        pose.popPose();
    }
}
