package changmin.changmin_villager_turret.crane;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;

/** 구름학이 흩날리는 깃털 */
public final class CraneFeather {

    public static final RegistryObject<SimpleParticleType> WHITE = feather("white");
    public static final RegistryObject<SimpleParticleType> LILAC = feather("lilac");
    public static final RegistryObject<SimpleParticleType> NAVY = feather("navy");

    private CraneFeather() {}

    private static RegistryObject<SimpleParticleType> feather(String colour) {
        return CraneModule.PARTICLES.register("crane_feather_" + colour, () -> new SimpleParticleType(false));
    }

    static void init() {}

    private static ParticleOptions kind(int i) {
        return i % 5 == 3 ? LILAC.get() : i % 5 == 4 ? NAVY.get() : WHITE.get();
    }

    /** 화면 쪽에서 부릅니다. */
    static void scatter(Level level, Vec3 at, int count, double speed) {
        for (int i = 0; i < count; i++) {
            double turn = level.random.nextDouble() * Math.PI * 2.0D, out = speed * (0.3D + level.random.nextDouble() * 0.8D);
            level.addParticle(kind(i), at.x, at.y, at.z, Math.cos(turn) * out, speed * (level.random.nextDouble() * 1.2D - 0.1D), Math.sin(turn) * out);
        }
    }

    /** 서버 쪽에서 부릅니다. */
    static void burst(ServerLevel level, Vec3 at, int count, double speed) {
        for (int i = 0; i < 3; i++) level.sendParticles(new ParticleOptions[]{WHITE.get(), LILAC.get(), NAVY.get()}[i], at.x, at.y, at.z, i == 0 ? count * 3 / 5 : count / 5, 0.25D, 0.3D, 0.25D, speed);
    }
}
