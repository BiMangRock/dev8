package changmin.changmin_villager_turret.signs.client;

import changmin.changmin_villager_turret.signs.net.StatusCue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** 기절한 몹의 머리 위를 도는 별과, 느려진 몹의 발밑에 낀 서리 */
public final class StatusArt {

    private static final int MOST_STARS = 4;
    /** 별 하나가 뜻하는 남은 시간(틱) */
    private static final float STAR_TICKS = 10.0F;
    private static final int ICE_RIM = 0x8FD6FF;
    /** 서리 위의 얼음: 옆, 앞, 크기 */
    private static final double[][] ICE = {{-0.48D, 0.3D, 0.34D}, {0.46D, 0.36D, 0.42D}, {0.02D, 0.58D, 0.28D}, {-0.7D, -0.1D, 0.24D}, {0.72D, -0.12D, 0.26D}, {0.1D, -0.55D, 0.32D}};

    /** 시각은 모두 월드의 시간. 걸리지 않았으면 끝나는 때가 0 */
    private record Status(long stunFrom, long stunEnd, long slowFrom, long slowEnd) {}

    private static final Map<Integer, Status> SHOWN = new HashMap<>();

    private StatusArt() {}

    public static void receive(StatusCue message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        long now = level.getGameTime();
        Map<Integer, Status> before = new HashMap<>(SHOWN);
        SHOWN.clear();
        for (StatusCue.Row row : message.rows()) {
            Status old = before.get(row.entity());
            SHOWN.put(row.entity(), new Status(
                    old != null && old.stunEnd >= now ? old.stunFrom : now, row.stun() == 0 ? 0L : now + row.stun(),
                    old != null && old.slowEnd >= now ? old.slowFrom : now, row.slow() == 0 ? 0L : now + row.slow()));
        }
    }

    static void clear() {
        SHOWN.clear();
    }

    /** 느려진 몹에게서 떨어지는 눈송이 */
    static void tick(ClientLevel level) {
        for (Map.Entry<Integer, Status> one : SHOWN.entrySet()) {
            if (one.getValue().slowEnd <= level.getGameTime() || level.random.nextInt(5) != 0) continue;
            if (!(level.getEntity(one.getKey()) instanceof LivingEntity body) || !body.isAlive()) continue;
            level.addParticle(ParticleTypes.SNOWFLAKE, body.getRandomX(0.6D), body.getRandomY(), body.getRandomZ(0.6D), 0.0D, -0.03D, 0.0D);
        }
    }

    static void draw(WorldPaint paint, ClientLevel level, float partialTick) {
        if (SHOWN.isEmpty()) return;
        float now = partialTick;
        long time = level.getGameTime();
        for (Map.Entry<Integer, Status> one : SHOWN.entrySet()) {
            if (!(level.getEntity(one.getKey()) instanceof LivingEntity body) || !body.isAlive() || body.isInvisible()) continue;
            Status status = one.getValue();
            Vec3 at = body.getPosition(partialTick);
            float stun = status.stunEnd - time - now, slow = status.slowEnd - time - now;
            if (stun > 0.0F) stars(paint, body, at, stun, status.stunEnd - status.stunFrom - stun, (time % 100000L + now) / 20.0F);
            if (slow > 0.0F && body.isOnGround()) frost(paint, body, at, slow, status.slowEnd - status.slowFrom - slow);
        }
    }

    /** 풀릴 때가 가까우면 별이 하나씩 줄어듭니다. */
    private static void stars(WorldPaint paint, LivingEntity body, Vec3 at, float left, float age, float seconds) {
        int count = Mth.clamp(Mth.ceil(left / STAR_TICKS), 1, MOST_STARS);
        double reach = body.getBbWidth() * 0.6D + 0.15D, size = 0.3D * DamageNumbers.overshoot(age / 5.0F);
        for (int i = 0; i < count; i++) {
            double angle = seconds * 4.0D + Mth.TWO_PI * i / count + body.getId();
            Vec3 star = at.add(Math.cos(angle) * reach, body.getBbHeight() + 0.2D + Math.sin(angle * 2.0D) * 0.05D, Math.sin(angle) * reach);
            paint.sprite(Sprite.STAR, star, size, 1.0F);
        }
    }

    private static void frost(WorldPaint paint, LivingEntity body, Vec3 at, float left, float age) {
        double size = Math.max(0.75D, body.getBbWidth() * 1.25D);
        float shown = Mth.clamp(left / 6.0F, 0.0F, 1.0F);
        double grown = size * DamageNumbers.overshoot(age / 7.0F);
        paint.decal(Sprite.FROST, at.x, at.y + 0.025D, at.z, grown, 0.9F * shown);
        paint.ring(at.x, at.z, at.y + 0.035D, grown * 1.06D, 0.05D, ICE_RIM, 0.8F * shown);
        for (int i = 0; i < ICE.length; i++) {
            double tall = ICE[i][2] * size * DamageNumbers.overshoot((age - 1.0F - i) / 5.0F);
            if (tall > 0.01D) paint.sprite(Sprite.ICE, at.add(ICE[i][0] * size, tall * 0.5D, ICE[i][1] * size), tall, shown);
        }
    }
}
