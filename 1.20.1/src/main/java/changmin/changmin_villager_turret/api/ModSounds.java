package changmin.changmin_villager_turret.api;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 모드 소리. 파일과 자막은 src/main/parts/screens/sounds.json, 출처는 SOUND_CREDITS.md에 있습니다. */
public final class ModSounds {

    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, changmin_villager_turret.MODID);

    /** 터렛 피격 */
    public static final RegistryObject<SoundEvent> TURRET_COMMON_HURT = sound("turret.common.hurt");
    /** 터렛 쓰러짐 */
    public static final RegistryObject<SoundEvent> TURRET_COMMON_DEATH = sound("turret.common.death");
    /** 터렛 레벨업 */
    public static final RegistryObject<SoundEvent> TURRET_COMMON_LEVEL_UP = sound("turret.common.level_up");
    /** 업그레이드 완료 */
    public static final RegistryObject<SoundEvent> TURRET_COMMON_UPGRADE = sound("turret.common.upgrade");
    /** 터렛 설치 */
    public static final RegistryObject<SoundEvent> TURRET_COMMON_PLACE = sound("turret.common.place");
    /** 터렛 회수 */
    public static final RegistryObject<SoundEvent> TURRET_COMMON_PICKUP = sound("turret.common.pickup");
    /** 터렛 혼잣말 */
    public static final RegistryObject<SoundEvent> TURRET_COMMON_IDLE = sound("turret.common.idle");
    /** 활 쏘기 */
    public static final RegistryObject<SoundEvent> TURRET_VILLAGER_SHOOT = sound("turret.villager.shoot");
    /** 강공격 화살 */
    public static final RegistryObject<SoundEvent> TURRET_VILLAGER_POWER_SHOT = sound("turret.villager.power_shot");

    /** 화살 명중 */
    public static final RegistryObject<SoundEvent> PROJECTILE_ARROW_HIT = sound("projectile.arrow.hit");

    /** 삼지창 던지기 */
    public static final RegistryObject<SoundEvent> TURRET_TRIDENT_THROW = sound("turret.trident.throw");

    /** 삼지창 꽂힘 */
    public static final RegistryObject<SoundEvent> PROJECTILE_TRIDENT_HIT = sound("projectile.trident.hit");

    /** 삼지창 번개 */
    public static final RegistryObject<SoundEvent> TURRET_TRIDENT_THUNDER = sound("turret.trident.thunder");
    /** 도발 */
    public static final RegistryObject<SoundEvent> TURRET_TANKER_TAUNT = sound("turret.tanker.taunt");
    /** 방패로 막기 */
    public static final RegistryObject<SoundEvent> TURRET_TANKER_BLOCK = sound("turret.tanker.block");
    /** 가시 반사 */
    public static final RegistryObject<SoundEvent> TURRET_TANKER_THORNS = sound("turret.tanker.thorns");
    /** 치유 */
    public static final RegistryObject<SoundEvent> TURRET_TOTEM_HEAL = sound("turret.totem.heal");
    /** 과치유 보호막 */
    public static final RegistryObject<SoundEvent> TURRET_TOTEM_SHIELD = sound("turret.totem.shield");
    /** 정화 */
    public static final RegistryObject<SoundEvent> TURRET_TOTEM_CLEANSE = sound("turret.totem.cleanse");
    /** 번개탄 발사 */
    public static final RegistryObject<SoundEvent> TURRET_LIGHTNING_SHOOT = sound("turret.lightning.shoot");

    /** 번개탄 명중 */
    public static final RegistryObject<SoundEvent> PROJECTILE_LIGHTNING_HIT = sound("projectile.lightning.hit");

    /** 번개 폭풍 */
    public static final RegistryObject<SoundEvent> TURRET_LIGHTNING_STORM = sound("turret.lightning.storm");
    /** 플라즈마 발사 */
    public static final RegistryObject<SoundEvent> TURRET_PLASMA_SHOOT = sound("turret.plasma.shoot");

    /** 플라즈마 명중 */
    public static final RegistryObject<SoundEvent> PROJECTILE_PLASMA_HIT = sound("projectile.plasma.hit");

    /** 벌 소환 */
    public static final RegistryObject<SoundEvent> TURRET_BEE_SUMMON = sound("turret.bee.summon");

    /** 벌 침 공격 */
    public static final RegistryObject<SoundEvent> ENTITY_BEE_STING = sound("entity.bee.sting");

    /** 철골렘 소환 */
    public static final RegistryObject<SoundEvent> TURRET_IRON_GOLEM_SUMMON = sound("turret.iron_golem.summon");

    /** 철골렘 주먹 */
    public static final RegistryObject<SoundEvent> ENTITY_IRON_GOLEM_PUNCH = sound("entity.iron_golem.punch");
    /** 지면 강타 */
    public static final RegistryObject<SoundEvent> ENTITY_IRON_GOLEM_SLAM = sound("entity.iron_golem.slam");

    /** 눈골렘 소환 */
    public static final RegistryObject<SoundEvent> TURRET_SNOW_GOLEM_SUMMON = sound("turret.snow_golem.summon");

    /** 눈덩이 던지기 */
    public static final RegistryObject<SoundEvent> ENTITY_SNOW_GOLEM_THROW = sound("entity.snow_golem.throw");

    /** 빙결 */
    public static final RegistryObject<SoundEvent> EFFECT_FREEZE = sound("effect.freeze");

    /** 눈보라 */
    public static final RegistryObject<SoundEvent> ENTITY_SNOW_GOLEM_BLIZZARD = sound("entity.snow_golem.blizzard");
    /** 물약 깨짐 */
    public static final RegistryObject<SoundEvent> ENTITY_SNOW_GOLEM_POTION = sound("entity.snow_golem.potion");

    /** 자원 떨어뜨리기 */
    public static final RegistryObject<SoundEvent> TURRET_RESOURCE_DROP = sound("turret.resource.drop");

    /** 하트 발사 */
    public static final RegistryObject<SoundEvent> HERO_HEALER_SHOOT = sound("hero.healer.shoot");
    /** 하트 명중 */
    public static final RegistryObject<SoundEvent> HERO_HEALER_HEART_HIT = sound("hero.healer.heart_hit");
    /** 치유 토템 세우기 */
    public static final RegistryObject<SoundEvent> HERO_HEALER_TOTEM = sound("hero.healer.totem");
    /** 힐러 영웅 레벨업 */
    public static final RegistryObject<SoundEvent> HERO_HEALER_LEVEL_UP = sound("hero.healer.level_up");
    /** 힐러 영웅 피격 */
    public static final RegistryObject<SoundEvent> HERO_HEALER_HURT = sound("hero.healer.hurt");
    /** 불덩이 발사 */
    public static final RegistryObject<SoundEvent> HERO_GODDESS_SHOOT = sound("hero.goddess.shoot");

    /** 불덩이 명중 */
    public static final RegistryObject<SoundEvent> PROJECTILE_FIREBALL_HIT = sound("projectile.fireball.hit");

    /** 화염의 여신 피격 */
    public static final RegistryObject<SoundEvent> HERO_GODDESS_HURT = sound("hero.goddess.hurt");
    /** 영웅 쓰러짐 */
    public static final RegistryObject<SoundEvent> HERO_COMMON_DEATH = sound("hero.common.death");

    /** 좀비 신음 */
    public static final RegistryObject<SoundEvent> ZOMBIE_COMMON_IDLE = sound("zombie.common.idle");
    /** 좀비 피격 */
    public static final RegistryObject<SoundEvent> ZOMBIE_COMMON_HURT = sound("zombie.common.hurt");
    /** 좀비 쓰러짐 */
    public static final RegistryObject<SoundEvent> ZOMBIE_COMMON_DEATH = sound("zombie.common.death");
    /** 좀비 보스 포효 */
    public static final RegistryObject<SoundEvent> ZOMBIE_BOSS_SPAWN = sound("zombie.boss.spawn");
    /** 보스 화살 탄막 */
    public static final RegistryObject<SoundEvent> ZOMBIE_BOSS_SHOOT = sound("zombie.boss.shoot");
    /** 보스 분노 */
    public static final RegistryObject<SoundEvent> ZOMBIE_BOSS_RAGE = sound("zombie.boss.rage");
    /** 천사 소환 */
    public static final RegistryObject<SoundEvent> ZOMBIE_APOSTLE_SUMMON = sound("zombie.apostle.summon");
    /** 사도 무적 */
    public static final RegistryObject<SoundEvent> ZOMBIE_APOSTLE_IMMUNE = sound("zombie.apostle.immune");
    /** 사도 분노 */
    public static final RegistryObject<SoundEvent> ZOMBIE_APOSTLE_RAGE = sound("zombie.apostle.rage");
    /** 엔젤 충격파 */
    public static final RegistryObject<SoundEvent> ZOMBIE_ANGEL_SHOCKWAVE = sound("zombie.angel.shockwave");
    /** 분노한 충격파 3연발 */
    public static final RegistryObject<SoundEvent> ZOMBIE_RAGED_ANGEL_SHOCKWAVE = sound("zombie.raged_angel.shockwave");
    /** 암살자 도약 */
    public static final RegistryObject<SoundEvent> ZOMBIE_ASSASSIN_JUMP = sound("zombie.assassin.jump");
    /** 검기 발사 */
    public static final RegistryObject<SoundEvent> ZOMBIE_ASSASSIN_SWORD = sound("zombie.assassin.sword");

    /** 검기 베임 */
    public static final RegistryObject<SoundEvent> PROJECTILE_SWORD_HIT = sound("projectile.sword.hit");

    /** 크리킹 화살 연사 */
    public static final RegistryObject<SoundEvent> ZOMBIE_CREAKING_SHOOT = sound("zombie.creaking.shoot");
    /** 박쥐 떼 발사 */
    public static final RegistryObject<SoundEvent> ZOMBIE_DEMON_BATS = sound("zombie.demon.bats");
    /** 커맨더 호령 */
    public static final RegistryObject<SoundEvent> ZOMBIE_COMMANDER_COMMAND = sound("zombie.commander.command");
    /** 구더기 알 발사 */
    public static final RegistryObject<SoundEvent> ZOMBIE_COMMANDER_SPIT = sound("zombie.commander.spit");
    /** 구더기 알 터짐 */
    public static final RegistryObject<SoundEvent> ZOMBIE_MAGGOT_BURST = sound("zombie.maggot.burst");
    /** 구더기 흡혈 */
    public static final RegistryObject<SoundEvent> ZOMBIE_MAGGOT_SUCK = sound("zombie.maggot.suck");
    /** 힐러 좀비 치유 */
    public static final RegistryObject<SoundEvent> ZOMBIE_HEALER_HEAL = sound("zombie.healer.heal");

    /** 웨이브 시작 */
    public static final RegistryObject<SoundEvent> WAVE_START = sound("wave.start");
    /** 웨이브 클리어 */
    public static final RegistryObject<SoundEvent> WAVE_CLEAR = sound("wave.clear");
    /** 웨이브 실패 */
    public static final RegistryObject<SoundEvent> WAVE_FAIL = sound("wave.fail");
    /** 변이 알림 */
    public static final RegistryObject<SoundEvent> WAVE_MUTATION = sound("wave.mutation");
    /** 보물 좀비 등장 */
    public static final RegistryObject<SoundEvent> WAVE_TREASURE = sound("wave.treasure");

    /** 토큰 획득 */
    public static final RegistryObject<SoundEvent> ITEM_TOKEN_PICKUP = sound("item.token.pickup");

    /** 거래 성공 */
    public static final RegistryObject<SoundEvent> SHOP_TRADE = sound("shop.trade");
    /** 거래 실패 */
    public static final RegistryObject<SoundEvent> SHOP_DENY = sound("shop.deny");
    /** 상점 주민 인사 */
    public static final RegistryObject<SoundEvent> SHOP_GREET = sound("shop.greet");

    /** 경비 위치 지정 */
    public static final RegistryObject<SoundEvent> ITEM_GUARD_MARK = sound("item.guard.mark");

    /** 기절 */
    public static final RegistryObject<SoundEvent> EFFECT_STUN = sound("effect.stun");
    /** 분노 */
    public static final RegistryObject<SoundEvent> EFFECT_RAGE = sound("effect.rage");

    private ModSounds() {}

    static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(changmin_villager_turret.MODID, name)));
    }
}
