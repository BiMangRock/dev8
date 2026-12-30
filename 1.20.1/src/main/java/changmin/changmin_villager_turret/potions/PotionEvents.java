package changmin.changmin_villager_turret.potions;

import net.minecraft.tags.DamageTypeTags;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretEntity;
import changmin.changmin_villager_turret.potions.net.DoseSync;
import changmin.changmin_villager_turret.potions.net.PotionCue;
import changmin.changmin_villager_turret.potions.net.PotionsNetwork;
import changmin.changmin_villager_turret.roulette.effect.TurretPower;
import changmin.changmin_villager_turret.screens.wave.TurretStats;
import changmin.changmin_villager_turret.feature.turret.common.TurretTradeUtil;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** 물약 먹이기와, 물약이 듣는 동안의 효과 (서버) */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class PotionEvents {

    private static final UUID RANGE_ID = UUID.nameUUIDFromBytes("cvt_potion_range".getBytes(StandardCharsets.UTF_8));
    /** 꿀꺽꿀꺽 소리가 나는 때 (효과가 생기기 전 틱) */
    private static final int[] GULPS = {27, 21, 15};
    /** 심장이 뛰는 간격(틱). 그림의 1.15초와 같습니다. */
    private static final int BEAT = 23;
    private static final int LOOK_INTERVAL = 10;
    /** 준비 동작을 하느라 못 쓴 덤 시간은 이만큼까지 모아 둡니다. */
    private static final double MAX_SPARE = 60.0D;
    private static final int MAX_EXTRA_STEPS = 4;

    /** 재장전 물약으로 모인 덤 시간(틱) */
    private static final Map<AbstractTurretEntity, Double> SPARE = new WeakHashMap<>();

    private PotionEvents() {}

    // ───────────────────── 먹이기 ─────────────────────

    /** 터렛을 누르면 열리는 업그레이드 창보다 먼저 봅니다. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        ItemStack stack = event.getItemStack();
        if (!(stack.getItem() instanceof TurretPotionItem potion) || !TurretOwnership.isOwnable(event.getTarget())) return;
        LivingEntity turret = (LivingEntity) event.getTarget();
        Player player = event.getEntity();
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getLevel().isClientSide || !turret.isAlive() || TurretPotions.isDrinking(turret)) return;
        String refusal = !TurretPotions.canDrink(turret, potion.kind) ? "changmin_villager_turret.potion.unfit"
                : !TurretOwnership.canManage(player, turret) ? "changmin_villager_turret.potion.not_yours" : null;
        if (refusal != null) {
            player.displayClientMessage(TurretTradeUtil.tr(refusal).withStyle(ChatFormatting.RED), true);
            return;
        }
        TurretPotions.drink(turret, potion.kind);
        if (!player.getAbilities().instabuild) stack.shrink(1);
        player.displayClientMessage(TurretTradeUtil.tr("changmin_villager_turret.potion.given", turret.getType().getDescription(),
                potion.getDescription()).withStyle(ChatFormatting.GREEN), true);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        TurretPotions.Dose dose = TurretPotions.dose(event.getTarget());
        if (dose != null) PotionsNetwork.send(player, DoseSync.of(event.getTarget(), dose));
    }

    // ───────────────────── 매 틱 ─────────────────────

    @SubscribeEvent
    public static void onUpdate(LivingEvent.LivingTickEvent event) {
        LivingEntity turret = event.getEntity();
        if (turret.level().isClientSide || !(turret instanceof AbstractTurretEntity || turret instanceof AbstractResourceVillagerEntity)) return;
        TurretPotions.Dose dose = TurretPotions.dose(turret);
        if (dose == null) return;
        long age = turret.level().getGameTime() - dose.from();
        boolean over = turret.level().getGameTime() >= dose.until();
        if (age < 0) {
            for (int gulp : GULPS) if (age == -gulp) play(turret, SoundEvents.GENERIC_DRINK, 0.8F, 0.9F + turret.getRandom().nextFloat() * 0.2F);
        } else if (age == 0) {
            play(turret, startSound(dose.kind()), 0.7F, dose.kind() == PotionKind.POWER ? 0.8F : 1.2F);
        }
        if (over) TurretPotions.clear(turret);
        if (turret instanceof AbstractTurretEntity && turret.tickCount % LOOK_INTERVAL == 0 || over) stretch(turret);
        if (over || age < 0 || !turret.isAlive()) return;
        switch (dose.kind()) {
            case RELOAD -> hurry((AbstractTurretEntity) turret);
            case RANGE -> lookFar((AbstractTurretEntity) turret);
            case REGEN -> {
                if (age % BEAT == 0) turret.heal((float) (turret.getMaxHealth() * PotionsConfig.REGEN_HEAL.get()));
            }
            default -> {}
        }
    }

    private static void play(LivingEntity turret, SoundEvent sound, float volume, float pitch) {
        turret.level().playSound(null, turret.getX(), turret.getY(), turret.getZ(), sound, SoundSource.NEUTRAL, volume, pitch);
    }

    private static SoundEvent startSound(PotionKind kind) {
        return switch (kind) {
            case POWER -> SoundEvents.ANVIL_LAND;
            case RELOAD -> SoundEvents.CROSSBOW_LOADING_END;
            case RANGE -> SoundEvents.SPYGLASS_USE;
            case DEFENSE -> SoundEvents.ARMOR_EQUIP_IRON;
            case REGEN -> SoundEvents.AMETHYST_BLOCK_CHIME;
            case WISDOM -> SoundEvents.BOOK_PAGE_TURN;
        };
    }

    // ───────────────────── 재장전 ─────────────────────

    /**
     * 부르거나 도발하는 터렛은 쿨타임이 길어서, 마신 순간부터 남은 쿨타임이 빨리 줄도록 시간을 더 줍니다.
     * 쏘는 터렛은 {@link TurretPotions#cooldown}으로 쿨타임과 동작이 함께 짧아집니다.
     */
    private static void hurry(AbstractTurretEntity turret) {
        boolean slow = turret instanceof GolemTurretEntity || turret instanceof BeeSummonerTurretEntity || turret instanceof TankerTurretEntity;
        // 도발하는 시간까지 짧아지면 안 됩니다
        if (!slow || turret instanceof TankerTurretEntity tanker && tanker.getIsTaunting()) return;
        double spare = Math.min(MAX_SPARE, SPARE.getOrDefault(turret, 0.0D) + PotionsConfig.RELOAD_SPEED.get() - 1.0D);
        for (int i = 0; i < MAX_EXTRA_STEPS && spare >= 1.0D && !turret.getAnimator().isWindingUp(); i++, spare--) turret.aiStep();
        SPARE.put(turret, spare);
    }

    // ───────────────────── 사거리 ─────────────────────

    /** 표적을 찾는 거리도 사거리에 맞춥니다. 저장되지 않는 방식이라 물약이 끝나면 흔적이 남지 않습니다. */
    private static void stretch(LivingEntity turret) {
        AttributeInstance reach = turret.getAttribute(Attributes.FOLLOW_RANGE);
        if (reach == null) return;
        // 룰렛이 바꾼 거리는 룰렛 쪽에서 따로 더합니다
        double extra = TurretPotions.range(turret, 1.0D) / TurretPower.range(turret) - 1.0D;
        AttributeModifier old = reach.getModifier(RANGE_ID);
        if (Math.abs((old == null ? 0.0D : old.getAmount()) - extra) < 1.0E-6D) return;
        if (old != null) reach.removeModifier(old);
        if (extra > 0.0D) reach.addTransientModifier(new AttributeModifier(RANGE_ID, "cvt_potion_range", extra, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    /** 터렛의 표적 찾기는 처음 놓일 때의 거리로 굳어 있어서, 그보다 먼 적은 여기서 찾아 줍니다. */
    private static void lookFar(AbstractTurretEntity turret) {
        if (turret.tickCount % LOOK_INTERVAL != 0 || turret instanceof HealerTurretEntity || turret instanceof GolemTurretEntity || turret instanceof TankerTurretEntity) return;
        LivingEntity target = turret.getTarget();
        double range = turret.getAttributeValue(Attributes.FOLLOW_RANGE);
        if (target != null && target.isAlive() && turret.distanceToSqr(target) <= range * range) return;
        boolean throughWalls = turret instanceof VillagerTurretEntity villager && villager.getCanSeeThroughWalls() != 0;
        turret.setTarget(turret.level().getEntitiesOfClass(LivingEntity.class, turret.getBoundingBox().inflate(range),
                        foe -> foe.isAlive() && IZombieTribe.isZombieTribe(foe) && turret.distanceToSqr(foe) <= range * range
                                && (throughWalls || turret.hasLineOfSight(foe)))
                .stream().min(Comparator.comparingDouble(turret::distanceToSqr)).orElse(null));
    }

    // ───────────────────── 공격력, 방어 ─────────────────────

    // 다른 배수가 모두 붙은 뒤에 막아야 맞장구 그림과 피해가 맞습니다
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        Entity source = event.getSource().getEntity();
        AbstractTurretEntity turret = TurretStats.resolve(source);
        if (turret != null && turret != victim && TurretPotions.has(turret, PotionKind.POWER)) {
            event.setAmount((float) (event.getAmount() * PotionsConfig.POWER_DAMAGE.get()));
            PotionsNetwork.sendToWatchers(turret, PotionCue.at(turret, PotionCue.Type.HIT, victim.position().add(0.0D, victim.getBbHeight() * 0.6D, 0.0D)));
        }
        if (!event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) && TurretPotions.has(victim, PotionKind.DEFENSE)) {
            event.setAmount((float) (event.getAmount() * (1.0D - PotionsConfig.DEFENSE_BLOCK.get())));
            Entity direct = event.getSource().getDirectEntity();
            Vec3 from = direct != null ? direct.position() : event.getSource().getSourcePosition();
            if (from == null) return;
            PotionsNetwork.sendToWatchers(victim, PotionCue.at(victim, PotionCue.Type.BLOCK, from));
            play(victim, SoundEvents.SHIELD_BLOCK, 0.6F, 0.9F + victim.getRandom().nextFloat() * 0.2F);
            // 가까이서 때린 적은 방패가 밀쳐 냅니다
            if (direct == source && direct instanceof LivingEntity foe) foe.knockback(0.5D, victim.getX() - foe.getX(), victim.getZ() - foe.getZ());
        }
    }

    // ───────────────────── 그림에 알릴 순간 ─────────────────────

    @SubscribeEvent
    public static void onShot(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof Projectile shot) || !(shot.getOwner() instanceof AbstractTurretEntity turret)) return;
        TurretPotions.Dose dose = TurretPotions.dose(turret);
        if (dose == null || !TurretPotions.has(turret, dose.kind())) return;
        if (dose.kind() == PotionKind.POWER || dose.kind() == PotionKind.RELOAD || dose.kind() == PotionKind.RANGE) {
            PotionsNetwork.sendToWatchers(turret, PotionCue.shot(turret, shot));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (event.isCanceled() || victim.level().isClientSide) return;
        AbstractTurretEntity killer = TurretStats.resolve(event.getSource().getEntity());
        if (killer != null && TurretPotions.has(killer, PotionKind.WISDOM)) {
            PotionsNetwork.sendToWatchers(killer, PotionCue.at(killer, PotionCue.Type.KILL, victim.position()));
        }
    }
}
