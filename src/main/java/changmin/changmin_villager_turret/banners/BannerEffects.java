package changmin.changmin_villager_turret.banners;

import changmin.changmin_villager_turret.api.BannerPower;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.screens.wave.TurretStats;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/** 경험치, 용맹, 수호, 도전 배너가 하는 일. 할인, 행운, 도전의 보상은 {@link BannerPower}를 읽는 쪽이 적용합니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class BannerEffects {

    private static final UUID GUARD_ID = UUID.nameUUIDFromBytes("cvt_banner_guard".getBytes());
    private static final UUID DARE_ID = UUID.nameUUIDFromBytes("cvt_banner_dare".getBytes());
    private static final String XP_LEFT = "cvt_banners_xp";
    /** 적이 처음 나타날 때 정해지는 도전 배너의 세기. 다시 불러와도 또 세지지 않도록 0도 적습니다. */
    private static final String DARE = "cvt_banners_dare";
    private static final int GUARD_INTERVAL = 20;

    private BannerEffects() {}

    // ── 경험치 ──

    /** 터렛이 얻는 경험치에 배너 몫을 더합니다. 1이 안 되는 몫은 모아 두었다가 줍니다. */
    public static int xp(AbstractTurretEntity turret, int amount) {
        if (amount <= 0 || turret.level.isClientSide) return amount;
        amount = changmin.changmin_villager_turret.potions.TurretPotions.xp(turret, amount);
        double share = Banners.share(turret.level, turret.position(), BannerKind.XP);
        if (share <= 0.0D) return amount;
        CompoundTag data = turret.getPersistentData();
        double extra = data.getDouble(XP_LEFT) + amount * share;
        int whole = (int) extra;
        data.putDouble(XP_LEFT, extra - whole);
        return amount + whole;
    }

    // ── 용맹, 도전: 피해 ──

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntityLiving();
        Entity source = event.getSource().getEntity();
        if (source == null || victim.level.isClientSide) return;
        AbstractTurretEntity turret = TurretStats.resolve(source);
        if (turret != null) {
            double share = Banners.share(turret.level, turret.position(), BannerKind.VALOR);
            if (share > 0.0D) event.setAmount((float) (event.getAmount() * (1.0D + share)));
        } else if (Foes.isAlly(victim)) {
            double share = source.getPersistentData().getDouble(DARE);
            if (share > 0.0D) event.setAmount((float) (event.getAmount() * (1.0D + share)));
        }
    }

    // ── 수호, 도전: 체력 ──

    @SubscribeEvent
    public static void onUpdate(LivingEvent.LivingUpdateEvent event) {
        LivingEntity unit = event.getEntityLiving();
        if (unit.level.isClientSide || (unit.tickCount + unit.getId()) % GUARD_INTERVAL != 0) return;
        if (unit instanceof AbstractTurretEntity || unit instanceof AbstractResourceVillagerEntity) {
            strengthen(unit, GUARD_ID, Banners.share(unit.level, unit.position(), BannerKind.GUARD));
        }
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinWorldEvent event) {
        if (event.getWorld().isClientSide || !(event.getEntity() instanceof LivingEntity foe) || !Foes.isEnemy(foe)) return;
        CompoundTag data = foe.getPersistentData();
        if (data.contains(DARE)) return;
        double share = Banners.share(event.getWorld(), foe.position(), BannerKind.DARE);
        data.putDouble(DARE, share);
        strengthen(foe, DARE_ID, share);
    }

    /** 최대 체력을 share만큼 늘립니다. 남은 체력의 비율은 그대로라 꽂았다 뽑아도 공짜로 회복되지 않습니다. */
    private static void strengthen(LivingEntity unit, UUID id, double share) {
        AttributeInstance health = unit.getAttribute(Attributes.MAX_HEALTH);
        if (health == null || !unit.isAlive()) return;
        AttributeModifier old = health.getModifier(id);
        if (Math.abs((old == null ? 0.0D : old.getAmount()) - share) < 1.0E-6D) return;
        float ratio = unit.getHealth() / unit.getMaxHealth();
        if (old != null) health.removeModifier(id);
        // 저장되는 방식으로 넣어야 다시 접속할 때 늘어난 체력이 잘리지 않습니다
        if (share > 0.0D) health.addPermanentModifier(new AttributeModifier(id, "cvt_banner", share, AttributeModifier.Operation.MULTIPLY_TOTAL));
        unit.setHealth(ratio * unit.getMaxHealth());
    }
}
