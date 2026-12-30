package changmin.changmin_villager_turret.client;

import changmin.changmin_villager_turret.changmin_villager_turret;
import changmin.changmin_villager_turret.config.TurretConfig;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretEntity;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import changmin.changmin_villager_turret.signs.client.UnitColors;
import changmin.changmin_villager_turret.util.BallisticAim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 🎯 사거리 미리보기 (클라이언트 전용, 본인 화면에만 보임)
 *
 *  - 터렛 스폰알을 들고 있으면: 조준한 바닥(설치될 자리)에 기본 사거리 원, 둘레 터렛의 사거리는 옅게
 *  - 웅크린 채 터렛을 바라보면(최대 32블록): 그 터렛의 현재 사거리 원 (업그레이드 반영)
 *
 * 주민 터렛은 "설정 사거리 / 표적 탐지 거리 / 화살이 실제로 닿는 거리" 중 가장 짧은 값을 그립니다.
 * 그래서 탄속이 낮으면 원이 작게 보입니다.
 */
@Mod.EventBusSubscriber(modid = changmin_villager_turret.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class RangePreview {

    /** 스폰알을 들었을 때 함께 보여 줄 둘레의 터렛 수와, 그 가운데 바닥까지 칠할 수 */
    private static final int MOST_NEIGHBORS = 8;
    private static final int FILLED_NEIGHBORS = 2;
    private static final double LOOK_DISTANCE = 32.0D;
    /** 터렛 표적 탐지 거리(FOLLOW_RANGE 기본값). 주민 터렛은 이 거리 안의 적만 표적으로 잡습니다. */
    private static final double VILLAGER_TURRET_DETECT_RANGE = 16.0D;

    private RangePreview() {}

    /**
     * 바닥에 그릴 사거리 하나. 그리는 일은 signs/client/RangeArt가 합니다.
     *
     * @param id     터렛의 엔티티 번호. 들고 있는 스폰알이면 -1
     * @param main   지금 보고 있는 것인지. 아니면 둘레의 다른 터렛이라 옅게 그립니다.
     * @param filled 바닥까지 칠할지
     */
    public record Shown(int id, EntityType<?> type, Vec3 center, double radius, boolean main, boolean filled) {
        public int color() { return UnitColors.of(this.type); }
    }

    private static List<Shown> shown = List.of();

    public static List<Shown> shown() { return shown; }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END) shown = find(Minecraft.getInstance());
    }

    private static List<Shown> find(Minecraft mc) {
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        if (player == null || level == null) return List.of();

        // 1. 터렛 스폰알을 들고 있으면 설치 예정 위치에 기본 사거리, 둘레의 터렛은 옅게
        EntityType<?> eggType = heldTurretEggType(player);
        if (eggType != null) {
            if (!(mc.hitResult instanceof BlockHitResult blockHit) || blockHit.getType() != HitResult.Type.BLOCK) return List.of();
            BlockPos pos = blockHit.getBlockPos().relative(blockHit.getDirection());
            Vec3 center = new Vec3(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
            List<Shown> all = new ArrayList<>();
            neighbors(level, center, defaultRange(eggType), all);
            all.add(new Shown(-1, eggType, center, defaultRange(eggType), true, true));
            return all;
        }

        // 2. 웅크린 채 터렛을 바라보면 현재 사거리
        AbstractTurretEntity turret = player.isShiftKeyDown() ? lookedAtTurret(player) : null;
        double range = turret == null ? 0.0D : rangeOf(turret);
        return range > 0.0D ? List.of(new Shown(turret.getId(), turret.getType(), turret.position(), range, true, true)) : List.of();
    }

    private static void neighbors(ClientLevel level, Vec3 center, double range, List<Shown> all) {
        List<AbstractTurretEntity> near = level.getEntitiesOfClass(AbstractTurretEntity.class, new AABB(center, center).inflate(range + VILLAGER_TURRET_DETECT_RANGE), LivingEntity::isAlive);
        near.sort(Comparator.comparingDouble(turret -> turret.distanceToSqr(center)));
        for (AbstractTurretEntity turret : near) {
            double other = rangeOf(turret);
            if (other <= 0.0D) continue;
            all.add(new Shown(turret.getId(), turret.getType(), turret.position(), other, false, all.size() < FILLED_NEIGHBORS));
            if (all.size() >= MOST_NEIGHBORS) return;
        }
    }

    /** 물약까지 반영한 지금 사거리 */
    private static double rangeOf(AbstractTurretEntity turret) {
        return changmin.changmin_villager_turret.potions.TurretPotions.range(turret, currentRange(turret));
    }

    // ── 사거리 계산 ──

    /** 설치 직후(업그레이드 0) 기본 사거리 */
    public static double defaultRange(EntityType<?> type) {
        if (type == ModEntityTypes.VILLAGER_TURRET.get()) return villagerTurretRange(TurretConfig.arrowSpeed(), false);
        if (type == ModEntityTypes.TRIDENT_TURRET.get()) return 16.0D;
        if (type == ModEntityTypes.TANKER_TURRET.get()) return 10.0D;      // 도발 범위
        if (type == ModEntityTypes.HEALER_TURRET.get()) return 8.0D;       // 치유 범위
        if (type == ModEntityTypes.LIGHTNING_WIZARD.get()) return 14.0D;
        if (type == ModEntityTypes.PLASMA_WIZARD.get()) return 14.0D;
        if (type == ModEntityTypes.BEE_SUMMONER_TURRET.get()) return 16.0D;
        if (type == ModEntityTypes.IRON_GOLEM_TURRET.get() || type == ModEntityTypes.SNOW_GOLEM_TURRET.get()) return 16.0D; // 수호자 활동 범위
        if (type == changmin.changmin_villager_turret.allies.AlliesEntities.GOLDEN_BAT.get()) return changmin.changmin_villager_turret.allies.AlliesConfig.BAT_RANGE.get();
        if (type == changmin.changmin_villager_turret.queen.QueenEntities.GOLDEN_QUEEN.get()) return changmin.changmin_villager_turret.queen.QueenConfig.RANGE.get();
        if (type == changmin.changmin_villager_turret.moth.MothEntities.MOTH_WITCH.get()) return changmin.changmin_villager_turret.moth.MothConfig.RANGE.get();
        if (type == changmin.changmin_villager_turret.swallow.SwallowEntities.NIGHT_SWALLOW.get()) return changmin.changmin_villager_turret.swallow.SwallowConfig.RANGE.get();
        if (type == changmin.changmin_villager_turret.crane.CraneEntities.CLOUD_CRANE.get()) return changmin.changmin_villager_turret.crane.CraneConfig.RANGE.get();
        if (type == changmin.changmin_villager_turret.dawn.DawnEntities.DAWN_MAGE.get()) return changmin.changmin_villager_turret.dawn.DawnConfig.RANGE.get();
        if (type == changmin.changmin_villager_turret.rock.RockEntities.ROCK_KID.get()) return changmin.changmin_villager_turret.rock.RockConfig.RANGE.get();
        if (type == changmin.changmin_villager_turret.tide.TideEntities.TIDE_ANCHOR.get()) return changmin.changmin_villager_turret.tide.TideConfig.RANGE.get();
        if (type == changmin.changmin_villager_turret.bloodmoon.BloodEntities.BLOOD_MOON.get()) return changmin.changmin_villager_turret.bloodmoon.BloodConfig.RANGE.get();
        if (type == changmin.changmin_villager_turret.prism.PrismEntities.PRISM_MAGE.get()) return changmin.changmin_villager_turret.prism.PrismConfig.RANGE.get();
        if (type == changmin.changmin_villager_turret.seolya.SeolyaEntities.SEOLYA.get()) return changmin.changmin_villager_turret.seolya.SeolyaConfig.RANGE.get();
        if (type == changmin.changmin_villager_turret.traps.TrapsEntities.TRAP_TURRET.get()) return changmin.changmin_villager_turret.traps.TrapsConfig.TOSS_REACH.get();
        return 0.0D;
    }

    /** 업그레이드가 반영된 현재 사거리 */
    private static double currentRange(AbstractTurretEntity turret) {
        if (turret instanceof VillagerTurretEntity villager) {
            double speed = TurretConfig.arrowSpeed() + villager.getSpeedLevel() * TurretConfig.arrowSpeedPerLevel();
            return villagerTurretRange(speed, villager.getNoGravityEnabled() == 1 || changmin.changmin_villager_turret.potions.TurretPotions.has(villager, changmin.changmin_villager_turret.potions.PotionKind.RANGE));
        }
        if (turret instanceof TridentTurretEntity trident) return 16.0D + trident.getRangeLevel() * 4.0D;
        if (turret instanceof BeeSummonerTurretEntity bee) return 16.0D + bee.getRangeLevel() * 4.0D;
        if (turret instanceof HealerTurretEntity healer) return 8.0D + healer.getRangeLevel();
        if (turret instanceof changmin.changmin_villager_turret.allies.bat.GoldenBatEntity bat) return bat.range();
        if (turret instanceof changmin.changmin_villager_turret.queen.GoldenQueenEntity queen) return queen.range();
        if (turret instanceof changmin.changmin_villager_turret.moth.MothWitchEntity witch) return witch.range();
        if (turret instanceof changmin.changmin_villager_turret.swallow.NightSwallowEntity swallow) return swallow.range();
        if (turret instanceof changmin.changmin_villager_turret.crane.CloudCraneEntity crane) return crane.range();
        if (turret instanceof changmin.changmin_villager_turret.dawn.DawnMageEntity mage) return mage.range();
        if (turret instanceof changmin.changmin_villager_turret.rock.RockKidEntity rock) return rock.range();
        if (turret instanceof changmin.changmin_villager_turret.tide.TideAnchorEntity tide) return tide.range();
        if (turret instanceof changmin.changmin_villager_turret.bloodmoon.BloodMoonEntity bloodMoon) return bloodMoon.range();
        if (turret instanceof changmin.changmin_villager_turret.prism.PrismMageEntity prism) return prism.range();
        if (turret instanceof changmin.changmin_villager_turret.seolya.SeolyaEntity seolya) return seolya.range();
        if (turret instanceof changmin.changmin_villager_turret.traps.TrapTurretEntity trapper) return trapper.range();
        return defaultRange(turret.getType());
    }

    private static double villagerTurretRange(double arrowSpeed, boolean noGravity) {
        double range = Math.min(TurretConfig.attackRange(), VILLAGER_TURRET_DETECT_RANGE);
        if (!noGravity) {
            range = Math.min(range, BallisticAim.maxFlatRange(arrowSpeed, BallisticAim.ARROW_GRAVITY, BallisticAim.ARROW_DRAG));
        }
        return range;
    }

    // ── 보조 ──

    @Nullable
    private static EntityType<?> heldTurretEggType(LocalPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof SpawnEggItem egg) {
                EntityType<?> type = egg.getType(stack.getTag());
                if (defaultRange(type) > 0.0D) return type;
            }
        }
        return null;
    }

    @Nullable
    private static AbstractTurretEntity lookedAtTurret(LocalPlayer player) {
        Vec3 eye = player.getEyePosition(1.0F);
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(LOOK_DISTANCE));
        AABB searchBox = player.getBoundingBox().expandTowards(look.scale(LOOK_DISTANCE)).inflate(1.0D);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(player.level(), player, eye, end, searchBox,
                e -> e instanceof AbstractTurretEntity && e.isAlive());
        return hit != null && hit.getEntity() instanceof AbstractTurretEntity turret ? turret : null;
    }
}
