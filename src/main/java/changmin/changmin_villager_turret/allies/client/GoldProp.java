package changmin.changmin_villager_turret.allies.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.GlowRenderType;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.IAnimatableModel;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType.EDefaultLoopTypes;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.renderers.geo.IGeoRenderer;
import software.bernie.geckolib3.resource.GeckoLibCache;
import software.bernie.geckolib3.util.GeckoLibUtil;

import java.util.Collections;

/** 엔티티 없이 그리는 도안 모델 하나(발밑의 금, 깨지는 조각, 손에 든 지팡이). 시간을 직접 넣어 움직입니다. */
final class GoldProp implements IAnimatable {

    /** 도안은 32칸 = 1블록 */
    private static final float MODEL_SCALE = 0.5F;
    private static final Drawer DRAWER = new Drawer();

    // GeckoLib은 엔티티 렌더러의 모델만 저절로 찾습니다. 이 소품의 모델은 직접 알려 줘야 동작이 나옵니다.
    static {
        AnimationController.addModelFetcher(animatable -> animatable instanceof GoldProp ? (IAnimatableModel) DRAWER.model : null);
    }

    private final AnimationFactory factory = GeckoLibUtil.createFactory(this);
    private final String name;
    private final AnimationBuilder animation;
    private final boolean shines;
    private double ticks;

    GoldProp(String name, String animation, boolean loop) {
        this.name = name;
        this.animation = new AnimationBuilder().addAnimation(animation, loop ? EDefaultLoopTypes.LOOP : EDefaultLoopTypes.HOLD_ON_LAST_FRAME);
        this.shines = Minecraft.getInstance().getResourceManager().hasResource(file("textures/entity/", "_shine.png"));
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
        this.ticks = ticks;
        DRAWER.draw(this, poseStack, buffer, light);
    }

    private ResourceLocation file(String folder, String suffix) {
        return new ResourceLocation(changmin_villager_turret.MODID, folder + this.name + suffix);
    }

    @Override
    public void registerControllers(AnimationData data) {
        data.addAnimationController(new AnimationController<>(this, "main", 0, event -> {
            event.getController().setAnimation(this.animation);
            return PlayState.CONTINUE;
        }));
    }

    @Override public AnimationFactory getFactory() { return this.factory; }

    private static final class Model extends AnimatedGeoModel<GoldProp> {
        @Override public ResourceLocation getModelLocation(GoldProp prop) { return prop.file("geo/", ".geo.json"); }
        @Override public ResourceLocation getAnimationFileLocation(GoldProp prop) { return prop.file("animations/", ".animation.json"); }
        @Override public ResourceLocation getTextureLocation(GoldProp prop) { return prop.file("textures/entity/", ".png"); }

        void pose(GoldProp prop) {
            AnimationData data = prop.factory.getOrCreateAnimationData(0);
            if (data.startTick == -1) data.startTick = 0;
            data.tick = prop.ticks;
            AnimationEvent<GoldProp> state = new AnimationEvent<>(prop, 0.0F, 0.0F, 0.0F, false, Collections.emptyList());
            state.animationTick = prop.ticks;
            this.getAnimationProcessor().preAnimationSetup(prop, prop.ticks);
            if (!this.getAnimationProcessor().getModelRendererList().isEmpty()) {
                this.getAnimationProcessor().tickAnimation(prop, 0, prop.ticks, state, GeckoLibCache.getInstance().parser, this.shouldCrashOnMissing);
            }
        }
    }

    private static final class Drawer implements IGeoRenderer<GoldProp> {

        private final Model model = new Model();
        private MultiBufferSource buffer;

        void draw(GoldProp prop, PoseStack poseStack, MultiBufferSource buffer, int light) {
            GeoModel shape = this.model.getModel(this.model.getModelLocation(prop));
            this.model.pose(prop);
            ResourceLocation texture = this.getTextureLocation(prop);
            pass(shape, prop, RenderType.entityCutoutNoCull(texture), poseStack, buffer, light);
            pass(shape, prop, GlowRenderType.glow(GlowRenderType.maskOf(texture)), poseStack, buffer, LightTexture.FULL_BRIGHT);
            if (prop.shines) pass(shape, prop, GoldRenderTypes.shine(prop.file("textures/entity/", "_shine.png")), poseStack, buffer, light);
        }

        private void pass(GeoModel shape, GoldProp prop, RenderType type, PoseStack poseStack, MultiBufferSource buffer, int light) {
            this.render(shape, prop, 0.0F, type, poseStack, buffer, buffer.getBuffer(type), light, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        }

        @Override public Model getGeoModelProvider() { return this.model; }
        @Override public ResourceLocation getTextureLocation(GoldProp prop) { return this.model.getTextureLocation(prop); }
        @Override public MultiBufferSource getCurrentRTB() { return this.buffer; }
        @Override public void setCurrentRTB(MultiBufferSource buffer) { this.buffer = buffer; }
    }
}
