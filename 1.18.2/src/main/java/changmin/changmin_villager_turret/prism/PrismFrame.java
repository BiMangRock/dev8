package changmin.changmin_villager_turret.prism;

import net.minecraft.world.phys.Vec3;

/** 스킬의 자리표. 도안처럼 앞이 -z이고 16칸 = 1블록입니다. turn은 세로축으로 돌린 각도(라디안) */
public record PrismFrame(Vec3 origin, double turn) {

    /** 앞이 way를 보는 자리표 */
    public static PrismFrame facing(Vec3 origin, Vec3 way) {
        return new PrismFrame(origin, way.horizontalDistanceSqr() < 1.0E-6D ? 0.0D : Math.atan2(-way.x, -way.z));
    }

    /** 칸으로 적은 방향을 블록 단위의 월드 방향으로 */
    public Vec3 way(Vec3 v) {
        double c = Math.cos(this.turn), s = Math.sin(this.turn);
        return new Vec3((v.x * c + v.z * s) / 16.0D, v.y / 16.0D, (v.z * c - v.x * s) / 16.0D);
    }

    public Vec3 world(Vec3 v) {
        return this.origin.add(way(v));
    }

    public Vec3 local(Vec3 world) {
        double c = Math.cos(this.turn), s = Math.sin(this.turn);
        Vec3 v = world.subtract(this.origin).scale(16.0D);
        return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
    }
}
