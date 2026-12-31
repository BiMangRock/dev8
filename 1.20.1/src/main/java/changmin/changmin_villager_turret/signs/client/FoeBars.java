package changmin.changmin_villager_turret.signs.client;

import changmin.changmin_villager_turret.combat.Foes;
import changmin.changmin_villager_turret.screens.client.PlatePainter;
import changmin.changmin_villager_turret.signs.SignsClientConfig;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

/** 맞은 적의 머리 위에만 뜨는 작은 체력 막대. 특별한 적은 얼굴이 옆에 붙습니다. 보스는 화면 위의 큰 막대를 씁니다. */
final class FoeBars {

    private static final double SEEN = 40.0D;
    private static final int DARK = 0x2B1A12, WOOD = 0x8A5A34, EMPTY = 0x3A1518, TRAIL = 0xFFE9A8;
    private static final int RED = 0xD8392F, RED_LIGHT = 0xFF8A72, GREEN = 0x58C84A, GREEN_LIGHT = 0xB5F59A;
    private static final long TRAIL_WAIT_MS = 250L, HEAL_MS = 1200L;
    private static final float TRAIL_SPEED = 0.9F;
    /** 얼굴을 붙이는 적과, 몸 상자보다 높이 솟은 머리 장식(블록) */
    private static final Map<String, Float> FACES = Map.of("healer_zombie", 0.35F, "assassin2", 0.2F, "zombie_commander", 0.35F, "angel_zombie", 0.7F, "raged_angel_zombie", 0.7F);

    private static final class Track {
        float health;
        float trail;
        long hitAt;
        long healedAt;
        long seenAt;
    }

    private static final Map<Integer, Track> TRACKS = new HashMap<>();
    private static long drawnAt;

    private FoeBars() {}

    static void clear() {
        TRACKS.clear();
    }

    static void draw(WorldPaint paint, ClientLevel level, float partialTick) {
        if (!SignsClientConfig.FOE_BARS.get() || changmin.changmin_villager_turret.roulette.Live.has(net.minecraft.client.Minecraft.getInstance().player, changmin.changmin_villager_turret.roulette.Fx.ALL_A_DREAM)) return;
        long now = Util.getMillis();
        float step = Math.min(200L, now - drawnAt) / 1000.0F * TRAIL_SPEED;
        drawnAt = now;
        for (Entity entity : level.entitiesForRendering()) {
            if (!Foes.isEnemy(entity) || Foes.isBoss(entity) || entity.isInvisible() || !paint.near(entity.position(), SEEN)) continue;
            LivingEntity foe = (LivingEntity) entity;
            float share = Mth.clamp(foe.getHealth() / Math.max(1.0F, foe.getMaxHealth()), 0.0F, 1.0F);
            Track track = TRACKS.get(foe.getId());
            if (share >= 0.999F && track == null) continue;
            if (track == null) {
                TRACKS.put(foe.getId(), track = new Track());
                track.health = share;
                track.trail = 1.0F;
                track.hitAt = now;
            }
            if (share < track.health - 1.0E-4F) track.hitAt = now;
            if (share > track.health + 1.0E-4F) track.healedAt = now;
            track.health = share;
            track.seenAt = now;
            if (now - track.hitAt > TRAIL_WAIT_MS) track.trail = Math.max(share, track.trail - step);
            track.trail = Math.max(track.trail, share);
            boolean healing = now - track.healedAt < HEAL_MS;
            if (share < 0.999F || healing) bar(paint, foe, track, healing, partialTick);
        }
        TRACKS.values().removeIf(track -> now - track.seenAt > 1000L);
    }

    private static void bar(WorldPaint paint, LivingEntity foe, Track track, boolean healing, float partialTick) {
        String name = EntityType.getKey(foe.getType()).getPath();
        Float hat = FACES.get(name);
        double up = foe.getBbHeight() + 0.3D + (hat == null ? 0.0F : hat);
        paint.plate(foe.getPosition(partialTick).add(0.0D, up, 0.0D), 0.85F, plate -> {
            int width = hat == null ? 32 : 40, x = -width / 2 + (hat == null ? 0 : 7);
            plate.fill(x - 2, -4, width + 4, 8, 0, DARK);
            plate.fill(x - 1, -3, width + 2, 6, 1, WOOD);
            plate.fill(x, -2, width, 4, 2, EMPTY);
            plate.fill(x, -2, width * track.trail, 4, 3, TRAIL);
            plate.fill(x, -2, width * track.health, 4, 4, healing ? GREEN : RED);
            plate.fill(x, -2, width * track.health, 1, 5, healing ? GREEN_LIGHT : RED_LIGHT);
            if (hat == null) return;
            plate.fill(x - 17, -8, 16, 16, 4, DARK);
            plate.fill(x - 16, -7, 14, 14, 5, WOOD);
            plate.face(name, x - 15, -6, 12, 6);
        });
    }
}
