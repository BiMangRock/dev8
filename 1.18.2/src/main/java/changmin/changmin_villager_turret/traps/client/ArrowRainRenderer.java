package changmin.changmin_villager_turret.traps.client;

import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.traps.ArrowRainEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

/** 쏟아지는 화살과 땅에 꽂힌 화살 */
class ArrowRainRenderer extends EntityRenderer<ArrowRainEntity> {

    private static final double HEIGHT = 18.0D;
    private static final double BURIED = 0.14D;

    private final Piece arrow = new Piece("support_arrow", "idle", true);

    ArrowRainRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void render(ArrowRainEntity rain, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        double now = rain.age() - 1 + partialTick;
        for (int i = 0; i < rain.arrows().size(); i++) {
            double since = now - ArrowRainEntity.lands(i);
            if (since < -ArrowRainEntity.FALL || since > ArrowRainEntity.STAY) continue;
            Vec3 at = rain.arrows().get(i).subtract(rain.getPosition(partialTick));
            double up = since < 0.0D ? -since / ArrowRainEntity.FALL : 0.0D;
            float size = (float) Math.min(1.0D, (ArrowRainEntity.STAY - since) / 8.0D);
            pose.pushPose();
            pose.translate(at.x, at.y - BURIED, at.z);
            pose.mulPose(Vector3f.YP.rotation(i * 2.4F));
            // 비스듬히 떨어지고, 꽂힌 뒤에는 잠깐 떨립니다
            float lean = 0.1F + (i * 7 % 5) * 0.03F;
            if (since > 0.0D && since < 8.0D) lean += (float) (0.09D * Math.sin(since * 2.4D) * (1.0D - since / 8.0D));
            pose.mulPose(Vector3f.XP.rotation(lean));
            pose.translate(0.0D, up * HEIGHT, 0.0D);
            pose.scale(size, size, size);
            Shown.still(this.arrow, 0.0D, pose, buffer, light);
            pose.popPose();
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ArrowRainEntity rain) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
