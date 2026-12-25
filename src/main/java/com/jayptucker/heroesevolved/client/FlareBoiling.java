package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.FlareGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FogType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Open water boiling under the flare's sun, about a day after it hits (flare/FlareGeometry.boiling), drawn by each
 * client round its own camera, as vanilla draws a bubble column: bubbles bursting on every open surface, steam coming
 * off it, its rolling sound now and then, and bubbles streaming up past a swimmer. Nothing is sent for it: the server
 * says only how far the land has gone ({@link FlareClient#swelter}), and scalds what is in it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class FlareBoiling {
    /** Columns looked at each tick, within this many blocks of the camera. */
    static final int LOOKS = 48, REACH = 16;

    private FlareBoiling() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused() || !FlareClient.overhead() || !FlareGeometry.boiling(FlareClient.swelter())
                || level.getSkyDarken() >= 4) return;
        RandomSource random = level.random;
        Vec3 eye = mc.gameRenderer.getMainCamera().getPosition();
        for (int i = 0; i < LOOKS; i++) {
            int x = Mth.floor(eye.x + (random.nextDouble() * 2 - 1) * REACH), z = Mth.floor(eye.z + (random.nextDouble() * 2 - 1) * REACH);
            BlockPos water = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
            if (!level.getFluidState(water).is(FluidTags.WATER) || !level.canSeeSky(water.above())
                    || com.jayptucker.heroesevolved.helix.MeteorDeflector.sheltered(level, water)) continue;
            double px = x + random.nextDouble(), pz = z + random.nextDouble();
            double top = water.getY() + level.getFluidState(water).getHeight(level, water);
            level.addParticle(ParticleTypes.BUBBLE_POP, px, top + .02, pz, (random.nextDouble() - .5) * .04, .03, (random.nextDouble() - .5) * .04);
            // The surface rolls: droplets jump off it.
            for (int s = 0; s < 3; s++) level.addParticle(ParticleTypes.SPLASH, px + (random.nextDouble() - .5) * .5, top + .05, pz + (random.nextDouble() - .5) * .5, 0, .1, 0);
            if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.BUBBLE, px, top - .3 - random.nextDouble() * .6, pz, 0, .12, 0);
            // Thin steam: a cloud particle is a big white puff, and read as snow on the water (the flare preview).
            if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.WHITE_SMOKE, px, top + .1, pz, 0, .02 + random.nextDouble() * .015, 0);
            if (random.nextInt(90) == 0)
                level.playLocalSound(water, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.AMBIENT, .45F, .7F + .35F * random.nextFloat(), false);
        }
        // Under it: bubbles streaming up round the swimmer.
        if (mc.gameRenderer.getMainCamera().getFluidInCamera() == FogType.WATER
                && com.jayptucker.heroesevolved.flare.FlareLand.openWater(level, BlockPos.containing(eye)))
            for (int i = 0; i < 6; i++)
                level.addParticle(ParticleTypes.BUBBLE, eye.x + (random.nextDouble() - .5) * 4, eye.y - 1 - random.nextDouble(), eye.z + (random.nextDouble() - .5) * 4, 0, .2, 0);
    }
}
