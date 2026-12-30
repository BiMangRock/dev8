package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.ally.IAlly;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.combat.carry.CarryMode;
import changmin.changmin_villager_turret.dawn.DawnNoon;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.SummonedBeeEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.golem.GolemTurretEntity;
import changmin.changmin_villager_turret.feature.turret.golem.GuardianIronGolem;
import changmin.changmin_villager_turret.feature.turret.golem.GuardianSnowGolem;
import changmin.changmin_villager_turret.feature.turret.golem.IronGolemTurretEntity;
import changmin.changmin_villager_turret.feature.turret.golem.SnowGolemTurretEntity;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardEntity;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaOrbEntity;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TurretTridentEntity;
import changmin.changmin_villager_turret.feature.turret.villager_turret.TurretArrow;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.rewards.FallenTurrets;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.Roulette;
import changmin.changmin_villager_turret.zombieTribe.IZombieTribe;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

/** 터렛이 강해지는 것들과, 터렛마다 하나씩 있는 특별한 힘 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class TurretPower {

    private static final int INTERVAL = 10;
    /** "몇 칸 더"를 비율로 바꿀 때의 기준 사거리 */
    private static final double USUAL_RANGE = 20.0D;
    private static final int AWAKE_TICKS = 400;
    private static final int REVENGE_TICKS = 200;
    private static final double PAL_REACH = 8.0D;
    private static final double MAX_SPARE = 60.0D;
    private static final int MAX_EXTRA_STEPS = 4;
    private static final double AIM_REACH = 10.0D;
    private static final int QUEEN_LIFE = 1200;
    private static final String TWIN_SHOT = "cvt_roulette_twin_shot";
    private static final String CARRIED = "cvt_roulette_carry";

    private static final UUID HEALTH_ID = UUID.nameUUIDFromBytes("cvt_roulette_turret_health".getBytes());
    private static final UUID RANGE_ID = UUID.nameUUIDFromBytes("cvt_roulette_turret_range".getBytes());
    private static final UUID GIANT_ID = UUID.nameUUIDFromBytes("cvt_roulette_giant".getBytes());

    /** 재장전이 빨라져 모인 덤 시간(틱) */
    private static final Map<AbstractTurretEntity, Double> SPARE = new WeakHashMap<>();
    /** 날아가는 동안 손볼 투사체 */
    private static final Set<Projectile> SHOTS = Collections.newSetFromMap(new WeakHashMap<>());

    private TurretPower() {}

    // ── 다른 묶음이 묻는 값. 서버와 화면 어디서나 부를 수 있습니다. ──

    /** 쏘는 터렛의 재장전 시간 */
    public static int cooldown(Entity turret, int ticks) {
        double speed = speed(turret);
        return speed == 1.0D ? ticks : Math.max(1, (int) Math.round(ticks / speed));
    }

    /** 부르거나 도발하는 터렛은 빨라지는 것을 {@link #hurry}가 하므로 느려지는 것만 봅니다. */
    public static int slowed(Entity turret, int ticks) {
        double speed = speed(turret);
        return speed >= 1.0D ? ticks : (int) Math.round(ticks / speed);
    }

    private static double speed(Entity turret) {
        Live live = Live.near(turret);
        double noon = DawnNoon.speed(turret);
        if (live == null) return noon;
        double speed = 1.0D + live.deal().sum(Fx.TURRET_SPEED, 0.15D, 0.3D, 0.6D)
                + live.deal().reversed(Fx.FAST_FOES, 0.15D, 0.3D, 0.5D) + live.deal().reversed(Fx.QUICK_FOES, 0.15D, 0.3D, 0.6D);
        if (live.has(Fx.HEAVY_HANDS)) speed *= Math.pow(0.83D, live.deal().times(Fx.HEAVY_HANDS));
        if (live.has(Fx.WIDE_AWAKE) && live.age() < AWAKE_TICKS) speed *= 2.2D;
        if (live.count("Revenge") > live.age()) speed *= 1.4D;
        return speed * noon;
    }

    /** 사거리의 배수 */
    public static double range(Entity turret) {
        Live live = Live.near(turret);
        if (live == null) return 1.0D;
        double range = 1.0D + live.deal().sum(Fx.TURRET_RANGE, 2.0D, 4.0D, 8.0D) / USUAL_RANGE;
        return live.has(Fx.SHORT_ARMS) ? range * Math.pow(0.85D, live.deal().times(Fx.SHORT_ARMS)) : range;
    }

    /** 터렛이 얻는 경험치. 이지에서만 싸우는 동안 늘어납니다. */
    public static int xp(Entity turret, int amount) {
        Live live = Live.near(turret);
        return live == null || live.deal().hard() ? amount : (int) Math.round(amount * (1.0D + live.deal().sum(Fx.MORE_XP, 0.3D, 1.0D, 2.0D)));
    }

    public static boolean isCarried(Entity turret) {
        return turret.getPersistentData().getBoolean(CARRIED);
    }

    // ── 시작과 끝 ──

    static void start(Battle battle) {
        List<AbstractTurretEntity> turrets = battle.turrets();
        int shield = (int) battle.sum(Fx.TURRET_SHIELD, 1.0D, 3.0D, 5.0D) + (int) battle.deal().reversed(Fx.FOE_SHIELD, 1.0D, 2.0D, 3.0D);
        for (AbstractTurretEntity turret : turrets) {
            if (shield > 0) {
                FoePower.tag(turret).putInt("Shield", shield);
                Looks.badge(turret, Look.Badge.GUARDED, true);
            }
            if (battle.has(Fx.ALL_CARRY) && !CarryMode.isOn(turret)) {
                turret.getPersistentData().putBoolean(CARRIED, true);
                CarryMode.setOn(turret, true);
            }
        }
        if (battle.has(Fx.GIANT_TURRET)) {
            AbstractTurretEntity turret = battle.any(turrets.stream().filter(AbstractTurretEntity::hasLevelLooks).toList());
            if (turret != null) {
                FoePower.tag(turret).putBoolean("Giant", true);
                Looks.scale(turret, 1.7D);
                Looks.badge(turret, Look.Badge.GIANT, true);
            }
        }
        if (battle.has(Fx.YOUNGEST_REVOLT)) {
            int top = turrets.stream().mapToInt(AbstractTurretEntity::getTurretLevel).max().orElse(0);
            turrets.stream().min(Comparator.comparingInt(AbstractTurretEntity::getTurretLevel)).ifPresent(turret -> {
                FoePower.tag(turret).putDouble("Revolt", 1.25D + 0.1D * (top - turret.getTurretLevel()));
                Looks.badge(turret, Look.Badge.YOUNGEST, true);
            });
        }
        if (battle.has(Fx.BEST_PALS)) pair(battle, turrets);
        if (battle.has(Fx.SNOWMAN_ARMY)) turrets.stream().filter(SnowGolemTurretEntity.class::isInstance).forEach(turret -> snowmen(battle, (SnowGolemTurretEntity) turret));
    }

    /** 가장 가까이 선 둘 */
    private static void pair(Battle battle, List<AbstractTurretEntity> turrets) {
        double best = PAL_REACH * PAL_REACH;
        AbstractTurretEntity a = null;
        AbstractTurretEntity b = null;
        for (AbstractTurretEntity one : turrets) {
            for (AbstractTurretEntity two : turrets) {
                if (one.getId() >= two.getId() || one.distanceToSqr(two) > best) continue;
                best = one.distanceToSqr(two);
                a = one;
                b = two;
            }
        }
        if (a == null) return;
        for (AbstractTurretEntity pal : List.of(a, b)) {
            FoePower.tag(pal).putBoolean("Pal", true);
            Looks.badge(pal, Look.Badge.PAL, true);
        }
    }

    /** 늘어난 체력은 저장되므로, 계약이 사라진 뒤에도 남아 있을 수 있습니다. */
    static boolean isTouched(AbstractTurretEntity turret) {
        return turret.getAttribute(Attributes.MAX_HEALTH).getModifier(HEALTH_ID) != null || isCarried(turret);
    }

    static void release(AbstractTurretEntity turret) {
        FoePower.health(turret, HEALTH_ID, 0.0D);
        FoePower.modify(turret, Attributes.FOLLOW_RANGE, RANGE_ID, 0.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        if (isCarried(turret)) {
            CarryMode.setOn(turret, false);
            turret.getPersistentData().remove(CARRIED);
        }
        FoePower.forget(turret);
        Looks.set(turret, Look.PLAIN);
        SPARE.remove(turret);
    }

    // ── 매 틱 ──

    static void tick(Battle battle) {
        List<AbstractTurretEntity> turrets = battle.turrets();
        double health = Math.max(-0.8D, battle.sum(Fx.TURRET_HEALTH, 0.2D, 0.5D, 1.0D) - 0.3D * battle.times(Fx.GLASS_TURRETS)
                + battle.deal().reversed(Fx.TOUGH_FOES, 0.2D, 0.5D, 1.0D) + battle.deal().reversed(Fx.BIG_FOES, 0.2D, 0.4D, 0.8D));
        for (AbstractTurretEntity turret : turrets) {
            if (battle.age() % INTERVAL == 0) {
                FoePower.health(turret, HEALTH_ID, health);
                FoePower.modify(turret, Attributes.FOLLOW_RANGE, RANGE_ID, range(turret) - 1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
                if (range(turret) > 1.0D) lookFar(turret);
            }
            if (!TurretTroubles.isResting(turret)) hurry(turret);
            if (turret instanceof LightningWizardEntity wizard && battle.has(Fx.RESTLESS_STORM) && wizard.getUltActiveTime() <= 0 && wizard.getUltCooldown() > 1) {
                wizard.setUltCooldown(Math.max(1, wizard.getUltCooldown() - battle.times(Fx.RESTLESS_STORM)));
            }
            if (turret instanceof TankerTurretEntity tanker && battle.has(Fx.WAR_HORN) && tanker.getIsTaunting() && battle.age() % 20 == 0) horn(battle, tanker);
            if (turret instanceof BeeSummonerTurretEntity summoner && battle.has(Fx.QUEEN_BEE) && battle.every(Fx.QUEEN_BEE, QUEEN_LIFE / 20.0D)) queenBee(battle, summoner);
            if (turret instanceof IronGolemTurretEntity golems && battle.has(Fx.GIANT_GOLEM) && battle.age() % 20 == 0) giantGolem(battle, golems);
        }
        if (battle.age() == 40 && battle.has(Fx.QUEEN_BEE)) turrets.stream().filter(BeeSummonerTurretEntity.class::isInstance).forEach(turret -> queenBee(battle, (BeeSummonerTurretEntity) turret));
        steer(battle);
    }

    /** 부르거나 도발하는 터렛에게는 시간을 더 줍니다. (재장전 물약과 같은 방식) */
    private static void hurry(AbstractTurretEntity turret) {
        boolean slow = turret instanceof GolemTurretEntity || turret instanceof BeeSummonerTurretEntity || turret instanceof TankerTurretEntity;
        if (!slow || turret instanceof TankerTurretEntity tanker && tanker.getIsTaunting()) return;
        double extra = speed(turret) - 1.0D;
        if (extra <= 0.0D) return;
        double spare = Math.min(MAX_SPARE, SPARE.getOrDefault(turret, 0.0D) + extra);
        for (int i = 0; i < MAX_EXTRA_STEPS && spare >= 1.0D && !turret.getAnimator().isWindingUp(); i++, spare--) turret.aiStep();
        SPARE.put(turret, spare);
    }

    /** 터렛의 표적 찾기는 처음 놓일 때의 거리로 굳어 있어서, 그보다 먼 적은 여기서 찾아 줍니다. */
    private static void lookFar(AbstractTurretEntity turret) {
        if (turret instanceof HealerTurretEntity || turret instanceof GolemTurretEntity || turret instanceof TankerTurretEntity || TurretTroubles.isResting(turret)) return;
        LivingEntity target = turret.getTarget();
        if (target != null && target.isAlive()) return;
        double range = turret.getAttributeValue(Attributes.FOLLOW_RANGE);
        boolean throughWalls = turret instanceof VillagerTurretEntity villager && villager.getCanSeeThroughWalls() != 0;
        turret.setTarget(Battle.nearest(turret.level().getEntitiesOfClass(LivingEntity.class, turret.getBoundingBox().inflate(range),
                foe -> foe.isAlive() && IZombieTribe.isZombieTribe(foe) && turret.distanceToSqr(foe) <= range * range && (throughWalls || turret.hasLineOfSight(foe))), turret.position()));
    }

    /** 도발에 끌려온 적끼리 부딪힙니다. */
    private static void horn(Battle battle, TankerTurretEntity tanker) {
        List<LivingEntity> near = Foes.around(battle.level, tanker.position(), 4.0D, 3.0D, true);
        if (near.size() < 2) return;
        for (LivingEntity foe : near) {
            LivingEntity other = Battle.nearest(near.stream().filter(mob -> mob != foe).toList(), foe.position());
            Foes.hurt(foe, tanker, tanker, 2.0D * battle.times(Fx.WAR_HORN));
            foe.knockback(0.35D, foe.getX() - other.getX(), foe.getZ() - other.getZ());
            battle.level.sendParticles(ParticleTypes.CRIT, foe.getX(), foe.getY() + 1.2D, foe.getZ(), 5, 0.2D, 0.2D, 0.2D, 0.1D);
        }
        battle.sound(SoundEvents.RAID_HORN.value(), tanker.position(), 8.0F, 1.4F);
    }

    // ── 부르는 것들 ──

    private static void queenBee(Battle battle, BeeSummonerTurretEntity summoner) {
        for (int i = 0; i < 5; i++) {
            SummonedBeeEntity bee = ModEntityTypes.SUMMONED_BEE.get().create(battle.level);
            if (bee == null) return;
            boolean queen = i == 0;
            bee.setParentTurret(summoner);
            bee.getAttribute(Attributes.MAX_HEALTH).setBaseValue(queen ? 60.0D : 12.0D);
            bee.setHealth(bee.getMaxHealth());
            bee.setRemainingLife(QUEEN_LIFE);
            bee.setAttackDamage((2.0F + summoner.getBeeDamageLevel() * 1.5F) * (queen ? 4.0F : 1.0F));
            bee.setSearchRange(20.0D + summoner.getRangeLevel() * 4.0D);
            if (queen) bee.setPoisonLevel(2);
            bee.moveTo(summoner.getX() + (i - 2) * 0.5D, summoner.getY() + 1.8D, summoner.getZ(), summoner.getYRot(), 0.0F);
            battle.level.addFreshEntity(bee);
            if (queen) Looks.scale(bee, 2.6D);
        }
        battle.sound(SoundEvents.BEEHIVE_EXIT, summoner.position(), 2.0F, 0.6F);
    }

    private static void snowmen(Battle battle, SnowGolemTurretEntity turret) {
        for (int i = 0; i < 2 * battle.times(Fx.SNOWMAN_ARMY); i++) {
            GuardianSnowGolem golem = ModEntityTypes.GUARDIAN_SNOW_GOLEM.get().create(battle.level);
            if (golem == null) return;
            Vec3 at = turret.position().add(Vec3.directionFromRotation(0.0F, turret.yBodyRot + 90.0F * i + 45.0F).scale(2.0D));
            golem.moveTo(at.x, at.y, at.z, turret.yBodyRot, 0.0F);
            golem.getPersistentData().putUUID(GolemTurretEntity.KEY_OWNER, turret.getUUID());
            golem.applyStats(turret.buildStats());
            golem.setHealth(golem.getMaxHealth());
            FoePower.tag(golem).putBoolean("Extra", true);
            battle.level.addFreshEntity(golem);
            battle.level.sendParticles(ParticleTypes.SNOWFLAKE, at.x, at.y + 0.8D, at.z, 20, 0.4D, 0.6D, 0.4D, 0.05D);
        }
    }

    private static void giantGolem(Battle battle, IronGolemTurretEntity turret) {
        List<Mob> golems = turret.guardians(battle.level);
        if (golems.isEmpty() || golems.stream().anyMatch(golem -> Looks.of(golem).scale() > 1.0F)) return;
        if (!(golems.get(0) instanceof GuardianIronGolem golem)) return;
        FoePower.tag(golem).putBoolean("Giant", true);
        FoePower.health(golem, GIANT_ID, 1.0D);
        FoePower.modify(golem, Attributes.ATTACK_DAMAGE, GIANT_ID, 1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        golem.setHealth(golem.getMaxHealth());
        Looks.scale(golem, 1.9D);
        battle.sound(SoundEvents.IRON_GOLEM_REPAIR, golem.position(), 1.5F, 0.5F);
    }

    /** 웨이브 동안만 있는 골렘과 벌을 거둡니다. */
    static void dismiss(Battle battle) {
        for (Mob helper : battle.level.getEntitiesOfClass(Mob.class, battle.villager.getBoundingBox().inflate(Live.RANGE * 1.5D),
                mob -> mob instanceof GuardianSnowGolem || mob instanceof GuardianIronGolem || mob instanceof SummonedBeeEntity)) {
            if (FoePower.is(helper, "Extra")) {
                battle.level.sendParticles(ParticleTypes.POOF, helper.getX(), helper.getY() + 0.8D, helper.getZ(), 12, 0.3D, 0.5D, 0.3D, 0.02D);
                helper.discard();
            } else if (FoePower.is(helper, "Giant")) {
                FoePower.health(helper, GIANT_ID, 0.0D);
                FoePower.modify(helper, Attributes.ATTACK_DAMAGE, GIANT_ID, 0.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
                Looks.set(helper, Look.PLAIN);
            }
            FoePower.forget(helper);
        }
    }

    // ── 투사체 ──

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onShot(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || event.loadedFromDisk() || !(event.getEntity() instanceof Projectile shot) || shot.getPersistentData().getBoolean(TWIN_SHOT)) return;
        if (!(shot.getOwner() instanceof LivingEntity owner) || !(owner instanceof IAlly)) return;
        Battle battle = Roulette.battle(owner);
        if (battle == null) return;
        if (battle.has(Fx.HUNTER_SENSE) && shot instanceof TurretArrow || battle.has(Fx.FIRM_CORE) && shot instanceof PlasmaOrbEntity) SHOTS.add(shot);
        if (battle.has(Fx.ONE_MORE_SHOT)) battle.scenery.later(0.1D, () -> repeat(battle, shot, owner));
    }

    /** 똑같은 것을 살짝 비껴서 하나 더 쏩니다. */
    private static void repeat(Battle battle, Projectile shot, LivingEntity owner) {
        if (!(shot.getType().create(battle.level) instanceof Projectile twin)) return;
        CompoundTag data = shot.saveWithoutId(new CompoundTag());
        data.remove("UUID");
        twin.load(data);
        twin.setOwner(owner);
        twin.getPersistentData().putBoolean(TWIN_SHOT, true);
        twin.setPos(owner.getX(), owner.getEyeY() - 0.1D, owner.getZ());
        LivingEntity target = owner instanceof Mob mob ? mob.getTarget() : null;
        Vec3 motion = shot.getDeltaMovement();
        if (shot.isRemoved() || motion.lengthSqr() < 0.01D) {
            if (target == null) return;
            motion = target.getEyePosition().subtract(twin.position()).normalize().scale(1.6D);
        }
        twin.setDeltaMovement(motion.yRot((battle.random.nextBoolean() ? 1 : -1) * 0.06F));
        battle.level.addFreshEntity(twin);
        if (battle.has(Fx.HUNTER_SENSE) && twin instanceof TurretArrow || battle.has(Fx.FIRM_CORE) && twin instanceof PlasmaOrbEntity) SHOTS.add(twin);
    }

    private static void steer(Battle battle) {
        if (SHOTS.isEmpty()) return;
        SHOTS.removeIf(shot -> shot.isRemoved() || shot.tickCount > 200);
        for (Projectile shot : List.copyOf(SHOTS)) {
            if (shot.level() != battle.level) continue;
            if (shot instanceof PlasmaOrbEntity) {
                for (LivingEntity foe : Foes.around(battle.level, shot.position().add(0.0D, -1.0D, 0.0D), 4.0D, 4.0D, true)) {
                    if (Foes.isBoss(foe)) continue;
                    Vec3 pull = shot.position().subtract(foe.position()).normalize().scale(0.16D);
                    foe.setDeltaMovement(foe.getDeltaMovement().scale(0.7D).add(pull.x, Math.max(0.0D, pull.y * 0.4D), pull.z));
                    foe.hasImpulse = true;
                }
                continue;
            }
            Vec3 motion = shot.getDeltaMovement();
            double speed = motion.length();
            if (speed < 0.3D) continue;
            Vec3 way = motion.scale(1.0D / speed);
            LivingEntity target = Battle.nearest(battle.level.getEntitiesOfClass(LivingEntity.class, shot.getBoundingBox().inflate(AIM_REACH), foe -> {
                Vec3 to = foe.getBoundingBox().getCenter().subtract(shot.position());
                return Foes.isEnemy(foe) && to.normalize().dot(way) > 0.6D;
            }), shot.position());
            if (target == null) continue;
            Vec3 to = target.getBoundingBox().getCenter().subtract(shot.position()).normalize();
            shot.setDeltaMovement(way.scale(0.8D).add(to.scale(0.2D)).normalize().scale(speed));
            shot.hasImpulse = true;
        }
    }

    // ── 싸우는 순간 ──

    /** 터렛이 주는 피해의 배수 */
    static double damage(Battle battle, AbstractTurretEntity turret) {
        CompoundTag tag = FoePower.tag(turret);
        double power = 1.0D + battle.sum(Fx.TURRET_POWER, 0.15D, 0.3D, 0.6D) + battle.deal().reversed(Fx.STRONG_FOES, 0.15D, 0.3D, 0.6D)
                + battle.deal().reversed(Fx.STAR_START, 0.1D, 0.2D, 0.3D);
        if (tag.getBoolean("Giant")) power *= 1.5D;
        if (tag.contains("Revolt")) power *= tag.getDouble("Revolt");
        if (tag.getBoolean("Pal")) power *= 1.25D;
        if (battle.live.count("Revenge") > battle.age()) power *= 1.4D;
        return power;
    }

    static double critical(Battle battle) {
        return Math.min(0.9D, battle.sum(Fx.CRITICAL, 0.1D, 0.2D, 0.35D));
    }

    /** 거인 터렛의 공격은 옆으로 퍼집니다. */
    static void splash(Battle battle, AbstractTurretEntity turret, LivingEntity victim, float amount) {
        if (!FoePower.is(turret, "Giant")) return;
        for (LivingEntity foe : Foes.around(battle.level, victim.position(), 2.5D, 3.0D, true)) if (foe != victim) Foes.hurt(foe, battle.villager, battle.villager, amount * 0.5D);
        battle.level.sendParticles(ParticleTypes.SWEEP_ATTACK, victim.getX(), victim.getY() + 0.9D, victim.getZ(), 3, 0.8D, 0.2D, 0.8D, 0.0D);
    }

    /** 돌아오는 창이 한 번 더 찌릅니다. */
    static void spearBack(Battle battle, AbstractTurretEntity turret, LivingEntity victim, Entity direct, float amount) {
        if (!battle.has(Fx.RETURNING_SPEAR) || !(direct instanceof TurretTridentEntity)) return;
        Vec3 from = victim.position().add(0.0D, 1.0D, 0.0D);
        battle.scenery.later(0.5D, () -> {
            battle.scenery.fly(new ItemStack(Items.TRIDENT), from, turret.getEyePosition(), 1.0D, 0.5D, 0.4D);
            battle.sound(SoundEvents.TRIDENT_RETURN, from, 1.5F, 1.0F);
            Vec3 way = turret.position().subtract(victim.position());
            for (LivingEntity foe : List.copyOf(battle.foes())) {
                double along = foe.position().subtract(from).dot(way) / Math.max(0.01D, way.lengthSqr());
                Vec3 near = from.add(way.scale(Math.max(0.0D, Math.min(1.0D, along))));
                if (foe.distanceToSqr(near.x, foe.getY(), near.z) < 2.3D) Foes.hurt(foe, battle.villager, battle.villager, amount * 0.7D);
            }
        });
    }

    /** 터렛이 쓰러질 뻔한 순간. 버텼으면 true */
    static boolean endure(Battle battle, AbstractTurretEntity turret) {
        CompoundTag tag = FoePower.tag(turret);
        if (tag.getInt("Endured") >= battle.times(Fx.ENDURE_STAMP)) return false;
        tag.putInt("Endured", tag.getInt("Endured") + 1);
        turret.setHealth(Math.max(1.0F, turret.getMaxHealth() * 0.3F));
        turret.invulnerableTime = 40;
        battle.level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, turret.getX(), turret.getY() + 1.0D, turret.getZ(), 30, 0.4D, 0.6D, 0.4D, 0.3D);
        battle.sound(SoundEvents.TOTEM_USE, turret.position(), 0.6F, 1.4F);
        return true;
    }

    static void onFall(Battle battle, AbstractTurretEntity turret) {
        if (battle.has(Fx.STARVING_PACK)) {
            battle.live.add("Meals", battle.times(Fx.STARVING_PACK));
            battle.say("meal", ChatFormatting.RED);
            battle.sound(SoundEvents.WOLF_GROWL, turret.position(), 2.0F, 0.5F);
        }
        if (battle.has(Fx.REVENGE_FLAME)) {
            battle.live.notes.putInt("Revenge", battle.age() + REVENGE_TICKS);
            for (AbstractTurretEntity other : battle.turrets()) {
                if (other == turret) continue;
                Looks.badge(other, Look.Badge.REVENGE, true);
                battle.level.sendParticles(ParticleTypes.FLAME, other.getX(), other.getY() + 1.0D, other.getZ(), 16, 0.3D, 0.6D, 0.3D, 0.03D);
            }
            battle.scenery.later(REVENGE_TICKS / 20.0D, () -> battle.turrets().forEach(other -> {
                if (battle.live.count("Revenge") <= battle.age()) Looks.badge(other, Look.Badge.REVENGE, false);
            }));
        }
        if (battle.has(Fx.MIRACLE_TOUCH) && battle.live.count("Miracles") < battle.times(Fx.MIRACLE_TOUCH)) {
            battle.live.add("Miracles", 1);
            UUID owner = TurretOwnership.getOwner(turret);
            battle.scenery.later(3.0D, () -> {
                Entity back = FallenTurrets.reviveLast(battle.level, owner, battle.villager.blockPosition());
                if (back == null) return;
                battle.level.sendParticles(ParticleTypes.HEART, back.getX(), back.getY() + 1.6D, back.getZ(), 12, 0.5D, 0.5D, 0.5D, 0.0D);
                battle.sound(SoundEvents.BEACON_ACTIVATE, back.position(), 1.5F, 1.3F);
                battle.say("miracle", ChatFormatting.GREEN, back.getType().getDescription());
            });
        }
    }

    static void onKill(Battle battle, AbstractTurretEntity turret) {
        if (!battle.has(Fx.LAST_HIT_JOY)) return;
        turret.heal(turret.getMaxHealth() * 0.08F * battle.times(Fx.LAST_HIT_JOY));
        battle.level.sendParticles(ParticleTypes.HEART, turret.getX(), turret.getY() + turret.getBbHeight() + 0.3D, turret.getZ(), 2, 0.2D, 0.1D, 0.2D, 0.0D);
    }
}
