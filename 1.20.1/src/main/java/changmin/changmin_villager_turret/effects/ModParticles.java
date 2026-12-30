package changmin.changmin_villager_turret.effects;

import changmin.changmin_villager_turret.changmin_villager_turret;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** 전용 입자 효과 21종. 크기와 움직임은 effects/client/EffectParticles에 있습니다. */
public final class ModParticles {

    private static final DeferredRegister<ParticleType<?>> PARTICLES =
            DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, changmin_villager_turret.MODID);

    // 치유
    public static final RegistryObject<SimpleParticleType> HEAL_HEART = particle("heal_heart");
    public static final RegistryObject<SimpleParticleType> HEAL_PLUS = particle("heal_plus");
    public static final RegistryObject<SimpleParticleType> HEAL_LEAF = particle("heal_leaf");
    public static final RegistryObject<SimpleParticleType> PURIFY_SMOKE = particle("purify_smoke");
    public static final RegistryObject<SimpleParticleType> HOLY_FLAME = particle("holy_flame");
    // 번개, 플라즈마, 불꽃
    public static final RegistryObject<SimpleParticleType> LIGHTNING_SPARK = particle("lightning_spark");
    public static final RegistryObject<SimpleParticleType> LIGHTNING_GLOW = particle("lightning_glow");
    public static final RegistryObject<SimpleParticleType> LIGHTNING_BURST = particle("lightning_burst");
    public static final RegistryObject<SimpleParticleType> PLASMA_SPARK = particle("plasma_spark");
    public static final RegistryObject<SimpleParticleType> PLASMA_BURST = particle("plasma_burst");
    public static final RegistryObject<SimpleParticleType> FLAME = particle("flame");
    public static final RegistryObject<SimpleParticleType> FLAME_BURST = particle("flame_burst");
    // 공통
    /** 속도 자리에 색(빨강, 초록, 파랑 0~1)을 넣습니다. */
    public static final RegistryObject<SimpleParticleType> RANGE_DOT = particle("range_dot");
    public static final RegistryObject<SimpleParticleType> LEVELUP_STAR = particle("levelup_star");
    public static final RegistryObject<SimpleParticleType> LEVELUP_EMERALD = particle("levelup_emerald");
    public static final RegistryObject<SimpleParticleType> RECALL_POOF = particle("recall_poof");
    // 전투
    public static final RegistryObject<SimpleParticleType> TAUNT_MARK = particle("taunt_mark");
    public static final RegistryObject<SimpleParticleType> THORN_SPARK = particle("thorn_spark");
    public static final RegistryObject<SimpleParticleType> THORN_SLASH = particle("thorn_slash");
    /** 투사체가 맞았다는 알림. 입자로 보이지 않고 trail/client/ShotTrails가 받아 그립니다. */
    public static final RegistryObject<SimpleParticleType> SHOT_IMPACT = particle("shot_impact");
    public static final RegistryObject<SimpleParticleType> SHADOW_PUFF = particle("shadow_puff");

    private ModParticles() {}

    private static RegistryObject<SimpleParticleType> particle(String name) {
        return PARTICLES.register(name, () -> new SimpleParticleType(false));
    }

    public static void register(IEventBus bus) {
        PARTICLES.register(bus);
    }

    /** 몸 둘레에서 바깥 위로 튀어 오르게 뿌립니다. */
    public static void fountain(ServerLevel level, Entity entity, SimpleParticleType type, int count, double speed) {
        double y = entity.getY() + entity.getBbHeight() * 0.6D;
        for (int i = 0; i < count; i++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            double out = speed * (0.6D + level.random.nextDouble() * 0.4D);
            level.sendParticles(type, entity.getX() + Math.cos(angle) * 0.4D, y, entity.getZ() + Math.sin(angle) * 0.4D,
                    0, Math.cos(angle) * out, speed * (0.6D + level.random.nextDouble() * 0.8D), Math.sin(angle) * out, 1.0D);
        }
    }
}
