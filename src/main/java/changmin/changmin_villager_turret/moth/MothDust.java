package changmin.changmin_villager_turret.moth;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.RegistryObject;

/** 나방 날개에서 떨어지는 가루. 어두운 곳에서도 스스로 빛납니다. */
public final class MothDust {

    public static final RegistryObject<SimpleParticleType> GOLD = dust("gold");
    public static final RegistryObject<SimpleParticleType> LILAC = dust("lilac");
    public static final RegistryObject<SimpleParticleType> SLEEPY = dust("sleepy");

    private MothDust() {}

    private static RegistryObject<SimpleParticleType> dust(String colour) {
        return MothModule.PARTICLES.register("moth_dust_" + colour, () -> new SimpleParticleType(false));
    }

    static void init() {}

    static void burst(ServerLevel level, Vec3 at, int count, double spread) {
        level.sendParticles(GOLD.get(), at.x, at.y, at.z, count / 2, spread, spread * 0.7D, spread, 0.03D);
        level.sendParticles(LILAC.get(), at.x, at.y, at.z, count / 2, spread, spread * 0.7D, spread, 0.03D);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, count / 8, spread * 0.4D, spread * 0.3D, spread * 0.4D, 0.08D);
    }
}
