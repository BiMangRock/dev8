package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.banners.BannerEntity;
import changmin.changmin_villager_turret.banners.Banners;
import changmin.changmin_villager_turret.feature.hero.healer_hero.HealerHeroEntity;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.goddess_of_flame.GoddessOfFlameEntity;
import changmin.changmin_villager_turret.feature.turret.golem.IronGolemTurretEntity;
import changmin.changmin_villager_turret.feature.turret.golem.SnowGolemTurretEntity;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardEntity;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaWizardEntity;
import changmin.changmin_villager_turret.feature.turret.resource_easy.ResourceVillagerEasyEntity;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretEntity;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretEntity;
import changmin.changmin_villager_turret.rewards.StatueEffects;
import changmin.changmin_villager_turret.rewards.StatueKind;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Live;
import changmin.changmin_villager_turret.roulette.Records;
import changmin.changmin_villager_turret.roulette.Roller;
import changmin.changmin_villager_turret.screens.wave.WaveDirector;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import javax.annotation.Nullable;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** 룰렛을 돌리기 전에 싸움터를 살핍니다. 지금 없는 터렛의 효과가 나오지 않게 합니다. */
public final class Battlefield {

    private Battlefield() {}

    public static Roller.Scene scan(AbstractResourceVillagerEntity villager, @Nullable ServerPlayer viewer) {
        ServerLevel level = (ServerLevel) villager.level();
        AABB area = villager.getBoundingBox().inflate(Live.RANGE);
        Set<Fx.Home> homes = EnumSet.of(villager instanceof ResourceVillagerEasyEntity ? Fx.Home.FARMER : Fx.Home.MINER);
        for (AbstractTurretEntity turret : level.getEntitiesOfClass(AbstractTurretEntity.class, area, LivingEntity::isAlive)) {
            if (turret instanceof VillagerTurretEntity) homes.add(Fx.Home.VILLAGER);
            if (turret instanceof TridentTurretEntity) homes.add(Fx.Home.TRIDENT);
            if (turret instanceof TankerTurretEntity) homes.add(Fx.Home.TANKER);
            if (turret instanceof HealerTurretEntity) homes.add(Fx.Home.HEALER);
            if (turret instanceof PlasmaWizardEntity) homes.add(Fx.Home.PLASMA);
            if (turret instanceof LightningWizardEntity) homes.add(Fx.Home.LIGHTNING);
            if (turret instanceof BeeSummonerTurretEntity) homes.add(Fx.Home.BEE);
            if (turret instanceof SnowGolemTurretEntity) homes.add(Fx.Home.SNOW_GOLEM);
            if (turret instanceof IronGolemTurretEntity) homes.add(Fx.Home.IRON_GOLEM);
        }
        List<BannerEntity> banners = Banners.in(level).stream().filter(banner -> !banner.isRemoved() && banner.distanceToSqr(villager) <= Live.RANGE * Live.RANGE).toList();
        Set<Fx> statues = EnumSet.noneOf(Fx.class);
        if (StatueEffects.isNear(level, null, villager.position())) statues.add(Fx.STATUE_NIGHT);
        if (StatueEffects.isNear(level, StatueKind.SLEEPING_GOLEM, villager.position())) statues.add(Fx.GOLEM_AWAKE);
        if (StatueEffects.isNear(level, StatueKind.CREEPER, villager.position())) statues.add(Fx.DANCING_CREEPER);
        return new Roller.Scene(villager.getTurretLevel(), villager instanceof ResourceVillagerEasyEntity, WaveDirector.mutations(villager), homes,
                !level.getEntitiesOfClass(LivingEntity.class, area, Battlefield::isHero).isEmpty(), !banners.isEmpty(),
                banners.stream().anyMatch(banner -> banner.kind().isArea()), statues, viewer == null ? Set.of() : Records.get(level).before(viewer.getUUID()));
    }

    static boolean isHero(LivingEntity entity) {
        return entity.isAlive() && (entity instanceof HealerHeroEntity || entity instanceof GoddessOfFlameEntity);
    }
}
