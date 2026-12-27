package changmin.changmin_villager_turret.tide;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * 너울이 기술을 쓰며 움직이는 길. 서버와 화면이 같은 식으로 자리를 셈합니다. 뛰어오르는 높이는 동작에 들어 있습니다.
 *
 * @param from  떠나는 자리
 * @param to    멈추는 자리
 * @param start 움직이기 시작하는 틱
 * @param end   멈추는 틱
 * @param yaw   몸이 볼 쪽
 * @param high  뛰어드는 길인지. 아니면 제자리에서 몸을 돌리거나 한 걸음 다가섭니다
 * @param time  시작한 게임 시각
 */
public record TideLeap(Vec3 from, Vec3 to, float start, float end, float yaw, boolean high, long time) {

    /** 시작한 뒤 tick만큼 흘렀을 때의 자리 */
    Vec3 at(double tick) {
        double k = Mth.clamp((tick - this.start) / (this.end - this.start), 0.0D, 1.0D);
        return this.from.lerp(this.to, this.high ? Math.pow(k, 0.9D) : k * k * (3.0D - 2.0D * k));
    }

    /** 몸이 보는 쪽. before는 움직이기 전에 보던 쪽 */
    float yawAt(double tick, float before) {
        double k = Mth.clamp(tick / 6.0D, 0.0D, 1.0D);
        return Mth.rotLerp((float) (k * k * (3.0D - 2.0D * k)), before, this.yaw);
    }

    static float yaw(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    static Vec3 ahead(float yaw) {
        float angle = yaw * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(angle), 0.0D, Mth.cos(angle));
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        put(tag, "a", this.from);
        put(tag, "b", this.to);
        tag.putFloat("s", this.start);
        tag.putFloat("e", this.end);
        tag.putFloat("y", this.yaw);
        tag.putBoolean("h", this.high);
        tag.putLong("t", this.time);
        return tag;
    }

    static TideLeap load(CompoundTag tag) {
        return new TideLeap(get(tag, "a"), get(tag, "b"), tag.getFloat("s"), tag.getFloat("e"), tag.getFloat("y"), tag.getBoolean("h"), tag.getLong("t"));
    }

    static void put(CompoundTag tag, String key, Vec3 at) {
        tag.putDouble(key + "x", at.x);
        tag.putDouble(key + "y", at.y);
        tag.putDouble(key + "z", at.z);
    }

    static Vec3 get(CompoundTag tag, String key) {
        return new Vec3(tag.getDouble(key + "x"), tag.getDouble(key + "y"), tag.getDouble(key + "z"));
    }
}
