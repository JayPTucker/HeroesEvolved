package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.entity.client.Carried;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.reborn.GirdersGeometry;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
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
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class GirdersFilm {
    private static @Nullable GirdersPayload told;
    private static @Nullable PictureHouse.Spot spot;
    private static @Nullable ClientLevel where;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) { return Math.max(1 - Mth.clamp(t / 8, 0, 1), Mth.clamp((t - (END - 6)) / 6, 0, 1) * .85F); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) {
            if (at == SLOW) MomentFilm.play(ModSounds.TIME_SLOW_START.get(), .9F, .8F);
            // (Two hearts' worth of beats while nothing else makes a sound.)
            if (at > SLOW + 6 && at < BACK - 6 && (at - SLOW) % 24 == 8) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, .8F, .7F);
            if (at == BACK - 2) MomentFilm.play(ModSounds.TIME_SLOW_END.get(), 1, 1.1F);
        }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return GirdersFilm.looks(who, t); }
        @Override public float quick(Player who, int t) { return t < 2 || t == FACES || t == SLOW || runs(who, t) ? 1 : .35F; }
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
        if (t < ROPE - 2) {
            // Beside her as she walks, the way she is going behind her back.
            Vec3 her = lily(t);
            float in = k(t, 0, ROPE);
            return shot(at(her.x - 1.3 + .7 * in, 2.35, -3.9 + .9 * in), at(her.x - 1.75 + .5 * in, 2.3, 2.3));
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
        float in = k(t, CLEAR - 12, END);
        return shot(at(12.6 + .5 * in, 2.35, -1.9 + .6 * in), at(15.3, 2.45, 2.5));
    }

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
        event.setFOV(t < ROPE - 2 ? 58 : t < LOOK - 2 ? 46 : t < FACES ? 64 : t < SLOW ? 50 - 6 * k(t, NO - 1, NO + 3) : t < RUN ? 74 : t < OUT + 7 ? 60 : t < CLEAR - 12 ? 64 : 48);
    }

    // ------------------------------------------------------------------ what they look at

    /** Whether {@code who} is the runner. */
    private static boolean theOne(Player who) { return told != null && !told.people().isEmpty() && told.people().getLast() == who.getId(); }
    private static boolean runs(Player who, int t) { return t >= RUN && t < OUT + 2 && theOne(who); }

    /** Her, and the iron from when the rope goes; the runner looks back at her before the rest do, and then where they run. */
    private static @Nullable Vec3 looks(Player who, int t) {
        if (told == null || spot == null) return null;
        if (runs(who, t)) return who.getEyePosition().add(at(1, 0, 0).subtract(at(0, 0, 0)));
        // (Along their faces they look up at something lower: from level with them, a head thrown right back is all chin.)
        Vec3 to = t >= ROPE + 5 && t < (theOne(who) ? NO - 4 : IRON + 10) ? LOAD.add(0, -drop(t) - (t >= FACES && t < SLOW ? 5.2 : 0), 0) : (t < grab(from()) ? lily(t) : carried(t, from())).add(0, 1.5, 0);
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
    @SubscribeEvent public static void nameTag(RenderNameTagEvent event) { if (playing() || LeavingFilm.playing() || BeamFilm.playing() || ColdFilm.playing() || HallFilm.playing() || DoorFilm.playing()) event.setCanRender(TriState.FALSE); }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { told = null; where = null; LeavingFilm.stop(); BeamFilm.stop(); ColdFilm.stop(); HallFilm.stop(); DoorFilm.stop(); }

    /** For previews: a frame of it as the lens would have it. */
    static @Nullable TempestCamera.Shot frame(float t) { return REEL.shot(t); }
}
