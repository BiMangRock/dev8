package changmin.changmin_villager_turret.signs.client;

import changmin.changmin_villager_turret.mounts.MountedHero;
import changmin.changmin_villager_turret.signs.net.PlaceCue;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/** 스폰알로 놓은 터렛이 하늘에서 떨어져 내려앉는 모습. 영웅은 자기 색 빛기둥과 함께 옵니다. */
public final class LandingArt {

    private static final float FALL_TICKS = 8.0F;
    private static final float LENGTH_TICKS = 46.0F;
    private static final double FALL_HEIGHT = 6.0D;
    private static final int DUST = 0xD8C19A, ICE = 0xEEF8FF, GOLD = 0xFFE08A;

    private static final class Landing {
        final boolean hero;
        final int since;
        /** 떨어지기 시작하는 높이. 천장이 낮으면 그만큼만. 아직 재지 않았으면 음수 */
        double height = -1.0D;
        boolean landed;
        /** 터렛이 화면에 나타나기를 기다린 틱 */
        int waited;

        Landing(boolean hero, int since) {
            this.hero = hero;
            this.since = since;
        }
    }

    private static final Map<Integer, Landing> LANDINGS = new HashMap<>();

    private LandingArt() {}

    /** 터렛보다 먼저 올 수도 있어서, 시간은 터렛이 화면에 나타난 때부터 셉니다. */
    public static void receive(PlaceCue message) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Entity turret = level.getEntity(message.entity());
        LANDINGS.put(message.entity(), new Landing(message.hero(), turret == null ? 0 : turret.tickCount));
    }

    static void clear() {
        LANDINGS.clear();
    }

    private static float age(Landing landing, Entity turret, float partialTick) {
        return Math.max(0.0F, turret.tickCount - landing.since + partialTick);
    }

    /** 방금 내려앉아 명패를 보여 줄 터렛인지 */
    public static boolean isFresh(Entity turret) {
        Landing landing = LANDINGS.isEmpty() ? null : LANDINGS.get(turret.getId());
        return landing != null && landing.landed;
    }

    /** 몸을 그리기 전에 하늘로 올리고, 닿는 순간에는 납작하게 누릅니다. */
    public static void fall(LivingEntity turret, float partialTick, PoseStack pose) {
        Landing landing = LANDINGS.isEmpty() ? null : LANDINGS.get(turret.getId());
        if (landing == null || turret instanceof MountedHero hero && hero.getMount().isMounted()) return;
        float age = age(landing, turret, partialTick);
        if (age < FALL_TICKS) {
            float down = age / FALL_TICKS;
            pose.translate(0.0D, height(landing, turret) * (1.0F - down * down), 0.0D);
            pose.scale(0.9F, 1.14F, 0.9F);
            return;
        }
        float since = (age - FALL_TICKS) / 20.0F;
        if (since > 0.4F) return;
        float press = (float) Math.exp(-since * 9.0F) * Mth.cos(since * 20.0F) * 0.3F;
        pose.scale(1.0F + press, 1.0F - press, 1.0F + press);
    }

    private static double height(Landing landing, LivingEntity turret) {
        if (landing.height < 0.0D) {
            Vec3 top = turret.position().add(0.0D, turret.getBbHeight(), 0.0D);
            HitResult roof = turret.level().clip(new ClipContext(top, top.add(0.0D, FALL_HEIGHT, 0.0D), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, turret));
            landing.height = roof.getType() == HitResult.Type.MISS ? FALL_HEIGHT : Math.max(0.0D, roof.getLocation().y - top.y);
        }
        return landing.height;
    }

    static void tick(ClientLevel level) {
        if (LANDINGS.isEmpty()) return;
        LANDINGS.entrySet().removeIf(one -> {
            Entity turret = level.getEntity(one.getKey());
            Landing landing = one.getValue();
            // 터렛이 아직 도착하지 않았으면 잠깐 기다립니다
            if (turret == null) return landing.landed || landing.waited++ > 40;
            float age = age(landing, turret, 0.0F);
            if (!landing.landed && age >= FALL_TICKS) {
                landing.landed = true;
                thud(level, turret, landing.hero);
            }
            return age > LENGTH_TICKS;
        });
    }

    private static void thud(ClientLevel level, Entity turret, boolean hero) {
        BlockState ground = level.getBlockState(BlockPos.containing(turret.getX(), turret.getY() - 0.2D, turret.getZ()));
        boolean solid = ground.getRenderShape() != RenderShape.INVISIBLE;
        for (int i = 0; i < 24; i++) {
            double angle = level.random.nextDouble() * Mth.TWO_PI, x = Math.cos(angle), z = Math.sin(angle), out = 0.08D + level.random.nextDouble() * 0.1D;
            if (hero && i % 2 == 0) level.addParticle(ParticleTypes.END_ROD, turret.getX() + x * 0.5D, turret.getY() + 0.15D, turret.getZ() + z * 0.5D, x * out, 0.05D + level.random.nextDouble() * 0.12D, z * out);
            else if (solid && i % 4 != 3) level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, ground), turret.getX() + x * 0.6D, turret.getY() + 0.1D, turret.getZ() + z * 0.6D, x * out * 2.0D, 0.25D, z * out * 2.0D);
            else level.addParticle(ParticleTypes.POOF, turret.getX() + x * 0.6D, turret.getY() + 0.1D, turret.getZ() + z * 0.6D, x * out, 0.02D, z * out);
        }
        level.playLocalSound(turret.getX(), turret.getY(), turret.getZ(), SoundEvents.PLAYER_BIG_FALL, SoundSource.NEUTRAL, 0.7F, hero ? 0.6F : 0.8F, false);
    }

    static void draw(WorldPaint paint, ClientLevel level, float partialTick) {
        for (Map.Entry<Integer, Landing> one : LANDINGS.entrySet()) {
            Landing landing = one.getValue();
            if (!(level.getEntity(one.getKey()) instanceof LivingEntity turret)) continue;
            Vec3 at = turret.getPosition(partialTick);
            float age = age(landing, turret, partialTick), since = (age - FALL_TICKS) / 20.0F;
            int color = landing.hero ? UnitColors.of(turret.getType()) : GOLD;
            double wide = Math.max(0.5D, turret.getBbWidth() * 0.6D);
            if (landing.hero) {
                float seconds = age / 20.0F, show = Mth.clamp(seconds * 8.0F, 0.0F, 1.0F) * Mth.clamp((2.2F - seconds) * 1.2F, 0.0F, 1.0F);
                paint.pillar(at.x, at.z, at.y + 0.03D, (wide + 0.35D) * show, 9.0D, seconds, color, 0.2F * show);
                paint.pillar(at.x, at.z, at.y + 0.03D, (wide + 0.1D) * show, 9.0D, -seconds, 0xFFFFFF, 0.06F * show);
            }
            if (since <= 0.0F) continue;
            if (since < 0.75F) {
                float out = 1.0F - (1.0F - since / 0.75F) * (1.0F - since / 0.75F);
                paint.ring(at.x, at.z, at.y + 0.04D, wide + out * 1.6D, 0.45D * (1.0F - out) + 0.06D, landing.hero ? ICE : DUST, 0.9F * (1.0F - since / 0.75F));
            }
            if (since < 1.1F) paint.ring(at.x, at.z, at.y + 0.05D, wide + since * 2.2D, 0.08D, color, 1.0F - since / 1.1F);
        }
    }
}
