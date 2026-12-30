package changmin.changmin_villager_turret.mounts.client;

import changmin.changmin_villager_turret.client.geo.UnitGeoRenderer;
import changmin.changmin_villager_turret.mounts.HeroMount;
import changmin.changmin_villager_turret.mounts.MountKind;
import changmin.changmin_villager_turret.mounts.MountedHero;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;

import java.nio.FloatBuffer;
import java.util.Map;
import java.util.WeakHashMap;

/** 영웅을 그리는 렌더러. 탈것을 타고 있으면 탈것을 먼저 그리고, 안장의 자리에 영웅을 앉힙니다. */
public abstract class MountedHeroRenderer<T extends LivingEntity & MountedHero> extends UnitGeoRenderer<T> {

    /** 도안은 32칸 = 1블록 */
    private static final float MODEL_SCALE = 0.5F;
    private static final float MOUNT_SHADOW = 0.9F;

    private final Map<T, MountBody> bodies = new WeakHashMap<>();
    private final float shadowOnFoot;
    private boolean seated;

    protected MountedHeroRenderer(EntityRendererProvider.Context context, String name, float shadowRadius) {
        super(context, name, shadowRadius);
        this.shadowOnFoot = shadowRadius;
    }

    @Override
    public void render(T hero, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        HeroMount mount = hero.getMount();
        boolean riding = mount.isMounted() && !hero.isDeadOrDying();
        this.shadowRadius = riding ? MOUNT_SHADOW : this.shadowOnFoot;
        if (!riding) {
            this.bodies.remove(hero);
            super.render(hero, yaw, partialTick, pose, buffer, light);
            return;
        }
        float turn = 180.0F - Mth.rotLerp(partialTick, hero.yBodyRotO, hero.yBodyRot);
        MountBody.Saddle saddle = null;
        if (!hero.isInvisible()) {
            MountBody body = this.bodies.computeIfAbsent(hero, key -> new MountBody(mount));
            pose.pushPose();
            pose.mulPose(Vector3f.YP.rotationDegrees(turn));
            pose.scale(MODEL_SCALE, MODEL_SCALE, MODEL_SCALE);
            saddle = body.draw(hero.tickCount + partialTick, pose, buffer, light, this.getOverlay(hero, 0.0F));
            pose.popPose();
        }
        PoseStack seat = saddle == null ? pose : seat(saddle, pose, mount.kind, turn);
        this.seated = true;
        try {
            super.render(hero, yaw, partialTick, seat, buffer, light);
        } finally {
            this.seated = false;
        }
        // 이름표는 흔들리는 안장이 아니라 영웅의 머리 위에 반듯하게 답니다.
        if (this.shouldShowName(hero)) this.renderNameTag(hero, hero.getDisplayName(), pose, buffer, light);
    }

    /** 안장의 자리와 방향만 가져옵니다. 탈것이 작아진 채 나타날 때도 영웅은 제 크기입니다. */
    private static PoseStack seat(MountBody.Saddle saddle, PoseStack pose, MountKind kind, float turn) {
        PoseStack seat = new PoseStack();
        seat.last().pose().load(resized(saddle.pose(), length(pose.last().pose())));
        seat.last().normal().load(saddle.normal());
        seat.translate(0.0D, kind.offsetY / 16.0D, kind.offsetZ / 16.0D);
        seat.mulPose(Vector3f.YP.rotationDegrees(-turn));
        return seat;
    }

    private static float length(Matrix4f matrix) {
        FloatBuffer cells = FloatBuffer.allocate(16);
        matrix.store(cells);
        return Mth.sqrt(cells.get(0) * cells.get(0) + cells.get(1) * cells.get(1) + cells.get(2) * cells.get(2));
    }

    /** 세 축의 길이를 모두 size로 맞춥니다. (열 순서로 담깁니다) */
    private static Matrix4f resized(Matrix4f matrix, float size) {
        FloatBuffer cells = FloatBuffer.allocate(16);
        matrix.store(cells);
        for (int axis = 0; axis < 3; axis++) {
            int at = axis * 4;
            float length = Mth.sqrt(cells.get(at) * cells.get(at) + cells.get(at + 1) * cells.get(at + 1) + cells.get(at + 2) * cells.get(at + 2));
            float grow = length < 1.0E-6F ? 1.0F : size / length;
            for (int row = 0; row < 3; row++) cells.put(at + row, cells.get(at + row) * grow);
        }
        Matrix4f out = new Matrix4f();
        out.load(cells);
        return out;
    }

    @Override
    public final boolean shouldShowName(T hero) {
        return !this.seated && hero.isAlive();
    }

    @Override
    protected abstract void renderNameTag(T hero, Component name, PoseStack pose, MultiBufferSource buffer, int light);
}
