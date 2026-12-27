package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.zombie.zombie_commander.ZombieCommanderMaggotEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.RouletteConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/** 적의 장난: 작은 부대, 폭탄, 인형, 땅굴, 날개, 전염병, 쌍둥이 같은 것 */
final class FoeTricks {

    /** "오늘의 특성"으로 뽑히는 것 */
    private static final List<Fx> TRAITS = List.of(Fx.THORN_COAT, Fx.INVISIBLE_CLOAK, Fx.PLAGUE, Fx.WINGED_NIGHT, Fx.IMMUNITY_DAY, Fx.TWIN_FEST);

    private static final double SWAP_CHANCE = 0.18D;
    private static final double SECOND_LIFE_CHANCE = 0.35D;
    private static final int FUSE_TICKS = 30;
    private static final double BOMB_REACH = 2.4D;
    private static final double BOMB_RADIUS = 3.5D;
    private static final double BOMB_DAMAGE = 10.0D;
    private static final int BURROW_TICKS = 70;
    private static final double SHIELD_REACH = 3.5D;
    private static final double GLIDE_HEIGHT = 3.0D;
    private static final double GLIDE_SPEED = 0.2D;
    private static final int STAR_TICKS = 400;

    private FoeTricks() {}

    /** 이 특성이 걸렸는지. "오늘의 특성"으로 뽑힌 것도 봅니다. */
    static boolean trait(Battle battle, Fx fx) {
        if (battle.has(fx)) return true;
        if (!battle.has(Fx.TRAIT_DAY)) return false;
        if (!battle.live.notes.contains("Trait")) {
            Fx picked = battle.any(TRAITS);
            battle.live.notes.putInt("Trait", picked.ordinal());
            battle.say("trait", ChatFormatting.RED, picked.title());
        }
        return battle.live.count("Trait") == fx.ordinal();
    }

    // ── 처음 만났을 때 ──

    static void meet(Battle battle, Mob foe, CompoundTag tag) {
        boolean boss = Foes.isBoss(foe);
        boolean guest = tag.getBoolean("Guest");
        if (boss) return;
        if (battle.has(Fx.TINY_SQUAD) && battle.chance(0.3D)) tag.putBoolean("Tiny", true);
        if (battle.has(Fx.TIME_BOMB) && battle.chance(0.2D)) {
            tag.putBoolean("Bomb", true);
            wear(foe, EquipmentSlot.HEAD, new ItemStack(Items.TNT));
            Looks.badge(foe, Look.Badge.BOMB, true);
        }
        if (battle.has(Fx.SHIELD_WALL) && foe instanceof Zombie && battle.chance(0.35D)) {
            tag.putBoolean("ShieldWall", true);
            wear(foe, EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
            Looks.badge(foe, Look.Badge.SHIELD, true);
        }
        if (battle.has(Fx.CURSED_DOLL) && battle.foes().stream().noneMatch(other -> FoePower.tag(other).getBoolean("Doll"))
                && (!battle.live.notes.contains("DollAt") || battle.age() - battle.live.count("DollAt") > 300)) {
            tag.putBoolean("Doll", true);
            battle.live.notes.putInt("DollAt", battle.age());
            Looks.badge(foe, Look.Badge.DOLL, true);
            foe.setGlowingTag(true);
        }
        if (trait(battle, Fx.THORN_COAT)) Looks.badge(foe, Look.Badge.THORNS, true);
        if (trait(battle, Fx.INVISIBLE_CLOAK) && battle.chance(0.5D)) {
            tag.putBoolean("Unseen", true);
            foe.setInvisible(true);
        }
        if (trait(battle, Fx.IMMUNITY_DAY)) {
            boolean arrows = battle.random.nextBoolean();
            tag.putInt("Immune", arrows ? 1 : 2);
            Looks.badge(foe, arrows ? Look.Badge.NO_ARROW : Look.Badge.SILENCE, true);
        }
        if (trait(battle, Fx.WINGED_NIGHT) && battle.chance(0.5D)) {
            tag.putBoolean("Winged", true);
            Looks.badge(foe, Look.Badge.WINGS, true);
        }
        if (trait(battle, Fx.PLAGUE) && battle.foes().stream().noneMatch(other -> FoePower.tag(other).getBoolean("Plague"))) infect(foe);
        if (guest || tag.getBoolean("Twin") || tag.getBoolean("Half")) return;
        if (battle.has(Fx.BURROWERS) && battle.chance(0.3D)) dig(battle, foe, tag);
        else if (battle.has(Fx.ALL_SIDES) && battle.chance(0.5D)) comeFromBehind(battle, foe);
        if (trait(battle, Fx.TWIN_FEST) && canAdd(battle)) {
            tag.putBoolean("Twin", true);
            Looks.badge(foe, Look.Badge.TWIN, true);
            battle.scenery.later(0.1D, () -> twin(battle, foe));
        }
    }

    private static boolean canAdd(Battle battle) {
        return battle.villager.countWaveZombies() < RouletteConfig.ZOMBIE_LIMIT.get();
    }

    static void wear(Mob foe, EquipmentSlot slot, ItemStack stack) {
        foe.setItemSlot(slot, stack);
        foe.setDropChance(slot, 0.0F);
    }

    /** 똑같이 생긴 짝. 한쪽이 쓰러지면 남은 쪽이 화를 냅니다. */
    private static void twin(Battle battle, Mob foe) {
        if (!foe.isAlive() || !canAdd(battle) || !(foe.getType().create(battle.level) instanceof Mob twin)) return;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            twin.setItemSlot(slot, foe.getItemBySlot(slot).copy());
            twin.setDropChance(slot, 0.0F);
        }
        twin.moveTo(foe.getX() + 0.8D, foe.getY(), foe.getZ() + 0.8D, foe.getYRot(), 0.0F);
        CompoundTag tag = FoePower.tag(foe).copy();
        tag.putUUID("Pair", foe.getUUID());
        FoePower.tag(twin).merge(tag);
        if (battle.villager.enlist(twin)) {
            FoePower.tag(foe).putUUID("Pair", twin.getUUID());
            Looks.set(twin, Looks.of(foe));
        }
    }

    /** 터렛의 등 뒤에서 나타납니다. */
    private static void comeFromBehind(Battle battle, Mob foe) {
        LivingEntity turret = battle.any(battle.units());
        if (turret == null) return;
        Vec3 out = turret.position().subtract(battle.villager.position()).multiply(1.0D, 0.0D, 1.0D);
        out = out.lengthSqr() < 0.5D ? Vec3.directionFromRotation(0.0F, battle.random.nextFloat() * 360.0F) : out.normalize();
        Vec3 at = turret.position().add(out.yRot((battle.random.nextFloat() - 0.5F) * 1.6F).scale(5.0D + battle.random.nextDouble() * 2.0D));
        Vec3 ground = battle.surface(at.x, at.z);
        if (Math.abs(ground.y - turret.getY()) < 6.0D) foe.moveTo(ground.x, ground.y, ground.z);
    }

    // ── 땅굴 ──

    private static void dig(Battle battle, Mob foe, CompoundTag tag) {
        Vec3 to = battle.around(2.5D, 5.0D);
        if (Math.abs(to.y - battle.villager.getY()) > 6.0D) return;
        tag.putInt("Burrow", BURROW_TICKS);
        tag.putDouble("DigX", to.x);
        tag.putDouble("DigY", to.y);
        tag.putDouble("DigZ", to.z);
        foe.setNoAi(true);
        foe.setInvisible(true);
        foe.setInvulnerable(true);
    }

    private static void burrow(Battle battle, Mob foe, CompoundTag tag) {
        int left = tag.getInt("Burrow") - 1;
        Vec3 to = new Vec3(tag.getDouble("DigX"), tag.getDouble("DigY"), tag.getDouble("DigZ"));
        if (left > 0) {
            tag.putInt("Burrow", left);
            if (left % 2 != 0) return;
            Vec3 at = foe.position().lerp(to, 1.0D - (double) left / BURROW_TICKS);
            Vec3 ground = battle.surface(at.x, at.z);
            BlockPos under = new BlockPos(ground.x, ground.y - 0.5D, ground.z);
            battle.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, battle.level.getBlockState(under)), ground.x, ground.y + 0.1D, ground.z, 8, 0.3D, 0.05D, 0.3D, 0.05D);
            if (left % 10 == 0) battle.sound(SoundEvents.ROOTED_DIRT_BREAK, ground, 0.8F, 0.7F);
            return;
        }
        surface(foe, tag);
        foe.teleportTo(to.x, to.y, to.z);
        foe.setDeltaMovement(0.0D, 0.45D, 0.0D);
        BlockPos under = new BlockPos(to.x, to.y - 0.5D, to.z);
        battle.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, battle.level.getBlockState(under)), to.x, to.y + 0.2D, to.z, 40, 0.5D, 0.2D, 0.5D, 0.2D);
        battle.sound(SoundEvents.ROOTED_DIRT_BREAK, to, 1.2F, 0.5F);
    }

    private static void surface(Mob foe, CompoundTag tag) {
        tag.remove("Burrow");
        foe.setNoAi(false);
        foe.setInvulnerable(false);
        foe.setInvisible(tag.getBoolean("Unseen"));
    }

    // ── 매 틱 ──

    static void tick(Battle battle) {
        for (Mob foe : battle.foes()) {
            if (!FoePower.isMet(foe)) continue;
            CompoundTag tag = FoePower.tag(foe);
            if (tag.contains("Burrow")) {
                burrow(battle, foe, tag);
                continue;
            }
            if (tag.getBoolean("Bomb")) bomb(battle, foe, tag);
            if (tag.getBoolean("Winged")) glide(battle, foe);
            if (battle.has(Fx.HOPPERS) && foe.isOnGround() && battle.chance(0.035D)) {
                Vec3 motion = foe.getDeltaMovement();
                foe.setDeltaMovement(motion.x * 1.6D + (battle.random.nextDouble() - 0.5D) * 0.3D, 0.55D, motion.z * 1.6D + (battle.random.nextDouble() - 0.5D) * 0.3D);
                foe.hasImpulse = true;
                battle.sound(SoundEvents.SLIME_JUMP_SMALL, foe.position(), 0.5F, 1.4F);
            }
            if (battle.has(Fx.STAR_EATER) && (foe.tickCount + foe.getId()) % STAR_TICKS == 0 && FoePower.stars(foe) < FoePower.MAX_STARS) {
                FoePower.addStars(foe, 1);
                battle.level.sendParticles(ParticleTypes.WAX_ON, foe.getX(), foe.getY() + foe.getBbHeight(), foe.getZ(), 8, 0.3D, 0.2D, 0.3D, 0.0D);
            }
            if (foe.tickCount % 10 == 0) hints(battle, foe, tag);
        }
        if (battle.age() % 40 == 0 && trait(battle, Fx.PLAGUE)) spread(battle);
    }

    private static void hints(Battle battle, Mob foe, CompoundTag tag) {
        double y = foe.getY() + foe.getBbHeight() * 0.6D;
        if (tag.getBoolean("Plague")) battle.level.sendParticles(ParticleTypes.ITEM_SLIME, foe.getX(), y, foe.getZ(), 3, 0.3D, 0.4D, 0.3D, 0.02D);
        if (tag.getBoolean("Doll")) battle.level.sendParticles(ParticleTypes.WITCH, foe.getX(), y + 0.6D, foe.getZ(), 4, 0.3D, 0.3D, 0.3D, 0.0D);
        if (battle.has(Fx.RAGE_END) && foe.getHealth() < foe.getMaxHealth() * 0.5F) battle.level.sendParticles(ParticleTypes.ANGRY_VILLAGER, foe.getX(), y + 0.7D, foe.getZ(), 1, 0.2D, 0.1D, 0.2D, 0.0D);
    }

    private static void infect(Mob foe) {
        FoePower.tag(foe).putBoolean("Plague", true);
        Looks.badge(foe, Look.Badge.PLAGUE, true);
    }

    /** 병든 적마다 가까운 하나에게 옮깁니다. */
    private static void spread(Battle battle) {
        List<Mob> sick = battle.foes().stream().filter(foe -> FoePower.tag(foe).getBoolean("Plague")).toList();
        if (sick.isEmpty()) {
            Mob first = battle.any(battle.foes().stream().filter(foe -> !Foes.isBoss(foe)).toList());
            if (first != null) infect(first);
        }
        for (Mob from : sick) {
            battle.foes().stream().filter(foe -> !FoePower.tag(foe).getBoolean("Plague") && foe.distanceToSqr(from) < 16.0D).findFirst().ifPresent(foe -> {
                infect(foe);
                battle.sound(SoundEvents.SLIME_SQUISH_SMALL, foe.position(), 0.8F, 0.6F);
            });
        }
    }

    private static void bomb(Battle battle, Mob foe, CompoundTag tag) {
        int fuse = tag.getInt("Fuse");
        if (fuse == 0) {
            if (foe.tickCount % 5 != 0 || Foes.around(battle.level, foe.position(), BOMB_REACH, 2.5D, false).isEmpty()) return;
            battle.sound(SoundEvents.TNT_PRIMED, foe.position(), 1.0F, 1.0F);
        }
        tag.putInt("Fuse", ++fuse);
        battle.level.sendParticles(ParticleTypes.SMOKE, foe.getX(), foe.getY() + foe.getBbHeight() + 0.5D, foe.getZ(), 2, 0.1D, 0.1D, 0.1D, 0.01D);
        if (fuse < FUSE_TICKS) return;
        tag.remove("Bomb");
        explode(battle, foe.position(), BOMB_RADIUS, BOMB_DAMAGE, foe);
        foe.kill();
    }

    /** 블록은 부수지 않고 우리 편만 다치게 합니다. */
    static void explode(Battle battle, Vec3 at, double radius, double damage, @Nullable Entity source) {
        battle.level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.8D, at.z, 6, radius * 0.4D, 0.4D, radius * 0.4D, 0.0D);
        battle.sound(SoundEvents.GENERIC_EXPLODE, at, 1.2F, 1.0F);
        for (LivingEntity friend : Foes.around(battle.level, at, radius, 3.0D, false)) {
            friend.hurt(source instanceof LivingEntity living ? DamageSource.explosion(living) : DamageSource.GENERIC, (float) damage);
        }
    }

    /** 멀리 있으면 날아서 벽을 넘고, 가까워지면 내려앉아 때립니다. */
    private static void glide(Battle battle, Mob foe) {
        LivingEntity target = foe.getTarget();
        if (Foes.isHeld(foe) || foe.isNoAi()) return;
        if (target == null || !target.isAlive()) target = battle.villager;
        Vec3 way = target.position().subtract(foe.position());
        double flat = way.horizontalDistance();
        foe.fallDistance = 0.0F;
        if (flat < 3.0D) return;
        double lift = target.getY() + Math.min(GLIDE_HEIGHT, flat * 0.6D) - foe.getY();
        double up = foe.horizontalCollision ? 0.28D : Math.max(-0.18D, Math.min(0.22D, lift * 0.12D));
        foe.setDeltaMovement(way.x / flat * GLIDE_SPEED, up, way.z / flat * GLIDE_SPEED);
        foe.hasImpulse = true;
        foe.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        foe.setYBodyRot(foe.getYRot());
        if (foe.tickCount % 8 == 0) battle.level.sendParticles(ParticleTypes.CLOUD, foe.getX(), foe.getY() + 0.9D, foe.getZ(), 2, 0.4D, 0.1D, 0.4D, 0.01D);
        if (foe.tickCount % 14 == 0) battle.sound(SoundEvents.PHANTOM_FLAP, foe.position(), 0.4F, 1.5F);
    }

    // ── 맞았을 때 ──

    /** 날아온 것을 앞줄의 방패가 막아 주는 정도 */
    static double blocked(Battle battle, LivingEntity foe, Vec3 from) {
        for (Mob other : battle.foes()) {
            if (!FoePower.tag(other).getBoolean("ShieldWall") || other.distanceToSqr(foe) > SHIELD_REACH * SHIELD_REACH) continue;
            if (other != foe && other.position().distanceToSqr(from) > foe.position().distanceToSqr(from)) continue;
            battle.level.sendParticles(ParticleTypes.CRIT, other.getX(), other.getY() + 1.1D, other.getZ(), 4, 0.3D, 0.3D, 0.3D, 0.1D);
            battle.sound(SoundEvents.SHIELD_BLOCK, other.position(), 0.6F, 1.0F);
            return 0.5D;
        }
        return 1.0D;
    }

    static boolean isCursed(Battle battle, LivingEntity foe) {
        return battle.has(Fx.CURSED_DOLL) && battle.foes().stream().anyMatch(other -> other != foe && FoePower.tag(other).getBoolean("Doll"));
    }

    static void onHurt(Battle battle, Mob foe, @Nullable Entity attacker, @Nullable Entity direct) {
        CompoundTag tag = FoePower.tag(foe);
        if (battle.has(Fx.BEANSPROUT)) tag.putInt("Fed", tag.getInt("Fed") + 1);
        if (direct instanceof LivingEntity near && near == attacker && trait(battle, Fx.THORN_COAT) && near.distanceToSqr(foe) < 25.0D) {
            near.hurt(DamageSource.thorns(foe), 2.0F);
        }
        if (battle.has(Fx.SWAP_PLACES) && !Foes.isBoss(foe) && battle.chance(SWAP_CHANCE)) {
            Mob other = battle.any(battle.foes().stream().filter(mob -> mob != foe && !Foes.isBoss(mob) && !FoePower.tag(mob).contains("Burrow") && mob.distanceToSqr(foe) < 100.0D).toList());
            if (other == null) return;
            Vec3 here = foe.position();
            Vec3 there = other.position();
            foe.teleportTo(there.x, there.y, there.z);
            other.teleportTo(here.x, here.y, here.z);
            for (Vec3 at : List.of(here, there)) battle.level.sendParticles(ParticleTypes.PORTAL, at.x, at.y + 1.0D, at.z, 24, 0.3D, 0.6D, 0.3D, 0.2D);
            battle.sound(SoundEvents.ENDERMAN_TELEPORT, here, 0.6F, 1.5F);
        }
    }

    // ── 쓰러질 때 ──

    /** 다시 일어났으면 true */
    static boolean standUp(Battle battle, Mob foe) {
        CompoundTag tag = FoePower.tag(foe);
        if (!battle.has(Fx.SECOND_LIFE) || Foes.isBoss(foe) || tag.getBoolean("Risen") || !battle.chance(SECOND_LIFE_CHANCE)) return false;
        tag.putBoolean("Risen", true);
        foe.setHealth(foe.getMaxHealth() * 0.5F);
        foe.invulnerableTime = 20;
        battle.level.sendParticles(ParticleTypes.SOUL, foe.getX(), foe.getY() + 0.8D, foe.getZ(), 20, 0.3D, 0.6D, 0.3D, 0.05D);
        battle.sound(SoundEvents.ZOMBIE_VILLAGER_CURE, foe.position(), 0.5F, 1.6F);
        return true;
    }

    static void onDeath(Battle battle, Mob foe) {
        CompoundTag tag = FoePower.tag(foe);
        Vec3 at = foe.position();
        if (battle.has(Fx.LAST_DROP) && canAdd(battle)) {
            ZombieCommanderMaggotEntity maggot = ModEntityTypes.COMMANDER_MAGGOT.get().create(battle.level);
            if (maggot != null) {
                maggot.moveTo(at.x, at.y + 0.4D, at.z, foe.getYRot(), 0.0F);
                maggot.setDeltaMovement(0.0D, 0.35D, 0.0D);
                battle.level.addFreshEntity(maggot);
            }
        }
        if (battle.has(Fx.SPLIT) && foe instanceof Zombie && !tag.getBoolean("Half") && !tag.getBoolean("Tiny")) {
            for (int i = 0; i < 2 && canAdd(battle); i++) half(battle, foe, i == 0 ? 0.5D : -0.5D);
        }
        if (battle.has(Fx.STAR_LEGACY) && tag.getInt("Stars") > 0) {
            Mob heir = Battle.nearest(battle.foes().stream().filter(other -> other != foe && FoePower.stars(other) < FoePower.MAX_STARS).toList(), at);
            if (heir != null && heir.distanceToSqr(foe) < 144.0D) {
                FoePower.addStars(heir, tag.getInt("Stars"));
                battle.level.sendParticles(ParticleTypes.WAX_ON, heir.getX(), heir.getY() + heir.getBbHeight(), heir.getZ(), 12, 0.3D, 0.3D, 0.3D, 0.0D);
                battle.sound(SoundEvents.AMETHYST_BLOCK_CHIME, heir.position(), 0.8F, 1.6F);
            }
        }
        if (tag.hasUUID("Pair") && battle.level.getEntity(tag.getUUID("Pair")) instanceof Mob pair && pair.isAlive()) {
            FoePower.tag(pair).putBoolean("Angry", true);
            battle.level.sendParticles(ParticleTypes.ANGRY_VILLAGER, pair.getX(), pair.getY() + pair.getBbHeight() + 0.3D, pair.getZ(), 4, 0.3D, 0.2D, 0.3D, 0.0D);
        }
    }

    private static void half(Battle battle, Mob foe, double side) {
        if (!(foe.getType().create(battle.level) instanceof Mob half)) return;
        half.moveTo(foe.getX() + side, foe.getY(), foe.getZ() - side, foe.getYRot(), 0.0F);
        FoePower.tag(half).putBoolean("Half", true);
        half.setDeltaMovement(side * 0.3D, 0.25D, -side * 0.3D);
        battle.villager.enlist(half);
        battle.sound(SoundEvents.SLIME_BLOCK_BREAK, half.position(), 0.7F, 1.2F);
    }

    static void release(Mob foe) {
        if (!FoePower.isMet(foe)) return;
        CompoundTag tag = FoePower.tag(foe);
        if (tag.contains("Burrow")) surface(foe, tag);
        if (tag.getBoolean("Unseen")) foe.setInvisible(false);
        if (tag.getBoolean("Doll")) foe.setGlowingTag(false);
    }
}
