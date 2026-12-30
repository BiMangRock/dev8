package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.feature.zombie.RetiredMobs;
import changmin.changmin_villager_turret.combat.Fields;
import changmin.changmin_villager_turret.combat.ShotKind;
import changmin.changmin_villager_turret.feature.zombie.demon1.Demon1BatEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.scene.RouletteProp;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** 불청객: 웨이브에 끼어드는 다른 적들 */
final class Guests {

    private static final int FLAG_HEALTH = 6;
    /** 커맨더가 꽂은 깃발 */
    private static final Map<Battle, Flag> FLAGS = new WeakHashMap<>();

    private static final class Flag {
        private final RouletteProp prop;
        private int health = FLAG_HEALTH;

        private Flag(RouletteProp prop) {
            this.prop = prop;
        }
    }

    private Guests() {}

    static boolean isRallied(Battle battle) {
        return FLAGS.containsKey(battle);
    }

    /** 싸움이 시작되고 이만큼 지난 순간에 한 번 */
    private static boolean at(Battle battle, Fx fx, double seconds) {
        return battle.has(fx) && battle.age() >= seconds * 20.0D && battle.once("Came" + fx);
    }

    static void tick(Battle battle) {
        if (battle.age() % 20 == 0) {
            if (at(battle, Fx.MEDICS, 12.0D)) for (int i = 0; i < 2 * battle.times(Fx.MEDICS); i++) come(battle, ModEntityTypes.HEALER_ZOMBIE.get(), 0);
            if (at(battle, Fx.FIVE_STAR, 18.0D)) fiveStar(battle);
            if (at(battle, Fx.ASSASSIN_MARK, 15.0D)) for (int i = 0; i < 1 + battle.times(Fx.ASSASSIN_MARK); i++) mark(come(battle, ModEntityTypes.ASSASSIN2.get(), 0));
            if (at(battle, Fx.CREAKING_WOODS, 15.0D)) for (int i = 0; i < 4; i++) come(battle, ModEntityTypes.CREAKING.get(), 0);
            if (at(battle, Fx.FALLEN_SKY, 22.0D)) for (int i = 0; i < battle.times(Fx.FALLEN_SKY); i++) come(battle, ModEntityTypes.RAGED_ANGEL_ZOMBIE.get(), 0);
            if (at(battle, Fx.COMMANDER_FLAG, 20.0D)) commander(battle);
            if (at(battle, Fx.APOSTLE_PRAYER, 20.0D)) apostle(battle);
            if (at(battle, Fx.UNINVITED_BOSS, 40.0D)) boss(battle, null);
            if (at(battle, Fx.BOSS_BROTHERS, 40.0D)) boss(battle, boss(battle, null));
            if (battle.has(Fx.ASSASSIN_MARK)) hunt(battle);
        }
        if (battle.has(Fx.MAGGOT_FIELD) && battle.every(Fx.MAGGOT_FIELD, 18.0D)) nest(battle);
        if (battle.has(Fx.BAT_CLOUD) && battle.every(Fx.BAT_CLOUD, 20.0D)) bats(battle);
        if (battle.has(Fx.APOSTLE_PRAYER) && battle.every(Fx.APOSTLE_PRAYER, 20.0D)) pray(battle);
        flag(battle);
    }

    /** 주민 둘레에 나타납니다. */
    @Nullable
    static Mob come(Battle battle, EntityType<? extends Mob> type, int stars) {
        if (RetiredMobs.isRetired(type)) return null;
        Mob guest = type.create(battle.level);
        if (guest == null) return null;
        Vec3 at = battle.around(11.0D, 15.0D);
        guest.moveTo(at.x, at.y, at.z, battle.random.nextFloat() * 360.0F, 0.0F);
        guest.finalizeSpawn(battle.level, battle.level.getCurrentDifficultyAt(guest.blockPosition()), MobSpawnType.EVENT, null, null);
        FoePower.tag(guest).putBoolean("Guest", true);
        if (!battle.villager.enlist(guest)) return null;
        if (stars > 0) FoePower.addStars(guest, stars);
        battle.level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.8D, at.z, 20, 0.4D, 0.7D, 0.4D, 0.02D);
        battle.sound(SoundEvents.EVOKER_PREPARE_SUMMON, at, 0.7F, 0.8F);
        return guest;
    }

    private static void fiveStar(Battle battle) {
        for (int i = 0; i < battle.times(Fx.FIVE_STAR); i++) {
            Mob leader = come(battle, EntityType.HUSK, FoePower.MAX_STARS);
            if (leader == null) continue;
            for (int k = 0; k < 4; k++) {
                Mob guard = come(battle, EntityType.ZOMBIE, 2);
                if (guard != null) guard.teleportTo(leader.getX() + (k % 2 == 0 ? 1.4D : -1.4D), leader.getY(), leader.getZ() + (k < 2 ? 1.4D : -1.4D));
            }
        }
        battle.say("five_star", ChatFormatting.RED);
    }

    // ── 암살자 ──

    private static void mark(@Nullable Mob assassin) {
        if (assassin != null) FoePower.tag(assassin).putBoolean("Hunts", true);
    }

    /** 가장 약한 터렛만 노립니다. */
    private static void hunt(Battle battle) {
        LivingEntity weakest = battle.turrets().stream().min(Comparator.comparingDouble(LivingEntity::getHealth)).orElse(null);
        if (weakest == null) return;
        boolean hunted = false;
        for (Mob foe : battle.foes()) {
            if (!FoePower.is(foe, "Hunts")) continue;
            foe.setTarget(weakest);
            hunted = true;
        }
        if (hunted) battle.level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, weakest.getX(), weakest.getY() + weakest.getBbHeight() + 0.8D, weakest.getZ(), 2, 0.15D, 0.1D, 0.15D, 0.0D);
    }

    // ── 보스 ──

    @Nullable
    private static Mob boss(Battle battle, @Nullable Mob brother) {
        Mob boss = come(battle, ModEntityTypes.ZOMBIE_BOSS.get(), 0);
        if (boss != null && brother != null) {
            FoePower.tag(boss).putUUID("Pair", brother.getUUID());
            FoePower.tag(brother).putUUID("Pair", boss.getUUID());
        }
        battle.say("boss", ChatFormatting.RED);
        return boss;
    }

    private static void apostle(Battle battle) {
        Mob apostle = come(battle, ModEntityTypes.APOSTLE_OF_THE_END.get(), 0);
        if (apostle == null) return;
        Vec3 at = battle.around(20.0D, 24.0D);
        apostle.teleportTo(at.x, at.y, at.z);
        FoePower.tag(apostle).putBoolean("Prays", true);
        battle.say("apostle", ChatFormatting.RED);
    }

    private static void pray(Battle battle) {
        for (Mob foe : List.copyOf(battle.foes())) {
            if (!FoePower.is(foe, "Prays")) continue;
            Mob angel = come(battle, ModEntityTypes.ANGEL_ZOMBIE.get(), 0);
            if (angel == null) return;
            angel.teleportTo(foe.getX() + 1.5D, foe.getY() + 2.0D, foe.getZ());
            battle.level.sendParticles(ParticleTypes.END_ROD, foe.getX(), foe.getY() + 2.0D, foe.getZ(), 16, 0.5D, 0.5D, 0.5D, 0.05D);
        }
    }

    // ── 구더기와 박쥐 ──

    /** 알집이 돋았다가 터지면 구더기가 기어 나옵니다. */
    private static void nest(Battle battle) {
        for (int i = 0; i < 1 + battle.times(Fx.MAGGOT_FIELD); i++) {
            LivingEntity unit = battle.any(battle.units());
            if (unit == null) return;
            Vec3 at = battle.surface(unit.getX() + (battle.random.nextDouble() - 0.5D) * 8.0D, unit.getZ() + (battle.random.nextDouble() - 0.5D) * 8.0D);
            Fields.open(battle.level, ShotKind.MAGGOT, 1, at, null, Vec3.ZERO, battle.any(battle.foes()));
        }
    }

    private static void bats(Battle battle) {
        Mob shooter = battle.any(battle.foes());
        List<LivingEntity> units = battle.units();
        if (shooter == null || units.isEmpty()) return;
        battle.sound(SoundEvents.BAT_TAKEOFF, battle.villager.position(), 1.5F, 0.6F);
        Vec3 from = battle.around(12.0D, 14.0D).add(0.0D, 9.0D, 0.0D);
        for (int i = 0; i < 7; i++) {
            battle.scenery.later(i * 0.25D, () -> {
                LivingEntity unit = battle.any(battle.units());
                if (unit == null || !shooter.isAlive()) return;
                Demon1BatEntity bat = new Demon1BatEntity(battle.level, shooter, unit);
                bat.moveTo(from.x + battle.random.nextDouble() * 3.0D, from.y + battle.random.nextDouble() * 2.0D, from.z + battle.random.nextDouble() * 3.0D);
                battle.level.addFreshEntity(bat);
            });
        }
    }

    // ── 커맨더의 깃발 ──

    private static void commander(Battle battle) {
        Mob commander = come(battle, ModEntityTypes.ZOMBIE_COMMANDER.get(), 0);
        if (commander == null) return;
        Vec3 at = battle.around(8.0D, 10.0D);
        RouletteProp[] prop = new RouletteProp[1];
        prop[0] = battle.scenery.icon(Fx.COMMANDER_FLAG, at.add(0.0D, 3.1D, 0.0D), 0.9D);
        RouletteProp pole = battle.scenery.flag(at, player -> {
            Flag flag = FLAGS.get(battle);
            if (flag == null) return;
            battle.sound(SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, at, 0.8F, 1.2F);
            battle.level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 1.0D, at.z, 8, 0.3D, 0.5D, 0.3D, 0.1D);
            if (--flag.health <= 0) down(battle, prop[0]);
        });
        FLAGS.put(battle, new Flag(pole));
        FoePower.tag(commander).putBoolean("Flags", true);
        battle.say("flag", ChatFormatting.RED);
    }

    private static void flag(Battle battle) {
        Flag flag = FLAGS.get(battle);
        if (flag == null || battle.age() % 20 != 0) return;
        Vec3 at = flag.prop.position();
        battle.level.sendParticles(ParticleTypes.ANGRY_VILLAGER, at.x, at.y + 2.4D, at.z, 2, 0.5D, 0.2D, 0.5D, 0.0D);
        if (battle.foes().stream().noneMatch(foe -> FoePower.is(foe, "Flags")) && battle.age() % 100 == 0) flag.health--;
    }

    private static void down(Battle battle, RouletteProp icon) {
        Flag flag = FLAGS.remove(battle);
        if (flag == null) return;
        battle.scenery.puff(flag.prop.position().add(0.0D, 0.6D, 0.0D), 1.2D);
        flag.prop.discard();
        icon.discard();
        battle.say("flag_down", ChatFormatting.GREEN);
    }

    static void forget(Battle battle) {
        FLAGS.remove(battle);
    }
}
