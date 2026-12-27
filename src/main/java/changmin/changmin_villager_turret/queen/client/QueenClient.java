package changmin.changmin_villager_turret.queen.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.queen.GoldenGuardEntity;
import changmin.changmin_villager_turret.queen.QueenEntities;
import changmin.changmin_villager_turret.queen.QueenGoldEntity;
import changmin.changmin_villager_turret.queen.QueenShotEntity;
import changmin.changmin_villager_turret.queen.QueenVaultEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib3.geo.render.built.GeoBone;

import java.util.Map;
import java.util.WeakHashMap;

/** 화면 쪽 등록. 서버에서는 불러오지 않습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class QueenClient {

    private QueenClient() {}

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(QueenEntities.GOLDEN_QUEEN.get(), GoldenQueenRenderer::new);
        event.registerEntityRenderer(QueenEntities.GOLDEN_GUARD.get(), Guard::new);
        event.registerEntityRenderer(QueenEntities.BRIBED.get(), BribedRenderer::new);
        event.registerEntityRenderer(QueenEntities.SHOT.get(), Shot::new);
        event.registerEntityRenderer(QueenEntities.GOLD.get(), Gold::new);
        event.registerEntityRenderer(QueenEntities.VAULT.get(), Vault::new);
    }

    private static final class Guard extends UnitGeoRenderer<GoldenGuardEntity> {

        Guard(EntityRendererProvider.Context context) {
            super(context, "golden_guard", 0.5F);
            this.layerRenderers.clear();
        }

        @Override
        public boolean shouldShowName(GoldenGuardEntity guard) {
            return false;
        }

        @Override
        public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, float red, float green, float blue, float alpha) {
            Piece.walk(bone, pose, out, light, overlay, each -> true, null);
        }
    }

    private abstract static class Prop<T extends Entity> extends EntityRenderer<T> {

        Prop(EntityRendererProvider.Context context) {
            super(context);
        }

        static double clock(Entity entity, float partialTick) {
            return entity.level.getGameTime() % 240000L + partialTick;
        }

        @Override
        public ResourceLocation getTextureLocation(T entity) {
            return new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/queen_coin.png");
        }
    }

    /** 날아가는 금화, 금괴, 돈주머니 */
    private static final class Shot extends Prop<QueenShotEntity> {

        private final Piece[] pieces = {new Piece("queen_coin", "roll", true), new Piece("queen_ingot", "roll", true), new Piece("queen_purse", "roll", true)};

        Shot(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(QueenShotEntity shot, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            Piece piece = this.pieces[shot.kind()];
            piece.pose(clock(shot, partialTick));
            pose.pushPose();
            pose.mulPose(Vector3f.YP.rotationDegrees(shot.getId() * 47.0F % 360.0F));
            if (shot.kind() != QueenShotEntity.PURSE) pose.scale(1.15F, 1.15F, 1.15F);
            piece.draw(pose, buffer, light, bone -> true, null);
            pose.popPose();
        }
    }

    /** 땅에 떨어진 금 */
    private static final class Gold extends Prop<QueenGoldEntity> {

        private final Piece coin = new Piece("queen_coin", "idle", true);
        private final Piece ingot = new Piece("queen_ingot", "idle", true);

        Gold(EntityRendererProvider.Context context) {
            super(context);
            this.shadowRadius = 0.12F;
        }

        @Override
        public void render(QueenGoldEntity gold, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            Piece piece = gold.isIngot() ? this.ingot : this.coin;
            piece.pose(clock(gold, partialTick));
            float age = gold.tickCount + partialTick;
            pose.pushPose();
            if (gold.isOnGround()) pose.translate(0.0D, 0.06D + 0.04D * Mth.sin(age * 0.12F + gold.getId()), 0.0D);
            pose.mulPose(Vector3f.YP.rotationDegrees(gold.getYRot()));
            pose.scale(1.2F, 1.2F, 1.2F);
            piece.draw(pose, buffer, light, bone -> true, null);
            pose.popPose();
            super.render(gold, yaw, partialTick, pose, buffer, light);
        }
    }

    private static final class Vault extends Prop<QueenVaultEntity> {

        private final Map<QueenVaultEntity, Piece> pieces = new WeakHashMap<>();

        Vault(EntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public void render(QueenVaultEntity vault, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
            Piece piece = this.pieces.computeIfAbsent(vault, key -> new Piece("queen_vault", "drop", false));
            piece.pose(vault.tickCount + partialTick);
            this.shadowRadius = 1.1F * vault.size();
            pose.pushPose();
            pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - vault.getYRot()));
            pose.scale(vault.size(), vault.size(), vault.size());
            piece.draw(pose, buffer, light, bone -> true, null);
            pose.popPose();
            super.render(vault, yaw, partialTick, pose, buffer, light);
        }
    }
}
