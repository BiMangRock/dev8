package changmin.changmin_villager_turret.rock.client;

import changmin.changmin_villager_turret.queen.client.BoneMesh;
import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.rock.RockBoulderEntity;
import changmin.changmin_villager_turret.rock.RockCairnEntity;
import changmin.changmin_villager_turret.rock.RockProp;
import changmin.changmin_villager_turret.rock.RockRidgeEntity;
import changmin.changmin_villager_turret.rock.RockStoneEntity;
import changmin.changmin_villager_turret.rock.RockUpheavalEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;

import java.util.Map;
import java.util.WeakHashMap;

/** 바우의 스킬이 내놓은 돌들. 도안의 모델을 나이에 맞춰 움직이고, 흩어지는 조각을 함께 그립니다. */
class RockPropRenderer extends EntityRenderer<RockProp> {

    private final Map<RockProp, Piece[]> pieces = new WeakHashMap<>();

    RockPropRenderer(EntityRendererProvider.Context context) {
        super(context);
        BoneMesh.clear();
    }

    @Override
    public void render(RockProp prop, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        pose.pushPose();
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - prop.getYRot()));
        double age = prop.age() - 1 + partialTick;
        Piece[] own = this.pieces.computeIfAbsent(prop, RockPropRenderer::pieces);
        if (prop instanceof RockStoneEntity stone) stone(stone, own[0], age, pose, buffer, light);
        else if (prop instanceof RockBoulderEntity boulder) boulder(boulder, own[0], age, partialTick, pose, buffer, light);
        else if (prop instanceof RockCairnEntity cairn) cairn(cairn, own, age, pose, buffer, light);
        else if (prop instanceof RockRidgeEntity ridge) ridge(ridge, own[0], age, pose, buffer, light);
        else if (age < 28.0D) show(own[0], "burst", false, age, pose, buffer, light);
        pose.popPose();
        RockEffects.draw(prop.show, pose, buffer, prop.getPosition(partialTick), prop.tickCount + partialTick, light);
    }

    private static Piece[] pieces(RockProp prop) {
        if (prop instanceof RockStoneEntity) return new Piece[]{new Piece("rock_stone", "idle", true)};
        if (prop instanceof RockBoulderEntity) return new Piece[]{new Piece("rock_boulder", "idle", true)};
        if (prop instanceof RockCairnEntity) return new Piece[]{new Piece("rock_cairn", "rise", false), new Piece("rock_cairn_fx", "rise", false)};
        if (prop instanceof RockUpheavalEntity) return new Piece[]{new Piece("rock_upheaval", "burst", false)};
        return new Piece[]{new Piece("rock_ridge", "rise", false)};
    }

    private static void show(Piece piece, String animation, boolean loop, double time, PoseStack pose, MultiBufferSource buffer, int light) {
        piece.play(animation, loop);
        piece.pose(Math.max(0.0D, time));
        piece.draw(pose, buffer, light, bone -> true, null);
        piece.drawGlow(pose, buffer, bone -> true);
    }

    private static void stone(RockStoneEntity stone, Piece piece, double age, PoseStack pose, MultiBufferSource buffer, int light) {
        if (stone.isEnded()) return;
        float size = stone.size();
        pose.mulPose(Vector3f.XP.rotation((float) (-age * 0.8D)));
        pose.mulPose(Vector3f.ZP.rotation((float) (age * 0.45D) + stone.getId()));
        pose.scale(size, size, size);
        show(piece, "idle", true, age, pose, buffer, light);
    }

    private static void boulder(RockBoulderEntity boulder, Piece piece, double age, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        if (boulder.isEnded()) return;
        double up = 1.0D - Mth.clamp(age / RockBoulderEntity.RISE_TICKS, 0.0D, 1.0D), waiting = age < RockBoulderEntity.PUNCH_TICK ? 1.0D : 0.0D;
        pose.translate(0.0D, RockBoulderEntity.RADIUS - 1.9D * up * up * up + 0.12D * waiting * Math.sin(Math.PI * Mth.clamp((age - 5.0D) / 6.0D, 0.0D, 1.0D)), 0.0D);
        pose.mulPose(Vector3f.XP.rotation((float) (-Mth.lerp(partialTick, boulder.rolledBefore, boulder.rolled) / RockBoulderEntity.RADIUS + 0.3D * up)));
        pose.translate(0.0D, -RockBoulderEntity.RADIUS, 0.0D);
        show(piece, "idle", true, age, pose, buffer, light);
    }

    private static void cairn(RockCairnEntity cairn, Piece[] own, double age, PoseStack pose, MultiBufferSource buffer, int light) {
        double ended = age - cairn.endedAt() + 1.0D;
        if (cairn.isEnded() && ended > (cairn.isBurst() ? RockCairnEntity.BURST_TICKS : RockCairnEntity.SINK_TICKS)) return;
        String animation = age < RockCairnEntity.RISE_TICKS ? "rise" : "idle";
        if (cairn.isBurst()) animation = "burst";
        else if (cairn.isEnded()) pose.translate(0.0D, -1.7D * Mth.square(ended / RockCairnEntity.SINK_TICKS), 0.0D);
        for (Piece piece : own) show(piece, animation, animation.equals("idle"), age, pose, buffer, light);
    }

    private static void ridge(RockRidgeEntity ridge, Piece piece, double age, PoseStack pose, MultiBufferSource buffer, int light) {
        double sunk = age - ridge.sinkAt();
        if (sunk > RockRidgeEntity.SINK_TICKS) return;
        float size = (float) RockRidgeEntity.SCALE;
        pose.scale(size, size, size);
        pose.translate(0.0D, 0.0D, -RockRidgeEntity.SHIFT / 16.0D);
        show(piece, sunk >= 0.0D ? "sink" : age < RockRidgeEntity.RISE_TICKS ? "rise" : "idle", sunk < 0.0D && age >= RockRidgeEntity.RISE_TICKS, age, pose, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(RockProp prop) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
