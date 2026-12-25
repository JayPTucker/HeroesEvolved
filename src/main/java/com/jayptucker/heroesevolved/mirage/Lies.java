package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.mirage.MirageGeometry.Kind;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/** Every lie that is out: telling one, what meets them (hands, shots, looks), and who is sent what. */
public final class Lies {
    private static final List<Lie> ALL = new ArrayList<>();
    /** How far off a lie is drawn. */
    private static final double SEEN = 96;

    private Lies() {}

    // ---- Asking

    public static boolean any() { return !ALL.isEmpty(); }
    public static List<Lie> of(ServerPlayer p) { List<Lie> out = new ArrayList<>(); for (Lie l : ALL) if (l.p == p && !l.ended()) out.add(l); return out; }
    static List<Lie> all() { return List.copyOf(ALL); }
    public static List<Lie> in(Level level) { List<Lie> out = new ArrayList<>(); for (Lie l : ALL) if (l.level == level && !l.ended()) out.add(l); return out; }
    /** How many of a Mirage's shimmers are out in a lie somebody believes: what the heat waits for. */
    static double believed(ServerPlayer p) { double n = 0; for (Lie l : ALL) if (l.p == p && !l.ended() && l.shimmer != null) n += Math.min(1, l.belief / 1.0); return n; }

    /** The one they look at within {@code range}: nearest the middle of the view, or the nearest of all if none is there. */
    static Lie looked(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        return of(p).stream().filter(l -> !l.isTrue() && l.heart().distanceTo(p.position()) <= range)
                .max(Comparator.comparingDouble(l -> l.heart().subtract(eye).normalize().dot(look) + l.belief * .02 - l.heart().distanceTo(eye) * .002)).orElse(null);
    }

    // ---- Telling

    /** Tells it: a shimmer goes with it, and what was believed of the last one taken back starts it off. Null with no shimmer left. */
    static Lie tell(ServerPlayer p, Lie l) {
        boolean heat = Shimmers.SHIMMERS.surging(p);
        l.shimmer = Shimmers.SHIMMERS.take(p);
        if (l.shimmer == null && !heat) { say(p, "mirage.heroesevolved.none_left"); return null; }
        return tellFree(p, l);
    }
    /** The same, for one that costs no shimmer: a trick of the moment, a Signature's. */
    static Lie tellFree(ServerPlayer p, Lie l) {
        boolean heat = Shimmers.SHIMMERS.surging(p);
        l.belief = Math.min(Belief.cap(l), Math.max(l.belief, Belief.starts(p, l.at) + MirageNodes.kept(p)));
        if (heat) { l.state |= HEATED; l.belief = STEPS; }
        ALL.add(l);
        Casts.start(l);
        l.watch();
        watch(l);
        sound(p, l.at, SoundEvents.BREEZE_IDLE_GROUND, .5F, 1.5F);
        MirageNodes.told(l);
        if (heat && !l.shape.great()) l.clap();
        return l;
    }

    // ---- How they go

    static void stepped(Lie l) {
        MirageNodes.stepped(l);
        sound(l.p, l.heart(), SoundEvents.AMETHYST_BLOCK_RESONATE, .55F, .6F + .16F * l.steps());
        l.again();
        tell(l);
    }
    static void trued(Lie l) {
        sound(l.p, l.at, SoundEvents.WARDEN_HEARTBEAT, 1.1F, 1.5F);
        tell(l);
    }
    static void shaken(Lie l, LivingEntity by) {
        show(l.p, Piece.MIR_SHAKEN, l.heart(), by == null ? l.heart().add(0, 1, 0) : Casts.centre(by), 1, null);
        sound(l.p, l.heart(), SoundEvents.BOOK_PAGE_TURN, .8F, .8F);
        l.again(); tell(l);
    }
    static void gone(Lie l, int how) {
        ALL.remove(l);
        LiePayload gone = LiePayload.gone(l.id, how);
        for (ServerPlayer v : l.seen) send(v, gone);
        l.seen.clear();
        if (how == LiePayload.FOUND) sound(l.p, l.heart(), SoundEvents.BOOK_PAGE_TURN, 1.3F, .7F);
        else if (how == LiePayload.TAKEN) sound(l.p, l.heart(), SoundEvents.BREEZE_IDLE_GROUND, .3F, 1.8F);
        GiveGround.repath(l);
        Shimmers.SHIMMERS.sync(l.p, true);
    }

    // ---- The world meeting them

    static void tick(MinecraftServer server) {
        if (ALL.isEmpty()) { GiveGround.tick(server); return; }
        long now = server.overworld().getGameTime();
        if (now % 10 == 0) for (Lie l : List.copyOf(ALL)) watch(l);
        for (Lie l : List.copyOf(ALL)) {
            if (l.picture != null && l.age % 20 == 10 && !l.picture.painted && l.picture.spoiled(l.level)) { l.end(LiePayload.FADED); continue; }
            shots(l);
        }
        for (ServerLevel level : server.getAllLevels()) for (ServerPlayer p : level.players()) if (p.swinging && p.swingTime == 0) swung(p);
        GiveGround.tick(server);
        if (now % 200 == 0) Belief.sweep(server.overworld().getGameTime());
    }

    /** Arrows go straight through, and shake a step out of it. One of the foes' own that then hits a friend is blamed on whoever shot it (Own Goal). */
    private static void shots(Lie l) {
        if (!l.ended() && l.isTrue() && l.is(SOLID)) { stopped(l); return; }
        if (l.ended() || l.isTrue() || l.age < FORMS || l.shape.heard() || l.shape.worn() || l.shape.great()) return;
        List<AABB> body = l.body();
        if (body.isEmpty()) return;
        AABB all = body.getFirst();
        for (AABB box : body) all = all.minmax(box);
        for (Projectile shot : l.level.getEntitiesOfClass(Projectile.class, all.inflate(4))) {
            if (l.ended()) return;
            Vec3 to = shot.position(), from = new Vec3(shot.xo, shot.yo, shot.zo);
            if (from.distanceToSqr(to) < .01 || shot.tickCount < 1) continue;
            boolean meets = false;
            for (AABB box : body) meets |= box.contains(to) || box.clip(from, to).isPresent();
            if (!meets || shot.getPersistentData().getInt("heroesevolved_lie") == l.id) continue;
            shot.getPersistentData().putInt("heroesevolved_lie", l.id);
            LivingEntity by = shot.getOwner() instanceof LivingEntity e ? e : null;
            if (by != null && !l.owner(by)) MirageNodes.through(l, shot, by);
            l.shaken(by != null && Casts.foe(l.p, by) ? by : null);
        }
    }

    /** A house that is true for now is a wall to a foe's shot, from outside; its own side's go through. */
    private static void stopped(Lie l) {
        if (l.picture == null || l.age - l.trueAt < SHADOW) return;
        List<AABB> body = l.body();
        AABB all = body.getFirst();
        for (AABB box : body) all = all.minmax(box);
        for (Projectile shot : l.level.getEntitiesOfClass(Projectile.class, all.inflate(4))) {
            if (!(shot.getOwner() instanceof LivingEntity by) || !Casts.foe(l.p, by)) continue;
            Vec3 to = shot.position(), from = new Vec3(shot.xo, shot.yo, shot.zo);
            if (from.distanceToSqr(to) < .01 || all.deflate(.8).contains(from)) continue;
            for (AABB box : body) {
                var on = box.clip(from, to);
                if (on.isEmpty()) continue;
                show(l.p, com.jayptucker.heroesevolved.styles.Piece.MIR_KNOCK, on.get(), on.get().add(from.subtract(to).normalize()), 1, null);
                sound(l.p, on.get(), net.minecraft.sounds.SoundEvents.WOOD_HIT, 1.2F, .7F);
                shot.discard();
                break;
            }
        }
    }

    /** An enemy player's swing that meets one: they have found it out. */
    static void swung(ServerPlayer who) {
        Vec3 eye = who.getEyePosition(), end = eye.add(who.getLookAngle().scale(who.entityInteractionRange() + .6));
        Lie hit = null; double least = 1e9;
        for (Lie l : ALL) {
            if (l.ended() || l.isTrue() || l.level != who.level() || l.owner(who) || l.age < FORMS) continue;
            for (AABB box : l.body()) {
                var at = box.contains(eye) ? java.util.Optional.of(eye) : box.clip(eye, end);
                if (at.isPresent() && at.get().distanceToSqr(eye) < least) { least = at.get().distanceToSqr(eye); hit = l; }
            }
        }
        if (hit != null && Casts.foe(hit.p, who)) hit.hand(who);
    }

    /** Whether there is a front that {@code mob} believes in, standing in this block of its way. Asked by {@code mixin/FalseFrontPathMixin} for every step a path tries. */
    public static boolean blocks(Mob mob, int x, int y, int z) {
        if (ALL.isEmpty()) return false;
        int wide = Math.max(1, net.minecraft.util.Mth.floor(mob.getBbWidth() + 1)), high = Math.max(1, net.minecraft.util.Mth.floor(mob.getBbHeight() + 1));
        for (Lie l : ALL) {
            if (l.level != mob.level() || l.ended()) continue;
            if (l.picture != null && !l.picture.stops.isEmpty()) {
                if (Math.abs(l.at.x - x) > 14 || Math.abs(l.at.z - z) > 14 || !Belief.believes(mob, l)) continue;
                for (int i = 0; i < wide; i++) for (int j = 0; j < high; j++) for (int k = 0; k < wide; k++) if (l.picture.blocks(x + i, y + j, z + k)) return true;
            } else if (l.shape.keep > 0 && Belief.believes(mob, l) && !GiveGround.brave(mob)) {
                // Nor will it go nearer to something with teeth than it already is.
                double there = Math.hypot(l.at.x - x - .5, l.at.z - z - .5), keep = keep(l);
                if (there < keep && there < flat(mob.position(), l.at) - .4) return true;
            }
        }
        return false;
    }
    /** How far foes keep from it: six blocks from a giant, three from a wolf. */
    static double keep(Lie l) { return l.shape.keep * (l.is(BIG) ? 1.5 : 1) * (l.shape == Shape.GIANT ? tall(l.state) / 12.5 : 1); }

    /** Whether something false stands between {@code mob} and what it is trying to see ({@code mixin/FalseFrontSightMixin}). */
    public static boolean hides(Mob mob, net.minecraft.world.entity.Entity what) {
        if (ALL.isEmpty()) return false;
        Vec3 from = mob.getEyePosition(), to = what.getEyePosition();
        for (Lie l : ALL) if (l.level == mob.level() && !l.ended() && l.picture != null && !l.picture.hides.isEmpty() && l.at.distanceToSqr(from) < 48 * 48 && Belief.believes(mob, l) && l.picture.between(from, to)) return true;
        return false;
    }

    /** Whether {@code p} is standing in the middle of a house of their own. */
    static Lie house(ServerPlayer p) { for (Lie l : ALL) if (l.p == p && !l.ended() && l.shape == Shape.HOUSE && flat(l.at, p.position()) < l.picture.wide * .5 - .4 && Math.abs(p.getY() - l.at.y) < 2.5) return l; return null; }

    // ---- Who is told what

    static void watch(Lie l) {
        for (ServerPlayer v : l.level.players()) {
            double far = v.position().distanceToSqr(l.at.x, v.getY(), l.at.z);
            if (far < SEEN * SEEN && l.seen.add(v)) send(v, l.payload(v));
            else if (far > (SEEN + 12) * (SEEN + 12) && l.seen.remove(v)) send(v, LiePayload.gone(l.id, LiePayload.QUIET));
        }
        l.seen.removeIf(v -> v.isRemoved() || v.level() != l.level);
    }
    /** All of it again, to everyone who has it. */
    static void tell(Lie l) { for (ServerPlayer v : l.seen) send(v, l.payload(v)); }
    /** Everything they told, said again to their own screen: the heat has come, or gone. */
    static void mine(ServerPlayer p) { for (Lie l : ALL) if (l.p == p && l.seen.contains(p)) send(p, l.payload(p)); }

    static void send(ServerPlayer viewer, LiePayload payload) {
        if (viewer.connection == null) return;
        try { PacketDistributor.sendToPlayer(viewer, payload); } catch (RuntimeException ignored) { /* a game test's player has nobody behind it */ }
    }

    static void forget(ServerPlayer p) {
        for (Lie l : of(p)) l.end(LiePayload.FADED);
        for (Lie l : ALL) { l.seen.remove(p); l.watchers.remove(p); }
    }
    static void clear() { ALL.clear(); GiveGround.clear(); }
    static boolean friend(ServerPlayer p, LivingEntity t) { return t == p || Allies.allied(p, t); }
    static int out(ServerPlayer p, Kind kind) { int n = 0; for (Lie l : ALL) if (l.p == p && !l.ended() && l.shape.kind == kind) n++; return n; }
}
