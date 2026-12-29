package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerFeedback;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;


/**
 * Matter Assembly's five keys, six presses each: five pieces, and where to put them. There isn't a key for making machines. Put one down
 * touching another, and they lock ({@link Works#put}). Hold a key, and it's there in thin lines, with its name; let go, and it's real.
 */
public final class AssemblyMoves {
    /** The keys keep the names they had: Plate is Barricade's, Spring is Cage's, Wheel is Causeway's and Eye is Cathedral's. */
    public enum Move {
        PLATE("matter_assembly_barricade", BitKind.PLATE), BLADE("matter_assembly_shard_lance", BitKind.BLADE), SPRING("matter_assembly_cage", BitKind.SPRING),
        WHEEL("matter_assembly_causeway", BitKind.WHEEL), EYE("matter_assembly_cathedral", BitKind.EYE);
        public final String key; public final BitKind kind;
        Move(String key, BitKind kind) { this.key = key; this.kind = kind; }
    }
    /** What a held spring takes to wind once and twice more; how long a blade is drawn back for a long one. */
    static final int WINDS = 10, DRAWN = Press.HOLD + 5;
    static final int SKYWALK_LEVEL = 3, RIDE_LEVEL = 6;
    private AssemblyMoves() {}

    static boolean mine(ServerPlayer p) { return !p.isSpectator() && PowerRules.canAct(p) && MatterAssemblyService.authorized(p); }
    public static int level(ServerPlayer p) { return NewPowers.level(p, ModAbilities.MATTER_ASSEMBLY_ID); }
    static int tier(ServerPlayer p) { return Math.max(1, MimicryService.workingTier(p, ModAbilities.MATTER_ASSEMBLY_ID)); }
    /** Both their hands are on something they haven't let go of yet. */
    static boolean busy(ServerPlayer p) { return Casts.running(p, Hands.class) != null; }

    // ---- The keys
    public static boolean canUse(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        if (!mine(p)) return false;
        if (BigMachine.of(p) != null) return BigMachine.can(p, move);
        if (Chips.CHIPS.spent(p)) { pose(p, ArmPose.MATTER_NOTHING, 18); return refuse(p, "assembly.heroesevolved.empty"); }
        if (busy(p)) return false;
        Press how = Press.of(p);
        return can(p, move, how);
    }
    private static boolean can(ServerPlayer p, Move move, Press how) {
        // What only wants something looked at, or thrown, wants no room.
        switch (move) {
            case PLATE -> { if (how == Press.SNEAK && turns(p) != null || how == Press.TAP && hinged(p) != null) return true; }
            case BLADE -> { if (how != Press.SNEAK) return Shards.room(p, how == Press.AIR ? 3 : 1) && !(how == Press.SPRINT && Disc.out(p)); }
            case SPRING -> { if (how == Press.SPRINT) return true; }
            case WHEEL -> { if (how != Press.SNEAK) return true; }
            case EYE -> { if (how == Press.DODGE) return attacker(p, 8) != null || refuse(p, "assembly.heroesevolved.nobody"); }
        }
        return Works.can(p, Fit.look(p, move.kind, how, move == Move.PLATE ? AssemblyGeometry.PLATE : 1));
    }
    static boolean refuse(ServerPlayer p, String why, Object... with) { say(p, why, with); return false; }

    /** Free, before any cooldown: marks the key as down, and starts and ends the Big Machine. */
    public static boolean followUp(AbilityUseContext c, Move move) {
        ServerPlayer p = c.player();
        Press.down(p, move.key);
        if (move == Move.PLATE && Press.held(p, Move.BLADE.key) || move == Move.BLADE && Press.held(p, Move.PLATE.key)) {
            // They can get out of it once it's had its eight seconds: any sooner, and both fists together would do it by accident.
            if (Chips.CHIPS.surging(p)) return p.getServer().overworld().getGameTime() - Chips.CHIPS.pool(p).surgeAt >= BigMachine.LASTS && Chips.CHIPS.endSurge(p);
            if (Chips.CHIPS.ready(p) && mine(p)) { Casts.stop(p, Hands.class); return Chips.CHIPS.surge(p, false); }
        }
        return false;
    }
    public static boolean press(AbilityUseContext c, Move move) { return press(c.player(), move, Press.of(c.player())); }
    /** {@code how} is asked for by name in the tests and the previews. */
    public static boolean press(ServerPlayer p, Move move, Press how) {
        boolean cast;
        if (BigMachine.of(p) != null) cast = BigMachine.press(p, move);
        else {
            // Getting on with something else is getting off it, till they've the knack.
            Wheels.Ride ride = Casts.running(p, Wheels.Ride.class);
            if (ride != null && ride.lasts && !AssemblyHidden.handsFree(p)) ride.stop();
            cast = switch (move) {
                case PLATE -> plate(p, how);
                case BLADE -> blade(p, how);
                case SPRING -> spring(p, how);
                case WHEEL -> wheel(p, how);
                case EYE -> eye(p, how);
            };
        }
        if (cast && how == Press.DODGE) Press.spend(p);
        if (cast) MasteryService.markPowerUse(p, ModAbilities.MATTER_ASSEMBLY_ID);
        return cast;
    }
    /** An awakening's, which nobody is steering: a piece where they've been turned to face, whatever their feet are doing. */
    public static Work unbidden(ServerPlayer p, BitKind kind) { return mine(p) ? put(p, Fit.look(p, kind, Press.TAP, kind == BitKind.PLATE ? 2 : 1), null) : null; }
    public static void release(ServerPlayer p, Move move) { Press.up(p, move.key); }

    // ---- Plate
    /** Their own plate, looked at with their head down: a crouch turns it a quarter round. */
    private static Work turns(ServerPlayer p) { return Works.aimed(p, 8, w -> w.alone(BitKind.PLATE) && !w.flat && !w.cells.isEmpty()); }
    private static Work hinged(ServerPlayer p) { return AssemblySkills.has(p, AssemblySkills.HINGE) ? Works.aimed(p, 10, w -> w.alone(BitKind.PLATE) && !w.flat && !w.cells.isEmpty()) : null; }
    private static boolean plate(ServerPlayer p, Press how) {
        Work own = how == Press.SNEAK ? turns(p) : null, door = how == Press.TAP ? hinged(p) : null;
        if (own != null && Loose.turn(own)) { pose(p, ArmPose.MATTER_TURN, 12); return true; }
        if (door != null && Loose.swing(door)) { pose(p, ArmPose.MATTER_SHOVE, 12); return true; }
        switch (how) {
            case TAP, SNEAK -> go(new Puts(p, Move.PLATE, how));
            case AIR -> {
                if (put(p, Fit.look(p, BitKind.PLATE, how, 2), ArmPose.MATTER_UNDERFOOT) == null) return false;
                p.setDeltaMovement(p.getDeltaMovement().multiply(1, 0, 1)); p.hurtMarked = true; p.resetFallDistance(); Throws.cushion(p, 30);
                if (level(p) >= SKYWALK_LEVEL) go(new Bridges.Skywalk(p));
            }
            case SPRINT -> { if (put(p, Fit.look(p, BitKind.PLATE, how, 2), ArmPose.MATTER_STEP) == null) return false; Throws.cushion(p, 20); }
            case DODGE -> {
                LivingEntity foe = attacker(p, 6);
                if (put(p, Fit.look(p, BitKind.PLATE, how, 2), ArmPose.MATTER_SLAM) == null) return false;
                StyleMotion.evade(p, 8);
                // They've already swung: it's their arm that finds it.
                if (foe != null) { StyleHits.away(foe, p.position(), forward(p), .55, .1); foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 3, false, false, true), p); foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 40, 0, false, false, true), p); }
                sound(p, p.position(), SoundEvents.SHIELD_BLOCK, 1, .8F);
            }
        }
        return true;
    }

    // ---- Blade
    static float shard(ServerPlayer p) { return 4.5F + tier(p) * 1.1F; }
    private static boolean blade(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> {
                // Something it would go with, looked at: it goes there. Otherwise it's thrown.
                if (!Press.held(p, Move.BLADE.key)) return flick(p);
                go(new Draws(p));
            }
            case SNEAK -> go(new Puts(p, Move.BLADE, how));
            case AIR -> {
                pose(p, ArmPose.MATTER_THREE, 14);
                Vec3 along = forward(p), from = p.position().add(0, .4, 0);
                for (int i = 0; i < 3; i++) {
                    Vec3 to = from.add(along.scale(-1.1 + i * 1.6)).add(0, -3, 0), way = to.subtract(from).normalize();
                    after(p, i * 2, () -> { Shards.throwOne(p, p.position().add(0, .3, 0), way, shard(p) * .75F).far(28); sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), .6F, 1.7F); });
                }
                StyleMotion.push(p, new Vec3(p.getDeltaMovement().x, Math.max(.18, p.getDeltaMovement().y), p.getDeltaMovement().z));
            }
            case SPRINT -> { pose(p, ArmPose.MATTER_DISC, 14); go(new Disc(p)); }
            case DODGE -> {
                // It was in the way of their hand.
                LivingEntity foe = attacker(p, 5);
                pose(p, ArmPose.MATTER_PARRY, 12);
                Vec3 at = foe == null ? p.getEyePosition().add(p.getLookAngle()) : Casts.centre(foe).lerp(p.getEyePosition(), .45);
                show(p, Piece.MATTER_PARRY, at, at.add(foe == null ? forward(p) : foe.position().subtract(p.position())), 1, p);
                if (foe != null) { StyleHits.hurt(p, foe, shard(p) * 1.25F); StyleHits.away(foe, p.position(), forward(p), .4, .1); foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 80, 1, false, false, true), p); }
                sound(p, at, SoundEvents.TRIDENT_HIT, 1, 1.4F);
            }
        }
        return true;
    }
    static boolean flick(ServerPlayer p) {
        Fit f = Fit.look(p, BitKind.BLADE, Press.TAP, 1);
        if (f.with() != null || Ballista.near(p, f.at())) { put(p, f, ArmPose.MATTER_SET); return true; }
        pose(p, ArmPose.MATTER_FLICK, 10);
        Shards.throwOne(p, hand(p), p.getLookAngle(), shard(p)).splits();
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, .9F, 1.8F);
        sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), .7F, 1.6F);
        return true;
    }
    /** Let go at once and it's flicked; held, it's drawn back, and it's a long one. */
    static final class Draws extends Hands {
        Draws(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (held(Move.BLADE)) {
                if (age == Press.HOLD) { pose(p, ArmPose.MATTER_DRAWN, AssemblyGeometry.MOST_HELD + 10); sound(p, p.position(), SoundEvents.AMETHYST_CLUSTER_PLACE, .8F, .8F); }
                Fit f = Fit.look(p, BitKind.BLADE, Press.TAP, 1);
                if (f.with() != null && age < Press.HOLD) Works.ghost(p, f, true); else if (age == Press.HOLD) Works.unghost(p);
                return age < AssemblyGeometry.MOST_HELD;
            }
            Works.unghost(p);
            if (age < Press.HOLD) flick(p);
            else {
                pose(p, ArmPose.MATTER_LONG, 16);
                Shards.throwOne(p, hand(p), p.getLookAngle(), shard(p) * 1.45F).sticks();
                sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), 1, .9F);
            }
            return false;
        }
        @Override protected void end() { Works.unghost(p); }
    }
    /** Out ten blocks and back into the hand. Whatever it meets has it both ways. */
    static final class Disc extends Out {
        static final double GOES = 11, SPEED = 1.35;
        Vec3 at; final Vec3 way; double out; boolean back; final java.util.Set<java.util.UUID> struck = new java.util.HashSet<>();
        Disc(ServerPlayer p) { super(p); at = hand(p); way = p.getLookAngle(); sound(p, at, SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.6F); }
        static boolean out(ServerPlayer p) { return Casts.running(p, Disc.class) != null; }
        @Override protected boolean tick() {
            Vec3 to = back ? hand(p).subtract(at) : way;
            if (back && to.length() < SPEED) { pose(p, ArmPose.MATTER_CALL, 8); sound(p, at, SoundEvents.AMETHYST_BLOCK_CHIME, .7F, 1.7F); return false; }
            Vec3 next = at.add(to.normalize().scale(SPEED));
            if (!back && (out += SPEED) >= GOES || !StyleHits.exposed(p, at, next) && !back) { back = true; struck.clear(); }
            else {
                show(p, Piece.MATTER_SHARD, at, next, 1.5F + Shards.FLAT + Shards.GOES_ON, null);
                for (LivingEntity t : StyleHits.foes(p, next, 1.1)) if (struck.add(t.getUUID())) { StyleHits.hurt(p, t, shard(p) * .7F); sound(p, next, SoundEvents.AMETHYST_CLUSTER_BREAK, .6F, 1.6F); }
                at = next;
            }
            return age < 60;
        }
    }

    // ---- Spring
    private static boolean spring(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> go(new Puts(p, Move.SPRING, how));
            case SNEAK -> go(new Lines(p));
            case AIR -> {
                Work w = put(p, Fit.look(p, BitKind.SPRING, how, 1), ArmPose.MATTER_BOUNCED);
                if (w == null) return false;
                w.yaw = p.getYRot();
                Loose.goes(w, p);
            }
            case SPRINT -> {
                pose(p, ArmPose.MATTER_BOUND, 20);
                show(p, Piece.MATTER_BOUNCED, p.position(), p.position().add(forward(p)), 1, null);
                Vec3 v = AssemblyGeometry.lob(p.position(), p.position().add(forward(p).scale(AssemblyGeometry.STRIDES)), 1.7, true);
                StyleMotion.push(p, v); StyleMotion.cushion(p, 60); Throws.cushion(p, 60);
                sound(p, p.position(), SoundEvents.PISTON_EXTEND, .7F, 1.7F);
            }
            case DODGE -> {
                LivingEntity foe = attacker(p, 6);
                Work w = put(p, Fit.look(p, BitKind.SPRING, how, 1), ArmPose.MATTER_UNDER);
                if (w == null) return false;
                if (foe != null && Throws.may(p, foe)) { Loose.goes(w, foe); StyleHits.hurt(p, foe, 3 + tier(p) * .5F); }
            }
        }
        return true;
    }
    /** For a friend: it's set where they looked as they pressed, and while it's held they choose where whoever steps on it comes down. */
    static final class Lines extends Hands {
        final Fit f; Vec3 lands;
        Lines(ServerPlayer p) { super(p); f = Fit.look(p, BitKind.SPRING, Press.SNEAK, 1); }
        @Override protected void open() { pose(p, ArmPose.MATTER_LINE, 30); }
        @Override protected boolean tick() {
            Vec3 at = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 28);
            Vec3 off = at.subtract(f.at());
            lands = off.horizontalDistance() < 2 ? null : off.horizontalDistance() > 20 ? f.at().add(off.multiply(1, 0, 1).normalize().scale(20)).add(0, Math.clamp(off.y, -10, 8), 0) : at.y > f.at().y + 10 ? null : at;
            if (held(Move.SPRING) && age < AssemblyGeometry.MOST_HELD) {
                if (age % 8 == 0) pose(p, ArmPose.MATTER_LINE, 14);
                if (age % 2 == 0) { Works.ghost(p, f, true); if (lands != null) show(p, Piece.MATTER_LINE, f.at(), lands, 1, p); }
                return true;
            }
            Works.unghost(p);
            Work w = put(p, f, ArmPose.MATTER_PUT);
            if (w != null && w.alone(BitKind.SPRING) && lands != null && age > 3) { w.lands = lands; w.tell = true; }
            return false;
        }
        @Override protected void end() { Works.unghost(p); }
    }

    // ---- Wheel
    private static boolean wheel(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP -> { go(new Spins(p)); yield true; }
            case SNEAK -> { go(new Puts(p, Move.WHEEL, how)); yield true; }
            case AIR -> Wheels.lands(p);
            case SPRINT -> Wheels.skates(p);
            case DODGE -> Wheels.toes(p);
        };
    }
    /** Let go at once and it's bowled, or put to whatever they're looking at; held, they're on it. */
    static final class Spins extends Hands {
        Spins(ServerPlayer p) { super(p); }
        @Override protected void open() { if (!held(Move.WHEEL)) { tap(); stop(); } }
        private void tap() {
            Fit f = Fit.look(p, BitKind.WHEEL, Press.TAP, 1);
            if (f.with() != null || Ballista.near(p, f.at())) put(p, f, ArmPose.MATTER_SET);
            else if (Matter.of(p) >= Matter.PIECE) Wheels.bowl(p);
            else say(p, "assembly.heroesevolved.no_matter");
        }
        @Override protected boolean tick() {
            Fit f = Fit.look(p, BitKind.WHEEL, Press.TAP, 1);
            if (held(Move.WHEEL) && age < Press.HOLD) { if (f.with() != null) Works.ghost(p, f, true); return true; }
            Works.unghost(p);
            if (age < Press.HOLD) tap();
            else if (level(p) >= RIDE_LEVEL) { if (Casts.running(p, Wheels.Ride.class) == null) Wheels.ride(p); }
            else tap();
            return false;
        }
        @Override protected void end() { Works.unghost(p); }
    }

    // ---- Eye
    private static boolean eye(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> go(new Points(p));
            case SNEAK -> go(new Puts(p, Move.EYE, how));
            case AIR -> { return put(p, Fit.look(p, BitKind.EYE, how, 1), ArmPose.MATTER_HANG) != null; }
            case SPRINT -> {
                for (Work w : Works.of(p)) if (w.shoulder) Works.apart(w, false);
                if (!Matter.take(p, Matter.PIECE)) return refuse(p, "assembly.heroesevolved.no_matter");
                Work w = new Work(p, BitKind.EYE, p.position().add(0, 1.5, 0), p.getYRot(), Matter.PIECE);
                w.shoulder = true; w.hung = true;
                Works.add(w);
                pose(p, ArmPose.MATTER_SHOULDER, 14);
                sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, .9F, 1.5F);
            }
            case DODGE -> {
                LivingEntity foe = attacker(p, 8);
                if (foe == null) return false;
                pose(p, ArmPose.MATTER_SEEN, 14);
                Casts.stop(p, Knows.class);
                go(new Knows(p, foe));
                sound(p, p.position(), SoundEvents.SPYGLASS_USE, 1, 1.3F);
            }
        }
        return true;
    }
    /** Let go at once and it sits there and watches; held, it looks where they point, and calls out whatever's coming. */
    static final class Points extends Hands {
        static final double FAR = 32;
        final java.util.Set<java.util.UUID> told = new java.util.HashSet<>();
        Points(ServerPlayer p) { super(p); }
        @Override protected void open() { if (!held(Move.EYE)) { tap(); stop(); } }
        private void tap() { put(p, Fit.look(p, BitKind.EYE, Press.TAP, 1), ArmPose.MATTER_LOOK_THERE); }
        @Override protected boolean tick() {
            if (!held(Move.EYE)) {
                Works.unghost(p);
                if (age < Press.HOLD) tap();
                return false;
            }
            if (age < Press.HOLD) { Works.ghost(p, Fit.look(p, BitKind.EYE, Press.TAP, 1), true); return true; }
            if (age == Press.HOLD) Works.unghost(p);
            if (age % 8 == 7) pose(p, ArmPose.MATTER_POINTS, 14);
            if (age % 5 != 2) return age < 200;
            double far = Machines.sight(p, FAR);
            Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
            show(p, Piece.MATTER_CONE, eye, eye.add(look.scale(far)), 1, p);
            LivingEntity near = null;
            for (LivingEntity t : StyleHits.foes(p, eye, far)) {
                Vec3 to = Casts.centre(t).subtract(eye);
                if (to.normalize().dot(look) < .78 || !Shards.visible(p, eye, t) && !(AssemblySkills.has(p, AssemblySkills.KEYHOLE) && to.length() < 16)) continue;
                // It's marked for four seconds, for them and everybody with them.
                AssemblySight.mark(p, t, 80);
                if (told.add(t.getUUID()) && (near == null || t.distanceToSqr(p) < near.distanceToSqr(p))) near = t;
            }
            if (near != null) {
                say(p, "assembly.heroesevolved.coming", near.getDisplayName(), Math.round(near.distanceTo(p)));
                sound(p, eye, SoundEvents.NOTE_BLOCK_CHIME.value(), .6F, 1.5F);
            }
            return age < 200;
        }
        @Override protected void end() { Works.unghost(p); }
    }
    /** It's seen that blow before. The next one from them, it shows them early: half as hard, and as good as a dodge. */
    static final class Knows extends Out {
        static final int LASTS = 120;
        final LivingEntity foe;
        Knows(ServerPlayer p, LivingEntity foe) { super(p); this.foe = foe; }
        @Override protected boolean tick() {
            if (age % 10 == 1) { AssemblySight.mark(p, foe, 12); show(p, Piece.MATTER_KNOWS, Casts.centre(foe), p.getEyePosition(), 1, foe); }
            return foe.isAlive() && age < LASTS;
        }
        static boolean blow(ServerPlayer p, Entity by) {
            Knows k = Casts.running(p, Knows.class);
            if (k == null || by != k.foe) return false;
            k.stop();
            Press.dodge(p, k.foe);
            pose(p, ArmPose.MATTER_SEEN, 8);
            sound(p, p.position(), SoundEvents.SPYGLASS_STOP_USING, 1, 1.5F);
            return true;
        }
    }

    // ---- Putting one down
    /** Held, it's there in thin lines, with its name; let go, it's real. A held plate goes on, and a held spring winds. */
    static final class Puts extends Hands {
        final Move move; final Press how; int size = 1;
        Puts(ServerPlayer p, Move move, Press how) { super(p); this.move = move; this.how = how; }
        private int wide() { return move != Move.PLATE ? 1 : how == Press.SNEAK ? 2 : Math.min(AssemblyGeometry.WIDEST, 2 + Math.max(0, age - Press.HOLD) / AssemblyGeometry.WIDENS); }
        @Override protected void open() { if (!held(move)) { down(); stop(); } }
        private void down() {
            Fit f = Fit.look(p, move.kind, how, wide());
            Work w = put(p, f, how == Press.SNEAK ? ArmPose.MATTER_SET : move == Move.PLATE ? f.flat() ? ArmPose.MATTER_LAY : ArmPose.MATTER_PLATE : size > 1 ? ArmPose.MATTER_LET_GO : ArmPose.MATTER_PUT);
            if (w == null) return;
            if (move == Move.SPRING && size > 1) { w.size = size; w.tell = true; }
            if (move == Move.EYE && how == Press.SNEAK && w.alone(BitKind.EYE)) { w.guard = true; w.until = w.now() + AssemblyGeometry.GUARD; w.tell = true; say(p, "assembly.heroesevolved.on_guard"); }
        }
        @Override protected boolean tick() {
            if (!held(move) || age >= AssemblyGeometry.MOST_HELD) { Works.unghost(p); down(); return false; }
            Fit f = Fit.look(p, move.kind, how, wide());
            if (move == Move.SPRING) {
                int was = size;
                size = Math.min(3, 1 + Math.max(0, age - Press.HOLD) / WINDS);
                if (age == Press.HOLD) pose(p, ArmPose.MATTER_WIND, AssemblyGeometry.MOST_HELD);
                if (age > Press.HOLD && age % (size < 3 ? 3 : 8) == 0) sound(p, p.position(), SoundEvents.NOTE_BLOCK_HAT.value(), .5F, 1.2F + size * .25F);
                if (size > was) sound(p, p.position(), SoundEvents.COPPER_PLACE, .9F, 1 + size * .2F);
            } else if (age % 8 == 4) pose(p, ArmPose.MATTER_MEASURE, 14);
            Works.ghost(p, move == Move.SPRING && f.makes() == null ? new Fit(f.kind(), f.at(), f.yaw(), f.flat(), f.hung(), size, f.cells(), f.with(), f.built()) : f, Matter.of(p) >= Math.min(f.costs(), Matter.PIECE));
            return true;
        }
        @Override protected void end() { Works.unghost(p); }
    }
    /** Out of the hand folded, and down it goes. Clack, if it's touching something: then it's both hands and a hip, and a step back to look. */
    static Work put(ServerPlayer p, Fit f, ArmPose pose) {
        if (Ballista.near(p, f.at()) && Ballista.load(p, f.kind())) {
            pose(p, ArmPose.MATTER_LOCK, 24);
            show(p, Piece.MATTER_FLIES, hand(p), f.at().add(0, 1, 0), 1 + f.kind().ordinal(), p);
            return null;
        }
        // One off the inside of the shell costs nothing.
        if (f.kind() == BitKind.PLATE && AssemblyUltimates.Citadel.takesOne(p)) Matter.give(p, Math.min(f.costs(), Matter.PIECE));
        boolean locks = f.makes() != null;
        Work w = Works.put(p, f);
        if (w == null) return null;
        if (pose != null) pose(p, locks ? ArmPose.MATTER_LOCK : pose, locks ? 30 : 14);
        show(p, Piece.MATTER_FLIES, hand(p), f.at().add(0, .3, 0), 1 + f.kind().ordinal(), p);
        if (!locks) sound(p, f.at(), f.kind() == BitKind.PLATE ? SoundEvents.AMETHYST_CLUSTER_PLACE : SoundEvents.COPPER_PLACE, .9F, 1.3F);
        return w;
    }

    // ---- Shared by the moves
    /** Something of theirs that goes on whatever else they do. */
    abstract static class Out extends Casts.Cast {
        Out(ServerPlayer p) { super(p, ModAbilities.MATTER_ASSEMBLY_ID); }
        @Override protected boolean loose() { return true; }
        @Override protected boolean allowed() { return mine(p); }
        /** What it does the moment it begins. */
        protected void open() {}
        final boolean held(Move move) { return Press.held(p, move.key); }
    }
    /** Has both their hands, so only one at a time. It stops if they're stopped. */
    abstract static class Hands extends Out {
        Hands(ServerPlayer p) { super(p); }
        @Override protected boolean loose() { return false; }
    }
    static <T extends Out> T go(T cast) { Casts.start(cast); cast.open(); return cast; }
    private static final class Later extends Out {
        final int at; final Runnable what;
        Later(ServerPlayer p, int at, Runnable what) { super(p); this.at = at; this.what = what; }
        @Override protected boolean tick() { if (age < at) return true; what.run(); return false; }
    }
    static void after(ServerPlayer p, int ticks, Runnable what) { if (ticks <= 0) what.run(); else Casts.start(new Later(p, ticks, what)); }

    // ---- Who
    static LivingEntity aimed(ServerPlayer p, double range) { return StyleHits.aimed(p, range, .7); }
    /** A friend they're looking at, or a stranger who's crouching to say yes. */
    static LivingEntity friend(ServerPlayer p, double range) {
        return com.jayptucker.heroesevolved.ability.Targeting.livingEntityInSight(p, range, t -> t != p && (com.jayptucker.heroesevolved.team.Allies.allied(p, t) || t instanceof ServerPlayer q && q.isShiftKeyDown()));
    }
    /** Whoever swung at them just now, or the foe they look at, or whoever is nearest. */
    static LivingEntity attacker(ServerPlayer p, double reach) {
        LivingEntity foe = Press.evaded(p);
        if (foe != null && foe.isAlive() && foe.distanceToSqr(p) <= reach * reach) return foe;
        foe = StyleHits.aimed(p, reach, 1);
        return foe != null ? foe : StyleHits.foes(p, p.position().add(0, .9, 0), reach).stream().min(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(p))).orElse(null);
    }

    // ---- Small things
    /** Just ahead of the casting hand, where everything's folded out of. */
    static Vec3 hand(ServerPlayer p) {
        Vec3 look = p.getLookAngle(), right = look.cross(new Vec3(0, 1, 0));
        if (right.lengthSqr() < 1e-4) right = new Vec3(1, 0, 0);
        return p.getEyePosition().add(look.scale(.55)).add(right.normalize().scale(.3)).subtract(0, .2, 0);
    }
    /** Until when each of them's in the middle of something their hands or feet are doing. */
    private static final java.util.Map<ServerPlayer, Long> ACTING = new java.util.WeakHashMap<>();
    static void pose(ServerPlayer p, ArmPose pose, int ticks) { ACTING.put(p, p.level().getGameTime() + Math.min(ticks, 12)); ArmPosePayload.show(p, pose, ticks); }
    /** How they stand on wheels, sent every few ticks. It never cuts short whatever else they're doing up there. */
    static void rides(ServerPlayer p, ArmPose pose) { if (p.level().getGameTime() >= ACTING.getOrDefault(p, 0L)) ArmPosePayload.show(p, pose, 14); }
    static void show(ServerPlayer p, Piece piece, Vec3 from, Vec3 to, double scale, Entity on) { show(p.serverLevel(), piece, from, to, scale, on); }
    static void show(ServerLevel level, Piece piece, Vec3 from, Vec3 to, double scale, Entity on) { SetPiecePayload.send(level, piece, from, to, (float) scale, on); }
    static void say(ServerPlayer p, String key, Object... with) { PowerFeedback.say(p, Component.translatable(key, with)); }
    static void sound(ServerPlayer p, Vec3 at, SoundEvent sound, float volume, float pitch) { p.serverLevel().playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch); }
    static Vec3 forward(ServerPlayer p) { return Vec3.directionFromRotation(0, p.getYRot()); }
}
