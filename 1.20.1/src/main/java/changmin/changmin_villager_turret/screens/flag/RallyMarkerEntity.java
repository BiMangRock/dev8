package changmin.changmin_villager_turret.screens.flag;

import changmin.changmin_villager_turret.screens.prop.ClipEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import java.util.Set;

/** 모일 자리 표시. 깃발을 꽂을 때 잠시 보입니다. */
public class RallyMarkerEntity extends ClipEntity {

    /** 화살표가 네 번 모이는 시간 */
    private static final int LIFE_TICKS = 128;

    public RallyMarkerEntity(EntityType<? extends RallyMarkerEntity> type, Level level) {
        super(type, level);
    }

    @Override protected String firstClip() { return "march"; }
    @Override protected Set<String> loops() { return Set.of("march"); }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.tickCount >= LIFE_TICKS) this.discard();
    }

    @Override public boolean shouldBeSaved() { return false; }
}
