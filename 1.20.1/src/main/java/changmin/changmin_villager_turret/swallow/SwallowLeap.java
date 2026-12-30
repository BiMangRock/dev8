package changmin.changmin_villager_turret.swallow;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * 밤제비가 한 번 튀어 나가는 길. 서버와 화면이 같은 식으로 자리를 셈해서, 빠르게 움직여도 동작과 어긋나지 않습니다.
 *
 * @param from  떠나는 자리
 * @param foe   적의 자리(공중제비는 발차기를 하는 자리)
 * @param to    내려앉는 자리
 * @param start 튀어 나가는 틱
 * @param cut   베는 틱
 * @param end   끝까지 미끄러진 틱
 * @param back  베고 나서 뒤로 돌아서는지
 * @param time  시작한 게임 시각
 */
public record SwallowLeap(Kind kind, Vec3 from, Vec3 foe, Vec3 to, float start, float cut, float end, float yaw, boolean back, long time) {

    public enum Kind { DASH, FLIP, RUSH, PASS, FINALE }

    /** 시작한 뒤 tick만큼 흘렀을 때의 자리 */
    Vec3 at(double tick) {
        if (this.kind == Kind.FLIP) {
            if (tick <= this.cut) return this.from.lerp(this.foe, ease((tick - this.start) / (this.cut - this.start)));
            return this.foe.lerp(this.to, Mth.clamp((tick - this.cut - 0.4D) / (this.end - this.cut - 0.4D), 0.0D, 1.0D));
        }
        if (this.kind == Kind.DASH) return this.from.lerp(this.to, ease((tick - this.start) / (this.end - this.start)));
        // 적의 자리에 닿는 순간이 베는 때와 꼭 맞게 빠르기를 정합니다
        double before = flat(this.from, this.foe), after = flat(this.foe, this.to);
        if (before + after < 0.1D) return this.to;
        double share = Mth.clamp(before / (before + after), 0.05D, 0.95D);
        double power = Math.log(1.0D - share) / Math.log(1.0D - (this.cut - this.start) / (this.end - this.start));
        double gone = 1.0D - Math.pow(1.0D - Mth.clamp((tick - this.start) / (this.end - this.start), 0.0D, 1.0D), power);
        return gone < share ? this.from.lerp(this.foe, gone / share) : this.foe.lerp(this.to, (gone - share) / (1.0D - share));
    }

    /** 몸이 보는 쪽. before는 튀어 나가기 전에 보던 쪽 */
    float yawAt(double tick, float before) {
        float turned = Mth.rotLerp((float) ease(tick / Math.max(1.0F, this.start)), before, this.yaw);
        if (!this.back) return turned;
        return turned + 180.0F * (float) ease((tick - this.start - 1.0D) / 2.5D);
    }

    /** 빠르게 지나가는 동안인지 */
    public boolean isRushing(double tick) {
        return tick >= this.start && tick <= this.end;
    }

    private static double flat(Vec3 a, Vec3 b) {
        return a.subtract(b).horizontalDistance();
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
        put(tag, "f", this.foe);
        put(tag, "b", this.to);
        tag.putFloat("s", this.start);
        tag.putFloat("c", this.cut);
        tag.putFloat("e", this.end);
        tag.putFloat("y", this.yaw);
        tag.putBoolean("r", this.back);
        tag.putLong("t", this.time);
        return tag;
    }

    static SwallowLeap load(CompoundTag tag) {
        return new SwallowLeap(Kind.values()[tag.getByte("k")], get(tag, "a"), get(tag, "f"), get(tag, "b"),
                tag.getFloat("s"), tag.getFloat("c"), tag.getFloat("e"), tag.getFloat("y"), tag.getBoolean("r"), tag.getLong("t"));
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
