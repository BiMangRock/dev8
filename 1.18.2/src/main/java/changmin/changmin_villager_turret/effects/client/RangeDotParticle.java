package changmin.changmin_villager_turret.effects.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;

/**
 * 사거리 원의 점. 원은 4틱마다 다시 그려지므로 점 하나는 그 사이만 살고,
 * 어느 그림을 보일지는 게임 시간으로 정해 원이 계속 반짝이는 것처럼 이어집니다.
 */
class RangeDotParticle extends TextureSheetParticle {

    private static final int FRAMES = 8;

    private final SpriteSet sprites;
    private final int offset;

    RangeDotParticle(ClientLevel level, double x, double y, double z, double red, double green, double blue, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.offset = Math.floorMod((int) Math.floor(x * 3.0D) + (int) Math.floor(z * 5.0D), 6);
        this.quadSize = 0.17F;
        this.lifetime = 4;
        this.hasPhysics = false;
        this.setColor((float) red, (float) green, (float) blue);
        this.pickFrame();
    }

    /** 가장 작은 첫 장과 끝 장은 빼고 돌립니다. */
    private void pickFrame() {
        int frame = 1 + Math.floorMod((int) (this.level.getGameTime() / 2L) + this.offset, 6);
        this.setSprite(this.sprites.get(frame, FRAMES - 1));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.removed) this.pickFrame();
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_OPAQUE;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }
}
