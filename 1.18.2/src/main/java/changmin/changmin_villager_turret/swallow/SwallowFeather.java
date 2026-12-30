package changmin.changmin_villager_turret.swallow;

import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;

/** 밤제비가 지나간 자리에 흩날리는 깃털 */
public final class SwallowFeather {

    public static final RegistryObject<SimpleParticleType> NIGHT = feather("night");
    public static final RegistryObject<SimpleParticleType> RUST = feather("rust");
    public static final RegistryObject<SimpleParticleType> SKY = feather("sky");

    private SwallowFeather() {}

    private static RegistryObject<SimpleParticleType> feather(String colour) {
        return SwallowModule.PARTICLES.register("swallow_feather_" + colour, () -> new SimpleParticleType(false));
    }

    static void init() {}

    /** 화면 쪽에서 부릅니다. */
    static void scatter(Level level, Vec3 at, int count, double speed) {
        for (int i = 0; i < count; i++) {
            SimpleParticleType type = i % 4 == 2 ? RUST.get() : i % 4 == 3 ? SKY.get() : NIGHT.get();
            double turn = level.random.nextDouble() * Math.PI * 2.0D, out = speed * (0.3D + level.random.nextDouble() * 0.8D);
            level.addParticle(type, at.x, at.y, at.z, Math.cos(turn) * out, speed * (level.random.nextDouble() * 1.1D - 0.1D), Math.sin(turn) * out);
        }
    }
}
