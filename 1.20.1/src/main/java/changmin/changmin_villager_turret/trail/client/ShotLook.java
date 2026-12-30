package changmin.changmin_villager_turret.trail.client;

/** 화살 모습마다의 색: 밝은 빛, 가운데, 짙은 테두리 */
final class ShotLook {

    private static final int[][] ARROWS = {
            {0xEAFFF0, 0x7DF0A4, 0x25B45C},
            {0xF0FFB0, 0x8FE03A, 0x3F8F1C},
            {0x8D8794, 0x3D3A45, 0x141318},
            {0xFFFFFF, 0xA6E3FF, 0x4AA3E0},
            {0xE4DBE8, 0xAB9CB3, 0x76677F},
            {0xFFF3B0, 0xFFC53A, 0xE0671A}};
    /** 꼬리에 남는 조각 */
    private static final int[][] CRUMBS = {Brush.STAR, Brush.DROP, Brush.FOAM, Brush.FLAKE, Brush.FOAM, Brush.STAR};

    private ShotLook() {}

    static int[] arrow(int look) {
        return ARROWS[Math.floorMod(look, ARROWS.length)];
    }

    static int[] crumb(int look) {
        return CRUMBS[Math.floorMod(look, CRUMBS.length)];
    }
}
