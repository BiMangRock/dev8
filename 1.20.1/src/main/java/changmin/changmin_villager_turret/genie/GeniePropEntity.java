package changmin.changmin_villager_turret.genie;

import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Set;

/** 잠깐 보였다가 사라지는 연기와 얼음. 저장하지 않습니다. */
public class GeniePropEntity extends ClipEntity {

    public static final String ICE = "ice_block";

    private static final EntityDataAccessor<String> MODEL = SynchedEntityData.defineId(GeniePropEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(GeniePropEntity.class, EntityDataSerializers.FLOAT);
    private static final int CRACK_TICKS = 9;
    private static final double LARGEST = 4.0D;

    private int life;
    /** 얼음 안에 든 적. 쓰러지면 얼음도 깨집니다. */
    @Nullable
    private LivingEntity inside;

    public GeniePropEntity(EntityType<? extends GeniePropEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static GeniePropEntity spawn(ServerLevel level, String model, String clip, int life, Vec3 pos, float yaw, float size) {
        GeniePropEntity prop = new GeniePropEntity(GenieModule.PROP.get(), level);
        prop.entityData.set(MODEL, model);
        prop.entityData.set(SIZE, size);
        prop.life = life;
        prop.setPos(pos);
        prop.face(yaw);
        prop.play(clip);
        level.addFreshEntity(prop);
        return prop;
    }

    public static void poof(ServerLevel level, Vec3 pos, float size) {
        spawn(level, "genie_poof", "poof", 20, pos, 0.0F, size);
    }

    public static void ice(ServerLevel level, LivingEntity inside, int ticks) {
        float size = Math.max(inside.getBbHeight() / 1.95F, inside.getBbWidth() / 0.7F);
        spawn(level, ICE, "freeze", ticks, inside.position(), inside.yBodyRot, size).inside = inside;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(MODEL, "genie_poof");
        this.entityData.define(SIZE, 1.0F);
    }

    @Override protected String firstClip() { return "poof"; }
    @Override protected Set<String> loops() { return Set.of("wisp"); }

    public String model() { return this.entityData.get(MODEL); }
    public float size() { return this.entityData.get(SIZE); }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;
        boolean cracking = this.clip().equals("crack");
        if (this.inside != null && !cracking && (!this.inside.isAlive() || this.clipTicks() >= this.life)) {
            this.play("crack");
            this.life = CRACK_TICKS;
        } else if (this.clipTicks() >= this.life) {
            this.discard();
        }
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(LARGEST);
    }
}
