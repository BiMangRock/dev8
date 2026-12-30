package changmin.changmin_villager_turret.bloodmoon;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * 적월이 벌이는 동작 한 번. 서버와 화면이 같은 식으로 자리를 셈하고, 화면의 효과도 모두 이것 하나로 그립니다.
 *
 * @param from  떠나는 자리
 * @param to    멈추는 자리
 * @param start 움직이기 시작하는 틱
 * @param end   멈추는 틱
 * @param yaw   몸이 볼 쪽
 * @param far   검기가 나아가는 거리(칸)
 * @param foes  묶거나 힘을 빼앗을 적의 번호
 * @param time  시작한 게임 시각
 */
public record BloodScene(BloodMove move, Vec3 from, Vec3 to, float start, float end, float yaw, double far, int[] foes, long time) {

    /** 시작한 뒤 tick만큼 흘렀을 때의 자리 */
    public Vec3 at(double tick) {
        return this.end <= this.start ? this.from : this.from.lerp(this.to, ease((tick - this.start) / (this.end - this.start)));
    }

    /** 몸이 보는 쪽. before는 움직이기 전에 보던 쪽 */
    float yawAt(double tick, float before) {
        return Mth.rotLerp((float) ease(tick / 4.0D), before, this.yaw);
    }

    static double ease(double k) {
        k = Mth.clamp(k, 0.0D, 1.0D);
        return k * k * (3.0D - 2.0D * k);
    }

    static float yaw(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    /** 몸이 보는 쪽으로 한 칸 */
    public Vec3 ahead() {
        return new Vec3(-Math.sin(Math.toRadians(this.yaw)), 0.0D, Math.cos(Math.toRadians(this.yaw)));
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putByte("k", (byte) this.move.ordinal());
        put(tag, "a", this.from);
        put(tag, "b", this.to);
        tag.putFloat("s", this.start);
        tag.putFloat("e", this.end);
        tag.putFloat("y", this.yaw);
        tag.putDouble("f", this.far);
        tag.putIntArray("v", this.foes);
        tag.putLong("t", this.time);
        return tag;
    }

    static BloodScene load(CompoundTag tag) {
        return new BloodScene(BloodMove.values()[tag.getByte("k")], get(tag, "a"), get(tag, "b"), tag.getFloat("s"), tag.getFloat("e"),
                tag.getFloat("y"), tag.getDouble("f"), tag.getIntArray("v"), tag.getLong("t"));
    }

    private static void put(CompoundTag tag, String key, Vec3 at) {
        tag.putDouble(key + "x", at.x);
        tag.putDouble(key + "y", at.y);
        tag.putDouble(key + "z", at.z);
    }

    private static Vec3 get(CompoundTag tag, String key) {
        return new Vec3(tag.getDouble(key + "x"), tag.getDouble(key + "y"), tag.getDouble(key + "z"));
    }
}
