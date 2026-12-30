package changmin.changmin_villager_turret.feature.zombie.raged_angel_zombie;

import changmin.changmin_villager_turret.feature.zombie.angel_zombie.AngelRingEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;

/** 분노한 천사 좀비의 붉은 가시 고리 */
public class RagedShockwaveEntity extends AngelRingEntity {

    public RagedShockwaveEntity(EntityType<? extends Projectile> type, Level level) {
        super(type, level);
    }

    public RagedShockwaveEntity(Level level) {
        this(ModEntityTypes.RAGED_SHOCKWAVE.get(), level);
    }

    @Override protected double speed() { return 0.4D; }
    @Override protected float damage() { return 2.0F; }
}
