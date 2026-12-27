package changmin.changmin_villager_turret.rock;

import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/** 돌탑. 튕겨 온 적이나 구르는 바위가 부딪히면 돌창이 사방으로 솟으며 터집니다. */
public class RockCairnEntity extends RockProp {

    private static final EntityDataAccessor<Boolean> BURST = SynchedEntityData.defineId(RockCairnEntity.class, EntityDataSerializers.BOOLEAN);
    /** 다 쌓이는 틱 */
    public static final int RISE_TICKS = 20;
    /** 부딪히지 않은 채 가라앉는 틱 */
    public static final int SINK_TICKS = 12;
    public static final int BURST_TICKS = 23;
    private static final int REMAINS = 40;
    private static final double BURST_RADIUS = 3.5D;
    private static final double TOUCH = 1.5D;
    /** 돌이 앉는 틱과 그 돌의 높이(블록) */
    private static final double[] LAYER = {0.3D, 0.8D, 1.25D, 1.5D, 1.75D};

    private int builder = -1;
    private boolean broken;

    public RockCairnEntity(EntityType<? extends RockCairnEntity> type, Level level) {
        super(type, level);
    }

    static void raise(RockKidEntity hero, Vec3 at, float yaw) {
        List<RockCairnEntity> mine = of(hero);
        if (mine.size() >= RockConfig.CAIRN_LIMIT.get()) mine.get(0).end();
        RockCairnEntity cairn = new RockCairnEntity(RockEntities.CAIRN.get(), hero.level);
        cairn.builder = hero.getId();
        cairn.place(hero, at, yaw, hero.cairnDamage());
    }

    /** 이 바우가 세워 둔 돌탑. 오래된 것부터 */
    static List<RockCairnEntity> of(RockKidEntity hero) {
        return hero.level.getEntitiesOfClass(RockCairnEntity.class, hero.getBoundingBox().inflate(24.0D), cairn -> cairn.hero == hero && !cairn.isEnded())
                .stream().sorted((a, b) -> b.tickCount - a.tickCount).toList();
    }

    /** 바우가 이 적을 튕겨 보낼 만한 돌탑. 바우에게서 멀어지는 쪽에 있어야 합니다. */
    @Nullable
    static RockCairnEntity behind(RockKidEntity hero, LivingEntity foe) {
        Vec3 away = foe.position().subtract(hero.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        RockCairnEntity best = null;
        double nearest = 8.0D;
        for (RockCairnEntity cairn : of(hero)) {
            Vec3 to = cairn.position().subtract(foe.position());
            double far = to.horizontalDistance();
            if (cairn.age() < RISE_TICKS - 8 || far >= nearest || Math.abs(to.y) > 3.0D || far > 1.0D && to.multiply(1.0D, 0.0D, 1.0D).normalize().dot(away) < 0.1D) continue;
            nearest = far;
            best = cairn;
        }
        return best;
    }

    public boolean isBurst() { return this.entityData.get(BURST); }

    @Override
    protected void work(ServerLevel level) {
        if (isEnded()) {
            if (age() > endedAt() + (isBurst() ? REMAINS : SINK_TICKS)) this.discard();
            return;
        }
        for (int i = 0; i < LAYER.length; i++) if (age() == layerTick(i)) sound(SoundEvents.DRIPSTONE_BLOCK_FALL, 1.2F, 0.7F + i * 0.14F);
        if (age() < RISE_TICKS) return;
        for (LivingEntity foe : Foes.around(level, this.position(), TOUCH, 2.6D, true)) {
            if (!isFlung(foe)) continue;
            burst();
            return;
        }
        if (age() > RockConfig.CAIRN_SECONDS.get() * 20 + RISE_TICKS) end();
    }

    void burst() {
        if (isEnded() || age() < RISE_TICKS) return;
        this.entityData.set(BURST, true);
        end();
        sound(SoundEvents.GENERIC_EXPLODE, 1.4F, 0.9F);
        sound(SoundEvents.BASALT_BREAK, 2.0F, 0.5F);
        sound(SoundEvents.AMETHYST_BLOCK_BREAK, 1.4F, 0.7F);
        for (LivingEntity foe : Foes.around(this.level, this.position().add(0.0D, -1.0D, 0.0D), BURST_RADIUS, 4.5D, true)) {
            strike(foe, this.damage);
            fling(foe, this.position(), 0.55D, 0.42D);
        }
    }

    private static int layerTick(int index) { return (int) Math.round((0.29D + 0.17D * index) * 20.0D); }

    // ── 화면 ──

    @Override
    protected void appear(int age) {
        Vec3 here = this.position();
        if (isEnded()) {
            if (this.broken) return;
            this.broken = true;
            if (isBurst()) shatter(here);
            else this.show.dust(here, 12, 1.4D, 0.24D, 0.7D);
            return;
        }
        if (age == 1) {
            this.show.hoop(here, 20, 1.0D, 0.6D, 2.1D, 0.15D, 0.6D);
            this.show.dust(here, 12, 1.9D, 0.25D, 0.6D);
        }
        for (int i = 0; i < LAYER.length; i++) {
            if (age != layerTick(i)) continue;
            Vec3 top = here.add(0.0D, LAYER[i], 0.0D);
            boolean last = i == LAYER.length - 1;
            this.show.hoop(here, 14 + i * 3, 0.6D, 2.1D + i * 0.45D, 1.5D + i * 0.25D, 0.12D + i * 0.01D, 0.5D);
            this.show.sparks(top, 12 + i * 4, 2.0D + i * 0.3D, 0.1D, 0.45D);
            this.show.rays(top, last ? 22 : 10, last ? 6.2D : 3.8D, last ? 6.0D : 0.4D, last ? 0.62D : 0.32D, 0.055D, last ? 0.24D : 0.16D);
        }
        if (age < RISE_TICKS) flow(here, age);
        else if (this.random.nextInt(3) == 0) {
            double turn = this.show.next(0.0D, Math.PI * 2.0D), far = this.show.next(0.5D, 1.0D);
            this.show.streak(here.add(Math.cos(turn) * far, 0.05D, Math.sin(turn) * far), new Vec3(0.0D, this.show.next(1.2D, 2.1D), 0.0D), 0.19D, 0.05D, 0.7D);
        }
    }

    /** 바우의 두 손에서 돌탑으로 흘러드는 호박빛 */
    private void flow(Vec3 here, int age) {
        Entity builder = this.level.getEntity(this.builder);
        if (builder == null) return;
        Vec3 way = here.subtract(builder.position()).multiply(1.0D, 0.0D, 1.0D).normalize();
        for (int side = -1; side <= 1; side += 2) {
            Vec3 hand = builder.position().add(way.scale(0.7D)).add(-way.z * 0.42D * side, 0.95D + age * 0.028D, way.x * 0.42D * side);
            Vec3 to = here.add(this.show.next(-0.25D, 0.25D), 0.25D + age * 0.07D, this.show.next(-0.25D, 0.25D));
            this.show.streak(hand, to.subtract(hand).scale(4.0D), 0.21D, 0.055D, 0.24D);
        }
    }

    private void shatter(Vec3 here) {
        Vec3 heart = here.add(0.0D, 0.8D, 0.0D);
        this.show.chips(heart, 46, 5.4D, 6.0D, 0.25D, 1.3D);
        this.show.hoop(here, 36, 0.6D, 3.9D, 2.8D, 0.27D, 0.95D);
        this.show.dust(here, 30, 3.6D, 0.42D, 1.1D);
        this.show.sparks(heart, 50, 5.0D, 0.15D, 0.7D);
        this.show.rays(heart, 26, 8.1D, 7.5D, 0.8D, 0.08D, 0.24D);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BURST, false);
    }

    @Override
    public void writeSpawnData(FriendlyByteBuf data) {
        super.writeSpawnData(data);
        data.writeVarInt(this.builder);
    }

    @Override
    public void readSpawnData(FriendlyByteBuf data) {
        super.readSpawnData(data);
        this.builder = data.readVarInt();
    }
}
