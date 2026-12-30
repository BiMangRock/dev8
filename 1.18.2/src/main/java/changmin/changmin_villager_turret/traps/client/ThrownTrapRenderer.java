package changmin.changmin_villager_turret.traps.client;

import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.traps.ThrownTrapEntity;
import changmin.changmin_villager_turret.traps.TrapKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.EnumMap;
import java.util.Map;

/** 함정 터렛이 던져 빙글 돌며 날아가는 함정. 날아가는 동안 제 크기로 커집니다. */
class ThrownTrapRenderer extends EntityRenderer<ThrownTrapEntity> {

    private final Map<TrapKind, Piece> pieces = new EnumMap<>(TrapKind.class);

    ThrownTrapRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.4F;
        for (TrapKind kind : TrapKind.values()) this.pieces.put(kind, new Piece(kind.id, "idle", true));
    }

    @Override
    public void render(ThrownTrapEntity thrown, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        Shown.face(pose, thrown.getYRot());
        float size = Mth.clamp((thrown.tickCount + partialTick) / 12.0F, 0.0F, 1.0F) * 0.55F + 0.45F;
        pose.translate(0.0D, 0.3D, 0.0D);
        pose.mulPose(Vector3f.XP.rotationDegrees(-thrown.spin(partialTick)));
        pose.translate(0.0D, -0.3D, 0.0D);
        pose.scale(size, size, size);
        if (thrown.kind() == TrapKind.BOULDER) Shown.ramp(pose);
        Shown.still(this.pieces.get(thrown.kind()), 0.0D, Shown::aboveGround, pose, buffer, light);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(ThrownTrapEntity thrown) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
