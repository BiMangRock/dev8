package changmin.changmin_villager_turret.roulette.scene;

import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.scene.RouletteProp.Role;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/** 싸우는 동안 싸움터에 세워 두는 것들: 작은 악마, 항아리, 깃발, 날아가는 물건 */
public final class Scenery extends Stage {

    private final Map<RouletteProp, Consumer<ServerPlayer>> touched = new HashMap<>();

    public Scenery(ServerLevel level, Vec3 origin, float yaw) {
        super(level, origin, yaw);
    }

    @Override
    protected void use(RouletteProp prop, ServerPlayer player, boolean hit) {
        Consumer<ServerPlayer> action = this.touched.get(prop);
        if (action != null) action.accept(player);
    }

    @Override
    public void tick() {
        super.tick();
        this.touched.keySet().removeIf(RouletteProp::isRemoved);
    }

    private RouletteProp stand(Role role, String model, String clip, String then, Vec3 at, float yaw, double size) {
        RouletteProp prop = this.put(role, model, clip, then, at, yaw - this.yaw, size);
        prop.join();
        return prop;
    }

    /** @param touch 누르거나 때렸을 때 할 일 */
    public RouletteProp devil(Vec3 at, float yaw, double size, Consumer<ServerPlayer> touch) {
        this.poof(at, size);
        RouletteProp devil = this.stand(Role.DEVIL, "devil", "appear", "idle", at, yaw, size);
        this.touched.put(devil, touch);
        return devil;
    }

    public RouletteProp model(String model, Vec3 at, float yaw, double size, Consumer<ServerPlayer> touch) {
        RouletteProp prop = this.stand(Role.GIFT, model, "idle", null, at, yaw, size);
        this.touched.put(prop, touch);
        return prop;
    }

    /** 커맨더가 꽂은 깃발. 지휘 깃발의 모델을 빌려 씁니다. */
    public RouletteProp flag(Vec3 at, Consumer<ServerPlayer> touch) {
        RouletteProp flag = this.putAny(Role.STAMP, "command_flag", "plant", "planted", at, 0.0D, 0.5D);
        flag.join();
        this.touched.put(flag, touch);
        return flag;
    }

    /** 떠 있는 효과 그림 */
    public RouletteProp icon(Fx fx, Vec3 at, double size) {
        RouletteProp prop = this.stand(Role.ICON, "candy", "idle", null, at, this.yaw, size);
        CompoundTag extra = new CompoundTag();
        extra.putInt("Fx", fx.ordinal());
        return prop.extra(extra);
    }

    /** from에서 to까지 날아가고 사라지는 물건 */
    public void fly(ItemStack stack, Vec3 from, Vec3 to, double size, double seconds, double arc) {
        RouletteProp prop = this.put(Role.GIFT, "candy", "idle", null, from, 0.0D, size).item(stack);
        prop.join();
        prop.glide(to, (float) size, seconds, arc);
        prop.life((int) Math.round(seconds * 20.0D) + 1);
    }

    public void move(RouletteProp prop, Vec3 to, double seconds, double arc) {
        prop.glide(to, prop.size(1.0F), seconds, arc);
    }

    public void play(RouletteProp prop, String clip, String then) {
        prop.play(clip, then);
    }

    public void label(RouletteProp prop, Component text) {
        prop.label(text);
    }

    public void later(double seconds, Runnable action) {
        this.at(seconds, action);
    }

    public void puff(Vec3 at, double size) {
        this.poof(at, size);
    }

    // ── 악마 본체의 결투 ──

    /** 때리거나 누를 수 있는 큰 물건 */
    public RouletteProp target(String model, Vec3 at, float yaw, double size, Consumer<ServerPlayer> touch) {
        RouletteProp prop = this.stand(Role.TARGET, model, "idle", null, at, yaw, size);
        this.touched.put(prop, touch);
        return prop;
    }

    /** 보기만 하는 물건. 다른 묶음의 모델도 됩니다. */
    public RouletteProp decor(String model, String clip, Vec3 at, float yaw, double size, int ticks) {
        RouletteProp prop = this.putAny(Role.DECOR, model, clip, null, at, yaw - this.yaw, size).life(ticks);
        prop.join();
        return prop;
    }

    /** 칸마다 그림이 있는 바퀴 */
    public RouletteProp wheel(Vec3 at, float yaw, double size, int[] cells) {
        RouletteProp wheel = this.stand(Role.WHEEL, "roulette_hard", "rise", "idle", at, yaw, size);
        CompoundTag extra = new CompoundTag();
        extra.putIntArray("Bad", cells);
        extra.putIntArray("Good", cells);
        extra.putBoolean("Duel", true);
        return wheel.extra(extra);
    }

    /** 바퀴를 돌려 이 칸에서 멈춥니다. seconds가 0보다 작으면 쉬지 않고 돕니다. */
    public void spin(RouletteProp wheel, int cell, double seconds) {
        CompoundTag extra = wheel.extra().copy();
        double from = extra.getDouble("To") % 360.0D;
        extra.putDouble("From", from);
        extra.putDouble("To", -30.0D * cell - 720.0D - (from < 0.0D ? 0.0D : 360.0D));
        extra.putDouble("Seconds", seconds);
        wheel.extra(extra);
    }

    public void size(RouletteProp prop, Vec3 to, double size, double seconds) {
        prop.glide(to, (float) size, seconds, 0.0D);
    }
}
