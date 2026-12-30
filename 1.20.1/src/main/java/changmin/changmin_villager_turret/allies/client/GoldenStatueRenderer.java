package changmin.changmin_villager_turret.allies.client;

import changmin.changmin_villager_turret.util.WalkPose;
import com.mojang.math.Axis;
import changmin.changmin_villager_turret.allies.gold.GoldenStatueEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** 황금으로 굳은 몹을 그립니다. 굳는 순간의 자세를 본떠 두고, 단계마다 그림만 바꿔 끼웁니다. */
public class GoldenStatueRenderer extends EntityRenderer<GoldenStatueEntity> {

    /** 도안: 0.11초마다 한 단계씩 굳습니다. */
    private static final float GILD_STEP_TICKS = 2.2F;
    /** 도안의 발밑 금은 폭 0.6인 좀비에 맞춰져 있습니다. */
    private static final float DESIGN_WIDTH = 0.6F;
    private static final int MAX_LOOKS = 64;

    private static final class Look {
        @Nullable StatueMesh mesh;
        GoldSkin[] skins;
        final GoldProp crust = new GoldProp("gold_crust", "grow", false);
        @Nullable StatueShards shards;

        ResourceLocation goldFor(ResourceLocation texture) {
            for (int i = 0; i < this.skins.length; i++) {
                if (this.skins[i] != null && this.mesh.parts.get(i).texture().equals(texture)) return this.skins[i].frames[GoldPaint.GILD_STEPS - 1];
            }
            return texture;
        }
    }

    private static final Map<UUID, Look> LOOKS = new LinkedHashMap<>(16, 0.75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<UUID, Look> eldest) { return this.size() > MAX_LOOKS; }
    };

    public GoldenStatueRenderer(EntityRendererProvider.Context context) {
        super(context);
        // 그림이나 모델이 새로 불러와지면 본뜬 것도 새로 만듭니다.
        LOOKS.clear();
        GoldSkin.clear();
    }

    /** 조각상이 나타난 순간. 원래 몹이 아직 화면에 있으면 그 자세를 그대로 본뜹니다. */
    public static void onSpawned(GoldenStatueEntity statue) {
        if (LOOKS.containsKey(statue.getUUID())) return;
        Entity source = statue.level().getEntity(statue.sourceId());
        if (source != null && EntityType.getKey(source.getType()).toString().equals(statue.form().getString("Id"))) {
            LOOKS.put(statue.getUUID(), look(statue, source));
        }
    }

    private static Look look(GoldenStatueEntity statue, @Nullable Entity source) {
        Look look = new Look();
        try {
            if (source != null) look.mesh = StatueMesh.capture(source);
        } catch (RuntimeException broken) {
            LogUtils.getLogger().warn("황금 조각상을 본뜨지 못했습니다: {}", statue.form().getString("Id"), broken);
        }
        if (look.mesh != null) {
            look.skins = look.mesh.parts.stream().map(part -> part.isAtlas() ? null
                    : GoldSkin.of(statue.form().getString("Id"), part, statue.getBbHeight(), statue.form().getFloat("BodyYaw"))).toArray(GoldSkin[]::new);
        }
        return look;
    }

    /** 다시 접속했거나 멀리 갔다 온 경우: 저장해 둔 내용으로 몹을 잠깐 만들어 본뜹니다. */
    @Nullable
    private static Entity rebuild(GoldenStatueEntity statue) {
        CompoundTag form = statue.form();
        Entity entity = EntityType.byString(form.getString("Id")).map(type -> type.create(statue.level())).orElse(null);
        if (entity == null) return null;
        try {
            entity.load(form.getCompound("Mob"));
        } catch (RuntimeException unreadable) {
            LogUtils.getLogger().warn("굳기 전의 몹을 읽지 못했습니다: {}", form.getString("Id"), unreadable);
        }
        if (entity instanceof LivingEntity living) {
            living.yBodyRot = living.yBodyRotO = form.getFloat("BodyYaw");
            living.yHeadRot = living.yHeadRotO = form.getFloat("HeadYaw");
            living.xRotO = living.getXRot();
            WalkPose.set(living.walkAnimation, form.getFloat("WalkSpeed"), form.getFloat("WalkSpeed"), form.getFloat("WalkPosition"));
            living.hurtTime = living.deathTime = 0;
        }
        return entity;
    }

    @Override
    public void render(GoldenStatueEntity statue, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int light) {
        Look look = LOOKS.get(statue.getUUID());
        if (look == null) LOOKS.put(statue.getUUID(), look = look(statue, rebuild(statue)));
        float age = statue.goldAge(partialTick);
        float broken = statue.isBroken() ? statue.brokenTicks() + partialTick : -1.0F;
        float wide = statue.getBbWidth() / DESIGN_WIDTH;
        // 그림자는 이 함수가 끝난 뒤에 그려집니다. 깨지면 바로 없앱니다.
        this.shadowRadius = broken >= 0.0F ? 0.0F : statue.getBbWidth() * 0.8F;

        // 발밑에 고여 굳은 금. 깨진 뒤에는 줄어듭니다.
        float crust = broken < 0.0F ? 1.0F : 1.0F - smooth(26.0F, 44.0F, broken);
        if (crust > 0.01F && statue.onGround()) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(-statue.form().getFloat("BodyYaw") + 180.0F));
            poseStack.scale(wide * crust, crust, wide * crust);
            look.crust.draw(age, poseStack, buffer, light);
            poseStack.popPose();
        }
        if (look.mesh == null) return;
        if (broken >= 0.0F) {
            if (look.shards == null) look.shards = new StatueShards(look.mesh, statue.getBbHeight());
            look.shards.draw(broken, poseStack, buffer, light, look::goldFor);
            return;
        }

        poseStack.pushPose();
        float shake = statue.hitShake() > 0 ? 0.03F : statue.crack() >= 3 ? 0.018F : 0.0F;
        if (shake > 0.0F) poseStack.translate(Mth.sin(age * 5.1F) * shake, 0.0D, Mth.cos(age * 6.7F) * shake);
        int frame = statue.crack() > 0 ? GoldPaint.GILD_STEPS + Math.min(2, statue.crack()) - 1
                : Math.min(GoldPaint.GILD_STEPS - 1, (int) (age / GILD_STEP_TICKS));
        for (int i = 0; i < look.skins.length; i++) {
            StatueMesh.Part part = look.mesh.parts.get(i);
            GoldSkin skin = look.skins[i];
            VertexConsumer base = buffer.getBuffer(RenderType.entityCutoutNoCull(skin == null ? part.texture() : skin.frames[frame]));
            if (skin == null) {
                StatueMesh.draw(part.vertices(), poseStack.last(), base, light, 1.0F, 0.78F, 0.25F);
                continue;
            }
            StatueMesh.draw(part.vertices(), poseStack.last(), base, light, 1.0F, 1.0F, 1.0F);
            if (frame >= GoldPaint.GILD_STEPS - 1) {
                StatueMesh.draw(part.vertices(), poseStack.last(), buffer.getBuffer(GoldRenderTypes.shine(skin.shine)), light, 1.0F, 1.0F, 1.0F);
            }
        }
        poseStack.popPose();
        super.render(statue, yaw, partialTick, poseStack, buffer, light);
    }

    private static float smooth(float from, float to, float at) {
        float t = Mth.clamp((at - from) / (to - from), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    @Override
    public ResourceLocation getTextureLocation(GoldenStatueEntity statue) {
        return new ResourceLocation("textures/block/gold_block.png");
    }
}
