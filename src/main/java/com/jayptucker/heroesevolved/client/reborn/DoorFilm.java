package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.GroundLetters;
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
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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

import static com.jayptucker.heroesevolved.reborn.TowerGeometry.*;

/**
 * The iron door at the top of Noonday's tower, on the screen of everybody who got to it ({@code reborn/IronDoor}): the lens, this
 * player's own head, Lily in the runner's arms ({@link #carries}), the white, and the next chapter's title in the sky after it.
 * The door as it moves, the light, the curtains and the blast are {@code client/effects/setpiece/TowerArt}'s. Every place is in
 * Noonday's own drawing, on {@link TowerGeometry}'s beats.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class DoorFilm {
    /** What the letters say: {@code tools/generate-volume-title.py}. */
    private static final ResourceLocation TITLE = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effect/chapter_two.png");
    /** How far off the title hangs, and half how wide it is there. */
    private static final double HANGS = 9, HALF = 4.9;

    private static @Nullable GirdersPayload told;
    private static @Nullable Site site;
    private static @Nullable ClientLevel where;
    /** Where the lens may stand to see the tower go, in the drawing: the open side of the balcony, and over whatever has grown there. */
    private static final double[][] STANDS = {{-10, 44, 38}, {-10, 44, 71}, {-9, 51, 38}, {-9, 51, 71}, {-7, 60, 40}};
    private static double[] stand = STANDS[0];

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return DOOR_END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) { return Math.max(1 - Mth.clamp(t / 10, 0, 1), Mth.clamp((t - (DOOR_END - 26)) / 22, 0, 1)); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { sounds(at); look(at); }
    };

    private DoorFilm() {}

    static void begin(GirdersPayload p, ClientLevel level) {
        told = p;
        site = TowerGeometry.site(p.origin(), p.turn());
        where = level;
        // (As far as the balcony's own air: the tower itself is what it looks at.)
        stand = STANDS[Stand.clear(level, java.util.Arrays.stream(STANDS)
                .map(s -> new Vec3[] {far(s, 0), far(s, 1), site.point(5, 36, 54.5), site.point(5, 44, 50), site.point(5, 44, 59)}).toList())];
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
    private static float k(float t, float from, float to) { return smooth(t, from, to); }
    /** Where the runner is in the drawing, as they are drawn (or, out of sight, where they should be). */
    private static Vec3 runner(float t) {
        int part = told.people().size() > LENDS && told.people().get(LENDS).equals(told.people().get(RUNS_IN)) ? BOTH : RUNS_IN;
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
        if (t < NO_WHEEL) { float in = k(t, RUNS + 2, NO_WHEEL); return shot(6.7 + .3 * in, 35.3 - .1 * in, 51.3 + .3 * in, 12.8 - .8 * in, 34.1, 54.5); }
        // No wheel on this side; and why.
        if (t < NO_WHEEL + 34) { float in = k(t, NO_WHEEL, NO_WHEEL + 34); return shot(10.9 + .1 * in, 35.7 - .1 * in, 52.4 + .15 * in, 12.9, 35.05, 55.9); }
        if (t < DIALS) { float in = k(t, NO_WHEEL + 34, DIALS); return shot(9.7 + .3 * in, 35.3, 55 + .1 * in, 12.4, 35.5, 56.5); }
        // Past her shoulder: she reads them, and does the sum.
        if (t < BACK_IN - 18) { float in = k(t, DIALS, BACK_IN); return shot(10.2 + .2 * in, 34.95, 53.55, 18.5, 34.7, 57.3); }
        // Then her face, as she knows. And she is already past it.
        if (t < SAYS_1 - 4) { float in = k(t, BACK_IN - 18, SAYS_1); return shot(14.9 + 1.5 * in, 34.5, 55.7 - .2 * in, 11.6 + 2.6 * in, 34.45, 54.4); }
        if (t < SAYS_2 - 4) { float in = k(t, SAYS_1 - 4, SAYS_2); return shot(10.35 + .5 * in, 34.95 - .1 * in, 53.95 + .05 * in, 14.95, 34.35, 54.42); }
        if (t < SAYS_3 - 4) { float in = k(t, SAYS_2 - 4, SAYS_3); return shot(12.1 + .5 * in, 34.6, 54.95 - .1 * in, 15, 34.45, 54.28); }
        // All of them, from where she stands.
        if (t < SAYS_3 + 42) { float in = k(t, SAYS_3 - 4, SAYS_3 + 42); return shot(16.6 - .2 * in, 34.95, 53.3 + .1 * in, 10.8, 34.2, 54.5); }
        if (t < THROWS - 8) { float in = k(t, SAYS_3 + 42, THROWS); return shot(12.9 + .3 * in, 34.55, 54.8 - .05 * in, 15, 34.45, 54.28); }
        // Her scarf.
        if (t < TELLS - 2) { float in = k(t, THROWS - 8, TELLS); return shot(8.9 + .1 * in, 34.7, 55.6 + .2 * in, 13.2 - 1.6 * in, 34.5, 53.4 - 1.7 * in); }
        if (t < LEANS - 4) { float in = k(t, TELLS - 2, LEANS); return shot(12.8 + .3 * in, 34.5, 54.75, 15, 34.48, 54.25); }
        // Both hands on the wheel.
        if (t < SLOW - 2) { float in = k(t, LEANS - 4, SLOW); return shot(17 - .2 * in, 34.8, 55.4 - .3 * in, 14.8, 34.25, 52.9); }
        // Everything hangs. Only the door keeps moving.
        if (t < SHAKES - 18) { Vec3 r = runner(t); float in = k(t, SLOW - 2, SHAKES); return shot(12.9 + .2 * in, 34.15, 55.9 - .2 * in, r.x + .2, 34.25, r.z + .2); }
        if (t < SHAKES + 14) { Vec3 r = runner(t); return shot(r.x - 1.35, 34.95, r.z - 1.25, 14.6, 34.45, edge(t) + .55); }
        // Her face in what is left of it.
        if (t < SHUT - 9) { float in = k(t, SHAKES + 14, SHUT - 9); return shot(12.45 + .25 * in, 34.55, 55.35 + .12 * in, 15, 34.5, edge(t) + .3); }
        if (t < WINDOW_AT - 6) {
            float in = k(t, SHUT - 9, WINDOW_AT), shake = t < SHUT ? 0 : (float) Math.exp(-(t - SHUT) / 5) * .13F;
            return shot(9.05 + .5 * in, 34.95 + shake * Mth.sin(t * 3.1F), 55 - .1 * in + shake * Mth.cos(t * 2.3F), 13.7, 34.4, 54.35);
        }
        // Her hand, and theirs. (From the side their arm isn't on, and gone before whoever drags them off comes through here.)
        if (t < DRAGGED - 13) { float in = k(t, WINDOW_AT - 6, DRAGGED); return shot(12.55 + .12 * in, 34.8 - .03 * in, 54.8 - .03 * in, 14.2, 34.5, 54.48); }
        // Dragged back; and one of them steps past, the other way.
        if (t < JOINED + 2) { float in = k(t, DRAGGED - 13, JOINED); return shot(6.3 - .4 * in, 35.7 + .4 * in, 58.1 + .4 * in, 11.6 - .3 * in, 34.4, 54.4); }
        if (t < WHITE + 4) { float in = k(t, JOINED + 2, WHITE); return shot(9.1 - .2 * in, 35, 56.75 + .1 * in, 11.3, 34.5, 54.5); }
        // From a long way off: the far side of the tower goes.
        if (t < INSIDE) { float in = k(t, GONE - 2, INSIDE), shake = (float) Math.exp(-Math.max(0, t - GONE) / 22) * .5F; return new Vec3[] {far(stand, in), site.point(14 + 2 * in, 36 + in + shake * Mth.sin(t * 2.7F), 54 + shake * Mth.cos(t * 3.3F))}; }
        // Under it, with them. It breaks over their heads.
        if (t < BURNS_OUT - 16) { float shake = .035F; return shot(7.1 + shake * Mth.sin(t * 2.9F), 34 + shake * Mth.cos(t * 3.7F), 55.7, 13.3, 35.5, 54.2); }
        if (t < ALONE) { float in = k(t, BURNS_OUT - 16, ALONE); return shot(7.4 + .3 * in, 34.5, 57.4 - .3 * in, 13.2, 34.8, 54.3); }
        // The door. Still standing, and still shut.
        if (t < LAST_WORDS - 12) { float in = k(t, ALONE, LAST_WORDS); return shot(10.4 - .5 * in, 34.4, 56.9 - .1 * in, 13.9, 35.3, 54.3); }
        // Who is holding it.
        if (t < SKY) { Vec3 r = runner(t); float in = k(t, LAST_WORDS - 12, SKY); return shot(r.x + 1.75 - .25 * in, 34.35, r.z - .75, r.x, 34.42, r.z); }
        // From behind them all: up, past what is left of the tower, to the sky.
        float up = k(t, SKY, LETTERS + 26);
        return shot(8.5, 34.7, 50.7, 8.5 + 2 - 3.9 * up, 34.6 + 4.4 * up, 50.7 + 5);
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        event.setFOV(t < GAUGES ? 64 : t < SEES ? 46 : t < GOES - 4 ? 44 : t < HANDS - 8 ? 62 : t < CLEARS ? 50 : t < RUNS + 2 ? 54 : t < NO_WHEEL ? 62 : t < NO_WHEEL + 34 ? 56 : t < DIALS ? 42 : t < BACK_IN - 18 ? 52 : t < SAYS_1 - 4 ? 50
                : t < SAYS_2 - 4 ? 46 : t < SAYS_3 - 4 ? 40 - 5 * k(t, SAYS_2, SAYS_3) : t < SAYS_3 + 42 ? 56 : t < THROWS - 8 ? 40 : t < TELLS - 2 ? 58 : t < LEANS - 4 ? 38 - 4 * k(t, TELLS, LEANS) : t < SLOW - 2 ? 54 : t < SHAKES - 18 ? 62
                : t < SHAKES + 14 ? 58 : t < SHUT - 9 ? 40 - 6 * k(t, SHAKES + 14, SHUT) : t < WINDOW_AT - 6 ? 56 : t < DRAGGED - 13 ? 42 : t < JOINED + 2 ? 62 : t < WHITE + 4 ? 58 : t < INSIDE ? 62 : t < BURNS_OUT - 16 ? 78 : t < ALONE ? 64
                : t < LAST_WORDS - 12 ? 52 : t < SKY ? 40 - 4 * k(t, LAST_WORDS, SKY) : 58);
    }

    // ------------------------------------------------------------------ what nothing in the world makes a sound for

    private static void sounds(int t) {
        if (t == SLOW - 2) MomentFilm.play(ModSounds.TIME_SLOW_START.get(), .9F, .8F);
        if (t > SLOW + 6 && t < DIMS && (t - SLOW) % 24 == 8) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, .8F, .7F);
        if (t == SHUT - 2) MomentFilm.play(ModSounds.TIME_SLOW_END.get(), 1, 1.1F);
        // For a moment, no sound at all.
        if (t == WHITE) Minecraft.getInstance().getSoundManager().stop();
        if (t == GONE + 26) MomentFilm.play(ModSounds.LASTDAY_RINGING.get(), .35F, 1);
        // MUSIC HOOK (the user's own cue): the card is there from LETTERS.
        if (t == LETTERS - 14) {
            MomentFilm.play(SoundEvents.BELL_RESONATE, .55F, .5F);
            MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .5F, .5F);
        }
    }

    // ------------------------------------------------------------------ this player's own head

    private static void look(int t) {
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null || told == null || site == null) return;
        Vec3 her = TowerGeometry.lily(t).add(0, 1.5, 0), to;
        boolean runs = p == person(RUNS_IN), shields = p == person(SHIELDS), lends = p == person(LENDS);
        if (t < 24) to = HEART;
        else if (t >= GAUGES && t < SEES) to = new Vec3(20.4, 35, 59);
        else if (t >= RUNS && t < OUT) to = new Vec3(6, 34.5, 53);
        else if (t >= NO_WHEEL && t < DIALS) to = new Vec3(14, 34.4, 52.8);
        else if (t < SHUT) to = her;
        else if (t < DRAGGED + 8) to = WINDOW.add(0, .1, 0);
        else if (lends && !shields && t >= JOINED - 10 && t < CLOSES) to = BALCONY.add(3, 1.3, 0);
        else if (t < CLOSES) to = shields ? BLAST : new Vec3(14.5, 35, 54.5);
        else if (runs && t > ALONE + 10) to = t < LAST_WORDS - 6 ? new Vec3(13.6, 33.4, 54.5) : WINDOW;
        else to = WINDOW.add(0, .3, 0);
        GirdersFilm.turn(p, at(to).subtract(p.getEyePosition()), t < 2 ? 1 : .2F);
    }

    // ------------------------------------------------------------------ white, and the letters

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void white(RenderGuiEvent.Post event) {
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (t < SLOW || t > GONE + 24) return;
        var g = event.getGuiGraphics();
        // The stopped moment again: colder than the street's, for it is not theirs to stop.
        float hung = k(t, SLOW, SLOW + 9) * (1 - k(t, SHUT - 3, SHUT + 2));
        if (hung > .01F) {
            int deep = g.guiHeight() / 3, a = Math.round(120 * hung), red = 0x8A1408;
            g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(22 * hung) << 24 | red);
            g.fillGradient(0, 0, g.guiWidth(), deep, a << 24 | red, red);
            g.fillGradient(0, g.guiHeight() - deep, g.guiWidth(), g.guiHeight(), red, a << 24 | red);
        }
        float a = t < GONE ? k(t, WHITE - 7, WHITE) : 1 - k(t, GONE, GONE + 22);
        if (t >= WHITE - 7 && a > .004F) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(255 * a) << 24 | 0xFFFFFF);
    }

    @SubscribeEvent public static void title(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        float shown = t < LETTERS ? 0 : k(t, LETTERS, LETTERS + 34) * (1 - k(t, DOOR_END - 34, DOOR_END - 10));
        if (shown <= .004F) return;
        // It hangs where the lens comes to rest, and stays there.
        Vec3[] end = lens(DOOR_END);
        Vec3 way = end[1].subtract(end[0]).normalize(), right = way.cross(new Vec3(0, 1, 0)).normalize();
        GroundLetters.hang(event, TITLE, end[0].add(way.scale(HANGS)).subtract(event.getCamera().getPosition()), right.scale(HALF), right.cross(way).scale(HALF * VolumeGeometry.HEIGHT / VolumeGeometry.WIDTH), shown);
    }

    /** For previews: a frame of it as the lens would have it. */
    static @Nullable TempestCamera.Shot frame(float t) { return REEL.shot(t); }
}
