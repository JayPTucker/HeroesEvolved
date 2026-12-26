package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.endgame.EndGeometry;
import com.jayptucker.heroesevolved.endgame.GripGeometry;
import com.jayptucker.heroesevolved.endgame.HaltGeometry;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.PartingGeometry;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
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

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.endgame.LastCutGeometry.*;

/**
 * Sylar's death as a film on this client (docs/the-living-seal.md, "His death and the black hole"; endgame/LastCut): from
 * his last hit to the island eaten, then adrift in space ({@link HeldClient}, {@link DriftFilm}). The last cut
 * from beside them both; the one it throws, and the others running to them ({@link BurstLens}); Peter and Claire, if they came, telling him to his face what he did (endgame/Reckoning), held up
 * off his feet if Peter is one of them; his last words between him and the one he ran through; all he has drawn in, and the
 * wave of it that throws the two of them down before the lens; him going up over them into the sky, the hole tearing open
 * and taking him ({@link GripGeometry}); its wind; Claire's power torn out of
 * her, then Peter's and his strength with it, their hands, the players, and in slow motion Peter losing his hold on her;
 * his shout to whoever can stop time, them trying, and their power going first; him going in after her; then this client's
 * own fight against the inrush, whoever tried swept in first, and then the rest; then, from inside, the island going in
 * piece by piece until nothing is left. You are held still and the game's screen is hidden; it can't be skipped. Every
 * shot is placed from the server's numbers ({@link LastCutGeometry}, {@link HoleGeometry}, the eating's schedule), so it
 * finds what the server does when it does it. Its music keeps to the same clock (endgame/EndingScore, client/sound/EndingMusic).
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
        if (fresh) { heldAt = -1; endAt = -1; CARRIED.clear(); stood = seen = null; }
    }

    public static boolean playing() { return on && LastCutClient.cut() != null && LastCutClient.t(0) >= -LastCutClient.cut().lead(); }

    /** Ticks inside the hole, or -1 before it took this client. */
    static float inside(float partial) {
        return heldAt < 0 || Minecraft.getInstance().level == null ? -1 : com.jayptucker.heroesevolved.client.FilmClock.since(heldAt, partial);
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

    /** How many ticks of the island there are still to see go, or -1 until it is known how long it takes (the music: endgame/EndingScore). */
    public static float left() {
        return heldAt < 0 || endAt < 0 || HoleEatClient.start() < 0 || HoleEatClient.length() <= 0 ? -1 : Math.max(0, -com.jayptucker.heroesevolved.client.FilmClock.since(endAt, 0));
    }

    static void stop() {
        Minecraft mc = Minecraft.getInstance();
        on = false;
        blowing = null;
        heldAt = -1;
        endAt = -1;
        CARRIED.clear();
        stood = seen = null;
        UndoneFilm.clear();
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
        if (t < -cut.lead()) return;
        long now = com.jayptucker.heroesevolved.client.FilmClock.tick();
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
        if (sylar != null && cut.lead() > 0 && t <= DOWN + 8) put(sylar, cut.ground(), cut.ground());
        else if (sylar != null && t <= DOWN + 8) put(sylar, arriving(cut.ground(), t - 1), arriving(cut.ground(), t));
        // Caught, held, and on up into the hole: wherever the shared numbers have him, so the hand and the wave meet him there.
        else if (sylar != null && cut.cut(t) >= CRACK && t < cut.taken()) { put(sylar, him(cut, t), him(cut, t + 1)); still(sylar); }
        // And the one the burst throws, in slow motion (whoever they are: a real fall can't be slowed, and their own
        // game tells the server where they are).
        Entity flung = LastCutClient.stabber();
        if (flung != null && t >= BLAST && t <= Math.max(STOPPED + 1, TEND_AT + cut.tend())) {
            Vec3 from = front(cut.ground(), cut.facing());
            put(flung, thrown(from, cut.down(), cut.land(), t), thrown(from, cut.down(), cut.land(), t + 1));
            still(flung);
        }
        UndoneFilm.tick(cut, t);
        tend(cut, t);
        company(cut, t);
        fight(cut, t);
        halt(cut, t);
        if (blowing == null && LastCutClient.wind(0) > 0) mc.getSoundManager().play(blowing = new Wind());
        if (before == null) before = mc.options.getCameraType();
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        mc.getToasts().clear();
    }

    /** {@code e} goes from {@code was} to {@code at} through this tick's frames. */
    private static void put(Entity e, Vec3 was, Vec3 at) { FilmBodies.put(e, was, at); }

    /** Nothing of the game's own moves them, and their legs are the gesture's. */
    private static void still(Entity e) {
        e.setDeltaMovement(Vec3.ZERO);
        e.fallDistance = 0;
        if (e instanceof LivingEntity body) body.walkAnimation.setSpeed(0);
    }

    // ------------------------------------------------------------------
    // Him, and Peter and Claire (endgame/GripGeometry)
    // ------------------------------------------------------------------

    /** Where his feet are at {@code t} on the film's clock, from the burst until the hole has taken him. */
    static Vec3 him(LastCutPayload cut, float t) {
        Cast cast = cut.company().cast();
        Vec3 s = cut.ground();
        float a = t - cut.after();
        if (t < cut.over()) return GripGeometry.caught(cast, s, cut.facing(), cut.cut(t));
        if (a < 0) return GripGeometry.hung(cast, s, t - cut.over());
        Vec3 core = LastCutClient.hole();
        return a < EndGeometry.HOLE_OPEN ? GripGeometry.rising(cast, s, core, a) : GripGeometry.pulled(GripGeometry.opens(cast, s, core), core, a);
    }

    /** How high over his feet his face is at {@code t}: down on his knee, or upright (held up, or on his way up). */
    private static double face(LastCutPayload cut, float t) {
        // (On his knees and a hand for the parting; bent over what it took from under him.)
        float p = t - cut.parts(), a = t - cut.after();
        if (cut.parting() > 0 && p > 8 && p < cut.parting() + 2) return 1.0;
        return cut.company().cast().peter() ? 1.48 : Mth.lerp(Mth.clamp((a - EndGeometry.WAVE) / 14, 0, 1), 1.2, 1.5);
    }

    /** How far up (degrees, negative) from eyes at {@code eye} his face is at {@code t}. */
    private static float up(LastCutPayload cut, Vec3 eye, float t) {
        Vec3 d = him(cut, t).add(0, face(cut, t), 0).subtract(eye);
        return Mth.clamp((float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())), -64, 30);
    }

    /**
     * Peter's and Claire's faces on him from the moment he cracks, wherever he is (their bodies are the server's, turned to
     * him); and, thrown and shoved by what goes out of him, where the shared numbers have them, their feet to him.
     */
    private static void company(LastCutPayload cut, float t) {
        Cast cast = cut.company().cast();
        float x = t - cut.after() - GripGeometry.THROWN;
        if (cast == Cast.NONE || cut.cut(t) < CRACK || t >= cut.after() + GripGeometry.CAUGHT) return;
        for (Who who : new Who[]{Who.PETER, Who.CLAIRE}) {
            Entity e = LastCutClient.company(who);
            if (e == null) continue;
            if (x >= 0) {
                Vec3 from = com.jayptucker.heroesevolved.endgame.Reckoning.rest(e.level(), ReckoningGeometry.mark(cast, who, cut.ground(), cut.facing(), cut.company().to())), land = cut.company().lands(who);
                float a = t - cut.after();
                Vec3 core = LastCutClient.hole(), hold = cut.company().hold();
                if (a < GripGeometry.RISE_FROM) put(e, GripGeometry.blown(from, land, x), GripGeometry.blown(from, land, x + 1));
                else put(e, com.jayptucker.heroesevolved.endgame.Reckoning.rest(e.level(), GripGeometry.buffeted(cast, who, land, hold, core, a)),
                        com.jayptucker.heroesevolved.endgame.Reckoning.rest(e.level(), GripGeometry.buffeted(cast, who, land, hold, core, a + 1)));
                still(e);
            }
            Vec3 at = e.position();
            float yaw = toward(at, him(cut, t + 1), cut.facing().reverse()), was = e.getYRot();
            Carried c = CARRIED.computeIfAbsent(e.getId(), id -> new Carried(at, was));
            // (DEFY and ACCUSE, which are all Claire has, already look down at someone on his knee: none of that at him held up.)
            float down = who == Who.CLAIRE && x < 0 && t >= cut.over() ? cast.peter() ? 13 : 90 : 0;
            turn(e, c, yaw, yaw, down == 90 ? 0 : up(cut, at.add(0, x < 0 || x > GripGeometry.RISES ? 1.52 : .7, 0), t) - down, x < 0 ? .3F : .45F);
        }
    }

    // ------------------------------------------------------------------
    // The others, running to the one the burst threw
    // ------------------------------------------------------------------

    /** Where the film last had somebody it carries, and which way their body, their head and their eyes were turned. */
    private static final class Carried extends FilmBodies.Body {
        Carried(Vec3 at, float yaw) { super(at, yaw); }
    }
    private static final Map<Integer, Carried> CARRIED = new HashMap<>();
    /** How far a head turns before the body has to come round with it. */
    private static final float NECK = com.jayptucker.heroesevolved.cutscene.FilmTurn.NECK;
    /** And for someone watched a long while. */
    private static final float WATCHES = 28;

    /**
     * Everyone else here runs to the one the burst threw, drops by them or stands over them, and looks round with them at
     * Peter and Claire, then at him as he cracks, and never take their eyes off him again until the hole turns on them: moved
     * and turned here, on every screen alike, as the throw is, by the server's own places
     * ({@link com.jayptucker.heroesevolved.endgame.LastCutGeometry#running}). Their own game tells the server.
     */
    private static void tend(LastCutPayload cut, float t) {
        if (t >= cut.inrush()) return;
        float p = cut.parting() == 0 ? -1 : t - cut.parts();
        if (p > 0 || cut.cut(t) >= CRACK) others(cut, t);
        if (cut.stabber() < 0 || t < RUN - 1) return;
        Vec3 f = cut.facing(), to = lensSide(cut).reverse(), land = cut.land();
        float from = TEND_AT + TURN;
        // (With whoever came back still here, they are what there is to look at; and he is, once he laughs.)
        Vec3 beyond = p > 0 && p < cut.parting() ? PartingFilm.minds(cut, p, beyond(cut)) : beyond(cut), him = him(cut, t);
        boolean moving = t <= TEND_AT + cut.tend();
        Vec3 face = null;
        for (Run run : cut.runs()) {
            Entity e = entity(run.who());
            if (e == null) continue;
            Carried c = CARRIED.computeIfAbsent(run.who(), id -> new Carried(run.from(), toward(run.from(), cut.ground(), f.reverse())));
            Vec3 next = running(run, land, f, to, t + 1), step = new Vec3(next.x - c.at.x, 0, next.z - c.at.z);
            boolean runs = t < run.arrive() - 3 && step.lengthSqr() > 1e-4;
            if (moving) {
                next = new Vec3(next.x, footing(e, next, step, c.at.y), next.z);
                put(e, c.at, next);
                still(e);
                c.at = next;
            } else c.at = e.position(); // (Brought in late, or skipped to here: they are where the server has them, wherever they would have run from.)
            if (runs) turn(e, c, yaw(step), yaw(step), 14, .5F);
            else {
                // On them; then round to the two standing off beyond, one after another.
                boolean kneels = kneels(run.slot());
                float at = toward(c.at, land, f), look = t < looks(run.slot()) ? at : toward(c.at, t < looksBack(run.slot() + 1, cut.held()) ? beyond : him, f), off = Mth.wrapDegrees(look - at);
                boolean his = t >= looksBack(run.slot() + 1, cut.held()) || p > 0;
                // (A glance is the neck's; for as long as he is watched the shoulders come round too, or the head looks put on wrong.)
                float neck = his ? WATCHES : NECK, round = kneels ? off - Mth.clamp(off, -neck, neck) : off * .75F;
                turn(e, c, at + round, look, look == at ? kneels ? 24 : 32 : his ? eyes(cut, e, kneels, t) : 2, .25F);
            }
            if (face == null && t > run.arrive() + 6) face = c.at;
        }
        // The one they came for lies as they fell, and turns their head: to whoever is by them, then with them all.
        Entity flung = LastCutClient.stabber();
        if (flung == null || t < STOPPED) return;
        float ahead = yaw(f.reverse());
        boolean alone = cut.tend() == 0 && p <= 0, his = t >= looksBack(0, cut.held());
        Carried c = CARRIED.computeIfAbsent(flung.getId(), id -> new Carried(land, ahead));
        float look = his ? toward(land, him, f) : alone ? ahead : t >= from ? toward(land, beyond, f) : face == null ? ahead : toward(land, face, f);
        // (Only a little way round to whoever is by them: their face stays the lens's too.)
        float far = t >= from ? NECK : 14;
        turn(flung, c, ahead, ahead + Mth.clamp(Mth.wrapDegrees(look - ahead), -far, far), his || p > PartingGeometry.LAUGHS ? eyes(cut, flung, true, t) : alone || t >= from ? 0 : 4, .2F);
    }

    /** Anyone here who neither lies where the burst threw them nor ran to them stands turned to him, all of them. */
    private static void others(LastCutPayload cut, float t) {
        for (Entity e : LastCutClient.players()) {
            if (e.getId() == cut.stabber() || cut.runs().stream().anyMatch(run -> run.who() == e.getId())) continue;
            float p = cut.parting() == 0 ? -1 : t - cut.parts();
            float yaw = toward(e.position(), p > 0 && p < cut.parting() ? PartingFilm.minds(cut, p, beyond(cut)) : him(cut, t), cut.facing().reverse());
            turn(e, CARRIED.computeIfAbsent(e.getId(), id -> new Carried(e.position(), e.getYRot())), yaw, yaw, eyes(cut, e, false, t), .3F);
        }
    }

    /**
     * How far up their eyes are lifted to him ({@code low}: from one knee, or from the ground): all the way as he goes up
     * into the sky; and the chin driven down as each wave goes over them.
     */
    private static float eyes(LastCutPayload cut, Entity e, boolean low, float t) {
        float up = up(cut, e.position().add(0, low ? 1.05 : 1.52, 0), t), reaches = (float) GripGeometry.reaches(e.position().distanceTo(him(cut, t))), x = -1;
        for (int wave : EndGeometry.WAVES) if (t - cut.after() - wave - reaches > 0) x = t - cut.after() - wave - reaches;
        return x <= 0 || x >= 18 ? up : up + 46 * (float) Math.pow(Math.sin(Math.PI * Math.sqrt(x / 18)), 2);
    }

    /** Whoever tries to stop time: where they last stood on their feet, and where they were last seen (the hole has them after). */
    private static @Nullable Vec3 stood, seen;

    /**
     * Everyone fighting it is turned from it, body and all, on every screen. (A player standing still turns only their
     * head: the body follows no nearer than fifty degrees off, and whoever lay flat lay across the pull.)
     */
    private static void fight(LastCutPayload cut, float t) {
        if (t < cut.inrush()) return;
        for (Entity e : LastCutClient.players()) {
            ArmPose way = ClientArmPoseState.get(e.getId());
            if (e.isSpectator() || way != ArmPose.END_LIMP && way != ArmPose.END_CLING && way != ArmPose.END_RESIST && way != ArmPose.END_DIG_IN) continue;
            float from = toward(LastCutClient.hole(), e.position(), cut.facing());
            turn(e, CARRIED.computeIfAbsent(e.getId(), id -> new Carried(e.position(), e.getYRot())), from, from, 14, .5F);
        }
    }

    /** They come round to it over some ticks, on every screen (the server turns them in one); and where the film last saw them. */
    private static void halt(LastCutPayload cut, float t) {
        Entity e = LastCutClient.holder();
        if (e == null || t < cut.inrush() || e.isSpectator()) return;
        seen = e.position();
        if (ClientArmPoseState.get(e.getId()) != ArmPose.END_SWEPT) stood = seen;
        float u = t - cut.halt();
        if (u > HaltGeometry.REACH + 2) return;
        Carried c = CARRIED.get(e.getId());
        if (u < 0 || c == null) {
            c = CARRIED.computeIfAbsent(e.getId(), id -> new Carried(e.position(), e.getYRot()));
            c.body = c.head = e.getYRot();
            c.pitch = e.getXRot();
            return;
        }
        float to = toward(e.position(), LastCutClient.hole(), cut.facing());
        turn(e, c, to, to, -30, .4F);
    }

    /** The yaw that looks from {@code from} to {@code to}. */
    private static float toward(Vec3 from, Vec3 to, Vec3 fallback) { return yaw(com.jayptucker.heroesevolved.endgame.LastCutGeometry.facing(from, to, fallback)); }

    /** What they all look round to: Peter and Claire, wherever they have got to, or him with neither here. */
    private static Vec3 beyond(LastCutPayload cut) {
        Cast cast = cut.company().cast();
        if (cast == Cast.NONE) return cut.ground();
        return cast == Cast.BOTH ? at(cut, Who.CLAIRE, 0).lerp(at(cut, Who.PETER, 0), .5) : at(cut, cast.claire() ? Who.CLAIRE : Who.PETER, 0);
    }

    /** Turns {@code e} a tick's worth of the way ({@code quick}, 0 to 1) to face {@code body} and look along {@code head} and {@code pitch}. */
    private static void turn(Entity e, Carried c, float body, float head, float pitch, float quick) { FilmBodies.turn(e, c, body, head, pitch, quick); }

    /** How high {@code e}'s feet are at {@code at}, from {@code was}: on the ground, up onto a step before they reach it, and never faster than feet go. */
    private static double footing(Entity e, Vec3 at, Vec3 step, double was) {
        Vec3 ahead = step.lengthSqr() < 1e-6 ? Vec3.ZERO : step.normalize();
        Double want = null;
        for (double d : new double[]{0, .45, .9}) {
            Double top = com.jayptucker.heroesevolved.endgame.LastCut.top(e.level(), at.add(ahead.scale(d)), was + 1.4, was - 2);
            if (top != null && (want == null || top > want)) want = top;
        }
        return want == null ? was : was + Mth.clamp(want - was, -.5, .42);
    }

    private static @Nullable Entity entity(int id) {
        Minecraft mc = Minecraft.getInstance();
        return mc.level == null ? null : mc.level.getEntity(id);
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
        Vec3 s = cut.ground(), f = cut.facing(), side = lensSide(cut), p = front(s, f);
        float in = inside(partial);
        if (in >= 0) return island(in);
        // How it would have ended, first.
        if (cut.lead() > 0 && t < BLINK_OUT) return UndoneLens.shot(cut, t, side, partial);
        // (With nobody to throw there is nobody to run to: the cut's own clock is the film's.)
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
            // On the blade from beside them, a little over his arm under it, pushing in as it heats in his grip.
            Vec3 blade = hilt(s, f).add(along(f).scale(.45));
            float k = ease((t - HEAT) / (BLAST - HEAT));
            return look(blade.add(side.scale(2.6 - .8 * k)).add(f.scale(.2)).add(0, .3, 0), blade.add(0, .1, 0));
        }
        // (Where they really are, once their own game has set them down.)
        Vec3 wounded = stabberAt(cut, partial);
        if (t < cut.over()) return BurstLens.shot(new BurstLens.Stage(s, f, side, cut.down(), cut.land(), cast, cut.tend(), cut.parting(), cut.parting() == 0 ? s : PartingFilm.stands(cut, t + cut.lead())),
                t < STOPPED ? thrown(p, cut.down(), cut.land(), t) : wounded, t);
        if (t < cut.words()) return facing(cut, t - cut.over(), partial);
        // Over his other shoulder and round his other side, unless that is where Peter and Claire stand.
        double other = cast == Cast.NONE ? -1 : 1, up = held(cast);
        if (t < cut.after()) {
            float w = t - cut.words();
            int[] at = EndGeometry.WORD_AT;
            if (w < at[1] - 3) {
                // His first words, close on him, drifting across his face.
                float k = w / (at[1] - 3);
                return look(s.add(f.scale(1.7 + .25 * up)).add(side.scale(1.5 - .25 * up - .6 * k)).add(0, 1.15 + .2 * up, 0), s.add(0, 1.05 + .8 * up, 0));
            }
            if (w < at[2] - 3) {
                // Past his shoulder, onto the one he cracked on, listening.
                return look(s.subtract(f.scale(1.9 + .3 * up)).add(side.scale((1.2 + .8 * up) * other)).add(0, 1.75 + .25 * up, 0), wounded.add(0, .8 + .2 * up, 0));
            }
            if (w < at[3] - 3) {
                // Everyone, from high behind him.
                float k = (w - at[2] + 3) / (at[3] - at[2]);
                return look(s.subtract(f.scale(10 - k)).add(side.scale(4 - 2 * k)).add(0, 6, 0), s.add(f.scale(3)).add(0, 1, 0));
            }
            float k = ease((w - at[3] + 3) / (EndGeometry.WORDS_TICKS - at[3] + 3));
            return look(s.add(f.scale(2.2 - .7 * k)).add(side.scale(.9)).add(0, 1.2 + .5 * up, 0), s.add(0, 1.15 + .87 * up, 0));
        }
        Vec3 hole = LastCutClient.hole();
        // What gets away from him, him in the air, and the hole he makes; and the face of whoever sees it.
        if (t < cut.inrush() + (cast == Cast.BOTH ? ReckoningGeometry.LIFT + 4 : 0)) return last(cut, t - cut.after(), other, partial);
        // The inrush: Peter and Claire first, then this client's own fight against it.
        if (t < cut.players()) return windy(pair(cut, t - cut.inrush(), partial), partial);
        Vec3 me = mc.player.getPosition(partial);
        Vec3 away = new Vec3(me.x - hole.x, 0, me.z - hole.z);
        away = away.lengthSqr() < 1e-3 ? f : away.normalize();
        Vec3 right = away.cross(UP).normalize();
        Entity holder = LastCutClient.holder();
        // With neither Peter nor Claire here, whoever can stop time tries it by themselves.
        if (cut.pair() == 0 && holder != null && t >= cut.halt() && t < cut.halt() + HaltGeometry.TICKS) return windy(halted(cut, t - cut.halt(), partial), partial);
        if (ClientArmPoseState.get(mc.player.getId()) == ArmPose.END_SWEPT) {
            // Off their feet: chasing them in.
            Vec3 out = me.subtract(hole);
            out = out.lengthSqr() < 1e-3 ? UP : out.normalize();
            return windy(look(me.add(out.scale(5.5)).add(0, 1.5, 0), me.lerp(hole, .3)), partial);
        }
        float i = t - cut.players(), gone = HoleGeometry.swept(0, 1) - HoleGeometry.INRUSH_FROM;
        // Whoever tried to stop it goes first, on every screen; then the rest.
        if (cut.holder() >= 0 && cut.holder() != mc.player.getId() && stood != null && i >= gone - 7) return windy(swept(i - gone, hole, partial), partial);
        if (i < 50) {
            // Low before them, looking up past them as they fight it, the hole looming over them.
            boolean flat = ClientArmPoseState.get(mc.player.getId()) == ArmPose.END_CLING;
            return windy(look(me.add(away.scale(flat ? 3 : 2.6)).add(right.scale(.6)).add(0, .25, 0), me.add(0, flat ? 1.7 : 2.3, 0)), partial);
        }
        // Wide and low from the side, tilted up: them (and everyone near them) dragged back under it.
        return windy(look(me.add(right.scale(10.5)).add(away.scale(3.5)).add(0, .9, 0), me.add(away.scale(2.6)).add(0, 4.6, 0)), partial);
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
        // Held up, he is that much higher than on his knee, his face most of all.
        double up = held(cast);
        Vec3 them = cast == Cast.BOTH ? at(cut, Who.CLAIRE, partial).lerp(at(cut, Who.PETER, partial), .5) : at(cut, cast.claire() ? Who.CLAIRE : Who.PETER, partial);
        Vec3 a = at(cut, ReckoningGeometry.heard(cast, now), partial);
        Vec3 n = LastCutGeometry.facing(s, a, f), m = LastCutGeometry.facing(s, them, f);
        Vec3 q = before(n, f), r = before(m, f);
        return switch (lines[now].view()) {
            case WIDE -> over(s.lerp(them, .5).add(r.scale(4.4 + .35 * up - .9 * k)).add(0, 1.35, 0), s.lerp(them, .5).add(0, 1.05 + .4 * up, 0));
            case CLOSE -> over(a.subtract(n.scale(1.6 - .25 * k)).add(q.scale(.8)).add(0, 1.5, 0), a.add(0, 1.6, 0));
            // (Hanging there with his arms out he is a wall: from further round him, or he hides whoever is talking to him.)
            case PAST_HIM -> over(s.subtract(n.scale(1.5 + .7 * up - .2 * k)).add(q.scale(1.05 + 1.2 * up)).add(0, 1.75 + .15 * up, 0), a.lerp(s, .2 * up).add(0, 1.4 + .5 * up, 0));
            case HIM -> over(a.add(n.scale(1.15 - .15 * k)).add(q.scale(1.05)).add(0, 1.8 - .2 * up, 0), s.add(0, 1.15 + .85 * up, 0));
            case HIM_CLOSE -> over(s.add(n.scale(1.6 + .3 * up - .3 * k)).add(q.scale(.6)).add(0, 1.4 + .4 * up, 0), s.add(0, 1.42 + .86 * up, 0));
            case FROM_HIM -> over(s.add(m.scale(.15 + .15 * k)).add(r.scale(1.3)).add(0, .8 + .9 * up, 0), them.add(0, 1.4, 0));
        };
    }

    /** 1 with him held up off his feet by Peter, 0 with him on his knee. */
    private static double held(Cast cast) { return cast.peter() ? 1 : 0; }

    /**
     * What comes of him, {@code a} ticks after his last words ({@link EndGeometry}, {@link GripGeometry}), a shot for each thing there is to see: it
     * goes in him, close; from behind the two of them as it all draws in to him, and the lens goes back with them as it throws them down; their
     * faces; his hands, and his face over them; whoever he looks to; what he says to them; up off the ground, over the heads of everyone he is
     * leaving; close under him with it all coming out of him; the faces it is coming at; far and low, for him going into the middle of
     * himself and the hole he makes; and Claire, with her hands to her mouth, until it has her out of the picture. (With neither of them here, the one he
     * cracked on, wherever it is a face that is wanted.)
     */
    private static TempestCamera.Shot last(LastCutPayload cut, float a, double other, float partial) {
        Cast cast = cut.company().cast();
        Vec3 s = cut.ground(), f = cut.facing(), side = lensSide(cut), him = him(cut, cut.after() + a);
        int wave = EndGeometry.WAVE;
        if (a < GripGeometry.GATHER + 6) {
            double up = held(cast), stood = cast.peter() ? 1 : 0;
            float k = ease(a / (GripGeometry.GATHER + 6));
            return look(s.add(f.scale(1.85 - .25 * k)).add(side.scale(cast.peter() ? 1.5 : 2.6 * other)).add(0, .5 + .45 * up, 0), him.add(0, .95 + .45 * stood, 0));
        }
        // Out through the middle of where the two of them are thrown.
        Vec3 one = cast == Cast.NONE ? stabberAt(cut, partial) : at(cut, cast.peter() ? Who.PETER : Who.CLAIRE, partial);
        Vec3 out = cast == Cast.NONE ? f : LastCutGeometry.facing(s, cast == Cast.BOTH
                ? s.add(LastCutGeometry.facing(s, cut.company().peterLands(), f)).add(LastCutGeometry.facing(s, cut.company().claireLands(), f)) : cut.company().lands(cast.peter() ? Who.PETER : Who.CLAIRE), f);
        Vec3 off = out.cross(UP).normalize();
        if (off.dot(f) < 0) off = off.reverse();
        double by = cast == Cast.BOTH ? 0 : 1.5;
        if (a < wave + 21) {
            float draws = ease((a - GripGeometry.GATHER - 6) / (wave - GripGeometry.GATHER - 6)), back = Mth.clamp((a - wave) / 16, 0, 1);
            back = 1 - (1 - back) * (1 - back) * (1 - back);
            double far = Mth.lerp(back, 5.6 - .7 * draws, 10.4);
            return look(s.add(out.scale(far)).add(off.scale(by)).add(0, Mth.lerp(back, 2.35, .6), 0), him.add(0, Mth.lerp(back, .75, 1.0), 0));
        }
        // To whoever he looks to: Peter, or Claire with only her here, or the one he cracked on.
        Vec3 n = LastCutGeometry.facing(s, one, f), across = before(n, cast == Cast.NONE ? side : f);
        if (a < EndGeometry.SPLITS[2] - 3) {
            // Down on their backs, up on their elbows, with their eyes on him.
            float k = ease((a - wave - 21) / 18);
            if (cast != Cast.NONE) {
                Vec3 at = s.add(out.scale(2.5 + .6 * k)).add(0, 1.05 - .15 * k, 0);
                Vec3 on = cast == Cast.BOTH ? cut.company().peterLands().lerp(cut.company().claireLands(), .5) : cut.company().lands(cast.peter() ? Who.PETER : Who.CLAIRE);
                return look(at.add(off.scale(by * .5)), on.add(0, .35, 0));
            }
            return look(one.subtract(f.scale(2.6 - .3 * k)).add(side.scale(1.2)).add(0, 1.1, 0), one.add(0, .85, 0));
        }
        if (a < EndGeometry.SPLITS[3] - 2) {
            // Him: it goes in him again, and his hands come up between him and the lens, and his face over them.
            float k = ease((a - EndGeometry.SPLITS[2] + 3) / (EndGeometry.SPLITS[3] - EndGeometry.SPLITS[2]));
            return over(s.add(f.scale(2.5 - .85 * k)).add(side.scale(.95 - .3 * k)).add(0, 1.12 + .06 * k, 0), s.add(0, 1.38 + .04 * k, 0));
        }
        if (a < EndGeometry.HAUNTS - 17) {
            // His leg goes from under him: from low, all of him.
            float k = ease((a - EndGeometry.SPLITS[3] + 2) / 24);
            return look(s.add(f.scale(3.0 - .2 * k)).add(side.scale(1.7)).add(0, .45, 0), s.add(0, .95 - .1 * k, 0));
        }
        if (a < EndGeometry.HAUNTS - 1) {
            // The one he is looking for.
            float k = (a - EndGeometry.HAUNTS + 17) / 16;
            return look(one.subtract(n.scale(1.9 - .2 * k)).add(across.scale(.75)).add(0, 1.0, 0), one.add(0, .98, 0));
        }
        if (a < GripGeometry.RISE_FROM + 6) {
            // From there, in on his face, and nothing else in the picture by the end of it; and he goes up out of the top of it.
            float k = ease((a - EndGeometry.HAUNTS + 1) / (GripGeometry.RISE_FROM - EndGeometry.HAUNTS));
            return over(s.add(n.scale(2.7 - 1.15 * k)).add(across.scale(.7 - .3 * k)).add(0, 1.32 + .06 * k, 0), s.add(0, 1.5, 0));
        }
        if (a < EndGeometry.WAVES[1] + 14) {
            // Over whoever he is leaving, up after him; and the first of it comes down on them.
            float k = ease((a - GripGeometry.RISE_FROM - 6) / 30);
            Vec3 on = cast == Cast.BOTH ? at(cut, Who.PETER, partial).lerp(at(cut, Who.CLAIRE, partial), .5) : one;
            double far = on.subtract(s).horizontalDistance() + 2.9;
            // (Round after the two of them as it shoves them, so that he is between them all the while.)
            if (cast == Cast.BOTH) out = LastCutGeometry.facing(s, on, out);
            return look(s.add(out.scale(far)).add(off.scale(cast == Cast.BOTH ? .15 : .95)).add(0, 1.15 - .25 * k, 0), him.add(0, .5 + .5 * k, 0).lerp(on.add(0, 1.4, 0), .22));
        }
        if (a < EndGeometry.WAVES[2] + 14) {
            // Close under him, going up with him: it has him by the chest, and out it comes again.
            float k = ease((a - EndGeometry.WAVES[1] - 14) / (EndGeometry.WAVES[2] - EndGeometry.WAVES[1]));
            return look(him.add(f.scale(2.7 - .3 * k)).add(side.scale(1.3 - .5 * k)).add(0, .1 - .35 * k, 0), him.add(0, 1.25, 0));
        }
        if (a < EndGeometry.IMPLODES - 5) {
            // The faces it is coming at, low, with the light of it on them, going back before it.
            Vec3 on = cast == Cast.BOTH ? at(cut, Who.PETER, partial).lerp(at(cut, Who.CLAIRE, partial), .5) : one, d = LastCutGeometry.facing(s, on, out);
            float k = (a - EndGeometry.WAVES[2] - 14) / (EndGeometry.IMPLODES - EndGeometry.WAVES[2] - 19);
            if (cast != Cast.BOTH) return look(on.subtract(d.scale(2.5)).add(before(d, f).scale(.9)).add(0, .75 - .1 * k, 0), on.add(0, 1.2, 0));
            // (Where the hole will have them they are one behind the other, as he sees them: round to the side of that, on Peter's side of her, as they come to it.)
            float line = Mth.clamp(3 * GripGeometry.shoved(a) - 2, 0, 1);
            return look(on.subtract(d.scale(3.5 - 1.5 * line)).subtract(before(d, f).scale(.9 + 2.1 * line)).add(0, .75 - .1 * k, 0), on.add(0, 1.2, 0));
        }
        float h = a - EndGeometry.HOLE_OPEN - HoleGeometry.INRUSH_FROM;
        if (h < ReckoningGeometry.GASPS - 3) {
            // Up under him: everything he let go comes back in past the lens, and he goes with it; and off from it all at once as what is left
            // of him is a hole, wider every tick.
            float k = Mth.clamp((a - EndGeometry.IMPLODES + 5) / (EndGeometry.HOLE_OPEN - EndGeometry.IMPLODES + 5F), 0, 1), opens = Mth.clamp((a - EndGeometry.HOLE_OPEN - 1) / 20, 0, 1);
            opens = 1 - (1 - opens) * (1 - opens) * (1 - opens);
            Vec3 core = LastCutClient.hole(), way = f.scale(.85).add(side.scale(.53));
            double far = Mth.lerp(opens, 6.6 - 1.2 * k * k, 13.5), low = Mth.lerp(opens, .5, .78);
            Vec3 eye = core.add(way.scale(far * Math.cos(low))).subtract(0, far * Math.sin(low), 0);
            // (Never under the ground, however low it hangs.)
            return look(eye.y < s.y + 1.2 ? new Vec3(eye.x, s.y + 1.2, eye.z) : eye, core.subtract(0, .04 * far, 0));
        }
        // Whoever sees it. (Claire's hands go to her mouth, and what she says is cut off by her going up out of the picture; the lens goes a little after her.)
        if (cast == Cast.NONE) return look(one.subtract(LastCutGeometry.facing(s, one, f).scale(2.3)).add(side.scale(.8)).add(0, .9, 0), one.add(0, 1.1, 0));
        Who sees = cast.claire() ? Who.CLAIRE : Who.PETER;
        Vec3 stood = sees == Who.CLAIRE ? ReckoningGeometry.claire(cast, cut.company().hold(), LastCutClient.hole(), ReckoningGeometry.GASPS) : ReckoningGeometry.peter(cast, cut.company().hold(), LastCutClient.hole(), ReckoningGeometry.GASPS);
        Vec3 in = ReckoningGeometry.across(cut.company().hold(), LastCutClient.hole()), right = in.cross(UP).normalize();
        float k = ease((h - ReckoningGeometry.GASPS + 3) / 26), goes = cast == Cast.BOTH ? ease((h - ReckoningGeometry.LIFT - 1) / 10) : 0;
        return look(stood.add(in.scale(2.0 - .55 * k + .5 * goes)).subtract(right.scale(.75 - .2 * k)).add(0, 1.36 - .25 * goes, 0), stood.add(0, 1.52 + .9 * goes, 0));
    }

    /** A shot whose subject sits above the middle of the picture, clear of the dialogue box under it. */
    static TempestCamera.Shot over(Vec3 from, Vec3 at) { return look(from, at.subtract(0, .19 * from.distanceTo(at), 0)); }

    /** A shot that keeps both {@code near} and {@code far} in the picture: looking {@code k} of the way round from one to the other. */
    static TempestCamera.Shot between(Vec3 from, Vec3 near, Vec3 far, double k) {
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

    /** The side of the scene the lens keeps to: the one Peter and Claire aren't on, so none is behind (or inside) them. */
    static Vec3 lensSide(LastCutPayload cut) {
        return cut.company().cast() == Cast.NONE ? cut.facing().cross(UP).normalize() : cut.company().to().reverse();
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
            // (Room enough is enough: past this the first one named is the better picture.)
            double room = 1.1;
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
     * them, the one hanging on by their fingers if there is one; from the hole's side, down on everyone; close on a face
     * with the hole behind, the wounded one limping from it; and side on again, whoever is dug in. Each is of someone else,
     * if there is anyone else.
     */
    private static TempestCamera.Shot player(int i, float k, Vec3 hole, float partial) {
        java.util.List<net.minecraft.world.entity.player.Player> all = LastCutClient.players();
        Entity one = all.isEmpty() ? Minecraft.getInstance().player : all.get(i % all.size());
        ArmPose[] first = switch (i % 4) { case 0 -> new ArmPose[]{ArmPose.END_CLING}; case 2 -> new ArmPose[]{ArmPose.END_LIMP, ArmPose.END_RESIST}; case 3 -> new ArmPose[]{ArmPose.END_DIG_IN, ArmPose.END_RESIST}; default -> new ArmPose[0]; };
        found:
        for (ArmPose way : first) for (Entity e : all) if (ClientArmPoseState.get(e.getId()) == way) { one = e; break found; }
        boolean flat = ClientArmPoseState.get(one.getId()) == ArmPose.END_CLING;
        Vec3 me = one.getPosition(partial), away = LastCutGeometry.facing(hole, me, new Vec3(0, 0, 1)), right = away.cross(UP).normalize();
        k = ease(k);
        switch (i % 4) {
            case 0, 3 -> {
                // Flat on the ground, their hands well out ahead of where they stood: from low, and a little ahead.
                if (flat) {
                    Vec3 from = clear(one, me, right.scale(2.1).add(away.scale(.25)), right.scale(-2.1).add(away.scale(.25)), right.scale(2.4).add(away.scale(2.2)), right.scale(-2.4).add(away.scale(2.2)));
                    return look(me.add(from.scale(1 - .15 * k)).add(0, .5, 0), me.add(away.scale(.1)).add(0, .7, 0));
                }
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
            default -> { return between(me.add(away.scale((flat ? 2.9 : 2.0) - .35 * k)).subtract(right.scale(.8)).add(0, flat ? .35 : .75, 0), me.add(away.scale(.3)).add(0, flat ? .5 : 1.25, 0), hole, .16); }
        }
    }

    /** Who the shout is to: whoever can stop time, or the middle of everyone with nobody who can. */
    private static Vec3 called(float partial) {
        Entity holder = LastCutClient.holder();
        if (holder != null) return holder.getPosition(partial);
        java.util.List<net.minecraft.world.entity.player.Player> all = LastCutClient.players();
        Vec3 sum = Vec3.ZERO;
        for (Entity e : all) sum = sum.add(e.getPosition(partial));
        return all.isEmpty() ? LastCutClient.hole() : sum.scale(1.0 / all.size());
    }

    /**
     * The shout, {@code u} ticks in, from {@code them}: on their face, turned to whoever can stop time; then the lens whips
     * round, by way of the hole and whoever is going into it, onto the one they shouted to.
     */
    private static TempestCamera.Shot shout(Vec3 them, Vec3 across, float u, float partial) {
        Vec3 to = called(partial), d = LastCutGeometry.facing(them, to, across), r = d.cross(UP).normalize();
        // Round on the side the hole is on.
        if (r.dot(across) > 0) r = r.reverse();
        Vec3 from = them.add(d.scale(2.5 - .3 * ease(u / 22))).add(r.scale(1.15)).add(0, 1.15, 0);
        TempestCamera.Shot face = over(from, them.add(0, 1.45, 0));
        float k = ease((u - 21) / 12);
        if (k <= 0) return face;
        // (And most of the way to them: from beside the one shouting they were a figure on the skyline.)
        Vec3 near = from.lerp(to.add(0, 1.3, 0), Math.max(0, 1 - 4.6 / Math.max(from.distanceTo(to), .1)));
        Vec3 here = from.lerp(near, k);
        TempestCamera.Shot far = look(near, to.add(0, .9, 0));
        return new TempestCamera.Shot(here, face.yaw() + Mth.wrapDegrees(far.yaw() - face.yaw()) * k, Mth.lerp(k, face.pitch(), far.pitch()) - 24 * Mth.sin(k * Mth.PI));
    }

    /**
     * Whoever can stop time trying to, {@code u} ticks in ({@link HaltGeometry}): from the hole's side as they come round to
     * it, their clock opening on the ground under them; from behind them, the hole over them and their power going up into
     * it; and low before them as the clock is torn up past the lens and they go down on their knees.
     */
    private static TempestCamera.Shot halted(LastCutPayload cut, float u, float partial) {
        Entity holder = LastCutClient.holder();
        Vec3 hole = LastCutClient.hole(), them = holder != null ? holder.getPosition(partial) : cut.land(), in = LastCutGeometry.facing(them, hole, cut.facing().reverse()), right = in.cross(UP).normalize();
        // From the side of the arm that isn't thrown out: the hand hid their face from the other.
        if (holder instanceof LivingEntity body && body.getMainArm() == net.minecraft.world.entity.HumanoidArm.LEFT) right = right.reverse();
        if (u < HaltGeometry.TEAR - 1) {
            float k = ease((u - 6) / (HaltGeometry.TEAR - 8));
            return look(them.add(in.scale(2.3 + 1.1 * k)).subtract(right.scale(1.9)).add(0, 1.4 + 1.3 * k, 0), them.add(0, 1.15 - .5 * k, 0));
        }
        if (u < HaltGeometry.BREAK) {
            float k = ease((u - HaltGeometry.TEAR) / (HaltGeometry.BREAK - HaltGeometry.TEAR));
            return between(them.subtract(in.scale(8.4 - 1.4 * k)).add(right.scale(1.4)).add(0, 2 - .4 * k, 0), them.add(0, .3, 0), hole, .38);
        }
        float k = ease((u - HaltGeometry.BREAK) / (HaltGeometry.TICKS - HaltGeometry.BREAK));
        return look(them.add(in.scale(3.5 - .9 * k)).subtract(right.scale(1.5)).add(0, .75, 0), them.add(0, 1.15 - .35 * k, 0));
    }

    /** They go first, {@code u} ticks after it has them off their feet: beside where they stood, and up after them into it. */
    private static TempestCamera.Shot swept(float u, Vec3 hole, float partial) {
        Entity e = LastCutClient.holder();
        Vec3 at = stood, now = e != null && !e.isSpectator() ? e.getPosition(partial) : seen == null ? hole : hole.lerp(seen, .15);
        Vec3 in = LastCutGeometry.facing(at, hole, new Vec3(0, 0, 1)), right = in.cross(UP).normalize();
        float k = ease(u / HoleGeometry.SWEEP_TICKS);
        return between(at.add(right.scale(4.3)).subtract(in.scale(2.2)).add(0, .6, 0), now.add(0, .9, 0), hole, .12 + .3 * k);
    }

    /**
     * The hole has Peter and Claire, {@code h} ticks in ({@link ReckoningGeometry}): his grip; her power going, and his; in
     * on their arms; the players; and, slowed, their hands parting and her going; his shout to whoever can stop time, and
     * their try; "NO!", and him after her.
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
            if (h < ReckoningGeometry.ONE_TRY) return shout(them, across, h - ReckoningGeometry.ONE_STOP, partial);
            if (h < ReckoningGeometry.ONE_TRY + HaltGeometry.TICKS) return tried(cut, h - ReckoningGeometry.ONE_TRY, core, partial);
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
        if (h >= ReckoningGeometry.STOP && h < ReckoningGeometry.TRY) return shout(them, across, h - ReckoningGeometry.STOP, partial);
        if (h >= ReckoningGeometry.TRY && h < ReckoningGeometry.GOES) return tried(cut, h - ReckoningGeometry.TRY, core, partial);
        // It has the last of her, with nobody left to stop it: from low behind him, as he turns back to her.
        if (h >= ReckoningGeometry.GOES && h < ReckoningGeometry.CRY) return between(them.subtract(across.scale(2)).subtract(right.scale(.9)).add(0, .5, 0), her, them.add(0, 1.6, 0), .38);
        if (h < ReckoningGeometry.CRY) {
            // Slowed still: past his shoulder, his hand out after her, and her going away from it into the dark.
            return between(them.subtract(across.scale(1.7)).subtract(right.scale(.75)).add(0, 1.35, 0), her, core, .3);
        }
        if (h < ReckoningGeometry.CHASE - 5) {
            // From where she went, onto his face: "NO!"
            // (off his left shoulder: his right hand is out after her, and hid his face from the other side).
            return over(them.add(across.scale(1.75)).subtract(right.scale(1.9)).add(0, 1.0, 0), them.add(0, 1.5, 0));
        }
        // Low behind him: she goes into its heart, and he runs, and leaps after her.
        return after(hold, them, core, across, right.reverse(), ease((h - ReckoningGeometry.LEAP) / ReckoningGeometry.FLIGHT));
    }

    /** What comes of the shout: the one who can stop time trying to; with nobody who can, the players, who can't get to them. */
    private static TempestCamera.Shot tried(LastCutPayload cut, float u, Vec3 core, float partial) {
        if (LastCutClient.holder() != null) return halted(cut, u, partial);
        int i = Math.min((int) (u / ReckoningGeometry.LOOK), 3);
        return player(3 - i, u / ReckoningGeometry.LOOK - i, core, partial);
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

    static TempestCamera.Shot look(Vec3 from, Vec3 at) {
        Vec3 look = at.subtract(from);
        return new TempestCamera.Shot(from, (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG),
                (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    static float ease(float k) { k = Mth.clamp(k, 0, 1); return k * k * (3 - 2 * k); }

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

    /**
     * The letterbox; in from black, a white flash as the blade bursts, a dip as the hole takes you, and out to black. Before the
     * dialogue box, which sits on the bottom bar: at the usual priority the bar covered every word of it (December 2026).
     */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void bars(RenderGuiEvent.Post event) {
        if (!playing()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float t = LastCutClient.t(partial), in = inside(partial);
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), bar = Math.round(h * .11F);
        // (How it would have ended has nobody's gold over them being set on their marks: the dark does it.)
        int lead = LastCutClient.cut().lead();
        float black = 1 - Mth.clamp((t + lead - (lead > 0 ? 6 : 0)) / (lead > 0 ? 9F : 6), 0, 1);
        if (in >= 0) {
            black = Math.max(black, 1 - Mth.clamp(in / 8, 0, 1));
            Minecraft mc = Minecraft.getInstance();
            if (endAt >= 0 && mc.level != null) black = Math.max(black, Mth.clamp(com.jayptucker.heroesevolved.client.FilmClock.since(endAt - 14, partial) / 14, 0, 1));
        }
        if (black > 0) g.fill(0, 0, w, h, Math.round(255 * black) << 24);
        float white = (t < BLAST ? 0 : Math.max(0, 1 - (t - BLAST) / 5)) * (com.jayptucker.heroesevolved.client.VisualComfort.reduceFlashing() ? .35F : .8F);
        // Him going off, in the ending that is undone (and the way back out of it).
        if (lead > 0 && t < BLINK_OUT) white = Math.max(white, UndoneFilm.flash(t + lead) * (com.jayptucker.heroesevolved.client.VisualComfort.reduceFlashing() ? .35F : 1));
        if (white > 0 && in < 0) g.fill(0, 0, w, h, Math.round(255 * white) << 24 | 0xFFF4E4);
        // All of him, gone into the one place: up in three ticks, and out of it slower, onto the hole. (His own light, not the sword's.)
        float gone = t - LastCutClient.cut().open(), his = Mth.clamp(gone < 1 ? 1 + (gone - 1) / 3 : 1 - (gone - 1) / 8, 0, 1);
        his *= his * (com.jayptucker.heroesevolved.client.VisualComfort.reduceFlashing() ? .3F : .85F);
        if (his > 0 && in < 0) g.fill(0, 0, w, h, Math.round(255 * his) << 24 | 0xE9DEFF);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
    }
}
