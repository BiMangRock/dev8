package changmin.changmin_villager_turret.screens.wave;

import changmin.changmin_villager_turret.feature.turret.common.AbstractResourceVillagerEntity;
import changmin.changmin_villager_turret.feature.zombie.zombie1.ZombieBossEntity;
import changmin.changmin_villager_turret.registry.ModEntityTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** 웨이브 규칙을 게임 안 서버에서 확인합니다. 대본에 "call changmin.changmin_villager_turret.screens.wave.WaveRulesTest" */
public final class WaveRulesTest {

    private static final int LOOP = 43200;
    private static final int CYCLE = 16800;

    private static ServerLevel level;
    private static AbstractResourceVillagerEntity a;
    private static AbstractResourceVillagerEntity b;
    private static int step, wait, failed;

    public static void run(MinecraftServer server) {
        NoDevil.run(server);
        level = server.overworld();
        MinecraftForge.EVENT_BUS.addListener((Consumer<TickEvent.ServerTickEvent>) WaveRulesTest::tick);
    }

    private static void check(String name, boolean ok, Object seen) {
        if (!ok) failed++;
        System.out.println("SHOT " + (ok ? "OK   " : "FAIL ") + name + " [" + seen + "]");
    }

    /** @param muts null이면 웨이브가 아직 시작되지 않은 상태 */
    private static AbstractResourceVillagerEntity put(double x, int alive, int number, String... muts) {
        AbstractResourceVillagerEntity v = ModEntityTypes.RESOURCE_VILLAGER.get().create(level);
        CompoundTag tag = v.saveWithoutId(new CompoundTag());
        tag.putInt("TotalTicksAlive", alive);
        tag.remove("Health");
        v.load(tag);
        v.moveTo(x, -60, 0, 0, 0);
        CompoundTag data = v.getPersistentData();
        data.putInt("cvt_wave_num", number);
        if (muts != null) begin(v, muts);
        level.addFreshEntity(v);
        return v;
    }

    /** 정해 둔 변이로 싸우는 중으로 만듭니다. */
    private static void begin(AbstractResourceVillagerEntity v, String... muts) {
        ListTag list = new ListTag();
        for (String mut : muts) {
            list.add(StringTag.valueOf(mut));
            if (mut.equals("storm") || mut.equals("blizzard")) v.getPersistentData().putBoolean("cvt_wave_weather", true);
        }
        v.getPersistentData().put("cvt_wave_muts", list);
        v.getPersistentData().putBoolean("cvt_wave_active", true);
    }

    private static boolean rain() { return level.getLevelData().isRaining(); }

    private static void clear() {
        List<Entity> all = new ArrayList<>();
        level.getAllEntities().forEach(all::add);
        all.stream().filter(e -> e instanceof Mob).forEach(Entity::discard);
    }

    private static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || step < 0 || wait-- > 0) return;
        try {
            step++;
            wait = 25;
            next();
        } catch (Throwable t) {
            t.printStackTrace();
            check("단계 " + step + " 오류", false, t);
        }
    }

    private static void next() {
        switch (step) {
            case 1 -> {
                clear();
                a = put(-6, 7300, 2, "storm");
                b = put(6, 17000, 3, "blizzard");
            }
            // ── 날씨 ──
            case 2 -> {
                check("두 주민이 비를 부름", rain(), "");
                a.skipPhase();
            }
            case 3 -> {
                check("A가 끝남", !WaveDirector.isActive(a), a.isCombatPhase());
                check("B가 남아 있으면 비가 이어짐", rain(), "");
                check("B는 눈보라라 천둥은 그침", !level.getLevelData().isThundering(), "");
                level.setWeatherParameters(6000, 0, false, false);
            }
            case 4 -> {
                check("하늘이 개어도 다시 이어짐", rain(), "");
                b.skipPhase();
            }
            case 5 -> {
                check("마지막이 끝나면 갬", !rain(), "");
                clear();
                level.setDayTime(5000);
                a = put(-6, 7300, 2, "blood_moon");
                a.getPersistentData().putLong("cvt_wave_day_time", 5000);
            }
            case 6 -> {
                check("핏빛 달은 밤", level.getDayTime() == 18000, level.getDayTime());
                b = put(6, 17000, 3, "blood_moon");
                b.getPersistentData().putLong("cvt_wave_day_time", 5000);
                a.skipPhase();
            }
            case 7 -> {
                check("B가 남으면 밤이 이어짐", level.getDayTime() == 18000, level.getDayTime());
                b.skipPhase();
            }
            case 8 -> {
                check("마지막이 끝나면 원래 시간", level.getDayTime() == 6200, level.getDayTime());
                clear();
            // ── 마지막 30초 ──
                a = put(0, 24000 - 620, 3, "rush");
                a.setResourceTimer(5);
            }
            case 9 -> {
                check("31초 남았을 때는 나옴", a.countWaveZombies() >= 4, a.countWaveZombies() + "마리, 남은 " + a.getPhaseTimer());
                Mob foe = a.waveZombies().get(0);
                check("기어 나오는 동안 제자리", foe.getAttributeValue(Attributes.MOVEMENT_SPEED) == 0.0D, foe.getAttributeValue(Attributes.MOVEMENT_SPEED));
                clearFoes();
                a.setResourceTimer(5);
                wait = 45;
            }
            case 10 -> {
                check("30초부터는 안 나옴", WaveDirector.isSpawnOver(a) && a.countWaveZombies() == 0, a.countWaveZombies() + "마리, 남은 " + a.getPhaseTimer());
                a.callWave();
                check("룰렛이 부르는 좀비는 그대로 나옴", a.countWaveZombies() > 0, a.countWaveZombies());
                wait = 60;
            }
            case 11 -> {
                check("다 올라오면 걸음", a.waveZombies().stream().allMatch(m -> m.getAttributeValue(Attributes.MOVEMENT_SPEED) > 0.1D), "");
                clear();
            // ── 반복 ──
                a = put(0, LOOP + 10, 5, "golden");
                b = put(40, LOOP + 2 * CYCLE + 10, 7, "golden");
            }
            case 12 -> {
                check("첫 5단계는 그대로", WaveDirector.repeat(a) == 1 && WaveDirector.extraHealth(a) == 0 && WaveDirector.extraFoes(a) == 0, "");
                check("반복 3은 체력 +20%, 수 +8", WaveDirector.repeat(b) == 3 && Math.abs(WaveDirector.extraHealth(b) - 0.2) < 1e-9 && WaveDirector.extraFoes(b) == 8, WaveDirector.extraHealth(b));
                for (int i = 0; i < 6; i++) b.callWave();
                check("최대 48마리", b.countWaveZombies() == 48, b.countWaveZombies());
                Mob z = b.waveZombies().stream().filter(m -> m.getType() == net.minecraft.world.entity.EntityType.ZOMBIE).findFirst().orElseThrow();
                check("좀비 체력 24", Math.abs(z.getHealth() - 24) < 0.01, z.getHealth());
                clear();
                a = put(0, LOOP + 4 * CYCLE - 5, 8, (String[]) null);
            }
            case 13 -> {
                check("반복 5 시작", WaveDirector.isActive(a) && WaveDirector.repeat(a) == 5, WaveDirector.number(a));
                a.callWave();
                List<Mob> bosses = a.waveZombies().stream().filter(m -> m instanceof ZombieBossEntity z && z.getBossLevel() == 5).toList();
                double most = 90 * 1.4 * (WaveDirector.mutations(a).stream().anyMatch(m -> m.id.equals("elite")) ? 1.8 : WaveDirector.mutations(a).stream().anyMatch(m -> m.id.equals("horde")) ? 0.5 : 1);
                check("5레벨 보스 하나, 체력 90의 1.4배", bosses.size() == 1 && Math.abs(bosses.get(0).getMaxHealth() - most) < 0.5, bosses.size() + " " + bosses.get(0).getMaxHealth());
                a.callWave();
                check("보스는 한 번만", a.waveZombies().stream().filter(m -> m instanceof ZombieBossEntity z && z.getBossLevel() == 5).count() == 1, "");
                clear();
                level.setWeatherParameters(6000, 0, false, false);
            // ── 실패 ──
                a = put(0, 17000, 3, "storm");
            }
            case 14 -> {
                a.callWave();
                check("싸우는 중", rain() && a.countWaveZombies() > 0, a.countWaveZombies());
                a.hurt(DamageSource.OUT_OF_WORLD, 10000);
                check("쓰러지면 바로 끝나고 갬", !WaveDirector.isActive(a) && !rain(), "");
                check("되살리면 같은 번호부터", WaveDirector.number(a) == 2, WaveDirector.number(a));
                check("쓰러지면 연속 기록도 끝", WaveDirector.streak(a) == 0, WaveDirector.streak(a));
                check("좀비는 조금 뒤에 떠남", !a.allFoes().isEmpty(), a.allFoes().size());
                wait = 30;
            }
            case 15 -> {
                check("쓰러지는 동안 새 웨이브가 시작되지 않음", !WaveDirector.isActive(a), "");
                check("남은 좀비가 사라짐", a.allFoes().isEmpty(), a.allFoes().size());
                clear();
            // ── 못 막은 웨이브 다시 하기 ──
                a = put(0, 17000, 3, "rush");
            }
            case 16 -> {
                a.callWave();
                a.callWave();
                a.skipPhase();
            }
            case 17 -> {
                check("못 막으면 다시 할 차례", !a.isCombatPhase() && WaveDirector.isRetry(a) && a.getTurretLevel() == 3, a.countWaveZombies() + "마리 남음");
                check("발판으로 바로 시작", WaveDirector.startEarly(a), "");
            }
            case 18 -> {
                check("같은 3단계, 같은 번호", a.isCombatPhase() && WaveDirector.isActive(a) && a.getTurretLevel() == 3 && WaveDirector.number(a) == 3, a.getTurretLevel() + "단계 " + WaveDirector.number(a) + "번");
                check("전투 시간도 처음부터", a.getPhaseTimer() > 7100, a.getPhaseTimer());
                check("시작하면 표시가 사라짐", !WaveDirector.isRetry(a), "");
                a.callWave();
                a.callWave();
                a.skipPhase();
            }
            case 19 -> {
                check("또 못 막아도 다시", WaveDirector.isRetry(a), "");
                clear();
                // 발판을 밟지 않아도 쉬는 시간이 끝나면 같은 단계
                a = put(0, 7195, 1, (String[]) null);
                a.getPersistentData().putBoolean("cvt_wave_retry", true);
                a.setHealth(a.getMaxHealth() - 5);
            }
            case 20 -> {
                check("쉬는 시간이 저절로 끝나도 같은 1단계", a.isCombatPhase() && a.getTurretLevel() == 1 && WaveDirector.number(a) == 1, a.getTurretLevel() + "단계 " + WaveDirector.number(a) + "번");
                clearFoes();
                a.skipPhase();
            }
            case 21 -> {
                check("막으면 다시 하지 않음", WaveDirector.lastCleared(a) && !WaveDirector.isRetry(a), "");
                a.skipPhase();
            }
            case 22 -> {
                check("막으면 다음 단계", a.getTurretLevel() == 2 && WaveDirector.number(a) == 2, a.getTurretLevel() + "단계 " + WaveDirector.number(a) + "번");
                clear();
                a = put(0, LOOP + 2 * CYCLE + 100, 7, "rush");
            }
            case 23 -> {
                a.callWave();
                a.skipPhase();
            }
            case 24 -> {
                check("5단계도 다시", WaveDirector.isRetry(a), "");
                a.skipPhase();
            }
            case 25 -> {
                check("5단계 반복 번호가 늘지 않음", a.isCombatPhase() && WaveDirector.repeat(a) == 3, WaveDirector.repeat(a));
                clear();
                System.out.println("SHOT 끝, 실패 " + failed + "개");
                step = -100;
            }
            default -> {}
        }
    }

    private static void clearFoes() {
        a.allFoes().forEach(Entity::discard);
    }
}
