package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.newpower.NewHero;
import com.jayptucker.heroesevolved.newpower.NewPowerSweepGameTests;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Ground to dig, and what each of Geokinesis's moves wants to find before it can be pressed. */
public final class GeoFixtures {
    private GeoFixtures() {}

    static final String STAMP = GeoMoves.Move.STAMP.key, ROCK = GeoMoves.Move.ROCK.key, SHACKLE = GeoMoves.Move.SHACKLE.key, PILLAR = GeoMoves.Move.PILLAR.key, MOUNTAIN = GeoMoves.Move.MOUNTAIN.key;

    /** Four deep and right across the test's room. */
    static void ground(GameTestHelper h, Block block) {
        for (int x = 0; x <= 11; x++) for (int y = -2; y <= 1; y++) for (int z = 0; z <= 11; z++)
            h.getLevel().setBlock(h.absolutePos(new BlockPos(x, y, z)), block.defaultBlockState(), 2);
    }
    static NewHero hero(GameTestHelper h, int level, String... nodes) { return hero(h, level, false, nodes); }
    static NewHero hero(GameTestHelper h, int level, boolean real, String... nodes) {
        ground(h, Blocks.STONE);
        NewHero hero = new NewHero(h, ModAbilities.PHASING_ID, level, real, nodes);
        DensityService.track(hero.p);
        return hero;
    }
    static void hold(NewHero hero, String key) {
        hero.ready();
        AbilityUseResult result = hero.press(key);
        hero.ok(result == AbilityUseResult.SUCCESS, key + " was refused (" + result + "): " + hero.told);
    }
    static void tap(NewHero hero, String key) { hold(hero, key); hero.release(key); }
    static void near(NewHero hero, double is, double should, String what) { hero.ok(Math.abs(is - should) < .06 * should + .05, what + ": " + is + ", not " + should); }
    static float blow(double base, int level) { return (float) (base * NewPowers.grown(level)); }
    /** The block of ground under a place {@code x} to the side of them and {@code z} ahead. */
    static BlockPos under(ServerPlayer p, double x, double z) { return BlockPos.containing(p.position().add(x, -.5, z)); }
    /** One of theirs, open next tick. */
    static Pits.Pit pit(ServerPlayer p, int depth, double... xz) {
        List<BlockPos> cells = new java.util.ArrayList<>();
        for (int i = 0; i < xz.length; i += 2) cells.add(under(p, xz[i], xz[i + 1]));
        return Pits.open(p, cells, depth, 1);
    }

    /** For the sweep over every move of every new power: {@code move} can be pressed. */
    public static void stage(NewHero hero, LivingEntity foe, String move, Press how) {
        ground(hero.h, Blocks.STONE);
        // Putting one back needs one.
        if (move.equals(STAMP) && how == Press.SNEAK) { pit(hero.p, 1, 0, 4).due = 0; Pits.tick(hero.p.getServer()); }
    }
    public static LivingEntity friend(NewHero hero, double x, double z) { LivingEntity t = NewPowerSweepGameTests.friend(hero, x, z); t.setOnGround(true); return t; }
    public static Vec3 middle(LivingEntity t) { return t.getBoundingBox().getCenter(); }
}
