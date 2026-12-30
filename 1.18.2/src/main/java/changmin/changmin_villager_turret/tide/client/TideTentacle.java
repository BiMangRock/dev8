package changmin.changmin_villager_turret.tide.client;

import changmin.changmin_villager_turret.queen.client.Piece;
import changmin.changmin_villager_turret.tide.TideShow;

/** 촉수 하나의 자세. 솟기, 흔들거리기, 내리치기, 가라앉기를 때에 맞춰 이어 줍니다. */
final class TideTentacle {

    /** 도안에서 내리치기의 길이와 땅에 닿는 때(틱). 앞 동작에서 넘어오는 3틱이 앞에 붙습니다. */
    private static final double LEAD = 3.0D;
    private static final double SLAM = 30.0D;
    private static final double CONTACT = 11.0D;
    private static final double RISE = 20.0D;

    final Piece piece;
    /** 자세의 시계. 큰 촉수는 빨리 흐릅니다 */
    private double clock;
    private double last;

    TideTentacle(TideShow.Arm arm, double now) {
        this.piece = new Piece("tide_tentacle", arm.old ? "idle" : "rise", arm.old);
        this.last = now;
        // 처음 넘어오는 3틱을 미리 흘려, 땅 밖에 다 솟은 모습이 잠깐 비치지 않게 합니다
        this.piece.pose(0.0D);
        this.clock = LEAD + 0.5D;
    }

    void pose(TideShow.Arm arm, double now) {
        double rate = 1.0D, strike = now - arm.struck, speed = (LEAD + CONTACT) / arm.fall();
        if (arm.gone > 0) this.piece.play("sink", false);
        else if (strike >= 0.0D && strike * speed < LEAD + SLAM - 1.0D) {
            rate = speed;
            this.piece.play("slam", false);
        } else if (!arm.old && (now - arm.born) * (rate = arm.isGiant() ? 2.3D : 1.3D) < RISE) this.piece.play("rise", false);
        else {
            rate = 1.0D;
            this.piece.play("idle", true);
        }
        this.clock += Math.max(0.0D, now - this.last) * rate;
        this.last = now;
        this.piece.pose(this.clock);
    }
}
