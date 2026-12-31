package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Roulette;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** 심연에서만 나오는 저주들 (서버). 숫자는 src/main/parts/dare/정한값.md에 있습니다. */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class Curses {

    private static final double SKY_CHANCE = 0.5D;
    private static final double SKY_HEIGHT = 18.0D;
    private static final double FALL_SPEED = -0.55D;
    private static final double LAST_WISH = 0.15D;
    private static final double LAST_WISH_UNHEALED = 0.25D;
    private static final int CHEER_TICKS = 24;
    private static final int DANCE_TICKS = 100;
    private static final double DANCE_REACH = 10.0D;
    static final int MOST_WORKOUT = 15;
    private static final double REFLECT_CHANCE = 0.1D;
    private static final int GREEN_TICKS = 240;
    private static final int RED_TICKS = 80;
    /** 빨간불이 켜지고 멈출 틈 */
    private static final int GRACE_TICKS = 14;
    private static final float LIGHTNING_DAMAGE = 8.0F;
    private static final int STOPPED_TICKS = 200;

    /** 무궁화 꽃이 피었습니다: 빨간불에 서 있던 자리 */
    private static final Map<Battle, Map<UUID, Vec3>> STILL = new WeakHashMap<>();

    private Curses() {}

    // ── 하늘에서 좀비가 내린다면 ──

    /** 웨이브 좀비가 땅에서 기어 나오는 대신 하늘에서 떨어지게 합니다. */
    public static boolean dropFromSky(Mob foe) {
        Battle battle = Roulette.battle(foe);
        if (battle == null || !battle.has(Fx.SKY_DROP) || Foes.isBoss(foe) || FoePower.tag(foe).contains("Burrow")) return false;
        if (!FoePower.is(foe, "Bomb") && !battle.chance(SKY_CHANCE)) return false;
        Vec3 at = battle.around(3.0D, 10.0D);
        if (Math.abs(at.y - battle.villager.getY()) > 8.0D) return false;
        CompoundTag tag = FoePower.tag(foe);
        tag.putBoolean("Sky", true);
        tag.putDouble("SkyY", at.y);
        foe.teleportTo(at.x, at.y + SKY_HEIGHT + battle.random.nextDouble() * 6.0D, at.z);
        foe.setDeltaMovement(Vec3.ZERO);
        return true;
    }

    private static void fall(Battle battle, Mob foe, CompoundTag tag) {
        foe.fallDistance = 0.0F;
        Vec3 land = new Vec3(foe.getX(), tag.getDouble("SkyY"), foe.getZ());
        if (!foe.onGround() && !foe.isInWater() && foe.tickCount < 200) {
            foe.setDeltaMovement(0.0D, FALL_SPEED, 0.0D);
            foe.hasImpulse = true;
            if (foe.tickCount % 4 == 0) ring(battle, land, 0.8D, ParticleTypes.END_ROD, 10);
            return;
        }
        tag.remove("Sky");
        battle.level.sendParticles(ParticleTypes.POOF, foe.getX(), foe.getY() + 0.1D, foe.getZ(), 14, 0.4D, 0.05D, 0.4D, 0.05D);
        battle.sound(SoundEvents.GENERIC_BIG_FALL, foe.position(), 0.8F, 0.9F);
        if (!battle.has(Fx.GIANT_MARCH)) return;
        // 하늘에서 거인이 떨어지면 충격파가 납니다
        for (double r = 1.0D; r <= 3.5D; r += 0.8D) ring(battle, foe.position(), r, ParticleTypes.CLOUD, 20);
        battle.sound(SoundEvents.GENERIC_EXPLODE, foe.position(), 0.8F, 0.6F);
        for (LivingEntity friend : Foes.around(battle.level, foe.position(), 3.5D, 2.5D, false)) {
            friend.hurt(friend.damageSources().mobAttack(foe), 5.0F);
            if (friend instanceof ServerPlayer) Foes.fling(friend, foe.position(), 0.7D, 0.45D);
        }
    }

    private static void ring(Battle battle, Vec3 at, double radius, ParticleOptions particle, int count) {
        for (int i = 0; i < count; i++) {
            double angle = i * Math.PI * 2.0D / count;
            battle.level.sendParticles(particle, at.x + Math.cos(angle) * radius, at.y + 0.1D, at.z + Math.sin(angle) * radius, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    // ── 시작과 끝 ──

    static void start(Battle battle) {
        if (battle.has(Fx.COIN_FLIP) && battle.once("CoinFlipped")) {
            boolean heads = battle.random.nextBoolean();
            battle.live.notes.putInt("Coin", heads ? 1 : 2);
            ItemStack coin = new ItemStack(Items.SUNFLOWER);
            Vec3 at = battle.villager.position().add(0.0D, 2.0D, 0.0D);
            battle.scenery.fly(coin, at, at.add(0.0D, 0.5D, 0.0D), 2.0D, 1.6D, 2.5D);
            battle.scenery.later(1.6D, () -> {
                battle.tell(battle.text(heads ? "coin_heads" : "coin_tails").withStyle(heads ? ChatFormatting.GREEN : ChatFormatting.RED));
                battle.sound(SoundEvents.NOTE_BLOCK_BELL.value(), at, 1.2F, heads ? 1.6F : 0.6F);
            });
        }
        if (battle.has(Fx.ESCAPED_WOLF) && !battle.live.notes.hasUUID("Wolf")) release(battle);
    }

    static void stop(Battle battle) {
        STILL.remove(battle);
        if (wolf(battle) instanceof Wolf wolf) wolf.discard();
        for (Mob foe : battle.villager.waveZombies()) if (FoePower.tag(foe).contains("Cheer")) hush(foe, FoePower.tag(foe));
    }

    // ── 매 틱 ──

    static void tick(Battle battle) {
        for (Mob foe : battle.foes()) {
            if (!FoePower.isMet(foe)) continue;
            CompoundTag tag = FoePower.tag(foe);
            if (tag.getBoolean("Sky")) fall(battle, foe, tag);
            if (tag.contains("Cheer") && tag.getInt("Cheer") <= battle.age()) hush(foe, tag);
            if (tag.getInt("Dance") > battle.age()) dance(battle, foe, tag);
        }
        if (battle.has(Fx.CHICKEN_JOCKEY) && battle.age() % 300 == 100) for (int i = 0; i < 2 * battle.times(Fx.CHICKEN_JOCKEY); i++) jockey(battle);
        if (battle.has(Fx.CHICKEN_JOCKEY) && battle.has(Fx.FAST_FOES) && battle.age() % 100 == 0) lay(battle);
        if (battle.has(Fx.DEATH_SENTENCE) && battle.age() % 10 == 0) sentence(battle);
        if (battle.has(Fx.RETURNED_BOSS) && battle.age() >= 800 && battle.once("BossBack")) returned(battle);
        if (battle.has(Fx.ESCAPED_WOLF)) runAround(battle);
        if (battle.has(Fx.ONE_TARGET)) single(battle);
        if (battle.has(Fx.RED_LIGHT)) redLight(battle);
        if (battle.has(Fx.NOT_ME) && battle.age() % 1200 == 200) spin(battle);
    }

    // ── 치킨 조키 ──

    private static void jockey(Battle battle) {
        if (Guests.come(battle, EntityType.ZOMBIE, 0) instanceof Zombie rider) {
            rider.setBaby(true);
            Chicken chicken = EntityType.CHICKEN.create(battle.level);
            if (chicken == null) return;
            chicken.moveTo(rider.getX(), rider.getY(), rider.getZ(), rider.getYRot(), 0.0F);
            chicken.setChickenJockey(true);
            boolean fast = battle.has(Fx.FAST_FOES);
            AttributeInstance speed = chicken.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(fast ? 0.7D : 0.4D);
            FoePower.tag(rider).putBoolean("Jockey", true);
            battle.level.addFreshEntity(chicken);
            rider.startRiding(chicken, true);
            battle.sound(SoundEvents.CHICKEN_AMBIENT, chicken.position(), 1.5F, 0.8F);
        }
        battle.say("jockey", ChatFormatting.YELLOW);
    }

    /** 가끔 알을 낳고 갑니다. */
    private static void lay(Battle battle) {
        for (Mob foe : battle.foes()) {
            if (!(foe.getVehicle() instanceof Chicken chicken) || !battle.chance(0.3D)) continue;
            chicken.spawnAtLocation(Items.EGG);
            battle.sound(SoundEvents.CHICKEN_EGG, chicken.position(), 1.0F, 1.0F);
        }
    }

    // ── 야르 ──

    static void cheer(Battle battle, Mob foe) {
        CompoundTag tag = FoePower.tag(foe);
        if (Foes.isBoss(foe) || tag.contains("Cheer") || foe.hasCustomName()) return;
        tag.putInt("Cheer", battle.age() + CHEER_TICKS);
        foe.setCustomName(battle.text("yareu").withStyle(ChatFormatting.YELLOW));
        foe.setCustomNameVisible(true);
        battle.sound(SoundEvents.VILLAGER_CELEBRATE, foe.position(), 0.5F, 1.7F);
        battle.level.sendParticles(ParticleTypes.NOTE, foe.getX(), foe.getY() + foe.getBbHeight() + 0.4D, foe.getZ(), 1, 0.2D, 0.0D, 0.2D, 1.0D);
    }

    private static void hush(Mob foe, CompoundTag tag) {
        tag.remove("Cheer");
        foe.setCustomName(null);
        foe.setCustomNameVisible(false);
    }

    // ── 내 마지막 소원은... 죽음! ──

    private static double limit(Battle battle) {
        return battle.has(Fx.CUT_HEALING) ? LAST_WISH_UNHEALED : LAST_WISH;
    }

    private static boolean isSentenced(Battle battle, LivingEntity turret) {
        return turret.getHealth() < turret.getMaxHealth() * limit(battle);
    }

    /** 한 대만 더 맞으면 쓰러질 터렛이 눈에 띄게 합니다. */
    private static void sentence(Battle battle) {
        for (AbstractTurretEntity turret : battle.turrets()) {
            if (isSentenced(battle, turret)) battle.level.sendParticles(ParticleTypes.SOUL, turret.getX(), turret.getY() + turret.getBbHeight() + 0.3D, turret.getZ(), 3, 0.25D, 0.15D, 0.25D, 0.01D);
        }
    }

    // ── 운동 많이 된다 ──

    /** 맞고 살아남은 횟수. 공격력과 크기가 조금씩 오릅니다. */
    static int workout(Battle battle, CompoundTag tag) {
        return battle.has(Fx.WORKOUT) ? tag.getInt("Pumped") : 0;
    }

    // ── 감옥에서 누가 돌아왔게 ──

    private static void returned(Battle battle) {
        if (Guests.come(battle, ModEntityTypes.ZOMBIE_BOSS.get(), 0) instanceof ZombieBossEntity boss) {
            boss.setHealth(boss.getMaxHealth() * 0.5F);
            battle.say("boss_back", ChatFormatting.RED);
            battle.sound(SoundEvents.CHAIN_BREAK, boss.position(), 1.5F, 0.6F);
        }
    }

    // ── L을 가져가 ──

    private static void dance(Battle battle, Mob foe, CompoundTag tag) {
        Foes.hold(foe);
        foe.setDeltaMovement(0.0D, foe.onGround() && foe.tickCount % 8 == 0 ? 0.3D : foe.getDeltaMovement().y, 0.0D);
        foe.hasImpulse = true;
        foe.setYRot(foe.getYRot() + 36.0F);
        foe.setYBodyRot(foe.getYRot());
        foe.setYHeadRot(foe.getYRot());
        if (foe.tickCount % 6 == 0) {
            foe.swing(foe.tickCount % 12 == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
            battle.level.sendParticles(ParticleTypes.NOTE, foe.getX(), foe.getY() + foe.getBbHeight() + 0.5D, foe.getZ(), 1, 0.4D, 0.1D, 0.4D, 1.0D);
            battle.sound(SoundEvents.NOTE_BLOCK_BIT.value(), foe.position(), 0.8F, foe.tickCount % 12 == 0 ? 1.2F : 0.9F);
        }
        if (foe.tickCount % 10 != 0) return;
        for (Mob other : battle.foes()) if (other != foe && other.distanceToSqr(foe) < DANCE_REACH * DANCE_REACH) FoePower.tag(other).putInt("Hyped", battle.age() + 15);
    }

    static boolean isHyped(Battle battle, CompoundTag tag) {
        return tag.getInt("Hyped") > battle.age();
    }

    // ── 늑구가 탈출했다 ──

    @Nullable
    private static Entity wolf(Battle battle) {
        return battle.live.notes.hasUUID("Wolf") ? battle.level.getEntity(battle.live.notes.getUUID("Wolf")) : null;
    }

    private static void release(Battle battle) {
        Wolf wolf = EntityType.WOLF.create(battle.level);
        if (wolf == null) return;
        Vec3 at = battle.around(3.0D, 5.0D);
        wolf.moveTo(at.x, at.y, at.z, battle.random.nextFloat() * 360.0F, 0.0F);
        wolf.setCustomName(battle.text("wolf").withStyle(ChatFormatting.AQUA));
        wolf.setCustomNameVisible(true);
        wolf.setPersistenceRequired();
        AttributeInstance health = wolf.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.setBaseValue(40.0D);
        wolf.setHealth(40.0F);
        battle.level.addFreshEntity(wolf);
        battle.live.notes.putUUID("Wolf", wolf.getUUID());
        battle.tell(battle.text("wolf_out").withStyle(ChatFormatting.AQUA));
        battle.sound(SoundEvents.WOLF_HOWL, at, 1.5F, 1.0F);
    }

    private static void runAround(Battle battle) {
        Entity found = wolf(battle);
        if (!(found instanceof Wolf wolf) || !wolf.isAlive()) {
            if (battle.age() > 40 && !battle.live.notes.getBoolean("WolfHurt")) hurtWolf(battle);
            return;
        }
        if (battle.age() % 30 == 0) {
            Vec3 to = battle.around(2.0D, 12.0D);
            wolf.getNavigation().moveTo(to.x, to.y, to.z, 1.5D);
        }
        // 지나가던 좀비 하나가 가끔 따라갑니다
        if (battle.age() % 160 == 0) {
            Mob foe = Battle.nearest(battle.foes().stream().filter(one -> !Foes.isBoss(one)).toList(), wolf.position());
            if (foe != null && foe.distanceToSqr(wolf) < 144.0D) foe.setTarget(wolf);
        }
        if (wolf.getHealth() < wolf.getMaxHealth() && !battle.live.notes.getBoolean("WolfHurt")) hurtWolf(battle);
    }

    private static void hurtWolf(Battle battle) {
        battle.live.notes.putBoolean("WolfHurt", true);
        battle.tell(battle.text("wolf_hurt").withStyle(ChatFormatting.RED));
    }

    // ── 난 한 놈만 패 ──

    private static void single(Battle battle) {
        List<AbstractTurretEntity> turrets = battle.turrets();
        LivingEntity victim = battle.live.notes.hasUUID("OnlyOne") && battle.level.getEntity(battle.live.notes.getUUID("OnlyOne")) instanceof LivingEntity one && one.isAlive() ? one : null;
        if (victim == null || battle.age() % 600 == 1) {
            victim = battle.any(turrets);
            if (victim == null) return;
            battle.live.notes.putUUID("OnlyOne", victim.getUUID());
            battle.say("only_one", ChatFormatting.RED, victim.getType().getDescription());
            battle.sound(SoundEvents.RAID_HORN.value(), victim.position(), 8.0F, 1.4F);
        }
        if (battle.age() % 10 != 0) return;
        for (Mob foe : battle.foes()) foe.setTarget(victim);
        ring(battle, victim.position(), 1.0D, ParticleTypes.FLAME, 10);
    }

    // ── 무궁화 꽃이 피었습니다 ──

    private static void redLight(Battle battle) {
        int time = battle.age() % (GREEN_TICKS + RED_TICKS);
        if (time < GREEN_TICKS) {
            if (time == 0) {
                STILL.remove(battle);
                battle.say("green_light", ChatFormatting.GREEN);
            }
            // 끝이 가까워질수록 빨라지는 노래
            int step = time < GREEN_TICKS / 2 ? 12 : time < GREEN_TICKS * 5 / 6 ? 8 : 4;
            if (time % step == 0) battle.players().forEach(player -> player.playNotifySound(SoundEvents.NOTE_BLOCK_XYLOPHONE.value(), net.minecraft.sounds.SoundSource.NEUTRAL, 0.6F, TUNE[time / step % TUNE.length]));
            return;
        }
        if (time == GREEN_TICKS) {
            battle.say("red_light", ChatFormatting.RED);
            battle.players().forEach(player -> player.playNotifySound(SoundEvents.WITCH_CELEBRATE, net.minecraft.sounds.SoundSource.NEUTRAL, 0.8F, 0.6F));
        }
        if (time < GREEN_TICKS + GRACE_TICKS) return;
        Map<UUID, Vec3> still = STILL.computeIfAbsent(battle, key -> new HashMap<>());
        for (ServerPlayer player : battle.players()) {
            if (player.isCreative()) continue;
            Vec3 old = still.put(player.getUUID(), player.position());
            if (old == null || old.distanceToSqr(player.position()) < 0.01D || battle.level.getGameTime() < player.getPersistentData().getLong("cvt_red_light")) continue;
            player.getPersistentData().putLong("cvt_red_light", battle.level.getGameTime() + 20L);
            strikeDown(battle, player.position());
            player.invulnerableTime = 0;
            player.hurt(player.damageSources().lightningBolt(), LIGHTNING_DAMAGE);
        }
    }

    private static final float[] TUNE = {1.0F, 1.0F, 1.19F, 1.0F, 0.9F, 1.0F, 1.19F, 1.33F, 1.0F, 1.19F};

    private static void strikeDown(Battle battle, Vec3 at) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(battle.level);
        if (bolt == null) return;
        bolt.moveTo(at.x, at.y, at.z);
        bolt.setVisualOnly(true);
        battle.level.addFreshEntity(bolt);
    }

    // ── 나만 아니면 돼 ──

    /** 터렛 사이를 돌던 불빛이 하나에서 멈춥니다. */
    private static void spin(Battle battle) {
        List<AbstractTurretEntity> turrets = battle.turrets().stream().filter(turret -> !TurretTroubles.isResting(turret)).toList();
        if (turrets.isEmpty()) return;
        battle.say("not_me", ChatFormatting.LIGHT_PURPLE);
        int from = battle.random.nextInt(turrets.size());
        double at = 0.0D;
        for (int i = 0; i < 12; i++) {
            AbstractTurretEntity turret = turrets.get((from + i) % turrets.size());
            boolean last = i == 11;
            battle.scenery.later(at, () -> {
                if (!turret.isAlive()) return;
                ring(battle, turret.position(), 0.9D, last ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.WAX_ON, 14);
                battle.sound(SoundEvents.NOTE_BLOCK_HAT.value(), turret.position(), 1.2F, last ? 0.6F : 1.4F);
                if (!last) return;
                TurretTroubles.rest(turret, Look.Badge.CAGE, STOPPED_TICKS);
                battle.say("not_me_picked", ChatFormatting.RED, turret.getType().getDescription());
                battle.sound(SoundEvents.WITCH_CELEBRATE, turret.position(), 1.0F, 1.0F);
            });
            at += 0.1D + i * 0.025D;
        }
    }

    // ── 때리고 맞는 순간 ──

    /** 반사!: 화살 열 발 가운데 하나를 쏜 쪽으로 돌려보냅니다. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onAttack(LivingAttackEvent event) {
        LivingEntity foe = event.getEntity();
        if (foe.level().isClientSide || !(event.getSource().getDirectEntity() instanceof AbstractArrow arrow) || !(event.getSource().getEntity() instanceof LivingEntity shooter)) return;
        Battle battle = FoePower.isMet(foe) ? Roulette.battle(foe) : null;
        if (battle == null || !battle.has(Fx.REFLECT) || foe.invulnerableTime > 10 || !battle.chance(REFLECT_CHANCE * battle.times(Fx.REFLECT))) return;
        event.setCanceled(true);
        arrow.discard();
        float amount = Math.min(10.0F, event.getAmount() * 0.5F);
        Vec3 from = foe.position().add(0.0D, foe.getBbHeight() * 0.6D, 0.0D);
        battle.level.sendParticles(ParticleTypes.ENCHANTED_HIT, from.x, from.y, from.z, 12, 0.3D, 0.3D, 0.3D, 0.2D);
        battle.sound(SoundEvents.SHIELD_BLOCK, foe.position(), 1.0F, 1.6F);
        battle.scenery.fly(new ItemStack(Items.ARROW), from, shooter.position().add(0.0D, shooter.getBbHeight() * 0.6D, 0.0D), 1.0D, 0.5D, 0.6D);
        battle.scenery.later(0.5D, () -> {
            if (shooter.isAlive() && foe.isAlive()) shooter.hurt(shooter.damageSources().thorns(foe), amount);
        });
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDamage(LivingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getAmount() <= 0.0F) return;
        Battle battle = Roulette.battle(victim);
        if (battle == null) return;
        if (victim instanceof AbstractTurretEntity turret && event.getSource().getEntity() instanceof Mob foe && FoePower.isMet(foe)) {
            if (battle.has(Fx.DEATH_SENTENCE) && isSentenced(battle, turret)) {
                event.setAmount(turret.getHealth() + turret.getAbsorptionAmount() + 1.0F);
                battle.level.sendParticles(ParticleTypes.SOUL, turret.getX(), turret.getY() + 1.0D, turret.getZ(), 30, 0.4D, 0.8D, 0.4D, 0.08D);
                battle.sound(SoundEvents.WITHER_HURT, turret.position(), 1.0F, 0.6F);
            }
            if (battle.has(Fx.YAREU)) cheer(battle, foe);
        } else if (battle.has(Fx.WORKOUT) && victim instanceof Mob foe && FoePower.isMet(foe) && event.getAmount() < foe.getHealth()) {
            CompoundTag tag = FoePower.tag(foe);
            tag.putInt("Pumped", Math.min(MOST_WORKOUT, tag.getInt("Pumped") + battle.times(Fx.WORKOUT)));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (dead.level().isClientSide) return;
        Battle battle = Roulette.battle(dead);
        if (battle == null) return;
        if (dead.getVehicle() instanceof Chicken chicken && FoePower.is(dead, "Jockey")) chicken.discard();
        if (!(dead instanceof AbstractTurretEntity) || !battle.has(Fx.TAKE_THE_L) || !(event.getSource().getEntity() instanceof Mob foe) || !FoePower.isMet(foe) || Foes.isBoss(foe)) return;
        FoePower.tag(foe).putInt("Dance", battle.age() + DANCE_TICKS);
        MutableComponent text = battle.text("take_the_l").withStyle(ChatFormatting.LIGHT_PURPLE);
        battle.players().forEach(player -> player.displayClientMessage(text, true));
    }
}
