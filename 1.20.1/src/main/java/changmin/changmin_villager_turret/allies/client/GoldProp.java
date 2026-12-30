package changmin.changmin_villager_turret.allies.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import software.bernie.geckolib.cache.object.GeoBone;
import changmin.changmin_villager_turret.queen.client.Piece;
import software.bernie.geckolib.core.animation.Animation;
import changmin.changmin_villager_turret.client.geo.PoseModel;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.GlowRenderType;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Collections;

/** 엔티티 없이 그리는 도안 모델 하나(발밑의 금, 깨지는 조각, 손에 든 지팡이). 시간을 직접 넣어 움직입니다. */
final class GoldProp implements GeoAnimatable {

    /** 도안은 32칸 = 1블록 */
    private static final float MODEL_SCALE = 0.5F;
    private static final Model MODEL = new Model();

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);
    private final String name;
    private final RawAnimation animation;
    private final boolean shines;

    GoldProp(String name, String animation, boolean loop) {
        this.name = name;
        this.animation = RawAnimation.begin().then(animation, loop ? Animation.LoopType.LOOP : Animation.LoopType.HOLD_ON_LAST_FRAME);
        this.shines = Minecraft.getInstance().getResourceManager().getResource(file("textures/entity/", "_shine.png")).isPresent();
    }

    /** 동작을 시작한 지 ticks가 지난 모습으로 그립니다. */
    void draw(double ticks, PoseStack poseStack, MultiBufferSource buffer, int light) {
        poseStack.pushPose();
        poseStack.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
        drawUnscaled(ticks, poseStack, buffer, light);
        poseStack.popPose();
    }

    /** 이미 줄여 둔 다른 모델에 붙여 그릴 때 씁니다. */
    void drawUnscaled(double ticks, PoseStack poseStack, MultiBufferSource buffer, int light) {
        MODEL.pose(this, ticks);
        ResourceLocation texture = file("textures/entity/", ".png");
        pass(RenderType.entityCutoutNoCull(texture), poseStack, buffer, light);
        pass(GlowRenderType.glow(GlowRenderType.maskOf(texture)), poseStack, buffer, LightTexture.FULL_BRIGHT);
        if (this.shines) pass(GoldRenderTypes.shine(file("textures/entity/", "_shine.png")), poseStack, buffer, light);
    }

    private void pass(RenderType type, PoseStack poseStack, MultiBufferSource buffer, int light) {
        VertexConsumer consumer = buffer.getBuffer(type);
        for (GeoBone bone : MODEL.getBakedModel(MODEL.getModelResource(this)).topLevelBones()) {
            Piece.walk(bone, poseStack, consumer, light, OverlayTexture.NO_OVERLAY, each -> true, null);
        }
    }

    private ResourceLocation file(String folder, String suffix) {
        return new ResourceLocation(changmin_villager_turret.MODID, folder + this.name + suffix);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "main", 0, event -> {
            event.getController().setAnimation(this.animation);
            return PlayState.CONTINUE;
        }));
    }

    /** 시간은 자세를 잡을 때마다 직접 넣습니다. */
    @Override public double getTick(Object piece) { return 0.0D; }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return this.factory; }

    private static final class Model extends PoseModel<GoldProp> {
        @Override public ResourceLocation getModelResource(GoldProp prop) { return prop.file("geo/", ".geo.json"); }
        @Override public ResourceLocation getAnimationResource(GoldProp prop) { return prop.file("animations/", ".animation.json"); }
        @Override public ResourceLocation getTextureResource(GoldProp prop) { return prop.file("textures/entity/", ".png"); }
    }
}
