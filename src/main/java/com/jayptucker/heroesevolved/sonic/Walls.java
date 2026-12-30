package com.jayptucker.heroesevolved.sonic;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.invisibility.Pane;
import com.jayptucker.heroesevolved.invisibility.PaneSolids;
import com.jayptucker.heroesevolved.network.SoundWallPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Hands;
import com.jayptucker.heroesevolved.sonic.SonicMoves.Move;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.sonic.SonicMoves.*;

/**
 * Wall of Sound: rings that stand still along a line. Shots go back the way they came, and no foe gets across
 * ({@code invisibility/PaneSolids} is what's in their way). It can be pushed, stood on, taken along while they run, sung as a wall of
 * quiet that nothing's heard through, or put up for just one blow.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Walls {
    public enum Kind {
        STANDS, AHEAD, FLOOR, QUIET, ROUND, BLOW;
        /** It goes about with whoever sang it. */
        public boolean carried() { return this == AHEAD || this == ROUND; }
        /** Shots come back off it. */
        boolean turns() { return this == STANDS || this == AHEAD || this == ROUND || this == BLOW; }
        /** It's in a foe's way. */
        public boolean solid() { return this == STANDS || this == QUIET || this == FLOOR; }
    }
    public static final class Wall {
        private static int next;
        public final int id = next++;
        public final ServerPlayer owner;
        public final ServerLevel level;
        public Kind kind;
        /** The foot of it, in the middle; which way it faces; how wide it is. */
        public Vec3 at, normal;
        public final double width;
        final long born;
        long until, told = -1000, rolling = -1;
        Vec3 from;
        boolean gone;
        final Set<UUID> struck = new HashSet<>();
        /** Which ring of which note has come back off it already. */
        final Set<Long> echoed = new HashSet<>();
        Wall(ServerPlayer owner, Kind kind, Vec3 at, Vec3 normal, double width, int ticks) {
            this.owner = owner; this.level = owner.serverLevel(); this.kind = kind; this.at = at; this.normal = normal; this.width = width;
            this.born = Notes.now(owner); this.until = born + ticks;
        }
        public boolean rolling() { return rolling >= 0; }
        double high() { return kind == Kind.BLOW ? 2 : SonicGeometry.WALL_HIGH; }
    }
    private static final List<Wall> ALL = new ArrayList<>();
    private static final Set<UUID> STRUNG = new HashSet<>();
    private Walls() {}

    public static List<Wall> standing() { return ALL; }
    /** What's in {@code who}'s way: a floor of it holds anybody up but a foe, and the rest stop a foe ({@code invisibility/PaneSolids}). */
    public static List<PaneSolids.Solid> solids(LivingEntity who) {
        if (ALL.isEmpty()) return List.of();
        List<PaneSolids.Solid> out = new ArrayList<>();
        for (Wall w : ALL) if (w.level == who.level() && w.kind.solid() && !w.rolling() && SonicService.canHit(w.owner, who) != (w.kind == Kind.FLOOR)) out.add(solid(w.kind, w.at, w.normal, w.width));
        return out;
    }
    public static PaneSolids.Solid solid(Kind kind, Vec3 at, Vec3 normal, double width) {
        return kind == Kind.FLOOR ? new PaneSolids.Solid(Pane.Kind.LIFT, at, new Vec3(0, 1, 0), width, .2, true)
                : new PaneSolids.Solid(Pane.Kind.SLIDE, at.add(0, SonicGeometry.WALL_HIGH / 2, 0), normal, width, SonicGeometry.WALL_HIGH, true);
    }
    static List<Wall> theirs(ServerPlayer p) { return ALL.stream().filter(w -> w.owner == p).toList(); }
    static Wall one(ServerPlayer p, Kind kind) { for (Wall w : ALL) if (w.owner == p && w.kind == kind) return w; return null; }

    static boolean press(ServerPlayer p, Press how) {
        Vec3 way = forward(p);
        switch (how) {
            case TAP -> {
                boolean round = has(p, SonicSkills.IN_THE_ROUND);
                Wall w = round ? up(p, Kind.ROUND, p.position(), way, SonicGeometry.ROUND * 2, SonicGeometry.WALL_TICKS)
                        : up(p, Kind.STANDS, SonicGeometry.base(p.level(), SonicGeometry.wallAt(p.position().add(0, .3, 0), way), 3), way, SonicGeometry.WALL, SonicGeometry.WALL_TICKS);
                pose(p, ArmPose.SONIC_WALL, 16);
                if (!round) Casts.start(new Pushing(p, w));
            }
            case SPRINT -> {
                up(p, Kind.AHEAD, SonicGeometry.wallAt(p.position(), way), way, SonicGeometry.WALL, SonicGeometry.WALL_TICKS);
                pose(p, ArmPose.SONIC_AHEAD, 12);
            }
            case AIR -> {
                up(p, Kind.FLOOR, p.position().add(0, -.25, 0), new Vec3(0, 1, 0), SonicGeometry.FLOOR, SonicGeometry.WALL_TICKS);
                p.resetFallDistance();
                com.jayptucker.heroesevolved.combat.StyleMotion.push(p, p.getDeltaMovement().multiply(.4, 0, .4));
                com.jayptucker.heroesevolved.combat.StyleMotion.cushion(p, 30);
                pose(p, ArmPose.SONIC_PRESS, 14);
            }
            case SNEAK -> {
                up(p, Kind.QUIET, SonicGeometry.base(p.level(), SonicGeometry.wallAt(p.position().add(0, .3, 0), way), 3), way, SonicGeometry.WALL, SonicGeometry.WALL_TICKS);
                pose(p, ArmPose.SONIC_HUSH, 26);
            }
            case DODGE -> {
                LivingEntity t = attacker(p, 6);
                Vec3 to = t == null ? way : t.position().subtract(p.position()).multiply(1, 0, 1);
                to = to.lengthSqr() < .01 ? way : to.normalize();
                up(p, Kind.BLOW, p.position().add(to.scale(.95)), to, 1.6, SonicGeometry.ONE_BLOW);
                pose(p, ArmPose.SONIC_SHOVE, 12);
            }
        }
        return true;
    }
    private static Wall up(ServerPlayer p, Kind kind, Vec3 at, Vec3 normal, double width, int ticks) {
        // One of each: a second is the first, moved.
        for (Wall w : theirs(p)) if (w.kind == kind || kind == Kind.STANDS && w.kind == Kind.AHEAD || kind == Kind.AHEAD && w.kind == Kind.STANDS) end(w, false);
        Wall w = new Wall(p, kind, at, normal, width, ticks);
        ALL.add(w);
        tell(w);
        if (kind == Kind.QUIET) sound(p, at, SoundEvents.SCULK_SHRIEKER_SHRIEK, .25F, 2);
        else { SonicService.voice(p, true); sound(p, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, .8F); Notes.voice(p); }
        return w;
    }
    static void end(Wall w, boolean broken) {
        if (w.gone) return;
        w.gone = true;
        ALL.remove(w);
        send(w, SoundWallPayload.gone(w.id, broken));
    }
    private static void tell(Wall w) {
        long now = Notes.now(w.owner);
        w.told = now;
        send(w, new SoundWallPayload(w.id, w.owner.getId(), w.kind.ordinal() | (w.rolling() ? SoundWallPayload.ROLLING : 0), w.at, w.normal, (float) w.width, (int) (w.until - now), (int) (now - w.born), 0));
    }
    private static void send(Wall w, SoundWallPayload what) {
        for (ServerPlayer v : w.level.players()) {
            if (v.connection == null || v.position().distanceToSqr(w.at) > 96 * 96) continue;
            try { PacketDistributor.sendToPlayer(v, what.foe(v != w.owner && SonicService.canHit(w.owner, v))); } catch (RuntimeException ignored) { /* A game test's fake player. */ }
        }
    }

    /** The key again while one's standing in front of them: off it goes, for nothing. */
    static boolean again(ServerPlayer p) {
        Wall w = one(p, Kind.STANDS);
        if (w == null || w.rolling() || Press.of(p) != Press.TAP || w.at.distanceToSqr(p.position()) > 64 || w.at.subtract(p.position()).dot(forward(p)) < 0) return false;
        push(w);
        return true;
    }
    static void push(Wall w) {
        ServerPlayer p = w.owner;
        // It goes the way they're facing, whichever side of it they're on.
        if (w.normal.dot(forward(p)) < 0) w.normal = w.normal.scale(-1);
        w.rolling = Notes.now(p); w.from = w.at; w.until = w.rolling + SonicGeometry.WALL_ROLLS + 1;
        tell(w);
        pose(p, ArmPose.SONIC_SHOVE, 12);
        SonicService.voice(p, true);
        sound(p, w.at, SoundEvents.WARDEN_SONIC_BOOM, .5F, 1.6F);
    }
    /** The key's still down when it's up: they mean to push it. */
    private static final class Pushing extends Hands {
        final Wall w;
        Pushing(ServerPlayer p, Wall w) { super(p); this.w = w; }
        @Override protected boolean tick() {
            if (w.gone || !held(Move.WALL)) return false;
            if (age < Press.HOLD) return true;
            push(w);
            return false;
        }
    }

    // ---- Every tick
    static void tick(long now) {
        if (ALL.isEmpty()) { STRUNG.clear(); return; }
        for (Wall w : List.copyOf(ALL)) if (!w.gone) each(w, now);
    }
    private static void each(Wall w, long now) {
        ServerPlayer p = w.owner;
        if (p.isRemoved() || !p.isAlive() || p.level() != w.level || !mine(p) || now >= w.until) { end(w, false); return; }
        if (w.kind == Kind.ROUND) { w.at = p.position(); w.normal = forward(p); }
        if (w.kind == Kind.AHEAD) {
            w.normal = forward(p); w.at = SonicGeometry.wallAt(p.position(), w.normal);
            // They've stopped, and it stays where it's got to.
            if (!p.isSprinting() && now - w.born > 4) { w.kind = Kind.STANDS; w.at = SonicGeometry.base(w.level, w.at.add(0, .3, 0), 3); tell(w); }
        }
        if (w.rolling()) {
            Vec3 next = SonicGeometry.rolled(w.from, w.normal, now - w.rolling);
            BlockPos in = BlockPos.containing(next.add(0, 1.2, 0));
            if (!w.level.getBlockState(in).getCollisionShape(w.level, in).isEmpty()) {
                SonicGeometry.show(w.level, Piece.SONIC_LANDING, w.at, w.at, 3, null);
                sound(p, w.at, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.2F, .7F);
                end(w, true);
                return;
            }
            w.at = SonicGeometry.base(w.level, next.add(0, .6, 0), 3);
        }
        if (w.kind.turns() || w.rolling()) shots(w, now);
        if (w.kind.turns() && w.kind != Kind.BLOW || w.rolling()) bodies(w, now);
        if (w.kind == Kind.QUIET && now % 5 == 0) quiet(w);
        if (w.kind.turns() && has(p, SonicSkills.ECHO)) echoes(w);
        if (now % 20 == 0 && w.kind != Kind.QUIET) sound(p, w.at, SoundEvents.AMETHYST_BLOCK_RESONATE, .5F, .7F);
        if (now - w.told >= (w.kind.carried() ? 40 : 60)) tell(w);
    }
    /** How far off the wall a place is (in front is more than nothing), or NaN if it's past the end of it. */
    private static double off(Wall w, Vec3 at, double slack) {
        double up = at.y - w.at.y;
        if (up < -.6 - slack || up > w.high() + slack) return Double.NaN;
        Vec3 d = at.subtract(w.at).multiply(1, 0, 1);
        if (w.kind == Kind.ROUND) return d.length() - SonicGeometry.ROUND;
        return Math.abs(d.dot(new Vec3(-w.normal.z, 0, w.normal.x))) > w.width / 2 + slack ? Double.NaN : d.dot(w.normal);
    }
    private static void shots(Wall w, long now) {
        ServerPlayer p = w.owner;
        for (Projectile s : w.level.getEntitiesOfClass(Projectile.class, new AABB(w.at, w.at).inflate(w.width / 2 + 4, 5, w.width / 2 + 4), s -> s.getOwner() != p)) {
            Vec3 v = s.getDeltaMovement();
            if (v.lengthSqr() < .02) continue;
            double here = off(w, s.position(), .3), then = off(w, s.position().add(v.scale(1.2)), .6);
            if (Double.isNaN(here) || Double.isNaN(then)) continue;
            boolean across = here * then <= 0 || Math.abs(here) < .8;
            if (!across) continue;
            if (Notes.friendly(p, s)) { if (has(p, SonicSkills.SYMPATHETIC)) strum(p, s); continue; }
            Vec3 out = w.kind == Kind.ROUND ? s.position().subtract(w.at).multiply(1, 0, 1).normalize() : w.normal.scale(here >= 0 ? 1 : -1);
            double toward = v.dot(out);
            if (toward >= 0 && !w.rolling()) continue;
            s.setDeltaMovement(w.rolling() ? w.normal.scale(Math.max(1.2, v.length())) : v.subtract(out.scale(2 * toward)).scale(1.1));
            s.hurtMarked = true;
            s.setOwner(p);
            sound(p, s.position(), SoundEvents.AMETHYST_BLOCK_HIT, 1, 1.6F);
            Notes.put(Note.once(p, Note.Kind.ECHO, s.position()));
            if (w.kind == Kind.BLOW) { end(w, true); return; }
        }
    }
    /** Sympathetic Strings: a friend's shot goes through, and it's come out half as fast and half as hard again. */
    static void strum(ServerPlayer p, Projectile s) {
        if (!STRUNG.add(s.getUUID())) return;
        s.setDeltaMovement(s.getDeltaMovement().scale(1.5));
        s.hurtMarked = true;
        if (s instanceof AbstractArrow arrow) arrow.setBaseDamage(arrow.getBaseDamage() * 1.5);
        SonicGeometry.show(p.serverLevel(), Piece.NOTE_STOPS, s.position(), s.position().add(s.getDeltaMovement().normalize()), .6, s);
        sound(p, s.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, 1.8F);
    }
    private static void bodies(Wall w, long now) {
        ServerPlayer p = w.owner;
        for (LivingEntity t : w.level.getEntitiesOfClass(LivingEntity.class, new AABB(w.at, w.at).inflate(w.width / 2 + 2, 4, w.width / 2 + 2), t -> t != p && t.isAlive() && SonicService.canHit(p, t))) {
            double d = off(w, t.position().add(0, .5, 0), .3);
            if (Double.isNaN(d)) continue;
            if (w.rolling()) {
                if (d < -1.4 || d > 1.6) continue;
                if (w.struck.add(t.getUUID())) SonicService.hit(p, t, 4 + tier(p));
                if (!Casts.boss(t)) StyleHits.shove(t, w.normal.scale(SonicGeometry.WALL_SPEED + .25).add(0, .08, 0));
                continue;
            }
            if (Math.abs(d) > .9 + t.getBbWidth() / 2 || now % 10 != 0) continue;
            Vec3 out = w.kind == Kind.ROUND ? t.position().subtract(w.at).multiply(1, 0, 1) : w.normal.scale(d >= -.2 ? 1 : -1);
            out = out.lengthSqr() < .01 ? w.normal : out.normalize();
            SonicService.hit(p, t, 1.5F + .4F * tier(p));
            Casts.move(t, out.scale(.75).add(0, .16, 0));
        }
    }
    /** A ring that reaches the wall comes back off it, twice as hard. */
    private static void echoes(Wall w) {
        for (Note n : Notes.theirs(w.owner)) {
            if (n.kind == Note.Kind.ECHO || n.kind == Note.Kind.THEIRS || n.on == w.owner && w.kind == Kind.ROUND) continue;
            double far = n.base.subtract(w.at).horizontalDistance() - (w.kind == Kind.ROUND ? SonicGeometry.ROUND : 0);
            for (int i = 0; i < n.out; i++) {
                if (Math.abs(n.radii[i] - far) > SonicGeometry.SPEED * Math.max(1, n.rate) || !w.echoed.add((long) n.id << 20 | n.which[i])) continue;
                Note back = Note.once(w.owner, Note.Kind.ECHO, w.at.add(0, 1, 0));
                back.loud = n.loud * 2;
                Notes.put(back);
                sound(w.owner, w.at, SoundEvents.AMETHYST_BLOCK_CHIME, .8F, .9F);
            }
        }
        if (w.echoed.size() > 400) w.echoed.clear();
    }

    // ---- The wall of quiet
    /** Whoever's hunting somebody through it has lost them: they can't hear them any more. */
    private static void quiet(Wall w) {
        for (Mob m : w.level.getEntitiesOfClass(Mob.class, new AABB(w.at, w.at).inflate(24, 8, 24), m -> m.getTarget() != null && SonicService.canHit(w.owner, m)))
            if (crosses(w, m.getEyePosition(), m.getTarget().getEyePosition())) { m.setTarget(null); m.getNavigation().stop(); }
    }
    private static boolean crosses(Wall w, Vec3 from, Vec3 to) { return crosses(w.at, w.normal, w.width, from, to); }
    /** Whether the way from one place to another goes through a wall standing at {@code at}. */
    public static boolean crosses(Vec3 at, Vec3 normal, double width, Vec3 from, Vec3 to) {
        double a = from.subtract(at).dot(normal), b = to.subtract(at).dot(normal);
        if (a * b > 0) return false;
        Vec3 on = from.lerp(to, a == b ? 0 : a / (a - b)).subtract(at);
        return on.y > -1 && on.y < SonicGeometry.WALL_HIGH + 1 && Math.abs(on.dot(new Vec3(-normal.z, 0, normal.x))) <= width / 2 + .5;
    }
    /** Whether there's a wall of quiet between two places: nothing's heard through it. */
    public static boolean hushes(Level level, Vec3 from, Vec3 to) {
        for (Wall w : ALL) if (w.kind == Kind.QUIET && w.level == level && crosses(w, from, to)) return true;
        return false;
    }
    /** Whether {@code by} can't go after {@code to}: there's a wall of quiet between them, and it isn't on the wall's side. */
    public static boolean muffles(LivingEntity by, LivingEntity to) {
        if (ALL.isEmpty() || by.level() != to.level() || Casts.boss(by)) return false;
        for (Wall w : ALL) if (w.kind == Kind.QUIET && w.level == by.level() && SonicService.canHit(w.owner, by) && crosses(w, by.getEyePosition(), to.getEyePosition())) return true;
        return false;
    }
    /** Whether a cry goes through a wall of the singer's own (Feedback Loop). */
    static boolean through(ServerPlayer p, Vec3 from, Vec3 to) {
        for (Wall w : theirs(p)) if (w.kind == Kind.STANDS && crosses(w, from, to)) return true;
        return false;
    }

    /** Just wide enough for one blow, and it rings back. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void blow(LivingIncomingDamageEvent event) {
        if (ALL.isEmpty() || !(event.getEntity() instanceof ServerPlayer p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        Wall w = one(p, Kind.BLOW);
        Entity by = event.getSource().getEntity(), what = event.getSource().getDirectEntity();
        if (w == null || !(by instanceof LivingEntity t) || t == p || what == null || !SonicService.canHit(p, t)) return;
        Vec3 from = what.position().subtract(p.position()).multiply(1, 0, 1);
        if (from.lengthSqr() > .01 && from.normalize().dot(w.normal) < .2) return;
        event.setCanceled(true);
        end(w, true);
        pose(p, ArmPose.SONIC_ANSWER, 12);
        SonicGeometry.show(w.level, Piece.SONIC_COUNTER_ANSWER, w.at.add(0, 1.2, 0), middle(t), 1, p);
        sound(p, w.at, SoundEvents.BELL_BLOCK, 1.2F, 1.5F);
        Notes.voice(p);
        if (what instanceof Projectile s) { s.discard(); }
        // What they threw comes back as hard as it went, up to a point.
        SonicService.hit(p, t, Math.clamp(event.getAmount(), 3, 5 + tier(p)));
        Casts.move(t, w.normal.scale(.9).add(0, .3, 0));
    }

    static void takeDown() { for (Wall w : List.copyOf(ALL)) end(w, false); }
    static void forget(ServerPlayer p) { theirs(p).forEach(w -> end(w, false)); }
    static void clear() { ALL.clear(); STRUNG.clear(); }
}
