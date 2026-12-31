package changmin.changmin_villager_turret.effect;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.event.entity.living.PotionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;

/**
 * ☠️ 이 모드의 독은 언데드(바닐라 좀비 등)에게도 통합니다.
 *
 * 바닐라 언데드는 독에 면역이라 터렛·벌·마법부여의 독이 아무 효과가 없었습니다.
 * 이 클래스의 apply()로 거는 동안에만 면역을 무시하므로, 바닐라 독 물약 등은 예전 그대로입니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class UndeadPoison {

    private UndeadPoison() {}

    /** apply() 실행 중인지 (서버 스레드에서만 사용) */
    private static boolean applying = false;

    /** 효과를 겁니다. 독이면 언데드 면역을 무시하고, 독과 위더는 누가 걸었는지 적어 둡니다. */
    public static boolean apply(LivingEntity target, MobEffectInstance effect, @Nullable Entity source) {
        if (target.level.isClientSide) return target.addEffect(effect, source);
        boolean added = effect.getEffect() == MobEffects.POISON ? addPoison(target, effect, source) : target.addEffect(effect, source);
        ToxinCredit.mark(target, effect.getEffect(), source);
        return added;
    }

    private static boolean addPoison(LivingEntity target, MobEffectInstance effect, @Nullable Entity source) {
        boolean prev = applying;
        applying = true;
        try {
            return target.addEffect(effect, source);
        } finally {
            applying = prev;
        }
    }

    @SubscribeEvent
    public static void onApplicable(PotionEvent.PotionApplicableEvent event) {
        if (applying && !event.getEntityLiving().level.isClientSide
                && event.getPotionEffect().getEffect() == MobEffects.POISON) {
            event.setResult(Event.Result.ALLOW);
        }
    }
}
