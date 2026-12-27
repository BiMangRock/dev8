package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.allies.AlliesEntities;
import changmin.changmin_villager_turret.allies.hero.AllySummons;
import changmin.changmin_villager_turret.banners.BannerEntity;
import changmin.changmin_villager_turret.banners.Banners;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.feature.hero.healer_hero.LoveProjectileEntity;
import changmin.changmin_villager_turret.feature.turret.common.TurretOwnership;
import changmin.changmin_villager_turret.feature.turret.goddess_of_flame.GoddessFireballEntity;
import changmin.changmin_villager_turret.feature.turret.store.TurretStoreEntity;
import changmin.changmin_villager_turret.queen.BribedEntity;
import changmin.changmin_villager_turret.queen.QueenEntities;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.rewards.StatueEffects;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.RouletteModule;
import changmin.changmin_villager_turret.roulette.scene.RouletteProp;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** 도우러 오는 것들: 분신, 상점 주민, 여신, 박쥐와 여왕, 작은 악마, 배신한 좀비. 힘이 세진 영웅과 배너와 조각상 */
final class Helpers {

    private static final int COPIES = 3;
    private static final int TRAITORS = 5;
    private static final int VISITOR_LEVEL = 10;
    private static final double PAN_REACH = 5.0D;
    private static final double PAN_DAMAGE = 7.0D;
    private static final double FIRE_REACH = 24.0D;
    private static final float FIRE_DAMAGE = 5.0F;
    private static final int WHOLE_WAVE = 20 * 60 * 30;
    private static final UUID HERO_ID = UUID.nameUUIDFromBytes("cvt_roulette_hero".getBytes());

    private static final Map<Battle, RouletteProp> DEVILS = new WeakHashMap<>();

    private Helpers() {}

    // ── 시작 ──

    static void start(Battle battle) {
        ServerPlayer signer = battle.signer();
        if (battle.has(Fx.THREE_COPIES) && signer != null) copies(battle, signer);
        if (battle.has(Fx.BRAVE_MERCHANT) && stores(battle).isEmpty()) visit(battle, ModEntityTypes.TURRET_STORE.get(), 3.0D, null);
        if (battle.has(Fx.GODDESS_VISIT) && battle.once("Goddess")) goddess(battle);
        if (battle.has(Fx.BAT_OUTING)) for (int i = 0; i < battle.times(Fx.BAT_OUTING); i++) visit(battle, AlliesEntities.GOLDEN_BAT.get(), 3.5D, new CompoundTag());
        if (battle.has(Fx.QUEEN_PURSE)) {
            CompoundTag rich = new CompoundTag();
            rich.putInt("QueenGold", 200);
            visit(battle, QueenEntities.GOLDEN_QUEEN.get(), 4.0D, rich);
        }
        if (battle.has(Fx.WAVING_BANNER)) {
            BannerEntity banner = battle.any(Banners.in(battle.level).stream().filter(other -> !other.isRemoved() && other.distanceToSqr(battle.villager) <= Live.RANGE * Live.RANGE).toList());
            if (banner != null) {
                battle.live.notes.putInt("Banner", banner.kind().ordinal());
                battle.level.sendParticles(ParticleTypes.HAPPY_VILLAGER, banner.getX(), banner.getY() + 1.5D, banner.getZ(), 30, 0.6D, 0.8D, 0.6D, 0.0D);
            }
        }
        if (battle.has(Fx.GOLEM_AWAKE)) StatueEffects.keepGolem(battle.level, battle.villager.position(), WHOLE_WAVE);
    }

    private static void copies(Battle battle, ServerPlayer signer) {
        for (int i = 0; i < COPIES * battle.times(Fx.THREE_COPIES); i++) {
            CopyEntity copy = RouletteModule.COPY.get().create(battle.level);
            if (copy == null) return;
            Vec3 at = battle.around(4.0D, 7.0D);
            copy.moveTo(at.x, at.y, at.z, battle.random.nextFloat() * 360.0F, 0.0F);
            copy.dressAs(signer);
            battle.level.addFreshEntity(copy);
            battle.scenery.puff(at.add(0.0D, 0.5D, 0.0D), 1.0D);
        }
    }

    private static void goddess(Battle battle) {
        for (int i = 0; i < 12; i++) {
            Vec3 at = battle.around(2.5D, 5.0D);
            if (AllySummons.goddessOfFlame(battle.level, at, battle.villager.getYRot()) != null) return;
        }
    }

    /** 한 웨이브만 놀러 오는 손님. 회수하거나 강화할 수 없고, 끝나면 돌아갑니다. */
    private static void visit(Battle battle, EntityType<? extends Mob> type, double distance, @Nullable CompoundTag extra) {
        Mob guest = type.create(battle.level);
        if (guest == null) return;
        if (extra != null) {
            CompoundTag tag = guest.saveWithoutId(new CompoundTag());
            tag.putInt("TurretLevel", VISITOR_LEVEL);
            tag.merge(extra);
            tag.remove("Health");
            tag.remove("UUID");
            guest.load(tag);
            guest.setHealth(guest.getMaxHealth());
        }
        Vec3 at = battle.around(distance, distance + 1.0D);
        guest.moveTo(at.x, at.y, at.z, battle.random.nextFloat() * 360.0F, 0.0F);
        TurretOwnership.setVisitor(guest);
        guest.setPersistenceRequired();
        battle.level.addFreshEntity(guest);
        battle.scenery.puff(at.add(0.0D, 0.5D, 0.0D), 1.4D);
    }

    static List<Mob> visitors(Battle battle) {
        return battle.level.getEntitiesOfClass(Mob.class, battle.villager.getBoundingBox().inflate(Live.RANGE * 1.5D), TurretOwnership::isVisitor);
    }

    private static List<TurretStoreEntity> stores(Battle battle) {
        return battle.level.getEntitiesOfClass(TurretStoreEntity.class, battle.villager.getBoundingBox().inflate(24.0D), LivingEntity::isAlive);
    }

    // ── 매 틱 ──

    static void tick(Battle battle) {
        if (battle.has(Fx.BRAVE_MERCHANT) && battle.age() % 22 == 0) for (TurretStoreEntity store : stores(battle)) pan(battle, store);
        if (battle.has(Fx.HEART_BOMBING) && battle.every(Fx.HEART_BOMBING, 14.0D)) hearts(battle);
        if (battle.has(Fx.BETRAYAL) && battle.age() % 20 == 0 && battle.live.count("Traitors") < TRAITORS * battle.times(Fx.BETRAYAL)) betray(battle);
        if (battle.has(Fx.DEVIL_HELPER)) devil(battle);
        if (battle.has(Fx.HERO_DAY) && battle.age() % 20 == 0) {
            for (LivingEntity hero : battle.level.getEntitiesOfClass(LivingEntity.class, battle.villager.getBoundingBox().inflate(Live.RANGE), Battlefield::isHero)) {
                FoePower.health(hero, HERO_ID, 1.0D);
                Looks.scale(hero, 1.2D);
                battle.level.sendParticles(ParticleTypes.WAX_ON, hero.getX(), hero.getY() + 1.2D, hero.getZ(), 3, 0.4D, 0.7D, 0.4D, 0.0D);
            }
        }
    }

    /** 상점 주민이 다가온 적에게 냄비를 휘두릅니다. */
    private static void pan(Battle battle, TurretStoreEntity store) {
        Looks.badge(store, Look.Badge.BRAVE, true);
        LivingEntity foe = Battle.nearest(Foes.around(battle.level, store.position(), PAN_REACH, 3.0D, true), store.position());
        if (foe == null) return;
        store.swing(InteractionHand.MAIN_HAND);
        battle.scenery.fly(new ItemStack(Items.CAULDRON), store.getEyePosition(), foe.getEyePosition(), 0.6D, 0.3D, 0.5D);
        battle.scenery.later(0.3D, () -> {
            battle.strike(foe, PAN_DAMAGE * battle.times(Fx.BRAVE_MERCHANT));
            foe.knockback(0.9D, store.getX() - foe.getX(), store.getZ() - foe.getZ());
            battle.sound(SoundEvents.ANVIL_LAND, foe.position(), 0.35F, 1.8F);
            battle.level.sendParticles(ParticleTypes.CRIT, foe.getX(), foe.getEyeY(), foe.getZ(), 10, 0.2D, 0.2D, 0.2D, 0.3D);
        });
    }

    /** 하늘에서 하트가 쏟아집니다. 터렛은 낫고 적은 아픕니다. */
    private static void hearts(Battle battle) {
        for (LivingEntity unit : battle.units()) unit.heal(unit.getMaxHealth() * 0.15F * battle.times(Fx.HEART_BOMBING));
        for (int i = 0; i < 16; i++) {
            battle.scenery.later(i * 0.08D, () -> {
                LivingEntity near = battle.random.nextBoolean() ? battle.any(battle.foes()) : battle.any(battle.units());
                LoveProjectileEntity heart = ModEntityTypes.LOVE_PROJECTILE.get().create(battle.level);
                if (near == null || heart == null) return;
                heart.setPos(near.getX() + (battle.random.nextDouble() - 0.5D) * 3.0D, near.getY() + 9.0D + battle.random.nextDouble() * 3.0D, near.getZ() + (battle.random.nextDouble() - 0.5D) * 3.0D);
                heart.setDeltaMovement(0.0D, -0.55D, 0.0D);
                battle.level.addFreshEntity(heart);
            });
        }
        battle.sound(SoundEvents.AMETHYST_BLOCK_CHIME, battle.villager.position(), 2.0F, 0.8F);
    }

    /** 좀비가 우리 편으로 넘어옵니다. */
    private static void betray(Battle battle) {
        Mob foe = battle.any(battle.foes().stream().filter(mob -> !FoePower.tag(mob).contains("Burrow") && !FoePower.tag(mob).getBoolean("Coward")
                && mob.distanceToSqr(battle.villager) < 300.0D && BribedEntity.canBribe(mob)).toList());
        if (foe == null) return;
        Looks.set(foe, Look.PLAIN);
        BribedEntity ally = BribedEntity.turn(battle.level, foe, WHOLE_WAVE);
        if (ally == null) return;
        battle.live.add("Traitors", 1);
        Looks.badge(ally, Look.Badge.BETRAYED, true);
        battle.say("betrayal", ChatFormatting.GREEN);
    }

    /** 작은 악마가 떠다니며 불을 던집니다. */
    private static void devil(Battle battle) {
        RouletteProp devil = DEVILS.get(battle);
        if (devil == null || devil.isRemoved()) {
            Vec3 at = battle.villager.position().add(Vec3.directionFromRotation(0.0F, battle.villager.yBodyRot + 110.0F).scale(2.2D)).add(0.0D, 2.6D, 0.0D);
            RouletteProp fresh = battle.scenery.devil(at, battle.villager.yBodyRot, 0.55D, player -> battle.sound(SoundEvents.WITCH_CELEBRATE, at, 0.6F, 1.7F));
            DEVILS.put(battle, fresh);
            return;
        }
        if (!battle.every(Fx.DEVIL_HELPER, 1.6D / battle.times(Fx.DEVIL_HELPER))) return;
        LivingEntity foe = Battle.nearest(battle.foes().stream().filter(mob -> mob.distanceToSqr(devil) < FIRE_REACH * FIRE_REACH && !mob.isInvulnerable()).toList(), devil.position());
        if (foe == null) return;
        Vec3 way = foe.position().subtract(devil.position());
        devil.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
        battle.scenery.play(devil, "snap", "idle");
        battle.scenery.later(0.4D, () -> {
            if (devil.isRemoved() || !foe.isAlive()) return;
            GoddessFireballEntity fire = new GoddessFireballEntity(battle.level, battle.villager, FIRE_DAMAGE);
            Vec3 from = devil.position().add(0.0D, 0.9D, 0.0D);
            fire.setPos(from.x, from.y, from.z);
            Vec3 aim = foe.getBoundingBox().getCenter().subtract(from);
            fire.shoot(aim.x, aim.y, aim.z, 1.3F, 0.0F);
            battle.level.addFreshEntity(fire);
            battle.sound(SoundEvents.BLAZE_SHOOT, from, 0.8F, 1.4F);
        });
    }

    // ── 끝 ──

    static void stop(Battle battle) {
        DEVILS.remove(battle);
        visitors(battle).forEach(guest -> {
            battle.level.sendParticles(ParticleTypes.CLOUD, guest.getX(), guest.getY() + 1.0D, guest.getZ(), 30, 0.5D, 0.8D, 0.5D, 0.05D);
            guest.discard();
        });
        battle.level.getEntitiesOfClass(CopyEntity.class, battle.villager.getBoundingBox().inflate(Live.RANGE * 1.5D)).forEach(CopyEntity::vanish);
        battle.level.getEntitiesOfClass(BribedEntity.class, battle.villager.getBoundingBox().inflate(Live.RANGE * 1.5D), BribedEntity::isTraitor).forEach(BribedEntity::leaveSoon);
        stores(battle).forEach(store -> Looks.set(store, Look.PLAIN));
        for (LivingEntity hero : battle.level.getEntitiesOfClass(LivingEntity.class, battle.villager.getBoundingBox().inflate(Live.RANGE), Battlefield::isHero)) {
            FoePower.health(hero, HERO_ID, 0.0D);
            Looks.scale(hero, 1.0D);
        }
    }
}
