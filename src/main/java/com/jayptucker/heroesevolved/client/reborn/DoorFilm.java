package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.GroundLetters;
import com.jayptucker.heroesevolved.client.effects.RedshiftView;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.entity.client.Carried;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.reborn.TowerGeometry;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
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
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.reborn.TowerGeometry.*;

/**
 * The iron door at the top of Noonday's tower, on the screen of everybody who got to it ({@code reborn/IronDoor}): the lens, this
 * player's own head, Lily in the runner's arms ({@link #carries}), the white, the dark after it, and the next chapter's title on the
 * wall over the door. The red is the runner's own light ({@code client/effects/RedshiftView}, on {@link #red}'s clock); the door as it moves, the
 * reactor's light, the curtains and what the iron holds in are {@code client/effects/setpiece/TowerArt}'s. Every place is in
 * Noonday's own drawing, on {@link TowerGeometry}'s beats.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class DoorFilm {
    /** What the letters say: {@code tools/generate-volume-title.py}. */
    private static final ResourceLocation TITLE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effect/chapter_two.png");

    private static @Nullable GirdersPayload told;
    private static @Nullable Site site;
    private static @Nullable ClientLevel where;
    /** Where the lens may stand to see the whole tower shake, in the drawing: the open side of the balcony, and over whatever has grown there. */
    private static final double[][] STANDS = {{-10, 44, 38}, {-10, 44, 71}, {-9, 51, 38}, {-9, 51, 71}, {-7, 60, 40}};
    private static double[] stand = STANDS[0];
    /** Where it may stand straight in front of the door at the end, off the balcony: what is there is air, but for whatever has grown into it. */
    private static final double[] FRONTS = {4.2, 5.6, 7};
    private static double front = FRONTS[0];

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return DOOR_END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) { return Math.max(1 - Mth.clamp(t / 10, 0, 1), Mth.clamp((t - (DOOR_END - 26)) / 22, 0, 1)); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { sounds(at); }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return DoorFilm.looks(who, t); }
        @Override public float quick(Player who, int t) { return t < 2 ? 1 : .2F; }
        @Override public @Nullable Vec3 stands(Player who, int t) {
            int part = told == null || site == null ? -1 : told.people().indexOf(who.getId());
            return part < 0 ? null : at(mark(part, t));
        }
    };

    private DoorFilm() {}

    static void begin(GirdersPayload p, ClientLevel level) {
        told = p;
        site = TowerGeometry.site(p.origin(), p.turn());
        where = level;
        // (As far as the balcony's own air: the tower itself is what it looks at.)
        stand = STANDS[Stand.clear(level, java.util.Arrays.stream(STANDS)
                .map(s -> new Vec3[] {far(s, 0), far(s, 1), site.point(5, 36, 54.5), site.point(5, 44, 50), site.point(5, 44, 59)}).toList())];
        front = FRONTS[Stand.clear(level, java.util.Arrays.stream(FRONTS)
                .mapToObj(x -> new Vec3[] {site.point(x, LOW, 54.5), at(new Vec3(x, TITLE_AT.y, 54.5)), site.point(12.5, 35.2, 54.5), site.point(12.5, 40.5, 50.4), site.point(12.5, 40.5, 58.6)}).toList())];
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    static void stop() { MomentFilm.stop(REEL); told = null; site = null; where = null; }

    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }
    /** Ticks into it by the level's own clock, whether or not this screen still shows it; -1 with none. */
    public static float clock(float partial) { return told == null || where == null ? -1 : where.getGameTime() + (Minecraft.getInstance().isPaused() ? 0 : partial) - told.start(); }
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }
    /** Where it plays, while there is one. */
    public static @Nullable Site site() { return here() ? site : null; }
    /** Who plays {@code part} ({@link TowerGeometry#RUNS_IN}, {@code SHIELDS} or {@code LENDS}), or null: nobody, or nobody in sight. */
    public static @Nullable Entity person(int part) { return told == null || !here() || part >= told.people().size() || told.people().get(part) < 0 ? null : where.getEntity(told.people().get(part)); }
    /** The runner runs by a light of their own. */
    public static boolean lit() { return told != null && told.light(); }

    /** Ticks since the runner threw their light out over all of it, while it holds; -1 with none (or a runner who has none). */
    public static float red(float partial) {
        if (!lit()) return -1;
        float t = t(partial);
        return t >= SLOW && t < SHUT ? t - SLOW : -1;
    }
    /** How far {@code actor} is only a shape against the light, 0 to 1: Lily, behind the window, at the end. */
    public static float shadow(StoryActorEntity actor, float partial) {
        if (told == null || actor.getId() != told.lily() || !here()) return 0;
        return k(t(partial), SHADOW - 7, SHADOW - 5) * .97F;
    }

    /** Lily, out of the glass and into the arms of whoever got her out: on her feet, just, and leaning on them with all she has. */
    public static @Nullable Carried.Hold carries(StoryActorEntity actor, float partial) {
        if (told == null || actor.getId() != told.lily() || !here()) return null;
        float t = clock(partial);
        if (t < CAUGHT - 10 || t > RUNS + 3 || !(person(RUNS_IN) instanceof LivingEntity runner)) return null;
        return Carried.by(runner, .55F * k(t, CAUGHT - 10, CAUGHT + 3) * (1 - k(t, RUNS - 6, RUNS + 3)), partial);
    }

    /** What {@code who} is holding in it: nothing; and whoever ran, from when they catch it, her scarf. Null for somebody who isn't in it. */
    static @Nullable net.minecraft.world.item.ItemStack holds(LivingEntity who, boolean main) {
        if (told == null || !here() || !told.people().contains(who.getId())) return null;
        float t = clock(0);
        if (t < 0 || t > DOOR_END + 4) return null;
        return main && t >= CATCHES && who.getId() == told.people().get(RUNS_IN) ? FilmHands.SCARF : net.minecraft.world.item.ItemStack.EMPTY;
    }

    // ------------------------------------------------------------------ the lens

    private static Vec3 at(Vec3 in) { return site.point(in.x, in.y, in.z); }
    private static Vec3[] shot(double x, double y, double z, double tx, double ty, double tz) { return new Vec3[] {site.point(x, y, z), site.point(tx, ty, tz)}; }
    private static Vec3 far(double[] s, float in) { return site.point(s[0] - 2 * in, s[1] + in, s[2] + (s[2] < 54 ? -in : in)); }
    /** How high it is while it looks straight at the door, and half of how much of the wall it sees from top to bottom (the black bars and all): the title is over the top of that until it goes up. */
    private static final double LOW = 35.15, SEES_UP = 4;
    private static float k(float t, float from, float to) { return smooth(t, from, to); }
    /** Where the runner is in the drawing, as they are drawn (or, out of sight, where they should be). */
    private static Vec3 runner(float t) { return mark(RUNS_IN, t); }
    /** Where whoever plays {@code part} is at {@code t} (the run and the sun may be one of them's). */
    private static Vec3 mark(int part, float t) {
        if (part == RUNS_IN && told.people().size() > LENDS && told.people().get(LENDS).equals(told.people().get(RUNS_IN))) part = BOTH;
        return TowerGeometry.mark(part, told.people().size() <= REST, t);
    }

    private static @Nullable Vec3[] lens(float t) {
        if (told == null || site == null) return null;
        // They come up onto the balcony, and the light in there is on all of them.
        if (t < GAUGES) { float in = k(t, -12, GAUGES + 14); return shot(6.5 + 1.3 * in, 36 - .6 * in, 58.5 - 1.5 * in, 16, 35.2, 54.3); }
        // Every needle past the red.
        if (t < SEES) { float in = k(t, GAUGES - 8, SEES + 8); return shot(17.3 + .8 * in, 35.05, 56 + .5 * in, 20.4, 35, 59); }
        // Behind the glass; and she has seen them.
        if (t < GOES - 4) { float in = k(t, SEES, GOES + 6); return shot(15.9 + .5 * in, 34.75, 53.6 + .2 * in, 18.5, 34.45, 54.5); }
        // In at the doorway flat out; and past it, only running.
        if (t < HANDS - 8) { float in = k(t, GOES - 4, HANDS); return shot(17.4 + .3 * in, 34.2 + .1 * in, 51.4 - .3 * in, 13.4 + 2.6 * in, 34, 54.5); }
        // Their hands, all of them.
        if (t < CLEARS) { float in = k(t, HANDS - 8, CLEARS); return shot(18.9 - .15 * in, 35 - .1 * in, 56.9 - .3 * in, 17.45, 34.3, 54.5); }
        // It opens. You've got her.
        if (t < RUNS + 2) { float in = k(t, CLEARS, RUNS); return shot(18.75 - .55 * in, 34.9 - .25 * in, 56.6 + .5 * in, 17.45 - .7 * in, 34.3 - .25 * in, 54.5); }
        // Out.
        if (t < NO_BUTTON) { float in = k(t, RUNS + 2, NO_BUTTON); return shot(6.7 + .3 * in, 35.3 - .1 * in, 51.3 + .3 * in, 12.8 - .8 * in, 34.1, 54.5); }
        // No button on this side; and where the only one is.
        if (t < NO_BUTTON + 34) { float in = k(t, NO_BUTTON, NO_BUTTON + 34); return shot(10.9 + .1 * in, 35.7 - .1 * in, 52.4 + .15 * in, 12.9, 35.05, 55.9); }
        if (t < DIALS) { float in = k(t, NO_BUTTON + 34, DIALS); return shot(17.3 - .25 * in, 34.95, 54.6 + .1 * in, 14.35, 34.5, 56.35); }
        // Past her shoulder: she reads them, and does the sum.
        if (t < BACK_IN - 18) { float in = k(t, DIALS, BACK_IN); return shot(10.2 + .2 * in, 34.95, 53.55, 18.5, 34.7, 57.3); }
        // Then her face, as she knows. She doesn't say it. She is already past them, and in.
        if (t < BACK_IN + 8) { float in = k(t, BACK_IN - 18, BACK_IN + 8), runs = k(t, BACK_IN - 1, BACK_IN + 10); return shot(16.6 - .1 * in, 34.6, 53.25 + .1 * in, 11.6 + 2.7 * runs, 34.45, 54.4 + .95 * runs); }
        // The button.
        if (t < MOVES + 1) { float in = k(t, BACK_IN + 8, SLOW), hit = t < SLAMS ? 0 : (float) Math.exp(-(t - SLAMS) / 3) * .06F; return shot(17.1 - .3 * in, 34.95 + hit * Mth.sin(t * 3.1F), 57.5 - .1 * in, 14.55, 34.4, 55.55); }
        // And the door goes across like a shutter, with all of them on the far side of it; and her scarf goes out through the gap.
        if (t < SLOW - 3) { float in = k(t, MOVES + 1, SLOW), shake = .035F; return shot(17.75 - .2 * in, 35 + shake * Mth.sin(t * 3.1F), 56.75 + shake * Mth.cos(t * 2.3F), 14, 34.55, 54.55 + .15 * in); }
        // Their hand goes out, and all of it goes red.
        if (t < FLIES + 3) { float in = k(t, SLOW - 3, FLIES + 3); return shot(12.55 - .15 * in, 34.2 + .1 * in, 51.5 + .1 * in, 10.75, 34.15, 49.25); }
        // After them. Only the door still moves, and only they still run.
        if (t < SHAKES - 5) { Vec3 r = runner(t); return shot(r.x - 1.45, 35.05, r.z - 1.75, 14.6, 34.35, edge(t) + .45); }
        // Her face in what is left of it.
        if (t < DIMS - 20) { float in = k(t, SHAKES - 5, DIMS - 20); return shot(12.35 + .35 * in, 34.6, 55.05 + .3 * in, 14.85, 34.55, 55.72); }
        // Their hand, nearly there. It shuts on her scarf; and the light goes off them.
        if (t < DIMS + 1) { float in = k(t, DIMS - 20, DIMS + 1); return shot(12.75 + .1 * in, 34.75, 57.1 - .1 * in, 13.5, 34.3, 55.05); }
        if (t < GATHERS - 1) {
            float in = k(t, DIMS + 1, GATHERS + 20), shake = t < SHUT ? 0 : (float) Math.exp(-(t - SHUT) / 5) * .13F;
            return shot(9.05 + .5 * in, 34.95 + shake * Mth.sin(t * 3.1F), 55 - .1 * in + shake * Mth.cos(t * 2.3F), 13.7, 34.4, 54.35);
        }
        // Behind them, somebody has the sun between their hands.
        if (t < BLASTS - 3) { float in = k(t, GATHERS - 1, BLASTS); return shot(13.1 - .15 * in, 34.75 - .05 * in, 52.85 + .1 * in, 10.75, 34.3 + .1 * in, 54.35); }
        // All of it, at the door.
        if (t < BLASTS + 12) { float in = k(t, BLASTS - 3, BLASTS + 12), shake = t < BLASTS ? 0 : .06F; return shot(10.35 - .25 * in, 36.15 + shake * Mth.sin(t * 3.1F), 51.6 - .15 * in + shake * Mth.cos(t * 2.3F), 12.6, 34.85, 54.3); }
        // It breaks on the iron, for as long as they have any left; and when it is over there is a mark. (From in front of the doorway: its sides stand out past the door.)
        if (t < WINDOW_AT - 6) { float in = k(t, BLASTS + 12, WINDOW_AT - 6), shake = .045F * (1 - k(t, FADES - 6, FADES + 2)); return shot(11.55 + .45 * in, 36.4 - .35 * in + shake * Mth.sin(t * 3.3F), 53.2 + .1 * in + shake * Mth.cos(t * 2.7F), 13.8, 35.1, 54.45); }
        // Her hand, and theirs. (From the side their arm isn't on.) She is sorry.
        if (t < SAYS_1 - 5) { float in = k(t, WINDOW_AT - 6, SAYS_1 - 5); return shot(12.55 + .32 * in, 34.8 - .1 * in, 54.8 - .05 * in, 14.2 + .4 * in, 34.5, 54.48); }
        // In there with her, as she says it: she looks round at it, and back.
        if (t < SAYS_1 + 46) { float in = k(t, SAYS_1 - 5, SAYS_1 + 46); return shot(16.7 - .15 * in, 34.85, 53.15 + .1 * in, 14.9, 34.5, 54.5); }
        // Past her, out at them: whoever ran, with a hand on the glass, and the rest of them behind.
        if (t < SAYS_2 - 4) { float in = k(t, SAYS_1 + 46, SAYS_2); return shot(15.9 - .12 * in, 34.93, 55.25 - .05 * in, 14.2, 34.5, 54.47); }
        // Her face in it.
        if (t < SAYS_3 - 4) { float in = k(t, SAYS_2 - 4, SAYS_3); return shot(12.95 + .25 * in, 34.66, 54.86 - .06 * in, 14.8, 34.5, 54.45); }
        // All of them, from the door.
        if (t < SAYS_3 + 40) { float in = k(t, SAYS_3 - 4, SAYS_3 + 40); return shot(13.75, 35.05, 55.75 - .15 * in, 10.9, 34.3, 54.3); }
        // The iron between them, from her side of it.
        if (t < TELLS - 2) { float in = k(t, SAYS_3 + 40, TELLS); return shot(15.35 - .1 * in, 34.7, 56 - .15 * in, 14.72, 34.5, 54.42); }
        // For her dad. (And gone before whoever drags them off comes through here.)
        if (t < DRAGGED - 13) { float in = k(t, TELLS - 2, DRAGGED); return shot(12.75 + .3 * in, 34.74 - .04 * in, 54.86 - .04 * in, 14.35, 34.5, 54.46); }
        // Dragged back; and one of them steps past, the other way.
        if (t < JOINED + 2) { float in = k(t, DRAGGED - 13, JOINED); return shot(6.3 - .4 * in, 35.7 + .4 * in, 58.1 + .4 * in, 11.6 - .3 * in, 34.4, 54.4); }
        if (t < FILLS - 2) { float in = k(t, JOINED + 2, FILLS); return shot(9.1 - .1 * in, 35, 56.75 + .05 * in, 11.3, 34.5, 54.5); }
        // In there with her, from up under the roof: it comes out of its cage.
        if (t < FILLS + 17) { float in = k(t, FILLS - 2, FILLS + 22), shake = .02F + .05F * in; return shot(15.35 + .25 * in, 41.3 - .3 * in + shake * Mth.sin(t * 2.7F), 58.3 - .1 * in + shake * Mth.cos(t * 3.3F), 18.9, 36.7, 54.4); }
        // She doesn't look round at it.
        if (t < SHADOW - 6) { float in = k(t, FILLS + 17, SHADOW), shake = .02F + .03F * in; return shot(14.42 + .12 * in, 34.75 + shake * .5 * Mth.sin(t * 2.7F), 55.62 - .1 * in + shake * .5 * Mth.cos(t * 3.3F), 17.1, 35.25, 54.15); }
        // And through the window. Somebody's shadow, one hand up. Then nobody's.
        if (t < STRIKES_IT - 1) { float in = k(t, SHADOW - 6, WHITE); return shot(13.1 + .1 * in, 34.65, 54.5, 14.6, 34.64, 54.5); }
        // It hits the door. The iron comes out at them; and it stops.
        if (t < QUAKES - 2) {
            float in = k(t, STRIKES_IT, QUAKES), shake = (float) Math.exp(-(t - STRIKES_IT) / 16) * .22F + .02F;
            for (int groan : GROANS) if (t >= groan) shake += (float) Math.exp(-(t - groan) / 4) * .06F;
            return shot(11.15 - .3 * in, 34.45 + shake * Mth.sin(t * 2.9F), 57 + .1 * in + shake * Mth.cos(t * 3.7F), 13.75, 35 + .15 * in, 54.4);
        }
        // Under it, where they came up: every light there is, and then none of them.
        if (t < YARD - 2) { float in = k(t, QUAKES - 2, YARD), shake = .06F; return shot(22.75 - .15 * in, 28.75 + shake * Mth.sin(t * 2.7F), 57.2 - .1 * in + shake * Mth.cos(t * 3.3F), 18.3, 29.2 - .3 * in, 51.6); }
        // From outside: the whole of it.
        if (t < LEAKS - 2) { float in = k(t, YARD - 2, LEAKS), shake = .3F; return new Vec3[] {far(stand, .6F * in), site.point(15 + in, 34 + .5 * in + shake * Mth.sin(t * 2.7F), 54.3 + shake * Mth.cos(t * 3.3F))}; }
        // Under what gets out, with them.
        if (t < NEARLY - 24) { float shake = .035F; return shot(7.1 + shake * Mth.sin(t * 2.9F), 34 + shake * Mth.cos(t * 3.7F), 55.7, 13.3, 35.3, 54.2); }
        // Their hands, and how near it is to them.
        if (t < NEARLY + 13) { float in = k(t, NEARLY - 24, NEARLY), shake = .015F + .045F * in; return shot(10.75 + .1 * in + shake * Mth.sin(t * 3.1F), 34.35 + shake * Mth.cos(t * 3.9F), 57.15 - .25 * in, 12, 34.35, 54.4); }
        if (t < ALONE) { float in = k(t, NEARLY + 13, ALONE); return shot(7.4 + .3 * in, 34.5, 57.4 - .3 * in, 13.2, 34.8, 54.3); }
        // The door. Still standing, and still shut.
        if (t < HOLDS_IT) { float in = k(t, ALONE, HOLDS_IT + 12); return shot(10.4 - .5 * in, 34.4, 56.9 - .1 * in, 13.9, 35.3, 54.3); }
        // Whoever ran, and what they have of her.
        if (t < TOGETHER) { Vec3 r = runner(t); float in = k(t, HOLDS_IT, TOGETHER + 10); return shot(r.x + 1.75 - .25 * in, 34.35, r.z - .75, r.x, 34.42, r.z); }
        // Straight at it, with all of them stood in front of it; and then slowly up the wall, to what is on that.
        double y = Mth.lerp(k(t, RISES, LETTERS), LOW, TITLE_AT.y);
        return shot(front, y, 54.5, 13, y, 54.5);
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        event.setFOV(t < GAUGES ? 64 : t < SEES ? 46 : t < GOES - 4 ? 44 : t < HANDS - 8 ? 62 : t < CLEARS ? 50 : t < RUNS + 2 ? 54 : t < NO_BUTTON ? 62 : t < NO_BUTTON + 34 ? 56 : t < DIALS ? 40 : t < BACK_IN - 18 ? 52 : t < BACK_IN + 8 ? 30 + 26 * k(t, BACK_IN, BACK_IN + 9)
                : t < MOVES + 1 ? 52 : t < SLOW - 3 ? 60
                : t < FLIES + 3 ? 50 + 14 * k(t, SLOW + 1, FLIES) : t < SHAKES - 5 ? 64 : t < DIMS - 20 ? 40 - 6 * k(t, SHAKES, DIMS - 20) : t < DIMS + 1 ? 50 : t < GATHERS - 1 ? 56 : t < BLASTS - 3 ? 48 : t < BLASTS + 12 ? 64 : t < WINDOW_AT - 6 ? 52 : t < SAYS_1 - 5 ? 42 - 5 * k(t, SORRY - 4, SAYS_1 - 5) : t < SAYS_1 + 46 ? 40 : t < SAYS_2 - 4 ? 38 : t < SAYS_3 - 4 ? 38 - 5 * k(t, SAYS_2, SAYS_3)
                : t < SAYS_3 + 40 ? 66 : t < TELLS - 2 ? 44 : t < DRAGGED - 13 ? 36 - 5 * k(t, TELLS, DRAGGED - 13) : t < JOINED + 2 ? 62 : t < FILLS - 2 ? 58
                : t < FILLS + 17 ? 72 : t < SHADOW - 6 ? 66 : t < STRIKES_IT - 1 ? 27 : t < QUAKES - 2 ? 58 + 8 * (float) Math.exp(-(t - STRIKES_IT) / 9) : t < YARD - 2 ? 74 : t < LEAKS - 2 ? 62 : t < NEARLY - 24 ? 78 : t < NEARLY + 13 ? 50 : t < ALONE ? 64
                : t < HOLDS_IT ? 52 : t < TOGETHER ? 40 - 4 * k(t, HOLDS_IT, TOGETHER) : (float) Math.toDegrees(2 * Math.atan(SEES_UP / (13 - front))));
    }

    // ------------------------------------------------------------------ what nothing in the world makes a sound for

    private static void sounds(int t) {
        // (Their light going out, and coming off them, is the runner's own sound, and the server's to make.)
        if (t > SLOW + 6 && t < DIMS && (t - SLOW) % 24 == 8) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, .8F, .7F);
        // For a moment, no sound at all; and again, for longer, when it is over.
        if (t == WHITE || t == SPENT + 6) Minecraft.getInstance().getSoundManager().stop();
        if (t == SPENT + 10) MomentFilm.play(ModSounds.LASTDAY_RINGING.get(), .35F, 1);
        // MUSIC HOOK (the user's own cue): the first of the letters come in at the top from here, and all of them are there from LETTERS.
        if (t == RISES + 30) {
            MomentFilm.play(SoundEvents.BELL_RESONATE, .55F, .5F);
            MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .5F, .5F);
        }
    }

    // ------------------------------------------------------------------ what they look at

    private static @Nullable Vec3 looks(Player who, int t) {
        if (told == null || site == null) return null;
        Vec3 her = TowerGeometry.lily(t).add(0, 1.5, 0), to;
        boolean runs = who == person(RUNS_IN), shields = who == person(SHIELDS), lends = who == person(LENDS);
        if (t < 24) to = HEART;
        else if (t >= GAUGES && t < SEES) to = new Vec3(20.4, 35, 59);
        else if (t >= RUNS && t < OUT) to = new Vec3(6, 34.5, 53);
        else if (t >= NO_BUTTON && t < DIALS) to = new Vec3(13.6, 35, 56.4);
        else if (t < SHUT) to = her;
        // Whoever throws it looks where it goes; the rest of them at whoever that is, and then at what it does.
        else if (lends && t >= (runs ? SHIES : GATHERS - 10) && t < FADES + 8) to = MARK.add(0, -.1, 0);
        else if (!runs && person(LENDS) != null && t >= GATHERS + 4 && t < BLASTS || runs && t >= SHIES && t < BLASTS) to = TowerGeometry.mark(LENDS, told.people().size() <= REST, t).add(0, 1.4, 0);
        else if (t >= BLASTS && t < WINDOW_AT - 14) to = MARK;
        else if (t < DRAGGED + 8) to = WINDOW.add(0, .1, 0);
        else if (lends && !shields && t >= JOINED - 10 && t < CLOSES) to = BALCONY.add(3, 1.3, 0);
        else if (t < CLOSES) to = new Vec3(14, shields ? 35.4 : 35, 54.5);
        else if (runs && t > ALONE + 10) to = t < TOGETHER + 4 ? new Vec3(13.6, 33.4, 54.5) : WINDOW;
        else to = WINDOW.add(0, .3, 0);
        return at(to);
    }

    // ------------------------------------------------------------------ white, and the letters

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void white(RenderGuiEvent.Post event) {
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (t < SLOW || t > TOGETHER + 2) return;
        var g = event.getGuiGraphics();
        // Their red, where the machine can't draw it as it is.
        float hung = !lit() || RedshiftView.draws() ? 0 : k(t, SLOW, SLOW + 9) * (1 - k(t, DIMS, SHUT));
        if (hung > .01F) {
            int deep = g.guiHeight() / 3, a = Math.round(120 * hung), red = 0x8A1408;
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(60 * hung) << 24 | red);
            g.fillGradient(0, 0, g.guiWidth(), deep, a << 24 | red, red);
            g.fillGradient(0, g.guiHeight() - deep, g.guiWidth(), g.guiHeight(), red, a << 24 | red);
        }
        // White, from the window out; and then what it hits.
        float a = t < STRIKES_IT ? k(t, WHITE - 6, STRIKES_IT - 2) : 1 - k(t, STRIKES_IT, STRIKES_IT + 11);
        if (t >= WHITE - 6 && a > .004F) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(255 * a) << 24 | 0xFFF8EA);
        // And dark, once there is nothing left of it: eyes that have looked at that see very little for a while.
        float dark = k(t, SPENT - 8, SPENT + 4) * (1 - k(t, ALONE + 6, TOGETHER));
        if (dark > .004F) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(158 * dark) << 24 | 0x05060A);
    }

    @SubscribeEvent public static void title(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (t < TOGETHER || t > DOOR_END || site == null) return;
        // It is on the wall already when the lens gets to it.
        Vec3 on = at(TITLE_AT), right = at(TITLE_AT.add(0, 0, 1)).subtract(on).scale(TITLE_WIDE / 2);
        GroundLetters.hang(event, TITLE, on.subtract(event.getCamera().getPosition()), right, new Vec3(0, TITLE_WIDE / 2 * VolumeGeometry.HEIGHT / VolumeGeometry.WIDTH, 0), 1);
    }

    /** For previews: a frame of it as the lens would have it. */
    static @Nullable TempestCamera.Shot frame(float t) { return REEL.shot(t); }
}
