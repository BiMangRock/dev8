package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.roulette.Fx;

/**
 * 룰렛 때문에 달라진 몹의 모습
 *
 * @param icons 머리 위에 뜨는 {@link Badge}들
 */
public record Look(float scale, int stars, int icons) {

    public static final Look PLAIN = new Look(1.0F, 0, 0);
    /** 증표를 가진 사람의 작은 뿔. 머리 위의 그림이 아니라 머리에 붙습니다. */
    private static final int PROUD = 1 << 30;

    /** 머리 위에 떠서 무엇이 걸렸는지 알려 주는 그림 */
    public enum Badge {
        DOLL(Fx.CURSED_DOLL), BOMB(Fx.TIME_BOMB), SHIELD(Fx.SHIELD_WALL), BARRIER(Fx.FOE_SHIELD), PLAGUE(Fx.PLAGUE), THORNS(Fx.THORN_COAT),
        NO_ARROW(Fx.IMMUNITY_DAY), WINGS(Fx.WINGED_NIGHT), BETRAYED(Fx.BETRAYAL), COWARD(Fx.COWARD_ZOMBIES), FEVER(Fx.INFIGHTING),
        NAP(Fx.TURRET_NAP), STRIKE(Fx.STRIKE), CHAIN(Fx.TANGLED_FATE), SILENCE(Fx.SILENT_MAGIC), CAGE(Fx.RIB_PRISON), YOUNGEST(Fx.YOUNGEST_REVOLT),
        GIANT(Fx.GIANT_TURRET), PAL(Fx.BEST_PALS), REVENGE(Fx.REVENGE_FLAME), TWIN(Fx.TWIN_FEST), BRAVE(Fx.BRAVE_MERCHANT), SCARED(Fx.SCARED_TURRETS), GUARDED(Fx.TURRET_SHIELD);

        public final Fx fx;

        Badge(Fx fx) {
            this.fx = fx;
        }

        public int bit() {
            return 1 << this.ordinal();
        }
    }

    public boolean has(Badge badge) {
        return (this.icons & badge.bit()) != 0;
    }

    /** 머리 위에 뜨는 그림의 수 */
    public int badges() {
        return Integer.bitCount(this.icons & ~PROUD);
    }

    public boolean isProud() {
        return (this.icons & PROUD) != 0;
    }

    Look proud(boolean on) {
        return new Look(this.scale, this.stars, on ? this.icons | PROUD : this.icons & ~PROUD);
    }

    public boolean isPlain() {
        return this.equals(PLAIN);
    }
}
