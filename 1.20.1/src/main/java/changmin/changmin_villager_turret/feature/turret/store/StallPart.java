package changmin.changmin_villager_turret.feature.turret.store;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.entity.PartEntity;

/**
 * 가판대의 몸. 플레이어만 막습니다.
 * 플레이어의 이동은 클라이언트가 계산하므로 클라이언트에서만 단단합니다. 서버의 좀비, 터렛, 화살은 지나가서 길이 막히지 않습니다.
 */
class StallPart extends PartEntity<TurretStoreEntity> {

    private static final EntityDimensions SIZE = EntityDimensions.fixed(2.5F, 2.6F);
    private static final AABB NOTHING = new AABB(0.0D, 0.0D, 0.0D, 0.0D, 0.0D, 0.0D);

    StallPart(TurretStoreEntity store) {
        super(store);
        this.noPhysics = true;
        this.refreshDimensions();
    }

    /** 상점 주민을 따라 자리를 맞춥니다. */
    void follow() {
        TurretStoreEntity store = this.getParent();
        this.setPos(store.position());
        this.setOldPosAndRot();
        this.setBoundingBox(store.hasStall() ? store.stallBounds() : NOTHING.move(store.position()));
    }

    @Override
    public boolean canBeCollidedWith() {
        return this.level().isClientSide && this.getParent().hasStall() && this.getParent().isAlive() && !hasPlayerOnTop();
    }

    /** 서버에는 단단하지 않아서, 위에 올라서면 나는 것으로 보고 내쫓을 수 있습니다. 그래서 위에서는 빠지게 둡니다. */
    private boolean hasPlayerOnTop() {
        AABB box = this.getBoundingBox();
        for (Player player : this.level().players()) {
            AABB body = player.getBoundingBox();
            if (body.minY > box.maxY - 0.01D && body.maxX > box.minX && body.minX < box.maxX && body.maxZ > box.minZ && body.minZ < box.maxZ) return true;
        }
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return SIZE;
    }

    @Override
    public boolean is(Entity entity) {
        return this == entity || this.getParent() == entity;
    }

    @Override protected void defineSynchedData() {}
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
