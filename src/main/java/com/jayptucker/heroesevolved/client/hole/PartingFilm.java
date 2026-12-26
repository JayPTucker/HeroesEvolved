package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.cutscene.FilmTurn;
import com.jayptucker.heroesevolved.endgame.LastCut;
import com.jayptucker.heroesevolved.endgame.LastCutGeometry;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Cast;
import com.jayptucker.heroesevolved.endgame.ReckoningGeometry.Who;
import com.jayptucker.heroesevolved.endgame.UndoneGeometry;
import com.jayptucker.heroesevolved.network.LastCutPayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.FilmBodies.Body;
import static com.jayptucker.heroesevolved.client.hole.UndoneFilm.now;
import static com.jayptucker.heroesevolved.client.hole.UndoneFilm.play;
import static com.jayptucker.heroesevolved.endgame.PartingGeometry.*;

/**
 * The parting on this client ({@link com.jayptucker.heroesevolved.endgame.PartingGeometry} has its beats and places): where whoever came
 * back stands and who they look at, from the blade coming out of him until nobody was ever there; who everyone else looks at
 * meanwhile; and what it sounds like. Who they are, and what is left of them, is {@link UndoneFilm}'s; the shots are
 * {@link BurstLens}'s, the light they go in {@code setpiece/UndoneArt}'s.
 */
final class PartingFilm {
    private PartingFilm() {}

    /** How far into it the film is at {@code u} on the undone ending's clock (far below 0 before it). */
    static float p(LastCutPayload cut, float u) { return u - UndoneGeometry.LEAD - cut.parts(); }

    /** The side of him Peter and Claire are on, or would be. */
    static Vec3 to(LastCutPayload cut) { return LastCutFilm.lensSide(cut).reverse(); }

    /** Where whoever came back stands, on the ground there. */
    static Vec3 stands(LastCutPayload cut, float u) {
        Vec3 at = com.jayptucker.heroesevolved.endgame.PartingGeometry.stands(cut.ground(), UndoneGeometry.behind(cut.undone(), cut.ground(), cut.facing()), cut.facing(), to(cut), u, p(cut, u));
        var level = net.minecraft.client.Minecraft.getInstance().level;
        Double top = level == null ? null : LastCut.top(level, at, cut.ground().y + 2, cut.ground().y - 2);
        return top == null ? at : new Vec3(at.x, top, at.z);
    }

    /** Whoever they answer to: Peter; Claire with only her here; the one they were with neither. */
    private static Vec3 asker(LastCutPayload cut) {
        Who who = asks(cut.company().cast());
        Entity e = who == null ? null : LastCutClient.company(who);
        return e == null ? cut.land() : e.position();
    }

    /** One tick of them, from {@code u}: where they are, and the way they are turned. */
    static void tick(LastCutPayload cut, Entity them, Body turned, float u) {
        Vec3 was = stands(cut, u), at = stands(cut, u + 1), step = new Vec3(at.x - was.x, 0, at.z - was.z);
        com.jayptucker.heroesevolved.client.effects.FilmBodies.put(them, was, at);
        them.setDeltaMovement(Vec3.ZERO);
        Vec3 him = cut.ground(), f = cut.facing();
        float p = p(cut, u), t = u - UndoneGeometry.LEAD;
        boolean walks = u > UndoneGeometry.CLEAR && step.lengthSqr() > 1e-4;
        if (them instanceof net.minecraft.world.entity.LivingEntity body) body.walkAnimation.setSpeed(walks ? (float) Math.min(1, 5.5 * step.horizontalDistance()) : 0);
        if (u < UndoneGeometry.CLEAR) {
            // Past him, at the one they were; then nothing but the blade.
            float ahead = LastCutGeometry.yaw(UndoneGeometry.behind(cut.undone(), him, f).reverse());
            var w = cut.undone().witness();
            float look = w == null ? ahead : LastCutGeometry.yaw(LastCutGeometry.facing(at, w.mark(), f));
            boolean calls = u >= UndoneGeometry.CALLS - 14 && u < UndoneGeometry.PULLS - 4;
            com.jayptucker.heroesevolved.client.effects.FilmBodies.turn(them, turned, ahead, ahead + (calls ? neck(look - ahead) : 0), calls ? 8 : 0, .3F);
            return;
        }
        // Round behind him with their eyes on him; on the one they were as they are blown back; in past him with their eyes on that one;
        // round to Peter; and back.
        float round = regards(p);
        Vec3 land = cut.stabber() < 0 ? him.add(f.scale(4)) : cut.land();
        boolean him0 = t < LastCutGeometry.BLAST;
        float at0 = toward(at, him0 ? him : land, f), then = toward(at, asker(cut), f), eyes = Mth.rotLerp(round, at0, then);
        // (Their feet go the way they walk; standing, their shoulders come most of the way round with their head.)
        float body = walks ? LastCutGeometry.yaw(step) + (him0 ? Mth.clamp(Mth.wrapDegrees(at0 - LastCutGeometry.yaw(step)), -50, 50) : 0) : Mth.rotLerp(round * .85F, at0, then);
        body = eyes - neck(Mth.wrapDegrees(eyes - body));
        // The ground is where the words are; the last of them, and the last of all, to a face.
        float pitch = p > 0 && round < .5F && p > STANDS - 8 || !him0 && p <= 0 ? 7 : 0;
        com.jayptucker.heroesevolved.client.effects.FilmBodies.turn(them, turned, body, eyes, pitch, walks ? .25F : .3F);
    }
    private static float neck(float off) { return Mth.clamp(Mth.wrapDegrees(off), -FilmTurn.NECK, FilmTurn.NECK); }
    private static float toward(Vec3 from, Vec3 to, Vec3 or) { return LastCutGeometry.yaw(LastCutGeometry.facing(from, to, or)); }

    /**
     * Who everyone else looks at, {@code p} into it: whoever came back, as they come in; Peter, as he asks it; them again; him, laughing;
     * and them, until there is nobody there. {@code beyond} is where Peter and Claire are.
     */
    static Vec3 minds(LastCutPayload cut, float p, Vec3 beyond) {
        Vec3 them = stands(cut, p + UndoneGeometry.LEAD + cut.parts());
        if (p < 5) return beyond;
        if (cut.company().cast() != Cast.NONE && p > ASKS - 3 && p < ANSWERS - 14) return beyond;
        return p > LAUGHS + 5 && p < GOES + 3 || p > NEVER + 6 ? cut.ground() : them;
    }

    /** What of it falls after {@code from} and by {@code u}. */
    static void sounds(LastCutPayload cut, float from, float u) {
        Vec3 him = cut.ground().add(0, .8, 0), them = stands(cut, u).add(0, 1, 0);
        // Out of him; and round behind him on what legs they have left.
        if (now(from, u, UndoneGeometry.PULLS + 1)) { play(him, ModSounds.KATANA_HEAVY.get(), 1.1F, 1.15F); play(him, SoundEvents.TRIDENT_HIT, .9F, 1.2F); }
        float begins = UndoneGeometry.LEAD + cut.parts();
        for (float at : new float[]{UndoneGeometry.CLEAR + 9, UndoneGeometry.CLEAR + 19, UndoneGeometry.CLEAR + 29, begins + WALKS + 6, begins + WALKS + 15, begins + WALKS + 24, begins + WALKS + 33})
            if (now(from, u, at)) { play(them, SoundEvents.STONE_STEP, .7F, .8F); play(them, SoundEvents.ARMOR_EQUIP_CHAIN.value(), .3F, .6F); }
        // His knees, and his hand.
        if (now(from, u, begins + FALLEN - 5)) { play(him, SoundEvents.PLAYER_BIG_FALL, 1.2F, .7F); play(him, SoundEvents.ARMOR_EQUIP_LEATHER.value(), 1.2F, .6F); }
        if (now(from, u, begins + FALLEN + 1)) play(him, SoundEvents.PLAYER_SMALL_FALL, 1.1F, .7F);
        // He laughs: over a breath first, and then all of it.
        if (now(from, u, begins + LAUGHS)) play(him, SoundEvents.WITCH_CELEBRATE, 1.1F, .6F);
        if (now(from, u, begins + HOWLS + 4)) play(him, SoundEvents.WITCH_CELEBRATE, 1.7F, .68F);
        if (now(from, u, begins + HOWLS + 38)) play(him, SoundEvents.WITCH_CELEBRATE, 1.3F, .58F);
        // And over it, whoever came back coming apart.
        if (now(from, u, begins + GOES)) play(them, SoundEvents.AMETHYST_BLOCK_CHIME, 2, .6F);
        for (int i = 0; i < 4; i++) if (now(from, u, begins + GOES + 8 + 8 * i)) play(them, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.6F, .75F + .2F * i);
        if (now(from, u, begins + NEVER - UndoneFilm.BLINKS)) play(them, ModSounds.TIME_BLINK.get(), 1.2F, 1.5F);
    }
}
