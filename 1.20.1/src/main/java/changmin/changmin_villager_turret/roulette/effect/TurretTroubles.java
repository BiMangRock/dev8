package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.util.Shuffle;
import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.combat.carry.CarryMode;
import changmin.changmin_villager_turret.combat.fx.FxAction;
import changmin.changmin_villager_turret.combat.fx.FxEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardEntity;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaWizardEntity;
import changmin.changmin_villager_turret.roulette.Fx;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 터렛이 곤란해지는 것들: 낮잠, 파업, 감옥, 사슬, 자리 바꾸기 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID)
public final class TurretTroubles {

    /** 쉬는 까닭마다, 다시 일하는 시각 */
    private static final String REST = "cvt_roulette_rest";
    private static final Map<Look.Badge, Integer> REST_TICKS = Map.of(Look.Badge.NAP, 100, Look.Badge.CAGE, 100, Look.Badge.SCARED, 30);
    private static final double SCARE_REACH = 7.0D;
    private static final int SCARE_REST = 160;
    private static final double SHARED = 0.5D;

    private TurretTroubles() {}

    // ── 쉬는 터렛 ──

    /** 지금 공격하지 못하는지. 서버와 화면 어디서나 부를 수 있습니다. */
    public static boolean isResting(Entity turret) {
        Look look = Looks.of(turret);
        return look.icons() != 0 && turret instanceof AbstractTurretEntity
                && (look.has(Look.Badge.NAP) || look.has(Look.Badge.STRIKE) || look.has(Look.Badge.CAGE) || look.has(Look.Badge.SILENCE) || look.has(Look.Badge.SCARED));
    }

    static void rest(AbstractTurretEntity turret, Look.Badge why, int ticks) {
        CompoundTag data = turret.getPersistentData();
        CompoundTag rest = data.getCompound(REST);
        rest.putLong(why.name(), turret.level().getGameTime() + ticks);
        data.put(REST, rest);
        Looks.badge(turret, why, true);
    }

    static void wake(LivingEntity turret, Look.Badge why) {
        turret.getPersistentData().getCompound(REST).remove(why.name());
        Looks.badge(turret, why, false);
    }

    /** 시간이 다 된 것을 풀어 줍니다. */
    private static void tickRest(Battle battle, AbstractTurretEntity turret) {
        CompoundTag rest = turret.getPersistentData().getCompound(REST);
        if (rest.isEmpty()) return;
        long now = battle.level.getGameTime();
        for (String why : List.copyOf(rest.getAllKeys())) if (rest.getLong(why) <= now) wake(turret, Look.Badge.valueOf(why));
        if (!isResting(turret)) return;
        turret.setTarget(null);
        Look look = Looks.of(turret);
        if (battle.age() % 20 != 0) return;
        double top = turret.getY() + turret.getBbHeight() + 0.2D;
        if (look.has(Look.Badge.NAP)) battle.level.sendParticles(ParticleTypes.CLOUD, turret.getX() + 0.3D, top, turret.getZ(), 1, 0.05D, 0.05D, 0.05D, 0.01D);
        if (look.has(Look.Badge.STRIKE)) battle.level.sendParticles(ParticleTypes.ANGRY_VILLAGER, turret.getX(), top, turret.getZ(), 1, 0.2D, 0.1D, 0.2D, 0.0D);
        if (look.has(Look.Badge.SCARED)) battle.level.sendParticles(ParticleTypes.SPLASH, turret.getX(), top, turret.getZ(), 6, 0.3D, 0.1D, 0.3D, 0.0D);
    }

    // ── 진행 ──

    static void start(Battle battle) {
        List<AbstractTurretEntity> turrets = battle.turrets();
        if (battle.has(Fx.SHUFFLE) && !battle.live.notes.contains("Homes")) shuffle(battle, turrets);
        if (battle.has(Fx.STRIKE) && battle.once("Struck")) {
            turrets.stream().max(Comparator.comparingInt(AbstractTurretEntity::getTurretLevel)).ifPresent(turret -> {
                rest(turret, Look.Badge.STRIKE, 600 * battle.times(Fx.STRIKE));
                battle.tell(battle.text("strike", turret.getType().getDescription()).withStyle(ChatFormatting.RED));
            });
        }
        if (battle.has(Fx.TANGLED_FATE)) tangle(battle, turrets);
    }

    static void tick(Battle battle) {
        List<AbstractTurretEntity> turrets = battle.turrets();
        if (battle.has(Fx.TURRET_NAP) && battle.every(Fx.TURRET_NAP, 12.0D)) {
            // 쉬었음 터렛까지 걸려 있으면 둘이 함께 이불을 덮고 좁니다
            boolean together = battle.has(Fx.STRIKE);
            for (int i = 0; i < (together ? 2 : 1); i++) {
                AbstractTurretEntity turret = battle.any(turrets.stream().filter(other -> !isResting(other)).toList());
                if (turret == null) break;
                rest(turret, Look.Badge.NAP, REST_TICKS.get(Look.Badge.NAP));
                if (together) blanket(battle, turret);
                battle.sound(SoundEvents.FOX_SLEEP, turret.position(), 1.0F, 1.0F);
                battle.say("nap", ChatFormatting.YELLOW, turret.getType().getDescription());
            }
        }
        if (battle.has(Fx.RIB_PRISON) && battle.every(Fx.RIB_PRISON, 20.0D) && !battle.foes().isEmpty()) {
            AbstractTurretEntity turret = battle.any(turrets.stream().filter(other -> !isResting(other)).toList());
            if (turret != null) {
                rest(turret, Look.Badge.CAGE, REST_TICKS.get(Look.Badge.CAGE));
                FxEntity.once(battle.level, "bone_cage", turret.position(), turret.yBodyRot, 5.0D, null, FxAction.NONE).spawn();
                battle.sound(SoundEvents.SKELETON_AMBIENT, turret.position(), 1.4F, 0.6F);
                turret.hurt(turret.damageSources().magic(), 2.0F);
            }
        }
        if (battle.has(Fx.SCARED_TURRETS) && battle.age() % 10 == 0) scare(battle, turrets);
        if (battle.has(Fx.SILENT_MAGIC) && battle.age() % 200 == 1) {
            boolean bolts = battle.age() / 200 % 2 == 0;
            for (AbstractTurretEntity turret : turrets) {
                if (bolts ? turret instanceof LightningWizardEntity : turret instanceof PlasmaWizardEntity) rest(turret, Look.Badge.SILENCE, 200);
            }
        }
        if (battle.has(Fx.TANGLED_FATE) && battle.age() % 10 == 0) chain(battle);
        for (AbstractTurretEntity turret : turrets) tickRest(battle, turret);
    }

    private static void blanket(Battle battle, AbstractTurretEntity turret) {
        Vec3 top = turret.position().add(0.0D, turret.getBbHeight() * 0.55D, 0.0D);
        battle.scenery.fly(new ItemStack(Items.RED_CARPET), top, top, 2.4D, REST_TICKS.get(Look.Badge.NAP) / 20.0D, 0.0D);
    }

    static void stop(Battle battle) {
        for (AbstractTurretEntity turret : battle.turrets()) {
            for (Look.Badge badge : Look.Badge.values()) if (Looks.of(turret).has(badge)) Looks.badge(turret, badge, false);
            turret.getPersistentData().remove(REST);
        }
        goHome(battle);
    }

    /** 졸고 있는 터렛을 톡 치면 깹니다. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof AbstractTurretEntity turret) || !Looks.of(turret).has(Look.Badge.NAP)) return;
        if (!event.getLevel().isClientSide && event.getHand() == InteractionHand.MAIN_HAND) tap(turret);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getTarget() instanceof AbstractTurretEntity turret && !turret.level().isClientSide && Looks.of(turret).has(Look.Badge.NAP)) tap(turret);
    }

    private static void tap(AbstractTurretEntity turret) {
        wake(turret, Look.Badge.NAP);
        turret.playSound(SoundEvents.VILLAGER_YES, 1.0F, 1.3F);
    }

    /** 거인이나 보스가 다가오면 잠깐 움츠러듭니다. */
    private static void scare(Battle battle, List<AbstractTurretEntity> turrets) {
        List<Mob> big = battle.foes().stream().filter(foe -> Foes.isBoss(foe) || Looks.of(foe).scale() >= 1.6F || foe.getBbHeight() > 2.6F).toList();
        if (big.isEmpty()) return;
        for (AbstractTurretEntity turret : turrets) {
            CompoundTag data = turret.getPersistentData();
            if (data.getLong(REST + "_brave") > battle.level.getGameTime() || big.stream().noneMatch(foe -> foe.distanceToSqr(turret) < SCARE_REACH * SCARE_REACH)) continue;
            data.putLong(REST + "_brave", battle.level.getGameTime() + SCARE_REST);
            rest(turret, Look.Badge.SCARED, REST_TICKS.get(Look.Badge.SCARED));
            turret.playSound(SoundEvents.VILLAGER_NO, 0.8F, 1.5F);
        }
    }

    // ── 얽힌 운명 ──

    private static void tangle(Battle battle, List<AbstractTurretEntity> turrets) {
        if (battle.live.notes.contains("Chain", Tag.TAG_COMPOUND) || turrets.size() < 2) return;
        List<AbstractTurretEntity> two = new ArrayList<>(turrets);
        Shuffle.shuffle(two, battle.random);
        CompoundTag chain = new CompoundTag();
        chain.putUUID("A", two.get(0).getUUID());
        chain.putUUID("B", two.get(1).getUUID());
        battle.live.notes.put("Chain", chain);
        for (int i = 0; i < 2; i++) Looks.badge(two.get(i), Look.Badge.CHAIN, true);
        battle.sound(SoundEvents.CHAIN_PLACE, two.get(0).position(), 1.5F, 0.7F);
    }

    @Nullable
    private static LivingEntity tied(Battle battle, String side) {
        CompoundTag chain = battle.live.notes.getCompound("Chain");
        return chain.hasUUID(side) && battle.level.getEntity(chain.getUUID(side)) instanceof LivingEntity turret && turret.isAlive() ? turret : null;
    }

    private static void chain(Battle battle) {
        LivingEntity a = tied(battle, "A");
        LivingEntity b = tied(battle, "B");
        if (a == null || b == null) return;
        Vec3 from = a.position().add(0.0D, a.getBbHeight() * 0.5D, 0.0D);
        Vec3 way = b.position().add(0.0D, b.getBbHeight() * 0.5D, 0.0D).subtract(from);
        int links = Math.min(40, Math.max(3, (int) (way.length() * 2.0D)));
        for (int i = 0; i <= links; i++) {
            Vec3 at = from.add(way.scale((double) i / links));
            battle.level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y - Math.sin(Math.PI * i / links) * 0.35D, at.z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    /** 묶인 짝도 절반만큼 함께 다칩니다. */
    static void share(Battle battle, LivingEntity turret, float amount) {
        LivingEntity a = tied(battle, "A");
        LivingEntity b = tied(battle, "B");
        LivingEntity other = turret == a ? b : turret == b ? a : null;
        if (other == null) return;
        battle.live.notes.putBoolean("Sharing", true);
        other.hurt(other.damageSources().magic(), (float) (amount * SHARED));
        battle.live.notes.remove("Sharing");
    }

    // ── 뒤죽박죽 ──

    private static void shuffle(Battle battle, List<AbstractTurretEntity> turrets) {
        List<AbstractTurretEntity> movable = turrets.stream().filter(turret -> !CarryMode.isOn(turret) && turret.getBbWidth() < 1.5F && !turret.isNoGravity()).toList();
        if (movable.size() < 2) return;
        ListTag homes = new ListTag();
        List<Vec3> spots = new ArrayList<>();
        for (AbstractTurretEntity turret : movable) {
            CompoundTag home = new CompoundTag();
            home.putUUID("Id", turret.getUUID());
            home.putDouble("X", turret.getX());
            home.putDouble("Y", turret.getY());
            home.putDouble("Z", turret.getZ());
            homes.add(home);
            spots.add(turret.position());
        }
        battle.live.notes.put("Homes", homes);
        int shift = 1 + battle.random.nextInt(movable.size() - 1);
        for (int i = 0; i < movable.size(); i++) move(battle, movable.get(i), spots.get((i + shift) % spots.size()));
    }

    private static void move(Battle battle, LivingEntity turret, Vec3 to) {
        battle.level.sendParticles(ParticleTypes.PORTAL, turret.getX(), turret.getY() + 1.0D, turret.getZ(), 30, 0.4D, 0.8D, 0.4D, 0.3D);
        turret.teleportTo(to.x, to.y, to.z);
        battle.sound(SoundEvents.ENDERMAN_TELEPORT, to, 0.7F, 1.2F);
    }

    /** 웨이브가 끝나면 원래 자리로 돌려놓습니다. */
    private static void goHome(Battle battle) {
        ListTag homes = battle.live.notes.getList("Homes", Tag.TAG_COMPOUND);
        for (int i = 0; i < homes.size(); i++) {
            CompoundTag home = homes.getCompound(i);
            UUID id = home.getUUID("Id");
            if (battle.level.getEntity(id) instanceof AbstractTurretEntity turret && turret.isAlive()) move(battle, turret, new Vec3(home.getDouble("X"), home.getDouble("Y"), home.getDouble("Z")));
        }
        battle.live.notes.remove("Homes");
        battle.live.notes.remove("Chain");
    }
}
