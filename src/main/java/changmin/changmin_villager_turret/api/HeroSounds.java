package changmin.changmin_villager_turret.api;

import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.RegistryObject;

/** 영웅마다 다른 스킬 소리. 목소리는 {@link UnitVoice}에 있고, 소리를 만드는 도구는 tools/sounds에 있습니다. */
public final class HeroSounds {

    /** 깃털 단검 */
    public static final RegistryObject<SoundEvent> SWALLOW_KNIVES = ModSounds.sound("hero.swallow.knives");
    /** 제비 걸음 */
    public static final RegistryObject<SoundEvent> SWALLOW_DASH = ModSounds.sound("hero.swallow.dash");
    /** 단검 베기 */
    public static final RegistryObject<SoundEvent> SWALLOW_CUT = ModSounds.sound("hero.swallow.cut");
    /** 공중제비 */
    public static final RegistryObject<SoundEvent> SWALLOW_KICK = ModSounds.sound("hero.swallow.kick");
    /** 꼬리 베기 */
    public static final RegistryObject<SoundEvent> SWALLOW_SPIN = ModSounds.sound("hero.swallow.spin");
    /** 연속 사냥 */
    public static final RegistryObject<SoundEvent> SWALLOW_RESET = ModSounds.sound("hero.swallow.reset");
    /** 밤사냥 표식 */
    public static final RegistryObject<SoundEvent> SWALLOW_MARK = ModSounds.sound("hero.swallow.mark");
    /** 밤사냥 마무리 */
    public static final RegistryObject<SoundEvent> SWALLOW_HUNT_END = ModSounds.sound("hero.swallow.hunt_end");

    /** 부리 찌르기 */
    public static final RegistryObject<SoundEvent> CRANE_THRUST = ModSounds.sound("hero.crane.thrust");
    /** 깃털 폭발 */
    public static final RegistryObject<SoundEvent> CRANE_FEATHER = ModSounds.sound("hero.crane.feather");
    /** 구름 딛기 */
    public static final RegistryObject<SoundEvent> CRANE_DASH = ModSounds.sound("hero.crane.dash");
    /** 맞받아 막기 */
    public static final RegistryObject<SoundEvent> CRANE_GUARD = ModSounds.sound("hero.crane.guard");
    /** 되찌르기 */
    public static final RegistryObject<SoundEvent> CRANE_RIPOSTE = ModSounds.sound("hero.crane.riposte");
    /** 구름 오르기 */
    public static final RegistryObject<SoundEvent> CRANE_EVADE = ModSounds.sound("hero.crane.evade");
    /** 학 내림 */
    public static final RegistryObject<SoundEvent> CRANE_FALL = ModSounds.sound("hero.crane.fall");
    /** 약점 드러내기 */
    public static final RegistryObject<SoundEvent> CRANE_VITAL = ModSounds.sound("hero.crane.vital");
    /** 약점 찌르기 */
    public static final RegistryObject<SoundEvent> CRANE_PIERCE = ModSounds.sound("hero.crane.pierce");
    /** 꽃 피우기 */
    public static final RegistryObject<SoundEvent> CRANE_BLOOM = ModSounds.sound("hero.crane.bloom");

    /** 빛나방 */
    public static final RegistryObject<SoundEvent> MOTH_MOTHS = ModSounds.sound("hero.moth.moths");
    /** 큰 빛나방 */
    public static final RegistryObject<SoundEvent> MOTH_BIG_MOTH = ModSounds.sound("hero.moth.big_moth");
    /** 달빛 등불 */
    public static final RegistryObject<SoundEvent> MOTH_LANTERN = ModSounds.sound("hero.moth.lantern");
    /** 등불 터짐 */
    public static final RegistryObject<SoundEvent> MOTH_LANTERN_BURST = ModSounds.sound("hero.moth.lantern_burst");
    /** 잠가루 */
    public static final RegistryObject<SoundEvent> MOTH_POWDER = ModSounds.sound("hero.moth.powder");
    /** 고치 보호막 */
    public static final RegistryObject<SoundEvent> MOTH_COCOON = ModSounds.sound("hero.moth.cocoon");
    /** 달실 사슬 */
    public static final RegistryObject<SoundEvent> MOTH_CHAIN = ModSounds.sound("hero.moth.chain");
    /** 사슬 꽂힘 */
    public static final RegistryObject<SoundEvent> MOTH_CHAIN_HIT = ModSounds.sound("hero.moth.chain_hit");
    /** 보름달 떠오름 */
    public static final RegistryObject<SoundEvent> MOTH_MOON = ModSounds.sound("hero.moth.moon");
    /** 달빛 기둥 */
    public static final RegistryObject<SoundEvent> MOTH_MOONBEAM = ModSounds.sound("hero.moth.moonbeam");

    /** 햇살 던지기 */
    public static final RegistryObject<SoundEvent> DAWN_THROW = ModSounds.sound("hero.dawn.throw");
    /** 햇살 명중 */
    public static final RegistryObject<SoundEvent> DAWN_HIT = ModSounds.sound("hero.dawn.hit");
    /** 큰 해 터짐 */
    public static final RegistryObject<SoundEvent> DAWN_BURST = ModSounds.sound("hero.dawn.burst");
    /** 해시계 */
    public static final RegistryObject<SoundEvent> DAWN_DIAL = ModSounds.sound("hero.dawn.dial");
    /** 아침 장막 */
    public static final RegistryObject<SoundEvent> DAWN_VEIL = ModSounds.sound("hero.dawn.veil");
    /** 장막에 막힘 */
    public static final RegistryObject<SoundEvent> DAWN_BLOCK = ModSounds.sound("hero.dawn.block");
    /** 빛 되돌리기 */
    public static final RegistryObject<SoundEvent> DAWN_VEIL_RETURN = ModSounds.sound("hero.dawn.veil_return");
    /** 해돋이 도약 */
    public static final RegistryObject<SoundEvent> DAWN_LEAP = ModSounds.sound("hero.dawn.leap");
    /** 한낮 */
    public static final RegistryObject<SoundEvent> DAWN_NOON = ModSounds.sound("hero.dawn.noon");
    /** 해 떨어짐 */
    public static final RegistryObject<SoundEvent> DAWN_SUNSET = ModSounds.sound("hero.dawn.sunset");

    /** 돌팔매 */
    public static final RegistryObject<SoundEvent> ROCK_THROW = ModSounds.sound("hero.rock.throw");
    /** 돌 부딪힘 */
    public static final RegistryObject<SoundEvent> ROCK_HIT = ModSounds.sound("hero.rock.hit");
    /** 땅 튕기기 */
    public static final RegistryObject<SoundEvent> ROCK_SLAM = ModSounds.sound("hero.rock.slam");
    /** 돌탑 쌓기 */
    public static final RegistryObject<SoundEvent> ROCK_CAIRN = ModSounds.sound("hero.rock.cairn");
    /** 돌탑 터짐 */
    public static final RegistryObject<SoundEvent> ROCK_CAIRN_BURST = ModSounds.sound("hero.rock.cairn_burst");
    /** 바위 끌어올림 */
    public static final RegistryObject<SoundEvent> ROCK_BOULDER = ModSounds.sound("hero.rock.boulder");
    /** 바위 치기 */
    public static final RegistryObject<SoundEvent> ROCK_PUNCH = ModSounds.sound("hero.rock.punch");
    /** 바위 부서짐 */
    public static final RegistryObject<SoundEvent> ROCK_CRUMBLE = ModSounds.sound("hero.rock.crumble");
    /** 산줄기 */
    public static final RegistryObject<SoundEvent> ROCK_RIDGE = ModSounds.sound("hero.rock.ridge");
    /** 돌 물결 */
    public static final RegistryObject<SoundEvent> ROCK_SURF = ModSounds.sound("hero.rock.surf");

    /** 닻 휩쓸기 */
    public static final RegistryObject<SoundEvent> TIDE_SWEEP = ModSounds.sound("hero.tide.sweep");
    /** 닻 내리찍기 */
    public static final RegistryObject<SoundEvent> TIDE_SLAM = ModSounds.sound("hero.tide.slam");
    /** 땅 찍기 */
    public static final RegistryObject<SoundEvent> TIDE_STOMP = ModSounds.sound("hero.tide.stomp");
    /** 촉수 솟음 */
    public static final RegistryObject<SoundEvent> TIDE_TENTACLE = ModSounds.sound("hero.tide.tentacle");
    /** 촉수 내리치기 */
    public static final RegistryObject<SoundEvent> TIDE_LASH = ModSounds.sound("hero.tide.lash");
    /** 큰 촉수 */
    public static final RegistryObject<SoundEvent> TIDE_CALL = ModSounds.sound("hero.tide.call");
    /** 덮치는 닻 */
    public static final RegistryObject<SoundEvent> TIDE_LEAP = ModSounds.sound("hero.tide.leap");
    /** 촉수 던지기 */
    public static final RegistryObject<SoundEvent> TIDE_HOOK = ModSounds.sound("hero.tide.hook");
    /** 영혼 낚기 */
    public static final RegistryObject<SoundEvent> TIDE_SOUL = ModSounds.sound("hero.tide.soul");
    /** 물기운 회복 */
    public static final RegistryObject<SoundEvent> TIDE_HEAL = ModSounds.sound("hero.tide.heal");
    /** 큰 해일 */
    public static final RegistryObject<SoundEvent> TIDE_WAVE = ModSounds.sound("hero.tide.wave");

    /** 금던지기 */
    public static final RegistryObject<SoundEvent> QUEEN_TOSS = ModSounds.sound("hero.queen.toss");
    /** 금화 맞음 */
    public static final RegistryObject<SoundEvent> QUEEN_HIT = ModSounds.sound("hero.queen.hit");
    /** 매수 */
    public static final RegistryObject<SoundEvent> QUEEN_BRIBE = ModSounds.sound("hero.queen.bribe");
    /** 금 줍기 */
    public static final RegistryObject<SoundEvent> QUEEN_COLLECT = ModSounds.sound("hero.queen.collect");
    /** 금고 부르기 */
    public static final RegistryObject<SoundEvent> QUEEN_VAULT_CALL = ModSounds.sound("hero.queen.vault_call");
    /** 금고 떨어짐 */
    public static final RegistryObject<SoundEvent> QUEEN_VAULT = ModSounds.sound("hero.queen.vault");
    /** 금고 열림 */
    public static final RegistryObject<SoundEvent> QUEEN_VAULT_OPEN = ModSounds.sound("hero.queen.vault_open");
    /** 더 부자가 됨 */
    public static final RegistryObject<SoundEvent> QUEEN_RISE = ModSounds.sound("hero.queen.rise");
    /** 금빛 회전 */
    public static final RegistryObject<SoundEvent> QUEEN_TWIRL = ModSounds.sound("hero.queen.twirl");
    /** 여왕의 각성 */
    public static final RegistryObject<SoundEvent> QUEEN_AWAKEN = ModSounds.sound("hero.queen.awaken");

    /** 마검 베기 */
    public static final RegistryObject<SoundEvent> BLOOD_SLASH = ModSounds.sound("hero.blood.slash");
    /** 마검 내려찍기 */
    public static final RegistryObject<SoundEvent> BLOOD_CHOP = ModSounds.sound("hero.blood.chop");
    /** 초승달 검기 */
    public static final RegistryObject<SoundEvent> BLOOD_WAVE = ModSounds.sound("hero.blood.wave");
    /** 봉인 사슬 */
    public static final RegistryObject<SoundEvent> BLOOD_CHAIN = ModSounds.sound("hero.blood.chain");
    /** 사슬에 묶임 */
    public static final RegistryObject<SoundEvent> BLOOD_BIND = ModSounds.sound("hero.blood.bind");
    /** 붉은 활공 */
    public static final RegistryObject<SoundEvent> BLOOD_GLIDE = ModSounds.sound("hero.blood.glide");
    /** 달이 참 */
    public static final RegistryObject<SoundEvent> BLOOD_RIPE = ModSounds.sound("hero.blood.ripe");
    /** 보름달 터짐 */
    public static final RegistryObject<SoundEvent> BLOOD_MOON = ModSounds.sound("hero.blood.moon");
    /** 월식 */
    public static final RegistryObject<SoundEvent> BLOOD_ECLIPSE = ModSounds.sound("hero.blood.eclipse");
    /** 힘 빨아들임 */
    public static final RegistryObject<SoundEvent> BLOOD_DRAIN = ModSounds.sound("hero.blood.drain");
    /** 월식 내리꽂기 */
    public static final RegistryObject<SoundEvent> BLOOD_SLAM = ModSounds.sound("hero.blood.slam");

    /** 빛줄기 */
    public static final RegistryObject<SoundEvent> PRISM_BEAM = ModSounds.sound("hero.prism.beam");
    /** 빛 꺾임 */
    public static final RegistryObject<SoundEvent> PRISM_BEND = ModSounds.sound("hero.prism.bend");
    /** 여섯 갈래 빛 */
    public static final RegistryObject<SoundEvent> PRISM_RAYS = ModSounds.sound("hero.prism.rays");
    /** 빛 나누기 */
    public static final RegistryObject<SoundEvent> PRISM_SPLIT = ModSounds.sound("hero.prism.split");
    /** 프리즘 띄우기 */
    public static final RegistryObject<SoundEvent> PRISM_PRISMS = ModSounds.sound("hero.prism.prisms");
    /** 프리즘 사라짐 */
    public static final RegistryObject<SoundEvent> PRISM_FADE = ModSounds.sound("hero.prism.fade");
    /** 눈부신 섬광 */
    public static final RegistryObject<SoundEvent> PRISM_FLASH = ModSounds.sound("hero.prism.flash");
    /** 궁극기 빛 모으기 */
    public static final RegistryObject<SoundEvent> PRISM_CALL = ModSounds.sound("hero.prism.call");
    /** 거울 감옥 닫힘 */
    public static final RegistryObject<SoundEvent> PRISM_CAGE = ModSounds.sound("hero.prism.cage");
    /** 거울 감옥 깨짐 */
    public static final RegistryObject<SoundEvent> PRISM_CAGE_BREAK = ModSounds.sound("hero.prism.cage_break");
    /** 분신 */
    public static final RegistryObject<SoundEvent> PRISM_CLONE = ModSounds.sound("hero.prism.clone");
    /** 분신 합쳐짐 */
    public static final RegistryObject<SoundEvent> PRISM_JOIN = ModSounds.sound("hero.prism.join");
    /** 하늘의 눈 */
    public static final RegistryObject<SoundEvent> PRISM_EYE = ModSounds.sound("hero.prism.eye");
    /** 하늘 빛줄기 */
    public static final RegistryObject<SoundEvent> PRISM_GAZE = ModSounds.sound("hero.prism.gaze");
    /** 수정 터짐 */
    public static final RegistryObject<SoundEvent> PRISM_CRYSTAL = ModSounds.sound("hero.prism.crystal");

    /** 고드름 던지기 */
    public static final RegistryObject<SoundEvent> SEOLYA_ICICLE = ModSounds.sound("hero.seolya.icicle");
    /** 고드름 깨짐 */
    public static final RegistryObject<SoundEvent> SEOLYA_ICICLE_BREAK = ModSounds.sound("hero.seolya.icicle_break");
    /** 서리 물결 */
    public static final RegistryObject<SoundEvent> SEOLYA_FROST = ModSounds.sound("hero.seolya.frost");
    /** 검은 얼음 손 */
    public static final RegistryObject<SoundEvent> SEOLYA_HAND = ModSounds.sound("hero.seolya.hand");
    /** 얼음 손이 움켜쥠 */
    public static final RegistryObject<SoundEvent> SEOLYA_CLENCH = ModSounds.sound("hero.seolya.clench");
    /** 첫눈 */
    public static final RegistryObject<SoundEvent> SEOLYA_SNOW = ModSounds.sound("hero.seolya.snow");
    /** 빙판이 됨 */
    public static final RegistryObject<SoundEvent> SEOLYA_ICE = ModSounds.sound("hero.seolya.ice");
    /** 동백 겨울잠 */
    public static final RegistryObject<SoundEvent> SEOLYA_BUD = ModSounds.sound("hero.seolya.bud");
    /** 동백이 피어남 */
    public static final RegistryObject<SoundEvent> SEOLYA_BLOOM = ModSounds.sound("hero.seolya.bloom");
    /** 온 세상 겨울 */
    public static final RegistryObject<SoundEvent> SEOLYA_WINTER = ModSounds.sound("hero.seolya.winter");
    /** 얼어붙음 */
    public static final RegistryObject<SoundEvent> SEOLYA_FREEZE = ModSounds.sound("hero.seolya.freeze");

    private HeroSounds() {}

    /** 게임이 소리를 등록하기 전에 불러 이 목록을 올립니다. */
    public static void init() {}
}
