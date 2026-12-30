package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.combat.Combo;
import changmin.changmin_villager_turret.combat.Combos;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.combat.Frozen;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Roulette;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/** 조합 공격을 돕는 것들: 젖은 채 시작, 얼음 심장, 저절로 터지는 조합, 번지는 조합 */
public final class ComboPower {

    /** 옮은 얼음이 다시 옮을 수 있는 시각 */
    private static final String ICE = "cvt_roulette_ice";
    private static final double ICE_REACH = 3.0D;
    private static final double ICE_SECONDS = 2.0D;
    private static final int ICE_REST = 200;
    private static final double SPREAD_REACH = 9.0D;
    private static final List<Combo> HARMFUL = Arrays.stream(Combo.values()).filter(combo -> !combo.heals()).toList();

    /** 바로 앞 순간에 얼어 있던 적 */
    private static final Map<Battle, Set<Mob>> FROZEN = new WeakHashMap<>();

    private ComboPower() {}

    static void tick(Battle battle) {
        if (battle.has(Fx.WET_START) && battle.age() % 10 == 0) for (Mob foe : battle.foes()) if (foe.tickCount < 400) Combos.soak(battle.level, foe);
        if (battle.has(Fx.ICE_HEART)) spreadIce(battle);
        if (battle.has(Fx.AUTO_COMBO) && battle.every(Fx.AUTO_COMBO, 10.0D / battle.times(Fx.AUTO_COMBO))) {
            Mob foe = battle.any(battle.foes().stream().filter(mob -> !Frozen.isForever(mob) && mob.distanceToSqr(battle.villager) < 400.0D).toList());
            if (foe != null) Combos.open(battle.level, battle.any(HARMFUL), foe.position(), foe.position().subtract(battle.villager.position()), foe, battle.villager);
        }
    }

    /** 얼음이 풀리거나 깨지면 옆의 적에게 옮겨 갑니다. 옮은 얼음은 한동안 다시 옮지 않습니다. */
    private static void spreadIce(Battle battle) {
        Set<Mob> now = new HashSet<>();
        for (Mob foe : battle.foes()) if (Frozen.isFrozen(foe) && !Frozen.isForever(foe)) now.add(foe);
        Set<Mob> before = FROZEN.put(battle, now);
        if (before == null) return;
        long time = battle.level.getGameTime();
        for (Mob foe : before) {
            if (now.contains(foe) || foe.getPersistentData().getLong(ICE) > time) continue;
            battle.level.sendParticles(ParticleTypes.SNOWFLAKE, foe.getX(), foe.getY() + 1.0D, foe.getZ(), 30, 0.4D, 0.6D, 0.4D, 0.15D);
            battle.sound(SoundEvents.GLASS_BREAK, foe.position(), 1.0F, 1.4F);
            for (LivingEntity other : Foes.around(battle.level, foe.position(), ICE_REACH, 2.5D, true)) {
                if (other == foe || Frozen.isFrozen(other) || other.getPersistentData().getLong(ICE) > time) continue;
                other.getPersistentData().putLong(ICE, time + ICE_REST);
                Frozen.freezeInShell(other, ICE_SECONDS);
            }
            foe.getPersistentData().putLong(ICE, time + ICE_REST);
        }
    }

    /** 조합이 터질 때 {@link Combos}가 부릅니다. 옆의 적에게 한 번 더 번집니다. */
    public static void onOpened(ServerLevel level, Combo combo, Vec3 at, @Nullable LivingEntity victim, @Nullable Entity owner) {
        Battle battle = victim == null ? null : Roulette.battle(victim);
        if (battle == null || !battle.has(Fx.COMBO_BLAST)) return;
        battle.scenery.later(0.9D, () -> {
            Mob next = Battle.nearest(battle.foes().stream().filter(foe -> foe != victim && foe.position().distanceToSqr(at) > 6.0D
                    && foe.position().distanceToSqr(at) < SPREAD_REACH * SPREAD_REACH).toList(), at);
            if (next != null) Combos.open(level, combo, next.position(), next.position().subtract(at), next, owner);
        });
    }

    static void forget(Battle battle) {
        FROZEN.remove(battle);
    }
}
