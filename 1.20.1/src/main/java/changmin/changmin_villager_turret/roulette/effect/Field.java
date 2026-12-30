package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.combat.fx.FxAction;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.scene.RouletteProp;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** 싸움터에 벌어지는 일: 늪, 불덩이 비, 구경하는 악마, 항아리, 에메랄드를 줍는 작은 악마 */
final class Field {

    private static final int JAR_HEALTH = 60;
    private static final double SWAMP_RADIUS = 2.6D;
    private static final double SWAMP_SECONDS = 5.8D;
    private static final double WARN_SECONDS = 1.5D;

    private static final Map<Battle, Field> OPEN = new WeakHashMap<>();

    private final Battle battle;
    private final List<Vec3> swamps = new ArrayList<>();
    private RouletteProp jar;
    private RouletteProp watcher;
    private RouletteProp thief;
    private boolean thiefBusy;

    private Field(Battle battle) {
        this.battle = battle;
    }

    static void tick(Battle battle) {
        OPEN.computeIfAbsent(battle, Field::new).step();
    }

    static void forget(Battle battle) {
        OPEN.remove(battle);
    }

    private void step() {
        if (this.battle.has(Fx.STICKY_GROUND)) this.sticky();
        if (this.battle.has(Fx.FIRE_RAIN) && this.battle.every(Fx.FIRE_RAIN, 3.0D)) for (int i = 0; i < 1 + this.battle.times(Fx.FIRE_RAIN); i++) this.fire();
        if (this.battle.has(Fx.DEVIL_WATCH)) this.watch();
        if (this.battle.has(Fx.GUARD_JAR)) this.guard();
        if (this.battle.has(Fx.GREEDY_DEVIL)) this.steal();
    }

    // ── 끈적한 땅 ──

    private void sticky() {
        if (this.swamps.isEmpty()) for (int i = 0; i < 4 + 2 * this.battle.times(Fx.STICKY_GROUND); i++) this.swamps.add(this.battle.around(3.0D, 14.0D));
        int age = this.battle.age();
        if (age % (int) (SWAMP_SECONDS * 20.0D) == 1) {
            // 해치지 않는 독 웅덩이의 그림만 빌립니다
            for (Vec3 at : this.swamps) FxEntity.once(this.battle.level, "toxic_bloom", at, 0.0F, SWAMP_SECONDS, null, FxAction.NONE).spawn();
        }
        if (age % 5 != 0) return;
        for (ServerPlayer player : this.battle.players()) {
            if (player.isCreative() || this.swamps.stream().noneMatch(at -> at.distanceToSqr(player.position()) < SWAMP_RADIUS * SWAMP_RADIUS)) continue;
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3, false, false, true));
            this.battle.level.sendParticles(ParticleTypes.ITEM_SLIME, player.getX(), player.getY() + 0.1D, player.getZ(), 5, 0.3D, 0.05D, 0.3D, 0.05D);
        }
    }

    // ── 하늘에서 떨어지는 것 ──

    private void fire() {
        List<LivingEntity> near = new ArrayList<>(this.battle.units());
        near.addAll(this.battle.players());
        LivingEntity target = this.battle.any(near);
        Vec3 at = this.battle.surface(target.getX() + (this.battle.random.nextDouble() - 0.5D) * 7.0D, target.getZ() + (this.battle.random.nextDouble() - 0.5D) * 7.0D);
        this.drop(at, 2.2D, 6.0D, new ItemStack(Items.FIRE_CHARGE), ParticleTypes.FLAME, at.add(3.0D, 16.0D, 2.0D), true);
    }

    /** 떨어질 자리가 먼저 빛나고, 잠시 뒤에 떨어집니다. */
    private void drop(Vec3 at, double radius, double damage, ItemStack thing, ParticleOptions glow, Vec3 from, boolean burns) {
        for (int i = 0; i < 5; i++) {
            this.battle.scenery.later(i * WARN_SECONDS / 5.0D, () -> {
                for (int k = 0; k < 18; k++) {
                    double angle = k * Math.PI / 9.0D;
                    this.battle.level.sendParticles(glow, at.x + Math.cos(angle) * radius, at.y + 0.1D, at.z + Math.sin(angle) * radius, 1, 0.0D, 0.02D, 0.0D, 0.0D);
                }
            });
        }
        double fall = 0.6D;
        this.battle.scenery.later(WARN_SECONDS - fall, () -> this.battle.scenery.fly(thing, from, at, 2.2D, fall, 0.0D));
        this.battle.scenery.later(WARN_SECONDS, () -> {
            this.battle.level.sendParticles(burns ? ParticleTypes.LAVA : ParticleTypes.CRIT, at.x, at.y + 0.2D, at.z, 16, 0.7D, 0.1D, 0.7D, 0.2D);
            this.battle.level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5D, at.z, 2, 0.6D, 0.2D, 0.6D, 0.0D);
            this.battle.sound(burns ? SoundEvents.GENERIC_EXPLODE : SoundEvents.TRIDENT_HIT_GROUND, at, 0.9F, burns ? 1.4F : 0.8F);
            for (LivingEntity friend : Foes.around(this.battle.level, at, radius, 3.0D, false)) {
                friend.hurt(burns ? friend.damageSources().inFire() : friend.damageSources().magic(), (float) damage);
                if (burns) friend.setSecondsOnFire(2);
            }
        });
    }

    private void watch() {
        if (this.watcher == null || this.watcher.isRemoved()) {
            Vec3 at = this.battle.around(9.0D, 11.0D);
            this.watcher = this.battle.scenery.devil(at, this.facing(at), 1.1D, player -> this.battle.sound(SoundEvents.WITCH_CELEBRATE, at, 0.7F, 1.2F));
        }
        if (!this.battle.every(Fx.DEVIL_WATCH, 9.0D)) return;
        List<LivingEntity> near = new ArrayList<>(this.battle.units());
        near.addAll(this.battle.players());
        LivingEntity target = this.battle.any(near);
        Vec3 at = this.battle.surface(target.getX(), target.getZ());
        this.battle.scenery.play(this.watcher, "snap", "idle");
        this.battle.sound(SoundEvents.WITCH_CELEBRATE, this.watcher.position(), 0.8F, 0.9F);
        this.drop(at, 1.8D, 9.0D, new ItemStack(Items.TRIDENT), ParticleTypes.CRIMSON_SPORE, this.watcher.position().add(0.0D, 2.0D, 0.0D), false);
        for (int i = 0; i < 4; i++) this.battle.scenery.later(i * 0.35D, () -> this.battle.level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.1D, at.z, 16, 0.9D, 0.02D, 0.9D, 0.0D));
    }

    private float facing(Vec3 at) {
        Vec3 way = this.battle.villager.position().subtract(at);
        return (float) Math.toDegrees(Math.atan2(-way.x, way.z));
    }

    // ── 항아리 ──

    private void guard() {
        if (this.battle.live.notes.getBoolean("JarBroken")) return;
        if (!this.battle.live.notes.contains("Jar")) this.battle.live.notes.putInt("Jar", JAR_HEALTH);
        if (this.jar == null || this.jar.isRemoved()) {
            Vec3 at = this.battle.around(4.5D, 6.0D);
            this.jar = this.battle.scenery.model("devil_bank", at, this.facing(at) + 180.0F, 1.3D, player -> {});
            this.label();
        }
        if (this.battle.age() % 20 != 0) return;
        Vec3 at = this.jar.position();
        // 가까이 온 적은 항아리부터 두드립니다
        int hits = (int) this.battle.foes().stream().filter(foe -> foe.distanceToSqr(at) < 9.0D).peek(foe -> foe.swing(InteractionHand.MAIN_HAND)).count();
        this.battle.foes().stream().filter(foe -> foe.distanceToSqr(at) < 144.0D && (foe.getId() + this.battle.age() / 20) % 3 == 0 && foe.distanceToSqr(at) >= 6.0D)
                .forEach(foe -> foe.getNavigation().moveTo(at.x, at.y, at.z, 1.1D));
        if (hits == 0) return;
        this.battle.live.add("Jar", -hits);
        this.battle.sound(SoundEvents.CALCITE_HIT, at, 0.8F, 0.8F);
        this.battle.level.sendParticles(ParticleTypes.CRIT, at.x, at.y + 0.6D, at.z, 6, 0.3D, 0.3D, 0.3D, 0.1D);
        this.label();
        if (this.battle.live.count("Jar") > 0) return;
        this.battle.live.notes.putBoolean("JarBroken", true);
        this.battle.scenery.puff(at.add(0.0D, 0.4D, 0.0D), 1.2D);
        this.battle.sound(SoundEvents.GLASS_BREAK, at, 1.4F, 0.6F);
        this.battle.say("jar_broken", ChatFormatting.RED);
        this.jar.discard();
    }

    private void label() {
        this.battle.scenery.label(this.jar, this.battle.text("jar", Math.max(0, this.battle.live.count("Jar")), JAR_HEALTH).withStyle(ChatFormatting.GOLD));
    }

    // ── 욕심쟁이 악마 ──

    private void steal() {
        if (this.battle.age() % 20 != 0 || this.thiefBusy) return;
        ItemEntity loot = this.battle.level.getEntitiesOfClass(ItemEntity.class, this.battle.villager.getBoundingBox().inflate(24.0D),
                item -> item.isAlive() && item.onGround() && item.tickCount > 40 && item.getItem().is(Items.EMERALD)).stream().findAny().orElse(null);
        if (loot == null) return;
        if (this.thief == null || this.thief.isRemoved()) {
            Vec3 at = this.battle.around(7.0D, 9.0D);
            this.thief = this.battle.scenery.devil(at, this.facing(at), 0.5D, this::catchThief);
        }
        this.thiefBusy = true;
        this.battle.scenery.move(this.thief, loot.position(), 1.4D, 0.8D);
        this.battle.scenery.later(1.5D, () -> {
            this.thiefBusy = false;
            if (this.thief.isRemoved() || !loot.isAlive()) return;
            this.battle.live.add("Stolen", loot.getItem().getCount());
            this.battle.level.sendParticles(ParticleTypes.WAX_ON, loot.getX(), loot.getY() + 0.3D, loot.getZ(), 6, 0.2D, 0.2D, 0.2D, 0.0D);
            this.battle.sound(SoundEvents.ITEM_PICKUP, loot.position(), 0.6F, 0.6F);
            this.battle.sound(SoundEvents.WITCH_CELEBRATE, loot.position(), 0.5F, 1.8F);
            loot.discard();
        });
    }

    /** 때리면 훔친 것을 떨어뜨리고 달아납니다. */
    private void catchThief(ServerPlayer player) {
        int stolen = this.battle.live.count("Stolen");
        this.battle.live.notes.putInt("Stolen", 0);
        Vec3 at = this.thief.position();
        while (stolen > 0) {
            int count = Math.min(64, stolen);
            stolen -= count;
            this.battle.level.addFreshEntity(new ItemEntity(this.battle.level, player.getX(), player.getY() + 0.3D, player.getZ(), new ItemStack(Items.EMERALD, count)));
        }
        this.battle.scenery.puff(at, 0.7D);
        this.battle.sound(SoundEvents.WITCH_HURT, at, 0.7F, 1.7F);
        this.thief.discard();
    }
}
