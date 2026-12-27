package changmin.changmin_villager_turret.queen.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.queen.BribedEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Vector3f;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Husk;
import software.bernie.geckolib3.core.processor.IBone;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.model.AnimatedGeoModel;
import software.bernie.geckolib3.renderers.geo.GeoEntityRenderer;

import javax.annotation.Nullable;

/** 매수된 적: 원래 몹을 그대로 그리고, 그 위에 여왕의 근위대 옷을 관절마다 얹습니다. */
class BribedRenderer extends EntityRenderer<BribedEntity> {

    /** 옷 도안의 관절 자리(32칸 = 1블록). 바닐라 좀비의 관절과 같습니다. 그릴 때는 오른팔이 +x쪽입니다. */
    private static final float HEAD_Y = 48.0F;
    private static final float ARM_X = 10.0F;
    private static final float ARM_Y = 44.0F;
    /** 바닐라는 주민과 약탈자를 이만큼 줄여 그리고, 허스크는 이만큼 키워 그립니다. */
    private static final float VILLAGER_SCALE = 0.9375F;
    private static final float HUSK_SCALE = 1.0625F;
    /** 옷이 몸에 파묻히지 않게 살짝 키웁니다. */
    private static final float LOOSE = 1.06F;
    /** 아기 몹은 몸은 절반이지만 머리는 덜 작습니다. */
    private static final float BABY_HEAD = 1.5F;

    private final Piece outfit = new Piece("royal_guard", "idle", true);

    BribedRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(BribedEntity ally) {
        return new ResourceLocation(changmin_villager_turret.MODID, "textures/entity/royal_guard.png");
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public void render(BribedEntity ally, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        if (ally.puppet == null) ally.puppet = build(ally);
        if (!(ally.puppet instanceof LivingEntity puppet)) return;
        mimic(ally, puppet);
        this.shadowRadius = ally.getBbWidth() * 0.8F;
        EntityRenderer renderer = this.entityRenderDispatcher.getRenderer(puppet);
        pose.pushPose();
        float fall = ally.deathTime > 0 ? Math.min(1.0F, Mth.sqrt((ally.deathTime + partialTick - 1.0F) / 20.0F * 1.6F)) : 0.0F;
        renderer.render(puppet, yaw, partialTick, pose, buffer, light);
        float bodyYaw = Mth.rotLerp(partialTick, ally.yBodyRotO, ally.yBodyRot);
        pose.mulPose(Vector3f.YP.rotationDegrees(180.0F - bodyYaw));
        if (fall > 0.0F) pose.mulPose(Vector3f.ZP.rotationDegrees(fall * 90.0F));
        dress(ally, puppet, renderer, partialTick, pose, buffer, light);
        pose.popPose();
        super.render(ally, yaw, partialTick, pose, buffer, light);
    }

    private void dress(BribedEntity ally, LivingEntity puppet, EntityRenderer<?> renderer, float partialTick, PoseStack pose, MultiBufferSource buffer, int light) {
        float worn = ally.outfit(partialTick);
        if (worn < 0.02F) return;
        this.outfit.pose(ally.level.getGameTime() % 24000L + partialTick);
        VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(ally)));
        EntityModel<?> model = renderer instanceof LivingEntityRenderer<?, ?> living ? living.getModel() : null;
        HumanoidModel<?> human = model instanceof HumanoidModel<?> h ? h : null;
        float body = human == null && model != null ? VILLAGER_SCALE : puppet instanceof Husk ? HUSK_SCALE : 1.0F;
        float scale = Piece.MODEL_SCALE * body * ally.getBbHeight() / 1.95F;
        pose.scale(scale, scale, scale);
        AnimatedGeoModel<?> geo = renderer instanceof GeoEntityRenderer<?> g && g.getGeoModelProvider() instanceof AnimatedGeoModel<?> a ? a : null;
        part("body", 0.0F, HEAD_Y, human == null ? null : human.body, geo, worn, pose, out, light);
        part("head", 0.0F, HEAD_Y, human == null ? null : human.head, geo, human != null && puppet.isBaby() ? worn * BABY_HEAD : worn, pose, out, light);
        part("right_arm", ARM_X, ARM_Y, human == null ? null : human.rightArm, geo, worn, pose, out, light);
        part("left_arm", -ARM_X, ARM_Y, human == null ? null : human.leftArm, geo, worn, pose, out, light);
    }

    private void part(String name, float x, float y, @Nullable ModelPart joint, @Nullable AnimatedGeoModel<?> geo, float worn, PoseStack pose, VertexConsumer out, int light) {
        GeoBone bone = this.outfit.bone(name);
        if (bone == null) return;
        float rx = 0.0F, ry = 0.0F, rz = 0.0F;
        if (joint != null) {
            rx = -joint.xRot;
            ry = -joint.yRot;
            rz = joint.zRot;
        } else if (geo != null) {
            IBone same = geo.getAnimationProcessor().getBone(name);
            if (same != null) {
                rx = same.getRotationX();
                ry = same.getRotationY();
                rz = same.getRotationZ();
            }
        }
        pose.pushPose();
        pose.translate(x / 16.0D, y / 16.0D, 0.0D);
        if (rz != 0.0F) pose.mulPose(Vector3f.ZP.rotation(rz));
        if (ry != 0.0F) pose.mulPose(Vector3f.YP.rotation(ry));
        if (rx != 0.0F) pose.mulPose(Vector3f.XP.rotation(rx));
        pose.scale(worn * LOOSE, worn * LOOSE, worn * LOOSE);
        pose.translate(-x / 16.0D, -y / 16.0D, 0.0D);
        Piece.walk(bone, pose, out, light, OverlayTexture.NO_OVERLAY, each -> true, null);
        pose.popPose();
    }

    /** 저장된 내용으로 원래 몹의 모습을 만듭니다. 세계에는 넣지 않습니다. */
    @Nullable
    private static Entity build(BribedEntity ally) {
        String id = ally.form().getString("Id");
        Entity entity = EntityType.byString(id).map(type -> type.create(ally.level)).orElse(null);
        if (entity == null) return null;
        try {
            entity.load(ally.form().getCompound("Mob"));
        } catch (RuntimeException unreadable) {
            LogUtils.getLogger().warn("매수한 몹의 모습을 읽지 못했습니다: {}", id, unreadable);
        }
        return entity;
    }

    /** 지금 자세를 꼭두각시에게 옮깁니다. */
    private static void mimic(BribedEntity ally, LivingEntity puppet) {
        puppet.tickCount = ally.tickCount;
        puppet.setPosRaw(ally.getX(), ally.getY(), ally.getZ());
        puppet.xo = puppet.xOld = ally.xo;
        puppet.yo = puppet.yOld = ally.yo;
        puppet.zo = puppet.zOld = ally.zo;
        puppet.setDeltaMovement(ally.getDeltaMovement());
        puppet.setOnGround(ally.isOnGround());
        puppet.setYRot(ally.getYRot());
        puppet.yRotO = ally.yRotO;
        puppet.setXRot(ally.getXRot());
        puppet.xRotO = ally.xRotO;
        puppet.yBodyRot = ally.yBodyRot;
        puppet.yBodyRotO = ally.yBodyRotO;
        puppet.yHeadRot = ally.yHeadRot;
        puppet.yHeadRotO = ally.yHeadRotO;
        puppet.animationPosition = ally.animationPosition;
        puppet.animationSpeed = ally.animationSpeed;
        puppet.animationSpeedOld = ally.animationSpeedOld;
        puppet.attackAnim = ally.attackAnim;
        puppet.oAttackAnim = ally.oAttackAnim;
        puppet.hurtTime = ally.hurtTime;
        puppet.deathTime = ally.deathTime;
        if (puppet instanceof Mob mob) mob.setAggressive(ally.isAggressive());
    }
}
