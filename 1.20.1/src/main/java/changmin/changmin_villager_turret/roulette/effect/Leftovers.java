package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.queen.BribedEntity;
import changmin.changmin_villager_turret.roulette.Roulette;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/** 룰렛의 흔적을 지닌 채 불려 나왔는데 그 자리에 계약이 없으면 원래대로 돌려놓습니다. 회수했다가 딴 곳에 놓은 터렛이 그렇습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class Leftovers {

    /** 계약을 지닌 주민이 늦게 불려 나올 수 있어 잠깐 기다립니다. */
    private static final int WAIT_TICKS = 60;
    private static final Map<Mob, Long> WAITING = new WeakHashMap<>();

    private Leftovers() {}

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob)) return;
        boolean touched = FoePower.isTagged(mob) || !Looks.of(mob).isPlain() || TurretOwnership.isVisitor(mob)
                || mob instanceof BribedEntity bribed && bribed.isTraitor() || mob instanceof AbstractTurretEntity turret && TurretPower.isTouched(turret);
        if (touched) WAITING.put(mob, event.getLevel().getGameTime() + WAIT_TICKS);
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.level.isClientSide || WAITING.isEmpty() || event.level.getGameTime() % 20 != 0) return;
        for (Iterator<Map.Entry<Mob, Long>> it = WAITING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Mob, Long> entry = it.next();
            Mob mob = entry.getKey();
            if (mob.level() != event.level || entry.getValue() > event.level.getGameTime()) continue;
            it.remove();
            if (mob.isAlive() && !mob.isRemoved() && Roulette.battle(mob) == null) clean(mob);
        }
    }

    private static void clean(Mob mob) {
        if (TurretOwnership.isVisitor(mob)) {
            mob.discard();
        } else if (mob instanceof BribedEntity bribed) {
            bribed.leaveSoon();
        } else if (mob instanceof AbstractTurretEntity turret) {
            TurretPower.release(turret);
        } else if (Battlefield.isHero(mob)) {
            PlayerEffects.wake(mob);
            Looks.set(mob, Look.PLAIN);
        } else {
            FoePower.release(mob);
        }
    }
}
