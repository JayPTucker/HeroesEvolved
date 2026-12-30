package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.combat.duel.Duel.Shape;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.endgame.InheritanceMoves.Move;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.network.TemporalProjectilePayload;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.story.sylar.SylarVoice;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.combat.duel.Duel.flat;
import static com.jayptucker.heroesevolved.endgame.InheritanceGeometry.*;

/**
 * What Sylar took from other people long before the Dragon, in his Inheritance ({@link Inheritance}): the hand that moves things
 * without touching them, and lightning. <b>The Catch</b>: what is shot at him while his hands are free stops in the air in front
 * of his palm, hangs there, and goes back down a marked lane to whoever shot it; it is the same bullet, arrow or trident, so
 * whatever turns a shot in flight turns these. <b>Torn Ground</b>: with nothing to catch he throws the island. <b>The Siphon</b>:
 * a suit that runs on stored power (Forge Energy, any mod's) is emptied through a mark on the ground, and he keeps the charge.
 * (Every other blow of his takes some of it too: {@link SuitDrain}.) <b>The Other Hand</b>: while he fights one of them, it goes
 * on throwing the island at the rest.
 *
 * <p>His hands are not always free. In the middle of a blow, out of breath, on his knees or in the air he catches nothing,
 * between handfuls he catches nothing, and an Ability Dampener switches all of it off.</p>
 *
 * <p><b>A bullet he doesn't catch still never reaches him</b> ({@link #turnsAside}): it breaks on his claws, whatever he is in
 * the middle of. Only while he is {@link #open} does one land, a Nullifier's round included.</p>
 */
public final class InheritanceGifts {
    /** Nothing in this tag is ever caught: what carries its thrower, or was never thrown to hurt. */
    public static final TagKey<EntityType<?>> UNCATCHABLE = TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "sylar_cannot_catch"));

    /** How long he stands there laughing at someone's emptied suit, wide open. */
    static final int LAUGHS = 44;

    private InheritanceGifts() {}

    /** One thing he caught: whose it was, how it was going, where it hangs, and once he aims, where it goes and when. */
    static final class Round {
        final Projectile shot;
        final Entity shooter;
        final boolean gravity, bullet, explosive;
        final int slot;
        Vec3 from, hangs;
        int age, leaves = -1;
        boolean gone, burst;
        /** Who it is for, the lane it goes down, and everyone the handful has already hit. */
        @Nullable ServerPlayer to;
        Vec3 mark = Vec3.ZERO, way = Vec3.ZERO, last;
        int count;
        Set<UUID> hit = Set.of();
        Round(Projectile shot, int slot) {
            this.shot = shot; this.slot = slot;
            shooter = shot.getOwner();
            gravity = com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.without(shot);
            bullet = PowerWeapons.isBullet(shot);
            explosive = bullet && PowerWeapons.bulletExplosion(shot) != null;
            from = last = hangs = shot.position();
        }
    }

    /** One rock out of the ground: it can be turned round like the towers' tops, before he has thrown it or after. */
    static final class Rock implements BossLocks.Lockable {
        final Inheritance fight;
        final Vec3 from, hang;
        /** Whom his other hand throws it at, or null for one of Torn Ground's. */
        @Nullable final ServerPlayer at;
        final int seed, index, leaves;
        int age, returning = -1;
        float turned;
        Vec3 to = Vec3.ZERO, turnedAt = Vec3.ZERO;
        @Nullable ServerPlayer by;
        Rock(Inheritance fight, Vec3 from, Vec3 hang, int index, int leaves, int seed, @Nullable ServerPlayer at) { this.at = at; this.fight = fight; this.from = from; this.hang = hang; this.index = index; this.leaves = leaves; this.seed = seed; }
        boolean marked() { return to != Vec3.ZERO; }
        Vec3 at() { return age < leaves ? risen(from, hang, age, index) : hang.lerp(to, Math.min(1, (age - leaves) / (double) HURL_FLIES)); }
        @Override public BossLocks.Lock lock() { return returning < 0 && age > 6 ? BossLocks.Lock.ROOM_WEAPON : null; }
        @Override public Vec3 aimPoint() { return at(); }
        @Override public void answered(ServerPlayer player, BossLocks.Key key) { turn(fight, this, player, key.strong() ? 1 : 0.5F); }
        @Override public Entity body() { return fight.sylar; }
    }

    // ------------------------------------------------------------------
    // The Catch
    // ------------------------------------------------------------------

    /** Whether his hands are free: between his moves, on his feet, and nobody has put his gifts out. */
    private static boolean free(Inheritance f) {
        return !f.dampened() && !f.e.still && f.broken <= 0 && f.reeling <= 0 && f.recover <= 0 && f.changing < 0 && f.undoing < 0 && f.falling < 0
                && f.held == null && f.prey == null && f.haulAge < 0 && f.aloft < 0 && f.cocoon < 0 && f.breathAge < 0 && f.ending < 0 && f.laughing <= 0 && f.mocking <= 0;
    }

    /** Whether he could take {@code shot} at all: something shot or thrown by one of the people he is fighting. */
    private static boolean catchable(Inheritance f, Projectile shot) {
        if (shot.isRemoved() || shot.getOwner() == null || shot.getOwner() == f.sylar || shot.getDeltaMovement().lengthSqr() < 0.01) return false;
        if (!(shot.getOwner() instanceof LivingEntity who) || who.isAlliedTo(f.sylar)) return false;
        if (shot.getType().is(UNCATCHABLE)) return false;
        // A power's own shot isn't a thing he can close his hand on; only what came out of a weapon is.
        return !HeroesEvolved.MOD_ID.equals(BuiltInRegistries.ENTITY_TYPE.getKey(shot.getType()).getNamespace());
    }

    /**
     * {@code shot} is about to go from {@code from} to {@code to}: true if he takes it out of the air (or already has it), and it
     * is to go no further by itself.
     */
    public static boolean meets(ServerLevel level, Projectile shot, Vec3 from, Vec3 to) {
        Inheritance f = EndBattle.duelIn(level);
        if (f == null) return false;
        Round known = f.rounds.get(shot);
        if (known != null) return !known.gone;
        if (!free(f) || f.casting != null && (f.casting != CATCH || f.aimsAt >= 0) || f.rounds.size() >= HANDFUL || !catchable(f, shot)) return false;
        if (f.casting == null && f.ready.getOrDefault(CATCH.id(), 0) > f.ticks) return false;
        var hit = f.body.getBoundingBox().inflate(CATCHES).clip(from, to);
        boolean inside = f.body.getBoundingBox().inflate(CATCHES).contains(from);
        if (hit.isEmpty() && !inside || PowerWeapons.isBullet(shot) && hit.isPresent() && PowerWeapons.bulletObstructed(shot, from, hit.get())) return false;
        // It has to have been meant for him: not something flying past his shoulder at someone else.
        if (f.body.getBoundingBox().inflate(0.9).clip(from, from.add(to.subtract(from).normalize().scale(40))).isEmpty() && !inside) return false;
        ServerPlayer who = shot.getOwner() instanceof ServerPlayer p && f.fighters().contains(p) ? p : f.nearest();
        if (who == null) return false;
        if (f.casting == null) {
            int spells = f.spells;
            if (!InheritanceMoves.begin(f, who, CATCH)) return false;
            // It is an answer, not a turn of his.
            f.spells = spells;
        }
        Round r = new Round(shot, f.rounds.size());
        Vec3 way = shot.getDeltaMovement().normalize();
        shot.setPos(hit.orElse(from));
        r.from = r.last = shot.position();
        shot.setNoGravity(true);
        shot.setDeltaMovement(Vec3.ZERO);
        f.rounds.put(shot, r);
        f.caughtAt = f.castAge;
        sync(level, shot, com.jayptucker.heroesevolved.time.ProjectileTimeService.STOPPED, way);
        f.sound(r.from, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9F, 0.7F + 0.05F * (r.slot % 8));
        if (r.slot == 0) {
            f.sound(r.from, SoundEvents.ILLUSIONER_PREPARE_MIRROR, 1.4F, 0.7F);
            f.sayOnce("catch");
            f.warnOnce("catch");
        }
        return true;
    }

    /** Reeling, on his knees, dragged out of the air or laughing over somebody's suit: the only times a bullet lands on him. */
    static boolean open(Inheritance f) { return f.broken > 0 || f.reeling > 0 || f.falling >= 0 || f.laughing > 0; }

    /**
     * TaCZ says {@code shot} strikes him now, and he hadn't a hand free to catch it: true if it breaks on his claws instead
     * (the user, December 23, 2026: he blocks bullets in all of his fights, Nullifier rounds too). It isn't sent back: that
     * takes the Catch, whose lane everyone can see. One of his own that somebody turned round is left to {@link #strikes}.
     */
    public static boolean turnsAside(ServerLevel level, Projectile shot, SylarEntity sylar) {
        InheritanceCopies.Copy copy = EndBattle.copy(sylar);
        Inheritance f = copy != null ? copy.f : EndBattle.sylarDuel(sylar);
        if (f == null || f.level != level || !PowerWeapons.isBullet(shot) || shot.getOwner() == sylar || shot.getOwner() == f.sylar) return false;
        Round known = f.rounds.get(shot);
        if (known != null) return !known.gone;
        // A round that found him open quiets his gifts, but not this: one lucky shot would let in every one after it.
        // (A copy of him has his claws, and nobody ever finds it open.)
        if (copy == null && open(f) || Dampening.dampenedPastRounds(sylar)) return false;
        Vec3 way = shot.getDeltaMovement().normalize();
        Vec3 at = sylar.getBoundingBox().inflate(0.25).clip(shot.position(), shot.position().add(shot.getDeltaMovement())).orElse(shot.position());
        // A stream of them throws one spray of sparks every other tick, not one each.
        if (f.ticks >= f.turnedAt + 2 || f.ticks < f.turnedAt) {
            f.turnedAt = f.ticks;
            SetPiecePayload.sendSeeded(level, Piece.INHERIT_CLASH, at, at.add(way), 0.7F, null, 0, 0);
            f.sound(at, SoundEvents.SHIELD_BLOCK, 0.7F, 1.6F);
        }
        f.sylar.stopped(shot.getOwner());
        shot.discard();
        return true;
    }

    /** For the console and the photographs: {@code n} arrows of {@code by}'s, on their way to him. */
    static void volley(Inheritance f, ServerPlayer by, int n) {
        Vec3 from = by.getEyePosition(), at = f.body.getBoundingBox().getCenter();
        for (int i = 0; i < n; i++) {
            var arrow = new net.minecraft.world.entity.projectile.Arrow(f.level, by, new ItemStack(net.minecraft.world.item.Items.ARROW), new ItemStack(net.minecraft.world.item.Items.BOW));
            Vec3 way = at.subtract(from).normalize(), side = new Vec3(-way.z, 0, way.x).scale((i % 3 - 1) * 0.3);
            arrow.setPos(from.add(side).subtract(way.scale(i * 1.1)));
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            arrow.setDeltaMovement(at.subtract(arrow.position()).normalize().scale(2.6));
            f.level.addFreshEntity(arrow);
        }
    }

    /** Whether {@code shot} is one he is holding: it does nothing of its own until he lets go. */
    public static boolean holds(ServerLevel level, Projectile shot) {
        Inheritance f = EndBattle.duelIn(level);
        Round r = f == null ? null : f.rounds.get(shot);
        return r != null && !r.gone;
    }

    static void sync(ServerLevel level, Projectile shot, int interval, Vec3 way) {
        PacketDistributor.sendToPlayersTrackingEntity(shot, new TemporalProjectilePayload(shot.getId(), interval, shot.position(), shot.getDeltaMovement(), way, true));
    }

    static final Move CATCH = new Move("catch", 1, GATHERS + AIMS, 165, true, false, true, (f, t, d) -> 0,
            (f, t) -> {
                f.aimsAt = -1;
                f.caughtAt = 0;
                f.facing = flat(t.position().subtract(f.body.position()));
                f.swing(Swing.CATCH, GATHERS);
                SetPiecePayload.send(f.level, Piece.INHERIT_CATCH, caught(f.body.position(), f.facing, 0), t.getEyePosition(), 1, f.sylar);
                return true;
            },
            f -> {
                f.still();
                if (f.aimsAt < 0) {
                    ServerPlayer t = f.focus;
                    if (t != null && t.isAlive()) { f.turn(t, 12); f.facing = flat(f.body.getLookAngle()); }
                    if (f.castAge >= GATHERS || f.castAge >= GATHERS_LEAST && f.castAge - f.caughtAt >= GATHERS_AFTER) aim(f);
                }
                f.face(f.facing);
            },
            f -> {
                // Off his palm one after another, each at whoever it is for.
                int i = 0;
                for (Round r : f.rounds.values()) if (!r.gone && r.leaves < 0 && r.to != null) r.leaves = f.ticks + i++ / 2;
                f.aimsAt = -1;
                f.recover = f.recovering = RECOVER;
                f.holdSwing = f.ticks + 11;
                f.sound(f.body.position(), SoundEvents.WIND_CHARGE_BURST.value(), 1.2F, 0.7F);
                f.sound(f.body.position(), SoundEvents.ILLUSIONER_CAST_SPELL, 0.9F, 0.8F);
            });

    /** He has looked at them long enough: each turns round to face whoever shot it, and the lanes back go down. */
    private static void aim(Inheritance f) {
        if (f.rounds.values().stream().allMatch(r -> r.gone)) { f.cancel(); f.rest = Math.min(f.rest, 6); return; }
        f.aimsAt = f.castAge;
        f.ready.put("catch", f.ticks + catchEvery(f.e.phase));
        f.castWindup = f.castAge + AIMS;
        List<ServerPlayer> targets = new ArrayList<>();
        for (Round r : f.rounds.values()) if (!r.gone && r.shooter instanceof ServerPlayer p && f.fighters().contains(p) && !targets.contains(p) && targets.size() < SENT_AT_ONCE) targets.add(p);
        if (targets.isEmpty()) { ServerPlayer near = f.nearest(); if (near != null) targets.add(near); }
        if (targets.isEmpty()) { drop(f); f.cancel(); return; }
        ServerPlayer first = targets.getFirst();
        f.facing = flat(first.position().subtract(f.body.position()));
        f.swing(Swing.SEND, AIMS);
        Vec3 palm = caught(f.body.position(), f.facing, 0);
        for (ServerPlayer t : targets) {
            Vec3 mark = t.getBoundingBox().getCenter(), way = mark.subtract(palm).normalize(), feet = f.floor(t.position());
            Set<UUID> hit = new HashSet<>();
            List<Round> his = f.rounds.values().stream().filter(r -> !r.gone && r.leaves < 0 && (r.shooter == t || t == first && !targets.contains(r.shooter))).toList();
            for (Round r : his) { r.to = t; r.mark = mark; r.count = his.size(); r.hit = hit; }
            SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_SEND, palm, mark.add(way.scale(SHOT_PAST)), 1, f.sylar, 0, his.size());
            Vec3 here = f.floor(f.body.position());
            double far = Math.hypot(feet.x - here.x, feet.z - here.z);
            Vec3 along = flat(feet.subtract(here));
            if (Math.abs(feet.y - t.getY()) < 2.5) {
                Vec3 a = feet.subtract(along.scale(Math.min(far - 1, SHOT_MARKED))), b = feet.add(along.scale(Math.min(SHOT_PAST, 4)));
                a = new Vec3(a.x, far > SHOT_MARKED ? feet.y : here.y, a.z);
                SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_MARK, a, b, (float) SHOT_HALF, f.sylar, 0, Inheritance.seed(Shape.DASH, AIMS, 0, false));
            }
            Telegraphs.lane(f.level, palm, mark.add(way.scale(SHOT_PAST)), SHOT_HALF, AIMS + (int) (far / SHOT_SPEED) + his.size() / 2);
        }
        f.sound(palm, SoundEvents.CROSSBOW_LOADING_END.value(), 1.4F, 0.6F);
        f.sound(palm, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4F, 0.5F);
    }

    /** Everything he has hold of, and everything he has thrown, each tick, whatever he is doing himself. */
    static void tickRounds(Inheritance f) {
        if (f.rounds.isEmpty()) return;
        for (Round r : List.copyOf(f.rounds.values())) {
            Projectile shot = r.shot;
            r.age++;
            if (shot.isRemoved()) {
                f.rounds.remove(shot);
                if (r.gone && r.explosive && !r.burst) burst(f, r, r.last);
                continue;
            }
            if (r.gone) { flies(f, r); continue; }
            if (r.leaves >= 0 && f.ticks >= r.leaves) { send(f, r); continue; }
            // Onto its place off his palm, and then with him as he turns.
            Vec3 place = caught(f.body.position(), f.facing, r.slot);
            float k = Beats.ease(Beats.Ease.SNAP, Math.min(1, r.age / 9F));
            Vec3 at = r.from.lerp(place, k);
            Vec3 way = r.to == null ? f.facing.scale(-1) : r.mark.subtract(at).normalize();
            boolean moved = at.distanceToSqr(shot.position()) > 0.0004;
            shot.setPos(at);
            shot.setDeltaMovement(Vec3.ZERO);
            if (moved || f.casting == CATCH && f.castAge == f.aimsAt + 1) { point(shot, way); sync(f.level, shot, com.jayptucker.heroesevolved.time.ProjectileTimeService.STOPPED, way); }
        }
    }

    private static void point(Projectile shot, Vec3 way) {
        shot.setYRot((float) Math.toDegrees(Math.atan2(way.x, way.z)));
        shot.setXRot((float) Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
        shot.yRotO = shot.getYRot();
        shot.xRotO = shot.getXRot();
    }

    private static void send(Inheritance f, Round r) {
        Projectile shot = r.shot;
        Vec3 way = r.mark.subtract(shot.position()).normalize();
        r.gone = true;
        r.way = way;
        r.age = 0;
        r.from = r.last = shot.position();
        shot.setOwner(f.sylar);
        if (shot instanceof AbstractArrow arrow) arrow.setCritArrow(false);
        if (r.explosive) PowerWeapons.disarm(shot);
        shot.setDeltaMovement(way.scale(SHOT_SPEED));
        shot.setNoGravity(true);
        shot.hasImpulse = shot.hurtMarked = true;
        point(shot, way);
        sync(f.level, shot, 1, way);
        f.sound(shot.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 0.5F, 1.6F);
    }

    /** One on its way back: past the end of its lane it is only a thing somebody dropped. */
    private static void flies(Inheritance f, Round r) {
        Projectile shot = r.shot;
        // Somebody turned it: it is theirs now, and he may find out what that is like.
        if (shot.getOwner() != f.sylar) { shot.setNoGravity(r.gravity); if (r.age > 60) f.rounds.remove(shot); return; }
        // Someone else has stopped it in the air: it is where they left it until they let it go.
        if (shot.getDeltaMovement().lengthSqr() < 0.01) { r.age--; return; }
        // Straight down its lane, whatever a bullet or an arrow would do by itself.
        r.last = r.from.add(r.way.scale(Math.max(0, shot.position().subtract(r.from).dot(r.way))));
        shot.setPos(r.last);
        shot.setDeltaMovement(r.way.scale(SHOT_SPEED));
        if (r.from.distanceTo(r.last) < r.from.distanceTo(r.mark) + SHOT_PAST && r.age < 60) return;
        if (r.explosive) { r.burst = true; burst(f, r, r.last); }
        f.rounds.remove(shot);
        spent(f, r);
    }

    /**
     * One of them is about to strike {@code struck}: true if that is dealt with here. His lane does what it says it does and no
     * more (a rifle he throws back is worth what a handful of arrows is), and never touches Peter or Claire.
     */
    public static boolean strikes(Projectile shot, @Nullable Entity struck) {
        if (!(shot.level() instanceof ServerLevel level)) return false;
        Inheritance f = EndBattle.duelIn(level);
        Round r = f == null ? null : f.rounds.get(shot);
        if (r == null || !r.gone) return false;
        if (struck == f.sylar) {
            if (shot.getOwner() == f.sylar) return true;
            f.rounds.remove(shot);
            f.wear(SHOT_WEARS);
            SetPiecePayload.sendSeeded(level, Piece.INHERIT_CLASH, shot.position(), shot.position().subtract(shot.getDeltaMovement()), 1, f.sylar, 0, 2);
            f.sayOnce("caught_back");
            return false;
        }
        if (shot.getOwner() != f.sylar) { f.rounds.remove(shot); return false; }
        if (struck instanceof ServerPlayer p && f.fighters().contains(p)) {
            if (r.explosive && !r.burst) { r.burst = true; burst(f, r, p.position().add(0, 0.9, 0)); }
            else if (r.hit.add(p.getUUID())) {
                float damage = Math.min(SHOT_MOST, SHOT_DAMAGE + SHOT_EACH * (r.count - 1));
                if (f.land(p, damage, false, r.from)) Inheritance.throwOff(p, flat(r.way).scale(0.3).add(0, 0.12, 0));
                SetPiecePayload.sendSeeded(level, Piece.INHERIT_CLASH, shot.position(), shot.position().subtract(r.way), 0.8F, p, 0, 0);
            }
        }
        f.rounds.remove(shot);
        spent(f, r);
        return true;
    }

    /** One of them met the ground or a wall: it is its owner's again before it does what such things do there. */
    public static void lands(Projectile shot) {
        if (!(shot.level() instanceof ServerLevel level)) return;
        Inheritance f = EndBattle.duelIn(level);
        Round r = f == null ? null : f.rounds.get(shot);
        if (r == null || !r.gone) return;
        f.rounds.remove(shot);
        if (r.explosive && !r.burst) { r.burst = true; burst(f, r, shot.position()); }
        shot.setNoGravity(r.gravity);
        shot.setOwner(r.shooter);
    }

    private static void burst(Inheritance f, Round r, Vec3 at) {
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_BLOW, at, at.add(r.way.multiply(1, 0, 1)), (float) SHOT_BURSTS, null, 0, Inheritance.seed(Shape.SLAM, Swing.POUNCE.ordinal(), 0, false));
        f.sound(at, SoundEvents.GENERIC_EXPLODE.value(), 1.4F, 0.9F);
        for (LivingEntity foe : f.foes(at, SHOT_BURSTS + 1))
            if (foe.distanceToSqr(at) <= SHOT_BURSTS * SHOT_BURSTS && r.hit.add(foe.getUUID()) && f.land(foe, SHOT_BURST, true, at))
                Inheritance.throwOff(foe, flat(foe.position().subtract(at)).scale(0.7).add(0, 0.35, 0));
    }

    /** What is left of one: a bullet is spent; an arrow, a trident or anything else somebody can pick up again is theirs to. */
    private static void spent(Inheritance f, Round r) {
        Projectile shot = r.shot;
        if (shot.isRemoved()) return;
        if (shot instanceof AbstractArrow arrow && arrow.pickup == AbstractArrow.Pickup.ALLOWED) {
            ItemStack stack = arrow.getPickupItemStackOrigin().copy();
            // Out over the edge it would be gone for good: it comes to rest by whoever it belongs to.
            Vec3 at = f.grounded(shot.position()) || !(r.shooter instanceof ServerPlayer p) ? shot.position() : p.position();
            var item = new net.minecraft.world.entity.item.ItemEntity(f.level, at.x, at.y + 0.2, at.z, stack);
            item.setDefaultPickUpDelay();
            f.level.addFreshEntity(item);
        }
        shot.discard();
    }

    /** His hand opens on all of it: it falls where it is. What he has already thrown goes on. */
    static void drop(Inheritance f) {
        f.aimsAt = -1;
        for (Round r : List.copyOf(f.rounds.values())) {
            if (r.gone) continue;
            f.rounds.remove(r.shot);
            sync(f.level, r.shot, 1, new Vec3(0, -1, 0));
            spent(f, r);
        }
    }

    /** Nothing of anybody's stays with him when the fight is over. */
    static void giveBack(Inheritance f) {
        drop(f);
        for (Round r : List.copyOf(f.rounds.values())) { f.rounds.remove(r.shot); spent(f, r); }
        f.rocks.clear();
        f.chargedUntil = 0;
    }

    // ------------------------------------------------------------------
    // Torn Ground
    // ------------------------------------------------------------------

    /** Torn Ground: the island comes up round him in pieces, and he throws them one at a time at each of them in turn, the last one late. */
    static final Move HURL_MOVE = new Move("hurl", 1, HURL, 210, true, false, true, (f, t, d) -> d > 7 && d <= 34 ? d > 12 ? 11 : 6 : 0,
            (f, t) -> {
                int n = rocks(f.e.phase, f.fighters().size());
                f.castWindup = hurled(n - 1, n) + 4;
                f.facing = flat(t.position().subtract(f.body.position()));
                Vec3 me = f.body.position();
                f.swing(Swing.TEAR, HURL);
                for (int i = 0; i < n; i++) raise(f, f.facing, i, n, null);
                f.sound(me, SoundEvents.WARDEN_DIG, 1.8F, 0.8F);
                f.sound(me, SoundEvents.DEEPSLATE_BREAK, 1.6F, 0.5F);
                f.warnOnce("hurl");
                return true;
            },
            f -> {
                f.still();
                for (Rock r : List.copyOf(f.rocks)) {
                    if (r.returning >= 0 || r.age >= r.leaves || r.at != null) continue;
                    // (Its own clock starts with the move's.) Where it will land is settled well before it goes.
                    if (!r.marked() && f.castAge >= r.leaves + HURL_FLIES - HURL_MARK) aimRock(f, r);
                    if (f.castAge == r.leaves - 8) f.swing(Swing.SEND, 8);
                }
                f.turn(f.focus, 9);
                f.facing = flat(f.body.getLookAngle());
            },
            f -> { f.recover = f.recovering = RECOVER; f.holdSwing = f.ticks + 9; });

    /** Rock {@code i} of {@code n} comes up out of the ground and hangs over his shoulder. */
    private static void raise(Inheritance f, Vec3 facing, int i, int n, @Nullable ServerPlayer at) {
        Vec3 me = f.body.position(), hang = hangs(me, facing, i, n), from = f.floor(me.add(new Vec3(hang.x - me.x, 0, hang.z - me.z).scale(1.25)));
        int seed = i | n << 3 | (f.stoneSeed++ & 255) << 6;
        f.rocks.add(new Rock(f, from, hang, i, hurled(i, n), seed, at));
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_ROCK, from, hang, 1, f.sylar, 0, seed);
    }

    private static void aimRock(Inheritance f, Rock r) {
        List<ServerPlayer> fighters = f.fighters();
        if (fighters.isEmpty()) return;
        ServerPlayer t = r.at != null && fighters.contains(r.at) ? r.at : null;
        if (t == null) {
            // Whoever he began it at first, and then the rest of them one after another.
            List<ServerPlayer> turn = new ArrayList<>(fighters);
            if (f.focus != null && turn.remove(f.focus)) turn.addFirst(f.focus);
            t = turn.get(r.index % turn.size());
        }
        f.went(t);
        // Every other one is thrown where they are running to; against a crowd, all of them are.
        r.to = f.floor(r.index % 2 == 0 && Crowd.press(fighters.size()) == 0 ? t.position() : f.ahead(t, HURL_MARK));
        // Whoever is up in the air gets it thrown at them there.
        if (t.getY() - r.to.y > 3) r.to = t.position();
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_MARK, r.to, r.to.add(ROCK, 0, 0), (float) ROCK, f.sylar, 0, Inheritance.seed(Shape.SLAM, HURL_MARK, 0, false));
        Telegraphs.circle(f.level, r.to, ROCK, HURL_MARK);
    }

    /**
     * The Other Hand: with more than one of them there, whoever he isn't fighting has a rock torn up for them, one at a time and
     * each marked as Torn Ground's are, whatever his claws are doing. Not while he is open, off the ground or holding someone, nor
     * while another gift of his has both hands; and breaking off what he is doing drops the ones he hasn't thrown.
     */
    static void tickOtherHand(Inheritance f) {
        if (f.ticks < f.otherHandAt) return;
        List<ServerPlayer> fighters = f.fighters();
        // (While there is more of him, they see to the others, as long as there is one for each.)
        if (fighters.size() < 2 || !f.copies.isEmpty() && f.copies.size() + 1 >= fighters.size() || !handFree(f)) { f.otherHandAt = f.ticks + 5; return; }
        ServerPlayer on = f.casting != null && f.focus != null ? f.focus : f.nearest(), t = null;
        for (ServerPlayer p : fighters)
            if (p != on && f.neglected(p) >= OTHER_HAND_SPARES && (t == null || f.neglected(p) > f.neglected(t)) && p.distanceTo(f.body) <= OTHER_HAND_REACH
                    && EndMoves.seen(f.level, f.body.getEyePosition(), p.getEyePosition())) t = p;
        if (t == null) { f.otherHandAt = f.ticks + 5; return; }
        f.otherHandAt = f.ticks + otherHand(f.e.phase, fighters.size() - 1);
        f.went(t);
        // From one shoulder and then the other. (Never the last of a throw, which is the one that comes late.)
        raise(f, flat(f.body.getLookAngle()), f.handful++ % 2, 3, t);
        f.sound(f.body.position(), SoundEvents.DEEPSLATE_BREAK, 1.4F, 0.6F);
        f.warnOnce("other_hand");
    }

    private static boolean handFree(Inheritance f) {
        return !f.dampened() && !f.e.still && f.broken <= 0 && f.reeling <= 0 && f.recover <= 0 && f.changing < 0 && f.undoing < 0 && f.falling < 0
                && f.held == null && f.prey == null && f.haulAge < 0 && f.aloft < 0 && f.cocoon < 0 && f.ending < 0 && f.laughing <= 0 && f.mocking <= 0 && !f.airborne
                && (f.casting == null || !f.casting.gift());
    }

    static void tickRocks(Inheritance f) {
        for (Rock r : List.copyOf(f.rocks)) {
            if (r.returning >= 0) {
                if (++r.returning < RETURNS) continue;
                f.rocks.remove(r);
                Vec3 at = f.body.position().add(0, 1.2, 0);
                f.sound(at, SoundEvents.GENERIC_EXPLODE.value(), 0.9F, 1);
                CameraShakePayload.sendAround(f.level, at, 20, 0.4F, 8);
                f.sayOnce("returned");
                float worth = r.at == null ? 1 : OTHER_HAND_RETURNED;
                f.e.roomDamage(ROCK_RETURNED * worth, r.by);
                if (f.e.stage != EndBattle.SYLAR) return;
                if (f.changing < 0 && f.broken == 0) f.wear(ROCK_WEARS * worth);
                continue;
            }
            r.age++;
            if (r.at != null) {
                if (!r.marked() && r.age >= r.leaves + HURL_FLIES - HURL_MARK) aimRock(f, r);
                // (A jab of his arm if he isn't in the middle of something with it.)
                if (r.age == r.leaves - 8 && f.casting == null && f.breathAge < 0 && f.recover <= 0) { f.swing(Swing.SEND, 8); f.holdSwing = f.ticks + 14; }
            }
            if (r.age == r.leaves) {
                if (!r.marked()) { f.rocks.remove(r); continue; }
                SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_ROCK_THROWN, r.hang, r.to, (float) ROCK, null, 0, r.seed);
                f.sound(r.hang, SoundEvents.ENDER_DRAGON_FLAP, 1.2F, 1.5F);
            }
            if (r.age < r.leaves + HURL_FLIES) continue;
            f.rocks.remove(r);
            for (LivingEntity foe : f.foes(r.to, ROCK + 1))
                if (Math.hypot(foe.getX() - r.to.x, foe.getZ() - r.to.z) <= ROCK + foe.getBbWidth() / 2 && Math.abs(foe.getY() - r.to.y) < 2.6 && f.land(foe, ROCK_DAMAGE, false, r.hang))
                    Inheritance.throwOff(foe, flat(foe.position().subtract(r.hang)).scale(0.45).add(0, 0.28, 0));
            CameraShakePayload.sendAround(f.level, r.to, 18, 0.35F, 7);
            f.sound(r.to, SoundEvents.DEEPSLATE_BREAK, 1.8F, 0.55F);
            f.sound(r.to, SoundEvents.GENERIC_EXPLODE.value(), 0.7F, 1.1F);
        }
    }

    /** Someone's power took hold of a rock: enough of it, and it goes back into him. */
    static void turn(Inheritance f, Rock r, @Nullable ServerPlayer by, float share) {
        if (r.returning >= 0 || !f.rocks.contains(r)) return;
        r.turned += share;
        if (r.turned < 1) return;
        r.turnedAt = r.at();
        r.returning = 0;
        r.by = by;
        // The rock it was is gone from his; a small one is thrown at him from there.
        SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_ROCK_THROWN, r.turnedAt, f.body.position().add(0, 1.2, 0), 1, f.sylar, 0, r.seed | 1 << 20);
        f.sound(r.turnedAt, SoundEvents.CHAIN_BREAK, 1.2F, 0.8F);
    }

    // ------------------------------------------------------------------
    // The Siphon
    // ------------------------------------------------------------------

    private static boolean reaches(Inheritance f, ServerPlayer p) {
        return p.distanceTo(f.body) <= SIPHON_REACH && EndMoves.seen(f.level, f.body.getEyePosition(), p.getEyePosition()) && !SuitDrain.powered(p).isEmpty();
    }

    /**
     * The Siphon: lightning feels its way down to whoever is wearing something charged. The mark is where they stood: out of it
     * they keep all of it. In it, every worn thing that runs on power is empty and stays so for as long as he has the charge.
     * Everyone who wears any is marked at once.
     */
    static final Move SIPHON_MOVE = new Move("siphon", 1, SIPHON, SIPHON_EVERY, true, false, true,
            (f, t, d) -> { for (ServerPlayer p : f.fighters()) if (reaches(f, p)) return f.ticks > 120 ? 24 : 0; return 0; },
            (f, t) -> {
                f.siphons.clear();
                for (ServerPlayer p : f.fighters()) if (reaches(f, p) && f.siphons.size() < SIPHONS_AT_ONCE) f.siphons.put(p.getUUID(), f.grounded(p.position()) ? f.floor(p.position()) : p.position());
                // Asked for by the console with nobody charged: he reaches for them all the same.
                if (f.siphons.isEmpty()) f.siphons.put(t.getUUID(), f.floor(t.position()));
                f.facing = flat(t.position().subtract(f.body.position()));
                f.swing(Swing.SIPHON, SIPHON);
                for (var mark : f.siphons.entrySet()) {
                    Entity who = f.level.getEntity(mark.getKey());
                    Vec3 at = mark.getValue();
                    SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_MARK, at, at.add(SIPHON_MARK, 0, 0), (float) SIPHON_MARK, f.sylar, 0, Inheritance.seed(Shape.SLAM, SIPHON, 0, false) | 1 << 20);
                    SetPiecePayload.sendSeeded(f.level, Piece.INHERIT_SIPHON, at, f.body.position().add(0, 2.6, 0), 1, f.sylar, 0, who == null ? -1 : who.getId());
                    Telegraphs.circle(f.level, at, SIPHON_MARK, SIPHON);
                    f.sound(at, SoundEvents.TRIDENT_RETURN, 1.2F, 1.7F);
                }
                f.sound(f.body.position(), SoundEvents.BEACON_POWER_SELECT, 1.4F, 1.8F);
                f.warnOnce("siphon");
                return true;
            },
            f -> { f.still(); f.face(f.facing); if (f.castAge % 7 == 3) f.sound(f.body.position().add(0, 2.4, 0), SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.9F, 1.7F); },
            f -> {
                int emptied = 0;
                ServerPlayer shorted = null;
                for (var mark : f.siphons.entrySet()) {
                    Vec3 at = mark.getValue();
                    for (LivingEntity foe : f.foes(at, SIPHON_MARK + 1)) {
                        if (!(foe instanceof ServerPlayer p) || Math.hypot(p.getX() - at.x, p.getZ() - at.z) > SIPHON_MARK + 0.2 || Math.abs(p.getY() - at.y) > 3) continue;
                        // Current is an electrokinetic's before it is his: one who pushes back sends it up his own arm.
                        if (BossLocks.has(p, ModAbilities.ELECTROKINESIS_ID) && BossLocks.usedWithin(p, SIPHON)) { shorted = p; continue; }
                        BossLocks.Key slip = BossLocks.key(p, BossLocks.Lock.UNBLOCKABLE);
                        if (slip != null && slip.strong() && BossLocks.usedWithin(p, SIPHON - 6)) continue;
                        // (Asked before it lands: the blow itself takes some.)
                        boolean charged = !SuitDrain.powered(p).isEmpty();
                        if (!f.land(p, SIPHON_DAMAGE, false, f.body.position())) continue;
                        f.e.suits.take(p, 1, SIPHON_KEEPS, false);
                        if (charged) { emptied++; p.inventoryMenu.broadcastChanges(); }
                    }
                    f.sound(at, SoundEvents.TRIDENT_THUNDER.value(), 0.9F, 1.6F);
                    CameraShakePayload.sendAround(f.level, at, 16, 0.4F, 8);
                }
                f.siphons.clear();
                if (shorted != null) { f.sayOnce("shorted"); f.stagger(REELS + 12); f.wear(0.25F); return; }
                f.recover = f.recovering = 0;
                if (emptied == 0) { f.recover = f.recovering = RECOVER; f.holdSwing = f.ticks + 8; return; }
                f.chargedUntil = f.ticks + SIPHON_KEEPS;
                f.laughing = LAUGHS;
                f.holdSwing = f.ticks + LAUGHS + 4;
                SetPiecePayload.send(f.level, Piece.INHERIT_CHARGED, f.body.position(), f.body.position().add(0, 1, 0), 1, f.sylar);
                f.sound(f.body.position(), SoundEvents.BEACON_ACTIVATE, 1.4F, 1.8F);
                String line = "endgame.heroesevolved.sylar.say.siphon" + (1 + f.siphoned++ % 3);
                for (ServerPlayer p : f.party()) SylarVoice.sayNow(p, line);
            });

    static void tickLaugh(Inheritance f) {
        f.stay();
        int age = LAUGHS - --f.laughing;
        if (age == 5) f.swing(Swing.LAUGH, LAUGHS);
        if (age == 8 || age == 14 || age == 19 || age == 27 || age == 33) f.sound(f.body.getEyePosition(), SoundEvents.WITCH_CELEBRATE, 1.6F, 0.5F + 0.04F * (age % 3));
        if (f.laughing <= 0) f.rest = 8;
    }
}
