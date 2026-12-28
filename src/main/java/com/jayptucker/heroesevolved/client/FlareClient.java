package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.client.reborn.LastNightFilm;
import com.jayptucker.heroesevolved.flare.FlareGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import com.jayptucker.heroesevolved.network.FlarePayload.Sun;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.world.phys.Vec3;

/**
 * The solar flare as this client knows it (network/FlarePayload): the countdown runs on between the server's words from
 * the client's own clock, and the sky ({@code render/FlareSkyRenderer}), the countdown ({@code gui/FlareHudOverlay}) and
 * the heat ring ({@code gui/HudGauges.flare}) all read it here.
 */
public final class FlareClient {
    private static long elapsed, length, receivedAt;
    private static float heat, swelter;
    private static long flashAt = -1000;
    /** Whose sun it is (the old world's or the new one's), and whether these are only its signs. */
    private static Sun sun = Sun.QUIET;

    private FlareClient() {}

    public static void set(Sun sun, long elapsed, long length, float heat, boolean flash, float swelter) {
        FlareClient.sun = sun;
        FlareClient.elapsed = elapsed;
        FlareClient.length = length;
        FlareClient.heat = heat;
        FlareClient.swelter = swelter;
        var level = Minecraft.getInstance().level;
        receivedAt = level == null ? 0 : level.getGameTime();
        if (flash && level != null) flashAt = level.getGameTime();
    }

    /** Forgets it (leaving a world). */
    public static void clear() { sun = Sun.QUIET; elapsed = length = 0; heat = swelter = 0; flashAt = -1000; }

    public static boolean active() { return length > 0; }

    /** Whether the old world's countdown is on (the new world's has a clock of its own, {@link FlareWatchClient}). */
    public static boolean counting() { return active() && sun == Sun.OLD; }

    /** Whether this is the new world with its sun struck and nobody knowing what it means yet: it hangs there torn and there are lights in the sky, but nobody has said what it means. */
    public static boolean signs() { return active() && sun == Sun.SIGNS; }

    /** Whether the sun carries the scar the wave left (the new world's, from the day it struck until the flare is turned). */
    public static boolean scarred() { return active() && (sun == Sun.SIGNS || sun == Sun.NEW); }

    /** How strong the auroras are, 0 to 1: the storm's, and in the new world, never less than the signs on this night. */
    public static float auroras(float partial) {
        var level = Minecraft.getInstance().level;
        float storm = signs() ? 0 : FlareGeometry.storm(back(partial));
        // A night belongs to the day it began on, so it doesn't change at midnight.
        return (scarred() && level != null ? Math.max(storm, FlareGeometry.signs((level.getDayTime() - 6000) / 24000)) : storm);
    }

    /** Ticks of the world's day it has come, run on from the last word. */
    public static double elapsed(float partial) {
        if (!active()) return 0;
        var level = Minecraft.getInstance().level;
        double since = level == null ? 0 : Math.max(0, level.getGameTime() - receivedAt + partial);
        return Math.min(length, elapsed + Math.min(since, 200));
    }

    /** 0 at its start to 1 at its arrival; -1 with no flare. */
    public static float progress(float partial) { return active() ? (float) (elapsed(partial) / length) : -1; }

    /** How far it has come with 18 of its hours left, which is where the last night at Noonday puts it ({@code flare/FlareWatch}). */
    private static final float PUT_BACK = FlareGeometry.realTime(FlareGeometry.LAST_DAY * 18 / 24, FlareGeometry.LAST_DAY * 7);
    /** {@link #progress}, but as the end of that night shows it going back. */
    private static float back(float partial) { float now = progress(partial), night = LastNightFilm.night(partial); return night <= 0 || now < 0 ? now : Mth.lerp(night, now, PUT_BACK); }

    public static long remaining() { return active() ? Math.max(0, length - (long) elapsed(0)) : -1; }

    public static FlareGeometry.Stage stage() { return FlareGeometry.stage(progress(0)); }

    /** This player's heat gauge, 0 to 1 (past 1, burning). */
    public static float heat() { return heat; }

    /** How far the land under it has gone, 0 to 1 (flare/FlareGeometry.swelter). */
    public static float swelter() { return active() ? swelter : 0; }

    /** The sun's flash at its start and as it hits, 1 at once and fading over ten seconds. */
    public static float flash(float partial) {
        var level = Minecraft.getInstance().level;
        if (level == null) return 0;
        double age = level.getGameTime() - flashAt + partial;
        return Math.max(StrikeClient.flash(partial), age < 0 || age > 200 ? 0 : (float) (1 - age / 200));
    }

    /** Whether its sky shows where this client stands: under the sun it comes from. */
    public static boolean overhead() {
        var level = Minecraft.getInstance().level;
        return active() && level != null && level.dimension() == (sun == Sun.OLD ? Level.OVERWORLD : NewWorld.WORLD);
    }

    /**
     * How far along the flare the sun over this client looks, or -1 for a calm one ({@code render/FlareSkyRenderer}): a flare that is
     * on, its own; the new world's sun hangs struck from the day it is ({@code flare/SunStrike}), countdown or none, until it is
     * turned; and before that day it is whole, over the fall and the volume's title like anywhere else.
     */
    public static float shown(float partial) {
        float on = overhead() ? progress(partial) : -1;
        if (StrikeClient.on()) return StrikeClient.shown(on, partial);
        return scarred() && overhead() ? Math.max(FlareGeometry.WAITING, on) : on;
    }

    /**
     * How hot the sun looks, 0 to 1: its heat, from faint on its last day to all of it as it hits
     * ({@link FlareGeometry#heat}), so the sun whitens and the sky bleaches as the heat builds.
     */
    public static float hit(float progress, float flash) { return FlareGeometry.heat(progress); }

    /** How far the sun has swollen past its storm size, 0 to 1: none before the hit, eased in over the hit's flash. */
    public static float swell(float progress, float flash) { return progress >= 1 ? 1 - flash * flash : 0; }

    /** How much of the stars it puts out on its lightest night. */
    public static final float STARS_GONE = .85F;
    /** How light it makes the nights here, 0 to 1 ({@link FlareGeometry#night}): the new world's only. */
    public static float night(float partial) {
        return scarred() && overhead() ? Mth.lerp(LastNightFilm.night(partial), FlareGeometry.night(progress(partial)), FlareGeometry.night(PUT_BACK)) * (1 - TurningClient.thrown(partial)) : 0;
    }
    /** How much of a night it is where this client stands, 0 to 1. */
    private static float dark(float partial) {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : Mth.clamp(.5F - 2 * Mth.cos(level.getTimeOfDay(partial) * Mth.TWO_PI), 0, 1);
    }

    /** The sky by day, paled and warmed as its heat builds; and by night on its last day, lit from under the edge of the world. */
    public static Vec3 sky(Vec3 vanilla, float partial) {
        vanilla = StrikeClient.sky(vanilla, partial);
        if (!overhead()) return vanilla;
        float h = hit(progress(partial), flash(partial)), night = night(partial) * dark(partial);
        // (Toward plum: the gold of it stands along the horizon by itself, and the same gold over all of the sky was mud.)
        if (night > 0) vanilla = vanilla.add(new Vec3(.27, .13, .2).scale(night));
        if (h <= 0) return vanilla;
        // Toward a hot, bleached peach, as bright as the sky already is: a plain mix toward a fixed colour turned the
        // night sky mud brown under the auroras (the multiplayer check's photographs, December 2026).
        double bright = Math.max(vanilla.x, Math.max(vanilla.y, vanilla.z));
        return vanilla.lerp(new Vec3(1, .78, .5).scale(bright), Mth.clamp(h * .6F, 0, .6F));
    }

    /** The fog by day, warmed as the sky is, so the horizon does not stay blue under a bleached sky. */
    public static float[] fog(float r, float g, float b, float partial) {
        Vec3 warmed = sky(new Vec3(r, g, b), partial);
        return new float[] {(float) warmed.x, (float) warmed.y, (float) warmed.z};
    }

    /**
     * The countdown as the world's clock reads it: "2d 13h 05m" (a Minecraft day is 24 of its hours), or "" with no
     * flare.
     */
    public static String countdown() {
        long left = remaining();
        if (left < 0) return "";
        long minutes = (left * 60 + 999) / 1000;
        long days = minutes / (24 * 60), hours = minutes / 60 % 24, mins = minutes % 60;
        return days > 0 ? String.format("%dd %02dh %02dm", days, hours, mins) : String.format("%02dh %02dm", hours, mins);
    }
}
