package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.flare.FlareSky;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Kind;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;
import static com.jayptucker.heroesevolved.mirage.MirageService.*;

/**
 * A Mirage's tree outside the five keys: what each skill adds to being believed, to being found out and to coming true,
 * and the skills that sit on a key of their own (Take the Blame, Spitting Image, Vacant Lot, Further Than You Look,
 * Straight Face, Go On, Touch It).
 */
public final class MirageNodes {
    static final int BLAMED = 120, CLOSER_TICKS = 120, FACE_MOST = 40, DARES = 100, GIVES_UP = 80, HAY_EVERY = 400, HAY_WITHIN = 24;

    private static final class State {
        /** What they believed of a lie taken back, waiting for the next one; until when. */
        double kept;
        long keptUntil = -1000;
        /** The last blow they struck: whom, how hard, when. */
        UUID struck;
        float hard;
        long struckAt = -1000;
        long closerUntil = -1000, daresUntil = -1000, hayAt = -10_000;
    }
    private static final Map<UUID, State> STATES = new HashMap<>();
    /** Who has given up, until when; which boss has lost its next blow. */
    private static final Map<UUID, Long> GAVE_UP = new HashMap<>(), LOST_BLOW = new HashMap<>();
    /** Shots that went through a lie, whose it was, and which lie: what they hit next is somebody's fault (Own Goal). */
    private record Through(ServerPlayer p, long at) {}
    private static final Map<UUID, Through> THROUGH = new HashMap<>();

    private MirageNodes() {}

    private static State state(ServerPlayer p) { return STATES.computeIfAbsent(p.getUUID(), id -> new State()); }
    private static long now(LivingEntity t) { return t.level().getGameTime(); }

    // ---- The skills on a key

    static boolean canUse(ServerPlayer p, String node) {
        if (Shimmers.SHIMMERS.spent(p)) { say(p, "mirage.heroesevolved.only_light"); return false; }
        return switch (node) {
            case "take_the_blame" -> {
                State s = state(p);
                if (s.struck == null || now(p) - s.struckAt > 300) { say(p, "mirage.heroesevolved.nothing_struck"); yield false; }
                if (aimed(p, 32) == null) { say(p, "mirage.heroesevolved.nobody"); yield false; }
                yield true;
            }
            case "spitting_image", "vacant_lot" -> Buildings.canUse(p, node.equals("vacant_lot"));
            default -> true;
        };
    }
    static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case "take_the_blame" -> blame(p);
            case "spitting_image" -> Buildings.image(p);
            case "vacant_lot" -> Buildings.vacate(p);
            case "further_than_you_look" -> further(p);
            case "straight_face" -> { Casts.start(new StraightFace(p)); yield true; }
            case "go_on_touch_it" -> { state(p).daresUntil = now(p) + DARES; pose(p, ArmPose.MIRAGE_DARE, 20); show(p, Piece.MIR_DARE, p.position(), p.position().add(0, 1, 0), 1, p); sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, .7F); yield true; }
            default -> false;
        };
    }
    /** Pressed while it runs: a straight face is broken, a picture taken is put up. */
    static boolean again(ServerPlayer p, String node) { return node.equals("straight_face") && Casts.stop(p, StraightFace.class) || node.equals("spitting_image") && Buildings.take(p); }

    /** The last blow they struck was somebody else's: everybody near saw it. */
    private static boolean blame(ServerPlayer p) {
        LivingEntity on = aimed(p, 32);
        State s = state(p);
        if (on == null) return false;
        LivingEntity hurt = s.struck != null && p.serverLevel().getEntity(s.struck) instanceof LivingEntity t ? t : null;
        LivingEntity to = hurt != null && hurt != on && hurt.isAlive() ? hurt : Turncoat.beside(p, on, 12, java.util.Set.of());
        pose(p, ArmPose.MIRAGE_POINT, 16);
        if (to != null) Turncoat.blame(p, on, to, 1, true);
        for (LivingEntity t : StyleHits.foes(p, on.position(), 16)) if (t != on) Quarrel.start(p, t, on, BLAMED, 0);
        s.struck = null;
        return true;
    }

    /** They look one step nearer than they are. */
    private static boolean further(ServerPlayer p) {
        state(p).closerUntil = now(p) + CLOSER_TICKS;
        flag(p, CLOSER, true);
        pose(p, ArmPose.MIRAGE_SHOW, 14);
        sound(p, p.position(), SoundEvents.BREEZE_SLIDE, .8F, 1.4F);
        return true;
    }

    /** Standing there as if they were the lie: the blow that comes goes through, and whoever threw it falls past them. */
    static final class StraightFace extends Casts.Cast {
        StraightFace(ServerPlayer p) { super(p, NewPowers.MIRAGE); flag(p, STRAIGHT, true); pose(p, ArmPose.MIRAGE_FACE, FACE_MOST); sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .6F, .6F); }
        @Override protected boolean tick() {
            if (p.onGround()) StyleMotion.push(p, new Vec3(0, Math.min(0, p.getDeltaMovement().y), 0));
            return age < FACE_MOST;
        }
        void through(LivingEntity by) {
            show(p, Piece.MIR_THROUGH, p.position(), by.position(), 1, p);
            sound(p, p.position(), SoundEvents.BOOK_PAGE_TURN, 1.2F, .9F);
            Vec3 past = p.position().subtract(by.position()).multiply(1, 0, 1);
            past = past.lengthSqr() < .01 ? StyleHits.level(p).scale(-1) : past.normalize();
            if (!(by instanceof ServerPlayer) && !Casts.boss(by)) StyleMotion.push(by, past.scale(.95).add(0, .14, 0));
            Balance.off(p, by, 40);
            stop();
        }
        @Override protected void end() { flag(p, STRAIGHT, false); com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p); }
    }
    /** Whether a blow at them finds nobody there. */
    static boolean passes(ServerPlayer p, LivingEntity by, boolean melee) {
        StraightFace face = Casts.running(p, StraightFace.class);
        if (face != null) { face.through(by); return true; }
        if (!melee || !closer(p)) return false;
        // One step nearer than they are: a blow from more than arm's length falls short.
        double gap = by.getBoundingBox().getCenter().multiply(1, 0, 1).distanceTo(p.position().multiply(1, 0, 1)) - by.getBbWidth() * .5 - p.getBbWidth() * .5;
        if (gap < .35 || Casts.boss(by)) return false;
        show(p, Piece.MIR_SHORT, p.position(), by.position(), 1, p);
        sound(p, p.position(), SoundEvents.PLAYER_ATTACK_NODAMAGE, 1, .8F);
        Balance.off(p, by, 12);
        return true;
    }
    static boolean closer(ServerPlayer p) { State s = STATES.get(p.getUUID()); return s != null && now(p) < s.closerUntil; }

    // ---- As a lie is told and believed

    /** What they believed of the last one taken back goes into the next. */
    static double kept(ServerPlayer p) { State s = state(p); double k = now(p) < s.keptUntil ? s.kept : 0; s.kept = 0; return k; }
    static void keep(ServerPlayer p, double belief) { State s = state(p); s.kept = Math.max(s.kept, belief); s.keptUntil = now(p) + 200; }

    static void pressed(ServerPlayer p, Move move) {}

    private static boolean pairing;
    static void told(Lie l) {
        if (has(l.p, "good_enough_for_us") && (l.shape == Shape.WALL || l.shape == Shape.HOUSE || l.shape == Shape.HILL || l.shape == Shape.GROUND)) l.state |= HOLDS;
        // The flare's last days: false suns stand beside the real one, and their lies come out in pairs.
        if (pairing || !flare(l.level) || l.shape != Shape.WOLF && l.shape != Shape.GIANT && l.shape != Shape.HAND || !Belief.open(l.level, l.at)) return;
        pairing = true;
        try {
            Vec3 side = StyleHits.right(l.ahead()).scale(l.shape == Shape.WOLF ? 3.2 : 8);
            Vec3 at = ground(l.level, l.at.add(side), 3, 6, Double.NaN);
            if (Double.isNaN(at.y)) return;
            Lie twin = new Lie(l.p, l.shape, at, l.yaw);
            twin.state = l.state & ~(DRIVEN | WALKS); twin.way = l.way; twin.life = l.life;
            Lies.tellFree(l.p, twin);
        } finally { pairing = false; }
    }

    /** The first of these a foe ever sees starts out half believed. */
    static void met(Lie l, LivingEntity t) {
        Belief.Mind mind = Belief.mind(l.p, t);
        if (mind.met) return;
        mind.met = true;
        if (has(l.p, "first_impression") && !l.shape.heard()) l.surer(1.5);
    }

    static void stepped(Lie l) {
        Turncoat.believed(l);
    }

    /** Out of the Frying Pan: backing away from one of them into another, it believes them both, all the way. */
    static void backs(Lie from, LivingEntity t, Vec3 to) {
        Belief.Mind mind = Belief.mind(from.p, t);
        int before = mind.fled;
        mind.fled = from.id;
        if (before == from.id || before < 0 || !has(from.p, "out_of_the_frying_pan")) return;
        for (Lie other : Lies.of(from.p)) if (other.id == before && !other.isTrue() && !from.isTrue() && Belief.believes(t, other)) {
            other.surer(STEPS); from.surer(STEPS);
            show(from.p, Piece.MIR_BETWEEN, other.heart(), from.heart(), 1, t);
        }
    }

    /** Go On, Touch It: the next hand laid on one of theirs finds out it's true. */
    static boolean dared(Lie l, LivingEntity by) {
        State s = STATES.get(l.p.getUUID());
        if (s == null || now(l.p) >= s.daresUntil || l.shape == Shape.GROUND || l.shape == Shape.IMAGE) return false;
        s.daresUntil = -1000;
        l.belief = Math.max(l.belief, 2);
        l.clap();
        l.to = by;
        sound(l.p, l.heart(), SoundEvents.AMETHYST_CLUSTER_BREAK, 1, .6F);
        return true;
    }

    /** Everybody Knows: with five or more sure of it, it simply is. */
    static boolean everybodyKnows(Lie l) {
        if (l.age % 5 != 0 || l.steps() < 1 || l.shape.heard() || l.shape.worn() || l.shape.great() || l.shape == Shape.IMAGE || !has(l.p, "everybody_knows")) return false;
        int n = 0;
        for (LivingEntity t : l.watchers) if (Belief.believes(t, l)) n++;
        return n >= 5;
    }

    static boolean flare(Level level) { FlareSky sky = FlareSky.over(level); return sky.any() && !sky.hit() && sky.heat() > .5F; }

    /** Set on a friend's road (Redshift), it runs it: whether it is running one now. */
    static boolean onTheRoad(Lie l) { return MirageReactions.road(l); }

    // ---- As it comes true

    /** One of theirs has had its blow: what the Evolved trial counts is one that was believed all the way. */
    static void cameTrue(Lie l) { if (l.steps() >= STEPS) EvolutionTrials.advance(l.p, NewPowers.MIRAGE); }

    static void struck(Lie l, List<LivingEntity> hit) {
        if (hit.isEmpty()) return;
        if (has(l.p, "good_news")) for (LivingEntity f : Casts.friends(l.p, l.at, 8, true)) if (f.getHealth() < f.getMaxHealth()) {
            StyleOps.heal(f, 1 + .5F * l.steps());
            show(l.p, Piece.MIR_MENDS, Casts.centre(f), Casts.centre(f).add(0, 1, 0), 1, f);
        }
    }

    /** One blow of a lie's: with True to Life it strikes with whatever is on the weapon really in their hand. */
    static void strike(ServerPlayer p, LivingEntity t, double damage, Vec3 from) {
        if (!Casts.foe(p, t)) return;
        DamageSource source = new DamageSource(p.damageSources().playerAttack(p).typeHolder(), p, p) {
            @Override public Vec3 getSourcePosition() { return from; }
        };
        ItemStack held = p.getMainHandItem();
        boolean life = !held.isEmpty() && held.isEnchanted() && has(p, "true_to_life");
        StyleHits.hurt(t, source, life ? EnchantmentHelper.modifyDamage(p.serverLevel(), held, t, source, (float) damage) : (float) damage);
        if (life && t.isAlive()) EnchantmentHelper.doPostAttackEffectsWithItemSource(p.serverLevel(), t, source, held);
    }

    // ---- As it is found out

    static void fooled(Lie l, LivingEntity t, Belief.Mind mind) {
        ServerPlayer p = l.p;
        MirageReactions.fooled(l, t);
        // Once Bitten: the next real thing must be one too.
        if (has(p, "once_bitten")) {
            mind.doubts = now(t) + 40;
            if (t instanceof Mob mob && !Casts.boss(t)) mob.setTarget(null);
            show(p, Piece.MIR_DOUBTS, t.position().add(0, t.getBbHeight() + .3, 0), t.position().add(0, 3, 0), 1, t, 40);
        }
        if (mind.fooled % 3 == 0 && has(p, "three_times_fooled")) gives(p, t);
    }
    /** Fooled three times, it gives up: it stands there, believing nothing. */
    private static void gives(ServerPlayer p, LivingEntity t) {
        if (Casts.boss(t)) { LOST_BLOW.put(t.getUUID(), now(t) + 400); }
        else {
            int ticks = t instanceof ServerPlayer ? 20 : GIVES_UP;
            Captives.hold(p, t, Captives.How.HELD, t instanceof ServerPlayer ? 40 : GIVES_UP);
            GAVE_UP.put(t.getUUID(), now(t) + ticks);
        }
        show(p, Piece.MIR_GIVES_UP, t.position(), t.position().add(0, 1, 0), 1, t, GIVES_UP);
        sound(p, t.position(), SoundEvents.VILLAGER_NO, .8F, .5F);
    }
    static boolean gaveUp(LivingEntity t) { Long until = GAVE_UP.get(t.getUUID()); return until != null && now(t) < until; }

    /** Whether {@code t} takes this Mirage for a lie just now, and won't strike. */
    static boolean doubts(LivingEntity t, ServerPlayer p) { return has(p, "once_bitten") && now(t) < Belief.mind(p, t).doubts; }
    static boolean losesBlow(LivingEntity t) { Long until = LOST_BLOW.get(t.getUUID()); if (until == null) return false; LOST_BLOW.remove(t.getUUID()); return now(t) < until; }

    /** Struck while it was off its feet: the shimmer it cost comes home (Red-Handed). */
    static void redHanded(ServerPlayer p, LivingEntity t) { if (has(p, "red_handed")) Shimmers.SHIMMERS.fetch(p); }

    // ---- Shots and blows

    /** A shot has gone through a lie: whatever it hits now, somebody will be blamed for it. */
    static void through(Lie l, Projectile shot, LivingEntity by) { if (has(l.p, "own_goal")) THROUGH.put(shot.getUUID(), new Through(l.p, now(by))); }
    static void hitBy(Projectile shot, LivingEntity t) {
        Through w = THROUGH.remove(shot.getUUID());
        if (w == null || !(shot.getOwner() instanceof LivingEntity by) || by == t || !Casts.foe(w.p, t) || !Casts.foe(w.p, by)) return;
        Quarrel.start(w.p, t, by, 160, 0);
        for (LivingEntity o : StyleHits.foes(w.p, t.position(), 8)) if (o != by) Quarrel.start(w.p, o, by, 100, 0);
        show(w.p, Piece.MIR_BETWEEN, Casts.centre(by), Casts.centre(t), 1, by);
    }

    /** Remembers a blow they struck themselves, so somebody else can have done it. */
    static void struckBy(ServerPlayer p, LivingEntity t, float damage) {
        State s = state(p);
        s.struck = t.getUUID(); s.hard = damage; s.struckAt = now(p);
    }

    /** Out of Nowhere: from behind a front of theirs, the first blow or shot is a critical one. Spends it. */
    static boolean fromNowhere(ServerPlayer p, LivingEntity t) {
        if (!Lies.any() || !has(p, "out_of_nowhere")) return false;
        for (Lie l : Lies.of(p)) if (l.shape.kind == Kind.FRONT && l.picture != null && !l.picture.hides.isEmpty() && !l.shot && l.watchers.contains(t)
                && (l.picture.between(p.getEyePosition(), t.getEyePosition()) || Lies.house(p) == l)) { l.shot = true; return true; }
        return false;
    }

    // ---- Haystack

    /** A heap of hay that wasn't there, under whoever is about to die of a fall. Once every 20 seconds. */
    static boolean haystack(LivingEntity t, float damage) {
        if (damage < t.getHealth() + t.getAbsorptionAmount() || !(t instanceof ServerPlayer) && !(t instanceof net.minecraft.world.entity.TamableAnimal)) return false;
        for (var pool : Shimmers.SHIMMERS.pools()) {
            ServerPlayer p = pool.player;
            if (p.level() != t.level() || p != t && !Allies.allied(p, t) || p.distanceToSqr(t) > HAY_WITHIN * HAY_WITHIN || !wields(p) || !has(p, "haystack")) continue;
            State s = state(p);
            if (now(p) - s.hayAt < HAY_EVERY) continue;
            s.hayAt = now(p);
            show(p, Piece.MIR_HAY, t.position(), t.position().add(0, 1, 0), 1.4, null);
            sound(p, t.position(), SoundEvents.GRASS_BREAK, 1.6F, .6F); sound(p, t.position(), SoundEvents.WOOL_FALL, 1.6F, .7F);
            return true;
        }
        return false;
    }

    // ---- Every tick

    static void tick(ServerPlayer p) {
        State s = state(p);
        if (flagged(p, CLOSER) && !closer(p)) flag(p, CLOSER, false);
        if (s.kept > 0 && now(p) >= s.keptUntil) s.kept = 0;
        MirageFinds.tick(p);
    }
    static void tick(MinecraftServer server) {
        long now = server.overworld().getGameTime();
        MirageReactions.tick(server);
        Buildings.tick(server);
        if (now % 100 != 0) return;
        GAVE_UP.values().removeIf(until -> now > until + 40); LOST_BLOW.values().removeIf(until -> now > until + 40); THROUGH.values().removeIf(w -> now > w.at + 100);
    }

    static void forget(ServerPlayer p) { STATES.remove(p.getUUID()); Buildings.forget(p); }
    static void clear() { STATES.clear(); GAVE_UP.clear(); LOST_BLOW.clear(); THROUGH.clear(); Buildings.clear(); }
}
