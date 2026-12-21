package com.jayptucker.heroesevolved.aerolite;

import com.jayptucker.heroesevolved.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import org.joml.Vector3f;

/**
 * The faint motes Aerolite gives off, called from the blocks' {@code animateTick} (client only, but nothing here
 * names a client class): pearl and pale violet dust drifting up off the ore's open faces, and a thin, sparse column of
 * them over an active lift, as tall as its reach, with a rare white glint rising through it.
 */
public final class AeroliteMotes {
    /** The palette: pearl, pale violet, and the lilac between them (the ore texture's own tones). */
    private static final Vector3f PEARL = new Vector3f(0.93F, 0.91F, 1.0F);
    private static final Vector3f VIOLET = new Vector3f(0.74F, 0.64F, 0.96F);
    private static final Vector3f LILAC = new Vector3f(0.84F, 0.77F, 0.99F);

    private AeroliteMotes() {}

    private static Vector3f tone(RandomSource random) {
        return switch (random.nextInt(3)) {
            case 0 -> PEARL;
            case 1 -> VIOLET;
            default -> LILAC;
        };
    }

    /** One mote leaving the given face of the block at {@code pos}, drifting upward. */
    public static void rise(Level level, BlockPos pos, Direction face, RandomSource random, float size) {
        double x = pos.getX() + 0.5 + face.getStepX() * 0.55 + (face.getStepX() == 0 ? random.nextDouble() - 0.5 : 0);
        double y = pos.getY() + 0.5 + face.getStepY() * 0.55 + (face.getStepY() == 0 ? random.nextDouble() - 0.5 : 0);
        double z = pos.getZ() + 0.5 + face.getStepZ() * 0.55 + (face.getStepZ() == 0 ? random.nextDouble() - 0.5 : 0);
        level.addParticle(new DustParticleOptions(tone(random), size), x, y, z, 0, 0.6, 0);
    }

    /**
     * Over the top block of a lift with open air above it: two or three motes at random heights in the column, and now
     * and then a glint climbing slowly. Kept sparse so a lift reads as a soft shimmer, not a beam.
     */
    public static void liftColumn(Level level, BlockPos pos, RandomSource random) {
        BlockPos above = pos.above();
        if (level.getBlockState(above).is(ModBlocks.AEROLITE_BLOCK.get())) return;
        if (!AeroliteLift.open(level, above, level.getBlockState(above))) return;
        int reach = AeroliteLift.reach(level, pos);
        int motes = 2 + random.nextInt(2);
        for (int i = 0; i < motes; i++) {
            double h = random.nextDouble() * reach;
            BlockPos at = above.above((int) h);
            if (!AeroliteLift.open(level, at, level.getBlockState(at))) continue;
            level.addParticle(new DustParticleOptions(tone(random), 0.5F + random.nextFloat() * 0.3F),
                    pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1 + h, pos.getZ() + 0.2 + random.nextDouble() * 0.6,
                    0, 0.6, 0);
        }
        if (random.nextInt(4) == 0)
            level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.4, pos.getY() + 1.1,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.4, 0, 0.06 + random.nextDouble() * 0.03, 0);
    }
}
