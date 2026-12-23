package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.client.reborn.ColdFilm;
import com.jayptucker.heroesevolved.network.ShipDarkPayload;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.reborn.ShipGeometry;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.reborn.ShipGeometry.*;

/**
 * The Halcyon Drift in the story ({@code reborn/Ship}, {@code reborn/ColdRoom}). Three things:
 * <ul>
 *   <li><b>The dark across her bow</b>: not a wall of it but cloth, hung in deep pleats from the top of the tear to the deck,
 *       blacker than the hold behind it, with a slow violet light going up its folds. Tomas draws it apart in the middle and it
 *       gathers at the two sides, where it stays.</li>
 *   <li><b>Her lamp</b>, rolling down the hold on its side with its light swinging round the walls.</li>
 *   <li><b>A pod folding away</b> ({@code POD_FOLDS}): the violet lens opens behind it, and it goes into it like paper.</li>
 * </ul>
 * Palette: the Endborn's violet ({@link FreighterArt}) and void; the lamp's amber.
 */
@EventBusSubscriber(modid = com.jayptucker.heroesevolved.HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ShipArt {
    private static final float[] SEAM = rgb(0xB56CFF), SEAM_HOT = rgb(0xF0DCFF), VOID = rgb(0x05010C), FOLD = rgb(0x140A24), AMBER = rgb(0xFFB35C);
    /** Pleats to a side, and how deep one is, hanging shut and gathered up. */
    private static final int PLEATS = 9;
    private static final double SHUT_DEEP = .34, OPEN_DEEP = .5, GATHERED = .95, FAR = 176;

    private static ShipDarkPayload dark = ShipDarkPayload.NONE;

    private ShipArt() {}

    public static void told(ShipDarkPayload p) { dark = p; }
    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { dark = ShipDarkPayload.NONE; }

    static boolean live() { return dark.there() || ColdFilm.lamp(0) >= 0; }

    static void drawLive(Canvas c) {
        if (dark.there() && Vec3.atLowerCornerOf(dark.corner()).add(DARK_X, 6, 11.5).distanceToSqr(c.camera()) < FAR * FAR) hangs(c);
        float t = ColdFilm.lamp(c.partial());
        BlockPos corner = ColdFilm.corner();
        if (t >= 0 && corner != null) lamp(c, Vec3.atLowerCornerOf(corner), t);
    }

    static void draw(Canvas c, Active a, float t) { podFolds(c, a, t); }

    // ------------------------------------------------------------------ the dark

    private static void hangs(Canvas c) {
        float open = dark.parted() == ShipDarkPayload.SHUT ? 0 : dark.parted() == ShipDarkPayload.OPEN ? 1 : ShipGeometry.parted(c.level.getGameTime() - dark.parted() + c.partial());
        Vec3 o = Vec3.atLowerCornerOf(dark.corner());
        double middle = (DARK_Z0 + DARK_Z1) / 2, half = (DARK_Z1 - DARK_Z0) / 2, wide = Mth.lerp(open, half, GATHERED), deep = Mth.lerp(open, SHUT_DEEP, OPEN_DEEP);
        float time = clock(c);
        for (int side = -1; side <= 1; side += 2) {
            double edge = side < 0 ? DARK_Z0 : DARK_Z1;
            Vec3 lastFoot = null, lastTop = null;
            for (int i = 0; i <= PLEATS * 2; i++) {
                double k = i / (PLEATS * 2.0), z = edge - side * wide * k;
                // It breathes, more in the middle of it than where it is held, and swings as it is drawn.
                double sway = .07 * Math.sin(time * .045 + z * 1.3) * k + .16 * open * (1 - open) * 4 * Math.sin(k * 5 + open * 6), out = ((i & 1) == 0 ? -1 : 1) * deep / 2 * (.75 + .5 * hash(i, side + 3));
                Vec3 foot = o.add(DARK_X + out * 1.25 + sway, DARK_Y0 + .01, z), top = o.add(DARK_X + out * .8 + sway * .3, DARK_Y1 + .4, z);
                if (lastFoot != null) {
                    if (c.solid()) sheet(c, lastFoot, foot, top, lastTop, (i & 1) == 0 ? VOID : FOLD);
                    // A light goes up every other fold's front edge, each in its own time.
                    if (c.glow() && (i & 1) == 0) climbs(c, foot.add(-.02, 0, 0), top.add(-.02, 0, 0), time, i * 7 + side, i == PLEATS * 2 ? 1 : .55F);
                }
                lastFoot = foot; lastTop = top;
            }
        }
        // The two edges he has hold of are bright while they part, and go quiet after.
        float parts = open * (1 - open) * 4;
        if (c.glow() && open < 1) for (int side = -1; side <= 1; side += 2) {
            double z = middle + side * (half - wide);
            Vec3 foot = o.add(DARK_X - .1, DARK_Y0, z), top = o.add(DARK_X - .1, DARK_Y1, z);
            c.line(foot, top, .09F, SEAM, .25F + .6F * parts, .1F + .5F * parts);
            c.line(foot, top, .03F, SEAM_HOT, .35F + .65F * parts, .1F + .6F * parts);
        }
        Radiance.lamp(c, o.add(DARK_X - 1.2, 4.6, middle), 7 + 3 * parts, SEAM, .32F + .1F * Mth.sin(time * .05F) + .7F * parts, true, 0, .4F);
    }
    private static void sheet(Canvas c, Vec3 a, Vec3 b, Vec3 d, Vec3 e, float[] col) {
        c.tri(a, b, d, col, 1, 1, 1); c.tri(a, d, e, col, 1, 1, 1);
        c.tri(a, d, b, col, 1, 1, 1); c.tri(a, e, d, col, 1, 1, 1);
    }
    /** Light going up one fold: a long soft stretch of it, with a bright head. */
    private static void climbs(Canvas c, Vec3 foot, Vec3 top, float time, int seed, float power) {
        int n = 10;
        float head = (time * (.006F + .006F * hash(seed, 1)) + hash(seed, 2)) % 1 * 1.5F;
        Vec3[] line = new Vec3[n + 1];
        float[] w = new float[n + 1], a = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float v = i / (float) n, behind = head - v;
            line[i] = foot.lerp(top, v);
            w[i] = .05F;
            a[i] = power * (.1F + .75F * (behind < 0 ? Math.max(0, 1 + behind * 9) : Math.max(0, 1 - behind * 2.6F)));
        }
        c.ribbon(line, w, SEAM, a);
        for (int i = 0; i <= n; i++) { w[i] = .016F; a[i] *= .8F; }
        c.ribbon(line, w, SEAM_HOT, a);
    }

    // ------------------------------------------------------------------ the lamp

    private static void lamp(Canvas c, Vec3 o, float t) {
        Vec3 at = o.add(ShipGeometry.lamp(t));
        float spin = rolled(t), drop = smooth(GONE - 6, GONE + 1, t);
        // On its side, and round on that.
        float yaw = Mth.HALF_PI + .25F * Mth.sin(spin * .4F), roll = Mth.HALF_PI * drop;
        double off = .22 * Mth.sin(roll);
        c.block(Blocks.LANTERN.defaultBlockState(), at.subtract(Mth.cos(yaw) * off, -.22 * Mth.cos(roll), Mth.sin(yaw) * off), .5F, .5F, .5F, yaw, spin, roll);
        float flicker = .85F + .15F * Mth.sin(t * 1.7F) * Mth.sin(t * .6F);
        Radiance.lamp(c, at.add(0, .25, 0), 6.5F, AMBER, 1.1F * flicker, true, 0, .7F);
        Radiance.glow(c, at, .5F, AMBER, .5F * flicker, .2F, .3F, .7F);
    }

    // ------------------------------------------------------------------ a pod goes

    private static void podFolds(Canvas c, Active a, float t) {
        Vec3 foot = a.origin(), way = a.target().subtract(foot);
        float opens = smooth(0, 7, t), goes = smooth(5, 19, t), shut = 1 - smooth(19, 30, t);
        Vec3 behind = foot.subtract(way.scale(.32));
        FreighterArt.lens(c, behind, 2.5, Math.max(.05F, opens) * shut, Math.min(1, t / 2) * shut, t);
        Radiance.lamp(c, foot.add(way.scale(.5)).add(0, 1.1, 0), 5.5F, SEAM, (.4F + .8F * goes) * shut * opens, true, 0, hash(a.seed(), 2));
        if (goes >= 1) return;
        BlockState pod = ModBlocks.CRYOCHAMBER.get().defaultBlockState().setValue(CryoChamberBlock.FACING, Direction.getNearest(way)).setValue(CryoChamberBlock.CONDITION, CryoChamberBlock.Condition.FROSTED);
        // It turns edge on, in sharp steps, like something being folded, and is drawn back through the lens.
        float step = Mth.floor(goes * 4) / 4F, thin = 1 - Mth.lerp(.7F, step, goes);
        Vec3 at = foot.subtract(way.scale(.4 * goes));
        boolean across = Math.abs(way.x) < .5;
        for (int half = 0; half < 2; half++)
            c.block(pod.setValue(CryoChamberBlock.HALF, half == 0 ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER), at.add(0, .5 + half - .15 * goes * half, 0), across ? .5F * thin : .5F * (1 - .6F * goes), .5F, across ? .5F * (1 - .6F * goes) : .5F * thin, 0, 0, 0);
    }
}
