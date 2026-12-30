package changmin.changmin_villager_turret.mounts.client;

import changmin.changmin_villager_turret.queen.client.BoneMesh;
import software.bernie.geckolib.core.animation.Animation;
import changmin.changmin_villager_turret.client.geo.PoseModel;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.GlowRenderType;
import changmin.changmin_villager_turret.feature.animation.UnitAnimator;
import changmin.changmin_villager_turret.mounts.HeroMount;
import changmin.changmin_villager_turret.mounts.MountKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtils;

import java.util.Collections;

/** 화면에 그려지는 탈것 한 마리. 영웅마다 하나씩 있고, 그리면서 안장의 자리를 적어 둡니다. */
final class MountBody implements GeoAnimatable {

    private static final Drawer DRAWER = new Drawer();
    /** 걸음이 바뀔 때 자세를 잇는 시간(틱) */
    private static final int BLEND_TICKS = 5;
    /** 이 속도(블록/초)로 움직일 때 발이 미끄러지지 않습니다. 도안의 걸음에서 잰 값 */
    private static final double WALK_PACE = 0.94D;
    private static final double RUN_PACE = 5.6D;

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);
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
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "main", 0, event -> {
            AnimationController<?> controller = event.getController();
            HeroMount.State state = this.mount.state();
            boolean once = state == HeroMount.State.APPEAR || state == HeroMount.State.RAM;
            // 나타나는 동작은 작은 점에서 시작하므로 앞 자세에서 이어 붙이지 않습니다.
            controller.setTransitionLength(state == HeroMount.State.APPEAR || this.shown == HeroMount.State.NONE ? 0
                    : state == HeroMount.State.RAM ? UnitAnimator.TRANSITION_TICKS : BLEND_TICKS);
            if (state != this.shown && once) controller.forceAnimationReset();
            this.shown = state;
            String name = state == HeroMount.State.APPEAR ? "appear" : state == HeroMount.State.RAM ? "ram"
                    : this.mount.isStill() ? "idle" : this.mount.isRunning() ? "run" : "walk";
            controller.setAnimation(RawAnimation.begin().then(name, once ? Animation.LoopType.HOLD_ON_LAST_FRAME : Animation.LoopType.LOOP));
            return PlayState.CONTINUE;
        }));
    }

    /** 시간은 자세를 잡을 때마다 직접 넣습니다. */
    @Override public double getTick(Object piece) { return 0.0D; }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.factory;
    }

    private static final class Model extends PoseModel<MountBody> {

        private static ResourceLocation file(MountBody body, String folder, String suffix) {
            MountKind kind = body.mount.kind;
            return new ResourceLocation(changmin_villager_turret.MODID, folder + kind.id + suffix);
        }

        @Override public ResourceLocation getModelResource(MountBody body) { return file(body, "geo/", ".geo.json"); }
        @Override public ResourceLocation getAnimationResource(MountBody body) { return file(body, "animations/", ".animation.json"); }
        @Override public ResourceLocation getTextureResource(MountBody body) { return file(body, "textures/entity/", ".png"); }
    }

    private static final class Drawer {

        private static final String LIT = "_lit";

        private final Model model = new Model();
        private boolean glowing;
        private Saddle saddle;

        Saddle draw(MountBody body, PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
            this.model.pose(body, body.clock);
            BakedGeoModel shape = this.model.getBakedModel(this.model.getModelResource(body));
            ResourceLocation texture = this.model.getTextureResource(body);
            this.saddle = null;
            this.glowing = false;
            for (GeoBone bone : shape.topLevelBones()) walk(bone, pose, buffer.getBuffer(RenderType.entityCutoutNoCull(texture)), light, overlay);
            if (body.mount.kind == MountKind.FLAME_HORSE) {
                this.glowing = true;
                VertexConsumer glow = buffer.getBuffer(GlowRenderType.glow(GlowRenderType.maskOf(texture)));
                for (GeoBone bone : shape.topLevelBones()) walk(bone, pose, glow, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
            return this.saddle;
        }

        private void walk(GeoBone bone, PoseStack pose, VertexConsumer consumer, int light, int overlay) {
            pose.pushPose();
            RenderUtils.prepMatrixForBone(pose, bone);
            if (!this.glowing && bone.getName().equals("seat")) {
                pose.pushPose();
                RenderUtils.translateToPivotPoint(pose, bone);
                this.saddle = new Saddle(pose.last().pose(), pose.last().normal());
                pose.popPose();
            }
            // 빛나는 겹에서는 빛나는 상자를 모아 둔 뼈만 그립니다. (tools/mounts/import_art.py)
            if (!this.glowing || bone.getName().endsWith(LIT)) BoneMesh.draw(bone, pose, consumer, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
            for (GeoBone child : bone.getChildBones()) walk(child, pose, consumer, light, overlay);
            pose.popPose();
        }
    }
}
