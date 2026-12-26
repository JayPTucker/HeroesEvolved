package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.intro.FilmSky;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.client.newworld.FeltFilm;
import com.jayptucker.heroesevolved.entity.client.Carried;
import com.jayptucker.heroesevolved.flare.StrikeGeometry;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.reborn.GirdersGeometry;
import com.jayptucker.heroesevolved.render.FlareSkyRenderer;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.town.PictureHouse;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.Stream;

import static com.jayptucker.heroesevolved.reborn.GirdersGeometry.*;

/**
 * "NO!" on the screen of whoever is in it: the lens, the red at the edges of the stopped moment, and where this player's own
 * head turns. Everyone in the shots is really there, moved by the server on {@link GirdersGeometry}'s beats; what falls is
 * {@code client/effects/setpiece/GirdersArt}'s. Every place here is in the picture house's own drawing (the street is at z less
 * than 0, Lily walks along x).
 *
 * <p>The sun is struck over everybody's head in it ({@code client/StrikeClient}), and where that is depends on the hour and on which way this
 * town's street runs. So the film has a sky of its own ({@link FilmSky}): once, as it begins, it finds the hour nearest the real
 * one and the place among them from which the sun can be seen over the roofs with their heads under it ({@link #find}).</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class GirdersFilm {
    private static @Nullable GirdersPayload told;
    private static @Nullable PictureHouse.Spot spot;
    private static @Nullable ClientLevel where;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return shaken(lens(t), t); }
        @Override public boolean there() { return here(); }
        // (All of the way at the end: the sun goes back to where the hour has it.)
        @Override public float black(float t) { return Math.max(1 - Mth.clamp(t / 8, 0, 1), Mth.clamp((t - (END - 8)) / 6, 0, 1)); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) {
            if (at == SLOW) MomentFilm.play(ModSounds.TIME_SLOW_START.get(), .9F, .8F);
            // (Two hearts' worth of beats while nothing else makes a sound.)
            if (at > SLOW + 6 && at < BACK - 6 && (at - SLOW) % 24 == 8) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, .8F, .7F);
            if (at == BACK - 2) MomentFilm.play(ModSounds.TIME_SLOW_END.get(), 1, 1.1F);
        }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return GirdersFilm.looks(who, t); }
        @Override public float quick(Player who, int t) { return t < 2 || t == FACES || t == SLOW || runs(who, t) ? 1 : t >= BANG && t < QUAKE ? .22F : .35F; }
        @Override public @Nullable Vec3 placed(Player who) {
            int i = told == null || spot == null ? -1 : told.people().indexOf(who.getId());
            if (i < 0) return null;
            Vec3 in = GirdersGeometry.mark(theOne(who) ? 0 : i + 1);
            return at(in.x, in.y, in.z);
        }
        // (The run takes the runner from their mark, on whatever feet they have.)
        @Override public @Nullable Vec3 stands(Player who, int t) { return theOne(who) && t >= RUN ? null : FilmBodies.spot(who); }
    };

    private GirdersFilm() {}

    /** The server's word ({@link GirdersPayload}), for this film and the one after it. */
    public static void told(GirdersPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (p.film() != GirdersPayload.LEAVING) LeavingFilm.stop();
        if (p.film() == GirdersPayload.BEAM && mc.level != null) BeamFilm.begin(p, mc.level); else BeamFilm.stop();
        if (p.film() == GirdersPayload.GLASS && mc.level != null) ColdFilm.begin(p, mc.level); else ColdFilm.stop();
        if (p.film() == GirdersPayload.HALL && mc.level != null) HallFilm.begin(p, mc.level); else HallFilm.stop();
        if (p.film() == GirdersPayload.DOOR && mc.level != null) DoorFilm.begin(p, mc.level); else DoorFilm.stop();
        if (p.film() == GirdersPayload.FELT && mc.level != null) FeltFilm.begin(p, mc.level); else FeltFilm.stop();
        if (p.film() == GirdersPayload.REUNION && mc.level != null) ReunionFilm.begin(p, mc.level); else ReunionFilm.stop();
        if (p.film() == GirdersPayload.SUPPER && mc.level != null) SupperFilm.begin(p, mc.level); else SupperFilm.stop();
        if (p.film() != GirdersPayload.GIRDERS || mc.level == null) {
            MomentFilm.stop(REEL);
            told = null;
            where = null;
            if (p.film() == GirdersPayload.LEAVING && mc.level != null) LeavingFilm.begin(p, mc.level);
            return;
        }
        told = p;
        spot = p.spot();
        where = mc.level;
        up = null;
        faced = Float.NaN;
        if (!p.watch()) return;
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }

    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }

    /** What is falling, for the drawing of it: whether this player watches the film or stands in the street. Null with nothing. */
    public static @Nullable PictureHouse.Spot falling(float partial) {
        if (told == null || !here()) return null;
        float t = clock(partial);
        if (t > END + 40) { told = null; return null; }
        return t < ROPE - 1 ? null : spot;
    }
    /** Ticks into it by the level's own clock. */
    public static float clock(float partial) { return told == null || where == null ? -1 : com.jayptucker.heroesevolved.client.FilmClock.since(told.start(), Minecraft.getInstance().isPaused() ? 0 : partial); }

    /** Ticks into the film on this screen, or -1. */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }

    /**
     * Lily, in the arms of whoever got to her: from when they are drawn reaching her, whenever that is on this screen, to when they
     * set her down on the other side.
     */
    public static @Nullable Carried.Hold carries(StoryActorEntity actor, float partial) {
        if (told == null || spot == null || actor.getId() != told.lily() || told.people().isEmpty() || !here()) return null;
        float t = clock(partial);
        if (t < RUN || t > OUT || !(where.getEntity(told.people().getLast()) instanceof LivingEntity runner)) return null;
        Vec3 way = at(UNDER.x, UNDER.y, UNDER.z).subtract(at(from().x, from().y, from().z)), at = runner.getPosition(partial).subtract(at(from().x, from().y, from().z));
        double gone = at.dot(way.normalize()), left = way.length() - gone;
        return Carried.by(runner, k((float) -left, -REACHES, -HAS) * (1 - k(t, OUT - 8, OUT)), partial);
    }

    /**
     * Whoever has her in their arms has nothing else in them, and nobody covers their eyes with what they were carrying: from the
     * cut to their faces until the cut to the two of them set down. Null for anybody else.
     */
    static @Nullable net.minecraft.world.item.ItemStack holds(LivingEntity who) {
        if (told == null || !told.people().contains(who.getId()) || !here()) return null;
        float t = clock(0);
        return t >= FACES && t <= OUT + 7 ? net.minecraft.world.item.ItemStack.EMPTY : null;
    }

    // ------------------------------------------------------------------ the lens

    private static Vec3 at(double x, double y, double z) { return spot.at(x, y, z); }
    private static Vec3[] shot(Vec3 from, Vec3 to) { return new Vec3[] {from, to}; }
    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    private static @Nullable Vec3[] lens(float t) {
        if (spot == null || told == null) return null;
        if (t < SKY) {
            // Beside her as she walks, the way she is going behind her back; and the bang, half way through a word.
            Vec3 her = lily(t);
            float in = k(t, 0, SKY);
            return shot(at(her.x - 1.3 + .7 * in, 2.35, -3.9 + .9 * in), at(her.x - 1.75 + .5 * in, 2.3, 2.3));
        }
        if (t < GOD) {
            // Down among them, with the sky over their heads; in on the sun as it is struck; and out again before what comes out of it.
            Up at = up();
            Vec3 on = at.to.subtract(at.from).normalize(), sun = sun(), under = sun.add(0, -.05, 0).normalize();
            return shot(at.from, at.from.add(on.lerp(under, close(t)).normalize().scale(20)));
        }
        if (t < QUAKE) return hers(t);
        if (t < ROPE - 2) {
            // The whole street of it, the ground going from under everybody; and up to what hangs over them.
            float in = k(t, ROPE - 17, ROPE - 3);
            return shot(at(4.9 + .5 * in, 1.75, -6.2), at(5.7 + 1.8 * in, 2.9 + 5.3 * in, 2.2));
        }
        if (t < LOOK - 2) {
            // The rope, up by the wheel.
            float jolt = (float) Math.exp(-Math.max(0, t - ROPE) / 5) * Mth.sin(t * 2.6F) * .06F;
            return shot(at(4.9, 8.7 + jolt, -3.4), at(8.4, 10.9 - drop(t) * .6 + jolt, 2));
        }
        if (t < FACES) {
            // From under the load, down on everyone looking up at it.
            float in = k(t, LOOK - 2, FACES);
            return shot(at(10.7 - .4 * in, 7.6 - .5 * in, -.9), at(4.9, 1.6, 2.2));
        }
        if (t < SLOW) return faces(t);
        if (t < RUN) {
            // On the ground behind her: her, the iron over her, and them past her, too far off.
            float in = k(t, SLOW, RUN);
            return shot(at(11.7 - .35 * in, 1.5, .35 + .25 * in), at(7.5, 3.95, 2.35));
        }
        if (t < HELD) {
            // Across the street from her, with them all the way to her.
            Vec3 r = runner(t, from());
            return shot(at(r.x * .78 + 1.9, 1.95, -4.1), at(r.x + .35, 2.05, 2.4));
        }
        if (t < OUT + 7) {
            // Ahead of the two of them, going back as fast as they come: her in their arms, and the iron hung over where she was.
            Vec3 r = runner(t, from());
            // (From the side her face is turned to, and further off as she is set down.)
            float in = k(t, HELD, OUT - 8), off = k(t, OUT - 9, OUT + 2);
            return shot(at(r.x + 2.75 + 1.3 * off, 2.2 + .15 * off, r.z - 1.15 + .2 * in - 1.5 * off), at(r.x + .1, 2.2 - .1 * off, r.z - .05));
        }
        if (t < CLEAR - 12) {
            float shake = t < IRON ? 0 : (float) Math.exp(-(t - IRON) / 6) * .22F;
            return shot(at(17.1, 2.5 + shake * Mth.sin(t * 3.1F), -5.7 + shake * Mth.cos(t * 2.3F)), at(10.6, 2.7, 1.9));
        }
        if (t < SEEN || !comes()) {
            // The two of them, and her finding out that she is one of them.
            // (Between the scaffold's two posts, or one of them stands before whoever is on that side.)
            float in = k(t, CLEAR - 12, SEEN);
            return shot(at(14.65 + .15 * in, 2.4, -1.35 + .3 * in), at(15.05 + .15 * in, 2.42, 2.6));
        }
        if (t < JOINS) {
            // From across the street, on his door as it flies open; and with him down the footpath, past the rest of them and the iron.
            // (He is drawn a couple of ticks behind where the server has him.)
            Vec3 him = GirdersGeometry.peter(t - 2.5F);
            return shot(at(6.6, 2.35, -7.4), at(him.x, 2.05, Math.min(him.z, 1.4)));
        }
        // From the other end of the footpath, the whole street behind him as he comes; and round to the three of them.
        double in = k(t, JOINS + 8, HERE + 4), way = Math.toRadians(8 + 11 * in), x = 19.7 - .5 * in, z = -.4;
        return shot(at(x, 2.5, z), at(x - 5 * Math.cos(way), 2.36, z + 5 * Math.sin(way)));
    }

    /** How far in on the sun the lens has gone, 0 among them to 1. */
    private static float close(float t) { return k(t, SKY + 12, STRUCK + 3) * (1 - .3F * k(t, STRUCK + 14, GOD)); }

    /** Whether anybody has come running: a world whose Peter never came through has nobody to. */
    private static boolean comes() { return !where.getEntitiesOfClass(StoryActorEntity.class, net.minecraft.world.phys.AABB.ofSize(at(5, 2, PETER_AT.z), 48, 10, 48), a -> a.role() == StoryActorEntity.Role.PETER_OLD).isEmpty(); }

    // ------------------------------------------------------------------ the sky

    /** Where the lens goes to look up with them: the hour, the place and what it looks at (in the world), and how wide it is. */
    private record Up(int hour, Vec3 from, Vec3 to, float wide) {}
    private static @Nullable Up up;
    private static boolean sky;
    /** The hours the sun is anywhere to be found at. */
    private static final int EARLY = 1500, LATE = 10_500;
    /** How high the sun would stand if it could be had anywhere: over the roofs, with room for their heads under it. */
    private static final double BEST = 34;

    private static Up up() {
        if (up == null) up = find();
        return up;
    }

    /** The best there is of every hour and every place among them; from the middle of the street, straight at it, in a street with no good one. */
    private static Up find() {
        int real = (int) Math.floorMod(where.getDayTime(), 24_000L);
        Vec3[] heads = new Vec3[told.people().size() + 1];
        heads[0] = at(UNDER.x, 2.5, UNDER.z);
        for (int i = 1; i < heads.length; i++) { Vec3 m = mark(i - 1); heads[i] = at(m.x, 2.6, m.z); }
        Up best = null;
        double most = -1000;
        long began = System.nanoTime();
        for (int hour = EARLY; hour <= LATE; hour += 250) {
            Vec3 sun = FlareSkyRenderer.sunAt(hour), flat = new Vec3(sun.x, 0, sun.z).normalize(), side = new Vec3(-flat.z, 0, flat.x);
            double high = Math.toDegrees(Math.asin(Mth.clamp(sun.y, -1, 1)));
            if (high < 20 || high > 64) continue;
            double hourly = -Math.abs(high - BEST) * .035 - Math.abs(hour - real) / 9000.0;
            for (double x : new double[] {2.6, 5.4, 8.5}) for (double back : new double[] {2.6, 3.6, 5, 7, 9.5}) for (double across : new double[] {-2.4, -1.2, 0, 1.2, 2.4}) for (double from : new double[] {1.35, 1.9}) {
                Vec3 eye = at(x, 1 + from, 2.2).add(flat.scale(-back)).add(side.scale(across));
                if (!open(eye) || !clear(eye, eye.add(sun.scale(90)))) continue;
                double score = hourly - Math.abs(across) * .04;
                // Room round it for what comes out of it, and for what goes in.
                for (Vec3 off : new Vec3[] {side.scale(.08), side.scale(-.08), new Vec3(0, .08, 0), new Vec3(0, -.08, 0), side.scale(.07).add(0, .07, 0), side.scale(-.07).add(0, .07, 0), side.scale(.07).add(0, -.07, 0), side.scale(-.07).add(0, -.07, 0)}) if (!clear(eye, eye.add(sun.add(off).normalize().scale(90)))) score -= .9;
                for (Vec3 off : new Vec3[] {side.scale(.17), side.scale(-.17), new Vec3(0, .2, 0)}) if (!clear(eye, eye.add(sun.add(off).normalize().scale(90)))) score -= .6;
                for (Vec3 off : new Vec3[] {side.scale(.32), side.scale(-.32), new Vec3(0, .4, 0)}) if (!clear(eye, eye.add(sun.add(off).normalize().scale(90)))) score -= .25;
                double low = 90;
                for (int i = 0; i < heads.length; i++) {
                    Vec3 to = heads[i].subtract(eye);
                    double far = to.length(), over = to.normalize().dot(side), on = to.dot(flat);
                    if (far < 1.1) { score -= .8; continue; }
                    if (on < .8 || Math.abs(over) > .5 || !clear(eye, heads[i])) continue;
                    // (Whoever stands right before it is not to be all there is.)
                    score += (i == 0 ? .8 : .55) * Math.min(1, 4.5 / far) - (far < 2 ? .35 : 0) - (Math.abs(over) < .1 && far < 3 ? .2 : 0);
                    low = Math.min(low, Math.toDegrees(Math.atan2(to.y - .1, to.horizontalDistance())));
                }
                if (low > 80) score -= 1.2;
                if (score <= most) continue;
                most = score;
                low = Math.max(-6, Math.min(low, high - 26));
                double top = high + 13, bottom = low - 7, look = Math.toRadians((top + bottom) / 2);
                // (The bars are over a fifth of the picture.)
                best = new Up(hour, eye, eye.add(flat.scale(20 * Math.cos(look))).add(0, 20 * Math.sin(look), 0), (float) Mth.clamp((top - bottom) / .78, 46, 84));
            }
        }
        if (best == null) {
            Vec3 sun = FlareSkyRenderer.sunAt(real), eye = at(3.4, 2.6, -4);
            best = new Up(Mth.clamp(real, 3000, 9000), eye, eye.add(sun.scale(20)), 74);
        }
        HeroesEvolved.LOGGER.info("The day the sun is struck: seen at {} (it is {}), from {} looking {}, {} wide ({}, in {} ms)", best.hour, real, best.from, best.to.subtract(best.from).normalize(), Math.round(best.wide), Math.round(most * 100) / 100.0, (System.nanoTime() - began) / 1_000_000);
        return best;
    }
    /** Nothing at all is in the way from {@code a} to {@code b}. */
    private static boolean clear(Vec3 a, Vec3 b) { return where.clip(new ClipContext(a, b, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.MISS; }
    /** There is room for a lens at {@code at}. */
    private static boolean open(Vec3 at) { return where.noCollision(net.minecraft.world.phys.AABB.ofSize(at, .5, .5, .5)); }

    /** Every frame, after the server's words are read and before anything is drawn: it is the film's own hour, dry, until it is over here. */
    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) {
        if (t(event.getPartialTick().getGameTimeDeltaPartialTick(false)) >= 0 && spot != null) {
            int hour = up().hour;
            if (!sky) {
                sky = true;
                FilmSky.begin();
                // No cloud is to drift before the sun just then.
                Vec3 eye = up().from, way = FlareSkyRenderer.sunAt(hour);
                com.jayptucker.heroesevolved.client.sky.ClientCloudHoles.local(eye.add(way.scale(20)), eye.add(way.scale(900)), 40, 60, 1, END + 40, false);
            }
            FilmSky.hour(hour);
        } else if (sky) { sky = false; FilmSky.end(); }
    }

    /** Which way the sun is, on this screen. */
    private static Vec3 sun() { return FlareSkyRenderer.sunAt(where.getDayTime()); }

    /** Her face with the light on it: from wherever there is room in front of it. */
    private static @Nullable Vec3[] hers(float t) {
        Entity her = where.getEntity(told.lily());
        Vec3 eye = her == null ? at(UNDER.x, 2.5, UNDER.z) : her.getEyePosition(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true)), sun = sun(), flat = new Vec3(sun.x, 0, sun.z).normalize();
        double off = 1.75 - .25 * k(t, GOD, QUAKE);
        for (float turn : new float[] {28, -28, 10, -10, 48, -48, 70, -70}) {
            Vec3 from = eye.add(flat.yRot(turn * Mth.DEG_TO_RAD).scale(off)).add(0, -.12, 0);
            if (open(from) && clear(eye, from)) return shot(from, eye.add(0, -.07, 0));
        }
        return shot(eye.add(flat.scale(off)), eye);
    }

    /** The bang, and the ground going: every lens there is of it is held by somebody who feels it too. */
    private static @Nullable Vec3[] shaken(@Nullable Vec3[] shot, float t) {
        float hard = (t < BANG ? 0 : .055F * (float) Math.exp(-(t - BANG) / 5)) + (t < STRUCK ? 0 : .02F * (float) Math.exp(-(t - STRUCK) / 7)) + .085F * StrikeGeometry.shakes(t - BANG);
        hard *= VisualComfort.shakeScale();
        if (shot == null || hard < .001F) return shot;
        // As far off as it looks, so that near and far are shaken alike.
        double far = shot[0].distanceTo(shot[1]);
        Vec3 by = new Vec3(Mth.sin(t * 2.9F) + .6F * Mth.sin(t * 4.7F + 1), Mth.cos(t * 3.4F) + .6F * Mth.sin(t * 5.3F + 2), Mth.sin(t * 2.5F + 3) + .6F * Mth.cos(t * 4.1F)).scale(hard);
        return new Vec3[] {shot[0].add(by.scale(.6)), shot[1].add(by.scale(.6)).add(new Vec3(by.z, by.x, by.y).scale(far * .35))};
    }

    /**
     * Which way she looks up is where the sun is on this screen, and the server doesn't know: her head is turned here, whoever is looking.
     * (Close to, not so far back: a head thrown right back is all chin.)
     */
    @SubscribeEvent public static void her(ClientTickEvent.Post event) {
        if (told == null || !here() || Minecraft.getInstance().isPaused()) return;
        float t = clock(0);
        if (t < BANG + 5 || t >= QUAKE || !(where.getEntity(told.lily()) instanceof StoryActorEntity her)) { faced = Float.NaN; return; }
        Vec3 sun = sun();
        float yaw = (float) (Mth.atan2(-sun.x, sun.z) * Mth.RAD_TO_DEG), pitch = -(float) Math.toDegrees(Math.asin(Mth.clamp(sun.y, -1, 1)));
        pitch = Mth.lerp(k(t, GOD - 8, GOD), Math.max(pitch, -40), -15);
        if (Float.isNaN(faced)) { faced = her.yHeadRotO; nods = her.xRotO; }
        faced = Mth.rotLerp(.3F, faced, yaw);
        nods = Mth.lerp(.3F, nods, pitch);
        her.yHeadRot = faced;
        her.yBodyRot = Mth.rotLerp(.2F, her.yBodyRotO, yaw);
        her.setXRot(nods);
    }
    private static float faced = Float.NaN, nods;

    /** Where the runner stood, in the drawing: their own mark. */
    private static Vec3 from() { return GirdersGeometry.mark(0); }

    /** Whose faces it goes along: the nearest few, and the runner. */
    private static List<Integer> seen() {
        List<Integer> all = told.people();
        return all.size() < 5 ? all : Stream.concat(all.stream().limit(3), Stream.of(all.getLast())).toList();
    }
    /** Along their faces, one after another, and it stops on the last: the one who will run. */
    private static @Nullable Vec3[] faces(float t) {
        int n = seen().size();
        Vec3 ahead = at(1, 0, 0).subtract(at(0, 0, 0)), side = at(0, 0, 1).subtract(at(0, 0, 0));
        float gone = n < 2 ? 0 : Mth.clamp((t - FACES) / (GOES - 7 - FACES), 0, 1) * (n - 1);
        int i = Math.min((int) gone, n - 1);
        float over = k(gone - i, .45F, 1);
        Vec3 a = face(i), b = face(Math.min(i + 1, n - 1));
        if (a == null) a = b;
        if (b == null) b = a;
        if (a == null) return shot(at(5.2, 2.6, 2.4), at(3.5, 2.6, 2.4));
        Vec3 face = a.lerp(b, over);
        double off = 1.55 - .1 * k(t, FACES, GOES) - .42 * k(t, NO - 1, NO + 3);
        return shot(face.add(ahead.scale(off)).add(side.scale(-.28)).add(0, -.16, 0), face.add(0, -.04, 0));
    }
    private static @Nullable Vec3 face(int i) {
        Entity e = where.getEntity(seen().get(i));
        return e == null ? null : e.getEyePosition(Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
    }

    /** How wide the lens is, whatever anyone's own field of view. */
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        event.setFOV(t < SKY ? 58 : t < GOD ? Mth.lerp(close(t), up().wide, 34) : t < QUAKE ? 40 : t < ROPE - 2 ? 70 : t < LOOK - 2 ? 46 : t < FACES ? 64 : t < SLOW ? 50 - 6 * k(t, NO - 1, NO + 3) : t < RUN ? 74 : t < OUT + 7 ? 60 : t < CLEAR - 12 ? 64 : t < SEEN || !comes() ? 46 : t < JOINS ? 42 : 52);
    }

    // ------------------------------------------------------------------ what they look at

    /** Whether {@code who} is the runner. */
    private static boolean theOne(Player who) { return told != null && !told.people().isEmpty() && told.people().getLast() == who.getId(); }
    private static boolean runs(Player who, int t) { return t >= RUN && t < OUT + 2 && theOne(who); }

    /** Her, and the sky from the bang until the ground shakes, and the iron from when the rope goes; the runner looks back at her before the rest do, and then where they run. */
    private static @Nullable Vec3 looks(Player who, int t) {
        if (told == null || spot == null) return null;
        if (runs(who, t)) return who.getEyePosition().add(at(1, 0, 0).subtract(at(0, 0, 0)));
        if (t >= BANG + 6 && t < QUAKE + 3) return who.getEyePosition().add(sun().scale(40));
        // (On their own feet and not much else.)
        if (t >= QUAKE + 3 && t < ROPE + 5) return at(UNDER.x, 1.4, UNDER.z);
        if (t >= COMES + 4) return at(GirdersGeometry.peter(t).x, 2.6, GirdersGeometry.peter(t).z);
        // (Along their faces they look up at something lower: from level with them, a head thrown right back is all chin.)
        Vec3 to = t >= ROPE + 5 && t < (theOne(who) ? NO - 4 : IRON + 10) ? LOAD.add(0, -drop(t) - (t >= FACES && t < SLOW ? 5.2 : 0), 0) : (t < grab(from()) ? lily(t) : carried(t, from())).add(reels(t)).add(0, 1.5, 0);
        return at(to.x, to.y, to.z);
    }

    // ------------------------------------------------------------------ red at the edges

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void edges(RenderGuiEvent.Post event) {
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (t < SLOW || t > BACK + 5) return;
        float in = k(t, SLOW, SLOW + 9) * (1 - k(t, BACK - 1, BACK + 5)), beat = .86F + .14F * Mth.sin((t - SLOW) * Mth.TWO_PI / 24);
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), a = Math.round(150 * in * beat);
        if (a <= 2) return;
        // The whole picture a little red, and more of it toward every edge.
        g.fill(0, 0, w, h, Math.round(26 * in) << 24 | 0x8A0F08);
        int deep = h / 3, red = 0xB01408, steps = 24;
        g.fillGradient(0, 0, w, deep, a << 24 | red, red);
        g.fillGradient(0, h - deep, w, h, red, a << 24 | red);
        int wide = w / 4;
        for (int i = 0; i < steps; i++) {
            float near = 1 - (i + .5F) / steps;
            int c = Math.round(a * near * near) << 24 | red, x = wide * i / steps, x1 = wide * (i + 1) / steps;
            g.fill(x, 0, x1, h, c);
            g.fill(w - x1, 0, w - x, h, c);
        }
    }

    /** No names over anybody's head while it plays. */
    @SubscribeEvent public static void nameTag(RenderNameTagEvent event) { if (playing() || LeavingFilm.playing() || BeamFilm.playing() || ColdFilm.playing() || HallFilm.playing() || DoorFilm.playing() || ReunionFilm.playing() || SupperFilm.playing() || NightFilm.playing()) event.setCanRender(TriState.FALSE); }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { told = null; where = null; LeavingFilm.stop(); BeamFilm.stop(); ColdFilm.stop(); HallFilm.stop(); DoorFilm.stop(); ReunionFilm.stop(); SupperFilm.stop(); NightFilm.stop(); }

    /** For previews: a frame of it as the lens would have it. */
    static @Nullable TempestCamera.Shot frame(float t) { return REEL.shot(t); }
}
