package changmin.changmin_villager_turret.signs.client;

import changmin.changmin_villager_turret.signs.SignsClientConfig;
import changmin.changmin_villager_turret.signs.net.DamageCue;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 적이 맞을 때 튀어 오르는 피해 숫자. 빠르게 이어 맞으면 하나로 합칩니다. */
public final class DamageNumbers {

    private static final long LIFE_MS = 1000L;
    private static final long JOIN_MS = 250L;
    /** 한 화면에 띄우는 한도. 넘으면 오래된 것부터 지웁니다. */
    private static final int MOST = 60;

    private static final List<Pop> POPS = new ArrayList<>();
    private static int count;

    private static final class Pop {
        final int entity;
        final boolean poison;
        final Vec3 at;
        /** 겹치지 않게 옆으로 비켜난 거리 */
        final double side;
        final long bornAt;
        long hitAt;
        float amount;
        boolean big;

        Pop(int entity, boolean poison, Vec3 at, double side, long now) {
            this.entity = entity;
            this.poison = poison;
            this.at = at;
            this.side = side;
            this.bornAt = now;
        }
    }

    private DamageNumbers() {}

    public static void receive(DamageCue message) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !SignsClientConfig.DAMAGE_NUMBERS.get()) return;
        long now = Util.getMillis();
        for (DamageCue.Hit hit : message.hits()) {
            boolean poison = hit.kind() == DamageCue.Kind.POISON;
            Pop pop = null;
            for (Pop other : POPS) if (other.entity == hit.entity() && other.poison == poison && now - other.hitAt < JOIN_MS) pop = other;
            if (pop == null) {
                Entity foe = mc.level.getEntity(hit.entity());
                if (foe == null) continue;
                if (POPS.size() >= MOST) POPS.remove(0);
                double side = (count++ % 3 - 1) * 0.28D;
                pop = new Pop(hit.entity(), poison, foe.position().add(0.0D, foe.getBbHeight() + 0.45D, 0.0D), side, now);
                POPS.add(pop);
            } else {
                pop.big |= !poison && pop.amount + hit.amount() >= 10.0F;
            }
            pop.amount += hit.amount();
            pop.big |= hit.kind() == DamageCue.Kind.BIG;
            pop.hitAt = now;
        }
    }

    static void clear() {
        POPS.clear();
    }

    static void draw(WorldPaint paint) {
        if (POPS.isEmpty()) return;
        long now = Util.getMillis();
        POPS.removeIf(pop -> now - pop.hitAt > LIFE_MS);
        for (Pop pop : POPS) {
            float age = (now - pop.hitAt) / 1000.0F;
            float rise = Mth.clamp((now - pop.bornAt) / 900.0F, 0.0F, 1.0F);
            rise = 1.0F - (1.0F - rise) * (1.0F - rise);
            float size = (pop.poison ? 1.3F : pop.big ? 2.6F : 1.7F) * overshoot(age * 7.0F);
            paint.text(shown(pop.amount) + (pop.big ? "!" : ""), pop.at.add(0.0D, rise * 0.7D, 0.0D), pop.side * (1.0D + rise), size,
                    pop.poison ? 0x9BF06A : pop.big ? 0xFFD24A : 0xFFFFFF, pop.poison ? 0x1D4A12 : pop.big ? 0x7A2A00 : 0x40201A, (1.0F - age) * 3.5F);
        }
    }

    private static String shown(float amount) {
        return amount < 1.0F ? String.format(Locale.ROOT, "%.1f", Math.max(0.1F, amount)) : String.valueOf(Math.round(amount));
    }

    /** 0에서 1로, 조금 넘쳤다가 돌아옵니다. */
    static float overshoot(float k) {
        float left = Mth.clamp(k, 0.0F, 1.0F) - 1.0F;
        return 1.0F + 2.7F * left * left * left + 1.7F * left * left;
    }
}
