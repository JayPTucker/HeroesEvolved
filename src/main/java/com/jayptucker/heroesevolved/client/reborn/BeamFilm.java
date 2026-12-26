package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.reborn.LeavingGeometry;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.reborn.BeamGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.reborn.BeamGeometry.*;

/**
 * The beam at Guynorman's table on the screen of whoever is round it: the lens, and where this player's own head turns. The
 * light is {@code client/effects/setpiece/BeamArt}'s, on {@code reborn/BeamGeometry}'s beats, and whoever is only in the town
 * sees that in their own eyes. Every place here is in the lab's own drawing.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BeamFilm {
    private static @Nullable GirdersPayload told;
    private static @Nullable PictureHouse.Spot lab;
    private static @Nullable ClientLevel where;
    /** What the stretch of wall was made of, for the pieces of it. */
    private static final List<BlockState> WALLS = new ArrayList<>();
    /** Where the lens may stand outside, in the lab's drawing: over the roofs to the one side of it or the other, or over the trees too. */
    private static final double[][] STANDS = {{27, 8.5, 47}, {-12, 8.5, 47}, {27, 14, 47}, {-12, 14, 47}, {25, 20, 45}, {-10, 20, 45}, {24, 28, 44}};
    private static double[] stand = STANDS[0];

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) { return Math.max(1 - Mth.clamp(t / 8, 0, 1), Mth.clamp((t - (END - 6)) / 6, 0, 1) * .85F); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) {}
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return BeamFilm.looks(who, t); }
        @Override public @Nullable Vec3 placed(Player who) {
            int i = told == null || lab == null ? -1 : told.people().indexOf(who.getId());
            return i < 0 ? null : at(BeamGeometry.stands(i, told.people().size() > 1 && told.people().get(0).equals(told.people().get(1))));
        }
    };

    private BeamFilm() {}

    static void begin(GirdersPayload p, ClientLevel level) {
        told = p;
        lab = p.spot();
        where = level;
        WALLS.clear();
        for (int x = 5; x <= 9; x++) for (int y = 2; y <= 4; y++) {
            BlockState state = level.getBlockState(lab.cell(x, y, 31));
            if (!state.isAir()) WALLS.add(state);
        }
        if (!p.watch()) return;
        stand = STANDS[Stand.clear(level, java.util.Arrays.stream(STANDS)
                .map(s -> new Vec3[] {outside(s, 0), outside(s, 1), at(WALL.add(0, 0, 1.2)), at(along(12)), at(along(22)), at(along(34))}).toList())];
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    static void stop() { MomentFilm.stop(REEL); told = null; where = null; }

    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }

    /** The lab it shines in, for the drawing of it, whether this player watches the film or not. Null with nothing to draw. */
    public static @Nullable PictureHouse.Spot shines(float partial) {
        if (told == null || !here()) return null;
        float t = clock(partial);
        if (t > END + 30) { told = null; return null; }
        return t < REACH ? null : lab;
    }
    /** Ticks into it by the level's own clock. */
    public static float clock(float partial) { return told == null || where == null ? -1 : com.jayptucker.heroesevolved.client.FilmClock.since(told.start(), Minecraft.getInstance().isPaused() ? 0 : partial); }
    /** Aurora's hand's owner (0), or Sunborn's (1): the same twice, for somebody alone. */
    public static @Nullable Entity hand(int i) { return told == null || where == null || told.people().size() <= i ? null : where.getEntity(told.people().get(i)); }
    public static List<BlockState> wall() { return WALLS; }

    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }

    /** The two of them put bare hands to it. Null for anybody else. */
    static @Nullable net.minecraft.world.item.ItemStack holds(net.minecraft.world.entity.LivingEntity who) {
        return told != null && here() && playing() && told.people().stream().limit(2).anyMatch(id -> id == who.getId()) ? net.minecraft.world.item.ItemStack.EMPTY : null;
    }

    // ------------------------------------------------------------------ the lens

    private static Vec3 at(Vec3 in) { return lab.at(in.x, in.y, in.z); }
    private static Vec3[] shot(double x, double y, double z, Vec3 to) { return new Vec3[] {lab.at(x, y, z), at(to)}; }
    /** At the stand {@code s}, {@code in} of the way through its shot, and never in the ground. */
    private static Vec3 outside(double[] s, float in) {
        Vec3 from = lab.at(s[0] + (s[0] > 7.5 ? 2 : -2) * in, s[1], s[2] + 3 * in);
        double floor = LeavingGeometry.top(where, from) + 3.2;
        return from.y < floor ? new Vec3(from.x, floor, from.z) : from;
    }
    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    private static @Nullable Vec3[] lens(float t) {
        if (told == null || lab == null || where == null) return null;
        // Past his shoulder: the thing on the table, and the two of them over it.
        if (t < MEET - 4) return shot(9.3 - .35 * k(t, 0, MEET), 3.05, 28.5, HANDS.add(-.15, .12, -.25));
        // The hands.
        if (t < RUNS) return shot(8.55 - .12 * k(t, MEET - 4, RUNS), 2.98, 25.55, HANDS.add(0, -.06, 0));
        // Both their faces over it, and what comes down their arms.
        if (t < BLUE - 6) { float in = k(t, RUNS, BLUE); return shot(7.5, 2.86 - .1 * in, 26.75 - .35 * in, new Vec3(7.5, 2.55 - .06 * in, 23.7)); }
        // From the end of the table, over the pots on it: where their hands are turns blue.
        if (t < OFF) { float in = k(t, BLUE - 6, OFF); return shot(5.3 + .45 * in, 3.02 - .06 * in, 26.1 - .3 * in, HANDS.add(0, .14, 0)); }
        // From behind them, along it.
        if (t < OUTSIDE) return shot(7.5, 3.55, 21.2, WALL.add(0, .1, 0));
        if (t < INSIDE) {
            // Out over the roofs: the hole, and all of it across the sky.
            float in = k(t, OUTSIDE - 4, INSIDE);
            return new Vec3[] {outside(stand, in), at(along(8 + 26 * in))};
        }
        // The two of them, let go of, with the morning coming in between them.
        if (t < CLOCK - 4) return shot(7.5, 3.3, 21.15 + .45 * k(t, INSIDE, CLOCK), new Vec3(7.5, 2.75, 28));
        if (t < LOOKS - 6) return shot(9.6, 3.1, 28.1, HANGS.lerp(LIES, .7F * k(t, CLOCK, FLOOR + 1)).add(-.2, 0, 0));
        // He isn't looking at the hole.
        float in = k(t, LOOKS - 6, END);
        return shot(6.9 + .15 * in, 2.72, 25.35 + .2 * in, HIS.add(0, 1.55, 0));
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        event.setFOV(t < MEET - 4 ? 54 : t < RUNS ? 44 : t < BLUE - 6 ? 62 : t < OFF ? 52 - 8 * k(t, BLUE, OFF) : t < OUTSIDE ? 70 : t < INSIDE ? 66 : t < CLOCK - 4 ? 66 : t < LOOKS - 6 ? 54 : 42);
    }

    // ------------------------------------------------------------------ what they look at

    private static @Nullable Vec3 looks(Player who, int t) {
        if (told == null || lab == null) return null;
        boolean reaches = told.people().stream().limit(2).anyMatch(id -> id == who.getId());
        return at(t < OFF || reaches && t < SPENT + 4 ? HANDS : t < SPENT + 10 ? WALL : t >= CLOCK + 3 && t < LOOKS - 4 ? LIES : t >= LOOKS - 4 ? HIS.add(0, 1.6, 0) : HANDS);
    }
}
