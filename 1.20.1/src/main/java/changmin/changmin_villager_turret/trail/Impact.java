package changmin.changmin_villager_turret.trail;

import changmin.changmin_villager_turret.effects.ModParticles;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 터렛의 투사체가 맞은 순간을 화면에 알립니다. 입자 하나를 보내되, 속도 칸에 종류와 크기를 담습니다.
 * 받은 화면은 입자 대신 client.ShotTrails의 터짐을 그립니다.
 */
public enum Impact {
    /** detail은 화살 모습의 번호 */
    ARROW,
    /** 적의 발밑에서 솟는 물기둥 */
    WAVE,
    /** 삼지창이 땅에 박힘 */
    SPLASH,
    SNOW,
    /** detail은 꿀이 묻은 몹의 번호 */
    HONEY;

    public void at(Level level, Vec3 at, int detail, double size) {
        if (level instanceof ServerLevel server) server.sendParticles(ModParticles.SHOT_IMPACT.get(), at.x, at.y, at.z, 0, this.ordinal(), detail, size, 1.0D);
    }

    /** 날아온 쪽의 몸 겉면 */
    public static Vec3 skin(Entity shot, Entity target) {
        AABB body = target.getBoundingBox();
        Vec3 at = shot.position();
        return body.clip(at, at.add(shot.getDeltaMovement().scale(1.5D))).orElseGet(() -> closest(body, at));
    }

    private static Vec3 closest(AABB box, Vec3 at) {
        return new Vec3(Math.max(box.minX, Math.min(box.maxX, at.x)), Math.max(box.minY, Math.min(box.maxY, at.y)), Math.max(box.minZ, Math.min(box.maxZ, at.z)));
    }
}
