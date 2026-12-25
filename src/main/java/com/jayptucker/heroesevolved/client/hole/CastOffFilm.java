package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.FilmClock;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.entity.client.SealBody;
import com.jayptucker.heroesevolved.network.CastOffPayload;
import com.jayptucker.heroesevolved.network.PlungeSeenPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.endgame.CastOffGeometry.*;

/**
 * The Dragon throwing everyone off the End ({@code endgame/CastOff}), on the screen of whoever is in it: on their knees by
 * the rim as it comes down before them; its head over them, and what it says; its wings going up, and the first beat of them;
 * then from out past the rim as they come over it, and from down in the dark as they fall past. Everyone in it is moved here,
 * on every screen alike, by the shared path ({@link com.jayptucker.heroesevolved.endgame.CastOffGeometry#thrown}). At home, the
 * dark lifts off their eyes.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class CastOffFilm {
    /** How long the dark takes to lift once they are home. */
    private static final int WAKES = 34;
    private static @Nullable CastOffPayload told;
    private static @Nullable ClientLevel where;
    /** The tick they could first see home, -1 while it still loads; and whether they are coming round there. */
    private static long home = -1;
    private static boolean waking;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return told == null ? 0 : told.last() + BEATS + HOME + 40; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return told != null && Minecraft.getInstance().level == where; }
        @Override public float black(float t) { return com.jayptucker.heroesevolved.endgame.CastOffGeometry.black(t, told.last()); }
        @Override public void skipped() { PacketDistributor.sendToServer(PlungeSeenPayload.INSTANCE); }
        @Override public void sound(int at) {
            if (at == told.last() + BEATS + 2) MomentFilm.play(SoundEvents.TRIDENT_RIPTIDE_3.value(), .9F, .5F);
            if (at == told.last() + BEATS + BELOW) MomentFilm.play(SoundEvents.TRIDENT_RIPTIDE_1.value(), .7F, .4F);
        }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return thrown(who, t) ? null : head(t); }
        @Override public float quick(Player who, int t) { return t <= SEEN ? 1 : .2F; }
        @Override public @Nullable Vec3 stands(Player who, int t) { return t < SET + 2 || thrown(who, t + 1) ? null : at(who, t); }
    };

    private CastOffFilm() {}

    /** The server's word ({@link CastOffPayload}). */
    public static void told(CastOffPayload p) {
        Minecraft mc = Minecraft.getInstance();
        MomentFilm.stop(REEL);
        told = null;
        where = null;
        eased = null;
        waking = p.part() == CastOffPayload.AT_HOME;
        home = -1;
        if (p.part() != CastOffPayload.THROW || mc.level == null || mc.player == null || !p.people().contains(mc.player.getId())) return;
        told = p;
        where = mc.level;
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }

    public static boolean playing() { return told != null && MomentFilm.t(REEL, 0) >= 0; }
    /** Ticks into it on this screen, or -1. */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }

    // ------------------------------------------------------------------ where everyone is

    private static int slot(Player who) { return told.people().indexOf(who.getId()); }
    private static float taken(Player who, float t) { return t - com.jayptucker.heroesevolved.endgame.CastOffGeometry.taken(told.last(), slot(who), told.people().size()); }
    private static boolean thrown(Player who, float t) { return slot(who) >= 0 && taken(who, t) > 0; }
    private static @Nullable Vec3 at(Player who, float t) {
        int slot = slot(who);
        return slot < 0 || slot >= told.marks().size() ? null
                : com.jayptucker.heroesevolved.endgame.CastOffGeometry.thrown(told.marks().get(slot), told.in(), slot, told.people().size(), taken(who, t));
    }

    /** Everyone goes along the shared path; each one's own game tells the server where they are. */
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (waking && home < 0 && mc.level != null && mc.screen == null) home = FilmClock.tick();
        if (!playing() || mc.isPaused() || mc.player == null) return;
        float t = t(0);
        for (Player p : REEL.cast()) {
            if (!thrown(p, t + 1)) continue;
            Vec3 was = at(p, t), next = at(p, t + 1);
            if (was != null && next != null) FilmBodies.put(p, was, next);
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance = 0;
        }
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { told = null; where = null; waking = false; }

    // ------------------------------------------------------------------ the lens

    private static @Nullable Vec3 eased;
    private static float easedAt;
    /** Where its head is drawn, without its every twitch: or about where it will be, before it is. */
    private static Vec3 head(float t) {
        Vec3 guess = body().subtract(told.in().scale(7.4)).add(0, 3.1, 0), now = SealBody.point(SealBody.Point.CROWN);
        if (now == null || now.distanceToSqr(guess) > 60 * 60) now = guess;
        float since = t - easedAt;
        eased = eased == null || since < 0 || since > 20 ? now : eased.lerp(now, 1 - Math.exp(-since / 4));
        easedAt = t;
        return eased;
    }
    private static Vec3 body() {
        Entity dragon = where == null ? null : where.getEntity(told.dragon());
        return dragon == null ? com.jayptucker.heroesevolved.endgame.CastOffGeometry.stands(told.at(), told.in()) : dragon.getPosition(partial());
    }
    private static float partial() { return Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true); }

    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }
    /** A jolt at {@code at}, dying away. */
    private static Vec3 jolt(float t, float at, double size) {
        if (t < at) return Vec3.ZERO;
        double s = size * Math.exp(-(t - at) / 7) * VisualComfort.shakeScale();
        return new Vec3(s * Mth.sin(t * 2.3F), s * Mth.sin(t * 3.1F + 1), s * Mth.cos(t * 2.7F));
    }

    private static @Nullable Vec3[] lens(float t) {
        if (told == null) return null;
        int last = told.last(), count = told.people().size();
        Vec3 at = told.at(), in = told.in(), side = across(in), chest = at.add(0, .9, 0);
        double wide = .55 * (count - 1);
        float after = t - last;
        if (t < BOWS + 5) {
            // Behind them, low, their backs to the rim: it comes out of the dark over the island, and is there.
            float in1 = k(t, SEEN, LANDS);
            Vec3 from = at.subtract(in.scale(3.6 + .35 * wide - .5 * in1)).add(side.scale(2.1 + .3 * wide)).add(0, 1.55 - .2 * in1, 0).add(jolt(t, LANDS, .22));
            Vec3 look = body().add(0, 2.6, 0).lerp(at.add(in.scale(9)).add(0, 2.2, 0), .35 + .35 * k(t, LANDS, BOWS + 5));
            return shot(clear(chest, from), look);
        }
        if (t < SPEAKS - 5) {
            // Their faces, from under its jaw: getting their breath, looking up at it.
            float in2 = k(t, BOWS + 5, SPEAKS - 5);
            return shot(clear(chest, at.add(in.scale(3.1 + .6 * wide - .3 * in2)).add(side.scale(-1.5 - .35 * wide)).add(0, .75, 0)), at.add(side.scale(.25 * wide)).add(0, .78, 0));
        }
        if (after < RAISES) {
            // Close, under its eye, for what it says.
            Vec3 head = head(t);
            float in3 = k(t, SPEAKS - 5, last);
            return shot(clear(chest, head.subtract(in.scale(4.7 - .4 * in3)).add(side.scale(2.4)).add(0, -1.1, 0)), head.add(in.scale(.5)).add(0, -.75, 0));
        }
        if (after < BEATS + OUTSIDE) {
            // The two sizes of them, from the side: the wings go up, come down, and there is nobody left on the rim.
            float up = k(after, RAISES, BEATS), off = k(after, BEATS, BEATS + OUTSIDE);
            Vec3 from = at.add(in.scale(4.5 - 5 * off)).add(side.scale(15 + wide)).add(0, 2.2 + 1.2 * up, 0).add(jolt(after, BEATS, .35));
            return shot(clear(at.add(in.scale(4)).add(0, 3, 0), from), at.add(in.scale(6.5 - 12 * off)).add(0, 2.7 + 1.4 * up, 0));
        }
        Vec3 them = com.jayptucker.heroesevolved.endgame.CastOffGeometry.thrown(at, in, 0, 1, after - BEATS);
        if (after < BEATS + BELOW) {
            // Out past the rim: they come over it at the lens, and it stands there with its wings out, watching them go.
            float back = k(after, BEATS + OUTSIDE, BEATS + BELOW);
            Vec3 from = at.subtract(in.scale(31 + 9 * back)).add(side.scale(6.5)).add(0, 1.5 - 5 * back, 0);
            return shot(from, them.add(0, .8, 0).lerp(body().add(0, 5, 0), .42 * (1 - .75 * back)));
        }
        // Falling with them, a little under them, looking up: the island going away over their heads.
        // (Never a lens that hangs still down there: they fall two blocks a tick, and were specks and then gone.)
        float fall = k(after, BEATS + BELOW, BEATS + DARK);
        return shot(them.subtract(in.scale(3.5 - 1.5 * fall)).add(side.scale(3.4 + .4 * wide - .4 * fall)).add(0, -5 - 1.2 * fall, 0), them.add(in.scale(1.5)).add(0, 1.4 + 1.2 * fall, 0));
    }

    private static Vec3[] shot(Vec3 from, Vec3 at) { return new Vec3[]{from, at}; }

    /** {@code from}, or as near it as {@code anchor} can be seen from, and never under the ground. */
    private static Vec3 clear(Vec3 anchor, Vec3 from) {
        Minecraft mc = Minecraft.getInstance();
        int x = Mth.floor(from.x), z = Mth.floor(from.z);
        double floor = mc.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, x, z) + .4;
        if (from.y < floor && floor < from.y + 5) from = new Vec3(from.x, floor, from.z);
        HitResult hit = mc.level.clip(new ClipContext(anchor, from, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS ? from : hit.getLocation().lerp(anchor, .06);
    }

    /** How wide the lens is, whatever anyone's own field of view. */
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        float after = t - told.last();
        event.setFOV(t < BOWS + 5 ? 62 : t < SPEAKS - 5 ? 46 : after < RAISES ? 44 : after < BEATS + OUTSIDE ? 58 : after < BEATS + BELOW ? 52 : 60);
    }

    @SubscribeEvent public static void name(RenderNameTagEvent event) { if (playing()) event.setCanRender(TriState.FALSE); }

    /** Home: black until there is something to see, and then their eyes open on it. */
    @SubscribeEvent(priority = EventPriority.LOW) public static void wakes(RenderGuiEvent.Post event) {
        if (!waking) return;
        float x = home < 0 ? 0 : FilmClock.since(home, event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (x >= WAKES) { waking = false; return; }
        float black = 1 - k(x, 4, WAKES);
        event.getGuiGraphics().fill(0, 0, event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight(), Math.round(255 * black) << 24);
    }
}
