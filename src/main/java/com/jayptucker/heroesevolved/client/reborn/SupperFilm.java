package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.Gloom;
import com.jayptucker.heroesevolved.client.effects.PictureShards;
import com.jayptucker.heroesevolved.client.effects.intro.FilmSky;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.reborn.Supper;
import com.jayptucker.heroesevolved.reborn.SupperGeometry;
import com.jayptucker.heroesevolved.story.actor.ActorMotion;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.reborn.SupperGeometry.*;

/**
 * How supper at Guynorman's ends, on the screens of whoever sat down to it ({@code reborn/Supper}): the lens, where they look, what
 * hour it is and what is heard. All of it is on {@code reborn/SupperGeometry}'s beats and in the lab's own drawing.
 * <p>
 * It is about one place at a table. He looks at her chair, and one lens that never moves shows nine evenings there
 * ({@link SupperEvenings}), a clock ticking from each to the next: three with her, six in which he waits, each shorter than the last;
 * and tonight, with everybody in it but her. He clears the table of all but her bowl. Out in the street they count nine clocks, and
 * with each one evening breaks like its glass, the last first, until the one that goes is the one she laughs in. Then the same lens
 * again, and he is alone in her chair in the dark; and once he puts her candle out, what he keeps in the drawer answers him. The last
 * picture is from where that is: something is looking at him, and he looks back.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class SupperFilm {
    private static @Nullable GirdersPayload told;
    private static @Nullable PictureHouse.Spot lab;
    private static @Nullable ClientLevel where;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return END; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return here(); }
        @Override public float black(float t) {
            if (t < DARK + 6) return Math.max(1 - Mth.clamp(t / 8, 0, 1), Mth.clamp((t - DARK) / 4, 0, 1));
            if (t < ALONE - 20) return 1 - Mth.clamp((t - LIGHT) / 6, 0, 1);
            if (t < ALONE + 2) return Mth.clamp((t - (ALONE - 10)) / 8, 0, 1);
            return Math.max(1 - Mth.clamp((t - ALONE - 2) / 18, 0, 1), Mth.clamp((t - (END - 6)) / 5, 0, 1));
        }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { heard(at); }
        @Override public boolean hides(Entity e, float t) {
            // (Somebody's pig walked in front of the lens in the street.)
            if (lab != null && t >= STREET && e instanceof Mob && !(e instanceof StoryActorEntity) && !SupperEvenings.own(e)) return true;
            return lab != null && still(t) && !tonight(t) && !SupperEvenings.own(e) && (e instanceof LivingEntity || e instanceof Display.ItemDisplay)
                    && e.position().distanceToSqr(at(new Vec3(7.5, 2, 25))) < 12 * 12;
        }
        @Override public void stage(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
            if (lab == null || where == null) return;
            // (A shader pack draws the world its own way, and later: there the dark goes over all of it.)
            if (t >= ALONE - 1 && !IrisLink.shadersOn()) { buffers.endBatch(); dark(t); }
            SupperEvenings.draw(lab, where, cam, t, pose, buffers);
        }
        @Override public void grade(GuiGraphics g, float t) {
            if (t >= ALONE - 1 && lab != null && IrisLink.shadersOn()) { g.flush(); dark(t); }
            int tint = tint(t);
            if (tint != 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), tint);
            int clock = going(t);
            if (clock < 0) return;
            float in = going(t, clock), whole = whole(clock);
            // Where that clock was struck: somewhere about the table; and the last of them between the two of them.
            boolean last = clock == CLOCKS - 1;
            float x = last ? .43F : .3F + .4F * (clock * 37 % 10) / 10F, y = last ? .47F : .4F + .2F * (clock * 53 % 10) / 10F;
            PictureShards.draw(g, last ? Mth.clamp((in - 14) / 10, 0, 1) : Mth.clamp((in - 1) / 2, 0, 1), Math.max(0, in - whole), x, y, 900 + clock);
        }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return lab == null ? null : at(t < STREET ? HIS.add(0, 1.5, 0) : t < clock(CLOCKS - 2) ? DOOR.add(0, .6, 0) : DOOR.add(0, 9, 8)); }
        @Override public @Nullable Vec3 placed(Player who) { int i = one(who); return i < 0 ? null : at(player(i)); }
        // (In the dark they are put in the street.)
        @Override public @Nullable Vec3 stands(Player who, int t) {
            int i = one(who);
            return t < STREET || i < 0 ? FilmBodies.spot(who) : Supper.ground(where, at(street(i)));
        }
        private int one(Player who) { return told == null || lab == null ? -1 : told.people().indexOf(who.getId()); }
    };

    private SupperFilm() {}

    static void begin(GirdersPayload p, ClientLevel level) {
        told = p;
        lab = p.spot();
        where = level;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    static void stop() { MomentFilm.stop(REEL); told = null; where = null; SupperEvenings.forget(); }

    private static boolean here() { return where != null && Minecraft.getInstance().level == where; }

    /** Ticks into the film on this screen, or -1. */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }
    /** The lab it plays in while his kitchen is in the picture, for the drawing of the light in it; null else. */
    public static @Nullable PictureHouse.Spot shows(float partial) { float t = t(partial); return t >= 0 && (t < DARK || still(t)) && here() ? lab : null; }

    /** The one lens that doesn't move is on the table: the evenings, tonight, each of them again as it goes, and afterwards. */
    private static boolean still(float t) { return t >= REMEMBERS && t < THEM_SEEN || t >= SPENT && t < DARK + 6 || going(t) >= 0 || t >= ALONE - 2; }
    /** It is, and what it sees is what is there. */
    private static boolean tonight(float t) { return t >= TONIGHT && t < DARK + 6; }

    /** The body of the man himself while time hangs over his table, which the server knows nothing of; null for anybody else, and else. */
    public static float @Nullable [] body(StoryActorEntity who, float partial) {
        float t = t(partial);
        if (t < SWEEP - WINDS_UP + 4 || t >= STREET || told == null || who.getId() != told.lily()) return null;
        return ActorMotion.frame(StoryActorEntity.Pose.SWEEPS, moves(t) - (SWEEP - WINDS_UP));
    }

    /** They came to supper: nothing in their hands. Null for anybody else. */
    static @Nullable ItemStack holds(LivingEntity who) { return told != null && here() && playing() && told.people().contains(who.getId()) ? ItemStack.EMPTY : null; }

    // ------------------------------------------------------------------ the lens

    private static Vec3 at(Vec3 in) { return lab.at(in.x, in.y, in.z); }
    private static Vec3[] shot(double x, double y, double z, double tx, double ty, double tz) { return new Vec3[] {lab.at(x, y, z), lab.at(tx, ty, tz)}; }
    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    /** Down the length of his kitchen from over their heads: the table, his chair, hers, and the two windows behind. */
    private static Vec3[] table() { return shot(8.35, 4.12, 20.75, 8.35, 1.72, 25.5); }

    private static @Nullable Vec3[] lens(float t) {
        if (told == null || lab == null || where == null) return null;
        // Him, over his own table; and his eyes go off it, to the end of it.
        if (t < REMEMBERS) { float in = k(t, 0, REMEMBERS); return shot(8.05 - .3 * in, 2.82, 24.5 + .32 * in, 6.36, 2.6, 26.6); }
        // What is in the drawer, looking at him.
        if (t >= TURNS) { float in = k(t, TURNS, END); return shot(12.72 - .75 * in, 1.62 + .28 * in, 28.3 - 1.2 * in, 10.42, 2.34 + .06 * in, 24.62); }
        if (t >= ALONE - 2) {
            // It has kept still for him nine times. Now it goes nearer.
            float in = k(t, ALONE, TURNS);
            return shot(8.35 + .75 * in, 4.12 - .95 * in, 20.75 + 1.35 * in, 8.35 + 1.4 * in, 1.72 + .52 * in, 25.5 - .1 * in);
        }
        if (still(t)) return table();
        // Them: nobody moves.
        if (t < DRAWER) { float in = k(t, THEM_SEEN, DRAWER); return shot(6.6 + .25 * in, 2.62, 25.6 - .2 * in, 7.6, 2.5, 22.7); }
        // What he is looking at: a drawer like any other, and something behind the front of it.
        if (t < BACK) { float in = k(t, DRAWER, BACK); return shot(10.7 + .5 * in, 2.12 - .14 * in, 27.0 + .24 * in, KEPT.x, KEPT.y + .06, KEPT.z); }
        // Him, from where they stand.
        if (t < SWEEP) { float in = k(t, BACK, SWEEP); return shot(7.75 - .35 * in, 2.72 - .06 * in, 24.05 + .3 * in, 6.45, 2.42, 26.42); }
        // All of it, from beside her bowl, which is the one thing that doesn't come.
        if (t < SPENT) { float in = Mth.clamp((t - SWEEP) / (SPENT - SWEEP), 0, 1); return shot(10.35 - .2 * in, 2.5 + .06 * in, 23.86 + .1 * in, 7.2, 2.28, 25.75); }
        // The street. His door goes to.
        if (t < FIRST - 6) { float in = k(t, LIGHT, FIRST); return shot(12.4 - .2 * in, 2.9, -8.6 + .5 * in, 10.4, 2.9, 1.2); }
        // Their faces, while they count.
        if (t < clock(5) - 3) { float in = k(t, FIRST - 6, clock(5)); return shot(10.5, 2.3, .1 - .7 * in, 10.2, 1.45, -4.2); }
        // The white dome over all their heads, and the lamps in it.
        float in = k(t, clock(5) - 3, ALONE);
        return shot(8.6 - .3 * in, 3.0 + .5 * in, -13.4 - .8 * in, 10.4, 6.2 + .8 * in, 6);
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t < 0) return;
        event.setFOV(t < REMEMBERS ? 42 : field(t) > 0 ? field(t) : still(t) ? 52 : t < DRAWER ? 60 : t < BACK ? 42 : t < SWEEP ? 48 : t < SPENT ? 72 : t < FIRST - 6 ? 58 : t < clock(5) - 3 ? 56 : 62);
    }

    /** How high the picture is, in degrees, once he is alone; 0 before that. */
    private static float field(float t) { return t >= TURNS ? 40 : t >= ALONE - 2 ? 52 - 6 * k(t, ALONE, TURNS) : 0; }

    // ------------------------------------------------------------------ the hour, and the light of it

    /** The dark he sits in: all but where his candle is; all of it; and all but him, when something looks at him. */
    private static void dark(float t) {
        Vec3[] lens = lens(t);
        if (lens == null) return;
        var window = Minecraft.getInstance().getWindow();
        float wide = window.getWidth() / (float) Math.max(1, window.getHeight()), high = (float) Math.tan(Math.toRadians(field(t) / 2));
        Vec3 way = lens[1].subtract(lens[0]).normalize(), right = way.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(way);
        Vec3 light = (t < TURNS ? at(FLAME) : at(HERS_TO_SIT.add(0, 1.4, 0))).subtract(lens[0]);
        double deep = Math.max(.1, light.dot(way));
        float x = (float) (light.dot(right) / deep / high / wide), y = (float) (light.dot(up) / deep / high);
        float flicker = .02F * Mth.sin(t * .9F) + .015F * Mth.sin(t * 2.3F), out = Mth.clamp((t - PINCHED + 3) / 5, 0, 1), used = Mth.clamp((t - PINCHED - 6) / 40, 0, 1);
        if (t >= TURNS) Gloom.draw(x, y, wide, .7F, .74F, .95F);
        else Gloom.draw(x, y, wide, .62F + flicker, Mth.lerp(out, .02F, .93F - .05F * used), Mth.lerp(out, .92F, .95F - .06F * used));
    }

    private static boolean sky;

    /** Which evening is on the screen at {@code t}, or -1. */
    private static int evening(float t) { return remembered(t) >= 0 ? remembered(t) : going(t) >= 0 ? goes(going(t)) : -1; }

    /** The hours go by outside his window, each evening's own; and out in the street, and tonight, it is what it is. */
    @SubscribeEvent public static void hours(RenderFrameEvent.Pre event) {
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        int i = t < 0 ? -1 : evening(t);
        if (i < 0) { if (sky) { sky = false; FilmSky.end(); } return; }
        if (!sky) { sky = true; FilmSky.begin(); }
        Evening e = EVENINGS.get(i);
        FilmSky.hour(Math.floorMod(Math.round(Mth.lerp((remembered(t) >= 0 ? t - SupperGeometry.evening(i) : e.kept()) / e.lasts(), e.from(), e.to())), 24_000));
    }

    /** Over each evening: gold while she is in them, and what is left of that after; and the dark he sits in. */
    private static final int[] LIGHT_OF = {0x24FFB24A, 0x20FF9A40, 0x2A3A2A70, 0x20B8D0EC, 0x2A5E7290, 0x44101A36, 0x26C6D2DC, 0x46101A30, 0x24AEBECE};
    private static int tint(float t) { int i = evening(t); return i >= 0 ? LIGHT_OF[i] : 0; }

    // ------------------------------------------------------------------ what is heard

    /** One of his clocks: a tick, or the tock after it. */
    private static void tick(boolean tock, float volume, float pitch) { MomentFilm.play(SoundEvents.WOODEN_BUTTON_CLICK_ON, volume, pitch * (tock ? .84F : 1)); }
    /**
     * Nine clocks. One of them is all there is to hear while he remembers, and it is what cuts from evening to evening; tonight they
     * all go, not quite together. With each he breaks there is one fewer behind the door, and after the last there is nothing.
     * (The chime is in tune with the music, reborn/SupperScore: F sharp and B while she is there, then D and G.)
     */
    private static void heard(int at) {
        if (at < REMEMBERS) { if (at % 10 == 0) tick(at % 20 == 10, .18F + .5F * at / REMEMBERS, 1.5F); return; }
        int now = remembered(at);
        if (now >= 0) {
            int in = at - SupperGeometry.evening(now), every = now < 3 ? 10 : now < 4 ? 8 : now < 5 ? 6 : 5;
            if (in == 0) { tick(false, .95F, 1.2F); MomentFilm.play(SoundEvents.NOTE_BLOCK_CHIME.value(), .22F, now < 3 ? 1.0F : .794F); }
            else if (in % every == 0) tick(in / every % 2 == 1, .5F, 1.5F);
            if (now == 3 && in == 9 || now == 8 && in == 6) MomentFilm.play(SoundEvents.DECORATED_POT_PLACE, .55F, 1.3F);
            if (now == 2 && in == 22) MomentFilm.play(SoundEvents.WOOL_PLACE, .4F, .9F);
            return;
        }
        if (at < SWEEP) { if (at == TONIGHT) tick(false, .95F, 1.2F); clocks(at, CLOCKS, .3F); return; }
        if (at == HANGS) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, .8F, .6F);
        if (at == HANGS + HUNG / 2) MomentFilm.play(SoundEvents.WARDEN_HEARTBEAT, .8F, .6F);
        if (at >= SPENT && at < DARK) clocks(at, CLOCKS, .3F);
        // Through his door.
        if (at >= LIGHT && at < clock(CLOCKS - 1)) { int gone = 0; while (gone < CLOCKS && at >= clock(gone)) gone++; clocks(at, CLOCKS - gone, .2F); }
        int clock = going(at);
        if (clock >= 0 && going(at, clock) == whole(clock)) MomentFilm.play(SoundEvents.GLASS_BREAK, .55F, clock == CLOCKS - 1 ? .5F : .8F + .05F * clock);
        if (at == PINCHED) MomentFilm.play(SoundEvents.CANDLE_EXTINGUISH, .9F, .9F);
        if (at == ANSWERS) MomentFilm.play(SoundEvents.RESPAWN_ANCHOR_AMBIENT, .55F, .5F);
        if (at == REACHED) MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .7F, .5F);
    }
    /** So many of them at once, each at its own pace. */
    private static void clocks(int at, int n, float volume) {
        for (int i = 0; i < n; i++) { int every = 9 + i % 4, in = at + i * 7; if (in % every == 0) tick(in / every % 2 == 1, volume * (i == 0 ? 1.4F : .7F), 1.25F + .09F * i); }
    }
}
