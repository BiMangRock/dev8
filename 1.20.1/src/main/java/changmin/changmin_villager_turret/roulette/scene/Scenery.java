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
}
