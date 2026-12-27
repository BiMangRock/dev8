package changmin.changmin_villager_turret.mounts.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.GlowRenderType;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.mounts.HeroMount;
import changmin.changmin_villager_turret.mounts.MountKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix3f;
import com.mojang.math.Matrix4f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib3.core.IAnimatable;
import software.bernie.geckolib3.core.IAnimatableModel;
import software.bernie.geckolib3.core.PlayState;
import software.bernie.geckolib3.core.builder.AnimationBuilder;
import software.bernie.geckolib3.core.builder.ILoopType.EDefaultLoopTypes;
import software.bernie.geckolib3.core.controller.AnimationController;
import software.bernie.geckolib3.core.event.predicate.AnimationEvent;
import software.bernie.geckolib3.core.manager.AnimationData;
import software.bernie.geckolib3.core.manager.AnimationFactory;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.renderers.geo.IGeoRenderer;
import software.bernie.geckolib3.resource.GeckoLibCache;
import software.bernie.geckolib3.util.GeckoLibUtil;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.Collections;

/** 화면에 그려지는 탈것 한 마리. 영웅마다 하나씩 있고, 그리면서 안장의 자리를 적어 둡니다. */
final class MountBody implements IAnimatable {

    private static final Drawer DRAWER = new Drawer();
    /** 걸음이 바뀔 때 자세를 잇는 시간(틱) */
    private static final double BLEND_TICKS = 5.0D;
    /** 이 속도(블록/초)로 움직일 때 발이 미끄러지지 않습니다. 도안의 걸음에서 잰 값 */
    private static final double WALK_PACE = 0.94D;
    private static final double RUN_PACE = 5.6D;

    // GeckoLib은 엔티티 렌더러의 모델만 저절로 찾습니다. 탈것의 모델은 직접 알려 줘야 동작이 나옵니다.
    static {
        AnimationController.addModelFetcher(animatable -> animatable instanceof MountBody ? (IAnimatableModel) DRAWER.model : null);
    }

    private final AnimationFactory factory = GeckoLibUtil.createFactory(this);
    private final HeroMount mount;
    private double clock;
    private double lastFrame = Double.NaN;
    private HeroMount.State shown = HeroMount.State.NONE;

    MountBody(HeroMount mount) {
        this.mount = mount;
    }

    /** 안장의 자리: 그림 좌표계(회전까지 담긴 행렬) */
    record Saddle(Matrix4f pose, Matrix3f normal) {}

    Saddle draw(double now, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        // 발이 미끄러지지 않도록 움직이는 속도에 맞춰 시간을 빠르거나 느리게 흘립니다.
        if (!Double.isNaN(this.lastFrame)) this.clock += Mth.clamp(now - this.lastFrame, 0.0D, 10.0D) * rate();
        this.lastFrame = now;
        return DRAWER.draw(this, pose, buffer, light, overlay);
    }

    private double rate() {
        if (this.mount.state() != HeroMount.State.RIDE || this.mount.isStill()) return 1.0D;
        return this.mount.isRunning() ? Mth.clamp(this.mount.speed() / RUN_PACE, 0.6D, 1.5D) : Mth.clamp(this.mount.speed() / WALK_PACE, 0.7D, 2.2D);
    }

    @Override
    public void registerControllers(AnimationData data) {
        data.addAnimationController(new AnimationController<>(this, "main", 0, event -> {
            AnimationController<?> controller = event.getController();
            HeroMount.State state = this.mount.state();
            boolean once = state == HeroMount.State.APPEAR || state == HeroMount.State.RAM;
            // 나타나는 동작은 작은 점에서 시작하므로 앞 자세에서 이어 붙이지 않습니다.
            controller.transitionLengthTicks = state == HeroMount.State.APPEAR || this.shown == HeroMount.State.NONE ? 0.0D
                    : state == HeroMount.State.RAM ? UnitAnimator.TRANSITION_TICKS : BLEND_TICKS;
            if (state != this.shown && once) controller.markNeedsReload();
            this.shown = state;
            String name = state == HeroMount.State.APPEAR ? "appear" : state == HeroMount.State.RAM ? "ram"
                    : this.mount.isStill() ? "idle" : this.mount.isRunning() ? "run" : "walk";
            controller.setAnimation(new AnimationBuilder().addAnimation(name, once ? EDefaultLoopTypes.HOLD_ON_LAST_FRAME : EDefaultLoopTypes.LOOP));
            return PlayState.CONTINUE;
        }));
    }

    @Override
    public AnimationFactory getFactory() {
        return this.factory;
    }

    private static final class Model extends AnimatedGeoModel<MountBody> {

        private static ResourceLocation file(MountBody body, String folder, String suffix) {
            MountKind kind = body.mount.kind;
            return new ResourceLocation(changmin_villager_turret.MODID, folder + kind.id + suffix);
        }

        @Override public ResourceLocation getModelLocation(MountBody body) { return file(body, "geo/", ".geo.json"); }
        @Override public ResourceLocation getAnimationFileLocation(MountBody body) { return file(body, "animations/", ".animation.json"); }
        @Override public ResourceLocation getTextureLocation(MountBody body) { return file(body, "textures/entity/", ".png"); }

        void pose(MountBody body) {
            AnimationData data = body.factory.getOrCreateAnimationData(0);
            if (data.startTick == -1) data.startTick = 0;
            data.tick = body.clock;
            AnimationEvent<MountBody> state = new AnimationEvent<>(body, 0.0F, 0.0F, 0.0F, false, Collections.emptyList());
            state.animationTick = body.clock;
            this.getAnimationProcessor().preAnimationSetup(body, body.clock);
            if (!this.getAnimationProcessor().getModelRendererList().isEmpty()) {
                this.getAnimationProcessor().tickAnimation(body, 0, body.clock, state, GeckoLibCache.getInstance().parser, this.shouldCrashOnMissing);
            }
        }
    }

    private static final class Drawer implements IGeoRenderer<MountBody> {

        private static final String LIT = "_lit";

        private final Model model = new Model();
        private MultiBufferSource buffer;
        private boolean glowing;
        private Saddle saddle;

        Saddle draw(MountBody body, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
            GeoModel shape = this.model.getModel(this.model.getModelLocation(body));
            this.model.pose(body);
            ResourceLocation texture = this.getTextureLocation(body);
            this.saddle = null;
            this.glowing = false;
            pass(shape, body, RenderType.entityCutoutNoCull(texture), pose, buffer, light, overlay);
            if (body.mount.kind == MountKind.FLAME_HORSE) {
                this.glowing = true;
                pass(shape, body, GlowRenderType.glow(GlowRenderType.maskOf(texture)), pose, buffer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
            return this.saddle;
        }

        private void pass(GeoModel shape, MountBody body, RenderType type, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
            this.render(shape, body, 0.0F, type, pose, buffer, buffer.getBuffer(type), light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        }

        @Override
        public void renderRecursively(GeoBone bone, PoseStack pose, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
            if (!this.glowing && bone.getName().equals("seat")) {
                pose.pushPose();
                RenderUtils.prepMatrixForBone(pose, bone);
                RenderUtils.translateToPivotPoint(pose, bone);
                this.saddle = new Saddle(pose.last().pose().copy(), pose.last().normal().copy());
                pose.popPose();
            }
            IGeoRenderer.super.renderRecursively(bone, pose, consumer, light, overlay, red, green, blue, alpha);
        }

        /** 빛나는 겹에서는 빛나는 상자를 모아 둔 뼈만 그립니다. (tools/mounts/import_art.py) */
        @Override
        public void renderCubesOfBone(GeoBone bone, PoseStack pose, VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
            if (this.glowing && !bone.getName().endsWith(LIT)) return;
            IGeoRenderer.super.renderCubesOfBone(bone, pose, consumer, light, overlay, red, green, blue, alpha);
        }

        @Override public Model getGeoModelProvider() { return this.model; }
        @Override public ResourceLocation getTextureLocation(MountBody body) { return this.model.getTextureLocation(body); }
        @Override public MultiBufferSource getCurrentRTB() { return this.buffer; }
        @Override public void setCurrentRTB(MultiBufferSource buffer) { this.buffer = buffer; }
    }
}
