package changmin.changmin_villager_turret.moth;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 잠가루를 마신 적. 자는 동안 걷지도 때리지도 못합니다. 끝나는 시각은 몸에 적어 둡니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
final class MothSleep {

    private static final String UNTIL = "cvt_moth_sleep";

    private MothSleep() {}

    static boolean isAsleep(LivingEntity foe) {
        return foe.getPersistentData().getLong(UNTIL) > foe.level.getGameTime();
    }

    static void lull(LivingEntity foe, double seconds) {
        int ticks = (int) Math.round(seconds * 20.0D);
        if (Foes.isBoss(foe)) {
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 1));
            return;
        }
        foe.getPersistentData().putLong(UNTIL, Math.max(foe.getPersistentData().getLong(UNTIL), foe.level.getGameTime() + ticks));
    }

    @SubscribeEvent
    public static void onTick(LivingEvent.LivingUpdateEvent event) {
        LivingEntity foe = event.getEntityLiving();
        if (!(foe.level instanceof ServerLevel level) || !foe.getPersistentData().contains(UNTIL)) return;
        if (!isAsleep(foe)) {
            foe.getPersistentData().remove(UNTIL);
            return;
        }
        Foes.hold(foe);
        Vec3 speed = foe.getDeltaMovement();
        foe.setDeltaMovement(speed.x * 0.5D, speed.y, speed.z * 0.5D);
        if (foe.tickCount % 6 == 0) level.sendParticles(MothDust.SLEEPY.get(), foe.getX(), foe.getY() + foe.getBbHeight() + 0.2D, foe.getZ(), 2, 0.2D, 0.1D, 0.2D, 0.0D);
    }
}
