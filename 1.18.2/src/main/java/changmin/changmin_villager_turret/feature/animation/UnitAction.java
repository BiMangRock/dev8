package changmin.changmin_villager_turret.feature.animation;

/**
 * 한 번 재생하고 끝나는 동작.
 *
 * @param animation      애니메이션 파일 안의 이름
 * @param seconds        전체 길이(초)
 * @param releaseSeconds 화살을 놓거나 주먹이 닿는 순간(초). 그런 순간이 없으면 0
 */
public record UnitAction(String animation, double seconds, double releaseSeconds) {

    public UnitAction(String animation, double seconds) {
        this(animation, seconds, 0.0D);
    }
}
