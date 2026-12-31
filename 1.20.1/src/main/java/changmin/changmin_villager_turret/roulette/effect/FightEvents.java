package changmin.changmin_villager_turret.roulette.effect;

import net.minecraft.tags.DamageTypeTags;
import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.combat.ShotKind;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Roulette;
import changmin.changmin_villager_turret.screens.wave.TurretStats;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingHealEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 때리고 맞고 낫고 쓰러지는 순간에 룰렛이 하는 일 (서버) */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class FightEvents {

    private static final String LEARNED = "Learned";
    /** 이만큼 맞으면 다 배웁니다. */
    private static final float LESSON = 800.0F;
    private static final double MOST_LEARNED = 0.5D;

    /** 빨라진 적의 덤 공격이 또 덤을 부르지 않게 합니다. */
    private static boolean extraHit;

    private FightEvents() {}

    private static boolean isUnit(Entity entity) {
        return entity instanceof AbstractTurretEntity || entity instanceof AbstractResourceVillagerEntity;
    }

    /** 공격의 갈래: 화살, 마법, 주먹 */
    private enum Way {
        ARROW, MAGIC, MELEE;

        static Way of(DamageSource source) {
            Entity direct = source.getDirectEntity();
            ShotKind kind = direct == null ? null : ShotKind.of(direct);
            if (kind != null) return kind == ShotKind.ARROW ? ARROW : MAGIC;
            if (direct instanceof AbstractArrow) return ARROW;
            return source.is(DamageTypeTags.WITCH_RESISTANT_TO) || source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_EXPLOSION) || direct instanceof Projectile ? MAGIC : MELEE;
        }
    }

    // ── 막기 ──

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onAttack(LivingAttackEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (victim.level().isClientSide || attacker == null || event.getAmount() <= 0.0F || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY) || victim.isDeadOrDying()) return;
        Battle battle = Roulette.battle(victim);
        if (battle == null) return;
        boolean foe = FoePower.isMet(victim);
        if (foe == !IAlly.isAllyEntity(attacker) || !foe && !(victim instanceof AbstractTurretEntity)) return;
        if (!FoePower.isTagged(victim)) return;
        CompoundTag tag = FoePower.tag(victim);
        int immune = tag.getInt("Immune");
        if (foe && immune != 0 && Way.of(event.getSource()) == (immune == 1 ? Way.ARROW : Way.MAGIC)) {
            event.setCanceled(true);
            if (victim.tickCount % 4 == 0) battle.level.sendParticles(ParticleTypes.ENCHANTED_HIT, victim.getX(), victim.getY() + 1.0D, victim.getZ(), 5, 0.3D, 0.4D, 0.3D, 0.05D);
            return;
        }
        // 맞은 직후의 무적 시간에는 어차피 다치지 않으므로 방어막을 아낍니다
        if (tag.getInt("Shield") <= 0 || victim.invulnerableTime > 10) return;
        event.setCanceled(true);
        int left = tag.getInt("Shield") - 1;
        tag.putInt("Shield", left);
        victim.invulnerableTime = 12;
        if (left == 0) Looks.badge(victim, foe ? Look.Badge.BARRIER : Look.Badge.GUARDED, false);
        battle.level.sendParticles(ParticleTypes.END_ROD, victim.getX(), victim.getY() + victim.getBbHeight() * 0.6D, victim.getZ(), 12, 0.4D, 0.5D, 0.4D, 0.04D);
        battle.sound(left == 0 ? SoundEvents.GLASS_BREAK : SoundEvents.SHIELD_BLOCK, victim.position(), 0.7F, 1.4F);
    }

    // ── 피해의 크기 ──

    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (victim.level().isClientSide || attacker == null || attacker == victim) return;
        Battle battle = Roulette.battle(victim);
        if (battle == null) return;
        if (FoePower.isMet(attacker)) event.setAmount((float) (event.getAmount() * FoePower.damage(battle, attacker)));
        if (FoePower.isMet(victim) && victim instanceof Mob foe) {
            event.setAmount((float) (event.getAmount() * toFoe(battle, foe, event.getSource())));
        } else if (isUnit(victim)) {
            double less = battle.deal().reversed(Fx.FOE_ARMOR, 0.1D, 0.2D, 0.3D) + battle.deal().reversed(Fx.UNMOVED, 0.05D, 0.1D, 0.15D);
            event.setAmount((float) (event.getAmount() * (1.0D - Math.min(0.6D, less))));
        }
    }

    private static double toFoe(Battle battle, Mob foe, DamageSource source) {
        Entity attacker = source.getEntity();
        double amount = 1.0D;
        if (source.getDirectEntity() instanceof Projectile shot && battle.has(Fx.SHIELD_WALL)) amount *= FoeTricks.blocked(battle, foe, shot.getOwner() == null ? shot.position() : shot.getOwner().position());
        if (FoeTricks.isCursed(battle, foe)) amount *= 0.6D;
        amount *= 1.0D + 0.25D * battle.times(Fx.DEVIL_SCALE) * FoePower.stars(foe);
        if (battle.has(Fx.LEARNING_FOES)) amount *= 1.0D - learned(battle, Way.of(source));
        if (attacker instanceof Player && battle.has(Fx.COTTON_BAT)) amount *= 0.35D;
        if (attacker instanceof LivingEntity hero && Battlefield.isHero(hero) && battle.has(Fx.HERO_DAY)) amount *= 2.0D;
        AbstractTurretEntity turret = TurretStats.resolve(attacker);
        if (turret == null) return amount;
        amount *= TurretPower.damage(battle, turret);
        if (battle.chance(TurretPower.critical(battle))) {
            amount *= 2.0D;
            battle.level.sendParticles(ParticleTypes.CRIT, foe.getX(), foe.getY() + foe.getBbHeight() * 0.7D, foe.getZ(), 12, 0.3D, 0.3D, 0.3D, 0.35D);
            battle.sound(SoundEvents.PLAYER_ATTACK_CRIT, foe.position(), 0.6F, 1.1F);
        }
        return amount;
    }

    /** 가장 많이 맞은 갈래의 공격에만 익숙해집니다. */
    private static double learned(Battle battle, Way way) {
        CompoundTag learned = battle.live.notes.getCompound(LEARNED);
        float mine = learned.getFloat(way.name());
        for (Way other : Way.values()) if (other != way && learned.getFloat(other.name()) >= mine) return 0.0D;
        return MOST_LEARNED * Math.min(1.0F, mine / LESSON);
    }

    // ── 다친 뒤 ──

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDamage(LivingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (victim.level().isClientSide || event.getAmount() <= 0.0F) return;
        Battle battle = Roulette.battle(victim);
        if (battle == null) return;
        float amount = Math.min(event.getAmount(), victim.getHealth());
        if (isUnit(victim)) {
            if (battle.has(Fx.TANGLED_FATE) && !battle.live.notes.getBoolean("Sharing")) TurretTroubles.share(battle, victim, amount);
            if (attacker instanceof Mob foe && FoePower.isMet(foe)) hitBy(battle, victim, foe, event.getSource(), amount);
            return;
        }
        if (!(victim instanceof Mob foe) || !FoePower.isMet(foe) || attacker == null) return;
        if (battle.has(Fx.LEARNING_FOES)) {
            CompoundTag learned = battle.live.notes.getCompound(LEARNED);
            String way = Way.of(event.getSource()).name();
            learned.putFloat(way, learned.getFloat(way) + amount);
            battle.live.notes.put(LEARNED, learned);
        }
        FoeTricks.onHurt(battle, foe, attacker, event.getSource().getDirectEntity());
        AbstractTurretEntity turret = TurretStats.resolve(attacker);
        if (turret == null) return;
        TurretPower.splash(battle, turret, foe, amount);
        TurretPower.spearBack(battle, turret, foe, event.getSource().getDirectEntity(), amount);
    }

    private static void hitBy(Battle battle, LivingEntity unit, Mob foe, DamageSource source, float amount) {
        if (battle.has(Fx.BLOOD_THIRST)) {
            foe.heal(amount);
            battle.level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, foe.getX(), foe.getY() + foe.getBbHeight() + 0.2D, foe.getZ(), 2, 0.2D, 0.1D, 0.2D, 0.0D);
        }
        double quick = battle.sum(Fx.QUICK_FOES, 0.15D, 0.3D, 0.6D) + 0.15D * battle.times(Fx.YAREU);
        if (extraHit || source.getDirectEntity() != foe || !battle.chance(quick)) return;
        battle.scenery.later(0.55D, () -> {
            if (!foe.isAlive() || !unit.isAlive() || foe.distanceToSqr(unit) > 16.0D || Foes.isHeld(foe)) return;
            extraHit = true;
            foe.swing(InteractionHand.MAIN_HAND);
            foe.doHurtTarget(unit);
            extraHit = false;
        });
    }

    /** 에메랄드 증가: 적이 떨어뜨리는 것도 늘어납니다. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDrops(LivingDropsEvent event) {
        LivingEntity dead = event.getEntity();
        Battle battle = dead.level().isClientSide || !FoePower.isMet(dead) ? null : Roulette.battle(dead);
        if (battle == null || !battle.has(Fx.MORE_EMERALDS)) return;
        event.getDrops().stream().filter(item -> item.getItem().is(Items.EMERALD)).forEach(item -> item.setItem(Rules.more(dead, battle.live, item.getItem())));
    }

    /** 비싼 고기: 도장을 찍은 사람이 이번에 모은 썩은 고기를 셉니다. */
    @SubscribeEvent
    public static void onPickup(PlayerEvent.ItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !event.getStack().is(Items.ROTTEN_FLESH)) return;
        Battle battle = Roulette.battle(player);
        if (battle != null && battle.live.signer() == player) battle.live.add("Meat", event.getStack().getCount());
    }

    // ── 낫기 ──

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onHeal(LivingHealEvent event) {
        LivingEntity unit = event.getEntity();
        if (unit.level().isClientSide || !isUnit(unit)) return;
        Battle battle = Roulette.battle(unit);
        if (battle == null) return;
        if (battle.has(Fx.CUT_HEALING)) {
            event.setCanceled(true);
            return;
        }
        double more = 1.0D + battle.sum(Fx.MORE_HEALING, 0.25D, 0.5D, 1.0D);
        if (battle.has(Fx.DRY_HEARTS)) more *= Math.pow(0.5D, battle.times(Fx.DRY_HEARTS));
        event.setAmount((float) (event.getAmount() * more));
    }

    // ── 쓰러지기 ──

    /** 다시 일어나는 것들. 다이아 심장보다 나중에 봅니다. */
    @SubscribeEvent
    public static void onDying(LivingDeathEvent event) {
        LivingEntity dying = event.getEntity();
        if (dying.level().isClientSide || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Battle battle = Roulette.battle(dying);
        if (battle == null) return;
        boolean up = dying instanceof ServerPlayer player ? battle.has(Fx.SECOND_HEART) && PlayerEffects.standUp(battle, player)
                : dying instanceof AbstractTurretEntity turret ? battle.has(Fx.ENDURE_STAMP) && TurretPower.endure(battle, turret)
                : dying instanceof Mob foe && FoePower.isMet(foe) && FoeTricks.standUp(battle, foe);
        if (up) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide) return;
        Battle battle = Roulette.battle(dead);
        if (battle == null) return;
        if (dead instanceof ServerPlayer player) {
            PlayerEffects.onFall(battle, player);
        } else if (dead instanceof AbstractTurretEntity turret) {
            TurretPower.onFall(battle, turret);
        } else if (dead instanceof Mob foe && FoePower.isMet(foe)) {
            battle.live.add("Kills", 1);
            battle.live.add("StarsTaken", FoePower.stars(foe));
            if (Foes.isBoss(foe)) battle.live.notes.putBoolean("BossDown", true);
            Timeline.onKill(battle);
            FoeTricks.onDeath(battle, foe);
            FoeWeakness.onDeath(battle, foe);
            AbstractTurretEntity turret = TurretStats.resolve(event.getSource().getEntity());
            if (turret != null) TurretPower.onKill(battle, turret);
        }
    }
}
