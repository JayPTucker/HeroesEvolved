package com.jayptucker.heroesevolved.particles;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/**
 * One of Pyrokinesis's pixel flames as a particle (Trello #286): it plays the tongue's eight frames over its life, full
 * bright, drifting the way it was thrown and rising as it burns down. Pyro's particle effects ({@code PyroEffects}) and
 * fire-wielding gifted mobs spit these in place of vanilla's flame, so every Pyro flame comes from the same art.
 */
public final class PyroFlameParticle extends TextureSheetParticle {
    private final SpriteSet sprites;

    private PyroFlameParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites) {
        super(level, x, y, z, dx, dy, dz);
        this.sprites = sprites;
        // Exactly as thrown: the base class adds a random drift of its own.
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.friction = .9F;
        this.gravity = -.015F;
        this.hasPhysics = false;
        this.lifetime = 9 + random.nextInt(7);
        this.quadSize = .2F + random.nextFloat() * .14F;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (removed) return;
        setSpriteFromAge(sprites);
        quadSize *= .965F;
        // Burns out over its last third.
        float left = 1 - (float) age / lifetime;
        alpha = Math.min(1, left * 3);
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    // Fire makes its own light.
    @Override protected int getLightColor(float partial) { return 0xF000F0; }

    public static final class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) { this.sprites = sprites; }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z,
                                       double dx, double dy, double dz) {
            return new PyroFlameParticle(level, x, y, z, dx, dy, dz, sprites);
        }
    }
}
