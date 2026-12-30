package changmin.changmin_villager_turret.mounts;

import changmin.changmin_villager_turret.feature.animation.AnimatedUnit;

/** 레벨이 오르면 탈것을 타고 호위무사를 거느리는 영웅. PathfinderMob만 구현합니다. */
public interface MountedHero extends AnimatedUnit {

    HeroMount getMount();

    HeroEscort getEscort();

    int getHeroLevel();

    /** 기술을 쓰는 중이라 들이받으면 안 되는지 */
    boolean isCasting();

    /** 들이받아 맞힌 적의 수만큼 경험치를 얻습니다. */
    void onRamHit(int enemies);
}
