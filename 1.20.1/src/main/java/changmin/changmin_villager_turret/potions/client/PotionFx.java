package changmin.changmin_villager_turret.potions.client;

import net.minecraft.util.RandomSource;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.potions.PotionKind;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;


/**
 * 물약 하나의 효과. 길이는 1/32블록이고 터렛의 발밑이 원점, 앞은 -Z입니다.
 * 시간(초) e는 효과가 생긴 뒤, q는 사라지기 시작한 뒤(아직이면 -1)입니다.
 */
abstract class PotionFx {

    static final float TURN = Mth.TWO_PI;

    /** 터렛이 도는 대로 같이 도는 것 */
    final Part back = Part.group();
    /** 돌지 않는 것 */
    final Part still = Part.group();
    final Sparks sparks = new Sparks();
    final RandomSource random = RandomSource.create();

    /** 도안을 그린 주민 터렛보다 머리가 얼마나 높은지 */
    float lift;
    /** 머리 위에 띄우는 것이 모자와 이름표를 가리지 않도록 도안보다 더 올리는 높이 */
    float rise;
    /** 싸우는 중인지 */
    boolean fighting;
    /** 다음 레벨까지 찬 정도 (0~1) */
    float growth;

    static PotionFx of(PotionKind kind, LivingEntity turret) {
        return switch (kind) {
            case POWER -> new PowerFx();
            case RELOAD -> new ReloadFx();
            case RANGE -> new RangeFx();
            case DEFENSE -> new DefenseFx(turret instanceof TankerTurretEntity);
            case REGEN -> new RegenFx();
            case WISDOM -> new WisdomFx();
        };
    }

    abstract void step(float e, float q, float dt);

    /** 쏜 순간 */
    void shot() {}

    /** 쏜 것이 날아가는 동안. 바로 앞 프레임의 자리에서 지금 자리까지. gone은 지금까지 날아간 거리 */
    void flight(float x0, float y0, float z0, float x, float y, float z, float gone, float dt) {}

    void hit(float x, float y, float z) {}

    /** @param angle 때린 쪽. 0이 북쪽이고 동쪽으로 갈수록 커집니다. */
    void block(float angle) {}

    void hurt() {}

    void kill(float x, float y, float z) {}

    void levelUp() {}

    // ───────────────────── 움직임을 만드는 셈 ─────────────────────

    /** a에서 b까지 부드럽게 0에서 1로 */
    static float ease(float a, float b, float t) {
        float k = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F);
        return k * k * (3.0F - 2.0F * k);
    }

    /** 살짝 넘쳤다가 제자리로 돌아오는 0에서 1 */
    static float pop(float a, float b, float t) {
        float k = Mth.clamp((t - a) / (b - a), 0.0F, 1.0F) - 1.0F;
        return 1.0F + 2.2F * k * k * k + 1.2F * k * k;
    }

    /** 0에서 올라갔다가 0으로 */
    static float bump(float a, float b, float t) {
        return Mth.sin(Mth.PI * Mth.clamp((t - a) / (b - a), 0.0F, 1.0F));
    }

    /** 사라지기 시작했을 때만 0에서 1로 */
    static float leaving(float a, float b, float q) {
        return q >= 0.0F ? ease(a, b, q) : 0.0F;
    }

    /** -PI에서 PI 사이로 */
    static float wrap(float angle) {
        angle %= TURN;
        return angle > Mth.PI ? angle - TURN : angle < -Mth.PI ? angle + TURN : angle;
    }

    float wide(float width) {
        return (this.random.nextFloat() - 0.5F) * width;
    }

    float between(float low, float high) {
        return low + this.random.nextFloat() * (high - low);
    }

    int any(int... colors) {
        return colors[this.random.nextInt(colors.length)];
    }

    /** 이번 프레임에 이 순간을 지났는지 */
    static boolean passed(float moment, float now, float dt) {
        return now >= moment && now - dt < moment;
    }

    /** 1초에 rate번 꼴로 */
    boolean often(float rate, float dt) {
        return this.random.nextFloat() < rate * dt;
    }
}
