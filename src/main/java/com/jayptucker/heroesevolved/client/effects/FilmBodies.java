package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.client.effects.intro.MomentFilm;
import com.jayptucker.heroesevolved.cutscene.FilmTurn;
import com.jayptucker.heroesevolved.mixin.LerpAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everybody in a film, turned as the film has them, on every screen alike: the player whose screen it is and all the others.
 *
 * <p>A film once turned only its own player's head, and left everybody else's to their own game. But that is only right while
 * their game plays the same film: a hand on the mouse turned their head in everybody's, and whoever had skipped it looked round
 * and walked about in it, with their body left facing where the film had put it (the user, December 23, 2026: "their heads were
 * facing the wrong direction, but their bodies were facing the right direction"). So a film says who is in it and what each of
 * them looks at ({@link MomentFilm.Reel#cast}, {@code looks}, {@code stands}), and every screen turns all of them the same way.
 * For the player whose screen it is that is their own look too, and their game tells the server.</p>
 */
public final class FilmBodies {
    /** Ticks into a film by which everybody has been put where they stand for it. */
    private static final int SETTLED = 10;
    /** How far off that somebody has gone off on their own: from where they were left standing, and from where the film moves them. */
    private static final double STEPS = .3, LOOSE = 1.25;
    /** How much of the way round a body comes in a tick: the game's own. */
    private static final float FOLLOWS = .3F;

    /** Where somebody was last had, and which way their body, their head and their eyes were turned. */
    public static class Body {
        public Vec3 at;
        public float body, head, pitch;
        public Body(Vec3 at, float yaw) { this.at = at; body = head = yaw; }
    }

    private static final class Held extends Body {
        final Player who;
        /** Which way the server had them turned as the film took them, and the last it had said of that by then. */
        final float head0, pitch0;
        final double toHead, toPitch;
        /** Where they stood once they had been put there; and whether they have left it since. */
        @Nullable Vec3 spot;
        boolean strayed;
        /** How far off their mark they are still drawn, on the way back to it. */
        Vec3 off = Vec3.ZERO;

        Held(Player who) {
            super(who.position(), who.getYRot());
            this.who = who;
            LerpAccess said = (LerpAccess) who;
            toHead = said.heroes$toHead();
            toPitch = said.heroes$toPitch();
            head0 = said.heroes$headSteps() > 0 ? (float) toHead : who.getYHeadRot();
            pitch0 = who.lerpTargetXRot();
        }
    }

    private static final Map<Integer, Held> HELD = new HashMap<>();
    private static @Nullable Object film;

    private FilmBodies() {}

    // ------------------------------------------------------------------ a film's people

    /** One tick of {@code reel} on this screen, {@code t} ticks in: everybody in it is where it has them, and turned as it has them. */
    public static void hold(MomentFilm.Reel reel, int t) {
        take(reel);
        List<Player> cast = reel.cast();
        if (cast.isEmpty()) return;
        LocalPlayer own = Minecraft.getInstance().player;
        // (A film has places for only so many, but everybody watching it is somewhere in it.)
        Set<Player> all = new LinkedHashSet<>(cast);
        if (own != null) all.add(own);
        for (Player p : all) {
            if (p.isSpectator() || !p.isAlive()) continue;
            Held h = held(p);
            if (h.spot == null) h.spot = reel.placed(p);
            boolean known = h.spot != null;
            if (t >= SETTLED && !known) h.spot = p.position();
            if (p != own && (t >= SETTLED || known)) stand(h, reel.stands(p, t), reel.stands(p, t + 1));
            Vec3 to = reel.looks(p, t);
            if (to != null) look(h, to, reel.quick(p, t));
        }
    }

    /** Whichever of {@code ids} are players this screen has. */
    public static List<Player> players(@Nullable Level level, List<Integer> ids) {
        List<Player> all = new ArrayList<>();
        if (level != null) for (int id : ids) if (id >= 0 && level.getEntity(id) instanceof Player p && !all.contains(p)) all.add(p);
        return all;
    }

    /** Whichever players this screen has within {@code reach} of {@code at}. */
    public static List<Player> round(Vec3 at, double reach) {
        List<Player> all = new ArrayList<>();
        Level level = Minecraft.getInstance().level;
        if (level != null) for (Player p : level.players()) if (p.position().distanceToSqr(at) < reach * reach || spot(p) != null) all.add(p);
        return all;
    }

    /** Where {@code who} stood as the film on now began, or null before they have been put there (or with none). */
    public static @Nullable Vec3 spot(Player who) {
        Held h = HELD.get(who.getId());
        return h == null || h.who != who ? null : h.spot;
    }

    /** {@code who} looks at {@code to}, on this screen: a tick's worth of the way round to it, in {@code by}'s keeping until it lets go. */
    public static void look(Object by, Player who, Vec3 to, float quick) {
        take(by);
        look(held(who), to, quick);
    }

    /** {@code by} has them no longer: whoever isn't this screen's own player goes back to how the server has them. */
    public static void let(Object by) { if (film == by) take(null); }

    private static void take(@Nullable Object by) {
        if (film == by) return;
        film = by;
        HELD.values().forEach(FilmBodies::free);
        HELD.clear();
    }

    private static Held held(Player who) {
        Held h = HELD.get(who.getId());
        if (h == null || h.who != who) HELD.put(who.getId(), h = new Held(who));
        return h;
    }

    /**
     * Somebody who has skipped it has their own feet back, and it isn't over for the others: on their screens they stay where the
     * film has them. ({@code null}: it leaves that to the game.)
     */
    private static void stand(Held h, @Nullable Vec3 now, @Nullable Vec3 next) {
        if (now == null) return;
        Vec3 step = next == null ? Vec3.ZERO : next.subtract(now);
        // (Whoever is only on their way there is some ticks behind it.)
        if (!h.strayed && h.who.position().subtract(now).horizontalDistance() > (now == h.spot ? STEPS : LOOSE + 8 * step.horizontalDistance())) {
            h.strayed = true;
            h.at = h.who.position();
            h.off = h.at.subtract(now);
            // (From further than a step or two it is a cut.)
            if (h.off.length() > 3) { h.at = now; h.off = Vec3.ZERO; }
        }
        if (!h.strayed) return;
        h.off = h.off.lengthSqr() < 1e-4 ? Vec3.ZERO : h.off.scale(.6);
        now = now.add(h.off);
        put(h.who, h.at, now);
        h.who.setDeltaMovement(Vec3.ZERO);
        h.who.walkAnimation.setSpeed(FilmTurn.walks(step) ? Math.min(1, (float) step.horizontalDistance() * 4) : 0);
        h.at = now;
    }

    private static void look(Held h, Vec3 to, float quick) {
        Player p = h.who;
        Vec3 way = to.subtract(p.getEyePosition());
        float yaw = FilmTurn.yaw(way), pitch = FilmTurn.pitch(way);
        // A cut: there is nothing to turn from.
        if (quick >= 1) { h.body = h.head = yaw; h.pitch = pitch; }
        turn(p, h, FilmTurn.body(h.body, yaw, p.position().subtract(p.xo, p.yo, p.zo)), yaw, pitch, quick, FOLLOWS);
    }

    /** Back to how the server has them: what it has said since the film took them, or how they were then if it has said nothing. */
    private static void free(Held h) {
        Player p = h.who;
        if (p instanceof LocalPlayer || p.isRemoved() || p.level() != Minecraft.getInstance().level) return;
        LerpAccess said = (LerpAccess) p;
        float head = said.heroes$toHead() == h.toHead ? h.head0 : (float) said.heroes$toHead(), pitch = said.heroes$toPitch() == h.toPitch ? h.pitch0 : (float) said.heroes$toPitch();
        Vec3 at = h.strayed ? new Vec3(said.heroes$toX(), said.heroes$toY(), said.heroes$toZ()) : new Vec3(p.lerpTargetX(), p.lerpTargetY(), p.lerpTargetZ());
        p.lerpTo(at.x, at.y, at.z, head, pitch, 3);
        p.lerpHeadTo(head, 3);
    }

    // ------------------------------------------------------------------ one body

    /** {@code e} goes from {@code was} to {@code at} through this tick's frames. */
    public static void put(Entity e, Vec3 was, Vec3 at) {
        e.setPos(at);
        e.xo = e.xOld = was.x;
        e.yo = e.yOld = was.y;
        e.zo = e.zOld = was.z;
    }

    /** Turns {@code e} a tick's worth of the way ({@code quick}, 0 to 1) to face {@code body} and look along {@code head} and {@code pitch}. */
    public static void turn(Entity e, Body c, float body, float head, float pitch, float quick) { turn(e, c, body, head, pitch, quick, quick); }

    /** The same, its body no quicker than {@code follows}. */
    private static void turn(Entity e, Body c, float body, float head, float pitch, float quick, float follows) {
        float b = FilmTurn.round(c.body, body, follows, 24), h = FilmTurn.round(c.head, head, quick, 20), p = c.pitch + (pitch - c.pitch) * quick;
        // Never further round than a neck goes, however the two of them got there.
        b = h + Mth.clamp(Mth.wrapDegrees(b - h), -FilmTurn.NECK, FilmTurn.NECK);
        e.setYRot(h);
        e.yRotO = c.head;
        e.setXRot(p);
        e.xRotO = c.pitch;
        if (e instanceof LivingEntity living) {
            living.yHeadRot = h;
            living.yHeadRotO = c.head;
            living.yBodyRot = b;
            living.yBodyRotO = c.body;
        }
        c.body = b;
        c.head = h;
        c.pitch = p;
    }
}
