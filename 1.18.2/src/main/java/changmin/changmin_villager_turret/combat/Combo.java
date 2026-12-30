package changmin.changmin_villager_turret.combat;

import changmin.changmin_villager_turret.changmin_villager_turret;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static changmin.changmin_villager_turret.combat.Combo.Touch.*;

/** 조합 공격 32가지: 어떤 두 가지가 만나면 터지는지. 순서는 상관없습니다. */
public enum Combo {
    SHOCK(WATER, BOLT),
    STEAM(FROST, FIRE),
    TOXIC(POISON, FIRE),
    ARROWS(PLASMA, ARROW),
    FREEZE(WATER, FROST),
    PRISM(FROST, BOLT),
    BOMB(PLASMA, WATER),
    VENOMICE(POISON, FROST),
    PLASMA_STORM("plasma", PLASMA, BOLT),
    LANCE(ARROW, FROST),
    ROD(ARROW, BOLT),
    SURF(ARROW, WATER),
    VINE(ARROW, POISON),
    SWAMP(WATER, POISON),
    JELLY(POISON, BOLT),
    COMET(PLASMA, FROST),
    GEYSER(PLASMA, POISON),
    TWISTER(PLASMA, FIRE),
    PHOENIX(ARROW, FIRE),
    DRAGONS(WATER, FIRE),
    SUN(BOLT, FIRE),
    SHATTER(FROST, PUNCH),
    FORGE(PUNCH, FIRE),
    BEES(BEE, FIRE),
    SHIELD(TAUNT, BOLT),
    // 치유가 들어가는 것은 치유받은 아군을 가운데로 터집니다. 생명 흡수만 적이 가운데입니다
    RAIN(HEART, WATER),
    TREE(HEART, ARROW),
    REVIVE(HEART, BOLT),
    LOTUS(HEART, FROST),
    SHROOM(HEART, POISON),
    CAMP(HEART, FIRE),
    DRAIN(HEART, PLASMA);

    /** 몸에 닿은 것의 종류 */
    public enum Touch {
        WATER(8), FROST(0), POISON(8), FIRE(6), PLASMA(3), ARROW(5), BOLT(4), HEART(5), BEE(5), PUNCH(3), TAUNT(0);

        /** 몸에 남아 있는 시간(초). 얼음은 얼어 있는 동안, 도발은 도발하는 동안 */
        final int seconds;

        Touch(int seconds) {
            this.seconds = seconds;
        }

        @Nullable
        static Touch of(ShotKind kind) {
            return switch (kind) {
                case WATER -> WATER;
                case FROST -> FROST;
                case POISON -> POISON;
                case FIRE -> FIRE;
                case PLASMA -> PLASMA;
                case ARROW -> ARROW;
                case BOLT -> BOLT;
                case HEART -> HEART;
                default -> null;
            };
        }
    }

    /** 도안에서 적이 하던 동작 */
    enum Act { STAND, WALK, WET, HURT, ZAP, BLAST, DROP, FREEZE, BLIND, SICK, PULL }

    record Cue(double time, Act act) {}

    /** 도안에 있던 적 하나의 움직임. 자리는 가운데에서 잰 블록 수이고, 길은 step초마다 적혀 있습니다. */
    record Role(Vec3[] path, double step, List<Cue> cues) {

        Vec3 at(double time) {
            double x = Math.max(0.0D, time / this.step);
            int i = Math.min((int) x, this.path.length - 1), j = Math.min(i + 1, this.path.length - 1);
            return this.path[i].lerp(this.path[j], Math.min(1.0D, x - i));
        }

        Act act(double time) {
            Act act = Act.STAND;
            for (Cue cue : this.cues) if (cue.time <= time) act = cue.act;
            return act;
        }

        /** 이 시각 다음의 동작. 없으면 null */
        @Nullable
        Cue next(double time) {
            for (Cue cue : this.cues) if (cue.time > time) return cue;
            return null;
        }
    }

    record Plan(double seconds, List<Role> roles) {}

    private static final Logger LOGGER = LogUtils.getLogger();

    public final String key;
    final Touch first;
    final Touch second;
    @Nullable
    private Plan plan;

    Combo(Touch first, Touch second) {
        this(null, first, second);
    }

    Combo(@Nullable String key, Touch first, Touch second) {
        this.key = key == null ? this.name().toLowerCase(Locale.ROOT) : key;
        this.first = first;
        this.second = second;
    }

    public boolean heals() {
        return this.first == HEART;
    }

    /** 한쪽이 이것이면 다른 쪽 */
    @Nullable
    Touch partner(Touch touch) {
        return touch == this.first ? this.second : touch == this.second ? this.first : null;
    }

    /** 도안에서 옮긴 적의 움직임 (data/.../combo/이름.json) */
    Plan plan() {
        if (this.plan == null) this.plan = this.read();
        return this.plan;
    }

    private Plan read() {
        String path = "/data/" + changmin_villager_turret.MODID + "/combo/" + this.key + ".json";
        try (InputStream in = Combo.class.getResourceAsStream(path)) {
            if (in == null) throw new IOException("파일이 없습니다");
            JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            double step = 1.0D / json.get("fps").getAsDouble();
            List<Role> roles = new ArrayList<>();
            for (JsonElement element : json.getAsJsonArray("foes")) {
                JsonObject foe = element.getAsJsonObject();
                JsonArray at = foe.getAsJsonArray("at");
                Vec3[] points = new Vec3[at.size()];
                for (int i = 0; i < points.length; i++) {
                    JsonArray p = at.get(i).getAsJsonArray();
                    // 땅속에서 기다리는 적은 땅 위에 세웁니다
                    points[i] = new Vec3(p.get(0).getAsDouble(), Math.max(0.0D, p.get(1).getAsDouble()), p.get(2).getAsDouble()).scale(1.0D / 16.0D);
                }
                List<Cue> cues = new ArrayList<>();
                for (JsonElement act : foe.getAsJsonArray("acts")) {
                    JsonArray pair = act.getAsJsonArray();
                    cues.add(new Cue(pair.get(0).getAsDouble(), Act.valueOf(pair.get(1).getAsString().toUpperCase(Locale.ROOT))));
                }
                roles.add(new Role(points, step, cues));
            }
            return new Plan(json.get("seconds").getAsDouble(), roles);
        } catch (IOException | RuntimeException e) {
            LOGGER.error("조합 공격의 움직임을 읽지 못했습니다: {}", this.key, e);
            return new Plan(0.05D, List.of());
        }
    }
}
