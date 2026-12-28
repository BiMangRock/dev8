package changmin.changmin_villager_turret.traps.client;

import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.traps.TrapBoulderEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;

/** 굴러가는 바위 */
class TrapBoulderRenderer extends EntityRenderer<TrapBoulderEntity> {

    private final Piece piece = new Piece("boulder", "idle", true);

    TrapBoulderRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.6F;
    }

    @Override
    public void render(TrapBoulderEntity boulder, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        Shown.face(pose, boulder.getYRot());
        pose.mulPose(Vector3f.XP.rotation((float) -boulder.turn(partialTick)));
        Shown.still(this.piece, 0.0D, pose, buffer, light);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(TrapBoulderEntity boulder) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
