package changmin.changmin_villager_turret.queen.client;

import changmin.changmin_villager_turret.queen.GoldenQueenEntity;
import software.bernie.geckolib.cache.object.GeoBone;

import java.util.HashMap;
import java.util.Map;

/** 뼈 이름을 보고 지금 보일 부품인지 정합니다. tierN_ 은 N단계부터, onlyN_ 은 N단계에서만, awake_ 는 각성한 뒤, plain_ 은 각성 전에 보입니다. */
final class Wardrobe {

    private record Rule(int from, int only, boolean awake, boolean plain, boolean onFoot, boolean egg) {}

    private static final Map<String, Rule> RULES = new HashMap<>();

    private Wardrobe() {}

    private static Rule read(String name) {
        int from = 0, only = -1;
        if (name.startsWith("tier")) from = Character.digit(name.charAt(4), 10);
        if (name.startsWith("only")) only = Character.digit(name.charAt(4), 10);
        boolean onFoot = name.equals("tier2_chestR") || name.equals("tier2_chestL") || name.equals("tier2_ring") || name.equals("tier3_ride");
        return new Rule(from, only, name.contains("awake_"), name.contains("plain_"), onFoot, name.contains("awake_egg"));
    }

    static boolean queen(GeoBone bone, GoldenQueenEntity queen) {
        Rule rule = RULES.computeIfAbsent(bone.getName(), Wardrobe::read);
        int tier = queen.tier();
        if (tier < rule.from || rule.only >= 0 && rule.only != tier) return false;
        if (rule.awake && !queen.isAwake() || rule.plain && queen.isAwake()) return false;
        // 탈것이 같은 재산을 싣고 있고, 날 때는 보석 알이 대신 떠다닙니다
        if (rule.onFoot && (queen.isRiding() || queen.isAwake())) return false;
        return !(rule.egg && queen.isRiding());
    }

    static boolean mount(GeoBone bone, int tier) {
        return tier >= RULES.computeIfAbsent(bone.getName(), Wardrobe::read).from;
    }
}
