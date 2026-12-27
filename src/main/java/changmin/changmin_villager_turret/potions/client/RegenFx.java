package changmin.changmin_villager_turret.potions.client;

import net.minecraft.util.Mth;

/** 회복: 깨진 조각이 모여 차오르며 뛰는 심장. 뛸 때마다 작은 하트가 내려오고, 맞으면 금이 가고 색이 빠집니다. */
final class RegenFx extends PotionFx {

    /** 심장이 뛰는 간격(초). 서버가 체력을 채우는 간격과 같습니다. */
    private static final float BEAT = 1.15F;
    private static final float ROWS = 19.5F;
    private static final float FALL_SECONDS = 1.7F;
    /** 조각 넷이 흩어지는 쪽 */
    private static final float[][] AWAY = {{1.0F, 0.8F}, {-1.0F, 0.9F}, {0.9F, -0.8F}, {-0.8F, -1.0F}};
    private static final float[][] FLOWERS = {{-26, -13}, {22, -20}, {30, 8}, {-19, 21}, {9, 28}, {-32, 7}, {-7, -29}, {17, 20}};

    private final Part heart = this.still.add(Part.group());
    private final Part[] pieces = new Part[4];
    private final Part[] drops = new Part[7];
    private final float[] dropTime = new float[7];
    private final float[] dropAngle = new float[7];
    private final Part[] flowers = new Part[FLOWERS.length];
    private float time;
    private float fill;
    private float crack;
    private float jolt;
    private int beats;

    RegenFx() {
        for (int i = 0; i < 4; i++) {
            this.pieces[i] = this.heart.add(Part.of("heart" + i));
            this.pieces[i].heat = row -> row < this.fill * ROWS ? 0.0F : 1.0F;
        }
        for (int i = 0; i < this.drops.length; i++) {
            this.drops[i] = this.still.add(Part.of("small_heart"));
            this.dropTime[i] = FALL_SECONDS;
        }
        for (int i = 0; i < FLOWERS.length; i++) {
            this.flowers[i] = this.still.add(Part.of("flower" + i));
            this.flowers[i].move(FLOWERS[i][0], 0.7F, FLOWERS[i][1]);
            this.flowers[i].turnY = i * 1.3F;
        }
    }

    @Override
    void step(float e, float q, float dt) {
        float before = this.time;
        this.time += dt;
        this.jolt = Math.max(0.0F, this.jolt - dt * 2.0F);
        this.crack = Math.max(0.0F, this.crack - dt * 0.45F);
        if (e < 0.75F) this.fill = 0.0F;
        else if (q < 0.0F) this.fill = Math.min(1.0F, this.fill + dt * (e < 2.0F ? 1.0F : 0.22F));
        else this.fill = Math.max(0.0F, this.fill - dt * 2.0F);

        boolean beating = q < 0.0F && e > 0.9F;
        float beat = this.time % BEAT;
        float throb = beating ? 0.13F * bump(0.0F, 0.2F, beat) + 0.075F * bump(0.24F, 0.42F, beat) : 0.0F;
        float join = ease(0.1F, 0.62F, e);
        float split = Math.max(Math.max(1.0F - join, this.crack * 0.16F), leaving(0.25F, 0.8F, q));
        this.heart.grow(pop(0.0F, 0.3F, e) * (1.0F - leaving(0.45F, 0.95F, q)) * (1.0F + throb));
        this.heart.move(wide(3.0F) * this.jolt, 92.0F + ABOVE_NAME + this.lift + Mth.sin(this.time * 1.3F) * 1.4F - (q >= 0.0F ? q * q * 24.0F : 0.0F), 0.0F);
        this.heart.turnY = Mth.sin(this.time * 0.7F) * 0.42F + (1.0F - join) * 5.0F;
        for (int i = 0; i < 4; i++) {
            this.pieces[i].move(AWAY[i][0] * split * 15.0F, AWAY[i][1] * split * 12.0F, 0.0F);
            this.pieces[i].turnZ = AWAY[i][0] * split * -0.7F;
        }

        if (beating && beat < before % BEAT) {
            for (int i = 0; i < 2; i++) {
                int next = this.beats++ % this.drops.length;
                this.dropTime[next] = 0.0F;
                this.dropAngle[next] = this.beats * 2.4F;
            }
        }
        for (int i = 0; i < this.drops.length; i++) {
            this.dropTime[i] += dt;
            float k = this.dropTime[i] / FALL_SECONDS;
            if (k >= 1.0F) {
                this.drops[i].visible = false;
                continue;
            }
            float r = 24.0F * Mth.sin(Mth.PI * Math.min(1.0F, k * 1.08F)) + 3.0F, a = this.dropAngle[i] + k * 3.4F;
            this.drops[i].move(Mth.cos(a) * r, Mth.lerp(k * k * 0.5F + k * 0.5F, 84.0F + ABOVE_NAME + this.lift, 32.0F), Mth.sin(a) * r);
            this.drops[i].turnY = a * 1.4F;
            this.drops[i].grow(1.05F * Math.min(1.0F, Math.min(k * 7.0F, (1.0F - k) * 5.0F)));
        }
        for (int i = 0; i < this.flowers.length; i++) {
            this.flowers[i].grow(1.2F * pop(0.8F + i * 0.09F, 1.3F + i * 0.09F, e) * (1.0F - leaving(0.2F + i * 0.06F, 0.7F + i * 0.06F, q)));
            this.flowers[i].turnZ = Mth.sin(this.time * 1.4F + i) * 0.06F;
        }
    }

    @Override
    void hurt() {
        this.fill = Math.min(this.fill, 0.3F);
        this.crack = this.jolt = 1.0F;
        for (int i = 0; i < 12; i++) {
            this.sparks.add(wide(18.0F), 90.0F + ABOVE_NAME + this.lift + wide(12.0F), wide(10.0F), any(0xE8628A, 0xC8466F, 0xF58FAE), between(2.0F, 4.4F), between(0.5F, 0.8F))
                    .speed(wide(60.0F), between(10.0F, 50.0F), wide(60.0F)).fall(150.0F);
        }
    }
}
