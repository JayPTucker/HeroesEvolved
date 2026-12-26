package com.jayptucker.heroesevolved.client.reborn;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.FilmBodies;
import com.jayptucker.heroesevolved.client.effects.Gloom;
import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.keeper.KeeperAct;
import com.jayptucker.heroesevolved.keeper.KeeperEntity;
import com.jayptucker.heroesevolved.keeper.KeeperGeometry;
import com.jayptucker.heroesevolved.network.FilmSkippedPayload;
import com.jayptucker.heroesevolved.network.LighthousePayload;
import com.jayptucker.heroesevolved.reborn.Morning;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.village.Days;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static com.jayptucker.heroesevolved.keeper.KeeperMotion.*;

/**
 * The keeper's last minute, on the screens of whoever was up there with him ({@code reborn/Morning}): nobody says a word in it. He finds the
 * glass with his hand, and sits down at it with his back to them like somebody at the end of a shift. It gets light, and it isn't the lamp's
 * light, and nobody is pointing it. One eye opens, the one that was a man's; and for as long as it takes to look at it we have it too. All he
 * has ever had of that land was a slice at a time, going round. This is all of it. He puts his hat down beside him; and when we look again
 * from where we stood, there is only the coat, and the pole goes tap.
 * <p>
 * He is this screen's own, and so is the hour: the server's keeper isn't drawn, and its day goes on as it was.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class MorningFilm {
    private static final int HIS_ID = -73_032;
    /** The shots: his hand on the glass, him from behind, his face, what he sees, him in it, from behind again, and the lens. Its music is written to them (reborn/LighthouseScore). */
    private static final int BEHIND = 44, FACE = 104, SEES = 174, LIT = 204, EMPTY = 236, LENS = 282;
    /** From what the lens goes by: where he sits, and where he stood with his hand out. */
    private static final Vec3 SEAT = new Vec3(9.3, 0, .2);
    private static final Vec3 REACHES = new Vec3(10, 0, .2);

    private static @Nullable LighthousePayload told;
    private static @Nullable ClientLevel where;
    private static @Nullable KeeperEntity him;
    /** What the lens goes by: the middle of the floor, if his window were in the middle of its side. */
    private static Vec3 middle = Vec3.ZERO;
    /** The hour it was, for when it is over. */
    private static long hour = -1;

    private static final MomentFilm.Reel REEL = new MomentFilm.Reel() {
        @Override public int end() { return ENDS; }
        @Override public Vec3[] camera(float t) { return lens(t); }
        @Override public boolean there() { return where != null && Minecraft.getInstance().level == where; }
        @Override public float black(float t) { return Math.max(1 - Mth.clamp((t - 3) / 12, 0, 1), Mth.clamp((t - ENDS + 14) / 12, 0, 1)); }
        @Override public void skipped() { PacketDistributor.sendToServer(FilmSkippedPayload.INSTANCE); }
        @Override public void sound(int at) { heard(at); }
        @Override public boolean hushes() { return true; }
        // (The server's keeper sits there too, and he is not in the picture while we have his eye.)
        @Override public boolean hides(Entity e, float t) { return e instanceof KeeperEntity k && (k != him || t >= SEES && t < LIT); }
        @Override public void stage(Vec3 cam, float t, PoseStack pose, MultiBufferSource.BufferSource buffers) {
            // (A shader pack draws the world its own way, and later: there the dark goes over all of it.)
            if (!IrisLink.shadersOn()) { buffers.endBatch(); dark(t); }
        }
        @Override public void grade(GuiGraphics g, float t) {
            if (IrisLink.shadersOn()) { g.flush(); dark(t); }
            if (t >= SEES && t < LIT) lids(g, t);
        }
        @Override public List<Player> cast() { return told == null ? List.of() : FilmBodies.players(where, told.people()); }
        @Override public @Nullable Vec3 looks(Player who, int t) { return t < EMPTY + 30 ? middle.add(SEAT).add(0, 1.7, 0) : middle.add(14, 2.4, 0); }
        @Override public @Nullable Vec3 placed(Player who) {
            int i = told == null ? -1 : told.people().indexOf(who.getId());
            return i < 0 ? null : Morning.stands(floor(), i);
        }
        @Override public @Nullable Vec3 stands(Player who, int t) { return FilmBodies.spot(who); }
    };

    private MorningFilm() {}

    /** The server's word. */
    public static void told(LighthousePayload p) {
        stop();
        Minecraft mc = Minecraft.getInstance();
        if (p.film() != LighthousePayload.MORNING || mc.level == null) return;
        told = p;
        where = mc.level;
        middle = Vec3.atBottomCenterOf(p.at()).add(Morning.SEAT).subtract(SEAT);
        hour = -1;
        if (mc.screen != null) mc.setScreen(null);
        MomentFilm.start(REEL, p.start());
    }
    private static void stop() {
        gone();
        MomentFilm.stop(REEL);
        told = null;
        where = null;
    }
    /** Ticks into it on this screen, or -1 (its music goes by it: {@code client/sound/SceneMusic}). */
    public static float t(float partial) { return told == null ? -1 : MomentFilm.t(REEL, partial); }
    public static boolean playing() { return t(0) >= 0; }
    /** How much of the morning there is in that room yet, 0 to 1; 0 with no film on ({@code setpiece/KeeperArt} draws what it does there). */
    public static float dawn(float partial) { float t = t(partial); return t < 0 ? 0 : k(t, 96, EMPTY); }
    /** Whoever had been down there without any of it, for the light the lens throws at the end. */
    public static @Nullable Player tenth() { return told != null && where != null && where.getEntity(told.sun()) instanceof Player p ? p : null; }
    /** How far the light that comes through the lens has come across the boards to them. */
    public static float finds(float partial) { float t = t(partial); return t < 0 ? 0 : k(t, LENS - 10, ENDS - 22); }

    /** The middle of his floor. */
    public static Vec3 floor() { return middle.add(SEAT).subtract(Morning.SEAT); }
    /** Where he sits, and where the lens is, on the boards on his right. */
    public static Vec3 sits() { return middle.add(SEAT); }
    public static Vec3 lies() { return middle.add(SEAT).add(.4, 1.55 * KeeperGeometry.HELD, 1.15); }

    private static float k(float t, float from, float to) { float x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    // ------------------------------------------------------------------ him, and the hour

    private static void gone() {
        if (him != null && him.level() instanceof ClientLevel level) level.removeEntity(HIS_ID, Entity.RemovalReason.DISCARDED);
        him = null;
    }
    /** Before each frame: he is where he is at that moment of it, and so is the sun. */
    @SubscribeEvent public static void frame(RenderFrameEvent.Pre event) {
        if (told == null) return;
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        if (t < 0) {
            gone();
            if (hour >= 0 && where != null && where == Minecraft.getInstance().level) where.setDayTime(hour);
            hour = -1;
            return;
        }
        long day = where.getDayTime() - Math.floorMod(where.getDayTime(), Days.DAY);
        if (hour < 0) hour = where.getDayTime();
        // Dead of night until he has sat down; and then all of a morning in a minute.
        double sun = t < BEHIND ? 18_000 : t < FACE ? Mth.lerp(k(t, BEHIND, FACE), 21_600, 22_700) : t < SEES ? Mth.lerp((t - FACE) / (SEES - FACE), 22_700, 23_300) : t < LIT ? 23_420 : Mth.lerp((t - LIT) / (ENDS - LIT), 23_700, 25_100);
        where.setDayTime(day + (long) sun);
        if (him == null || him.level() != where || him.isRemoved()) {
            him = new KeeperEntity(ModEntities.LIGHTHOUSE_KEEPER.get(), where);
            him.setId(HIS_ID);
            where.addEntity(him);
        }
        him.played = new KeeperEntity.Played(KeeperAct.DOWN, t);
        Vec3 at = middle.add(t < BEHIND ? REACHES.add(-1.6 * (1 - k(t, 0, 26)), 0, -.5 * (1 - k(t, 0, 26))) : SEAT);
        FilmBodies.put(him, at, at);
        him.face(-90);
        him.yRotO = him.yBodyRotO = him.yHeadRotO = -90;
        him.setDeltaMovement(Vec3.ZERO);
    }

    // ------------------------------------------------------------------ the lens

    private static Vec3[] at(float k, double... v) { return new Vec3[] {middle.add(Mth.lerp(k, v[0], v[6]), Mth.lerp(k, v[1], v[7]), Mth.lerp(k, v[2], v[8])), middle.add(Mth.lerp(k, v[3], v[9]), Mth.lerp(k, v[4], v[10]), Mth.lerp(k, v[5], v[11]))}; }
    private static Vec3 @Nullable [] lens(float t) {
        if (told == null) return null;
        // From out on the gallery: a hand comes out of the dark, and is on the glass.
        if (t < BEHIND) return at(k(t, 0, BEHIND), 13.3, 2.3, 1.7, 11.2, 2.25, .5, 13.1, 2.3, 1.5, 11.2, 2.3, .5);
        // Everybody who came up here to finish him, and his back.
        if (t < FACE) return at(k(t, BEHIND, FACE), .9, 1.35, -1.1, 9.3, 1.5, .2, 1.5, 1.35, -.9, 9.3, 1.4, .2);
        // His face, from beside the glass.
        if (t < SEES) return at(k(t, FACE, SEES), 10.7, 1.75, 1.35, 9.6, 1.96, .2, 10.6, 1.85, 1.1, 9.6, 2, .2);
        if (t < LIT) return at(k(t, SEES, LIT), 9.75, 2.05, .2, 30, .4, .2, 9.75, 2.05, .2, 30, 1.2, .2);
        // And him in it, with everybody behind him.
        if (t < EMPTY) return at(k(t, LIT, EMPTY), 11, 1.45, 2.3, 8.7, 1.45, -.1, 11, 1.2, 2.5, 8.9, 1.1, .3);
        // From where we stood before.
        if (t < LENS) return at(k(t, EMPTY, LENS), 1.5, 1.35, -.9, 9.3, 1.4, .2, 3, 1.25, -.7, 9.3, 1, .2);
        // What he has left, on the boards, with the sun through it.
        return at(k(t, LENS, ENDS), 9.9, .75, 3.4, 7.6, .45, .6, 9.4, .95, 3.7, 6.6, .4, .5);
    }
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        if (!event.usedConfiguredFov()) return;
        float t = t((float) event.getPartialTick());
        if (t >= 0) event.setFOV(high(t));
    }
    /** How high the picture is at {@code t}, in degrees. */
    private static float high(float t) { return t < BEHIND ? 42 : t < FACE ? 46 : t < SEES ? 38 : t < LIT ? 80 : t < EMPTY ? 52 : t < LENS ? 46 : 56; }

    // ------------------------------------------------------------------ the dark, and the end of it

    private static void dark(float t) {
        if (told == null || t >= LIT) return;
        Vec3[] lens = lens(t);
        if (lens == null) return;
        Vec3 about = middle.add(11.3, 2.3, .5);
        float near = .1F, far = .86F, pool = .55F;
        if (t >= BEHIND && t < FACE) { float in = k(t, BEHIND + 20, FACE); about = middle.add(11.4, 1.9, .2); near = Mth.lerp(in, .25F, .05F); far = Mth.lerp(in, .74F, .5F); pool = .8F; }
        else if (t >= FACE && t < SEES) {
            // It comes in over the brim of his hat, and down his face, to the lid.
            float down = k(t, FACE, LOOKS - 4), up = k(t, LOOKS, SEES);
            about = middle.add(9.7, Mth.lerp(down, 2.75, 2.08), .2);
            near = 0; far = Mth.lerp(up, .9F, .25F); pool = Mth.lerp(up, .5F, 1.1F);
        } else if (t >= SEES) {
            // At first it is what he has always had: as much of it as a lamp is wide. And then there is no edge to it.
            float wide = k(t, SEES + 12, LIT - 4);
            about = lens[1]; near = 0; far = .96F * (1 - wide); pool = .3F + 1.6F * wide;
        }
        var window = Minecraft.getInstance().getWindow();
        float wide = window.getWidth() / (float) Math.max(1, window.getHeight()), high = (float) Math.tan(Math.toRadians(high(t) / 2));
        Vec3 way = lens[1].subtract(lens[0]).normalize(), right = way.cross(new Vec3(0, 1, 0)).normalize(), up = right.cross(way), light = about.subtract(lens[0]);
        double deep = Math.max(.1, light.dot(way));
        Gloom.draw((float) (light.dot(right) / deep / high / wide), (float) (light.dot(up) / deep / high), wide, pool, near, far);
    }
    /** The lids of an eye that hasn't been open in years: a little, and shut again, and then all the way. */
    private static void lids(GuiGraphics g, float t) {
        float s = t - SEES, open = s < 5 ? .3F * k(s, 0, 5) : s < 9 ? .3F - .24F * k(s, 5, 9) : .06F + .94F * k(s, 9, 20);
        int w = g.guiWidth(), h = g.guiHeight(), n = 32;
        for (int i = 0; i < n; i++) {
            // (Round, as a lid is: open least at the corners.)
            float x = (i + .5F) / n * 2 - 1, gap = open * (1.25F - .55F * x * x * (1 - .7F * open)) * h / 2;
            int x0 = w * i / n, x1 = w * (i + 1) / n;
            g.fill(x0, 0, x1, Math.round(h / 2F - gap), 0xFF050308);
            g.fill(x0, Math.round(h / 2F + gap), x1, h, 0xFF050308);
        }
    }

    // ------------------------------------------------------------------ what is heard

    private static void heard(int t) {
        switch (t) {
            case 6, 18 -> MomentFilm.play(SoundEvents.COPPER_HIT, .5F, .55F);
            case 28 -> MomentFilm.play(SoundEvents.GLASS_HIT, .7F, .6F);
            case BEHIND + 8 -> MomentFilm.play(SoundEvents.ARMOR_EQUIP_LEATHER.value(), .7F, .5F);
            case SITS -> MomentFilm.play(SoundEvents.WOOD_STEP, .8F, .5F);
            case FACE -> MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .25F, .5F);
            case LOOKS -> MomentFilm.play(SoundEvents.AMETHYST_BLOCK_RESONATE, .5F, .5F);
            case SEES + 12 -> MomentFilm.play(SoundEvents.ELYTRA_FLYING, .12F, .6F);
            case HATS + 6, HATS + 26 -> MomentFilm.play(SoundEvents.ARMOR_EQUIP_LEATHER.value(), .6F, .8F);
            case GOES + 16 -> MomentFilm.play(SoundEvents.WOOL_PLACE, .9F, .6F);
            // The pole goes over, and that is the last tap of it.
            case TAPS -> MomentFilm.play(SoundEvents.COPPER_HIT, .9F, .55F);
            case LENS + 4 -> MomentFilm.play(SoundEvents.AMETHYST_BLOCK_CHIME, .5F, .7F);
            default -> { }
        }
    }
    /** When the pole has gone over. */
    private static final int TAPS = GOES + 34;
}
