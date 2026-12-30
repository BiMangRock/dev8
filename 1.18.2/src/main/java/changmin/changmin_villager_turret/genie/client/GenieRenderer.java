package changmin.changmin_villager_turret.genie.client;

import changmin.changmin_villager_turret.client.geo.FlyingGeoRenderer;
import changmin.changmin_villager_turret.genie.GenieEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.util.Mth;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;

/** 지니. 모델 안에 들어 있는 소원 구슬 가운데 지금 나온 것만 보이게 합니다. */
class GenieRenderer extends FlyingGeoRenderer<GenieEntity> {

    private static final String[] LOOKS = {"good", "big", "prank"};
    private static final float ORB_TURN_SECONDS = 3.0F;
    /** 고른 구슬이 손에 쥐이는 때와, 손가락을 튕겨 터지는 때(초) */
    private static final float GRAB = 0.35F;
    private static final float GRANT_SNAP = 0.95F;
    private static final float PRANK_SNAP = 1.35F;
    private static final float HELD_SIZE = 0.85F;

    GenieRenderer(EntityRendererProvider.Context context) {
        super(context, "genie", 1.0F);
    }

    @Override
    public void render(GeoModel model, GenieEntity genie, float partialTick, RenderType type, PoseStack pose, MultiBufferSource buffer,
                       VertexConsumer consumer, int light, int overlay, float red, float green, float blue, float alpha) {
        String[] orbs = genie.orbs();
        String clip = genie.clip();
        boolean floating = clip.equals("offer") || clip.equals("present");
        float turn = (genie.tickCount + partialTick) / 20.0F / ORB_TURN_SECONDS * Mth.TWO_PI;
        for (int i = 0; i < 3; i++) {
            for (String look : LOOKS) {
                show(model, "orb" + i + "_" + look + "_", floating && i < orbs.length && orbs[i].equals(look), 1.0F, turn);
            }
        }
        int chosen = genie.chosenOrb();
        float held = chosen >= 0 && chosen < orbs.length ? held(clip, genie.clipSeconds(partialTick)) : 0.0F;
        for (String look : LOOKS) show(model, "right_hand_" + look + "_", held > 0.0F && orbs[chosen].equals(look), held, turn);
        super.render(model, genie, partialTick, type, pose, buffer, consumer, light, overlay, red, green, blue, alpha);
    }

    private static float held(String clip, float seconds) {
        float snap = clip.equals("grant") ? GRANT_SNAP : clip.equals("prank") ? PRANK_SNAP : 0.0F;
        return seconds < snap ? HELD_SIZE * Mth.clamp(seconds / GRAB, 0.05F, 1.0F) : 0.0F;
    }

    private static void show(GeoModel model, String prefix, boolean visible, float size, float turn) {
        GeoBone root = model.getBone(prefix + "fig").orElseThrow();
        root.setHidden(!visible, !visible);
        GeoBone orb = model.getBone(prefix + "orb").orElseThrow();
        orb.setScaleX(size);
        orb.setScaleY(size);
        orb.setScaleZ(size);
        orb.setRotationY(turn);
    }
}
