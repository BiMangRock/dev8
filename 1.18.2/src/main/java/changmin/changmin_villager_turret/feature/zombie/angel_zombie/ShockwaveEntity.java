package changmin.changmin_villager_turret.feature.zombie.angel_zombie;

import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;

/** 엔젤 좀비의 금빛 고리 */
public class ShockwaveEntity extends AngelRingEntity {

    public ShockwaveEntity(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
    }

    public ShockwaveEntity(Level level) {
        this(ModEntityTypes.SHOCKWAVE.get(), level);
    }

    @Override protected double speed() { return 0.3D; }
    @Override protected float damage() { return 2.0F; }
}
