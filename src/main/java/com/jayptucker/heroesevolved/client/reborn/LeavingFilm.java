package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.reborn.LeavingGeometry;
import com.jayptucker.heroesevolved.reborn.LeavingGeometry.Way;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.reborn.LeavingGeometry.*;

/**
 * Out of town, on the screen of whoever runs ({@link LeavingGeometry}): Lily with her arms out and everyone going after Peter behind her, the
 * long street, the last lamp, one look back at one small figure under it, and the barn over the wheat. The server moves
 * everyone; this is the lens, and where this player's own head turns.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LeavingFilm {
    private static @Nullable GirdersPayload told;
    private static @Nullable PictureHouse.Spot spot;
    private static @Nullable Way way;
    private static @Nullable Ground ground;
    private static @Nullable ClientLevel where;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return where != null && Minecraft.getInstance().level == where; }
        @Override public float black(float t) { return LeavingGeometry.black(t); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) {}
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return LeavingFilm.looks(who, t); }
        @Override public float quick(Player who, int t) { return t < FROM[piece(t)] + 2 ? 1 : back(place(who), t) ? .22F : .6F; }
        // (Whoever has skipped it, or ran into something on the way, still runs with the rest of them here.)
        @Override public @Nullable Vec3 stands(Player who, int t) {
            int i = told == null ? -1 : told.people().indexOf(who.getId());
            return i < 0 || ground == null ? null : ground.place(i, t);
        }
    };

    private LeavingFilm() {}

    static void begin(GirdersPayload p, ClientLevel level) {
        if (p.way().size() < 3) return;
        told = p;
        spot = p.spot();
        way = Way.of(p.way());
        where = level;
        ground = new Ground(level, way, spot, p.people().size());
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    static void stop() { MomentFilm.stop(REEL); told = null; where = null; ground = null; }

    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }

    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }
    /** {@code up} over the ground {@code s} blocks past the lamp and {@code lane} across; the height eased over a few blocks, so the lens rides and doesn't climb steps. */
    private static Vec3 over(double s, double lane, double up) {
        double y = 0;
        for (int i = -3; i <= 3; i++) y += top(where, way.at(s + i * .8, lane)) / 7;
        Vec3 at = way.at(s, lane);
        return new Vec3(at.x, y + up, at.z);
    }
    private static int out() { return LeavingGeometry.out(way, spot.at(1, 0, 0).subtract(spot.at(0, 0, 0))); }

    private static @Nullable Vec3[] lens(float t) {
        if (told == null || way == null || spot == null || where == null) return null;
        int piece = piece(t);
        float in = k(t, FROM[piece], TO[piece]);
        double lead = along(way, 0, t, false);
        return switch (piece) {
            case 0 -> {
                int out = out();
                yield new Vec3[] {spot.at(15.1 - (4.6 - .5 * in) * out, 2.55, -2.3), spot.at(15.1 + 2.6 * out, 2.25, .1)};
            }
            case STREET -> new Vec3[] {over(lead + 6.8, 2.1 - 1.2 * in, 1.75), over(lead - 1.6, 0, 1.25)};
            case LAMP -> new Vec3[] {over(11.2, 3.5, 2.3), over(Mth.clamp(lead - 1, -8, 6.5), .6, .2)};
            case LOOK -> new Vec3[] {over(46 - 1.3 * in, .9, 2.1), over(SHE_STANDS - 1.5, 0, 1.35)};
            default -> new Vec3[] {over(lead - 6.2, 1.6, 3.0), over(Math.min(lead + 9, way.length()), 0, 2.4)};
        };
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        // A longer lens on the look back: what they look at is a long way off.
        event.setFOV(piece(t) == LOOK ? 58 - 26 * k(t, FROM[LOOK] + RUNS_ON, TO[LOOK] - 10) : piece(t) == 0 ? 54 : 62);
    }

    private static int place(Player who) { return Math.max(0, told.people().indexOf(who.getId())); }
    /** Whether the {@code i}th of them is the one who stops and looks back, and does so now. */
    private static boolean stops(int i) { return i == LeavingGeometry.looks(told.people().size()); }
    private static boolean back(int i, int t) { return stops(i) && piece(t) == LOOK && t > FROM[LOOK] + RUNS_ON; }

    /** They look where they run; whoever stops looks back at the town. */
    private static @Nullable Vec3 looks(Player who, int t) {
        if (way == null || told == null || spot == null || where == null) return null;
        int i = place(who);
        if (back(i, t)) return over(SHE_STANDS, 0, 1.4);
        return who.getEyePosition().add(piece(t) == 0 ? spot.at(out(), 0, 0).subtract(spot.at(0, 0, 0)) : way.ahead(along(way, i, t, stops(i))));
    }
}
