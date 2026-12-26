package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.entity.client.Carried;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.reborn.ShipGeometry;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.reborn.ShipGeometry.*;

/**
 * Lily taken out of the glass, on the screen of whoever came through the last door ({@code reborn/ColdRoom}): the lens, this
 * player's own head, where the tall one's arms have her ({@link #carries}), and when her lamp is rolling ({@link #lamp}, drawn by
 * {@code client/effects/setpiece/ShipArt}). Every place is in the ship's own cells, on {@code reborn/ShipGeometry}'s beats.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ColdFilm {
    private static @Nullable GirdersPayload told;
    private static @Nullable ClientLevel where;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) { return Math.max(1 - Mth.clamp(t / 12, 0, 1), Mth.clamp((t - (END - 4)) / 4, 0, 1) * .9F); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) {}
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return told == null ? null : ColdFilm.looks(t); }
        @Override public float quick(Player who, int t) { return t < 2 ? 1 : .16F; }
        // (The Navigator is the first of them.)
        @Override public @Nullable Vec3 placed(Player who) {
            int i = told == null ? -1 : told.people().indexOf(who.getId());
            return i < 1 ? null : at(ShipGeometry.mark(i - 1));
        }
    };

    private ColdFilm() {}

    static void begin(GirdersPayload p, ClientLevel level) {
        told = p;
        where = level;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    static void stop() { MomentFilm.stop(REEL); told = null; where = null; }

    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }
    /** Ticks into it by the level's own clock. */
    private static float clock(float partial) { return told == null || where == null ? -1 : com.jayptucker.heroesevolved.client.FilmClock.since(told.start(), Minecraft.getInstance().isPaused() ? 0 : partial); }
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }

    /** Ticks into it while her lamp is out of her hand and nobody has put a real one down yet, or -1. */
    public static float lamp(float partial) { float t = here() ? clock(partial) : -1; return t < GONE - 6 || t > END + 30 ? -1 : t; }
    /** The ship's first block, while there is a film. */
    public static @Nullable BlockPos corner() { return told == null ? null : told.origin(); }

    /** Lily, in the tall one's arms: lifted out from behind the glass, and folded away with it. */
    public static @Nullable Carried.Hold carries(StoryActorEntity actor, float partial) {
        if (told == null || actor.getId() != told.lily() || !here()) return null;
        float t = clock(partial);
        if (t < TAKES - 3 || !(where.getEntity(told.peter()) instanceof LivingEntity tall)) return null;
        return Carried.by(tall, k(t, TAKES - 3, TAKES + 14), 1 - k(t, FOLDS + 1, GONE - 1), partial);
    }

    // ------------------------------------------------------------------ the lens

    private static Vec3 at(Vec3 in) { return Vec3.atLowerCornerOf(told.origin()).add(in); }
    private static Vec3[] shot(double x, double y, double z, Vec3 to) { return new Vec3[] {at(new Vec3(x, y, z)), at(to)}; }
    private static float k(float t, float from, float to) { return ShipGeometry.smooth(t, from, to); }

    private static @Nullable Vec3[] lens(float t) {
        if (told == null || where == null) return null;
        // Along the left wall, close enough to see that there is somebody behind each of them.
        if (t < FACES) { float in = k(t, -10, FACES + 14); return shot(104.6 + 4.6 * in, 4.75 - .1 * in, 7.6 - 1.3 * in, new Vec3(107.8 + 4.9 * in, 4.45, 2.4)); }
        // On to the last of them: Lily, awake, and she has seen them.
        if (t < SEES) { float in = k(t, FACES, SEES); return shot(114.2 + 4.1 * in, 4.7, 6.9 - .7 * in, new Vec3(117.8 + 2.6 * in, 4.5, 2.5)); }
        // Close: her hand.
        if (t < NAMES) { float in = k(t, SEES, NAMES); return shot(119.3 + .15 * in, 4.62, 5.35 - .55 * in, new Vec3(120.45, 4.55, 2.6)); }
        // Over their shoulders, down the hold: somebody at the wheel, with her back to them.
        if (t < LIFTS_HAND - 6) { float in = k(t, NAMES, LIFTS_HAND); return shot(100.6 + 8.6 * in, 5.25 - .5 * in, 12.55 - .2 * in, new Vec3(116.5, 5.1, 11.5)); }
        // One hand comes off it. She doesn't turn round. (Past her, something very tall is on its way to the glass.)
        if (t < OPENS_GLASS - 6) { float in = k(t, LIFTS_HAND - 6, OPENS_GLASS); return shot(113.9 - .3 * in, 4.35, 14.7 + .2 * in, new Vec3(117.2, 5.35, 10.2 - .5 * in)); }
        // The glass, and Lily out of it.
        if (t < GONE - 7) { float in = k(t, OPENS_GLASS - 6, CALLS); return shot(116.4 + .5 * in, 4.5 + .1 * in, 7.9 - .1 * in, new Vec3(120.4, 4.9 + .25 * in, 3.5)); }
        // What is left of her: down on the deck with it, all the way to their feet.
        if (t < LAMP_STOPS + 6) {
            Vec3 lamp = ShipGeometry.lamp(t);
            float in = k(t, GONE - 7, LAMP_STOPS);
            return shot(lamp.x - 2.7 + .5 * in, 3.62, lamp.z + 1.5 - .3 * in, lamp.add(.1, .16, 0));
        }
        // Past it, the length of the hold: she lets go.
        float in = k(t, LAMP_STOPS + 6, END);
        return shot(103.7 + 1.2 * in, 3.55 + .3 * in, 10.6 + .2 * in, new Vec3(116.5, 5 + .15 * in, 11.4));
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        event.setFOV(t < FACES ? 58 : t < SEES ? 52 : t < NAMES ? 44 : t < LIFTS_HAND - 6 ? 56 - 10 * k(t, NAMES, LIFTS_HAND) : t < OPENS_GLASS - 6 ? 50 : t < GONE - 7 ? 52 : t < LAMP_STOPS + 6 ? 54 : 46 - 8 * k(t, LETS_GO, END));
    }

    /** What they all look at. */
    private static Vec3 looks(int t) {
        return at(t < NAMES ? pod(HERS).add(0, 1.4, 0) : t < OPENS_GLASS ? WHEEL.add(0, 2, 0) : t < GONE ? TAKER.add(0, 1.6, 0) : t < LAMP_STOPS + 10 ? ShipGeometry.lamp(t) : WHEEL.add(0, 1.9, 0));
    }

    /** For previews: a frame of it as the lens would have it. */
    static @Nullable com.jayptucker.heroesevolved.client.effects.TempestCamera.Shot frame(float t) { return REEL.shot(t); }
}
