package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.util.Shuffle;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.registry.ModEffects;
import changmin.changmin_villager_turret.roulette.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 적이 손해 보는 것들: 겁쟁이, 미끄러운 발, 집안싸움, 폭죽, 줄초상 */
final class FoeWeakness {

    private static final double COWARD_CHANCE = 0.2D;
    private static final double AWAY = 30.0D;
    private static final double TRIP_CHANCE = 0.006D;
    private static final int TRIP_TICKS = 24;
    private static final int RAGE_TICKS = 140;
    private static final double FIREWORK_RADIUS = 3.0D;
    private static final double FIREWORK_DAMAGE = 6.0D;
    private static final double FUNERAL_RADIUS = 6.0D;
    private static final double FUNERAL_SHARE = 0.4D;

    private FoeWeakness() {}

    static void meet(Battle battle, Mob foe, CompoundTag tag) {
        if (Foes.isBoss(foe) || tag.getBoolean("Guest") || !battle.has(Fx.COWARD_ZOMBIES) || !battle.chance(COWARD_CHANCE)) return;
        tag.putBoolean("Coward", true);
        foe.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        foe.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        Looks.badge(foe, Look.Badge.COWARD, true);
    }

    static void tick(Battle battle) {
        if (battle.has(Fx.INFIGHTING) && battle.every(Fx.INFIGHTING, 15.0D)) fight(battle);
        if (!battle.has(Fx.COWARD_ZOMBIES) && !battle.has(Fx.SLIPPERY_FEET)) return;
        for (Mob foe : battle.foes()) {
            if (!FoePower.isMet(foe)) continue;
            CompoundTag tag = FoePower.tag(foe);
            if (tag.getBoolean("Coward")) flee(battle, foe);
            if (battle.has(Fx.SLIPPERY_FEET)) slip(battle, foe, tag);
        }
    }

    private static void flee(Battle battle, Mob foe) {
        foe.setTarget(null);
        Vec3 away = foe.position().subtract(battle.villager.position()).multiply(1.0D, 0.0D, 1.0D);
        if (away.lengthSqr() > AWAY * AWAY || foe.tickCount > 600) {
            battle.level.sendParticles(ParticleTypes.POOF, foe.getX(), foe.getY() + 0.8D, foe.getZ(), 12, 0.3D, 0.5D, 0.3D, 0.02D);
            foe.discard();
            return;
        }
        if (foe.tickCount % 10 != 0) return;
        Vec3 to = foe.position().add((away.lengthSqr() < 0.1D ? new Vec3(1.0D, 0.0D, 0.0D) : away.normalize()).scale(10.0D));
        Vec3 ground = battle.surface(to.x, to.z);
        foe.getNavigation().moveTo(ground.x, ground.y, ground.z, 1.4D);
        battle.level.sendParticles(ParticleTypes.SPLASH, foe.getX(), foe.getY() + foe.getBbHeight(), foe.getZ(), 4, 0.2D, 0.1D, 0.2D, 0.0D);
    }

    private static void slip(Battle battle, Mob foe, CompoundTag tag) {
        int left = tag.getInt("Trip");
        if (left > 0) {
            tag.putInt("Trip", left - 1);
            Foes.hold(foe);
            return;
        }
        if (Foes.isBoss(foe) || !foe.onGround() || foe.isNoAi() || foe.getDeltaMovement().horizontalDistanceSqr() < 0.0004D || !battle.chance(TRIP_CHANCE)) return;
        tag.putInt("Trip", TRIP_TICKS);
        Vec3 slide = foe.getDeltaMovement().multiply(1.0D, 0.0D, 1.0D).normalize().scale(0.35D);
        foe.setDeltaMovement(slide.x, 0.22D, slide.z);
        foe.hasImpulse = true;
        foe.hurt(foe.damageSources().fall(), 1.0F);
        battle.sound(SoundEvents.SLIME_SQUISH, foe.position(), 0.7F, 1.6F);
        battle.level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.YELLOW_WOOL.defaultBlockState()), foe.getX(), foe.getY() + 0.1D, foe.getZ(), 10, 0.3D, 0.05D, 0.3D, 0.1D);
    }

    /** 몇 마리가 분노에 걸려 서로 싸웁니다. */
    private static void fight(Battle battle) {
        List<Mob> foes = new ArrayList<>(battle.foes().stream().filter(foe -> !Foes.isBoss(foe)).toList());
        if (foes.size() < 2) return;
        Shuffle.shuffle(foes, battle.random);
        List<Mob> raging = List.copyOf(foes.subList(0, Math.min(foes.size(), 4 * battle.times(Fx.INFIGHTING))));
        for (Mob foe : raging) {
            foe.addEffect(new MobEffectInstance(ModEffects.RAGE.get(), RAGE_TICKS));
            Looks.badge(foe, Look.Badge.FEVER, true);
        }
        battle.scenery.later(RAGE_TICKS / 20.0D, () -> raging.forEach(foe -> Looks.badge(foe, Look.Badge.FEVER, false)));
        battle.say("infighting", ChatFormatting.GREEN);
    }

    static void onDeath(Battle battle, Mob foe) {
        Vec3 at = foe.position().add(0.0D, foe.getBbHeight() * 0.5D, 0.0D);
        if (battle.has(Fx.FIREWORK_ZOMBIES)) {
            battle.scenery.later(0.25D, () -> {
                battle.level.sendParticles(ParticleTypes.FIREWORK, at.x, at.y + 0.4D, at.z, 40, 0.1D, 0.1D, 0.1D, 0.22D);
                battle.level.sendParticles(ParticleTypes.FLASH, at.x, at.y + 0.4D, at.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                battle.sound(SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, at, 1.2F, 0.9F + battle.random.nextFloat() * 0.3F);
                Foes.around(battle.level, at.add(0.0D, -1.0D, 0.0D), FIREWORK_RADIUS, 3.0D, true).forEach(other -> battle.strike(other, FIREWORK_DAMAGE * battle.times(Fx.FIREWORK_ZOMBIES)));
            });
        }
        // 줄초상이 줄초상을 부르면 한 마리로 끝나 버리므로 한 번만 번집니다
        if (!battle.has(Fx.CHAIN_FUNERAL) || FoePower.is(foe, "Mourned")) return;
        for (Mob kin : List.copyOf(battle.foes())) {
            if (kin == foe || kin.getType() != foe.getType() || kin.distanceToSqr(foe) > FUNERAL_RADIUS * FUNERAL_RADIUS) continue;
            FoePower.tag(kin).putBoolean("Mourned", true);
            battle.strike(kin, kin.getMaxHealth() * FUNERAL_SHARE * (Foes.isBoss(kin) ? 0.2D : 1.0D));
            if (kin.isAlive()) FoePower.tag(kin).remove("Mourned");
            battle.level.sendParticles(ParticleTypes.SOUL, kin.getX(), kin.getY() + 1.0D, kin.getZ(), 8, 0.3D, 0.4D, 0.3D, 0.03D);
        }
    }
}
