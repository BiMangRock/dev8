package changmin.changmin_villager_turret.swallow.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.Mth;

/** 좌우로 흔들리며 내려앉는 깃털 */
public final class SwallowFeatherParticle extends TextureSheetParticle {

    private final float sway;
    private final float size;

    private SwallowFeatherParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z);
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.friction = 0.86F;
        this.gravity = 0.12F;
        this.lifetime = 22 + this.random.nextInt(20);
        this.sway = this.random.nextFloat() * Mth.TWO_PI;
        this.size = 0.11F + this.random.nextFloat() * 0.08F;
        this.roll = this.oRoll = this.random.nextFloat() * Mth.TWO_PI;
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.oRoll = this.roll;
        if (this.onGround) return;
        double swing = Math.sin(this.age * 0.35D + this.sway) * 0.012D;
        this.xd += Math.cos(this.sway) * swing;
        this.zd += Math.sin(this.sway) * swing;
        this.roll += 0.16F * Mth.cos(this.age * 0.35F + this.sway);
    }

    /** 마지막에는 작아지며 사라집니다. */
    @Override
    public void render(VertexConsumer out, Camera camera, float partialTick) {
        this.quadSize = this.size * Mth.clamp((this.lifetime - this.age - partialTick) / 6.0F, 0.0F, 1.0F);
        super.render(out, camera, partialTick);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_OPAQUE; }

    public static ParticleProvider<SimpleParticleType> of(SpriteSet sprites) {
        return (type, level, x, y, z, dx, dy, dz) -> new SwallowFeatherParticle(level, x, y, z, dx, dy, dz, sprites);
    }
}
