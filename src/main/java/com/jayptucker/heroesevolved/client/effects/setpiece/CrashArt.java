package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.reborn.CrashClient;
import com.jayptucker.heroesevolved.reborn.CrashGeometry;
import com.jayptucker.heroesevolved.reborn.SeamEntity;
import com.jayptucker.heroesevolved.reborn.SmokePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * Where the light of Chapter Two came down ({@code reborn/CrashSite}, its places {@link CrashGeometry}'s):
 * <ul>
 *   <li><b>The smoke</b>: one tall column over the crater that leans with the wind, black at its foot and thin and pale where it
 *       ends. It is seen from the town, a quarter of an hour's walk off, and is what they follow. By night its foot glows.</li>
 *   <li><b>What still burns</b>: low flames on the stumps and heaps along the furrow, each with its own thread of smoke.</li>
 *   <li><b>The seam</b> the Endborn came by ({@link SeamEntity}): their violet lens, wide open, dragging ash off the ground into
 *       it. It swells for whoever comes next, shivers as it is struck and stands narrower the more it is worn.</li>
 * </ul>
 * Palette: soot {@code 1B1714}, ash {@code 8D857C}, embers {@code FF7A2A}, the Endborn's violet {@code B56CFF}.
 */
final class CrashArt {
    private static final float[] SOOT = rgb(0x1B1714), ASH = rgb(0x8D857C), EMBER = rgb(0xFF7A2A), VIOLET = rgb(0xB56CFF), GRIT = rgb(0x2B2622), PALE = rgb(0x6E655D);
    /** From how far off the smoke is seen, in blocks; and within how far what burns is drawn. */
    private static final double SEEN = 1500, NEAR = 110;
    /** How many billows are in the column, and how long one takes to the top, in ticks. */
    private static final int BILLOWS = 60;
    private static final float CLIMBS = 1150;
    /** It gathers speed as it climbs, so the billows are closest together at its foot, where they are smallest. */
    private static final double RISES = 1.5;

    private CrashArt() {}

    static boolean live() { return CrashClient.smoke() != null || !SeamEntity.client().isEmpty(); }

    static void drawLive(Canvas c) {
        SmokePayload smoke = CrashClient.smoke();
        if (smoke != null) {
            CrashGeometry.Place place = new CrashGeometry.Place(smoke.crater(), smoke.yaw());
            column(c, place, smoke.thick());
            for (int i = 0; i < CrashGeometry.EMBERS.length; i++) burns(c, place, i, smoke.thick());
        }
        for (SeamEntity seam : SeamEntity.client()) seam(c, seam);
    }

    // ------------------------------------------------------------------ the smoke

    private static void column(Canvas c, CrashGeometry.Place place, float thick) {
        if (c.solid()) return;
        Vec3 foot = place.at(CrashGeometry.SMOKE).add(0, .4 - CrashGeometry.depth(CrashGeometry.SMOKE[0], CrashGeometry.SMOKE[1]), 0), eye = c.camera();
        double far = foot.subtract(eye).horizontalDistance();
        float seen = (float) Mth.clamp((SEEN - far) / 300, 0, 1);
        if (seen <= 0) return;
        // Past what the game draws, all of it is drawn nearer and as much smaller, so that it looks the same (LampArt).
        double most = Minecraft.getInstance().gameRenderer.getRenderDistance() * 2.4, near = Math.min(1, most / (far + 1));
        // From the town it stands as high in the sky as from halfway there: a column its true size is a thread from so far.
        double grows = Mth.clamp(far / 330, 1, 2);
        // And where the land drawn ends before it, its foot is lost in the haze and doesn't hang there.
        float lost = (float) Mth.clamp((far - Minecraft.getInstance().gameRenderer.getRenderDistance()) / 100, 0, 1);
        float time = c.time(), night = 1 - Mth.clamp((c.daylight - .2F) / .5F, 0, 1);
        if (c.glow()) {
            float breath = VisualComfort.reduceFlashing() ? .8F : .75F + .25F * Mth.sin(time * .07F) * Mth.sin(time * .031F);
            // Its foot is lit from below: hardly by day, and by night it is what they see first.
            Radiance.glow(c, to(eye, foot.add(0, 3, 0), near), (float) ((7 + far / 60) * near), EMBER, seen * thick * breath * (.16F + .5F * night), .15F, .4F, 11);
            return;
        }
        int n = Math.round(BILLOWS * (.55F + .45F * thick));
        for (int i = 0; i < n; i++) {
            float run = (time / CLIMBS + i / (float) n) % 1, own = hash(71, i), in = (float) Math.pow(run, RISES) * (.7F + .3F * thick), up = (float) (in * CrashGeometry.TALL * grows);
            // The wind has it the more the higher it is; and it rolls round itself as it climbs.
            double lean = 46 * grows * Math.pow(in, 1.55), wide = (1.5 + 12 * Math.pow(in, .8)) * grows, roll = i * 2.4 + time * .004 * (own < .5F ? 1 : -1);
            Vec3 at = foot.add(CrashGeometry.LEANS.x * lean + Math.cos(roll) * wide * .42, up, CrashGeometry.LEANS.z * lean + Math.sin(roll) * wide * .42);
            float size = (float) (wide * (.72 + .5 * own)), alpha = seen * thick * (.86F - .5F * in) * smooth(0, .03F + .3F * lost, run) * (1 - smooth(.72F, 1, run));
            // Lit from below as high as nine blocks; and by night, from far off, higher: that is all of the fire there is to see from there.
            double lit = 9 + night * Math.min(60, far * .1);
            float heat = (.55F + .3F * night) * (float) Math.pow(1 - Math.min(1, up / lit), 2);
            c.cloud(to(eye, at, near), (float) (size * near), (float) (size * .86 * near), (float) (size * near), i % 7, i + time * .0016F * (own - .5F), alpha,
                    Shades.smoke(c, mix(SOOT, ASH, Math.min(1, .12F + in * 1.15F)), heat));
        }
    }
    private static Vec3 to(Vec3 eye, Vec3 at, double near) { return near >= 1 ? at : eye.add(at.subtract(eye).scale(near)); }
    private static float[] mix(float[] a, float[] b, float k) { return new float[] {Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1]), Mth.lerp(k, a[2], b[2])}; }

    // ------------------------------------------------------------------ what still burns

    private static void burns(Canvas c, CrashGeometry.Place place, int i, float thick) {
        float[] ember = CrashGeometry.EMBERS[i];
        // (Later there is less of it left.)
        if (c.solid() || hash(83, i) > thick * 1.4F) return;
        Vec3 at = place.at(ember[0], ember[1]);
        double off = at.subtract(c.camera()).horizontalDistance();
        BlockPos ground = BlockPos.containing(at);
        if (off > NEAR || !c.level.hasChunkAt(ground)) return;
        at = new Vec3(at.x, ground(c, ground.getX(), ground.getZ()) + .04, at.z);
        float time = c.time(), big = 1.5F * ember[2] * (.6F + .4F * thick), clear = (float) Mth.clamp((NEAR - off) / 20, 0, 1), flicker = VisualComfort.reduceFlashing() ? .9F : .82F + .18F * Mth.sin(time * .31F + i * 2.1F);
        for (int j = 0; j < 3; j++) {
            double turn = i * 1.7 + j * Mth.TWO_PI / 3;
            Vec3 foot = at.add(Math.cos(turn) * .32 * big, 0, Math.sin(turn) * .32 * big);
            float high = big * (.55F + .28F * Mth.sin(time * .17F + i + j * 2.2F)) * (j == 0 ? 1.25F : .8F);
            PyroArt.emberFlame(c, foot, foot.add(.05 * Mth.sin(time * .11F + j), high, .05 * Mth.cos(time * .13F + j)), .11F * big, time * .22F + i * 3 + j * 1.3F, clear * .9F);
        }
        Radiance.lamp(c, at.add(0, .5, 0), 3.6F * big, EMBER, clear * flicker * .6F, false, 0, i);
        if (!c.soft() || off > 60) return;
        for (int j = 0; j < 5; j++) {
            float run = (time / 130 + j / 5F + hash(89, i)) % 1, size = big * (.16F + .5F * run);
            Vec3 p = at.add(CrashGeometry.LEANS.scale(3.2 * run * run)).add(.1 * Mth.sin(time * .05F + j * 2), .5 * big + 3.4 * run, .1 * Mth.cos(time * .04F + j));
            c.cloud(p, size, size * .85F, size, (i + j) % 7, j + time * .01F, clear * .5F * smooth(0, .15F, run) * (1 - run), Shades.smoke(c, mix(SOOT, ASH, .45F + .5F * run), .25F * (1 - run) * (1 - run)));
        }
    }

    /** The top of what lies there, under any tree. (A screen isn't told the height without leaves: only the server knows that one.) */
    private static int ground(Canvas c, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, c.level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        for (int i = 0; i < 30 && (c.level.getBlockState(p).is(BlockTags.LEAVES) || c.level.getBlockState(p).getCollisionShape(c.level, p).isEmpty()); i++) p.move(Direction.DOWN);
        return p.getY() + 1;
    }

    // ------------------------------------------------------------------ the seam

    private static void seam(Canvas c, SeamEntity seam) {
        Vec3 at = seam.getPosition(c.partial());
        double off = at.distanceTo(c.camera());
        float wide = seam.wide(c.partial());
        if (off > 160 || wide <= 0) return;
        float time = c.time(), struck = seam.shaken(c.partial()), swollen = seam.swollen(c.partial()), whole = seam.getHealth() / seam.getMaxHealth(), seed = seam.getId() % 13;
        // Struck, it jumps sideways and its edges come together for a moment.
        float open = wide * (.5F + .4F * whole) * (1 - .45F * struck) * (1 + .7F * swollen), seen = Math.min(1, wide * 4);
        Vec3 foot = at.add(.14 * struck * Mth.sin(time * 5.3F), 0, .14 * struck * Mth.cos(time * 4.1F));
        double tall = 3.2 * (.55 + .45 * wide) + .35 * swollen;
        FreighterArt.lens(c, foot, tall, open, seen, time * (.6F + 1.2F * (1 - whole)));
        float bright = Math.min(1.4F, .55F + .5F * swollen + .8F * struck);
        Radiance.lamp(c, foot.add(0, 1.6, 0), 8.5F, VIOLET, seen * bright, true, 0, seed);
        Radiance.glow(c, foot.add(0, tall * .5, 0), 1.7F + open + .6F * swollen, VIOLET, .34F * seen * bright, 0, .5F, seed);
        if (c.glow() && whole < .75F) for (int i = 0; i < 4; i++) {
            // Worn, it comes apart at its edges: light runs off them and is gone.
            if (hash(97, i) > (1 - whole) * 1.4F) continue;
            float run = (time * .045F + hash(101, i)) % 1, v = .2F + .6F * hash(103, i), side = i % 2 == 0 ? 1 : -1;
            double turn = i * 1.9 + seed;
            Vec3 from = foot.add(Math.cos(turn) * .3 * side, v * tall, Math.sin(turn) * .3 * side);
            Vec3[] line = new Vec3[6];
            for (int j = 0; j < 6; j++) { double k = run * .8 + j * .05; line[j] = from.add(Math.cos(turn) * k * side, .35 * Math.sin(j * 1.9 + time * .4) * .3, Math.sin(turn) * k * side); }
            c.ribbon(line, .03F, VIOLET, seen * .8F * (1 - run), 0);
        }
        if (c.solid()) for (int i = 0; i < 16; i++) {
            // Ash and grit off the burnt ground, drawn into it.
            float in = (time * (.012F + .02F * swollen) + hash(7, i)) % 1, turn = hash(i, 3) * Mth.TWO_PI + in * 2.6F, r = (1 - in * in) * 2.6F, size = .06F * seen * (1 - in * .5F) * Math.min(1, in * 7);
            c.box(foot.add(Mth.cos(turn) * r, .06 + in * in * 1.7, Mth.sin(turn) * r), size, size * .7F, size, turn, in * 6, in * 3, i % 3 == 0 ? PALE : GRIT, 1);
        }
    }
}
