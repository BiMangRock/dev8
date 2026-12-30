package changmin.changmin_villager_turret.potions.client;

import net.minecraft.util.Mth;

/** 방어: 땅에서 솟아 둘레를 도는 방패 셋. 맞으면 가장 가까운 것이 달려가 막고 밀쳐 냅니다. */
final class DefenseFx extends PotionFx {

    private static final int COUNT = 3;
    private static final float OUT = 41.0F;
    /** 탱커는 도발할 때 자기 방패가 둘레에 서므로 그 바깥을 돕니다. */
    private static final float TANKER_OUT = 66.0F;
    private static final float BLOCK_SECONDS = 0.85F;

    private final Part[] shields = new Part[COUNT];
    /** 막는 동작이 남은 정도 (1에서 0) */
    private final float[] blocks = new float[COUNT];
    private final float[] aims = new float[COUNT];
    private final float out;
    private float turn;

    DefenseFx(boolean tanker) {
        this.out = tanker ? TANKER_OUT : OUT;
        for (int i = 0; i < COUNT; i++) this.shields[i] = this.still.add(Part.of("shield"));
    }

    private float home(int i) {
        return this.turn + i * TURN / COUNT;
    }

    @Override
    void step(float e, float q, float dt) {
        this.turn += dt * 0.62F * (1.0F + 4.0F * (1.0F - ease(0.5F, 1.5F, e)));
        for (int i = 0; i < COUNT; i++) {
            float hit = this.blocks[i] = Math.max(0.0F, this.blocks[i] - dt / BLOCK_SECONDS);
            float up = pop(i * 0.13F, 0.6F + i * 0.13F, e) * (1.0F - leaving(i * 0.12F, 0.65F + i * 0.12F, q));
            float away = ease(0.0F, 0.8F, hit), push = bump(0.72F, 1.0F, hit);
            float angle = this.home(i) + wrap(this.aims[i] - this.home(i)) * Math.min(1.0F, away * 1.6F);
            Part shield = this.shields[i];
            float r = this.out - push * 11.0F;
            shield.move(Mth.sin(angle) * r, Mth.lerp(up, -26.0F, 32.0F + Mth.sin(this.turn * 2.2F + i * 2.0F) * 1.6F), -Mth.cos(angle) * r);
            shield.turnY = -angle;
            shield.tilt = -0.05F - push * 0.3F;
            shield.size = 1.0F + 0.18F * Math.min(1.0F, away * 2.0F);
            shield.visible = up > 0.01F;
            if (up > 0.02F && up < 0.95F && often(40.0F, dt)) {
                this.sparks.add(shield.x + wide(18.0F), 2.0F, shield.z + wide(8.0F), any(0x7A5637, 0x6A4A2F, 0x7DA65A), between(2.0F, 4.6F), between(0.6F, 0.9F))
                        .speed(wide(24.0F), between(24.0F, 58.0F), wide(24.0F)).fall(170.0F);
            }
        }
    }

    @Override
    void block(float angle) {
        int near = 0;
        for (int i = 1; i < COUNT; i++) {
            if (Math.abs(wrap(angle - this.home(i))) < Math.abs(wrap(angle - this.home(near)))) near = i;
        }
        this.blocks[near] = 1.0F;
        this.aims[near] = angle;
        float x = Mth.sin(angle), z = -Mth.cos(angle);
        for (int i = 0; i < 18; i++) {
            this.sparks.add(x * (this.out + 4.0F), 36.0F + wide(12.0F), z * (this.out + 4.0F), any(0xFFF3C4, 0xFFD35A, 0xF2F6F8), between(1.8F, 4.0F), between(0.3F, 0.6F))
                    .speed(x * 40.0F + wide(60.0F), between(10.0F, 60.0F), z * 40.0F + wide(60.0F)).fall(150.0F);
        }
    }
}
