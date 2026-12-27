package changmin.changmin_villager_turret.prism.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.client.geo.GlowRenderType;
import changmin.changmin_villager_turret.prism.PrismFrame;
import changmin.changmin_villager_turret.prism.PrismMageEntity;
import changmin.changmin_villager_turret.prism.PrismSpell;
import changmin.changmin_villager_turret.queen.client.BoneMesh;
import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.swallow.client.SwallowInk;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Matrix4f;
import com.mojang.math.Vector3f;
import com.mojang.math.Vector4f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import software.bernie.geckolib3.geo.render.built.GeoBone;
import software.bernie.geckolib3.geo.render.built.GeoModel;
import software.bernie.geckolib3.resource.GeckoLibCache;
import software.bernie.geckolib3.util.RenderUtils;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static changmin.changmin_villager_turret.prism.client.PrismInk.clamp;
import static changmin.changmin_villager_turret.prism.client.PrismInk.ease;
import static changmin.changmin_villager_turret.prism.client.PrismInk.out;

/**
 * 마법사 하나의 무대. 몸을 그리는 동안 눈과 손의 자리를 적어 두고, 프리즘과 분신, 하늘의 눈을 세웁니다.
 * 빛은 몹과 물이 모두 그려진 뒤에 {@link PrismScenes}가 그립니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, value = Dist.CLIENT)
final class PrismStage {

    private static final Set<PrismStage> WAITING = new LinkedHashSet<>();
    private static final ResourceLocation BODY = file("geo/prism_mage.geo.json");
    private static final ResourceLocation BODY_SKIN = file("textures/entity/prism_mage.png");
    private static final ResourceLocation PRISM = file("geo/prism.geo.json");
    private static final ResourceLocation PRISM_SKIN = file("textures/entity/prism.png");
    private static final RenderType CLONE = SwallowInk.ghost("prism/clone");
    private static final double TAU = Math.PI * 2.0D;
    /** 공중에 뜬 프리즘의 크기와 하늘의 눈의 크기 */
    private static final double PRISM_SIZE = 1.75D;
    private static final double EYE_SIZE = 5.6D;

    final PrismMageEntity hero;
    final PrismBits bits = new PrismBits();
    private final PrismScenes scenes;

    // 이번 화면에서 적은 것. 자리는 모두 월드
    float partialTick;
    /** 화면의 시각(초) */
    double now;
    private double before = -1.0D;
    private Vec3 at = Vec3.ZERO;
    private Matrix4f away = new Matrix4f();
    Vec3 eye = Vec3.ZERO;
    Vec3 rightHand = Vec3.ZERO;
    Vec3 leftHand = Vec3.ZERO;
    private Vec3 body = Vec3.ZERO;
    final Vec3[] orbs = new Vec3[6];
    final Vec3[] cloneEyes = new Vec3[6];
    Vec3 skyEye = Vec3.ZERO;
    /** 빛 나누기의 프리즘이 떠난 자리 */
    private Vec3 thrownFrom = Vec3.ZERO;
    private final Vec3[] launched = {Vec3.ZERO, Vec3.ZERO, Vec3.ZERO};
    /** 떠 있는 프리즘. 사라지기 시작한 때(초)는 gone */
    List<Vec3> floating = List.of();
    private double gone = -1.0D;

    private final Piece[] clones = new Piece[6];
    private Piece giant;

    PrismStage(PrismMageEntity hero) {
        this.hero = hero;
        this.scenes = new PrismScenes(this);
        Arrays.fill(this.orbs, Vec3.ZERO);
        Arrays.fill(this.cloneEyes, Vec3.ZERO);
    }

    private static ResourceLocation file(String path) {
        return new ResourceLocation(changmin_villager_turret.MODID, path);
    }

    // ── 몸을 그리는 동안 ──

    void begin(PoseStack pose, float partialTick) {
        this.partialTick = partialTick;
        this.now = (this.hero.tickCount + partialTick) / 20.0D;
        this.at = this.hero.getPosition(partialTick);
        this.away = pose.last().pose().copy();
        this.away.invert();
        this.scenes.open();
        if (this.eye == Vec3.ZERO) this.eye = this.at.add(0.0D, 1.8D, 0.0D);
    }

    /** 색 조각 하나의 밝기. 1보다 크면 막 켜져 번쩍이는 중입니다. */
    double light(int i) {
        PrismSpell spell = this.hero.spell();
        double t = this.hero.spellTime(this.partialTick);
        if (spell != null && spell.kind() == PrismSpell.Kind.RAYS && t < PrismSpell.RAYS_FIRE + 0.7D) {
            return t < PrismSpell.RAYS_FIRE ? 1.0D + 0.35D * ease(t / 0.3D) * Math.abs(Math.sin(t * 14.0D)) : 1.0D - ease((t - PrismSpell.RAYS_FIRE - 0.3D) / 0.4D);
        }
        int lights = this.hero.lights();
        if (i >= lights) return 0.0D;
        boolean fresh = i == lights - 1 && spell != null && spell.kind() == PrismSpell.Kind.BEAM && spell.fired();
        return 1.0D + (fresh ? 0.9D * clamp(1.0D - (t - PrismSpell.BEAM_FIRE) / 0.3D) : 0.0D);
    }

    void seen(GeoBone bone, PoseStack pose) {
        switch (bone.name) {
            case "pupil" -> this.eye = spot(bone, pose, -2.8F);
            case "right_hand" -> this.rightHand = spot(bone, pose, 0.0F);
            case "left_hand" -> this.leftHand = spot(bone, pose, 0.0F);
            case "body" -> this.body = spot(bone, pose, 0.0F);
            case "orb0", "orb1", "orb2", "orb3", "orb4", "orb5" -> this.orbs[bone.name.charAt(3) - '0'] = spot(bone, pose, 0.0F);
            default -> {}
        }
    }

    /** 뼈의 회전축에서 앞뒤로 z(1/32블록)만큼 옮긴 월드의 자리 */
    private Vec3 spot(GeoBone bone, PoseStack pose, float z) {
        Matrix4f place = this.away.copy();
        place.multiply(pose.last().pose());
        Vector4f spot = new Vector4f(bone.rotationPointX / 16.0F, bone.rotationPointY / 16.0F, (bone.rotationPointZ + z) / 16.0F, 1.0F);
        spot.transform(place);
        return this.at.add(spot.x(), spot.y(), spot.z());
    }

    // ── 프리즘과 분신, 하늘의 눈 ──

    void figures(PoseStack pose, MultiBufferSource buffer, int light) {
        WAITING.add(this);
        PrismSpell spell = this.hero.spell();
        double t = this.hero.spellTime(this.partialTick);
        List<Vec3> set = this.hero.prisms();
        if (!set.isEmpty()) {
            this.floating = set;
            this.gone = -1.0D;
        } else if (!this.floating.isEmpty()) {
            if (this.gone < 0.0D) this.gone = this.now;
            if (this.now - this.gone > 0.25D) this.floating = List.of();
        }
        if (!this.hero.isAlive()) spell = null;
        boolean setting = spell != null && spell.kind() == PrismSpell.Kind.PRISMS && t < PrismSpell.PRISMS_SET + 0.4D;
        if (setting) launch(pose, buffer, spell, t);
        else for (int i = 0; i < this.floating.size(); i++) prism(pose, buffer, hover(i), PRISM_SIZE * (this.gone < 0.0D ? 1.0D : 1.0D - ease((this.now - this.gone) / 0.25D)), REST[i] + 0.12D * Math.sin(this.now * 1.7D + i * 2));
        if (spell == null) return;
        switch (spell.kind()) {
            case SPLIT -> hold(pose, buffer, spell, t);
            case CLONE -> clones(pose, buffer, spell, t);
            case GAZE -> giant(pose, buffer, spell, t);
            default -> {}
        }
    }

    private static final double[] REST = {-0.7D, -1.2D, -0.9D};

    /** 떠 있는 프리즘의 지금 자리. 천천히 오르내립니다. */
    Vec3 hover(int i) {
        return this.floating.get(i).add(0.0D, 0.05D * Math.sin(this.now * 2.4D + i * 2), 0.0D);
    }

    /** 두 손과 가슴에서 떠올라 포물선으로 날아갑니다. */
    private void launch(PoseStack pose, MultiBufferSource buffer, PrismSpell spell, double t) {
        for (int i = 0; i < Math.min(3, spell.points().size()); i++) {
            if (t < 0.5D) this.launched[i] = i == 0 ? this.rightHand : i == 1 ? this.leftHand : this.body;
            double k = (t - 0.5D - i * 0.06D) / 0.5D;
            Vec3 spot = this.launched[i].lerp(spell.points().get(i), out(k)).add(0.0D, Math.sin(Math.PI * clamp(k)) + 0.05D * Math.sin(this.now * 2.4D + i * 2) * clamp(k), 0.0D);
            this.scenes.flying[i] = spot;
            prism(pose, buffer, spot, PRISM_SIZE * ease((t - 0.42D - i * 0.05D) / 0.25D), (1.0D - out(k)) * 12.57D + REST[i] + 0.12D * Math.sin(this.now * 1.7D + i * 2));
        }
    }

    /** 두 손 사이에서 빚은 프리즘을 앞으로 띄워 보냅니다. */
    private void hold(PoseStack pose, MultiBufferSource buffer, PrismSpell spell, double t) {
        PrismFrame frame = spell.frame();
        Vec3 between = this.rightHand.lerp(this.leftHand, 0.5D).add(frame.way(new Vec3(0.0D, -1.0D, -6.0D)));
        if (t < 0.58D) this.thrownFrom = between;
        Vec3 spot = t < 0.58D ? between : this.thrownFrom.lerp(spell.to(), out((t - 0.58D) / 0.32D));
        this.scenes.flying[0] = spot;
        prism(pose, buffer, spot, PRISM_SIZE * ease((t - 0.16D) / 0.36D) * (1.0D - ease((t - 2.2D) / 0.2D)), frame.turn() - 0.75D + TAU * (1.0D - out(t)));
    }

    private void prism(PoseStack pose, MultiBufferSource buffer, Vec3 spot, double size, double turn) {
        GeoModel model = GeckoLibCache.getInstance().getGeoModels().get(PRISM);
        if (size < 0.02D || model == null) return;
        pose.pushPose();
        stand(pose, spot, turn, size);
        for (GeoBone bone : model.topLevelBones) walk(bone, pose, buffer.getBuffer(RenderType.entityCutoutNoCull(PRISM_SKIN)), LightTexture.FULL_BRIGHT, null, 1.0F, false);
        for (GeoBone bone : model.topLevelBones) walk(bone, pose, buffer.getBuffer(GlowRenderType.glow(GlowRenderType.maskOf(PRISM_SKIN))), LightTexture.FULL_BRIGHT, null, 1.0F, false);
        pose.popPose();
    }

    /** 월드의 자리에 도안 모델을 세웁니다. 도안은 32칸 = 1블록입니다. */
    private void stand(PoseStack pose, Vec3 spot, double turn, double size) {
        pose.translate(spot.x - this.at.x, spot.y - this.at.y, spot.z - this.at.z);
        pose.mulPose(Vector3f.YP.rotation((float) turn));
        float scale = (float) (size * Piece.MODEL_SCALE);
        pose.scale(scale, scale, scale);
    }

    /** @param clone 분신이면 색 조각은 빼고, 눈의 자리를 cloneEyes[eyeOf]에 적습니다 */
    private void walk(GeoBone bone, PoseStack pose, VertexConsumer out, int light, float[] tint, float alpha, boolean clone, int... eyeOf) {
        if (Math.abs(bone.getScaleX()) < 0.02F && Math.abs(bone.getScaleY()) < 0.02F || clone && bone.name.equals("orbs")) return;
        pose.pushPose();
        RenderUtils.prepMatrixForBone(pose, bone);
        if (eyeOf.length > 0 && bone.name.equals("pupil")) {
            Vec3 spot = spot(bone, pose, -2.8F);
            if (clone) this.cloneEyes[eyeOf[0]] = spot;
            else this.skyEye = spot;
        }
        float r = tint == null ? 1.0F : tint[0], g = tint == null ? 1.0F : tint[1], b = tint == null ? 1.0F : tint[2];
        BoneMesh.draw(bone, pose, out, light, OverlayTexture.NO_OVERLAY, r, g, b, alpha);
        for (GeoBone child : bone.childBones) walk(child, pose, out, light, tint, alpha, clone, eyeOf);
        pose.popPose();
    }

    /** 여섯 색 분신이 곡선을 그리며 날아가 둘러싸고, 차례로 쏜 뒤 돌면서 가운데로 모입니다. */
    private void clones(PoseStack pose, MultiBufferSource buffer, PrismSpell spell, double t) {
        GeoModel model = GeckoLibCache.getInstance().getGeoModels().get(BODY);
        if (t < 0.58D || t > PrismSpell.CLONE_JOIN || model == null) return;
        PrismFrame frame = spell.frame();
        Vec3 from = frame.local(spell.from());
        double spin = PrismScenes.cloneSpin(t), gather = PrismScenes.cloneGather(t);
        for (int i = 0; i < 6; i++) {
            if (this.clones[i] == null) this.clones[i] = new Piece("prism_mage", "walk", true);
            double start = i * TAU / 6.0D + Math.PI / 6.0D, a = start + spin, k = clamp((t - 0.58D - i * 0.035D) / 0.72D), far = PrismSpell.CLONE_RADIUS * (1.0D - gather);
            Vec3 to = new Vec3(Math.cos(a) * far, 0.0D, Math.sin(a) * far);
            Vec3 spot = from.lerp(to, ease(k)).add(Math.cos(start) * 26.0D * Math.sin(Math.PI * k), 9.0D * Math.sin(Math.PI * k) + 1.4D * Math.sin(t * 3.0D + i) + 8.0D * gather, 0.0D);
            // 날아가는 동안은 가는 쪽을, 다 오면 가운데를 봅니다
            double inward = Math.atan2(spot.x, spot.z), along = Math.atan2(from.x - to.x, from.z - to.z);
            double turn = k < 1.0D ? along + wrap(inward - along) * ease((k - 0.55D) / 0.45D) : inward;
            double shot = PrismSpell.CLONE_SHOT + i * PrismSpell.CLONE_SHOT_GAP;
            boolean attacking = k >= 1.0D && t < PrismSpell.CLONE_END && (t > shot - 0.46D && t < shot + 0.6D || t > PrismSpell.CLONE_GATHER - 0.46D);
            Piece piece = this.clones[i];
            piece.play(attacking ? "attack" : k < 1.0D || t > PrismSpell.CLONE_END ? "walk" : "idle", !attacking);
            piece.pose(this.now * 20.0D);
            int colour = PrismInk.RAINBOW[i];
            float[] tint = {tint(colour >> 16), tint(colour >> 8), tint(colour)};
            pose.pushPose();
            stand(pose, frame.world(spot), frame.turn() + turn, (0.4D + 0.6D * clamp(k * 3.0D)) * (1.0D - 0.35D * gather));
            for (GeoBone bone : model.topLevelBones) walk(bone, pose, buffer.getBuffer(CLONE), LightTexture.FULL_BRIGHT, tint, 0.86F, true, i);
            pose.popPose();
        }
    }

    private static float tint(int channel) { return 0.12F + 0.88F * (channel & 255) / 255.0F; }

    private static double wrap(double angle) { return angle - TAU * Math.floor((angle + Math.PI) / TAU); }

    /** 마법사의 뒤쪽 하늘에 떠오르는 거대한 외눈 프리즘. 몸 모델의 머리만 크게 그립니다. */
    private void giant(PoseStack pose, MultiBufferSource buffer, PrismSpell spell, double t) {
        double up = PrismScenes.gazeUp(t);
        GeoModel model = GeckoLibCache.getInstance().getGeoModels().get(BODY);
        if (up < 0.02D || model == null) return;
        if (this.giant == null) this.giant = new Piece("prism_mage", "idle", true);
        this.giant.pose(this.now * 20.0D);
        GeoBone head = this.giant.bone("head"), lid = this.giant.bone("lid"), pupil = this.giant.bone("pupil");
        if (head == null || lid == null || pupil == null) return;
        PrismFrame frame = spell.frame();
        Vec3 spot = this.scenes.giantAt(frame, spell, t), look = this.scenes.gazeLook(t).subtract(frame.local(spot));
        double shut = 1.0D - PrismScenes.gazeOpen(t), tip = Math.min(0.42D, Math.atan2(-look.y, look.horizontalDistance()) * 0.55D);
        head.setPositionX(0.0F);
        head.setPositionY(0.0F);
        head.setPositionZ(0.0F);
        head.setRotationX((float) (-tip * ease((t - 1.3D) / 0.4D)));
        head.setRotationY((float) (Math.atan2(-look.x, -look.z) * 0.6D + (1.0D - up) * 3.0D));
        head.setRotationZ(0.0F);
        lid.setPositionX(0.0F);
        lid.setPositionY(0.0F);
        lid.setPositionZ(shut > 0.03D ? -3.2F : 0.0F);
        lid.setScaleX(1.0F);
        lid.setScaleY((float) Math.max(0.05D, shut));
        lid.setScaleZ(1.0F);
        pupil.setPositionX((float) (-1.1D * Math.max(-1.0D, Math.min(1.0D, look.x / 50.0D))));
        pupil.setPositionY(t > 1.6D ? -0.6F : 0.0F);
        pose.pushPose();
        stand(pose, spot, frame.turn(), EYE_SIZE * (0.3D + 0.7D * up));
        // 머리의 회전축이 spot에 오게 합니다
        pose.translate(-head.rotationPointX / 16.0F, -head.rotationPointY / 16.0F, -head.rotationPointZ / 16.0F);
        walk(head, pose, buffer.getBuffer(RenderType.entityCutoutNoCull(BODY_SKIN)), LightTexture.FULL_BRIGHT, null, 1.0F, false, 0);
        walk(head, pose, buffer.getBuffer(GlowRenderType.glow(GlowRenderType.maskOf(BODY_SKIN))), LightTexture.FULL_BRIGHT, null, 1.0F, false);
        pose.popPose();
    }

    // ── 빛 ──

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || WAITING.isEmpty()) return;
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        Vec3 camera = event.getCamera().getPosition();
        for (PrismStage stage : WAITING) {
            PrismInk ink = new PrismInk(camera, stage.now);
            stage.light(ink);
            ink.flush(event.getPoseStack(), buffers);
        }
        WAITING.clear();
    }

    private void light(PrismInk ink) {
        // 한동안 화면 밖에 있었으면 그사이의 알갱이는 만들지 않습니다
        double dt = this.before < 0.0D || this.now - this.before > 0.25D ? 0.0D : Math.max(0.0D, this.now - this.before);
        this.before = this.now;
        this.scenes.draw(ink, dt);
        this.bits.draw(ink, dt);
    }
}
