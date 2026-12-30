package changmin.changmin_villager_turret.mounts;

import net.minecraft.tags.DamageTypeTags;
import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 호위무사가 영웅과 자기 몸을 막는 일 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class MountEvents {

    private MountEvents() {}

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        // 공격한 쪽이 있는 피해만 막습니다. 떨어지거나 불에 타는 피해는 그대로 받습니다.
        if (victim.level().isClientSide || attacker == null || event.getSource().is(DamageTypeTags.BYPASSES_ARMOR)) return;
        Vec3 from = attacker.position();
        if (victim instanceof MountedHero hero) {
            event.setAmount(hero.getEscort().shield(event.getAmount(), from));
        } else if (victim instanceof HeroGuardEntity guard && guard.tryBlock(from)) {
            event.setAmount(event.getAmount() * (1.0F - MountsConfig.GUARD_BLOCK.get().floatValue()));
        }
    }
}
