package com.jayptucker.heroesevolved.vibe;

import com.jayptucker.heroesevolved.ability.PowerDamage;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Same Wavelength (Dimensional Sight, December 2026; it took the slot of Deep Read, now Read the Vibe's Rank III
 * reward). The viber tunes two foes to one note: the one they aim at and the foe nearest it. For
 * {@code VibeGeometry.TUNE_TICKS} both are marked as if read, and {@code TUNE_SHARE} of every blow either takes (at most
 * {@code TUNE_CAP}) rings down the string into the other, landing when the ring arrives ({@code VibeGeometry.pulseTicks},
 * the timing the blast's own rings keep). A second press (free) plucks the string: both are struck
 * {@code PLUCK_TICKS} later, as Reverb's gesture pulls the hands apart, and the note breaks.
 *
 * <p>The share is sent from Vibe's own damage hook ({@code events/VibeEvents}); a shared blow is never shared back
 * ({@link #sharing}). Links keep their {@code ServerPlayer} and tick from {@link VibeService#tick}.
 */
public final class SameWavelength {
    private static final class Link {
        final ServerPlayer owner;
        final ServerLevel level;
        final LivingEntity a, b;
        final int tier;
        final long until;
        long shown;

        Link(ServerPlayer owner, LivingEntity a, LivingEntity b, int tier, long until) {
            this.owner = owner;
            this.level = owner.serverLevel();
            this.a = a;
            this.b = b;
            this.tier = tier;
            this.until = until;
        }

        LivingEntity other(LivingEntity one) { return one == a ? b : one == b ? a : null; }
    }

    /** A blow on its way down the string, or a pluck on its way to both. */
    private record Ring(ServerPlayer owner, ServerLevel level, List<LivingEntity> targets, float damage, long due) {}

    private static final Map<UUID, Link> LINKS = new HashMap<>();
    private static final List<Ring> RINGS = new ArrayList<>();
    /** While a shared blow or a pluck lands, so it is not shared again. */
    private static boolean sharing;

    private SameWavelength() {}

    /** The first of the two: the foe aimed at. */
    static LivingEntity aim(ServerPlayer p) {
        return Targeting.livingEntityInSight(p, VibeGeometry.TUNE_RANGE, t -> VibeService.hostile(p, t));
    }

    /** The second: the foe nearest the first, within {@code TUNE_SPAN} of it. */
    static LivingEntity partner(ServerPlayer p, LivingEntity first) {
        double span = VibeGeometry.TUNE_SPAN;
        return first.level().getEntitiesOfClass(LivingEntity.class, first.getBoundingBox().inflate(span),
                        e -> e != first && e != p && e.isAlive() && e.distanceTo(first) <= span && VibeService.hostile(p, e))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(first))).orElse(null);
    }

    /** Whether there are two foes to tune, explaining why not. */
    static boolean canTune(ServerPlayer p) {
        if (!VibeService.ready(p)) return false;
        LivingEntity first = aim(p);
        if (first == null) return VibeBreaches.fail(p, "tune_nobody");
        if (partner(p, first) == null) return VibeBreaches.fail(p, "tune_alone");
        return true;
    }

    /** The press: the two are tuned to one note and marked. */
    static boolean tune(AbilityUseContext c) {
        ServerPlayer p = c.player();
        LivingEntity a = aim(p);
        LivingEntity b = a == null ? null : partner(p, a);
        if (b == null) return false;
        Link old = LINKS.remove(p.getUUID());
        if (old != null) slack(old);
        Link link = new Link(p, a, b, c.abilityLevel(), now(p) + VibeGeometry.TUNE_TICKS);
        LINKS.put(p.getUUID(), link);
        VibeSight.mark(p, a, VibeGeometry.TUNE_TICKS);
        VibeSight.mark(p, b, VibeGeometry.TUNE_TICKS);
        ArmPosePayload.show(p, ArmPose.VIBE_READ, 18);
        show(link, 1);
        StyleOps.sound(link.level, center(a), ModSounds.VIBE_ECHO.get(), .7F, 1.25F);
        StyleOps.sound(link.level, center(b), ModSounds.VIBE_ECHO.get(), .7F, 1.25F);
        return true;
    }

    /** The free second press: the string is plucked, both are struck as the hands part, and the note breaks. */
    static boolean pluck(ServerPlayer p) {
        Link link = LINKS.remove(p.getUUID());
        if (link == null) return false;
        ArmPosePayload.show(p, ArmPose.VIBE_REVERB, VibeGeometry.PLUCK_TICKS + 12);
        SetPiecePayload.sendSeeded(link.level, Piece.VIBE_TUNED_PLUCK, center(link.a), center(link.b), 1, link.a, 0, link.b.getId());
        StyleOps.sound(link.level, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .9F, 1.4F);
        RINGS.add(new Ring(p, link.level, List.of(link.a, link.b), VibeGeometry.pluckDamage(link.tier),
                now(p) + VibeGeometry.PLUCK_TICKS));
        return true;
    }

    /** From Vibe's damage hook: a blow on one of a tuned pair rings down the string into the other. */
    public static void struck(LivingEntity victim, float damage) {
        if (sharing || damage <= 0 || LINKS.isEmpty()) return;
        for (Link link : List.copyOf(LINKS.values())) {
            LivingEntity other = link.other(victim);
            if (other == null || !other.isAlive() || other.level() != victim.level()) continue;
            float share = Math.min(VibeGeometry.TUNE_CAP, damage * VibeGeometry.TUNE_SHARE);
            double distance = center(victim).distanceTo(center(other));
            int travel = VibeGeometry.pulseTicks(distance);
            SetPiecePayload.send(link.level, Piece.VIBE_TUNED_PULSE, center(victim), center(other), 1, other);
            RINGS.add(new Ring(link.owner, link.level, List.of(other), share, now(link.owner) + travel));
        }
    }

    /** Whether a shared blow or a pluck is landing now (so Vibe's damage hook leaves it alone). */
    public static boolean sharing() { return sharing; }

    static void tick(MinecraftServer server) {
        if (!RINGS.isEmpty()) {
            for (Ring ring : List.copyOf(RINGS)) {
                if (ring.level.getServer() != server || ring.level.getGameTime() < ring.due) continue;
                RINGS.remove(ring);
                land(ring);
            }
        }
        if (LINKS.isEmpty()) return;
        for (Link link : List.copyOf(LINKS.values())) {
            ServerPlayer p = link.owner;
            if (LINKS.get(p.getUUID()) != link || p.server != server) continue;
            if (broken(link)) {
                LINKS.remove(p.getUUID(), link);
                slack(link);
            } else if (now(p) - link.shown >= 20) {
                show(link, 2);
            }
        }
    }

    private static boolean broken(Link link) {
        ServerPlayer p = link.owner;
        return !VibeService.ready(p) || p.serverLevel() != link.level || now(p) >= link.until
                || !alive(link.a, link.level) || !alive(link.b, link.level)
                || link.a.distanceTo(link.b) > VibeGeometry.TUNE_BREAK;
    }

    private static boolean alive(LivingEntity e, ServerLevel level) { return e.isAlive() && !e.isRemoved() && e.level() == level; }

    private static void land(Ring ring) {
        if (!ring.owner.isAlive()) return;
        sharing = true;
        try {
            for (LivingEntity target : ring.targets) {
                if (!alive(target, ring.level)) continue;
                target.invulnerableTime = 0;
                if (!target.hurt(PowerDamage.of(ring.owner), ring.damage)) continue;
                Vec3 at = center(target);
                SetPiecePayload.send(ring.level, Piece.VIBE_HIT, at, at.add(0, 1, 0), ring.targets.size() > 1 ? 1.1F : .7F, target);
            }
        } finally {
            sharing = false;
        }
        if (ring.targets.size() > 1) StyleOps.sound(ring.level, center(ring.targets.getFirst()), ModSounds.VIBE_PULSE.get(), 1, 1.5F);
    }

    /** The string between them: scale 1 the first time (it is drawn tight), 2 every second after. */
    private static void show(Link link, int scale) {
        link.shown = now(link.owner);
        SetPiecePayload.sendSeeded(link.level, Piece.VIBE_TUNED, center(link.a), center(link.b), scale, link.a, 0, link.b.getId());
    }

    /** The note breaks without a pluck: the string goes slack and fades. */
    private static void slack(Link link) {
        if (!link.a.isAlive() && !link.b.isAlive()) return;
        LivingEntity bound = link.a.isAlive() ? link.a : link.b;
        LivingEntity other = bound == link.a ? link.b : link.a;
        SetPiecePayload.sendSeeded(link.level, Piece.VIBE_TUNED_PLUCK, center(bound), center(other), 0, bound, 0, other.getId());
    }

    private static Vec3 center(LivingEntity e) { return e.getBoundingBox().getCenter(); }

    /** The two a viber has tuned, or null. For tests and the HUD. */
    public static List<LivingEntity> tuned(ServerPlayer p) {
        Link link = LINKS.get(p.getUUID());
        return link == null ? null : List.of(link.a, link.b);
    }

    static void forget(ServerPlayer p) {
        LINKS.remove(p.getUUID());
        RINGS.removeIf(ring -> ring.owner == p);
    }

    static void clear() {
        LINKS.clear();
        RINGS.clear();
    }

    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }
}
