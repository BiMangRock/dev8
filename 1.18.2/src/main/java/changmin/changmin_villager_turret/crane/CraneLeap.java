package changmin.changmin_villager_turret.crane;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * 구름학이 한 번 움직이는 길. 서버와 화면이 같은 식으로 자리를 셈해서, 빠르게 움직여도 동작과 어긋나지 않습니다.
 *
 * @param from   떠나는 자리
 * @param to     내려앉는 자리
 * @param center 도는 가운데(보스의 자리). 도는 길이 아니면 바라보는 자리
 * @param start  움직이기 시작하는 틱
 * @param end    멈추는 틱
 * @param yaw    몸이 볼 쪽
 * @param time   시작한 게임 시각
 */
public record CraneLeap(Kind kind, Vec3 from, Vec3 to, Vec3 center, float start, float end, float yaw, long time) {

    /** STEP은 찌르기 앞의 짧은 걸음, ORBIT은 보스 둘레를 도는 길 */
    public enum Kind { STEP, DASH, FALL, ORBIT, FINISH, EVADE }

    /** 시작한 뒤 tick만큼 흘렀을 때의 자리 */
    Vec3 at(double tick) {
        double k = Mth.clamp((tick - this.start) / (this.end - this.start), 0.0D, 1.0D);
        return switch (this.kind) {
            case DASH -> this.from.lerp(this.to, k * (0.82D + 0.18D * k));
            case ORBIT -> orbit(k);
            case FINISH -> this.from.lerp(this.to, 1.0D - (1.0D - k) * (1.0D - k));
            default -> this.from.lerp(this.to, ease(k));
        };
    }

    /** 가운데를 바깥으로 크게 돌아 들어갑니다. */
    private Vec3 orbit(double k) {
        Vec3 a = this.from.subtract(this.center), b = this.to.subtract(this.center);
        double ra = a.horizontalDistance(), rb = b.horizontalDistance();
        if (ra < 0.1D || rb < 0.1D) return this.from.lerp(this.to, ease(k));
        double start = Math.atan2(a.z, a.x), turn = Mth.wrapDegrees((Math.atan2(b.z, b.x) - start) * Mth.RAD_TO_DEG) * Mth.DEG_TO_RAD;
        double angle = start + turn * ease(k), far = Mth.lerp(k, ra, rb) + Math.min(1.2D, Math.abs(turn)) * Math.sin(Math.PI * k);
        return new Vec3(this.center.x + Math.cos(angle) * far, Mth.lerp(k, this.from.y, this.to.y), this.center.z + Math.sin(angle) * far);
    }

    /** 몸이 보는 쪽. before는 움직이기 전에 보던 쪽 */
    float yawAt(double tick, float before) {
        if (this.kind != Kind.ORBIT) return Mth.rotLerp((float) ease(tick / Math.max(2.0F, this.start)), before, this.yaw);
        Vec3 here = at(tick), way = at(tick + 0.5D).subtract(at(tick - 0.5D)), in = this.center.subtract(here);
        float to = in.horizontalDistance() < 0.1D ? this.yaw : yaw(in), go = way.horizontalDistance() < 0.05D ? to : yaw(way);
        return Mth.rotLerp((float) ease(tick / 2.0D), before, Mth.rotLerp((float) ease((tick - this.end + 3.0D) / 3.0D), go, to));
    }

    /** 빠르게 지나가는 동안인지 */
    public boolean isRushing(double tick) {
        return (this.kind == Kind.DASH || this.kind == Kind.ORBIT) && tick >= this.start && tick <= this.end;
    }

    static double ease(double k) {
        k = Mth.clamp(k, 0.0D, 1.0D);
        return k * k * (3.0D - 2.0D * k);
    }

    static float yaw(Vec3 way) {
        return (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90.0F;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putByte("k", (byte) this.kind.ordinal());
        put(tag, "a", this.from);
        put(tag, "b", this.to);
        put(tag, "c", this.center);
        tag.putFloat("s", this.start);
        tag.putFloat("e", this.end);
        tag.putFloat("y", this.yaw);
        tag.putLong("t", this.time);
        return tag;
    }

    static CraneLeap load(CompoundTag tag) {
        return new CraneLeap(Kind.values()[tag.getByte("k")], get(tag, "a"), get(tag, "b"), get(tag, "c"),
                tag.getFloat("s"), tag.getFloat("e"), tag.getFloat("y"), tag.getLong("t"));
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
