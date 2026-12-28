package com.jayptucker.heroesevolved.regeneration;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Hands;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Move;
import com.jayptucker.heroesevolved.regeneration.RegenMoves.Out;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Blood Bond: it was going to hurt somebody, and it may as well be somebody who can use it. */
final class Bonds {
    private Bonds() {}

    /** One friend, and the next wound they get. */
    private record One(ServerPlayer p, LivingEntity friend, long until) {}
    private static final Map<UUID, One> ONES = new HashMap<>();
    /** What they've taken for other people and not given back yet. */
    private static final Map<UUID, Float> TAKEN = new HashMap<>();
    static float taken(ServerPlayer p) { return TAKEN.getOrDefault(p.getUUID(), 0F); }
    static void took(ServerPlayer p, float amount) { TAKEN.merge(p.getUUID(), amount, (a, b) -> Math.min(20, a + b)); }

    static boolean canUse(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> true;
            case SPRINT -> InHarmsWay.aim(p) != null || RegenMoves.refuse(p, "regen.heroesevolved.no_friend");
            case SNEAK -> taken(p) > 0 || RegenMoves.refuse(p, "regen.heroesevolved.nothing_taken");
            case DODGE -> RegenMoves.attacker(p, RegenGeometry.PAY_REACH) != null || RegenMoves.refuse(p, "regen.heroesevolved.nobody");
            default -> RegenMoves.aimFriend(p, RegenGeometry.BOND_REACH) != null || !RegenMoves.friends(p, p.position(), RegenGeometry.BOND).isEmpty() || RegenMoves.refuse(p, "regen.heroesevolved.no_friend");
        };
    }
    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> under(p);
            case SPRINT -> InHarmsWay.cover(p);
            case SNEAK -> giveBack(p);
            case DODGE -> sameToYou(p);
            default -> { Casts.start(new Reach(p)); yield true; }
        };
    }

    // ---- On the ground
    /** A thread to the one they look at. Held, it's everybody. */
    static final class Reach extends Hands {
        final LivingEntity t;
        Reach(ServerPlayer p) { super(p); t = RegenMoves.aimFriend(p, RegenGeometry.BOND_REACH); RegenMoves.pose(p, ArmPose.REGEN_EMBRACE, 14); RegenMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.2F, 1.1F); }
        @Override protected boolean tick() {
            if (age < Press.HOLD) return true;
            if (held(Move.BOND) || t == null) { Casts.stop(p, Ring.class); Casts.start(new Ring(p)); }
            else if (t.isAlive()) {
                ONES.put(t.getUUID(), new One(p, t, Reserve.now(p) + RegenGeometry.BONDED));
                RegenMoves.show(p, Piece.REGEN_BOND, RegenMoves.middle(p), RegenMoves.middle(t), RegenGeometry.BONDED / 20F, t, p.getId());
                RegenMoves.say(p, "regen.heroesevolved.bonded", t.getDisplayName());
            }
            return false;
        }
    }
    /** Everyone within eight blocks, for ten seconds, wherever they've got to. */
    static final class Ring extends Out {
        Ring(ServerPlayer p) { super(p); RegenMoves.say(p, "regen.heroesevolved.ring"); RegenMoves.show(p, Piece.REGEN_THUMP, p.position(), p.position(), RegenGeometry.BOND, null); }
        List<LivingEntity> in() { return RegenMoves.friends(p, p.position(), RegenGeometry.BOND); }
        @Override protected boolean allowed() { return super.allowed() && !BodyService.isDowned(p); }
        @Override protected boolean tick() {
            if (age % 20 == 1) {
                for (LivingEntity f : in()) RegenMoves.show(p, Piece.REGEN_BOND, RegenMoves.middle(p), RegenMoves.middle(f), 1.3, f, p.getId());
                RegenMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, .8F, 1);
            }
            return age < RegenGeometry.BONDED;
        }
    }

    /** Whether somebody's standing in for them, who, and how much of it: asked at the one place a wound is passed on. */
    static float passes(LivingEntity victim, DamageSource source, float amount) {
        if (victim.getServer() == null) return amount;
        One one = ONES.get(victim.getUUID());
        if (one != null && one.friend == victim && Reserve.now(one.p) <= one.until && can(one.p, victim, source)) {
            if (amount < 1) return amount;
            ONES.remove(victim.getUUID());
            RegenerationService.takeFor(one.p, victim, source, amount, false);
            return 0;
        }
        for (Ring ring : Casts.all(Ring.class)) {
            List<LivingEntity> in = ring.in();
            if (!in.contains(victim) || !can(ring.p, victim, source)) continue;
            if (RegenMoves.has(ring.p, RegenSkills.FAIR_SHARES)) {
                float each = amount / (in.size() + 1);
                for (LivingEntity f : in) if (f != victim) RegenerationService.shared(f, each);
                RegenerationService.takeFor(ring.p, victim, source, each, false);
                return each;
            }
            boolean all = RegenMoves.has(ring.p, RegenSkills.ALL_MINE);
            float mine = all ? amount : amount / 3;
            RegenerationService.takeFor(ring.p, victim, source, mine, all);
            return amount - mine;
        }
        ServerPlayer by = RegenerationService.sharer(victim);
        if (by == null || !can(by, victim, source)) return amount;
        RegenerationService.takeFor(by, victim, source, amount / 3, false);
        return amount * 2 / 3;
    }
    private static boolean can(ServerPlayer p, LivingEntity victim, DamageSource source) {
        return p != victim && p.isAlive() && p.level() == victim.level() && !BodyService.isDowned(p) && !p.getAbilities().invulnerable && source.getEntity() != p && RegenMoves.mine(p);
    }

    // ---- In the air
    /** Under somebody who's falling, and they land on them. It hurts, and it's the good sort. */
    static boolean under(ServerPlayer p) {
        LivingEntity t = RegenMoves.friends(p, p.position().add(0, 6, 0), RegenGeometry.CATCH + 4).stream().filter(f -> !f.onGround() && f.getDeltaMovement().y < -.25 && !f.isInWater())
                .min(Comparator.comparingDouble(f -> f.position().subtract(p.position()).horizontalDistanceSqr())).orElse(null);
        if (t == null) return RegenMoves.refuse(p, "regen.heroesevolved.nobody_falling");
        Casts.start(new Under(p, t));
        return true;
    }
    static final class Under extends Hands {
        final LivingEntity t; final double from;
        Under(ServerPlayer p, LivingEntity t) { super(p); this.t = t; from = t.getY() + t.fallDistance; RegenMoves.pose(p, ArmPose.REGEN_CATCH, 14); }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.level() != level || age > 80) return false;
            if (age % 8 == 0) RegenMoves.pose(p, ArmPose.REGEN_CATCH, 14);
            Vec3 to = t.position().add(t.getDeltaMovement().multiply(3, 0, 3)).subtract(p.position()).multiply(1, 0, 1);
            StyleMotion.push(p, to.length() < .3 ? new Vec3(0, p.getDeltaMovement().y, 0) : to.normalize().scale(Math.min(1.1, to.length() * .5)).add(0, p.getDeltaMovement().y, 0));
            StyleMotion.cushion(p, 40);
            boolean here = t.position().subtract(p.position()).horizontalDistance() < 1.6 && t.getY() - p.getY() < 3.2;
            if (!here && !t.onGround()) { if (StyleOps.ground(level, t.position()).y > t.getY() - 3) t.fallDistance = 0; return true; }
            t.fallDistance = 0;
            StyleMotion.push(t, new Vec3(0, .12, 0));
            float fell = (float) Math.max(3, Math.min(8, (from - t.getY()) * .35));
            RegenerationService.takeFor(p, t, level.damageSources().fall(), fell, false);
            RegenMoves.pose(p, ArmPose.REGEN_LAND, 14);
            RegenMoves.show(p, Piece.REGEN_SLAM, p.position(), p.position(), 1.4, null, 0);
            RegenMoves.sound(p, p.position(), SoundEvents.PLAYER_BIG_FALL, 1, .8F);
            return false;
        }
    }

    // ---- Sneaking
    /** Everything they've taken for them, back to them, between them. */
    static boolean giveBack(ServerPlayer p) {
        float had = taken(p);
        List<LivingEntity> to = new ArrayList<>(RegenMoves.friends(p, p.position(), RegenGeometry.BOND));
        if (to.isEmpty()) return RegenMoves.refuse(p, "regen.heroesevolved.no_friend");
        TAKEN.remove(p.getUUID());
        for (LivingEntity f : to) {
            RegenMoves.heal(p, f, Math.max(2, had / to.size()));
            RegenMoves.show(p, Piece.REGEN_STREAM, RegenMoves.middle(p), RegenMoves.middle(f), 8, f);
        }
        RegenMoves.pose(p, ArmPose.REGEN_PAYBACK, 14);
        RegenMoves.show(p, Piece.REGEN_THUMP, p.position(), p.position(), RegenGeometry.BOND, null);
        RegenMoves.sound(p, p.position(), SoundEvents.WARDEN_HEARTBEAT, 1.6F, 1.2F);
        return true;
    }

    // ---- After a Brace
    /** Exactly as they did. */
    static boolean sameToYou(ServerPlayer p) {
        LivingEntity t = RegenMoves.attacker(p, RegenGeometry.PAY_REACH);
        if (t == null) return RegenMoves.refuse(p, "regen.heroesevolved.nobody");
        Growths.Body b = Growths.GROWTHS.body(p);
        boolean lately = Reserve.now(p) - b.lastAt <= RegenGeometry.BRACED_AGO && b.lastKind != null;
        double damage = Math.max(RegenMoves.power(p) * .8, lately ? Math.min(20, b.lastAmount * 2) : 0);
        RegenMoves.pose(p, ArmPose.REGEN_TOUCH, 14);
        RegenMoves.show(p, Piece.REGEN_STREAM, RegenMoves.middle(p), RegenMoves.middle(t), 4, t);
        RegenMoves.after(p, 4, () -> {
            if (!t.isAlive()) return;
            Vec3 way = RegenMoves.away(p.position(), t.position(), RegenMoves.forward(p));
            RegenMoves.blow(p, t, lately ? List.of(b.lastKind) : List.of(), damage, way);
            StyleHits.sound(p, t.position(), SoundEvents.PLAYER_HURT, 1, .7F);
        });
        return true;
    }

    static void forget(ServerPlayer p) { ONES.values().removeIf(o -> o.p == p || o.friend == p); TAKEN.remove(p.getUUID()); InHarmsWay.forget(p); }
    static void clear() { ONES.clear(); TAKEN.clear(); }
    static boolean ringing(ServerPlayer p) { return Casts.running(p, Ring.class) != null; }
}
