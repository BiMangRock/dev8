package changmin.changmin_villager_turret.combat.ground;

import changmin.changmin_villager_turret.combat.CombatConfig;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;

/** 땅을 밟은 적에게 하는 일. 플레이어와 아군에게는 아무 일도 없습니다. */
public enum GroundEffect {
    NONE(-1, false), FROST(1, false), SOIL(0, false), POISON(1, true);

    private final int slowness;
    private final boolean hurts;

    GroundEffect(int slowness, boolean hurts) {
        this.slowness = slowness;
        this.hurts = hurts;
    }

    void apply(Level level, Entity entity) {
        // 여러 칸에 걸쳐 서 있어도 0.5초에 한 번만 봅니다
        if (level.isClientSide || this == NONE || entity.tickCount % 10 != 0 || !CombatConfig.GROUND_EFFECTS.get()) return;
        if (!(entity instanceof LivingEntity victim) || !Foes.isEnemy(victim)) return;
        victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, this.slowness, false, false));
        if (this.hurts) victim.hurt(victim.damageSources().magic(), CombatConfig.POISON_GROUND_DAMAGE.get().floatValue());
    }
}
