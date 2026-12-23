package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.reborn.GirdersFilm;
import com.jayptucker.heroesevolved.reborn.GirdersGeometry;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.reborn.GirdersGeometry.*;

/**
 * What comes down in "NO!" ({@code reborn/Girders}): the load of girders off its rope, the two strands of it, the brick dust and
 * the chips it shakes off the wall, all but still while time is, and what it throws up when it lands. The iron is drawn with
 * the girder block's own model exactly where the real ones hung, and where the real ones lie once the server has put them there.
 */
final class GirdersArt {
    private static final float[] BRICK = rgb(0xB98A74), DUST = rgb(0xB9AB98), ROPE_TAN = rgb(0x9C8459);

    private GirdersArt() {}

    static boolean live() { return GirdersFilm.falling(0) != null; }

    static void drawLive(Canvas c) {
        PictureHouse.Spot spot = GirdersFilm.falling(c.partial());
        if (spot == null) return;
        float t = GirdersFilm.clock(c.partial());
        if (t >= ROPE - 1 && t < IRON + 1) load(c, spot, t);
        if (t >= ROPE && t < IRON + 3) hanging(c, spot, t);
        if (t >= IRON) landed(c, spot, t - IRON);
    }

    /** A place {@code o} from the middle of the load, turned over with it. */
    private static Vec3 on(PictureHouse.Spot spot, float t, double ox, double oy, double oz) {
        double a = Math.toRadians(tilt(t)), x = ox * Math.cos(a) - oy * Math.sin(a), y = ox * Math.sin(a) + oy * Math.cos(a);
        return spot.at(LOAD.x + x, LOAD.y - drop(t) + y, LOAD.z + oz);
    }

    private static void load(Canvas c, PictureHouse.Spot spot, float t) {
        float yaw = spot.turn().ordinal() * Mth.HALF_PI, roll = tilt(t) * Mth.DEG_TO_RAD;
        if (c.solid()) {
            BlockState girder = ModBlocks.GIRDER.get().defaultBlockState().setValue(RotatedPillarBlock.AXIS, Direction.Axis.X);
            for (int x = 0; x < LONG; x++) for (int y = 0; y < HIGH; y++) for (int z = 0; z < WIDE; z++)
                c.block(girder, on(spot, t, x - (LONG - 1) / 2.0, y - (HIGH - 1) / 2.0, z - (WIDE - 1) / 2.0), .5F, .5F, .5F, yaw, 0, roll);
        }
        if (!c.soft()) return;
        // Two strands from the wheel: one goes with a jolt, the other holds the load a moment by its far end.
        Vec3 wheel = spot.at(WHEEL.x, WHEEL.y, WHEEL.z);
        strand(c, wheel, on(spot, t, -2.6, 1, 0), t - ROPE, 1);
        strand(c, wheel, on(spot, t, 2.6, 1, 0), t - GOES, 2);
    }

    /** One strand of the rope: taut until {@code gone} is 0, then its two ends whip apart. */
    private static void strand(Canvas c, Vec3 top, Vec3 end, float gone, int seed) {
        if (gone < 0) { c.line(top, end, .07F, ROPE_TAN, 1, 1); return; }
        float slow = gone(ROPE + 0F) == 0 ? gone : gone, life = 34;
        if (slow > life) return;
        // What is left on the wheel swings; what is left on the load lies over it.
        int n = 9;
        Vec3[] up = new Vec3[n];
        Vec3 down = end.subtract(top);
        float still = Mth.clamp(slow / life, 0, 1), curl = 1.1F * (float) Math.exp(-slow / 11);
        for (int i = 0; i < n; i++) {
            float k = i / (float) (n - 1), sway = Mth.sin(slow * .55F + k * 5 + seed) * curl * k * k;
            up[i] = top.add(down.x * .12 * k * (1 - still) + sway, -1.7 * k + Math.abs(sway) * .7, down.z * .12 * k * (1 - still) + sway * .6);
        }
        c.ribbon(up, .06F, ROPE_TAN, 1, .9F);
    }

    /** Shaken off the wall and the scaffolding as the load slips, falling by the scene's own time: so it hangs there while that is stopped. */
    private static void hanging(Canvas c, PictureHouse.Spot spot, float t) {
        for (int i = 0; i < 34; i++) {
            boolean second = i % 2 == 1;
            float from = (second ? GOES : ROPE) + 3 * hash(i, 1), age = gone(t) - from;
            if (age <= 0 || age > 60) continue;
            double x = 4.4 + 8.6 * hash(i, 2), z = .2 + 3.2 * hash(i, 3), y = 11.2 - 2.4 * hash(i, 4) - .028 * age * age * (.7 + .5 * hash(i, 5)) - .03 * age;
            if (y < 1.05) continue;
            Vec3 at = spot.at(x + .012 * age * (hash(i, 6) - .5), y, z);
            if (c.solid()) {
                float s = .035F + .055F * hash(i, 7), spin = age * (.1F + .3F * hash(i, 8)) + i;
                c.block((i % 3 == 0 ? Blocks.BRICKS : i % 3 == 1 ? Blocks.STONE : Blocks.TERRACOTTA).defaultBlockState(), at, s, s * .8F, s, spin, spin * .7F, i);
            } else if (c.soft() && i % 2 == 0) {
                float r = .22F + .3F * hash(i, 9) + .018F * age;
                c.cloud(at.add(0, .5 + .4 * hash(i, 10), 0), r, r * 1.35F, r, i, i * 1.3F, .34F * Mth.clamp(age / 3, 0, 1) * Mth.clamp((60 - age) / 20, 0, 1), Shades.smoke(c, BRICK, 0));
            }
        }
    }

    /** The iron is in the street: chips off the paving, and dust that rolls out along the ground, up, and away. */
    private static void landed(Canvas c, PictureHouse.Spot spot, float age) {
        if (c.solid() && age < 26) for (int i = 0; i < 26; i++) {
            double a = Mth.TWO_PI * hash(i, 21), out = 1 + age * (.1 + .16 * hash(i, 22)), y = 1.1 + age * (.24 + .3 * hash(i, 23)) - .034 * age * age;
            if (y < 1.03) continue;
            float s = .05F + .08F * hash(i, 24), spin = age * (.2F + .4F * hash(i, 25));
            c.block((i % 3 == 0 ? Blocks.STONE_BRICKS : i % 3 == 1 ? Blocks.COBBLESTONE : Blocks.BRICKS).defaultBlockState(),
                    spot.at(UNDER.x + Math.cos(a) * (2.4 + out), y, 2 + Math.sin(a) * out), s, s, s, spin, spin * .8F, i);
        }
        if (!c.soft()) return;
        float life = 62;
        if (age > life) return;
        for (int i = 0; i < 30; i++) {
            double a = Mth.TWO_PI * (i + .6 * hash(i, 31)) / 30, burst = 1 - Math.exp(-age / (6 + 5 * hash(i, 32)));
            float r = (float) (.45 + (1.1 + .8 * hash(i, 33)) * burst), alpha = .62F * Mth.clamp(age / 1.5F, 0, 1) * Canvas.smooth(life, life * .35F, age + 14 * hash(i, 34));
            Vec3 at = spot.at(UNDER.x + Math.cos(a) * (2.2 + 3.4 * burst), 1.25 + (.2 + 1.3 * hash(i, 35)) * burst + .012 * age, 2 + Math.sin(a) * (.7 + 2.9 * burst));
            c.cloud(at, r, r * .8F, r, i, i * .9F + age * .006F, alpha, Shades.smoke(c, i % 3 == 0 ? BRICK : DUST, 0));
        }
    }
}
