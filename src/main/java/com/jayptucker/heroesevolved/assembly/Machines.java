package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * What the ten machines do. Each has a way of noticing somebody ({@link #tick}), one thing it does when it goes off ({@link #go}), and a
 * moment that lands ({@link #land}). A third piece has it land twice. Any of them can be set off by hand, or by another one.
 */
final class Machines {
    /** What it's pulling behind it. */
    private static final Map<Work, List<Entity>> TOWED = new WeakHashMap<>();
    /** An Errand's: where it's going now, and what it has given up on. */
    private static final Map<Work, ItemEntity> AFTER = new WeakHashMap<>();
    private static final Map<Entity, Long> LEAVE = new WeakHashMap<>();
    private Machines() {}

    private static int tier(Work w) { return AssemblyMoves.tier(w.owner); }
    /** How far it can see: twice as far with a Long Look. */
    static double sight(ServerPlayer p, double far) { return AssemblySkills.has(p, AssemblySkills.LONG_LOOK) ? far * 2 : far; }
    /** A blow of one's own: the first an eye lands on anybody counts double, with a Long Look. */
    static void hit(Work w, LivingEntity t, float damage) {
        if (w.has(BitKind.EYE) && AssemblySkills.has(w.owner, AssemblySkills.LONG_LOOK) && w.seen.put(t.getUUID(), w.now()) == null) damage *= 2;
        Casts.hurt(w.owner, t, damage);
        EvolutionTrials.advance(w.owner, ModAbilities.MATTER_ASSEMBLY_ID);
    }
    private static List<LivingEntity> foes(Work w, AABB zone) { return w.level.getEntitiesOfClass(LivingEntity.class, zone, t -> Casts.foe(w.owner, t)); }
    /** Foes its eye can make out, nearest first. With a Keyhole it doesn't need to: walls are no trouble for the first sixteen blocks. */
    static List<LivingEntity> sees(Work w, double far) {
        Vec3 eye = eye(w);
        double through = AssemblySkills.has(w.owner, AssemblySkills.KEYHOLE) ? 16 : 0;
        return StyleHits.foes(w.owner, eye, far).stream().filter(t -> Casts.centre(t).distanceTo(eye) <= through || Shards.visible(w.owner, eye, t))
                .sorted(Comparator.comparingDouble(t -> t.distanceToSqr(w.at))).toList();
    }
    /** Where it looks from. */
    static Vec3 eye(Work w) { return w.at.add(0, w.machine() ? Math.min(1.35, w.tall()) : w.hung ? 0 : .75, 0); }
    /** The space under a Chopper's blade. */
    static AABB frame(Work w) {
        Vec3 side = w.facing().yRot((float) Math.PI / 2).scale(AssemblyGeometry.CHOPS_WIDE), deep = w.facing().scale(AssemblyGeometry.CHOPS_DEEP);
        Vec3 a = w.at.add(side).add(deep), b = w.at.subtract(side).subtract(deep), c = w.at.add(side).subtract(deep), d = w.at.subtract(side).add(deep);
        return new AABB(a, b).minmax(new AABB(c, d)).setMaxY(w.at.y + AssemblyGeometry.CHOPS_HIGH);
    }
    /** On top of a Kicker or a Cart. */
    private static AABB top(Work w, double half) { return new AABB(w.at, w.at).inflate(half, 0, half).setMinY(w.at.y - .1).setMaxY(w.at.y + .9); }
    private static boolean on(Work w, LivingEntity t, double half) { Vec3 off = t.position().subtract(w.at); return Math.abs(off.x) <= half && Math.abs(off.z) <= half && off.y > -.15 && off.y < .9; }

    // ---- When two lock, and when it's over
    static void locked(Work w) {
        w.phase = 0; w.rider = null; w.had.clear(); w.seen.clear(); w.home = w.at; w.way = w.facing();
        Lift.locked(w);
    }
    static void over(Work w) {
        if (w.rider instanceof LivingEntity r) Wheels.quick(r, false);
        TOWED.remove(w); AFTER.remove(w);
        for (ItemStack s : w.carries) drop(w, s);
        w.carries.clear();
    }
    private static void drop(Work w, ItemStack s) { if (!s.isEmpty()) w.level.addFreshEntity(new ItemEntity(w.level, w.at.x, w.at.y + .4, w.at.z, s)); }

    // ---- Going off
    /** It goes off, whoever set it off: false if it isn't ready to. */
    static boolean go(Work w, @Nullable LivingEntity who, float yaw, boolean byHand) {
        MachineKind kind = w.kind();
        if (w.gone || w.mending() || w.turned != Work.Turn.NOTHING || w.now() < w.readyAt) return false;
        double fast = AssemblyPartners.fast(w.owner);
        w.who = who; w.along = yaw; w.wentAt = w.now();
        int again = switch (kind) {
            case CHOPPER -> AssemblyGeometry.CHOP_AGAIN; case KICKER -> AssemblyGeometry.KICK_AGAIN; case SNAPPER -> AssemblyGeometry.SNAP_AGAIN; case CART -> 40;
            case RUNAWAY -> AssemblyGeometry.RUN_TICKS + AssemblyGeometry.RUN_RESTS; case SAW -> 20; case SHUTTER -> 60; case FLINGER -> AssemblyGeometry.FLING_AGAIN;
            case THROWER -> AssemblyGeometry.THROW_AGAIN; case ERRAND -> 20;
        };
        w.readyAt = w.now() + Math.max(2, Math.round(again / fast));
        w.strikeAt = w.now() + switch (kind) { case CHOPPER -> AssemblyGeometry.CHOP_LANDS; case FLINGER -> AssemblyGeometry.FLING_LANDS; default -> 0; };
        w.againAt = w.twice() && kind != MachineKind.RUNAWAY && kind != MachineKind.CART && kind != MachineKind.ERRAND ? w.now() + AssemblyGeometry.TWICE : -1;
        w.unseen = false;
        w.tell = true;
        // By hand it's a prod: the ones that go about turn the way they've been pointed.
        if (byHand && kind.rolls()) { w.yaw = yaw; w.way = w.facing(); w.home = w.at; }
        switch (kind) {
            case RUNAWAY -> { w.phase = AssemblyGeometry.RUN_TICKS * (w.twice() ? 2 : 1); if (byHand || who == null) w.way = w.facing(); else w.way = toward(w, who); }
            case CART -> { if (w.rider == null) w.phase = w.twice() ? 34 : 18; }
            case ERRAND -> { AFTER.remove(w); w.phase = 40; }
            case SHUTTER -> { w.phase = 40; w.aim = w.at.add(w.facing().scale(2)).add(0, 1.2, 0); }
            default -> {}
        }
        if (w.strikeAt == w.now()) land(w);
        Chips.went(w.owner);
        AssemblyHidden.went(w.owner, w);
        // One thing leads to another.
        if (AssemblySkills.has(w.owner, AssemblySkills.LEADS_ON)) Works.machines(w.owner).stream().filter(o -> o != w && o.level == w.level && o.chainAt < 0 && o.now() + 4 >= o.readyAt && o.middle().distanceTo(w.middle()) <= AssemblySkills.LEADS)
                .min(Comparator.comparingDouble(o -> o.at.distanceToSqr(w.at))).ifPresent(o -> { o.chainAt = o.now() + 4; AssemblyMoves.show(w.owner, Piece.MATTER_LEADS, w.middle(), o.middle(), 1, null); });
        return true;
    }
    private static Vec3 toward(Work w, Entity who) { Vec3 to = who.position().subtract(w.at).multiply(1, 0, 1); return to.lengthSqr() < 1e-3 ? w.facing() : to.normalize(); }

    /** What it does, landing. */
    private static void land(Work w) {
        ServerPlayer p = w.owner;
        switch (w.kind()) {
            case CHOPPER -> {
                sound(w, SoundEvents.ANVIL_LAND, .5F, 1.6F); sound(w, SoundEvents.PLAYER_ATTACK_SWEEP, 1, .7F);
                for (LivingEntity t : foes(w, frame(w))) { hit(w, t, AssemblyGeometry.chop(tier(w))); Casts.move(t, t.getDeltaMovement().multiply(.2, 0, .2).add(0, -.3, 0)); }
            }
            case KICKER -> {
                sound(w, SoundEvents.PISTON_EXTEND, 1, 1.3F);
                Vec3 way = Vec3.directionFromRotation(0, w.along);
                for (LivingEntity t : w.level.getEntitiesOfClass(LivingEntity.class, top(w, AssemblyGeometry.KICKER_HALF + .3), t -> on(w, t, AssemblyGeometry.KICKER_HALF + .3) && Throws.may(p, t))) {
                    Throws.along(p, t, way, AssemblyGeometry.KICKS + (w.size - 1) * 5, AssemblyGeometry.KICK_HIGH);
                    if (!Throws.friend(p, t)) EvolutionTrials.advance(p, ModAbilities.MATTER_ASSEMBLY_ID);
                }
            }
            case SNAPPER -> {
                sound(w, SoundEvents.IRON_DOOR_CLOSE, 1, 1.5F); sound(w, SoundEvents.SHEEP_SHEAR, 1, .7F);
                foes(w, new AABB(w.at, w.at).inflate(AssemblyGeometry.SNAPS, 0, AssemblyGeometry.SNAPS).setMinY(w.at.y - .3).setMaxY(w.at.y + .8)).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(w.at))).ifPresent(t -> {
                    hit(w, t, AssemblyGeometry.snap(tier(w)));
                    Captives.hold(p, t, Captives.How.ROOTED, AssemblyGeometry.HOLDS);
                    w.who = t;
                });
            }
            case FLINGER -> {
                sound(w, SoundEvents.PISTON_EXTEND, 1, .9F); sound(w, SoundEvents.PLAYER_ATTACK_SWEEP, .9F, .8F);
                Vec3 to = flings(w);
                w.aim = to;
                LivingEntity t = w.who != null && w.who.isAlive() && w.who.position().distanceTo(w.at) < AssemblyGeometry.FLINGS + 1.5 ? w.who
                        : w.level.getEntitiesOfClass(LivingEntity.class, new AABB(w.at, w.at).inflate(AssemblyGeometry.CUP).expandTowards(0, 1, 0), e -> Throws.may(p, e)).stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(w.at))).orElse(null);
                if (t == null || !Throws.may(p, t)) return;
                if (!Throws.friend(p, t)) hit(w, t, AssemblyGeometry.fling(tier(w)));
                if (!t.isAlive()) return;
                Throws.to(p, t, to, 2.5);
                if (!Throws.friend(p, t)) Casts.hurl(p, t, t.getDeltaMovement(), AssemblyGeometry.fling(tier(w)) + 2);
            }
            case THROWER -> {
                LivingEntity t = w.who != null && w.who.isAlive() ? w.who : null;
                Vec3 eye = eye(w), way = t != null ? Casts.centre(t).add(t.getDeltaMovement().multiply(2, 0, 2)).subtract(eye).normalize() : Vec3.directionFromRotation(0, w.along);
                w.aim = eye.add(way.scale(4));
                float damage = AssemblyGeometry.thrown(tier(w));
                if (t != null && AssemblySkills.has(p, AssemblySkills.LONG_LOOK) && w.seen.put(t.getUUID(), w.now()) == null) damage *= 2;
                Shards.Shard s = Shards.throwOne(p, eye.add(way.scale(.5)), way, damage).from(w);
                if (t != null && !Shards.visible(p, eye, t) && AssemblySkills.has(p, AssemblySkills.KEYHOLE)) s.through(eye.distanceTo(Casts.centre(t)) - .5);
                sound(w, SoundEvents.AMETHYST_BLOCK_RESONATE, .7F, 1.6F);
            }
            default -> {}
        }
    }
    /** Where a Flinger puts them: where its owner's looking, and no further than it can throw. */
    private static Vec3 flings(Work w) {
        ServerPlayer p = w.owner;
        Vec3 look = StyleHits.reach(p, p.getEyePosition(), p.getLookAngle(), 32), off = look.subtract(w.at);
        double most = 10 + w.size * 4, far = off.horizontalDistance();
        if (far < 3) off = Vec3.directionFromRotation(0, p.getYRot()).scale(most);
        else if (far > most) off = off.multiply(1, 0, 1).scale(most / far).add(0, off.y, 0);
        return w.at.add(off.x, Math.clamp(off.y, -12, 6), off.z);
    }

    // ---- Every tick
    static void tick(Work w) {
        long now = w.now();
        if (w.strikeAt == now && w.wentAt != now) land(w);
        if (w.againAt == now) { w.againAt = -1; w.wentAt = now; w.tell = true; int lands = switch (w.kind()) { case CHOPPER -> AssemblyGeometry.CHOP_LANDS; case FLINGER -> AssemblyGeometry.FLING_LANDS; default -> 0; }; w.strikeAt = now + lands; if (lands == 0) land(w); }
        if (w.chainAt >= 0 && now >= w.chainAt) { w.chainAt = -1; go(w, nearest(w), w.yaw, false); }
        if (w.turned != Work.Turn.NOTHING) { AssemblyHidden.turned(w); return; }
        switch (w.kind()) {
            case CHOPPER -> { if (now >= w.readyAt) foes(w, frame(w)).stream().findFirst().ifPresent(t -> go(w, t, w.yaw, false)); }
            case KICKER -> { if (now >= w.readyAt && !w.level.getEntitiesOfClass(LivingEntity.class, top(w, AssemblyGeometry.KICKER_HALF), t -> on(w, t, AssemblyGeometry.KICKER_HALF) && Throws.may(w.owner, t) && t.getDeltaMovement().y <= .1).isEmpty()) go(w, null, w.yaw, false); AssemblyHidden.toast(w); }
            case SNAPPER -> { if (now >= w.readyAt) foes(w, new AABB(w.at, w.at).inflate(AssemblyGeometry.SNAPS - .15, 0, AssemblyGeometry.SNAPS - .15).setMinY(w.at.y - .3).setMaxY(w.at.y + .6)).stream().findFirst().ifPresent(t -> go(w, t, w.yaw, false)); }
            case FLINGER -> { if (now >= w.readyAt) sees(w, sight(w.owner, AssemblyGeometry.FLINGS)).stream().filter(t -> !Casts.boss(t) && Throws.may(w.owner, t)).findFirst().ifPresent(t -> go(w, t, w.yaw, false)); }
            case THROWER -> { if (now >= w.readyAt) sees(w, sight(w.owner, AssemblyGeometry.THROWS)).stream().findFirst().ifPresent(t -> go(w, t, w.yaw, false)); }
            case SHUTTER -> shutter(w);
            case RUNAWAY -> runaway(w);
            case SAW -> saw(w);
            case CART -> cart(w);
            case ERRAND -> errand(w);
        }
    }
    private static @Nullable LivingEntity nearest(Work w) { return StyleHits.foes(w.owner, w.at, 8).stream().min(Comparator.comparingDouble(t -> t.distanceToSqr(w.at))).orElse(null); }
    private static void rolls(Work w) { if (w.now() % 2 == 0) w.tell = true; w.aim = w.way; }

    // ---- The one that gets in the way
    private static void shutter(Work w) {
        if (w.phase > 0) w.phase--;
        if (w.now() < w.readyAt && w.phase == 0) return;
        double far = sight(w.owner, AssemblyGeometry.SHUTS);
        for (Projectile s : Shots.near(w.owner, eye(w), far)) {
            // Only one that's coming at somebody of theirs, or at it, and only where the plate can best be got in front of it.
            if (!stops(w, s)) continue;
            Vec3 at = caught(w, s);
            if (at == null) continue;
            w.wentAt = w.now(); w.aim = at; w.tell = true; w.phase = 0; w.unseen = false;
            boolean first = w.twice() && w.againAt < 0;
            w.againAt = -1;
            w.readyAt = w.now() + (first ? 0 : Math.max(1, Math.round(AssemblyGeometry.SHUT_AGAIN / AssemblyPartners.fast(w.owner))));
            Shots.counted(w.owner, s);
            AssemblyMoves.show(w.owner, Piece.MATTER_BOUNCE, at, at.subtract(s.getDeltaMovement().normalize()), 2, null);
            sound(w, SoundEvents.SHIELD_BLOCK, 1, 1.3F);
            s.discard();
            Chips.went(w.owner);
            return;
        }
    }
    /** Where the plate meets a shot in the tick to come: where that passes nearest to it, or just in front of whoever it's about to hit. Null if that's further on. */
    @Nullable private static Vec3 caught(Work w, Projectile s) {
        Vec3 at = s.position(), v = s.getDeltaMovement();
        double most = Math.max(0, eye(w).subtract(at).dot(v) / v.lengthSqr());
        for (LivingEntity f : Casts.friends(w.owner, at, 12, true)) {
            Vec3 to = Casts.centre(f).subtract(at);
            double ahead = to.dot(v) / v.lengthSqr();
            if (ahead > 0 && to.subtract(v.scale(ahead)).length() < 1.6) most = Math.min(most, Math.max(0, ahead - .9 / v.length()));
        }
        return most > 1 ? null : at.add(v.scale(most));
    }
    private static boolean stops(Work w, Projectile s) {
        Vec3 v = s.getDeltaMovement(), at = s.position();
        if (v.lengthSqr() < .02) return false;
        for (LivingEntity f : Casts.friends(w.owner, at, 12, true)) {
            Vec3 to = Casts.centre(f).subtract(at);
            double ahead = to.dot(v.normalize());
            if (ahead > 0 && to.subtract(v.normalize().scale(ahead)).length() < 1.6) return true;
        }
        Vec3 to = w.middle().subtract(at);
        return to.dot(v) > 0 && to.length() < 3;
    }

    // ---- The one that's wound up
    private static void runaway(Work w) {
        if (w.phase <= 0) {
            Rolls.go(w, w.way, 0);
            // It's off the moment it's made, and after that whenever there's somebody to knock over.
            if (w.now() >= w.readyAt && (w.age() < 20 || nearest12(w) != null)) go(w, nearest12(w), w.yaw, false);
            return;
        }
        w.phase--;
        double speed = AssemblyGeometry.RUNS * (1 + (w.size - 1) * .25) * Math.min(1.8, AssemblyPartners.fast(w.owner));
        if (!Rolls.go(w, w.way, speed)) {
            // Round, and not quite the way it came.
            w.way = w.way.yRot((float) Math.toRadians(180 + (w.owner.getRandom().nextFloat() - .5F) * 70)); w.face(w.way);
            sound(w, SoundEvents.COPPER_HIT, .7F, 1.5F);
        }
        if (Rolls.over(w, w.way, AssemblyGeometry.runDown(tier(w)), .75) > 0) sound(w, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .8F);
        if (w.phase % 8 == 0) sound(w, SoundEvents.NOTE_BLOCK_HAT.value(), .3F, 1.7F);
        Rolls.tow(null, w.owner, w.at, w.way, TOWED.computeIfAbsent(w, x -> new ArrayList<>()));
        rolls(w);
        if (w.phase == 0) { w.tell = true; w.readyAt = w.now() + Math.round(AssemblyGeometry.RUN_RESTS / AssemblyPartners.fast(w.owner)); }
    }
    private static @Nullable LivingEntity nearest12(Work w) { return StyleHits.foes(w.owner, w.at, 12).stream().filter(t -> Shards.visible(w.owner, w.at.add(0, .5, 0), t)).min(Comparator.comparingDouble(t -> t.distanceToSqr(w.at))).orElse(null); }

    // ---- The one that cuts
    private static void saw(Work w) {
        if (AssemblyHidden.plays(w)) return;
        double speed = AssemblyGeometry.SAWS * Math.min(2, AssemblyPartners.fast(w.owner));
        BlockPos ahead = BlockPos.containing(w.at.add(w.way.scale(.7)).add(0, .4, 0));
        if (w.level.getBlockState(ahead).is(BlockTags.LOGS)) { fells(w, ahead); speed = 0; }
        else if (!Rolls.go(w, w.way, speed) || w.at.subtract(w.home).multiply(1, 0, 1).dot(w.way) > AssemblyGeometry.SAW_FAR) { w.way = w.way.scale(-1); w.face(w.way); w.tell = true; }
        // The moment it touches them, and again while it's on them. On a beat of the clock instead, one run over in six ticks fell between two of them,
        // and as it's as long there as back, it fell between them every time.
        for (LivingEntity t : foes(w, new AABB(w.at, w.at).inflate(.75, .1, .75).expandTowards(0, 1, 0))) {
            if (w.now() - w.had.getOrDefault(t, -1000L) < (w.twice() ? 5 : 10)) continue;
            w.had.put(t, w.now());
            hit(w, t, AssemblyGeometry.saw(tier(w)));
            Casts.move(t, t.getDeltaMovement().multiply(.4, 1, .4));
            went(w);
            sound(w, SoundEvents.UI_STONECUTTER_TAKE_RESULT, .8F, 1.4F);
        }
        Rolls.tow(null, w.owner, w.at, w.way, TOWED.computeIfAbsent(w, x -> new ArrayList<>()));
        rolls(w);
    }
    /** It counts as going off, a second apart at the most. */
    private static void went(Work w) { if (w.now() - w.wentAt < 20) return; w.wentAt = w.now(); w.unseen = false; w.tell = true; Chips.went(w.owner); }

    /** A tree, one log a couple of ticks from the bottom, the leaves after: only a tree that grew, and only where they could have felled it themselves. */
    private static void fells(Work w, BlockPos log) {
        if (w.now() % 3 != 0) { rolls(w); return; }
        if (w.now() - w.wentAt > 40 && !grew(w, log)) { w.way = w.way.scale(-1); w.face(w.way); w.home = w.at; return; }
        // The top of it first, so it doesn't leave a hat.
        List<BlockPos> tree = tree(w, log);
        BlockPos next = tree.stream().max(Comparator.comparingInt(BlockPos::getY)).orElse(log);
        for (int i = 0; i < (w.twice() ? 2 : 1) && next != null; i++) {
            if (!WorldMutationPolicy.canEdit(w.owner, w.level, next)) { w.way = w.way.scale(-1); w.face(w.way); return; }
            w.level.destroyBlock(next, true, w.owner);
            tree.remove(next);
            next = tree.stream().max(Comparator.comparingInt(BlockPos::getY)).orElse(null);
        }
        sound(w, SoundEvents.UI_STONECUTTER_TAKE_RESULT, .6F, 1.1F);
        w.wentAt = w.now();
        rolls(w);
    }
    private static List<BlockPos> tree(Work w, BlockPos log) {
        List<BlockPos> out = new ArrayList<>();
        Set<BlockPos> had = new HashSet<>(Set.of(log));
        ArrayDeque<BlockPos> open = new ArrayDeque<>(List.of(log));
        while (!open.isEmpty() && out.size() < 96) {
            BlockPos at = open.removeFirst();
            out.add(at);
            for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 1, 1))) if (w.level.getBlockState(q).is(BlockTags.LOGS) && had.add(q.immutable())) open.add(q.immutable());
        }
        return out;
    }
    /** It has leaves of its own on it: nobody's beam, and nobody's hedge. */
    private static boolean grew(Work w, BlockPos log) {
        int leaves = 0;
        for (BlockPos at : tree(w, log)) for (BlockPos q : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 1, 1))) {
            BlockState s = w.level.getBlockState(q);
            if (s.is(BlockTags.LEAVES) && s.hasProperty(LeavesBlock.PERSISTENT) && !s.getValue(LeavesBlock.PERSISTENT) && ++leaves > 4) return true;
        }
        return false;
    }

    // ---- The one you get on
    private static void cart(Work w) {
        ServerPlayer p = w.owner;
        if (w.rider != null) {
            Entity r = w.rider;
            boolean off = !r.isAlive() || r.level() != w.level || r.isShiftKeyDown() || r.isPassenger() || r.position().distanceToSqr(w.at) > 64;
            if (off) { if (r instanceof LivingEntity l) Wheels.quick(l, false); w.rider = null; w.readyAt = w.now() + 20; w.tell = true; TOWED.remove(w); return; }
            Vec3 was = w.at, went = r.position().subtract(was).multiply(1, 0, 1);
            w.at = r.position();
            if (went.lengthSqr() > .003) { w.way = went.normalize(); w.face(w.way); w.turn += (float) (went.length() / .3); if (w.now() % 20 == 0) went(w); }
            Wheels.quick((LivingEntity) r, true);
            if (r instanceof ServerPlayer on && (w.now() - w.boarded) % 6 == 0) AssemblyMoves.rides(on, ArmPose.MATTER_CART);
            Wheels.climb(p, (LivingEntity) r);
            r.resetFallDistance();
            if (went.length() > .2 && Rolls.over(w, w.way, AssemblyGeometry.runDown(tier(w)) * .6F, .6) > 0) sound(w, SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .8F);
            Rolls.tow(r, p, w.at, w.way, TOWED.computeIfAbsent(w, x -> new ArrayList<>()));
            w.until = Math.max(w.until, w.now() + 100);
            rolls(w);
            return;
        }
        if (w.phase > 0) {
            w.phase--;
            if (!Rolls.go(w, w.way, .55)) w.phase = 0;
            Rolls.over(w, w.way, AssemblyGeometry.runDown(tier(w)), .8);
            rolls(w);
            return;
        }
        // Behind it, and crouching: it's a wall, and it comes with them.
        LivingEntity pusher = pusher(w);
        if (pusher != null) {
            Vec3 way = Vec3.directionFromRotation(0, pusher.getYRot()), to = pusher.position().add(way.scale(1.25)).subtract(w.at).multiply(1, 0, 1);
            w.yaw = pusher.getYRot(); w.way = way;
            if (to.length() > .06) Rolls.go(w, to.normalize(), Math.min(.35, to.length())); else Rolls.go(w, way, 0);
            for (Projectile s : Shots.near(p, w.at.add(0, 1, 0), 2.2)) if (s.position().subtract(pusher.position()).dot(way) > .2) {
                AssemblyMoves.show(p, Piece.MATTER_BOUNCE, s.position(), s.position().add(way), 1, null);
                sound(w, SoundEvents.SHIELD_BLOCK, .8F, 1.2F);
                Shots.counted(p, s); s.discard(); went(w);
            }
            w.flat = false; w.phase = 0; w.climbed = 0; w.guard = false;
            w.aim = way; w.tell = w.tell || w.now() % 2 == 0; w.chainAt = -1; w.pushed = w.now();
            return;
        }
        Rolls.go(w, w.way, 0);
        if (w.now() >= w.readyAt) w.level.getEntitiesOfClass(LivingEntity.class, top(w, .7), t -> on(w, t, .7) && Throws.friend(p, t) && !t.isShiftKeyDown() && t.getDeltaMovement().y <= .05 && !t.isPassenger()).stream().findFirst().ifPresent(t -> {
            w.rider = t; w.boarded = w.now() + 1; w.tell = true; w.unseen = false;
            sound(w, SoundEvents.COPPER_STEP, 1, 1.2F);
            Chips.went(p); w.wentAt = w.now();
        });
    }
    private static @Nullable LivingEntity pusher(Work w) {
        for (LivingEntity f : Casts.friends(w.owner, w.at, 2.1, true)) {
            Vec3 to = w.at.subtract(f.position()).multiply(1, 0, 1);
            if (f.isShiftKeyDown() && to.length() > .5 && to.normalize().dot(Vec3.directionFromRotation(0, f.getYRot())) > .6) return f;
        }
        return null;
    }

    // ---- The one that's pleased to see you
    static final int CARRIES = 4;
    private static void errand(Work w) {
        ServerPlayer p = w.owner;
        double speed = AssemblyGeometry.ERRANDS * Math.min(2, AssemblyPartners.fast(p));
        if (w.phase > 0) w.phase--;
        ItemEntity after = AFTER.get(w);
        if (after != null && (!after.isAlive() || after.position().distanceTo(w.home) > 40)) { AFTER.remove(w); after = null; }
        int most = CARRIES * (w.twice() ? 2 : 1);
        if (after == null && w.carries.size() < most && w.phase == 0 && w.now() % 5 == 0) {
            double far = sight(p, AssemblyGeometry.FETCHES);
            after = w.level.getEntitiesOfClass(ItemEntity.class, new AABB(p.position(), p.position()).inflate(far, 5, far), i -> i.isAlive() && !i.hasPickUpDelay() && LEAVE.getOrDefault(i, -1000L) < w.now() && i.distanceToSqr(p) > 6
                    && (i.getOwner() == null || i.getOwner() == p || !(i.getOwner() instanceof net.minecraft.world.entity.player.Player)) && AFTER.values().stream().noneMatch(o -> o == i)).stream().min(Comparator.comparingDouble(i -> i.distanceToSqr(w.at))).orElse(null);
            if (after != null) { AFTER.put(w, after); w.falls = 0; w.climbed = 0; w.stuck = 0; w.nearest = 1e9; }
        }
        Vec3 to = after != null ? after.position() : p.position();
        Vec3 off = to.subtract(w.at);
        double flat = off.horizontalDistance();
        if (after != null) {
            if (off.length() < 1.1) {
                w.carries.add(after.getItem().copy()); after.discard(); AFTER.remove(w);
                sound(w, SoundEvents.ITEM_PICKUP, .5F, 1.6F); went(w);
            } else if (flat < w.nearest - .3) { w.nearest = flat; w.stuck = 0; }
            // It can't get at that one. It'll try something else.
            else if (++w.stuck > 50) { LEAVE.put(after, w.now() + 200); AFTER.remove(w); }
        } else if (flat < 1.9 && Math.abs(off.y) < 2.5) {
            if (!w.carries.isEmpty()) {
                for (ItemStack s : w.carries) { p.getInventory().add(s); if (!s.isEmpty()) drop(w, s); }
                w.carries.clear();
                sound(w, SoundEvents.NOTE_BLOCK_PLING.value(), .5F, 1.8F);
                w.pleased = w.now();
            }
            for (ExperienceOrb orb : w.level.getEntitiesOfClass(ExperienceOrb.class, new AABB(w.at, w.at).inflate(AssemblyGeometry.FETCHES))) { orb.setPos(p.position()); break; }
        } else if (off.length() > 24) { w.at = p.position().subtract(AssemblyMoves.forward(p).scale(1.2)); w.falls = 0; }
        boolean waits = after == null && flat < 1.9;
        Vec3 way = flat < .05 ? w.way : off.multiply(1, 0, 1).normalize();
        if (!waits) { w.way = way; w.face(way); }
        // Round whatever's in the way: a bit to one side, till it's by.
        if (!waits && !Rolls.go(w, way, Math.min(speed, flat)) && !Rolls.go(w, way.yRot((float) Math.toRadians(w.now() / 30 % 2 == 0 ? 70 : -70)), speed)) w.stuck++;
        if (waits) { Rolls.go(w, way, 0); if (w.now() % 20 == 0) w.tell = true; w.aim = p.getEyePosition().subtract(w.at).normalize(); }
        else rolls(w);
    }

    private static void sound(Work w, net.minecraft.sounds.SoundEvent s, float volume, float pitch) { AssemblyMoves.sound(w.owner, w.middle(), s, volume, pitch); }
    static void clear() { TOWED.clear(); AFTER.clear(); LEAVE.clear(); }
}
