package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.effects.ModParticles;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Combo.Act;
import changmin.changmin_villager_turret.combat.Combo.Cue;
import changmin.changmin_villager_turret.combat.Combo.Role;
import changmin.changmin_villager_turret.combat.Combo.Touch;
import changmin.changmin_villager_turret.combat.fx.FxAction;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.SummonedBeeEntity;
import changmin.changmin_villager_turret.feature.turret.golem.GuardianIronGolem;
import changmin.changmin_villager_turret.feature.turret.golem.IronGolemTurretEntity;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.roulette.effect.ComboPower;
import changmin.changmin_villager_turret.roulette.effect.Rules;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * 조합 공격. 적의 몸에 최근 닿은 것을 기억해 두었다가, 짝이 맞는 다른 것이 닿으면 터뜨립니다.
 * 터지는 모습은 효과 모델 "combo/이름"이고, 둘레의 적은 도안에 있던 적의 움직임을 그대로 따릅니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class Combos {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String MARKS = "cvt_combo_marks";
    private static final String REST = "cvt_combo_rest";

    /** 이 안에 있는 적이 함께 휘말립니다. */
    private static final double REACH = 6.0D;
    /** 도안의 적 자리에서 이보다 멀면 그 자리로 데려가지 않습니다. */
    private static final double CAST_REACH = 5.0D;
    /** 치유받은 아군과 맞은 적이 이 안에 있으면 만난 것으로 칩니다. */
    private static final double HEAL_REACH = 6.0D;
    private static final double SPLASH = 2.5D;
    private static final double APART = 6.0D;
    /** 자리를 옮겨야 하는 동작은 이만큼 미리 다가가기 시작합니다. */
    private static final double LEAD = 0.7D;

    private static final double HURT = 3.0D;
    private static final double ZAP = 5.0D;
    private static final double BLAST = 12.0D;
    private static final double DROP = 8.0D;
    private static final double CHILL = 2.0D;
    private static final double SICK = 1.0D;

    private static final Set<LivingEntity> MARKED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<ServerLevel, List<FxEntity>> OPEN = new WeakHashMap<>();
    private static final Map<ServerLevel, Long> LAST = new WeakHashMap<>();

    private Combos() {}

    // ───────────────────── 짝 맞추기 ─────────────────────

    /** 투사체가 몸에 닿았습니다. 조합이 터졌으면 true */
    static boolean onTouch(ServerLevel level, ShotKind kind, LivingEntity body, Vec3 motion, @Nullable Entity owner) {
        Touch touch = Touch.of(kind);
        return touch != null && onTouch(level, touch, body, motion, owner);
    }

    /** 벌, 철골렘, 탱커가 직접 때렸을 때 */
    static boolean onMelee(ServerLevel level, Entity attacker, LivingEntity body) {
        Touch touch = attacker instanceof SummonedBeeEntity ? Touch.BEE
                : attacker instanceof GuardianIronGolem || attacker instanceof IronGolemTurretEntity || attacker instanceof TankerTurretEntity ? Touch.PUNCH : null;
        return touch != null && onTouch(level, touch, body, body.position().subtract(attacker.position()), attacker);
    }

    static boolean onTouch(ServerLevel level, Touch touch, LivingEntity body, Vec3 motion, @Nullable Entity owner) {
        if (!CombatConfig.COMBOS.get() || !(touch == Touch.HEART ? Foes.isAlly(body) : Foes.isEnemy(body)) || Frozen.isForever(body)) return false;
        boolean opened = touch == Touch.HEART ? meetHealed(level, body, owner) : meet(level, touch, body, motion, owner);
        if (opened) return true;
        mark(level, body, touch);
        if (touch == Touch.WATER) {
            for (LivingEntity near : Foes.around(level, body.position(), SPLASH, 2.5D, true)) mark(level, near, touch);
        }
        return false;
    }

    /** 적이 맞았을 때: 그 몸에 남은 것, 도발하는 탱커, 옆의 치유받은 아군 차례로 짝을 찾습니다. */
    private static boolean meet(ServerLevel level, Touch touch, LivingEntity foe, Vec3 motion, @Nullable Entity owner) {
        if (!isReady(level, foe)) return false;
        for (Combo combo : Combo.values()) {
            Touch other = combo.partner(touch);
            if (other == null || other == Touch.HEART || other == Touch.TAUNT || !has(level, foe, other)) continue;
            return begin(level, combo, foe.position(), direction(foe, motion, owner), foe, owner);
        }
        if (touch == Touch.BOLT) {
            TankerTurretEntity tanker = nearest(level.getEntitiesOfClass(TankerTurretEntity.class, foe.getBoundingBox().inflate(4.0D), TankerTurretEntity::getIsTaunting), foe);
            if (tanker != null) return begin(level, Combo.SHIELD, tanker.position(), foe.position().subtract(tanker.position()), foe, tanker);
        }
        LivingEntity friend = nearest(level.getEntitiesOfClass(LivingEntity.class, foe.getBoundingBox().inflate(HEAL_REACH),
                ally -> Foes.isAlly(ally) && has(level, ally, Touch.HEART)), foe);
        if (friend != null) {
            for (Combo combo : Combo.values()) if (combo.partner(touch) == Touch.HEART) return beginHealing(level, combo, friend, foe, owner);
        }
        return false;
    }

    /** 아군이 치유받았을 때: 옆에 있는 적의 몸에 남은 것과 만납니다. */
    private static boolean meetHealed(ServerLevel level, LivingEntity friend, @Nullable Entity owner) {
        if (!isReady(level, friend)) return false;
        List<LivingEntity> foes = level.getEntitiesOfClass(LivingEntity.class, friend.getBoundingBox().inflate(HEAL_REACH), Foes::isEnemy);
        foes.sort(Comparator.comparingDouble(friend::distanceToSqr));
        for (LivingEntity foe : foes) {
            for (Combo combo : Combo.values()) {
                Touch other = combo.partner(Touch.HEART);
                if (other != null && has(level, foe, other) && isReady(level, foe)) return beginHealing(level, combo, friend, foe, owner);
            }
        }
        return false;
    }

    private static boolean beginHealing(ServerLevel level, Combo combo, LivingEntity friend, LivingEntity foe, @Nullable Entity owner) {
        Vec3 toFoe = foe.position().subtract(friend.position());
        boolean opened = combo == Combo.DRAIN ? begin(level, combo, foe.position(), toFoe, foe, owner)
                : begin(level, combo, friend.position(), toFoe, null, owner);
        if (opened) rest(level, friend);
        return opened;
    }

    @Nullable
    private static <T extends Entity> T nearest(List<T> list, Entity to) {
        return list.stream().min(Comparator.comparingDouble(to::distanceToSqr)).orElse(null);
    }

    /** 쏜 쪽에서 적으로 향하는 방향 */
    private static Vec3 direction(LivingEntity foe, Vec3 motion, @Nullable Entity owner) {
        return owner != null && owner != foe ? foe.position().subtract(owner.position()) : motion;
    }

    private static void mark(ServerLevel level, LivingEntity body, Touch touch) {
        if (touch.seconds == 0) return;
        CompoundTag data = body.getPersistentData();
        CompoundTag marks = data.getCompound(MARKS);
        marks.putLong(touch.name(), level.getGameTime() + Math.round(touch.seconds * 20 * CombatConfig.COMBO_MEMORY.get() * Rules.markTime(body)));
        data.put(MARKS, marks);
        MARKED.add(body);
    }

    /** 물에 젖은 것으로 칩니다. */
    public static void soak(ServerLevel level, LivingEntity body) {
        mark(level, body, Touch.WATER);
    }

    private static boolean has(ServerLevel level, LivingEntity body, Touch touch) {
        if (touch == Touch.FROST) return Frozen.isFrozen(body);
        return body.getPersistentData().getCompound(MARKS).getLong(touch.name()) > level.getGameTime();
    }

    private static boolean isReady(ServerLevel level, LivingEntity body) {
        return body.getPersistentData().getLong(REST) <= level.getGameTime();
    }

    private static void rest(ServerLevel level, LivingEntity body) {
        CompoundTag data = body.getPersistentData();
        data.remove(MARKS);
        data.putLong(REST, level.getGameTime() + Math.round(CombatConfig.COMBO_REST.get() * 20.0D));
    }

    /** 몸에 남은 것이 무엇인지 알 수 있게 물방울이나 불티가 떨어집니다. */
    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level) || MARKED.isEmpty() || level.getGameTime() % 8 != 0) return;
        List<LivingEntity> clean = new ArrayList<>();
        for (LivingEntity body : MARKED) {
            if (body.isRemoved() || !body.isAlive()) clean.add(body);
            if (body.level() != level || body.isRemoved()) continue;
            boolean any = false;
            for (Touch touch : Touch.values()) {
                if (touch.seconds == 0 || !has(level, body, touch)) continue;
                any = true;
                ParticleOptions particle = switch (touch) {
                    case WATER -> ParticleTypes.FALLING_WATER;
                    case POISON -> ParticleTypes.ITEM_SLIME;
                    case FIRE -> ParticleTypes.SMALL_FLAME;
                    case PLASMA -> ParticleTypes.PORTAL;
                    case BOLT -> ParticleTypes.ELECTRIC_SPARK;
                    default -> null;
                };
                if (particle != null) level.sendParticles(particle, body.getX(), body.getY() + body.getBbHeight() * 0.6D, body.getZ(),
                        3, body.getBbWidth() * 0.4D, body.getBbHeight() * 0.25D, body.getBbWidth() * 0.4D, 0.02D);
            }
            if (!any) clean.add(body);
        }
        clean.forEach(MARKED::remove);
    }

    // ───────────────────── 터뜨리기 ─────────────────────

    private static boolean begin(ServerLevel level, Combo combo, Vec3 at, Vec3 toward, @Nullable LivingEntity victim, @Nullable Entity owner) {
        if (Rules.hasColdCombos(level, at)) return false;
        List<FxEntity> open = OPEN.computeIfAbsent(level, key -> new ArrayList<>());
        open.removeIf(Entity::isRemoved);
        if (open.size() >= CombatConfig.COMBO_MAX.get()) return false;
        long now = level.getGameTime(), last = LAST.getOrDefault(level, Long.MIN_VALUE / 2);
        if (now - last < CombatConfig.COMBO_GAP.get() * 20.0D) return false;
        for (FxEntity other : open) if (other.position().distanceToSqr(at) < APART * APART) return false;
        LAST.put(level, now);
        LOGGER.debug("조합 {} 자리 {} 주인 {}", combo.key, BlockPos.containing(at).toShortString(), owner);
        open.add(open(level, combo, at, toward, victim, owner));
        ComboPower.onOpened(level, combo, at, victim, owner);
        return true;
    }

    /** 조건을 따지지 않고 바로 터뜨립니다. */
    public static FxEntity open(ServerLevel level, Combo combo, Vec3 at, Vec3 toward, @Nullable LivingEntity victim, @Nullable Entity owner) {
        Vec3 flat = new Vec3(toward.x, 0.0D, toward.z);
        flat = flat.lengthSqr() < 1.0E-6D ? new Vec3(1.0D, 0.0D, 0.0D) : flat.normalize();
        Vec3 ground = Foes.ground(level, at, victim);
        // 조합의 블랙홀이 이어받으므로 먼저 있던 블랙홀은 지웁니다
        if (combo.partner(Touch.PLASMA) != null) {
            level.getEntitiesOfClass(FxEntity.class, new AABB(ground, ground).inflate(4.0D), fx -> fx.model().equals(ShotKind.PLASMA.field)).forEach(Entity::discard);
        }
        Scene scene = new Scene(level, combo, ground, flat, victim);
        return FxEntity.once(level, "combo/" + combo.key, ground, Fields.yawOfX(flat), combo.plan().seconds(), owner, scene).spawn();
    }

    /** 휘말린 적 하나. moves가 false면 자리는 그대로 두고 피해만 받습니다. */
    private static final class Actor {
        final LivingEntity foe;
        final Role role;
        final boolean moves;
        double stunnedUntil;

        Actor(LivingEntity foe, Role role, boolean moves) {
            this.foe = foe;
            this.role = role;
            this.moves = moves;
        }
    }

    private static final class Scene implements FxAction {

        private final Combo combo;
        private final Vec3 center;
        private final Vec3 along;
        private final List<Actor> actors = new ArrayList<>();
        private final EnumSet<Act> heard = EnumSet.noneOf(Act.class);

        Scene(ServerLevel level, Combo combo, Vec3 center, Vec3 along, @Nullable LivingEntity victim) {
            this.combo = combo;
            this.center = center;
            this.along = along;
            this.cast(level, victim);
        }

        /** 도안의 자리(+X가 앞)를 월드의 자리로 */
        private Vec3 place(Vec3 p) {
            return this.center.add(this.along.x * p.x - this.along.z * p.z, p.y, this.along.z * p.x + this.along.x * p.z);
        }

        /** 둘레의 적에게 도안의 적 자리를 나눠 줍니다. 맞은 적이 첫 자리입니다. */
        private void cast(ServerLevel level, @Nullable LivingEntity victim) {
            List<Role> roles = this.combo.plan().roles();
            if (roles.isEmpty()) return;
            List<LivingEntity> foes = Foes.around(level, this.center, REACH, 4.0D, true);
            foes.removeIf(Frozen::isForever);
            if (victim != null && !foes.contains(victim) && Foes.isEnemy(victim)) foes.add(victim);
            for (int i = 0; i < roles.size() && !foes.isEmpty(); i++) {
                Role role = roles.get(i);
                Vec3 spot = this.place(role.at(0.0D));
                LivingEntity foe = i == 0 && victim != null && foes.contains(victim) ? victim
                        : foes.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(spot))).orElseThrow();
                if (foe != victim && foe.distanceToSqr(spot) > CAST_REACH * CAST_REACH) continue;
                foes.remove(foe);
                this.actors.add(new Actor(foe, role, !Foes.isBoss(foe)));
            }
            for (LivingEntity foe : foes) {
                Role role = roles.stream().min(Comparator.comparingDouble(r -> foe.distanceToSqr(this.place(r.at(0.0D))))).orElseThrow();
                this.actors.add(new Actor(foe, role, false));
            }
            for (Actor actor : this.actors) rest(level, actor.foe);
        }

        @Override
        public void tick(FxEntity fx, ServerLevel level) {
            if (fx.at(0.05D)) this.startSound(fx);
            this.heard.clear();
            for (Actor actor : this.actors) if (Foes.isEnemy(actor.foe) && actor.foe.level() == level) this.play(fx, level, actor);
            if (this.combo.heals()) this.heal(fx, level);
        }

        private void play(FxEntity fx, ServerLevel level, Actor actor) {
            double now = fx.age();
            LivingEntity foe = actor.foe;
            for (Cue cue : actor.role.cues()) {
                if (cue.time() > now - 0.05D && cue.time() <= now || cue.time() <= 0.0D && fx.tickCount == 1 && cue.act() == actor.role.act(0.0D)) this.enter(fx, level, actor, cue, now);
            }
            if (!foe.isAlive()) return;
            Act act = actor.role.act(now);
            Cue next = actor.role.next(now);
            boolean soon = next != null && next.time() - now < LEAD && next.act() != Act.STAND && next.act() != Act.WALK;
            if (act == Act.SICK && Fields.every(fx, 10)) this.harm(fx, foe, SICK);
            if (act == Act.BLIND) foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 20, 3, false, false));
            boolean led = act == Act.PULL || act == Act.BLIND || act == Act.HURT || act == Act.SICK || act == Act.ZAP
                    || soon && act != Act.BLAST && act != Act.DROP;
            if (actor.moves && led && !Frozen.isFrozen(foe)) {
                Foes.pull(foe, this.place(actor.role.at(now + 0.1D)), 0.4D, 0.8D);
            } else if (now < actor.stunnedUntil) {
                Foes.hold(foe);
            }
        }

        /** 동작이 시작되는 순간 */
        private void enter(FxEntity fx, ServerLevel level, Actor actor, Cue cue, double now) {
            LivingEntity foe = actor.foe;
            Act act = cue.act();
            // 얼음을 깨는 동작이면 먼저 녹입니다
            if (act != Act.FREEZE && act != Act.STAND && act != Act.WALK && act != Act.WET && foe instanceof Mob mob && Frozen.isFrozen(mob)) Frozen.thaw(mob);
            boolean first = this.heard.add(act);
            switch (act) {
                case HURT -> this.harm(fx, foe, HURT);
                case ZAP -> {
                    this.harm(fx, foe, ZAP);
                    if (!Foes.isBoss(foe)) actor.stunnedUntil = now + 0.6D;
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, foe.getX(), foe.getY() + 1.0D, foe.getZ(), 8, 0.3D, 0.6D, 0.3D, 0.1D);
                    if (first) sound(level, foe, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8F, 1.6F);
                }
                case BLAST -> {
                    if (!Foes.isBoss(foe)) Foes.fling(foe, this.center, 0.42D, 0.42D);
                    this.harm(fx, foe, BLAST);
                    if (first) sound(level, foe, SoundEvents.GENERIC_EXPLODE, 1.2F, 1.1F);
                }
                case DROP -> this.harm(fx, foe, DROP);
                case FREEZE -> {
                    this.harm(fx, foe, CHILL);
                    Cue next = actor.role.next(now);
                    double seconds = next != null ? next.time() - now + 0.1D : CombatConfig.FREEZE_SECONDS.get();
                    Frozen.freeze(foe, Foes.isBoss(foe) ? Math.min(1.0D, seconds) : seconds);
                    if (first) sound(level, foe, SoundEvents.GLASS_PLACE, 1.0F, 0.6F);
                }
                default -> {}
            }
        }

        private void harm(FxEntity fx, LivingEntity foe, double amount) {
            Foes.hurt(foe, fx, fx.owner(), amount * CombatConfig.COMBO_DAMAGE.get());
        }

        /** 3분의 1이 지난 때부터 끝날 무렵까지 나눠서 회복시킵니다. */
        private void heal(FxEntity fx, ServerLevel level) {
            double seconds = this.combo.plan().seconds(), from = seconds * 0.35D, to = seconds * 0.9D;
            if (!Fields.between(fx, from, to) || !Fields.every(fx, 10)) return;
            float amount = (float) (CombatConfig.COMBO_HEAL.get() / Math.max(1.0D, (to - from) * 2.0D));
            for (LivingEntity friend : Foes.around(level, this.center, REACH, 5.0D, false)) {
                if (this.combo == Combo.RAIN) wash(friend);
                if (this.combo == Combo.LOTUS) friend.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 30, 2, false, false));
                if (friend.getHealth() >= friend.getMaxHealth()) continue;
                friend.heal(amount);
                level.sendParticles(ModParticles.HEAL_HEART.get(), friend.getX(), friend.getY() + friend.getBbHeight() + 0.2D, friend.getZ(), 1, 0.2D, 0.1D, 0.2D, 0.0D);
            }
        }

        /** 나쁜 효과를 씻어 냅니다. */
        private static void wash(LivingEntity friend) {
            List<MobEffect> bad = friend.getActiveEffects().stream().map(MobEffectInstance::getEffect)
                    .filter(effect -> effect.getCategory() == MobEffectCategory.HARMFUL).toList();
            bad.forEach(friend::removeEffect);
        }

        private void startSound(FxEntity fx) {
            if (this.combo.heals()) Fields.sound(fx, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5F, 0.9F);
            Touch a = this.combo.first, b = this.combo.second;
            if (a == Touch.PLASMA || b == Touch.PLASMA) Fields.sound(fx, SoundEvents.PORTAL_TRIGGER, 0.5F, 1.6F);
            if (a == Touch.BOLT || b == Touch.BOLT) Fields.sound(fx, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2F, 1.2F);
            if (a == Touch.FIRE || b == Touch.FIRE) Fields.sound(fx, SoundEvents.BLAZE_SHOOT, 1.2F, 0.8F);
            if (a == Touch.WATER || b == Touch.WATER) Fields.sound(fx, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.0F, 0.8F);
            if (a == Touch.FROST || b == Touch.FROST) Fields.sound(fx, SoundEvents.GLASS_BREAK, 1.0F, 0.7F);
            if (a == Touch.POISON || b == Touch.POISON) Fields.sound(fx, SoundEvents.SLIME_SQUISH, 1.2F, 0.7F);
        }
    }

    private static void sound(ServerLevel level, Entity at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.NEUTRAL, volume, pitch);
    }
}
