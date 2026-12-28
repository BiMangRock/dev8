package changmin.changmin_villager_turret.api;

import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.RegistryObject;

import javax.annotation.Nullable;

/** 유닛 한 종류의 목소리. 기합과 외침은 영웅만 있습니다. */
public final class UnitVoice {

    /** 영웅이 혼잣말을 한 뒤 다시 말할 수 있을 때까지의 틱 */
    public static final int HERO_IDLE_TICKS = 240;

    /** 따로 목소리가 없는 터렛이 같이 쓰는 목소리 */
    public static final UnitVoice COMMON = new UnitVoice(ModSounds.TURRET_COMMON_IDLE, ModSounds.TURRET_COMMON_HURT, ModSounds.TURRET_COMMON_DEATH, null, null);

    public static final UnitVoice SWALLOW = hero("swallow");
    public static final UnitVoice CRANE = hero("crane");
    public static final UnitVoice MOTH = hero("moth");
    public static final UnitVoice DAWN = hero("dawn");
    public static final UnitVoice ROCK = hero("rock");
    public static final UnitVoice TIDE = hero("tide");
    public static final UnitVoice QUEEN = hero("queen");
    public static final UnitVoice BLOOD = hero("blood");
    public static final UnitVoice PRISM = hero("prism");
    public static final UnitVoice SEOLYA = hero("seolya");
    public static final UnitVoice HEALER = hero("healer", ModSounds.HERO_HEALER_HURT, ModSounds.HERO_COMMON_DEATH);
    public static final UnitVoice GODDESS = hero("goddess", ModSounds.HERO_GODDESS_HURT, ModSounds.HERO_COMMON_DEATH);

    public static final UnitVoice TOTEM = turret("totem");
    public static final UnitVoice BEE = turret("bee");
    public static final UnitVoice SNOW_GOLEM = turret("snow_golem");
    public static final UnitVoice RESOURCE_EASY = turret("resource_easy");

    private final RegistryObject<SoundEvent> idle, hurt, death;
    @Nullable private final RegistryObject<SoundEvent> attack, ultimate;

    private UnitVoice(RegistryObject<SoundEvent> idle, RegistryObject<SoundEvent> hurt, RegistryObject<SoundEvent> death,
                      @Nullable RegistryObject<SoundEvent> attack, @Nullable RegistryObject<SoundEvent> ultimate) {
        this.idle = idle;
        this.hurt = hurt;
        this.death = death;
        this.attack = attack;
        this.ultimate = ultimate;
    }

    private static UnitVoice hero(String name) {
        return hero(name, ModSounds.sound("hero." + name + ".hurt"), ModSounds.sound("hero." + name + ".death"));
    }

    private static UnitVoice hero(String name, RegistryObject<SoundEvent> hurt, RegistryObject<SoundEvent> death) {
        String path = "hero." + name;
        return new UnitVoice(ModSounds.sound(path + ".idle"), hurt, death, ModSounds.sound(path + ".attack"), ModSounds.sound(path + ".ultimate"));
    }

    private static UnitVoice turret(String name) {
        String path = "turret." + name;
        return new UnitVoice(ModSounds.sound(path + ".idle"), ModSounds.sound(path + ".hurt"), ModSounds.sound(path + ".death"), null, null);
    }

    /** 게임이 소리를 등록하기 전에 불러 이 목록을 올립니다. */
    public static void init() {}

    public boolean isHero() { return this.attack != null; }

    public SoundEvent idle() { return this.idle.get(); }
    public SoundEvent hurt() { return this.hurt.get(); }
    public SoundEvent death() { return this.death.get(); }
    @Nullable SoundEvent attack() { return this.attack == null ? null : this.attack.get(); }
    @Nullable SoundEvent ultimate() { return this.ultimate == null ? null : this.ultimate.get(); }
}
