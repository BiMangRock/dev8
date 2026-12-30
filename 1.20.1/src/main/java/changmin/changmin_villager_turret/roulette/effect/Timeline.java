package changmin.changmin_villager_turret.roulette.effect;

import changmin.changmin_villager_turret.roulette.Deal;
import changmin.changmin_villager_turret.roulette.Fx;
import changmin.changmin_villager_turret.roulette.Roller;
import changmin.changmin_villager_turret.screens.wave.WaveDirector;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;

/** 웨이브의 시간과 규칙: 더 버티기, 몰아치기, 가짜 휴식, 겹친 재앙, 악마와 내기 */
final class Timeline {

    private static final int FAKE_REST_TICKS = 160;
    private static final int LAST_PUSH_TICKS = 700;
    private static final int BET_TICKS = 2400;

    private Timeline() {}

    static void start(Battle battle) {
        if (battle.has(Fx.LONGER_FIGHT) && battle.once("Longer")) battle.villager.addCombatTime((int) battle.sum(Fx.LONGER_FIGHT, 600.0D, 1200.0D, 2400.0D));
        if (battle.has(Fx.ONRUSH) && battle.once("Rushed")) battle.villager.halveCombatTime();
        if (battle.has(Fx.DOUBLE_TROUBLE) && battle.once("Doubled")) for (int i = 0; i < battle.times(Fx.DOUBLE_TROUBLE); i++) WaveDirector.addMutation(battle.villager);
        if (battle.deal().special() == Fx.DEVIL_BET && battle.once("Bet")) {
            int goal = new int[]{12, 20, 28, 34, 40}[Math.max(1, Math.min(5, battle.villager.getTurretLevel())) - 1];
            int ticks = Math.min(BET_TICKS, Math.max(600, battle.villager.getPhaseTimer() - 200));
            battle.live.notes.putInt("BetNeed", goal);
            battle.live.notes.putInt("BetLeft", ticks);
            battle.tell(battle.text("bet", ticks / 20, goal).withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    static void tick(Battle battle) {
        if (battle.live.notes.contains("BetLeft")) bet(battle);
        if (!battle.has(Fx.FAKE_REST)) return;
        if (battle.villager.getPhaseTimer() <= 20 && battle.once("FakeRest")) {
            battle.villager.addCombatTime(FAKE_REST_TICKS + LAST_PUSH_TICKS);
            battle.live.notes.putInt("CalmUntil", battle.age() + FAKE_REST_TICKS);
            battle.say("fake_rest", ChatFormatting.GREEN);
            battle.sound(SoundEvents.PLAYER_LEVELUP, battle.villager.position(), 1.0F, 1.0F);
        }
        if (battle.live.count("CalmUntil") == battle.age() && battle.age() > 0) {
            for (int i = 0; i < 2 * battle.times(Fx.FAKE_REST); i++) battle.villager.callWave();
            battle.say("fake_over", ChatFormatting.RED);
            battle.sound(SoundEvents.RAID_HORN.value(), battle.villager.position(), 40.0F, 1.0F);
        }
    }

    /** 가짜로 조용한 동안에는 새 적이 나오지 않습니다. */
    static boolean isCalm(Battle battle) {
        return battle.live.count("CalmUntil") > battle.age();
    }

    // ── 내기 ──

    static void onKill(Battle battle) {
        if (battle.live.count("BetNeed") > 0) battle.live.add("BetNeed", -1);
    }

    private static void bet(Battle battle) {
        battle.live.add("BetLeft", -1);
        if (battle.live.count("BetNeed") <= 0) {
            clear(battle);
            ServerPlayer signer = battle.signer();
            Deal.Pick extra = new Roller(battle.random, battle.deal().hard(), Battlefield.scan(battle.villager, signer)).bonus(battle.deal());
            if (extra != null) {
                battle.live.change(battle.deal().withGood(extra));
                battle.tell(battle.text("bet_won", extra.fx().title()).withStyle(ChatFormatting.GREEN));
            }
            battle.sound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, battle.villager.position(), 1.5F, 1.1F);
        } else if (battle.live.count("BetLeft") <= 0) {
            clear(battle);
            battle.tell(battle.text("bet_lost").withStyle(ChatFormatting.RED));
            battle.sound(SoundEvents.WITCH_CELEBRATE, battle.villager.position(), 1.5F, 0.8F);
        }
    }

    private static void clear(Battle battle) {
        battle.live.notes.remove("BetNeed");
        battle.live.notes.remove("BetLeft");
    }
}
