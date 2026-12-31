package changmin.changmin_villager_turret.screens.client.window;

import changmin.changmin_villager_turret.bloodmoon.BloodConfig;
import changmin.changmin_villager_turret.bloodmoon.BloodItems;
import changmin.changmin_villager_turret.bloodmoon.BloodMoonEntity;
import changmin.changmin_villager_turret.bloodmoon.BloodUpgrade;
import changmin.changmin_villager_turret.crane.CloudCraneEntity;
import changmin.changmin_villager_turret.crane.CraneConfig;
import changmin.changmin_villager_turret.crane.CraneItems;
import changmin.changmin_villager_turret.crane.CraneUpgrade;
import changmin.changmin_villager_turret.dawn.DawnConfig;
import changmin.changmin_villager_turret.dawn.DawnItems;
import changmin.changmin_villager_turret.dawn.DawnMageEntity;
import changmin.changmin_villager_turret.dawn.DawnUpgrade;
import changmin.changmin_villager_turret.tide.TideAnchorEntity;
import changmin.changmin_villager_turret.tide.TideConfig;
import changmin.changmin_villager_turret.tide.TideItems;
import changmin.changmin_villager_turret.tide.TideUpgrade;
import changmin.changmin_villager_turret.prism.PrismConfig;
import changmin.changmin_villager_turret.prism.PrismItems;
import changmin.changmin_villager_turret.prism.PrismMageEntity;
import changmin.changmin_villager_turret.prism.PrismUpgrade;
import changmin.changmin_villager_turret.seolya.SeolyaConfig;
import changmin.changmin_villager_turret.seolya.SeolyaEntity;
import changmin.changmin_villager_turret.seolya.SeolyaItems;
import changmin.changmin_villager_turret.seolya.SeolyaUpgrade;
import changmin.changmin_villager_turret.allies.AlliesConfig;
import changmin.changmin_villager_turret.allies.AlliesItems;
import changmin.changmin_villager_turret.allies.bat.BatUpgrade;
import changmin.changmin_villager_turret.allies.bat.GoldenBatEntity;
import changmin.changmin_villager_turret.moth.MothConfig;
import changmin.changmin_villager_turret.moth.MothItems;
import changmin.changmin_villager_turret.moth.MothUpgrade;
import changmin.changmin_villager_turret.moth.MothWitchEntity;
import changmin.changmin_villager_turret.swallow.NightSwallowEntity;
import changmin.changmin_villager_turret.swallow.SwallowConfig;
import changmin.changmin_villager_turret.swallow.SwallowItems;
import changmin.changmin_villager_turret.swallow.SwallowUpgrade;
import changmin.changmin_villager_turret.queen.GoldenQueenEntity;
import changmin.changmin_villager_turret.queen.QueenConfig;
import changmin.changmin_villager_turret.queen.QueenItems;
import changmin.changmin_villager_turret.queen.QueenUpgrade;
import changmin.changmin_villager_turret.feature.turret.bee_summoner_turret.BeeSummonerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.common.AbstractTurretEntity;
import changmin.changmin_villager_turret.feature.turret.healer.HealerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.lightning_wizard.LightningWizardEntity;
import changmin.changmin_villager_turret.feature.turret.plasma_wizard.PlasmaWizardEntity;
import changmin.changmin_villager_turret.feature.turret.tanker.TankerTurretEntity;
import changmin.changmin_villager_turret.feature.turret.trident_turret.TridentTurretEntity;
import changmin.changmin_villager_turret.feature.turret.villager_turret.VillagerTurretEntity;
import changmin.changmin_villager_turret.config.TurretConfig;
import changmin.changmin_villager_turret.registry.ModItems;
import changmin.changmin_villager_turret.rock.RockConfig;
import changmin.changmin_villager_turret.rock.RockItems;
import changmin.changmin_villager_turret.rock.RockKidEntity;
import changmin.changmin_villager_turret.rock.RockUpgrade;
import changmin.changmin_villager_turret.traps.TrapTurretEntity;
import changmin.changmin_villager_turret.traps.TrapUpgrade;
import changmin.changmin_villager_turret.traps.TrapsConfig;
import changmin.changmin_villager_turret.traps.TrapsItems;
import net.minecraft.world.item.Item;

import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.ToIntFunction;

/**
 * 업그레이드 창에 무엇을 어떤 순서로 보일지. 값과 조건은 여기 없고 터렛의 거래 목록을 씁니다.
 * 이름과 설명은 언어 파일의 changmin_villager_turret.upgrade.(터렛).(id) 입니다.
 */
final class UpgradeBook {

    enum Style {
        /** 단계가 오름 */
        LEVELS,
        /** 켜고 끔 */
        TOGGLE,
        /** 여럿 중 하나만 켜짐 */
        RADIO,
        /** 단계 없이 계속 살 수 있음 */
        REPEAT
    }

    /** @param max 0이면 한도 없음 */
    record Entry(String id, String icon, Style style, int max, int needLevel, ToIntFunction<AbstractTurretEntity> level,
                 Function<AbstractTurretEntity, IntFunction<String>> value, Function<AbstractTurretEntity, String> offer) {

        boolean isMax(int current) {
            return this.max > 0 && current >= this.max;
        }

        Entry icon(String name) {
            return new Entry(this.id, name, this.style, this.max, this.needLevel, this.level, this.value, this.offer);
        }

        /** 거래 목록에서 쓰는 이름이 다를 때 */
        Entry offer(String name) {
            return new Entry(this.id, this.icon, this.style, this.max, this.needLevel, this.level, this.value, turret -> name);
        }

        Entry needs(int turretLevel) {
            return new Entry(this.id, this.icon, this.style, this.max, turretLevel, this.level, this.value, this.offer);
        }
    }

    record Page(Item low, Item mid, Item high, List<List<Entry>> groups) {}

    private static final Page EMPTY = new Page(null, null, null, List.of());

    private UpgradeBook() {}

    static Page of(AbstractTurretEntity turret) {
        if (turret instanceof VillagerTurretEntity) return villager();
        if (turret instanceof TridentTurretEntity) return trident();
        if (turret instanceof TankerTurretEntity) return tanker();
        if (turret instanceof HealerTurretEntity) return healer();
        if (turret instanceof LightningWizardEntity) return lightning();
        if (turret instanceof PlasmaWizardEntity) return plasma();
        if (turret instanceof BeeSummonerTurretEntity) return bee();
        if (turret instanceof GoldenBatEntity) return bat();
        if (turret instanceof GoldenQueenEntity) return queen();
        if (turret instanceof MothWitchEntity) return moth();
        if (turret instanceof NightSwallowEntity) return swallow();
        if (turret instanceof CloudCraneEntity) return crane();
        if (turret instanceof DawnMageEntity) return dawn();
        if (turret instanceof RockKidEntity) return rock();
        if (turret instanceof TideAnchorEntity) return tide();
        if (turret instanceof BloodMoonEntity) return bloodMoon();
        if (turret instanceof PrismMageEntity) return prism();
        if (turret instanceof SeolyaEntity) return seolya();
        if (turret instanceof TrapTurretEntity) return trapTurret();
        return EMPTY;
    }

    // ── 항목 만들기 ──

    @SuppressWarnings("unchecked")
    private static <T extends AbstractTurretEntity> Entry levels(String id, int max, ToIntFunction<T> level, IntFunction<String> value) {
        return new Entry(id, id, Style.LEVELS, max, 0, (ToIntFunction<AbstractTurretEntity>) level, turret -> value, turret -> id);
    }

    @SuppressWarnings("unchecked")
    private static <T extends AbstractTurretEntity> Entry skill(String id, ToIntFunction<T> level) {
        return levels(id, 1, level, n -> TurretWindow.tr(n > 0 ? "known" : "unknown"));
    }

    @SuppressWarnings("unchecked")
    private static <T extends AbstractTurretEntity> Entry toggle(String id, ToIntFunction<T> on, String offerOn, String offerOff) {
        return new Entry(id, id, Style.TOGGLE, 1, 0, (ToIntFunction<AbstractTurretEntity>) on, turret -> n -> TurretWindow.tr(n > 0 ? "on" : "off"),
                turret -> ((ToIntFunction<AbstractTurretEntity>) on).applyAsInt(turret) > 0 ? offerOff : offerOn);
    }

    @SuppressWarnings("unchecked")
    private static <T extends AbstractTurretEntity> Entry radio(String id, ToIntFunction<T> mode, int value) {
        ToIntFunction<AbstractTurretEntity> current = (ToIntFunction<AbstractTurretEntity>) mode;
        return new Entry(id, id, Style.RADIO, 1, 0, turret -> current.applyAsInt(turret) == value ? 1 : 0,
                turret -> n -> TurretWindow.tr(n > 0 ? "using" : "unused"), turret -> id);
    }

    private static IntFunction<String> unit(String unit, double base, double step) {
        return n -> TurretWindow.tr("unit." + unit, TurretWindow.number(base + n * step));
    }

    // ── 터렛별 ──

    private static Page villager() {
        IntFunction<String> level = unit("level", 0, 1);
        double reload = TurretConfig.cooldownReductionPerLevel() / 20.0D;
        return new Page(ModItems.TURRET_POINT_TOKEN_LOW.get(), ModItems.TURRET_POINT_TOKEN_MID.get(), ModItems.TURRET_POINT_TOKEN_HIGH.get(), List.of(
                List.of(
                        new Entry("recharge", "reload", Style.LEVELS, TurretConfig.maxRechargeLevel(), 0, t -> ((VillagerTurretEntity) t).getRechargeLevel(),
                                t -> n -> TurretWindow.tr("unit.sec", TurretWindow.number(((VillagerTurretEntity) t).getCalculatedCooldown() / 20.0D
                                        - (n - ((VillagerTurretEntity) t).getRechargeLevel()) * reload)), t -> "recharge"),
                        levels("speed", TurretConfig.maxSpeedLevel(), VillagerTurretEntity::getSpeedLevel, level),
                        levels("damage", 0, VillagerTurretEntity::getDamageLevel, unit("damage", 2, 1)),
                        levels("health", 0, (VillagerTurretEntity t) -> t.getMaxHealthBonus() / 5, unit("hp", 0, 5)),
                        levels("invuln", 0, VillagerTurretEntity::getInvulnerabilityLevel, unit("extra_sec", 0, 1)),
                        levels("heal", 0, VillagerTurretEntity::getHealLevel, unit("heal_up", 0, 20)).icon("regen"),
                        levels("automation", 0, VillagerTurretEntity::getAutomationLevel, level),
                        new Entry("xp_discount", "xp", Style.REPEAT, 0, 0, t -> 0,
                                t -> n -> TurretWindow.tr("unit.xp", n == 0 ? t.getNeededXp() : (t.getNeededXp() + 1) / 2), t -> "xp_discount")),
                List.of(
                        levels("poison", 255, VillagerTurretEntity::getPoisonLevel, level),
                        levels("wither", 255, VillagerTurretEntity::getWitherLevel, level),
                        levels("slowness", 5, VillagerTurretEntity::getSlownessLevel, level),
                        levels("weakness", 5, VillagerTurretEntity::getWeaknessLevel, level)),
                List.of(
                        levels("arrow_count", 9, (VillagerTurretEntity t) -> t.getTurretArrowCount() - 1, unit("count", 1, 1)),
                        toggle("vacuum", VillagerTurretEntity::getNoGravityEnabled, "vacuum", "normal_gravity"),
                        toggle("pass_blocks", VillagerTurretEntity::getPassBlocksEnabled, "pass_blocks", "normal_blocks"),
                        toggle("see_walls", VillagerTurretEntity::getCanSeeThroughWalls, "can_see_through_walls", "normal_sight")),
                List.of(
                        radio("single", VillagerTurretEntity::getArrowPattern, 0).icon("pattern_single").offer("normal_pattern"),
                        radio("fan", VillagerTurretEntity::getArrowPattern, 1).icon("pattern_fan"),
                        radio("burst", VillagerTurretEntity::getArrowPattern, 2).icon("pattern_burst"),
                        radio("knock", VillagerTurretEntity::getArrowPattern, 3).icon("knockback").offer("knockback_mode"),
                        radio("heavy", VillagerTurretEntity::getArrowPattern, 4).offer("heavy_mode"))));
    }

    private static Page trident() {
        IntFunction<String> level = unit("level", 0, 1);
        return new Page(ModItems.TRIDENT_POINT_TOKEN_LOW.get(), ModItems.TRIDENT_POINT_TOKEN_MID.get(), ModItems.TRIDENT_POINT_TOKEN_HIGH.get(), List.of(
                List.of(
                        levels("damage", 0, TridentTurretEntity::getDamageLevel, level),
                        levels("range", 0, TridentTurretEntity::getRangeLevel, unit("blocks", 16, 4)),
                        levels("recharge", 0, TridentTurretEntity::getRechargeLevel, level).icon("reload"),
                        levels("count", 0, (TridentTurretEntity t) -> t.getTridentCount() - 1, unit("count", 1, 1)).icon("trident_count")),
                List.of(
                        levels("pierce", 10, TridentTurretEntity::getPierceLevel, unit("bees", 0, 1)),
                        skill("lightning", TridentTurretEntity::getLightningLevel)),
                List.of(
                        radio("focus", TridentTurretEntity::getShootMode, 0).icon("pattern_focus").offer("toggle_pattern"),
                        radio("fan", TridentTurretEntity::getShootMode, 1).icon("pattern_tri_fan").offer("toggle_pattern"))));
    }

    /** 두 체력 강화가 함께 올린 만큼. 최대 체력에서 레벨로 오른 몫을 뺍니다. */
    private static double tankerExtraHealth(AbstractTurretEntity turret) {
        return turret.getMaxHealth() - 20.0D - (turret.getTurretLevel() - 1) * 5.0D;
    }

    private static Entry tankerHealth(String id, String icon, String offer, int step) {
        return new Entry(id, icon, Style.REPEAT, 0, 0, t -> 0, t -> n -> TurretWindow.tr("unit.hp", TurretWindow.number(tankerExtraHealth(t) + n * step)), t -> offer);
    }

    private static Page tanker() {
        return new Page(ModItems.TANKER_POINT_TOKEN_LOW.get(), ModItems.TANKER_POINT_TOKEN_MID.get(), ModItems.TANKER_POINT_TOKEN_HIGH.get(), List.of(
                List.of(
                        levels("duration", 0, TankerTurretEntity::getTauntDurationLevel, unit("sec", 4, 1)).icon("taunt"),
                        levels("recharge", 10, TankerTurretEntity::getRechargeLevel, unit("sec", 10, -0.5D)).icon("taunt_reload")),
                List.of(
                        levels("thorns", 0, TankerTurretEntity::getThornsLevel, unit("of_health", 2, 1)),
                        levels("reduction", 12, TankerTurretEntity::getReductionLevel, unit("less_damage", 10, 5))),
                List.of(
                        tankerHealth("hp1", "health", "hp_1", 4),
                        tankerHealth("hp64", "golden_heart", "hp_64", TankerTurretEntity.HEART_PACK))));
    }

    private static Page healer() {
        return new Page(ModItems.HEALER_POINT_TOKEN_LOW.get(), ModItems.HEALER_POINT_TOKEN_MID.get(), ModItems.HEALER_POINT_TOKEN_HIGH.get(), List.of(
                List.of(
                        levels("cooldown", 18, HealerTurretEntity::getCooldownLevel, unit("sec", 10, -0.5D)).icon("reload"),
                        levels("range", 0, HealerTurretEntity::getRangeLevel, unit("blocks", 8, 1)),
                        levels("heal_amount", 0, (HealerTurretEntity t) -> Math.round(t.getHealAmount() - 6.0F), unit("hearts", 3, 0.5D)).icon("heal")),
                List.of(
                        skill("shield", HealerTurretEntity::getShieldLevel).icon("overheal"),
                        skill("aoe", HealerTurretEntity::getAoeHealEnabled).icon("aoe_heal").offer("aoe_heal").needs(3),
                        skill("cleanse", HealerTurretEntity::getCleanseEnabled).needs(5))));
    }

    private static Page lightning() {
        return new Page(ModItems.LIGHTNING_POINT_TOKEN_LOW.get(), ModItems.LIGHTNING_POINT_TOKEN_MID.get(), ModItems.LIGHTNING_POINT_TOKEN_HIGH.get(), List.of(
                List.of(
                        levels("stun", 0, LightningWizardEntity::getStunDurationLevel, unit("sec", 2, 0.5D)),
                        levels("charge", 0, LightningWizardEntity::getCooldownReductionLevel, unit("minus_sec", 3, 1)).offer("reduction")),
                List.of(
                        levels("ult_damage", 0, LightningWizardEntity::getUltDamageLevel, unit("damage", 5, 2.5D)).icon("storm").offer("damage"),
                        levels("ult_time", 7, LightningWizardEntity::getUltDurationLevel, unit("sec", 3, 1)).icon("storm_time").offer("duration"),
                        levels("ult_range", 6, LightningWizardEntity::getUltRangeLevel, unit("radius", 4, 1)).icon("storm_range").offer("range"))));
    }

    private static Page plasma() {
        return new Page(ModItems.PLASMA_POINT_TOKEN_LOW.get(), ModItems.PLASMA_POINT_TOKEN_MID.get(), ModItems.PLASMA_POINT_TOKEN_HIGH.get(), List.of(
                List.of(
                        levels("cooldown", 15, PlasmaWizardEntity::getCooldownLevel, unit("sec", 2.5D, -0.1D)).icon("reload"),
                        levels("size", 5, PlasmaWizardEntity::getSizeLevel, unit("times", 1, 0.25D)).icon("orb_size"),
                        levels("damage", 10, PlasmaWizardEntity::getDamageLevel, unit("damage", 5, 1.5D)).icon("orb_power"),
                        levels("stun", 5, PlasmaWizardEntity::getStunLevel, unit("sec", 5, 1))),
                List.of(levels("split", 2, PlasmaWizardEntity::getSplitShotLevel, unit("split", 1, 1)).icon("orb_split").offer("split_shot").needs(4))));
    }

    private static Page bee() {
        IntFunction<String> level = unit("level", 0, 1);
        return new Page(ModItems.BEE_POINT_TOKEN_LOW.get(), ModItems.BEE_POINT_TOKEN_MID.get(), ModItems.BEE_POINT_TOKEN_HIGH.get(), Arrays.asList(
                List.of(
                        levels("dmg", 0, BeeSummonerTurretEntity::getBeeDamageLevel, unit("attack", 2, 1.5D)).icon("sting").offer("bee_damage"),
                        levels("hp", 0, BeeSummonerTurretEntity::getBeeHealthLevel, unit("hp", 0, 2)).icon("bee_health").offer("bee_health"),
                        levels("life", 0, BeeSummonerTurretEntity::getBeeDurationLevel, unit("sec", 15, 5)).icon("lifetime").offer("bee_duration"),
                        levels("max", 14, (BeeSummonerTurretEntity t) -> t.getMaxBees() - 1, unit("bees", 1, 1)).icon("bee_count").offer("max_bees")),
                List.of(
                        levels("range", 0, BeeSummonerTurretEntity::getRangeLevel, unit("blocks", 16, 4)),
                        levels("cooldown", 4, BeeSummonerTurretEntity::getBeeCooldownLevel, unit("sec", 30, -5)).icon("summon_time").offer("bee_cooldown")),
                List.of(
                        levels("slow", 10, BeeSummonerTurretEntity::getBeeSlownessLevel, level).icon("slowness").offer("bee_slowness"),
                        levels("weak", 10, BeeSummonerTurretEntity::getBeeWeaknessLevel, level).icon("weakness").offer("bee_weakness"),
                        levels("poison", 10, BeeSummonerTurretEntity::getBeePoisonLevel, level).offer("bee_poison"),
                        levels("wither", 10, BeeSummonerTurretEntity::getBeeWitherLevel, level).offer("bee_wither"))));
    }

    private static Page bat() {
        double shot = AlliesConfig.BAT_SHOT_TICKS.get() / 20.0D;
        return new Page(AlliesItems.BAT_TOKEN_LOW.get(), AlliesItems.BAT_TOKEN_MID.get(), AlliesItems.BAT_TOKEN_HIGH.get(), List.of(
                List.of(
                        bat(BatUpgrade.RELOAD, unit("sec", shot, -0.1D)),
                        bat(BatUpgrade.DAMAGE, unit("damage", AlliesConfig.BAT_BOSS_DAMAGE.get(), 1.5D)),
                        bat(BatUpgrade.GOLD, unit("count", AlliesConfig.GOLD_PER_MOB.get(), 1)).icon("golden_heart")),
                List.of(
                        bat(BatUpgrade.HEALTH, unit("hp", 0, 5)),
                        bat(BatUpgrade.RANGE, unit("blocks", AlliesConfig.BAT_RANGE.get(), 2))),
                List.of(
                        bat(BatUpgrade.BREATH_RELOAD, unit("sec", AlliesConfig.BAT_BREATH_SECONDS.get(), -2)).icon("summon_time").needs(AlliesConfig.BAT_CROWN_LEVEL.get()),
                        bat(BatUpgrade.BREATH_SIZE, unit("blocks", 0, 1)).icon("flame").needs(AlliesConfig.BAT_CROWN_LEVEL.get()))));
    }

    private static Entry bat(BatUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (GoldenBatEntity bat) -> bat.upgrade(upgrade), value);
    }

    private static Page queen() {
        return new Page(QueenItems.TOKEN_LOW.get(), QueenItems.TOKEN_MID.get(), QueenItems.TOKEN_HIGH.get(), List.of(
                List.of(
                        queen(QueenUpgrade.DAMAGE, unit("damage", QueenConfig.TOSS_DAMAGE.get(), 0.75D)),
                        queen(QueenUpgrade.RELOAD, unit("sec", QueenConfig.TOSS_TICKS.get() / 20.0D, -0.15D)),
                        queen(QueenUpgrade.GOLD, unit("count", QueenConfig.GOLD_PER_KILL.get(), 1)).icon("golden_heart")),
                List.of(
                        queen(QueenUpgrade.BRIBE, unit("sec", QueenConfig.BRIBE_SECONDS.get(), 2)).icon("taunt"),
                        queen(QueenUpgrade.VAULT, unit("damage", QueenConfig.VAULT_DAMAGE.get(), QueenConfig.VAULT_DAMAGE.get() * 0.2D)).icon("weight")),
                List.of(
                        queen(QueenUpgrade.HEALTH, unit("hp", 0, 6)),
                        queen(QueenUpgrade.GUARD, unit("damage", QueenConfig.GUARD_DAMAGE.get(), 1.5D)).icon("reduction").needs(QueenConfig.GUARD_LEVEL.get()))));
    }

    private static Page moth() {
        return new Page(MothItems.TOKEN_LOW.get(), MothItems.TOKEN_MID.get(), MothItems.TOKEN_HIGH.get(), List.of(
                List.of(
                        moth(MothUpgrade.DAMAGE, unit("damage", MothConfig.MOTH_DAMAGE.get(), 0.75D)),
                        moth(MothUpgrade.COUNT, unit("count", 3, 1)).icon("bee_count"),
                        moth(MothUpgrade.HEALTH, unit("hp", 0, 6))),
                List.of(
                        moth(MothUpgrade.LANTERN, unit("damage", MothConfig.LANTERN_DAMAGE.get(), MothConfig.LANTERN_DAMAGE.get() * 0.2D)).icon("taunt"),
                        moth(MothUpgrade.POWDER, unit("sec", MothConfig.POWDER_SECONDS.get(), 0.5D)).icon("stun"),
                        moth(MothUpgrade.COCOON, unit("hp", MothConfig.COCOON_HEALTH.get(), 10)).icon("reduction"),
                        moth(MothUpgrade.CHAIN, unit("damage", MothConfig.CHAIN_ECHO_DAMAGE.get(), MothConfig.CHAIN_ECHO_DAMAGE.get() * 0.2D)).icon("arrow_count")),
                List.of(
                        moth(MothUpgrade.MOON, unit("damage", MothConfig.MOON_BEAM_DAMAGE.get(), MothConfig.MOON_BEAM_DAMAGE.get() * 0.2D)).icon("storm"))));
    }

    private static Entry moth(MothUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (MothWitchEntity witch) -> witch.upgrade(upgrade), value).needs(upgrade.needLevel());
    }

    private static Page swallow() {
        return new Page(SwallowItems.TOKEN_LOW.get(), SwallowItems.TOKEN_MID.get(), SwallowItems.TOKEN_HIGH.get(), List.of(
                List.of(
                        swallow(SwallowUpgrade.KNIFE, unit("damage", SwallowConfig.KNIFE_DAMAGE.get(), 1)).icon("damage"),
                        swallow(SwallowUpgrade.SPEED, unit("sec", SwallowConfig.KNIFE_TICKS.get() / 20.0D, SwallowConfig.KNIFE_TICKS.get() * -0.003D)).icon("reload"),
                        swallow(SwallowUpgrade.HEALTH, unit("hp", 0, 6))),
                List.of(
                        swallow(SwallowUpgrade.DASH, unit("damage", SwallowConfig.DASH_DAMAGE.get(), SwallowConfig.DASH_DAMAGE.get() * 0.2D)).icon("move_speed"),
                        swallow(SwallowUpgrade.FLIP, unit("damage", SwallowConfig.FLIP_DAMAGE.get(), SwallowConfig.FLIP_DAMAGE.get() * 0.25D)).icon("knockback"),
                        swallow(SwallowUpgrade.SPIN, unit("damage", SwallowConfig.SPIN_DAMAGE.get(), SwallowConfig.SPIN_DAMAGE.get() * 0.2D)).icon("range")),
                List.of(
                        swallow(SwallowUpgrade.HUNT, unit("damage", SwallowConfig.HUNT_CUT_DAMAGE.get(), SwallowConfig.HUNT_CUT_DAMAGE.get() * 0.2D)).icon("storm"))));
    }

    private static Entry swallow(SwallowUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (NightSwallowEntity hero) -> hero.upgrade(upgrade), value).needs(upgrade.needLevel());
    }

    // ── 적월 ──

    private static Page bloodMoon() {
        return new Page(BloodItems.TOKEN_LOW.get(), BloodItems.TOKEN_MID.get(), BloodItems.TOKEN_HIGH.get(), List.of(
                List.of(
                        bloodMoon(BloodUpgrade.SLASH, unit("damage", BloodConfig.SLASH_DAMAGE.get(), 1)).icon("damage"),
                        bloodMoon(BloodUpgrade.MOON, unit("damage", BloodConfig.MOON_DAMAGE.get(), 3)).icon("storm"),
                        bloodMoon(BloodUpgrade.HEALTH, unit("hp", 0, 8))),
                List.of(
                        bloodMoon(BloodUpgrade.WAVE, unit("damage", BloodConfig.WAVE_DAMAGE.get(), BloodConfig.WAVE_DAMAGE.get() * 0.2D)).icon("knockback"),
                        bloodMoon(BloodUpgrade.CHAIN, unit("damage", BloodConfig.CHAIN_DAMAGE.get(), BloodConfig.CHAIN_DAMAGE.get() * 0.25D)).icon("stun"),
                        bloodMoon(BloodUpgrade.GLIDE, unit("damage", BloodConfig.GLIDE_DAMAGE.get(), BloodConfig.GLIDE_DAMAGE.get() * 0.2D)).icon("move_speed"),
                        bloodMoon(BloodUpgrade.FEAST, unit("of_health", BloodConfig.MOON_HEAL.get() * 100.0D, 3)).icon("heal")),
                List.of(
                        bloodMoon(BloodUpgrade.ECLIPSE, unit("damage", BloodConfig.SLAM_DAMAGE.get(), BloodConfig.SLAM_DAMAGE.get() * 0.2D)).icon("golden_heart"))));
    }

    private static Entry bloodMoon(BloodUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (BloodMoonEntity hero) -> hero.upgrade(upgrade), value).needs(upgrade.needLevel());
    }

    // ── 구름학 ──

    private static Page crane() {
        return new Page(CraneItems.TOKEN_LOW.get(), CraneItems.TOKEN_MID.get(), CraneItems.TOKEN_HIGH.get(), List.of(
                List.of(
                        crane(CraneUpgrade.THRUST, unit("damage", CraneConfig.THRUST_DAMAGE.get(), 1)).icon("damage"),
                        crane(CraneUpgrade.FEATHER, unit("damage", CraneConfig.FEATHER_DAMAGE.get(), 2)).icon("storm"),
                        crane(CraneUpgrade.HEALTH, unit("hp", 0, 6))),
                List.of(
                        crane(CraneUpgrade.DASH, unit("damage", CraneConfig.DASH_DAMAGE.get(), CraneConfig.DASH_DAMAGE.get() * 0.2D)).icon("move_speed"),
                        crane(CraneUpgrade.RIPOSTE, unit("damage", CraneConfig.RIPOSTE_DAMAGE.get(), CraneConfig.RIPOSTE_DAMAGE.get() * 0.25D)).icon("stun"),
                        crane(CraneUpgrade.FALL, unit("damage", CraneConfig.FALL_DAMAGE.get(), CraneConfig.FALL_DAMAGE.get() * 0.2D)).icon("knockback"),
                        crane(CraneUpgrade.EVADE, unit("sec", CraneConfig.EVADE_COOLDOWN.get(), -1)).icon("reload")),
                List.of(
                        crane(CraneUpgrade.VITAL, unit("damage", CraneConfig.VITAL_DAMAGE.get(), CraneConfig.VITAL_DAMAGE.get() * 0.2D)).icon("golden_heart"))));
    }

    private static Entry crane(CraneUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (CloudCraneEntity hero) -> hero.upgrade(upgrade), value).needs(upgrade.needLevel());
    }

    // ── 여명 ──

    private static Page dawn() {
        return new Page(DawnItems.TOKEN_LOW.get(), DawnItems.TOKEN_MID.get(), DawnItems.TOKEN_HIGH.get(), List.of(
                List.of(
                        dawn(DawnUpgrade.THROW, unit("damage", DawnConfig.THROW_DAMAGE.get(), 1)).icon("damage"),
                        dawn(DawnUpgrade.BURST, unit("damage", DawnConfig.BURST_DAMAGE.get(), 2)).icon("orb_power"),
                        dawn(DawnUpgrade.HEALTH, unit("hp", 0, 6))),
                List.of(
                        dawn(DawnUpgrade.DIAL, unit("damage", DawnConfig.DIAL_DAMAGE.get(), DawnConfig.DIAL_DAMAGE.get() * 0.2D)).icon("slowness"),
                        dawn(DawnUpgrade.VEIL, unit("damage", DawnConfig.VEIL_DAMAGE.get(), DawnConfig.VEIL_DAMAGE.get() * 0.25D)).icon("reduction"),
                        dawn(DawnUpgrade.LEAP, unit("damage", DawnConfig.LEAP_DAMAGE.get(), DawnConfig.LEAP_DAMAGE.get() * 0.2D)).icon("pattern_fan")),
                List.of(
                        dawn(DawnUpgrade.DAY, unit("damage", DawnConfig.DAY_DAMAGE.get(), DawnConfig.DAY_DAMAGE.get() * 0.2D)).icon("flame"))));
    }

    private static Entry dawn(DawnUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (DawnMageEntity hero) -> hero.upgrade(upgrade), value).needs(upgrade.needLevel());
    }

    // ── 바우 ──

    private static Page rock() {
        return new Page(RockItems.TOKEN_LOW.get(), RockItems.TOKEN_MID.get(), RockItems.TOKEN_HIGH.get(), List.of(
                List.of(
                        rock(RockUpgrade.STONE, unit("damage", RockConfig.STONE_DAMAGE.get(), 1)).icon("damage"),
                        rock(RockUpgrade.HEALTH, unit("hp", 0, 6))),
                List.of(
                        rock(RockUpgrade.SLAM, unit("damage", RockConfig.SLAM_DAMAGE.get(), RockConfig.SLAM_DAMAGE.get() * 0.2D)).icon("knockback"),
                        rock(RockUpgrade.CAIRN, unit("damage", RockConfig.CAIRN_DAMAGE.get(), RockConfig.CAIRN_DAMAGE.get() * 0.2D)).icon("storm"),
                        rock(RockUpgrade.BOULDER, unit("damage", RockConfig.BOULDER_DAMAGE.get(), RockConfig.BOULDER_DAMAGE.get() * 0.2D)).icon("move_speed"),
                        rock(RockUpgrade.QUICK, unit("less_rest", 0, 5)).icon("reload")),
                List.of(
                        rock(RockUpgrade.RIDGE, unit("damage", RockConfig.RIDGE_DAMAGE.get(), RockConfig.RIDGE_DAMAGE.get() * 0.25D)).icon("golden_heart"))));
    }

    private static Entry rock(RockUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (RockKidEntity hero) -> hero.upgrade(upgrade), value).needs(upgrade.needLevel());
    }

    // ── 너울 ──

    private static Page tide() {
        return new Page(TideItems.TOKEN_LOW.get(), TideItems.TOKEN_MID.get(), TideItems.TOKEN_HIGH.get(), List.of(
                List.of(
                        tide(TideUpgrade.ANCHOR, unit("damage", TideConfig.ANCHOR_DAMAGE.get(), 1)).icon("damage"),
                        tide(TideUpgrade.ARM, unit("damage", TideConfig.ARM_DAMAGE.get(), 1)).icon("knockback"),
                        tide(TideUpgrade.HEALTH, unit("hp", 0, 7))),
                List.of(
                        tide(TideUpgrade.COUNT, unit("count", TideConfig.ARM_COUNT.get(), 1)).icon("bee_count"),
                        tide(TideUpgrade.CALL, unit("damage", TideConfig.CALL_DAMAGE.get(), TideConfig.CALL_DAMAGE.get() * 0.2D)).icon("golden_heart"),
                        tide(TideUpgrade.LEAP, unit("damage", TideConfig.LEAP_DAMAGE.get(), TideConfig.LEAP_DAMAGE.get() * 0.2D)).icon("move_speed"),
                        tide(TideUpgrade.SOUL, unit("damage", TideConfig.SOUL_DAMAGE.get(), TideConfig.SOUL_DAMAGE.get() * 0.2D)).icon("stun")),
                List.of(
                        tide(TideUpgrade.WAVE, unit("damage", TideConfig.WAVE_DAMAGE.get(), TideConfig.WAVE_DAMAGE.get() * 0.2D)).icon("storm"))));
    }

    private static Entry tide(TideUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (TideAnchorEntity hero) -> hero.upgrade(upgrade), value).needs(upgrade.needLevel());
    }

    // ── 프리즘 마법사 ──

    private static Page prism() {
        return new Page(PrismItems.TOKEN_LOW.get(), PrismItems.TOKEN_MID.get(), PrismItems.TOKEN_HIGH.get(), List.of(
                List.of(
                        prism(PrismUpgrade.BEAM, unit("damage", PrismConfig.BEAM_DAMAGE.get(), 1.5D)).icon("damage"),
                        prism(PrismUpgrade.RAYS, unit("damage", PrismConfig.RAYS_DAMAGE.get(), 3)).icon("storm"),
                        prism(PrismUpgrade.HEALTH, unit("hp", 0, 6))),
                List.of(
                        prism(PrismUpgrade.SPLIT, unit("damage", PrismConfig.SPLIT_DAMAGE.get(), PrismConfig.SPLIT_DAMAGE.get() * 0.2D)).icon("orb_split"),
                        prism(PrismUpgrade.PRISMS, unit("sec", PrismConfig.PRISMS_SECONDS.get(), 2)).icon("lifetime"),
                        prism(PrismUpgrade.FLASH, unit("sec", PrismConfig.DAZE_SECONDS.get(), 0.5D)).icon("stun")),
                List.of(
                        prism(PrismUpgrade.ULTIMATE, unit("damage", PrismConfig.CAGE_BREAK_DAMAGE.get(), PrismConfig.CAGE_BREAK_DAMAGE.get() * 0.2D)).icon("golden_heart"))));
    }

    private static Entry prism(PrismUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (PrismMageEntity hero) -> hero.upgrade(upgrade), value).needs(upgrade.needLevel());
    }

    private static Page seolya() {
        return new Page(SeolyaItems.TOKEN_LOW.get(), SeolyaItems.TOKEN_MID.get(), SeolyaItems.TOKEN_HIGH.get(), List.of(
                List.of(
                        seolya(SeolyaUpgrade.ICICLE, unit("damage", SeolyaConfig.ICICLE_DAMAGE.get(), 1)).icon("damage"),
                        seolya(SeolyaUpgrade.FROST, unit("damage", SeolyaConfig.FROST_DAMAGE.get(), 2)).icon("frost"),
                        seolya(SeolyaUpgrade.HEALTH, unit("hp", 0, 6))),
                List.of(
                        seolya(SeolyaUpgrade.HAND, unit("damage", SeolyaConfig.HAND_DAMAGE.get(), SeolyaConfig.HAND_DAMAGE.get() * 0.2D)).icon("freeze"),
                        seolya(SeolyaUpgrade.SNOW, unit("damage", SeolyaConfig.SNOW_DAMAGE.get(), SeolyaConfig.SNOW_DAMAGE.get() * 0.2D)).icon("blizzard"),
                        seolya(SeolyaUpgrade.BUD, unit("of_health", SeolyaConfig.BUD_MEND.get() * 100.0D, 3)).icon("golden_heart")),
                List.of(
                        seolya(SeolyaUpgrade.WINTER, unit("damage", SeolyaConfig.WINTER_DAMAGE.get(), SeolyaConfig.WINTER_DAMAGE.get() * 0.2D)).icon("permafrost"))));
    }

    private static Entry seolya(SeolyaUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (SeolyaEntity hero) -> hero.upgrade(upgrade), value).needs(upgrade.needLevel());
    }

    // ── 함정 터렛 ──

    private static Page trapTurret() {
        return new Page(TrapsItems.TOKEN_LOW.get(), TrapsItems.TOKEN_MID.get(), TrapsItems.TOKEN_HIGH.get(), List.of(
                List.of(
                        trapTurret(TrapUpgrade.SHARP, unit("more_damage", 0, 10)).icon("damage"),
                        trapTurret(TrapUpgrade.HEALTH, unit("hp", 0, 5)),
                        trapTurret(TrapUpgrade.FINE, unit("level", 0, 1)).icon("enchant_all")),
                List.of(
                        trapTurret(TrapUpgrade.QUICK, unit("minus_sec", 0, 0.4D)).icon("reload"),
                        trapTurret(TrapUpgrade.MORE, unit("count", TrapsConfig.TOSS_LIMIT.get(), 1)).icon("arrow_count"),
                        trapTurret(TrapUpgrade.REACH, unit("blocks", TrapsConfig.TOSS_REACH.get(), 1)).icon("range"))));
    }

    private static Entry trapTurret(TrapUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (TrapTurretEntity turret) -> turret.upgrade(upgrade), value);
    }

    private static Entry queen(QueenUpgrade upgrade, IntFunction<String> value) {
        return levels(upgrade.id, upgrade.max, (GoldenQueenEntity queen) -> queen.upgrade(upgrade), value);
    }
}
