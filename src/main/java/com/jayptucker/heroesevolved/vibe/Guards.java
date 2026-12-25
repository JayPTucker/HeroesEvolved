package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.ProjectileRanges;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Breach Guard: a round door that eats what comes at it and gives it back. A viber carries one at a time ({@link #CARRIED}:
 * in front of them, run behind, or turned on whoever just missed) and can leave another standing ({@link #LEFT}). What a guard
 * takes is only counted: it comes back out as one heavy wave, harder for each. Whoever fired is found out: their beat is known.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Guards {
    enum Mode { FACE, RUN, TURN, LEFT }
    static final float WIDE = 2.1F;
    static final int FACE = 70, RUN = 40, TURN = 34, LEFT_TICKS = 120, LET_GO = 24, MOST = 5;

    private static final class Guard {
        final ServerPlayer owner; final ServerLevel level;
        Mode mode; long started, until; float width = VibeGeometry.GUARD_WIDTH; int stored;
        Vec3 center, normal;
        LivingEntity foe;
        final Set<UUID> met = new HashSet<>();
        Guard(ServerPlayer owner, Mode mode, int ticks) { this.owner = owner; this.level = owner.serverLevel(); this.mode = mode; started = level.getGameTime(); until = started + ticks; hold(); }
        /** Carried, it goes where they face; left standing, it stays. */
        void hold() {
            if (mode == Mode.LEFT && center != null) return;
            normal = StyleHits.level(owner);
            center = owner.position().add(0, owner.isCrouching() ? 1 : 1.23, 0).add(normal.scale(1.48));
        }
        Vec3 from() { return mode == Mode.LEFT ? center : owner.getEyePosition(); }
    }
    private static final Map<UUID, Guard> CARRIED = new HashMap<>(), LEFT = new HashMap<>();

    private Guards() {}

    static boolean press(ServerPlayer p, Press how, int tier) {
        return switch (how) {
            case TAP -> face(p);
            case SPRINT -> {
                if (busy(p)) yield false;
                put(new Guard(p, Mode.RUN, RUN));
                yield true;
            }
            case SNEAK -> leave(p);
            case AIR -> { Casts.start(new Under(p)); yield true; }
            case DODGE -> turn(p, tier);
        };
    }

    private static boolean busy(ServerPlayer p) { return CARRIED.containsKey(p.getUUID()) && !VibeBreaches.fail(p, "guard_empty"); }

    private static boolean face(ServerPlayer p) {
        if (busy(p)) return false;
        put(new Guard(p, Mode.FACE, FACE));
        Casts.start(new Keep(p));
        return true;
    }
    private static void put(Guard g) {
        CARRIED.put(g.owner.getUUID(), g);
        VibeMoves.flag(g.owner, VibeMoves.GUARDING, true);
        VibeMoves.pose(g.owner, ArmPose.VIBE_GUARD, 14);
        VibeMoves.sound(g.owner, g.owner.position(), ModSounds.VIBE_BREACH.get(), .65F, 1.58F);
        show(g);
    }

    /** Still held, it opens as wide as a doorway and stays up for as long as they hold it. */
    static final class Keep extends VibeMoves.Shake {
        Keep(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            Guard g = CARRIED.get(p.getUUID());
            if (g == null || g.mode != Mode.FACE || !Press.held(p, VibeMoves.Move.GUARD.key)) return false;
            if (age < Press.HOLD) return true;
            g.width = Math.min(WIDE, g.width + .16F);
            g.until = now(p) + LET_GO;
            OverexertionService.drain(p, PowerBalance.drain("vibe_breach_guard", 6) / 20);
            return true;
        }
    }

    /** A guard of their own is left where it is, or a new one set in front of the friend they look at. */
    private static boolean leave(ServerPlayer p) {
        LivingEntity friend = null;
        double best = .96;
        for (LivingEntity t : p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(16), t -> t != p && t.isAlive() && Allies.allied(p, t))) {
            double dot = Casts.centre(t).subtract(p.getEyePosition()).normalize().dot(p.getLookAngle());
            if (dot > best) { best = dot; friend = t; }
        }
        Guard g = new Guard(p, Mode.LEFT, LEFT_TICKS);
        if (friend != null) g.center = friend.position().add(0, 1.23, 0).add(g.normal.scale(1.4));
        plant(p, g);
        return true;
    }
    private static void plant(ServerPlayer p, Guard g) {
        Guard old = LEFT.remove(p.getUUID());
        if (old != null) shut(old);
        g.width = WIDE;
        LEFT.put(p.getUUID(), g);
        VibeMoves.pose(p, ArmPose.VIBE_PLANT, 14);
        VibeMoves.sound(p, g.center, ModSounds.VIBE_BREACH.get(), .8F, 1.3F);
        show(g);
    }
    /** Shift on the key while one is up: it stays here, with whatever is in it. */
    public static boolean plant(ServerPlayer p) {
        Guard g = CARRIED.remove(p.getUUID());
        if (g == null) return false;
        Casts.stop(p, Keep.class);
        VibeMoves.flag(p, VibeMoves.GUARDING, false);
        VibeMoves.unpose(p, ArmPose.VIBE_GUARD);
        g.hold(); g.mode = Mode.LEFT; g.started = now(p); g.until = g.started + LEFT_TICKS; g.met.clear();
        plant(p, g);
        return true;
    }

    /** Whatever they just threw comes out behind them, and so does the next. */
    private static boolean turn(ServerPlayer p, int tier) {
        LivingEntity foe = VibeMoves.attacker(p, 32);
        if (foe == null) return face(p);
        CARRIED.remove(p.getUUID());
        Guard g = new Guard(p, Mode.TURN, TURN);
        g.foe = foe;
        put(g);
        behind(p, g.center, foe, 4 + tier);
        return true;
    }
    private static void behind(ServerPlayer p, Vec3 taken, LivingEntity foe, double damage) {
        Vec3 toward = p.position().subtract(foe.position()).multiply(1, 0, 1);
        toward = toward.lengthSqr() < 1e-4 ? StyleHits.level(p).reverse() : toward.normalize();
        Vec3 out = Casts.centre(foe).subtract(toward.scale(foe.getBbWidth() * .5 + 1.4)).add(0, .2, 0);
        VibeMoves.show(p, Piece.VIBE_FIST, taken, out, 2, foe);
        VibeMoves.sound(p, out, ModSounds.VIBE_SHUT.get(), .9F, 1.4F);
        Beats.Blow blow = Beats.strike(p, foe, damage, Beats.sure(p), true);
        if (blow.landed() && !blow.through()) StyleHits.shove(foe, toward.scale(.8).add(0, .2, 0));
    }

    /** Under their own feet: they fall in, and step out of an upright one on the ground. */
    static final class Under extends VibeMoves.Shake {
        Under(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (age == 1) { VibeMoves.pose(p, ArmPose.VIBE_SCOOP, 80); StyleMotion.cushion(p, 90); }
            if (p.onGround() || p.isInWater()) { VibeMoves.unpose(p, ArmPose.VIBE_SCOOP); return false; }
            Vec3 ground = StyleOps.ground(p.serverLevel(), p.position());
            double down = p.getY() - ground.y, pace = Math.max(.4, -VibeMoves.pace(p).y);
            if (down > pace * 2 + 1.2 || down < 0 || ground.equals(p.position())) return age < 80;
            Vec3 way = StyleHits.level(p), at = null;
            for (double d : new double[]{2.4, 1.6, .8, 0}) {
                Vec3 there = StyleOps.ground(p.serverLevel(), ground.add(way.scale(d)).add(0, 1, 0)).add(0, .01, 0);
                if (Math.abs(there.y - ground.y) < 1.6 && VibeBreaches.clear(p, p.serverLevel(), VibeBreaches.dimensions(p).makeBoundingBox(there))) { at = there; break; }
            }
            if (at == null) return false;
            Doors.quick(p, p.position().subtract(0, .4, 0), new Vec3(0, -1, 0), at.subtract(way.scale(.5)).add(0, 1.1, 0), way);
            VibeMoves.pose(p, ArmPose.VIBE_STRIDE, 12);
            VibeBreaches.slip(p, at, way.scale(.22), 5);
            p.resetFallDistance();
            return false;
        }
    }

    // ---- Giving back

    /** The free second press: everything it took comes out along their look. Give It Back Twice: and again. */
    static boolean giveBack(AbilityUseContext c) { return giveBack(c.player()); }
    static boolean giveBack(ServerPlayer p) {
        Guard g = CARRIED.get(p.getUUID());
        if (g == null || g.stored == 0 || !VibeService.ready(p)) return false;
        g.hold();
        close(p);
        VibeMoves.pose(p, ArmPose.VIBE_RETURN, VibeGeometry.RETURN_TICKS + 14);
        Beats.Moment m = Beats.moment(p);
        pour(p, g, m, 0);
        if (VibeMoves.has(p, "give_it_back_twice")) VibeMoves.after(p, 8, () -> pour(p, g, m.certain(), 0));
        return true;
    }
    private static void pour(ServerPlayer p, Guard g, Beats.Moment m, int delay) {
        Vec3 aim = p.getLookAngle(), hand = VibeGeometry.hand(p, aim, 1, false);
        Vec3 end = VibeGeometry.clip(p, hand, hand.add(aim.scale(ProjectileRanges.VIBE_PALM)));
        // The rings it took fly from the guard into the palm first; the wave leaves as they arrive.
        VibeMoves.show(p, Piece.VIBE_RETURN, g.center, end, g.stored, p);
        VibeService.heavyWave(p, hand, end, .65F + g.stored * .14F, 5 + g.stored * 2, delay + VibeGeometry.RETURN_TICKS, m);
    }

    /** Shuts the one they carry. */
    static boolean close(ServerPlayer p) {
        Guard g = CARRIED.remove(p.getUUID());
        if (g == null) return false;
        VibeMoves.flag(p, VibeMoves.GUARDING, false);
        VibeMoves.unpose(p, ArmPose.VIBE_GUARD);
        VibeMoves.show(p, Piece.VIBE_GUARD_CLOSE, g.center, g.center.add(g.normal), g.width, p);
        return true;
    }
    /** One left standing gives back what it took as it goes. */
    private static void shut(Guard g) {
        VibeMoves.show(g.owner, Piece.VIBE_GUARD_CLOSE, g.center, g.center.add(g.normal), g.width, null);
        if (g.stored == 0 || !VibeService.active(g.owner)) return;
        Vec3 end = VibeGeometry.clip(g.owner, g.center, g.center.add(g.normal.scale(ProjectileRanges.VIBE_PALM)));
        for (int i = 0; i < (VibeMoves.has(g.owner, "give_it_back_twice") ? 2 : 1); i++)
            VibeService.heavyWave(g.owner, g.center, end, .65F + g.stored * .14F, 5 + g.stored * 2, i * 8, Beats.sure(g.owner));
    }

    private static void show(Guard g) {
        VibeMoves.show(g.owner, Piece.VIBE_GUARD, g.center, g.center.add(g.normal), g.width + g.stored * 4, g.mode == Mode.LEFT ? null : g.owner);
    }

    // ---- Taking

    static boolean hasGuard() { return !CARRIED.isEmpty() || !LEFT.isEmpty(); }
    static int stored(ServerPlayer p) { Guard g = CARRIED.getOrDefault(p.getUUID(), LEFT.get(p.getUUID())); return g == null ? -1 : g.stored; }
    static boolean standing(ServerPlayer p) { return LEFT.containsKey(p.getUUID()); }
    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }
    private static List<Guard> all() { return Stream.concat(CARRIED.values().stream(), LEFT.values().stream()).toList(); }

    /** Whether a guard takes this shot on its way from {@code from} to {@code to}; asked for every step, however fast it flies. */
    public static boolean intercept(ServerLevel level, Entity shot, Vec3 from, Vec3 to) {
        if (!hasGuard() || shot.isRemoved() || !(shot instanceof Projectile) && !PowerWeapons.isBullet(shot)) return false;
        for (Guard g : all()) if (g.level == level && intercept(g, shot, from, to)) return true;
        return false;
    }
    private static boolean intercept(Guard g, Entity shot, Vec3 from, Vec3 to) {
        ServerPlayer p = g.owner;
        if (!VibeService.active(p) || now(p) >= g.until) return false;
        Entity source = shot instanceof Projectile projectile ? projectile.getOwner() : null;
        if (source instanceof LivingEntity living && !VibeService.hostile(p, living)) return false;
        g.hold();
        if (g.mode != Mode.LEFT && to.subtract(from).dot(g.normal) >= -.0001) return false;
        Vec3 hit = VibeGeometry.crossing(from, to, g.center, g.normal, g.width, VibeGeometry.PORTAL_HEIGHT);
        if (hit == null) hit = VibeGeometry.crossing(from, to, g.center, g.normal.reverse(), g.width, VibeGeometry.PORTAL_HEIGHT);
        if (hit == null || VibeGeometry.clip(p, from, hit).distanceToSqr(hit) > .0025 || VibeGeometry.clip(p, g.from(), g.center).distanceToSqr(g.center) > .0025) return false;
        g.stored = Math.min(MOST, g.stored + 1);
        shot.discard();
        VibeMoves.show(p, Piece.VIBE_HIT, hit, hit.add(g.normal), .7F, null);
        VibeMoves.sound(p, hit, ModSounds.VIBE_SHUT.get(), .45F, 1.7F);
        // Whoever fired it has given themselves away.
        if (source instanceof LivingEntity shooter) {
            Beats.feel(p, shooter);
            if (g.mode == Mode.TURN) { g.stored--; behind(p, hit, shooter, 5 + VibeMoves.tier(p)); }
        }
        show(g);
        EvolutionTrials.advance(p, ModAbilities.VIBE_ID);
        return true;
    }

    /** Swallow Whole: a blast in front of it never reaches whoever is behind it. */
    @SubscribeEvent public static void blast(ExplosionEvent.Detonate event) {
        if (!hasGuard() || !(event.getLevel() instanceof ServerLevel level)) return;
        Vec3 at = event.getExplosion().center();
        for (Guard g : all()) {
            if (g.level != level || !VibeMoves.has(g.owner, "swallow_whole") || at.distanceToSqr(g.center) > 9 * 9) continue;
            double side = Math.signum(at.subtract(g.center).dot(g.normal));
            if (side <= 0 && g.mode != Mode.LEFT) continue;
            boolean took = event.getAffectedEntities().removeIf(e -> e instanceof LivingEntity t && (t == g.owner || Allies.allied(g.owner, t)) && sheltered(g, t.position(), side));
            event.getAffectedBlocks().removeIf(b -> sheltered(g, Vec3.atCenterOf(b), side));
            if (!took) continue;
            g.stored = Math.min(MOST, g.stored + 2);
            VibeMoves.show(g.owner, Piece.VIBE_HIT, g.center, g.center.add(g.normal), 1.5, null);
            VibeMoves.sound(g.owner, g.center, ModSounds.VIBE_COLLAPSE.get(), .8F, 1.5F);
            show(g);
        }
    }
    private static boolean sheltered(Guard g, Vec3 at, double side) {
        Vec3 off = at.subtract(g.center);
        return off.dot(g.normal) * side < 0 && off.lengthSqr() < 6 * 6;
    }

    /** Whoever walks into one: run behind, it puts them at the viber's back; with Swallow Whole, a charge goes in and comes out elsewhere. */
    private static void meet(Guard g) {
        boolean run = g.mode == Mode.RUN;
        if (!run && !VibeMoves.has(g.owner, "swallow_whole")) return;
        ServerPlayer p = g.owner;
        for (LivingEntity t : StyleHits.foes(p, g.center, g.width + 1.2)) {
            Vec3 off = Casts.centre(t).subtract(g.center);
            double ahead = off.dot(g.normal);
            if (g.met.contains(t.getUUID()) || Math.abs(ahead) > t.getBbWidth() * .5 + (run ? .9 : .45) || off.subtract(g.normal.scale(ahead)).multiply(1, 0, 1).length() > g.width + .2) continue;
            // A charge is somebody coming on at it, not somebody standing there.
            if (!run && t.getDeltaMovement().multiply(1, 0, 1).dot(g.normal) * Math.signum(ahead) > -.05) continue;
            g.met.add(t.getUUID());
            if (WrongDoor.immovable(t)) { Beats.feel(p, t); continue; }
            Vec3 out = null;
            if (run) for (double d : new double[]{2.6, 1.8, 3.4}) {
                Vec3 there = StyleOps.ground(p.serverLevel(), p.position().subtract(g.normal.scale(d)).add(0, 1, 0)).add(0, .02, 0);
                if (Math.abs(there.y - p.getY()) < 3 && VibeBreaches.clear(t, p.serverLevel(), t.getDimensions(t.getPose()).makeBoundingBox(there))) { out = there; break; }
            }
            if (out == null) out = run ? WrongDoor.away(p, t) : Doors.away(p, t);
            if (out == null) continue;
            Doors.send(p, t, out);
            Beats.strike(p, t, 3 + VibeMoves.tier(p), Beats.moment(p), false);
        }
    }

    static void tick(MinecraftServer server) {
        for (Guard g : all()) {
            ServerPlayer p = g.owner;
            if (p.server != server) continue;
            boolean left = g.mode == Mode.LEFT;
            if (!VibeService.active(p) || !left && !VibeService.ready(p) || p.serverLevel() != g.level || now(p) >= g.until) {
                if (left) { LEFT.remove(p.getUUID(), g); shut(g); } else close(p);
                continue;
            }
            g.hold();
            meet(g);
            if ((now(p) - g.started) % 8 != 0) continue;
            show(g);
            if (!left) VibeMoves.pose(p, ArmPose.VIBE_GUARD, 12);
        }
    }
    static void forget(ServerPlayer p) { CARRIED.remove(p.getUUID()); LEFT.remove(p.getUUID()); }
    static void clear() { CARRIED.clear(); LEFT.clear(); }
}
