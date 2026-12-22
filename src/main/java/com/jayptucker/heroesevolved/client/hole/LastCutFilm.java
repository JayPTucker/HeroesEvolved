package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Who;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.endgame.LastCutGeometry.*;

/**
 * Sylar's death as a film on this client (docs/the-living-seal.md, "His death and the black hole"; endgame/LastCut): from
 * his last hit to the island eaten, then adrift in space ({@link HeldClient}, {@link DriftFilm}). The last cut
 * from beside them both; Peter and Claire, if they came, telling him to his face what he did (endgame/Reckoning); his last
 * words between him and the one he ran through, the hole tearing open and taking him; its wind; Claire's power torn out of
 * her, then Peter's and his strength with it, their hands, the players, and in slow motion Peter losing his hold on her;
 * him going in after her; then this client's own fight against the inrush, swept off their feet and in; then, from inside, the island going in
 * piece by piece until nothing is left. You are held still and the game's screen is hidden; it can't be skipped. Every
 * shot is placed from the server's numbers ({@link LastCutGeometry}, {@link HoleGeometry}, the eating's schedule), so it
 * finds what the server does when it does it. No music: MUSIC HOOKs are on the server's beats.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LastCutFilm {
    // The film's beats after the cut are the payload's (LastCutPayload.words, after, open, taken, inrush, players): longer
    // with Peter or Claire there.
    /** The longest it waits past the hole's opening to take this client before it gives up (a scene the console broke). */
    static final int GIVE_UP = HoleGeometry.SWEEP_FROM + HoleGeometry.SWEEP_SPREAD + HoleGeometry.SWEEP_TICKS + 200;
    /** Once inside: the island's shots last until the last block is eaten and this long after, and at least the least. */
    static final int ISLAND_TAIL = 40, ISLAND_LEAST = 160;
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private static boolean on;
    /** The level tick this client was taken, or -1. */
    private static long heldAt = -1;
    private static long endAt = -1;
    private static @Nullable CameraType before;

    private LastCutFilm() {}

    /** The server's word arrived ({@code fresh}: a new film, not its clock moved). */
    static void begin(boolean fresh) {
        on = true;
        if (fresh) { heldAt = -1; endAt = -1; }
    }

    public static boolean playing() { return on && LastCutClient.cut() != null && LastCutClient.t(0) >= 0; }

    /** Ticks inside the hole, or -1 before it took this client. */
    static float inside(float partial) {
        Minecraft mc = Minecraft.getInstance();
        return heldAt < 0 || mc.level == null ? -1 : mc.level.getGameTime() + partial - heldAt;
    }

    /** The hole's wind, for as long as this client is out in it: it rises and falls with the dust, and sinks in the slow motion. */
    private static final class Wind extends net.minecraft.client.resources.sounds.AbstractTickableSoundInstance {
        Wind() {
            super(net.minecraft.sounds.SoundEvents.ELYTRA_FLYING, net.minecraft.sounds.SoundSource.WEATHER, net.minecraft.client.resources.sounds.SoundInstance.createUnseededRandom());
            looping = true;
            relative = true;
            attenuation = Attenuation.NONE;
            volume = .02F;
        }

        @Override public void tick() {
            float wind = LastCutClient.wind(0);
            if (!playing() || wind <= 0) { stop(); return; }
            // The pace things move at now: 1, and less in the slow motion.
            float pace = 1 - (LastCutClient.lag(1) - LastCutClient.lag(0));
            volume = .45F * wind * (.55F + .45F * pace);
            pitch = .5F + .35F * pace;
        }
    }

    private static @Nullable Wind blowing;

    static void stop() {
        Minecraft mc = Minecraft.getInstance();
        on = false;
        blowing = null;
        heldAt = -1;
        endAt = -1;
        LastCutClient.forget();
        if (before != null) {
            mc.options.setCameraType(before);
            before = null;
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on) return;
        Minecraft mc = Minecraft.getInstance();
        LastCutPayload cut = LastCutClient.cut();
        if (cut == null || mc.level == null || mc.player == null || !LastCutClient.inEnd()) { stop(); return; }
        float t = LastCutClient.t(0);
        if (t < 0) return;
        long now = mc.level.getGameTime();
        if (HeldClient.held() && heldAt < 0) heldAt = now;
        if (heldAt >= 0) {
            long start = HoleEatClient.start();
            float length = HoleEatClient.length();
            long eaten = start >= 0 && length > 0 ? start + (long) Math.ceil(length) + ISLAND_TAIL : heldAt + ISLAND_LEAST;
            endAt = Math.max(eaten, heldAt + ISLAND_LEAST);
        }
        if (heldAt >= 0 && now >= endAt || heldAt < 0 && t > cut.open() + cut.pair() + GIVE_UP) {
            // Then HeldClient: adrift, and what his powers do to the sun.
            stop();
            return;
        }
        // Set where the server has him as he arrives: left to follow its packets, he slid in across the island from where
        // he fell, some ticks behind.
        Entity sylar = LastCutClient.sylar();
        if (sylar != null && t <= DOWN + 8) put(sylar, arriving(cut.ground(), t - 1), arriving(cut.ground(), t));
        // And the one the burst throws, in slow motion (whoever they are: a real fall can't be slowed, and their own
        // game tells the server where they are).
        Entity flung = LastCutClient.stabber();
        if (flung != null && t >= BLAST && t <= LANDED + 1) {
            Vec3 from = front(cut.ground(), cut.facing());
            put(flung, thrown(from, cut.land(), t), thrown(from, cut.land(), t + 1));
            flung.setDeltaMovement(Vec3.ZERO);
            flung.fallDistance = 0;
        }
        if (blowing == null && LastCutClient.wind(0) > 0) mc.getSoundManager().play(blowing = new Wind());
        if (before == null) before = mc.options.getCameraType();
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        mc.getToasts().clear();
    }

    /** {@code e} goes from {@code was} to {@code at} through this tick's frames. */
    private static void put(Entity e, Vec3 was, Vec3 at) {
        e.setPos(at);
        e.xo = e.xOld = was.x;
        e.yo = e.yOld = was.y;
        e.zo = e.zOld = was.z;
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { if (on) stop(); }

    // ------------------------------------------------------------------
    // The shots
    // ------------------------------------------------------------------

    /** The lens for this frame: the shot's own place and look; null with no film. */
    public static @Nullable TempestCamera.Shot shot(float partial) {
        if (!playing()) return null;
        LastCutPayload cut = LastCutClient.cut();
        Minecraft mc = Minecraft.getInstance();
        if (cut == null || mc.player == null) return null;
        float t = LastCutClient.t(partial);
        Cast cast = cut.company().cast();
        // Every shot is off to the side Peter and Claire aren't on, so none is behind (or inside) them.
        Vec3 s = cut.ground(), f = cut.facing(), side = cast == Cast.NONE ? f.cross(UP).normalize() : cut.company().to().reverse(), p = front(s, f);
        float in = inside(partial);
        if (in >= 0) return island(in);
        if (cut.stabber() < 0 && t < CRACK + 34) {
            // Nobody here to run him through: closing in on him as his dying strike goes up, and he bursts and cracks.
            float k = ease(t / (CRACK + 34));
            return look(s.add(f.scale(6.5 - 3 * k)).add(side.scale(2.6 - 1.2 * k)).add(0, 1.7 - .5 * k, 0), s.add(0, 1.35, 0));
        }
        if (t < BLINK_OUT) {
            // At the island's heart, where he has pulled everyone: he staggers, out of the air onto his feet.
            Entity sylar = LastCutClient.sylar();
            Vec3 at = sylar == null ? s : sylar.getPosition(partial);
            float k = t / BLINK_OUT;
            // (High enough, and aimed low enough, to have the clock closing in on the ground under him.)
            return look(s.add(f.scale(6.2 - 1.7 * k)).add(side.scale(3.2 - .8 * k)).add(0, 2.6 - .9 * k, 0), s.lerp(at, .5).add(0, .9 + .4 * k, 0));
        }
        if (t < LOOK_DOWN) {
            // Beside them both, in profile: they appear before him and run him through.
            Vec3 mid = s.lerp(p, .5);
            float k = ease((t - BLINK_OUT) / (LOOK_DOWN - BLINK_OUT));
            return look(mid.add(side.scale(4.6 - .6 * k)).add(0, 1.4, 0), mid.add(0, 1.15, 0));
        }
        if (t < HEAT) {
            // Past the stabber's shoulder, onto his face as he looks down at the blade and takes hold of it.
            float k = ease((t - LOOK_DOWN) / (HEAT - LOOK_DOWN));
            return look(p.add(f.scale(1.3 + .3 * (1 - k))).subtract(side.scale(1.1)).add(0, 1.8, 0), s.add(0, 1.35, 0));
        }
        if (t < BLAST) {
            // Low on the blade from beside them, pushing in as it heats in his hands.
            Vec3 blade = hilt(s, f).add(along(f).scale(.45));
            float k = ease((t - HEAT) / (BLAST - HEAT));
            return look(blade.add(side.scale(2.6 - .8 * k)).add(f.scale(.2)).add(0, -.25, 0), blade.add(0, .1, 0));
        }
        if (t < CRACK) {
            // Slowed, low beside them both: the blade bursts, and the lens goes back with the one it throws, leaving him.
            Vec3 body = thrown(p, cut.land(), t);
            float k = ease(com.jayptucker.heroesevolved.endgame.LastCutGeometry.burst(t) / AIRBORNE);
            double with = .5 + .42 * k;
            Vec3 at = new Vec3(Mth.lerp(with, s.x, body.x), Mth.lerp(k * .5, s.y, body.y), Mth.lerp(with, s.z, body.z));
            return look(at.add(side.scale(3.3 + 1.3 * Mth.sin(k * Mth.PI) - .2 * k)).add(0, .95 - .15 * k, 0), at.add(0, 1.15 - .4 * k, 0));
        }
        Vec3 wounded = stabberAt(cut, partial);
        if (t < CRACK + 34) {
            // He cracks, low and off to one side of him (the one he threw lies along the other way).
            float k = ease((t - CRACK) / 34);
            return look(s.add(f.scale(1.6)).subtract(side.scale(2.8 - .5 * k)).add(0, .8, 0), s.add(0, 1.4 - .2 * k, 0));
        }
        if (t < KNELT) {
            // The one he cracked on, up on one knee over the shards in their chest.
            return look(wounded.subtract(f.scale(1.9)).add(side.scale(.9)).add(0, 1.15, 0), wounded.add(0, .85, 0));
        }
        if (t < CUT_TICKS) return look(s.add(f.scale(1.2)).add(side.scale(2.8)).add(0, 1.1, 0), s.add(0, 1, 0));
        if (t < cut.words()) return facing(cut, t - CUT_TICKS, partial);
        // Over his other shoulder and round his other side, unless that is where Peter and Claire stand.
        double other = cast == Cast.NONE ? -1 : 1;
        if (t < cut.after()) {
            float w = t - cut.words();
            int[] at = EndGeometry.WORD_AT;
            if (w < at[1] - 3) {
                // His first words, close on him, drifting across his face.
                float k = w / (at[1] - 3);
                return look(s.add(f.scale(1.7)).add(side.scale(1.5 - .6 * k)).add(0, 1.15, 0), s.add(0, 1.05, 0));
            }
            if (w < at[2] - 3) {
                // Past his shoulder, onto the one he cracked on, listening.
                return look(s.subtract(f.scale(1.9)).add(side.scale(1.2 * other)).add(0, 1.75, 0), wounded.add(0, .8, 0));
            }
            if (w < at[3] - 3) {
                // Everyone, from high behind him.
                float k = (w - at[2] + 3) / (at[3] - at[2]);
                return look(s.subtract(f.scale(10 - k)).add(side.scale(4 - 2 * k)).add(0, 6, 0), s.add(f.scale(3)).add(0, 1, 0));
            }
            float k = ease((w - at[3] + 3) / (EndGeometry.WORDS_TICKS - at[3] + 3));
            return look(s.add(f.scale(2.2 - .7 * k)).add(side.scale(.9)).add(0, 1.2, 0), s.add(0, 1.15, 0));
        }
        Vec3 hole = LastCutClient.hole();
        if (t < cut.after() + 44) {
            // His last line, low and close, from his other side.
            return look(s.add(f.scale(1.6)).add(side.scale(2.6 * other)).add(0, .5, 0), s.add(0, 1.4, 0));
        }
        if (t < cut.inrush()) {
            // Wide and low: the hole tears open over him and pulls him up into it, the lens following him up.
            Entity sylar = LastCutClient.sylar();
            Vec3 him = sylar != null && !sylar.isRemoved() ? sylar.getPosition(partial).add(0, 1.2, 0) : hole;
            float k = ease((t - cut.after() - 40) / 30);
            Vec3 from = s.add(f.scale(16)).add(side.scale(9)).add(0, 2.5, 0);
            return look(from, s.add(0, 1.2, 0).lerp(him, .35 + .65 * k).add(0, 2.5 * (1 - k), 0));
        }
        // The inrush: Peter and Claire first, then this client's own fight against it.
        if (t < cut.players()) return windy(pair(cut, t - cut.inrush(), partial), partial);
        Vec3 me = mc.player.getPosition(partial);
        Vec3 away = new Vec3(me.x - hole.x, 0, me.z - hole.z);
        away = away.lengthSqr() < 1e-3 ? f : away.normalize();
        Vec3 right = away.cross(UP).normalize();
        if (ClientArmPoseState.get(mc.player.getId()) == ArmPose.END_SWEPT) {
            // Off their feet: chasing them in.
            Vec3 out = me.subtract(hole);
            out = out.lengthSqr() < 1e-3 ? UP : out.normalize();
            return windy(look(me.add(out.scale(5.5)).add(0, 1.5, 0), me.lerp(hole, .3)), partial);
        }
        float i = t - cut.players();
        if (i < 50) {
            // Low before them, looking up past them as they lean away from it, the hole looming over them.
            return windy(look(me.add(away.scale(2.6)).add(right.scale(.6)).add(0, .25, 0), me.add(0, 2.3, 0)), partial);
        }
        // Wide and low from the side, tilted up: them (and everyone near them) dragged back under it.
        return windy(look(me.add(right.scale(15)).add(away.scale(4)).add(0, 1, 0), me.add(away.scale(4)).add(0, 7.3, 0)), partial);
    }

    /**
     * Peter and Claire facing him, {@code u} ticks in: a shot a line ({@link ReckoningGeometry.View}), each drifting in a
     * little. The lens keeps to the one side of the line between him and them, his face's, so nobody swaps places.
     */
    private static TempestCamera.Shot facing(LastCutPayload cut, float u, float partial) {
        Cast cast = cut.company().cast();
        ReckoningGeometry.Line[] lines = ReckoningGeometry.lines(cast);
        int now = ReckoningGeometry.current(cast, u + 3);
        float from = now == 0 ? 0 : lines[now].at() - 3, to = now + 1 < lines.length ? lines[now + 1].at() - 3 : cut.talk();
        float k = Mth.clamp((u - from) / (to - from), 0, 1);
        Vec3 s = cut.ground(), f = cut.facing();
        Vec3 them = cast == Cast.BOTH ? at(cut, Who.CLAIRE, partial).lerp(at(cut, Who.PETER, partial), .5) : at(cut, cast.claire() ? Who.CLAIRE : Who.PETER, partial);
        Vec3 a = at(cut, ReckoningGeometry.heard(cast, now), partial);
        Vec3 n = LastCutGeometry.facing(s, a, f), m = LastCutGeometry.facing(s, them, f);
        Vec3 q = before(n, f), r = before(m, f);
        return switch (lines[now].view()) {
            case WIDE -> over(s.lerp(them, .5).add(r.scale(4.4 - .9 * k)).add(0, 1.35, 0), s.lerp(them, .5).add(0, 1.05, 0));
            case CLOSE -> over(a.subtract(n.scale(1.6 - .25 * k)).add(q.scale(.8)).add(0, 1.5, 0), a.add(0, 1.6, 0));
            case PAST_HIM -> over(s.subtract(n.scale(1.5 - .2 * k)).add(q.scale(1.05)).add(0, 1.75, 0), a.add(0, 1.4, 0));
            case HIM -> over(a.add(n.scale(1.15 - .15 * k)).add(q.scale(1.05)).add(0, 1.8, 0), s.add(0, 1.15, 0));
            case HIM_CLOSE -> over(s.add(n.scale(1.6 - .3 * k)).add(q.scale(.6)).add(0, 1.4, 0), s.add(0, 1.42, 0));
            case FROM_HIM -> over(s.add(m.scale(.15 + .15 * k)).add(r.scale(1.3)).add(0, .8, 0), them.add(0, 1.4, 0));
        };
    }

    /** A shot whose subject sits above the middle of the picture, clear of the dialogue box under it. */
    private static TempestCamera.Shot over(Vec3 from, Vec3 at) { return look(from, at.subtract(0, .19 * from.distanceTo(at), 0)); }

    /** A shot that keeps both {@code near} and {@code far} in the picture: looking {@code k} of the way round from one to the other. */
    private static TempestCamera.Shot between(Vec3 from, Vec3 near, Vec3 far, double k) {
        return look(from, from.add(near.subtract(from).normalize().lerp(far.subtract(from).normalize(), k)));
    }

    /** Off to the side of {@code n} (flat) that he faces, {@code f}. */
    private static Vec3 before(Vec3 n, Vec3 f) {
        Vec3 q = n.cross(UP).normalize();
        return q.dot(f) < 0 ? q.reverse() : q;
    }

    /** Where {@code who} is standing now (where the server means them to, before they are known here). */
    private static Vec3 at(LastCutPayload cut, Who who, float partial) {
        Entity e = LastCutClient.company(who);
        LastCutPayload.Company c = cut.company();
        return e != null ? e.getPosition(partial) : ReckoningGeometry.mark(c.cast(), who, cut.ground(), cut.facing(), c.to());
    }

    /** The shot, shaken a little by the wind (as the player's own setting has it), and as slowly as all else in the slow motion. */
    private static TempestCamera.Shot windy(TempestCamera.Shot shot, float partial) {
        float at = LastCutClient.t(partial) - LastCutClient.lag(partial);
        float by = .42F * LastCutClient.wind(partial) * com.jayptucker.heroesevolved.client.VisualComfort.shakeScale();
        return new TempestCamera.Shot(shot.at(), shot.yaw() + by * (Mth.sin(at * .83F) + .6F * Mth.sin(at * 2.17F + 1)) / 1.6F,
                shot.pitch() + by * (Mth.sin(at * 1.07F + 2) + .6F * Mth.sin(at * 2.61F)) / 1.6F);
    }

    /** Which of {@code spots} (from {@code me}) sees {@code one} with the most room between the sight line and everyone else. */
    private static Vec3 clear(Entity one, Vec3 me, Vec3... spots) {
        Vec3 best = spots[0];
        double most = -1;
        for (Vec3 spot : spots) {
            double room = 9;
            for (Entity e : LastCutClient.pulled()) {
                if (e == one) continue;
                Vec3 to = e.position().subtract(me);
                double along = Mth.clamp((to.x * spot.x + to.z * spot.z) / spot.lengthSqr(), 0, 1.3);
                room = Math.min(room, Math.hypot(to.x - spot.x * along, to.z - spot.z * along));
            }
            if (room > most + .05) { most = room; best = spot; }
        }
        return best;
    }

    /**
     * One look at the players fighting it, the {@code i}th, {@code k} of the way through: side on with the wind going by
     * them; from the hole's side, down on everyone; and close on a face with the hole behind. Each is of someone else, if
     * there is anyone else.
     */
    private static TempestCamera.Shot player(int i, float k, Vec3 hole, float partial) {
        java.util.List<net.minecraft.world.entity.player.Player> all = LastCutClient.players();
        Entity one = all.isEmpty() ? Minecraft.getInstance().player : all.get(i % all.size());
        Vec3 me = one.getPosition(partial), away = LastCutGeometry.facing(hole, me, new Vec3(0, 0, 1)), right = away.cross(UP).normalize();
        k = ease(k);
        switch (i % 3) {
            case 0 -> {
                Vec3 from = clear(one, me, right.scale(2.9).add(away.scale(.8)), right.scale(-2.9).add(away.scale(.8)), right.scale(2).add(away.scale(2.4)), right.scale(-2).add(away.scale(2.4)));
                return look(me.add(from.scale(1 - .17 * k)).add(0, .7, 0), me.add(away.scale(.1)).add(0, 1.05, 0));
            }
            case 1 -> {
                // Everyone within sight of each other, from where it hangs.
                Vec3 middle = Vec3.ZERO;
                double spread = 0;
                int n = 0;
                for (Entity e : all) if (e.position().distanceToSqr(me) < 14 * 14) { middle = middle.add(e.getPosition(partial)); n++; }
                middle = n == 0 ? me : middle.scale(1.0 / n);
                for (Entity e : all) if (e.position().distanceToSqr(me) < 14 * 14) spread = Math.max(spread, e.position().distanceTo(middle));
                double far = 4.4 + spread * 1.1 - .7 * k;
                return look(middle.subtract(away.scale(far)).add(right.scale(1.3)).add(0, far * .85, 0), middle.add(away.scale(.7)).add(0, .7, 0));
            }
            default -> { return between(me.add(away.scale(2.0 - .35 * k)).subtract(right.scale(.8)).add(0, .75, 0), me.add(away.scale(.3)).add(0, 1.25, 0), hole, .16); }
        }
    }

    /**
     * The hole has Peter and Claire, {@code h} ticks in ({@link ReckoningGeometry}): his grip; her power going, and his; in
     * on their arms; the players; and, slowed, their hands parting and her going; "NO!", and him after her.
     */
    private static TempestCamera.Shot pair(LastCutPayload cut, float h, float partial) {
        LastCutPayload.Company c = cut.company();
        Vec3 hold = c.hold(), core = LastCutClient.hole(), across = ReckoningGeometry.across(hold, core), right = across.cross(UP).normalize();
        Who lead = c.cast().peter() ? Who.PETER : Who.CLAIRE;
        Entity e = LastCutClient.company(lead);
        Vec3 them = e != null && !e.isRemoved() ? e.getPosition(partial)
                : lead == Who.PETER ? ReckoningGeometry.peter(c.cast(), hold, core, h) : ReckoningGeometry.claire(c.cast(), hold, core, h);
        if (c.cast() != Cast.BOTH) {
            if (h < ReckoningGeometry.ONE_TORN) {
                // Their face, the shout.
                Vec3 face = lead == Who.PETER ? across : across.reverse();
                return over(hold.add(face.scale(2.4)).add(right.scale(1.1)).add(0, .8, 0), hold.add(0, 1.3, 0));
            }
            if (h < ReckoningGeometry.ONE_PLAYERS) {
                // From their side, the hole up ahead of them: it tears their power out.
                float k = ease((h - ReckoningGeometry.ONE_TORN) / (ReckoningGeometry.ONE_PLAYERS - ReckoningGeometry.ONE_TORN));
                return between(hold.subtract(right.scale(3.1 - .7 * k)).subtract(across.scale(.8)).add(0, .7, 0), hold.add(0, 1.15, 0), core, .3);
            }
            if (h < ReckoningGeometry.ONE_PLAYERS + 2 * ReckoningGeometry.LOOK) {
                float at = (h - ReckoningGeometry.ONE_PLAYERS) / ReckoningGeometry.LOOK;
                return player((int) at, at - (int) at, core, partial);
            }
            // Low behind them: torn off their feet and in.
            // (Farther back than from the two of them: this one hasn't run on ahead of the lens.)
            return after(hold.subtract(across.scale(1.8)), them, core, across, right, ease((h - ReckoningGeometry.TORN) / ReckoningGeometry.FLIGHT));
        }
        if (h < ReckoningGeometry.HERS) {
            // From the side first, the whole of it: he has her by the arm, and she is stretched out in the air. Then round
            // behind him, low, up past the two of them at the hole. (On his left, the side of the arm he has: her free one
            // hid their hands from the other.)
            float k = ease((h - 16) / (ReckoningGeometry.HERS - 16F));
            Vec3 clasp = ReckoningGeometry.clasp(hold, core, h);
            Vec3 from = hold.subtract(across.scale(.2 + 1.7 * k)).subtract(right.scale(3.5 - 1.4 * k)).add(0, .8 - .4 * k, 0);
            return between(from, clasp.add(ReckoningGeometry.stream(hold, core).scale(.6 * (1 - k))), core, .06 + .1 * k);
        }
        Vec3 stream = ReckoningGeometry.stream(hold, core), clasp = ReckoningGeometry.clasp(hold, core, h), hers = ReckoningGeometry.hand(hold, core, h);
        Entity claire = LastCutClient.company(Who.CLAIRE);
        Vec3 her = (claire != null && !claire.isRemoved() ? claire.getPosition(partial) : ReckoningGeometry.claire(Cast.BOTH, hold, core, h)).add(0, .9, 0);
        if (h < ReckoningGeometry.HIS + 5) {
            // On her, from beside: the light goes out of her and up into the hole beyond.
            float k = ease((h - ReckoningGeometry.HERS) / (ReckoningGeometry.HIS + 5F - ReckoningGeometry.HERS));
            return between(her.subtract(right.scale(3.1 - .8 * k)).subtract(stream.scale(.9)).add(0, -.7, 0), her, core, .3);
        }
        if (h < ReckoningGeometry.SLIDE) {
            // On him, from under her: his goes, and his strength with it, down onto his knee.
            float k = ease((h - ReckoningGeometry.HIS - 5) / (ReckoningGeometry.SLIDE - ReckoningGeometry.HIS - 5F)), knee = ease((h - ReckoningGeometry.LOSES) / ReckoningGeometry.KNELT);
            return look(them.add(across.scale(2.5 - .4 * k)).subtract(right.scale(1.7)).add(0, .8 - .2 * knee, 0), them.add(0, 1.2 - .25 * knee, 0));
        }
        if (h < ReckoningGeometry.PLAYERS) {
            // In on their arms, from beside them, until there is nothing else: hers sliding through his hands.
            float k = ease((h - ReckoningGeometry.SLIDE) / 26);
            return look(clasp.subtract(right.scale(3 - 1.75 * k)).add(across.scale(.3 * k)).add(0, .1 * (1 - k), 0), clasp.add(stream.scale(.2 + .2 * k)));
        }
        if (h < ReckoningGeometry.SLOW_FROM) {
            float at = (h - ReckoningGeometry.PLAYERS) / ReckoningGeometry.LOOK;
            return player((int) at, at - (int) at, core, partial);
        }
        if (h < ReckoningGeometry.SLIP + 14) {
            // Slowed: their hands, from beside, as the last of her fingers leaves his, and the gap opening between them.
            double gap = clasp.distanceTo(hers);
            return look(clasp.lerp(hers, .5).subtract(right.scale(1 + .8 * gap)).subtract(across.scale(.15)).add(0, .06, 0), clasp.lerp(hers, .5));
        }
        if (h < ReckoningGeometry.CRY) {
            // Slowed still: past his shoulder, his hand out after her, and her going away from it into the dark.
            return between(them.subtract(across.scale(1.7)).subtract(right.scale(.75)).add(0, 1.35, 0), her, core, .3);
        }
        if (h < ReckoningGeometry.CHASE - 5) {
            // From where she went, onto his face: "NO!"
            // (off his left shoulder: his right hand is out after her, and hid his face from the other side).
            return over(them.add(across.scale(2.1)).subtract(right.scale(1.25)).add(0, 1.1, 0), them.add(0, 1.5, 0));
        }
        // Low behind him: she goes into its heart, and he runs, and leaps after her.
        return after(hold, them, core, across, right.reverse(), ease((h - ReckoningGeometry.LEAP) / ReckoningGeometry.FLIGHT));
    }

    /** Low behind {@code hold} with the hole over {@code them}, and up after them as it has them ({@code k} of the way in). */
    private static TempestCamera.Shot after(Vec3 hold, Vec3 them, Vec3 core, Vec3 across, Vec3 side, float k) {
        Vec3 from = hold.subtract(across.scale(1.2)).add(side.scale(1.3)).add(0, .4, 0);
        return between(from.lerp(them, .55 * k), them.add(0, 1.2, 0), core, .34);
    }

    /** From inside it: the island going in, piece by piece, until nothing is left. */
    private static TempestCamera.Shot island(float in) {
        Vec3 hole = LastCutClient.hole(), centre = LastCutClient.centre();
        Vec3 out = new Vec3(hole.x - centre.x, 0, hole.z - centre.z);
        out = out.lengthSqr() < 4 ? new Vec3(1, 0, 0) : out.normalize();
        if (in < 100) {
            // Out across it, low: the ground under the hole tearing loose.
            Vec3 dir = out.yRot((float) Math.toRadians(40));
            return look(hole.add(dir.scale(80 - in * .1)).add(0, -8, 0), hole.add(0, -14, 0));
        }
        if (in < 300) {
            // Round it, slowly, as the island goes in.
            double a = Math.toRadians(40 + (in - 100) * .35);
            Vec3 dir = out.yRot((float) a);
            return look(hole.add(dir.scale(65)).add(0, 12, 0), hole.add(0, -10, 0));
        }
        // Rising and pulling back as the last of it goes.
        double a = Math.toRadians(110 + (in - 300) * .08);
        Vec3 dir = out.yRot((float) a);
        float k = Math.min(1, (in - 300) / 400);
        return look(hole.add(dir.scale(65 + 45 * k)).add(0, 12 + 30 * k, 0), hole.add(0, -16, 0));
    }

    /** Where the stabber is now (where the burst threw them, if not known). */
    private static Vec3 stabberAt(LastCutPayload cut, float partial) {
        Entity e = LastCutClient.stabber();
        return e != null ? e.getPosition(partial) : cut.land();
    }

    private static TempestCamera.Shot look(Vec3 from, Vec3 at) {
        Vec3 look = at.subtract(from);
        return new TempestCamera.Shot(from, (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG),
                (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    private static float ease(float k) { k = Mth.clamp(k, 0, 1); return k * k * (3 - 2 * k); }

    // ------------------------------------------------------------------
    // Held still, nothing of the game's screen, a letterbox
    // ------------------------------------------------------------------

    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (!playing()) return;
        event.getInput().forwardImpulse = 0;
        event.getInput().leftImpulse = 0;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
    }

    @SubscribeEvent public static void turn(CalculatePlayerTurnEvent event) { if (playing()) event.setMouseSensitivity(-1 / 3D); }

    @SubscribeEvent public static void hands(InputEvent.InteractionKeyMappingTriggered event) {
        if (playing()) { event.setCanceled(true); event.setSwingHand(false); }
    }

    @SubscribeEvent public static void hand(RenderHandEvent event) { if (playing()) event.setCanceled(true); }

    /** No names over anyone's head in the shots of them. */
    @SubscribeEvent public static void nameTag(net.neoforged.neoforge.client.event.RenderNameTagEvent event) {
        if (playing()) event.setCanRender(net.neoforged.neoforge.common.util.TriState.FALSE);
    }

    @SubscribeEvent public static void hud(RenderGuiLayerEvent.Pre event) { if (playing()) event.setCanceled(true); }

    /** The letterbox; in from black, a white flash as the blade bursts, a dip as the hole takes you, and out to black. */
    @SubscribeEvent public static void bars(RenderGuiEvent.Post event) {
        if (!playing()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float t = LastCutClient.t(partial), in = inside(partial);
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), bar = Math.round(h * .11F);
        float black = 1 - Mth.clamp(t / 6, 0, 1);
        if (in >= 0) {
            black = Math.max(black, 1 - Mth.clamp(in / 8, 0, 1));
            Minecraft mc = Minecraft.getInstance();
            if (endAt >= 0 && mc.level != null) black = Math.max(black, Mth.clamp((mc.level.getGameTime() + partial - (endAt - 14)) / 14, 0, 1));
        }
        if (black > 0) g.fill(0, 0, w, h, Math.round(255 * black) << 24);
        float white = (t < BLAST ? 0 : Math.max(0, 1 - (t - BLAST) / 5)) * (com.jayptucker.heroesevolved.client.VisualComfort.reduceFlashing() ? .35F : .8F);
        white = Math.max(white, Math.max(0, 1 - Math.abs(t - LastCutClient.cut().taken()) / 5) * .6F);
        if (white > 0 && in < 0) g.fill(0, 0, w, h, Math.round(255 * white) << 24 | 0xFFF4E4);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
    }
}
