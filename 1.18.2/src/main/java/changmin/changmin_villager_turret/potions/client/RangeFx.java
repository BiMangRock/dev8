package changmin.changmin_villager_turret.potions.client;

import net.minecraft.util.Mth;

/** 사거리: 어깨 위 망원경과 앞에 펼쳐진 조준 고리 셋. 쏜 것이 지날 때마다 고리가 돕니다. */
final class RangeFx extends PotionFx {

    private static final float NEAR = 24.0F;
    private static final float[] FAR = {44.0F, 66.0F, 88.0F};
    /** 쏜 것이 고리에 닿을 때까지 날아간 거리 */
    private static final float[] REACH = {18.0F, 40.0F, 62.0F};

    private final Part[] rings = new Part[3];
    private final float[] kicks = new float[3];
    private final float[] spins = new float[3];
    private final Part eyepiece = Part.of("scope0");
    private final Part middle = Part.of("scope1");
    private final Part lens = Part.of("scope2");
    private final Part scope = this.back.add(Part.group(this.eyepiece, this.middle, this.lens));
    private float time;
    private float last;

    RangeFx() {
        for (int i = 0; i < 3; i++) this.rings[i] = this.back.add(Part.of("ring" + i));
    }

    @Override
    void step(float e, float q, float dt) {
        this.time += dt;
        float stay = 1.0F - leaving(0.05F, 0.7F, q);
        for (int i = 0; i < 3; i++) {
            this.kicks[i] = Math.max(0.0F, this.kicks[i] - dt * 2.6F);
            float open = ease(0.45F + i * 0.16F, 0.95F + i * 0.16F, e) * stay;
            this.spins[i] += dt * (i % 2 == 0 ? 1.0F : -1.0F) * (0.32F + this.kicks[i] * 5.0F + (1.0F - ease(0.6F, 1.6F, e)) * 4.0F);
            this.rings[i].grow(open <= 0.01F ? 0.0F : (0.4F + 0.6F * open) * Math.min(1.0F, open / 0.08F) * (1.0F + this.kicks[i] * 0.22F));
            this.rings[i].move(0.0F, 42.0F + this.lift, -Mth.lerp(open, NEAR, FAR[i]));
            this.rings[i].turnZ = this.spins[i];
        }
        // 망원경은 접힌 채 나타나 한 칸씩 길어집니다
        float first = ease(0.3F, 0.5F, e) * (1.0F - leaving(0.2F, 0.45F, q));
        float second = ease(0.45F, 0.65F, e) * (1.0F - leaving(0.0F, 0.25F, q));
        this.middle.z = (1.0F - first) * 7.0F;
        this.lens.z = (1.0F - first) * 7.0F + (1.0F - second) * 8.0F;
        float look = this.fighting ? 0.0F : ease(1.6F, 2.2F, e) * Mth.sin((e - 1.6F) * 0.9F) * 0.5F;
        this.scope.grow(pop(0.0F, 0.32F, e) * (1.0F - leaving(0.6F, 1.0F, q)));
        this.scope.move(27.0F, 66.0F + this.lift + Mth.sin(this.time * 1.6F) * 1.2F, -2.0F);
        this.scope.turn(0.04F + Mth.sin(this.time * 0.8F) * 0.05F, look, 0.0F);
    }

    @Override
    void shot() {
        this.last = 0.0F;
    }

    @Override
    void flight(float x0, float y0, float z0, float x, float y, float z, float gone, float dt) {
        for (int i = 0; i < 3; i++) if (this.last < REACH[i] && gone >= REACH[i]) this.kicks[i] = 1.0F;
        this.last = gone;
        if (gone < 40.0F) return;
        for (int i = 0; i < 2; i++) {
            float k = this.random.nextFloat();
            this.sparks.add(Mth.lerp(k, x0, x) + wide(3.0F), Mth.lerp(k, y0, y) + wide(3.0F), Mth.lerp(k, z0, z) + wide(3.0F),
                    any(0x8C57CF, 0xB48AE6, 0xFFE08A), between(2.2F, 4.2F), between(0.4F, 0.65F)).speed(wide(4.0F), wide(4.0F), wide(4.0F));
        }
    }
}
