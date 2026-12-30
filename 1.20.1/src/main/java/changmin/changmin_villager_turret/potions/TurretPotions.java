package changmin.changmin_villager_turret.potions;

import changmin.changmin_villager_turret.allies.bat.GoldenBatEntity;
import changmin.changmin_villager_turret.bloodmoon.BloodMoonEntity;
import changmin.changmin_villager_turret.crane.CloudCraneEntity;
import changmin.changmin_villager_turret.dawn.DawnMageEntity;
import changmin.changmin_villager_turret.moth.MothWitchEntity;
import changmin.changmin_villager_turret.prism.PrismMageEntity;
import changmin.changmin_villager_turret.seolya.SeolyaEntity;
import changmin.changmin_villager_turret.queen.GoldenQueenEntity;
import changmin.changmin_villager_turret.rock.RockKidEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.potions.net.DoseSync;
import changmin.changmin_villager_turret.potions.net.PotionsNetwork;
import changmin.changmin_villager_turret.roulette.effect.TurretPower;
import changmin.changmin_villager_turret.roulette.effect.TurretTroubles;
import changmin.changmin_villager_turret.util.BallisticAim;
import changmin.changmin_villager_turret.swallow.NightSwallowEntity;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import changmin.changmin_villager_turret.tide.TideAnchorEntity;
import changmin.changmin_villager_turret.traps.TrapTurretEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * 터렛이 마신 물약. 한 번에 하나만 듣고, 새로 마시면 바뀝니다.
 * 엔티티에 저장하므로 다시 접속하거나 회수했다 놓아도 이어집니다.
 *
 * 다른 코드에서는 {@link #cooldown}, {@link #range}, {@link #heal}, {@link #xp}로 값만 바꿔 쓰면 됩니다. 서버와 화면 어디서나 부를 수 있습니다.
 */
public final class TurretPotions {

    /** 마시기 시작해서 효과가 생길 때까지의 틱 */
    public static final int DRINK_TICKS = 52;
    /** 효과가 생기고 다시 싸울 때까지의 틱 */
    private static final int RECOVER_TICKS = 14;

    /** 표적이 물러나거나 조금 높은 곳에 있어도 닿도록 두는 여유 */
    private static final double REACH_MARGIN = 1.15D;
    private static final float MAX_ARROW_SPEED = 3.0F;

    private static final String KIND = "cvt_potions_kind";
    private static final String FROM = "cvt_potions_from";
    private static final String UNTIL = "cvt_potions_until";

    /** @param from 효과가 생기는 게임 시각, until 끝나는 시각 */
    public record Dose(PotionKind kind, long from, long until) {}

    /** 화면 쪽이 아는 것. 서버가 알려 준 대로 적어 둡니다. */
    private static final Int2ObjectMap<Dose> SEEN = new Int2ObjectOpenHashMap<>();

    private TurretPotions() {}

    // ───────────────────── 마시기 (서버) ─────────────────────

    /** 이 물약을 마실 수 있는 몸인지 */
    public static boolean canDrink(Entity entity, PotionKind kind) {
        return entity instanceof AbstractTurretEntity && !(entity instanceof GoldenBatEntity) && !(entity instanceof GoldenQueenEntity) && !(entity instanceof MothWitchEntity) && !(entity instanceof NightSwallowEntity) && !(entity instanceof CloudCraneEntity) && !(entity instanceof DawnMageEntity) && !(entity instanceof RockKidEntity) && !(entity instanceof TideAnchorEntity) && !(entity instanceof BloodMoonEntity) && !(entity instanceof PrismMageEntity) && !(entity instanceof SeolyaEntity) && !(entity instanceof TrapTurretEntity)
                || entity instanceof AbstractResourceVillagerEntity && kind.suitsHarvester();
    }

    public static void drink(LivingEntity turret, PotionKind kind) {
        long from = turret.level().getGameTime() + DRINK_TICKS;
        CompoundTag data = turret.getPersistentData();
        data.putString(KIND, kind.id);
        data.putLong(FROM, from);
        data.putLong(UNTIL, from + PotionsConfig.seconds(kind) * 20L);
        PotionsNetwork.sendToWatchers(turret, DoseSync.of(turret, dose(turret)));
    }

    static void clear(LivingEntity turret) {
        CompoundTag data = turret.getPersistentData();
        data.remove(KIND);
        data.remove(FROM);
        data.remove(UNTIL);
    }

    // ───────────────────── 상태 ─────────────────────

    @Nullable
    public static Dose dose(Entity entity) {
        if (entity.level().isClientSide) return SEEN.get(entity.getId());
        CompoundTag data = entity.getPersistentData();
        if (!data.contains(KIND)) return null;
        String id = data.getString(KIND);
        for (PotionKind kind : PotionKind.values()) {
            if (kind.id.equals(id)) return new Dose(kind, data.getLong(FROM), data.getLong(UNTIL));
        }
        return null;
    }

    public static boolean has(Entity entity, PotionKind kind) {
        Dose dose = dose(entity);
        long now = entity.level().getGameTime();
        return dose != null && dose.kind == kind && now >= dose.from && now < dose.until;
    }

    /** 마시는 동안, 그리고 룰렛 때문에 쉬는 동안에는 공격하지 않습니다. */
    public static boolean isDrinking(Entity entity) {
        if (TurretTroubles.isResting(entity)) return true;
        Dose dose = dose(entity);
        long now = entity.level().getGameTime();
        return dose != null && now >= dose.from - DRINK_TICKS && now < dose.from + RECOVER_TICKS;
    }

    // ───────────────────── 효과 ─────────────────────

    /** 재장전 물약을 마셨으면 짧아진 쿨타임 */
    public static int cooldown(Entity turret, int ticks) {
        ticks = TurretPower.cooldown(turret, ticks);
        return has(turret, PotionKind.RELOAD) ? Math.max(1, (int) Math.round(ticks / PotionsConfig.RELOAD_SPEED.get())) : ticks;
    }

    /** 사거리 물약을 마셨으면 길어진 거리 */
    public static double range(Entity turret, double blocks) {
        blocks *= TurretPower.range(turret);
        return has(turret, PotionKind.RANGE) ? blocks * PotionsConfig.RANGE_REACH.get() : blocks;
    }

    /** 사거리 물약을 마신 주민 터렛의 화살은 느린 활이라도 표적까지 닿을 만큼 빨라집니다. */
    public static float arrowSpeed(Entity turret, Entity target, float speed) {
        if (!has(turret, PotionKind.RANGE)) return speed;
        double distance = turret.distanceTo(target) * REACH_MARGIN;
        while (speed < MAX_ARROW_SPEED && BallisticAim.maxFlatRange(speed, BallisticAim.ARROW_GRAVITY, BallisticAim.ARROW_DRAG) < distance) speed += 0.05F;
        return speed;
    }

    /** 공격력 물약을 마셨으면 늘어난 치유량 */
    public static float heal(Entity turret, float amount) {
        return has(turret, PotionKind.POWER) ? (float) (amount * PotionsConfig.POWER_DAMAGE.get()) : amount;
    }

    /** 경험치 물약을 마셨으면 늘어난 경험치 */
    public static int xp(Entity turret, int amount) {
        amount = TurretPower.xp(turret, amount);
        return has(turret, PotionKind.WISDOM) ? (int) Math.round(amount * PotionsConfig.WISDOM_XP.get()) : amount;
    }

    // ───────────────────── 화면 쪽 ─────────────────────

    public static void see(int entityId, @Nullable Dose dose) {
        if (dose == null) SEEN.remove(entityId);
        else SEEN.put(entityId, dose);
    }

    public static Int2ObjectMap<Dose> seen() {
        return SEEN;
    }
}
