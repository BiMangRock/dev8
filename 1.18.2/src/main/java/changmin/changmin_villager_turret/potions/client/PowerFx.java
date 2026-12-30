package changmin.changmin_villager_turret.potions.client;

import com.mojang.math.Vector3f;
import net.minecraft.util.Mth;

/** 공격력: 등 뒤에 꽂힌 대검이 끝부터 달아오르고, 쏘는 것에 불이 붙습니다. */
final class PowerFx extends PotionFx {

    private static final float LAND = 0.42F;
    private static final float BEHIND = 30.0F;
    /** 칼날의 줄 수. 그 위는 손잡이라 달아오르지 않습니다. */
    private static final int BLADE = 36;
    private static final int[] DIRT = {0x7A5637, 0x6A4A2F, 0x8B6542, 0x7DA65A};
    /** 흙덩이: x, z, 기울기(도) */
    private static final float[][] CLODS = {{-11, 3, 20}, {9, 2, -24}, {-3, -9, 40}, {6, 10, 12}, {-8, 11, -30}, {13, -7, 50}};

    private final Part sword = this.back.add(Part.of("sword"));
    private final Part[] clods = new Part[CLODS.length];
    private float kick;
    private float puff;

    PowerFx() {
        this.sword.glows = true;
        for (int i = 0; i < CLODS.length; i++) {
            float[] c = CLODS[i];
            this.clods[i] = this.back.add(Part.of("clod" + i));
            this.clods[i].move(c[0], 0.0F, BEHIND + c[1]);
            this.clods[i].turn(c[2] * 0.012F, c[2], c[2] * 0.014F);
        }
    }

    @Override
    void step(float e, float q, float dt) {
        this.kick = Math.max(0.0F, this.kick - dt * 1.6F);
        float fall = Mth.clamp(e / LAND, 0.0F, 1.0F), out = leaving(0.5F, 1.25F, q);
        this.sword.move(0.0F, Mth.lerp(fall * fall, 150.0F, -9.0F) - out * 116.0F + this.kick * 3.0F, BEHIND);
        this.sword.turn(0.1F, 0.0F, 0.16F + 0.05F * bump(LAND, LAND + 0.3F, e) * Mth.sin(e * 60.0F));
        this.sword.visible = out < 1.0F;

        float heat = q >= 0.0F ? 1.0F - ease(0.0F, 0.5F, q) : ease(LAND + 0.1F, LAND + 1.0F, e);
        float strength = this.kick > 0.0F ? 1.0F : 0.94F;
        this.sword.heat = row -> row >= BLADE ? 0.0F : Mth.clamp((heat * 44.0F - row) / 9.0F, 0.0F, 1.0F)
                * (0.82F + 0.18F * Mth.sin(e * 2.4F - row * 0.16F)) * strength;

        for (int i = 0; i < this.clods.length; i++) {
            float size = pop(LAND, LAND + 0.22F + i * 0.02F, e) * (1.0F - leaving(0.9F + i * 0.05F, 1.4F, q));
            this.clods[i].grow(e > LAND ? size : 0.0F);
        }
        if (passed(LAND, e, dt)) {
            Vector3f foot = this.back.spot(0.0F, 2.0F, BEHIND);
            for (int i = 0; i < 26; i++) {
                float a = between(0.0F, TURN), v = between(20.0F, 66.0F);
                this.sparks.add(foot.x(), 3.0F, foot.z(), any(DIRT), between(2.0F, 5.4F), between(0.8F, 1.2F))
                        .speed(Mth.cos(a) * v, between(40.0F, 110.0F), Mth.sin(a) * v).fall(190.0F);
            }
        }
        // 칼날에서 떠오르는 불티
        if (heat > 0.5F && (this.puff += dt * 15.0F) > 1.0F) {
            this.puff = 0.0F;
            Vector3f p = this.sword.spot(wide(15.0F), between(16.0F, 46.0F), wide(6.0F));
            this.sparks.add(p.x(), p.y(), p.z(), 0xFFC45A, between(3.4F, 6.0F), between(0.7F, 1.2F))
                    .speed(wide(5.0F), between(13.0F, 25.0F), wide(5.0F)).fall(-12.0F).hot(0xC03A16);
        }
    }

    @Override
    void shot() {
        this.kick = 1.0F;
    }

    @Override
    void flight(float x0, float y0, float z0, float x, float y, float z, float gone, float dt) {
        float length = Mth.sqrt((x - x0) * (x - x0) + (y - y0) * (y - y0) + (z - z0) * (z - z0));
        int count = Mth.clamp(Math.round(length / 4.5F), 1, 14);
        for (int i = 0; i < count; i++) {
            float k = this.random.nextFloat();
            this.sparks.add(Mth.lerp(k, x0, x) + wide(4.5F), Mth.lerp(k, y0, y) + wide(4.5F), Mth.lerp(k, z0, z) + wide(4.5F),
                    any(0xFFD76A, 0xFFB648, 0xFF9A34), between(2.6F, 5.2F), between(0.3F, 0.6F))
                    .speed(wide(12.0F), between(5.0F, 15.0F), wide(12.0F)).fall(-10.0F).hot(0xB8361A);
        }
    }

    @Override
    void hit(float x, float y, float z) {
        for (int i = 0; i < 26; i++) {
            float a = between(0.0F, TURN), v = between(20.0F, 70.0F);
            this.sparks.add(x, y, z, any(0xFFD76A, 0xFF9A34, 0xF06A24), between(3.0F, 6.6F), between(0.45F, 0.8F))
                    .speed(Mth.cos(a) * v, between(10.0F, 70.0F), Mth.sin(a) * v).fall(90.0F).hot(0x8A2A18);
        }
    }
}
