package changmin.changmin_villager_turret.signs.client;

import changmin.changmin_villager_turret.api.TurretLook;
import changmin.changmin_villager_turret.signs.net.LevelCue;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** 레벨이 오른 터렛 옆에 솟는 글자. 모습이 바뀌는 레벨에는 빛기둥 속에서 바뀝니다. */
public final class LevelUpArt {

    private static final int GOLD = 0xFFE08A;
    private static final int AMBER = 0xFFB93A;
    private static final int BROWN = 0x6B3A00;
    private static final float SMALL_SECONDS = 1.8F;
    private static final float GROWN_SECONDS = 3.0F;
    private static final double PILLAR_HEIGHT = 9.0D;

    private record Up(int entity, int level, boolean grown, long from) {
        float seconds() { return this.grown ? GROWN_SECONDS : SMALL_SECONDS; }
    }

    private static final List<Up> UPS = new ArrayList<>();

    private LevelUpArt() {}

    public static void receive(LevelCue message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        // 한꺼번에 여러 레벨이 올라도 글자는 마지막 것 하나만. 빛기둥은 이어받습니다
        boolean grown = message.grown() || UPS.stream().anyMatch(up -> up.entity == message.entity() && up.grown && level.getGameTime() - up.from < 10L);
        UPS.removeIf(up -> up.entity == message.entity());
        UPS.add(new Up(message.entity(), message.level(), grown, level.getGameTime()));
    }

    static void clear() {
        UPS.clear();
    }

    static void draw(WorldPaint paint, ClientLevel level, float partialTick) {
        if (UPS.isEmpty()) return;
        UPS.removeIf(up -> level.getGameTime() - up.from > up.seconds() * 20.0F || level.getEntity(up.entity) == null);
        for (Up up : UPS) {
            if (!(level.getEntity(up.entity) instanceof LivingEntity turret)) continue;
            float age = (level.getGameTime() - up.from + partialTick) / 20.0F;
            Vec3 at = turret.getPosition(partialTick);
            float tall = turret.getBbHeight() * TurretLook.scale(turret);
            double side = 0.7D + turret.getBbWidth() * 0.6D;
            float out = Mth.clamp((up.seconds() - age) * 3.0F, 0.0F, 1.0F);
            float pop = DamageNumbers.overshoot(age * 4.0F);
            String text = I18n.get("changmin_villager_turret.signs.level", up.level);
            if (!up.grown) {
                if (age < 1.0F) paint.ring(at.x, at.z, at.y + 0.04D, 0.6D + age * 1.3D, 0.09D, GOLD, 1.0F - age);
                float rise = Math.min(1.0F, age / 1.2F);
                paint.text(text, at.add(0.0D, tall * 0.65D + rise * 0.5D, 0.0D), side, 2.8F * pop, GOLD, BROWN, out);
                continue;
            }
            pillar(paint, at, age);
            paint.text(text, at.add(0.0D, tall * 0.75D, 0.0D), side + 0.35D, 3.6F * pop, GOLD, BROWN, out);
            if (age > 0.25F) paint.text(I18n.get("changmin_villager_turret.signs.new_look"), at.add(0.0D, tall * 0.75D - 0.55D, 0.0D), side + 0.35D, 1.0F, 0xFFFFFF, 0x1C2A1A, out);
        }
    }

    /** 모습이 바뀌는 순간에 가장 밝아서, 빛 속에서 바뀌는 것처럼 보입니다. */
    private static void pillar(WorldPaint paint, Vec3 at, float age) {
        float show = Mth.clamp(age * 12.0F, 0.0F, 1.0F) * Mth.clamp((2.6F - age) * 1.3F, 0.0F, 1.0F);
        float flash = 1.0F + 2.2F * Mth.clamp(1.0F - age * 1.4F, 0.0F, 1.0F);
        if (show > 0.0F) {
            paint.pillar(at.x, at.z, at.y + 0.03D, 0.85D * show, PILLAR_HEIGHT, age, AMBER, 0.2F * show * flash);
            paint.pillar(at.x, at.z, at.y + 0.03D, 0.58D * show, PILLAR_HEIGHT, -age, GOLD, 0.24F * show * flash);
        }
        for (int i = 0; i < 3; i++) {
            float wave = (age - i * 0.35F) / 1.3F;
            if (wave > 0.0F && wave < 1.0F) paint.ring(at.x, at.z, at.y + 0.04D, 0.6D + wave * 2.3D, 0.1D, GOLD, 1.0F - wave);
        }
    }
}
