package changmin.changmin_villager_turret.potions.client;

import com.mojang.math.Vector3f;
import net.minecraft.util.Mth;

/** 재장전: 등 뒤에서 맞물려 도는 태엽 시계. 쏠 때마다 한 칸씩 감깁니다. */
final class ReloadFx extends PotionFx {

    private static final float BEHIND = 25.0F;
    private static final float MESH = 0.62F;

    private final Part gear = Part.of("gear_big");
    private final Part hourHand = hand("hand_short", 3.0F);
    private final Part minuteHand = hand("hand_long", 4.4F);
    private final Part clock = this.back.add(Part.group(this.gear, Part.of("dial"), this.hourHand, this.minuteHand, Part.of("pin")));
    private final Part steel = this.back.add(Part.of("gear_steel"));
    private final Part copper = this.back.add(Part.of("gear_copper"));
    private final Part[] spares = new Part[3];
    private float angle;
    private float tick;
    private float time;
    /** 방금 쏜 자리의 화살. 다시 자라날 때까지 1에서 0으로 */
    private int used = -1;
    private float missing;

    ReloadFx() {
        for (int i = 0; i < this.spares.length; i++) this.spares[i] = this.back.add(Part.of("spare_arrow"));
    }

    /** 시계 앞뒤 어느 쪽에서 봐도 바늘이 보입니다. */
    private static Part hand(String shape, float out) {
        Part front = Part.of(shape), rear = Part.of(shape);
        front.z = -out;
        rear.z = out;
        return Part.group(front, rear);
    }

    @Override
    void step(float e, float q, float dt) {
        float out = leaving(0.35F, 0.95F, q), rush = 1.0F + 5.0F * (1.0F - ease(0.5F, 1.3F, e));
        this.tick = Math.max(0.0F, this.tick - dt * 2.4F);
        this.angle += dt * (0.55F * rush + this.tick * 3.4F) * (q >= 0.0F ? Math.max(0.0F, 1.0F - q * 2.5F) : 1.0F);
        this.time += dt;
        this.clock.grow(pop(0.0F, 0.5F, e) * (1.0F - out));
        this.clock.move(0.0F, 47.0F + Mth.sin(this.time * 1.7F) * 0.8F - out * 10.0F, 24.0F);
        this.gear.turnZ = this.angle;
        this.minuteHand.turnZ = -this.angle * 5.0F;
        this.hourHand.turnZ = -this.angle * 5.0F / 12.0F - 0.9F;

        this.join(this.steel, 0, 33.0F, 24.0F, 1.0F, 14.0F / 8.0F, e, q);
        this.join(this.copper, 1, -31.0F, 26.0F, -1.0F, 14.0F / 6.0F, e, q);
        if (passed(MESH, e, dt)) {
            for (int i = 0; i < 14; i++) {
                Vector3f p = this.back.spot(i % 2 == 0 ? -25.0F : 25.0F, 32.0F, BEHIND);
                this.sparks.add(p.x(), p.y(), p.z(), any(0xFFE9A8, 0xFFFFFF, 0xF0C04A), between(1.6F, 3.0F), between(0.35F, 0.55F))
                        .speed(wide(50.0F), between(10.0F, 50.0F), wide(50.0F)).fall(130.0F);
            }
        }

        this.missing = Math.max(0.0F, this.missing - dt * 1.7F);
        for (int i = 0; i < this.spares.length; i++) {
            float sway = this.time * 1.1F + i * 2.1F;
            this.spares[i].grow(pop(0.7F + i * 0.13F, 1.1F + i * 0.13F, e) * (1.0F - leaving(i * 0.08F, 0.4F + i * 0.08F, q))
                    * (i == this.used ? 1.0F - this.missing : 1.0F));
            this.spares[i].move(25.0F + i * 5.5F, 64.0F - i * 7.0F + Mth.sin(sway) * 1.2F, 4.0F + i * 5.0F);
            this.spares[i].turn(-0.12F, 0.0F, -0.34F - i * 0.2F + Mth.sin(sway) * 0.05F);
        }
    }

    /** 작은 톱니는 옆에서 날아와 맞물리고, 끝나면 빠져 떨어집니다. */
    private void join(Part small, int i, float x, float y, float side, float ratio, float e, float q) {
        float in = ease(0.28F + i * 0.12F, 0.62F + i * 0.12F, e), drop = q >= 0.0F ? q * q * 90.0F : 0.0F;
        small.move(x + side * (1.0F - in) * 46.0F + side * drop * 0.3F, y + (1.0F - in) * 22.0F - drop, BEHIND);
        small.turnZ = -this.angle * ratio + i * 0.3F;
        small.grow(in * (1.0F - leaving(0.2F, 0.8F, q)));
    }

    @Override
    void shot() {
        this.tick = 1.0F;
        this.used = (this.used + 1) % this.spares.length;
        this.missing = 1.0F;
    }
}
