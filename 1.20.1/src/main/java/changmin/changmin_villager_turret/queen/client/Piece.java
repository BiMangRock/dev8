package changmin.changmin_villager_turret.queen.client;

import software.bernie.geckolib.core.animation.Animation;
import changmin.changmin_villager_turret.client.geo.PoseModel;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.GlowRenderType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtils;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/** 엔티티에 묶이지 않은 도안 모델 하나(탈것, 금고, 금화, 쏟아지는 금). 시간을 직접 넣어 움직입니다. */
public final class Piece implements GeoAnimatable {

    /** 도안은 32칸 = 1블록 */
    public static final float MODEL_SCALE = 0.5F;
    /** 모델마다 뼈 목록을 하나씩 두어, 모델을 바꿔 그릴 때마다 뼈를 다시 등록하지 않게 합니다. */
    private static final Map<String, Model> MODELS = new HashMap<>();

    private final AnimatableInstanceCache factory = GeckoLibUtil.createInstanceCache(this);
    private final Model model;
    private final ResourceLocation texture;
    private String animation;
    private boolean loop;

    public Piece(String name, String animation, boolean loop) {
        this.model = MODELS.computeIfAbsent(name, Model::new);
        this.texture = file("textures/entity/", name, ".png");
        this.animation = animation;
        this.loop = loop;
    }

    private static ResourceLocation file(String folder, String name, String suffix) {
        return new ResourceLocation(changmin_villager_turret.MODID, folder + name + suffix);
    }

    public void play(String animation, boolean loop) {
        this.animation = animation;
        this.loop = loop;
    }

    /** ticks까지 시간이 흐른 자세를 잡습니다. ticks는 줄어들지 않아야 합니다. */
    public void pose(double ticks) {
        this.model.pose(this, ticks);
    }

    @Nullable
    public GeoBone bone(String name) {
        return (GeoBone) this.model.getAnimationProcessor().getBone(name);
    }

    /**
     * 잡아 둔 자세로 그립니다.
     *
     * @param shown 그릴 뼈. 빠진 뼈는 아래에 달린 뼈까지 그리지 않습니다
     * @param seen  지나간 뼈마다 그 뼈의 자리를 알려 줍니다
     */
    public void draw(PoseStack pose, MultiBufferSource buffer, int light, Predicate<GeoBone> shown, @Nullable BiConsumer<GeoBone, PoseStack> seen) {
        pass(pose, buffer.getBuffer(RenderType.entityCutoutNoCull(this.texture)), light, shown, seen);
    }

    /** 빛나는 픽셀이 있는 뼈만 덧그립니다. */
    public void drawGlow(PoseStack pose, MultiBufferSource buffer, Predicate<GeoBone> shown) {
        pass(pose, buffer.getBuffer(GlowRenderType.glow(GlowRenderType.maskOf(this.texture))), LightTexture.FULL_BRIGHT, shown, null);
    }

    private void pass(PoseStack pose, VertexConsumer out, int light, Predicate<GeoBone> shown, @Nullable BiConsumer<GeoBone, PoseStack> seen) {
        BakedGeoModel shape = this.model.getBakedModel(this.model.getModelResource(this));
        pose.pushPose();
        pose.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
        for (GeoBone bone : shape.topLevelBones()) walk(bone, pose, out, light, OverlayTexture.NO_OVERLAY, shown, seen);
        pose.popPose();
    }

    public static void walk(GeoBone bone, PoseStack pose, VertexConsumer out, int light, int overlay, Predicate<GeoBone> shown, @Nullable BiConsumer<GeoBone, PoseStack> seen) {
        if (!shown.test(bone) || Math.abs(bone.getScaleX()) < 0.02F && Math.abs(bone.getScaleY()) < 0.02F) return;
        pose.pushPose();
        RenderUtils.prepMatrixForBone(pose, bone);
        if (seen != null) seen.accept(bone, pose);
        BoneMesh.draw(bone, pose, out, light, overlay, 1.0F, 1.0F, 1.0F, 1.0F);
        for (GeoBone child : bone.getChildBones()) walk(child, pose, out, light, overlay, shown, seen);
        pose.popPose();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar data) {
        data.add(new AnimationController<>(this, "main", 3, event -> {
            event.getController().setAnimation(RawAnimation.begin().then(this.animation,
                    this.loop ? Animation.LoopType.LOOP : Animation.LoopType.HOLD_ON_LAST_FRAME));
            return PlayState.CONTINUE;
        }));
    }

    /** 시간은 자세를 잡을 때마다 직접 넣습니다. */
    @Override public double getTick(Object piece) { return 0.0D; }

    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return this.factory; }

    private static final class Model extends PoseModel<Piece> {

        private final String name;

        Model(String name) { this.name = name; }

        @Override public ResourceLocation getModelResource(Piece piece) { return file("geo/", this.name, ".geo.json"); }
        @Override public ResourceLocation getAnimationResource(Piece piece) { return file("animations/", this.name, ".animation.json"); }
        @Override public ResourceLocation getTextureResource(Piece piece) { return piece.texture; }
    }
}
