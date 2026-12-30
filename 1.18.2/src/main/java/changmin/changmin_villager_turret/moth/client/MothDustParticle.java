package changmin.changmin_villager_turret.moth.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.particles.SimpleParticleType;

/** 천천히 내려앉으며 사그라드는 빛가루 */
final class MothDustParticle extends TextureSheetParticle {

    private final SpriteSet sprites;

    private MothDustParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, int color, float size) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.friction = 0.92F;
        this.gravity = 0.03F;
        this.hasPhysics = false;
        this.lifetime = 14 + this.random.nextInt(14);
        this.quadSize = size * (0.7F + this.random.nextFloat() * 0.6F);
        this.setColor((color >> 16 & 255) / 255.0F, (color >> 8 & 255) / 255.0F, (color & 255) / 255.0F);
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        this.setSpriteFromAge(this.sprites);
        this.alpha = Math.min(1.0F, (this.lifetime - this.age) / 6.0F);
    }

    @Override public int getLightColor(float partialTick) { return LightTexture.FULL_BRIGHT; }
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    static ParticleProvider<SimpleParticleType> of(SpriteSet sprites, int color, float size) {
        return (type, level, x, y, z, dx, dy, dz) -> new MothDustParticle(level, x, y, z, dx, dy, dz, sprites, color, size);
    }
}
