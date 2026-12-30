package changmin.changmin_villager_turret.effects.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;

/** 여러 장의 그림을 처음부터 끝까지 한 번 넘기고 사라지는 입자. */
class SheetParticle extends TextureSheetParticle {

    private final SpriteSet sprites;
    private final boolean bright;

    SheetParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd,
                  SpriteSet sprites, float size, int lifetime, float gravity, boolean bright) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.bright = bright;
        this.quadSize = size;
        this.lifetime = lifetime;
        this.gravity = gravity;
        this.friction = 0.92F;
        this.hasPhysics = false;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.removed) this.setSpriteFromAge(this.sprites);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return this.bright ? LightTexture.FULL_BRIGHT : super.getLightColor(partialTick);
    }
}
