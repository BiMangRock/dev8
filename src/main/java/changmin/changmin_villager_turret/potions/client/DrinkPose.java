package changmin.changmin_villager_turret.potions.client;

import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaWizardEntity;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretEntity;
import changmin.changmin_villager_turret.potions.TurretPotions;
import com.mojang.math.Quaternion;
import com.mojang.math.Vector3f;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib3.core.processor.AnimationProcessor;
import software.bernie.geckolib3.core.processor.IBone;
import software.bernie.geckolib3.geo.render.built.GeoBone;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

import static changmin.changmin_villager_turret.potions.client.PotionFx.ease;

/**
 * 물약을 마시는 자세. 터렛 11종의 동작 파일에 넣지 않고, 하던 동작 위에 빈손과 고개만 덮어씁니다.
 * 손이 닿을 자리를 먼저 정하고 팔꿈치를 맞추므로 팔 길이와 몸집이 달라도 병이 입에 닿습니다.
 * 자리는 모델의 칸(1/32블록)이고 앞은 -Z, 오른쪽은 +X입니다.
 */
public final class DrinkPose {

    /** 마시기 시작해서 하던 동작으로 돌아올 때까지(초) */
    private static final float LENGTH = 3.8F;
    static final float CORK = 0.95F;
    static final float GONE = 2.5F;
    /** 병을 쥔 자리에서 주둥이까지 */
    private static final float SIP = 6.4F;
    /** 도안을 그린 주민 터렛의 머리가 돌아가는 높이 */
    private static final float DRAWN_HEAD = 42.0F;
    /** 팔꿈치를 바깥으로 벌리는 각도(라디안) */
    private static final float ELBOW = 0.45F;

    /** 터렛마다 다른 몸. 머리가 돌아가는 높이와 레벨에 따른 배율 */
    record Body(float headY, float scale) {
        float lift() {
            return this.headY - DRAWN_HEAD;
        }
    }

    private static final Map<LivingEntity, Body> BODIES = new WeakHashMap<>();
    private static final Body DRAWN = new Body(DRAWN_HEAD, 1.0F);

    private DrinkPose() {}

    static Body body(LivingEntity turret) {
        return BODIES.getOrDefault(turret, DRAWN);
    }

    /** 병을 드는 손. 무기를 들지 않은 쪽이고, 양손에 다 들었으면 방패가 아닌 쪽입니다. 오른손이 1 */
    static int side(LivingEntity turret) {
        return turret instanceof VillagerTurretEntity || turret instanceof PlasmaWizardEntity || turret instanceof TankerTurretEntity ? 1 : -1;
    }

    /** 마시기 시작한 뒤의 시간(초). 마시는 중이 아니면 -1 */
    static float time(LivingEntity turret, float partialTick) {
        TurretPotions.Dose dose = TurretPotions.dose(turret);
        if (dose == null) return -1.0F;
        float t = (turret.level.getGameTime() - dose.from() + TurretPotions.DRINK_TICKS + partialTick) / 20.0F;
        return t < 0.0F || t > LENGTH ? -1.0F : t;
    }

    // ───────────────────── 병 ─────────────────────

    /** @param pitch 병이 입 쪽으로 기운 각도(도), roll 옆으로 기운 각도(도) */
    record Grip(Vec3 at, float pitch, float roll, float size) {}

    /** 병이 있을 자리. 몸통 뼈의 자리에서 봅니다. */
    static Grip grip(float t, int side, float headY, float shoulder) {
        float tip = tip(t), pitch = Mth.lerp(ease(0.35F, 0.72F, t), 0.0F, -8.0F);
        pitch = Mth.lerp(ease(0.95F, 1.22F, t), pitch, 112.0F + 26.0F * tip);
        float roll = -6.0F * ease(0.35F, 0.72F, t) * (1.0F - ease(0.95F, 1.22F, t));
        Vec3 at = new Vec3((shoulder + 4.0F) * side, headY - 17.0F, -6.0F)
                .lerp(new Vec3(Math.min(shoulder, 10.0F) * side, headY - 5.0F, -17.0F), ease(0.35F, 0.72F, t))
                .lerp(sip(tip, headY), ease(0.95F, 1.22F, t))
                .lerp(new Vec3((shoulder + 9.0F) * side, headY - 12.0F, -9.0F), ease(2.1F, 2.4F, t))
                .lerp(new Vec3((shoulder + 14.0F) * side, headY - 8.0F, -11.0F), ease(2.5F, 2.74F, t));
        float down = ease(2.1F, 2.4F, t);
        return new Grip(at, Mth.lerp(down, pitch, 0.0F), Mth.lerp(down, roll, -20.0F) * side, ease(0.2F, 0.34F, t) * (1.0F - ease(GONE - 0.06F, GONE + 0.04F, t)));
    }

    private static float tip(float t) {
        return ease(1.25F, 1.95F, t);
    }

    /** 병 주둥이가 입에 닿는 자리 */
    private static Vec3 sip(float tip, float headY) {
        Vector3f mouth = new Vector3f(0.0F, 3.6F, -9.4F);
        mouth.transform(Vector3f.XP.rotationDegrees(8.0F + 18.0F * tip));
        Vector3f bottle = new Vector3f(0.0F, SIP, 0.0F);
        bottle.transform(Vector3f.XP.rotationDegrees(112.0F + 26.0F * tip));
        return new Vec3(mouth.x() - bottle.x(), headY + mouth.y() - bottle.y(), mouth.z() - bottle.z());
    }

    // ───────────────────── 몸 ─────────────────────

    /** 하던 동작의 자세를 다 잡은 뒤에 부릅니다. */
    public static void apply(LivingEntity turret, AnimationProcessor<?> bones, float partialTick) {
        TurretPotions.Dose dose = TurretPotions.dose(turret);
        if (dose == null) return;
        IBone head = bones.getBone("head"), root = bones.getBone("root");
        if (head == null) return;
        BODIES.put(turret, new Body(head.getPivotY(), root == null ? 1.0F : root.getScaleX()));

        float t = time(turret, partialTick);
        if (t < 0.0F) return;
        int side = side(turret);
        String hand = side > 0 ? "right" : "left";
        float back = 1.0F - ease(3.3F, LENGTH, t);
        lean(head, bones.getBone("body"), t, side, back);
        IBone arm = bones.getBone(hand + "_arm"), fore = bones.getBone(hand + "_fore"), palm = bones.getBone(hand + "_hand");
        if (arm == null || fore == null || palm == null) return;
        Grip grip = grip(t, side, head.getPivotY(), Math.abs(arm.getPivotX()));
        reach(arm, fore, palm, grip.at, side, ease(0.0F, 0.3F, t) * back);
        // 손에 든 것은 마시는 동안 치워 둡니다
        if (palm instanceof GeoBone geo) {
            float kept = Math.max(0.001F, 1.0F - ease(0.05F, 0.25F, t) * (1.0F - ease(2.9F, 3.3F, t)));
            for (GeoBone held : geo.childBones) {
                held.setScaleX(held.getScaleX() * kept);
                held.setScaleY(held.getScaleY() * kept);
                held.setScaleZ(held.getScaleZ() * kept);
            }
        }
    }

    /** 병을 내려다보고, 고개를 젖혀 마시고, 으쌰 하며 가슴을 폅니다. */
    private static void lean(IBone head, @Nullable IBone body, float t, int side, float back) {
        float look = ease(0.35F, 0.72F, t), sip = ease(0.95F, 1.22F, t), low = ease(2.1F, 2.4F, t), roar = ease(2.5F, 2.74F, t);
        float nod = Mth.lerp(sip, -12.0F, 8.0F + 18.0F * tip(t));
        if (t > 1.25F && t < 2.1F) nod += 1.6F * Mth.sin((t - 1.25F) * Mth.TWO_PI / 0.28F);
        nod = Mth.lerp(roar, Mth.lerp(low, nod, -8.0F), 13.0F);
        float w = look * back;
        head.setRotationX(blend(head.getRotationX(), nod * Mth.DEG_TO_RAD, w));
        head.setRotationY(blend(head.getRotationY(), -12.0F * side * (1.0F - sip) * Mth.DEG_TO_RAD, w));
        head.setRotationZ(blend(head.getRotationZ(), 0.0F, w));
        if (body == null) return;
        float bend = Mth.lerp(roar, Mth.lerp(low, Mth.lerp(sip, 2.0F, 3.0F + 4.0F * tip(t)), -10.0F), 11.0F);
        body.setRotationX(body.getRotationX() + bend * w * Mth.DEG_TO_RAD);
    }

    /** 손이 at에 닿도록 어깨와 팔꿈치를 굽힙니다. */
    private static void reach(IBone arm, IBone fore, IBone palm, Vec3 at, int side, float w) {
        double upper = arm.getPivotY() - fore.getPivotY(), lower = fore.getPivotY() - palm.getPivotY() + 2.5F;
        Vec3 way = at.subtract(arm.getPivotX(), arm.getPivotY(), arm.getPivotZ());
        double length = Mth.clamp(way.length(), Math.abs(upper - lower) + 0.5D, upper + lower - 0.05D);
        double bend = Math.acos(Mth.clamp((length * length - upper * upper - lower * lower) / (2.0D * upper * lower), -1.0D, 1.0D));
        // 팔꿈치만 굽혔을 때 손이 있는 쪽
        Vec3 folded = new Vec3(0.0D, -upper - lower * Math.cos(bend), -lower * Math.sin(bend)).normalize();
        Vec3 wanted = way.normalize();
        Vec3[] turn = basis(folded, wanted, ELBOW), other = basis(folded, wanted, -ELBOW);
        if (elbowOut(other) * side > elbowOut(turn) * side) turn = other;
        set(arm, angles(turn), w);
        set(fore, new Vec3(bend, 0.0D, 0.0D), w);
        set(palm, Vec3.ZERO, w);
    }

    /** folded를 wanted로 보내는 회전. 팔꿈치는 어깨와 손을 잇는 줄 둘레로 swing만큼 돕니다. 열 셋을 돌려줍니다. */
    private static Vec3[] basis(Vec3 folded, Vec3 wanted, float swing) {
        Vec3 hinge = new Vec3(1.0D, 0.0D, 0.0D);
        hinge = hinge.subtract(wanted.scale(hinge.dot(wanted))).normalize();
        Vector3f axis = new Vector3f(hinge);
        axis.transform(new Quaternion(new Vector3f(wanted), swing, false));
        hinge = new Vec3(axis);
        Vec3 x = new Vec3(1.0D, 0.0D, 0.0D), side = x.cross(folded), turnedSide = hinge.cross(wanted);
        // 회전 = hinge xT + wanted foldedT + turnedSide sideT
        Vec3 colX = hinge.scale(x.x).add(wanted.scale(folded.x)).add(turnedSide.scale(side.x));
        Vec3 colY = hinge.scale(x.y).add(wanted.scale(folded.y)).add(turnedSide.scale(side.y));
        Vec3 colZ = hinge.scale(x.z).add(wanted.scale(folded.z)).add(turnedSide.scale(side.z));
        return new Vec3[]{colX, colY, colZ};
    }

    private static double elbowOut(Vec3[] turn) {
        return -turn[1].x;
    }

    /** 뼈가 도는 차례(X, Y, Z)에 맞춘 각도 */
    private static Vec3 angles(Vec3[] turn) {
        return new Vec3(Math.atan2(turn[1].z, turn[2].z), -Math.asin(Mth.clamp(turn[0].z, -1.0D, 1.0D)), Math.atan2(turn[0].y, turn[0].x));
    }

    private static void set(IBone bone, Vec3 angles, float w) {
        bone.setRotationX(blend(bone.getRotationX(), (float) angles.x, w));
        bone.setRotationY(blend(bone.getRotationY(), (float) angles.y, w));
        bone.setRotationZ(blend(bone.getRotationZ(), (float) angles.z, w));
    }

    private static float blend(float from, float to, float w) {
        return from + PotionFx.wrap(to - from) * w;
    }
}
