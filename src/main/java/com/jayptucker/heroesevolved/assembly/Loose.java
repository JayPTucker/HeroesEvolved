package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** What a piece is good for before it's part of anything: a wall, an edge, a spring, a wheel going round, and something that watches. */
final class Loose {
    /** Trellis: a plate left alone has grown another beside it by then. */
    static final int GROWS = 40;
    static final double WATCHES = 16, HANGS = 24, SWINGS = 6;
    private Loose() {}

    static void tick(Work w) {
        if (w.folded) { lies(w); return; }
        if (w.rolling) return;
        switch (w.bits.getFirst()) {
            case PLATE -> {
                if (AssemblySkills.has(w.owner, AssemblySkills.TRELLIS) && !w.flat && w.size < AssemblyGeometry.WIDEST && w.now() - w.lastTouched >= GROWS && !Builds.pending(w)) {
                    w.lastTouched = w.now();
                    grow(w);
                }
            }
            case BLADE -> {
                if (w.now() % 2 == 0) for (LivingEntity t : w.level.getEntitiesOfClass(LivingEntity.class, new AABB(w.at, w.at).inflate(.55, .2, .55).expandTowards(0, .7, 0), t -> Casts.foe(w.owner, t))) {
                    if (w.now() - w.had.getOrDefault(t, -1000L) < 20) continue;
                    w.had.put(t, w.now());
                    Machines.hit(w, t, AssemblyGeometry.trodden(AssemblyMoves.tier(w.owner)));
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 1, false, false, true), w.owner);
                    w.wentAt = w.now(); w.tell = true;
                    AssemblyMoves.sound(w.owner, w.at, SoundEvents.PLAYER_ATTACK_SWEEP, .5F, 1.6F);
                }
            }
            case SPRING -> spring(w);
            case WHEEL -> wheel(w);
            case EYE -> eye(w);
        }
    }

    // ---- Plate
    /** One more beside it, if there's a chip or two to make it of. */
    static boolean grow(Work w) {
        List<BlockPos> more = new ArrayList<>(AssemblyGeometry.plate(w.base(), w.side(), w.flat, w.size + 1));
        more.removeAll(w.cells);
        AssemblyTerrain terrain = AssemblyTerrain.get(w.level);
        if (Matter.of(w.owner) < more.size() || more.stream().noneMatch(c -> terrain.available(w.owner, c))) return false;
        w.size++;
        Builds.widen(w, more);
        AssemblyMoves.sound(w.owner, w.middle(), SoundEvents.AMETHYST_CLUSTER_PLACE, .7F, 1.4F);
        return true;
    }
    /** A quarter round, about its middle. */
    static boolean turn(Work w) {
        if (w.cells.isEmpty() || w.flat || Builds.pending(w)) return false;
        Direction to = w.side().getClockWise();
        List<BlockPos> cells = AssemblyGeometry.plate(w.base(), to, false, w.size);
        AssemblyMoves.show(w.owner, Piece.MATTER_SWING, w.at, w.at.add(w.facing()), w.size, null);
        Builds.move(w, cells, to.toYRot(), 3);
        w.lastTouched = w.now();
        AssemblyMoves.sound(w.owner, w.middle(), SoundEvents.COPPER_TRAPDOOR_CLOSE, .8F, 1.3F);
        return true;
    }
    /** Hinge: it swings about one edge, away from whoever pushed it, and slaps whoever's behind it. */
    static boolean swing(Work w) {
        if (w.cells.isEmpty() || w.flat || Builds.pending(w)) return false;
        Direction was = w.side(), across = was.getClockWise();
        BlockPos hinge = w.corner();
        // The way that's away from them.
        Direction out = Vec3.atCenterOf(hinge).subtract(w.owner.position()).dot(Vec3.atLowerCornerOf(was.getNormal())) >= 0 ? was : was.getOpposite();
        List<BlockPos> cells = new ArrayList<>();
        for (int y = 0; y < AssemblyGeometry.PLATE; y++) for (int x = 0; x < w.size; x++) cells.add(hinge.relative(out, x).above(y));
        Vec3 pivot = Vec3.atBottomCenterOf(hinge), way = Vec3.atLowerCornerOf(out.getNormal());
        for (LivingEntity t : StyleHits.foes(w.owner, pivot.add(way.scale(w.size * .5)).add(Vec3.atLowerCornerOf(across.getNormal()).scale(w.size * .5)).add(0, 1, 0), w.size + .8)) {
            Vec3 off = t.position().subtract(pivot);
            if (off.dot(way) < -.6) continue;
            Machines.hit(w, t, AssemblyGeometry.wheel(AssemblyMoves.tier(w.owner)));
            Vec3 v = AssemblyGeometry.lob(t.position(), t.position().add(way.scale(SWINGS)), .8, t instanceof ServerPlayer);
            Casts.hurl(w.owner, t, v, 3);
        }
        AssemblyMoves.show(w.owner, Piece.MATTER_SWING, pivot, pivot.add(Vec3.atLowerCornerOf(across.getNormal())), out == was ? w.size : -w.size, null);
        // Its left edge is the hinge again, whichever way it's facing now.
        Builds.move(w, cells, out.getCounterClockWise().toYRot(), 3);
        w.lastTouched = w.now();
        AssemblyMoves.sound(w.owner, w.middle(), SoundEvents.COPPER_TRAPDOOR_OPEN, 1.1F, .8F);
        return true;
    }

    // ---- Spring
    private static void spring(Work w) {
        if (w.now() < w.readyAt) return;
        for (LivingEntity t : w.level.getEntitiesOfClass(LivingEntity.class, new AABB(w.at, w.at).inflate(.6, 0, .6).setMinY(w.at.y - .3).setMaxY(w.at.y + .7), t -> Throws.may(w.owner, t))) {
            if (t.getDeltaMovement().y > .1) continue;
            goes(w, t);
        }
    }
    /** Friends along, foes up; wound, that much more of it; and set for a friend, exactly there. */
    static void goes(Work w, LivingEntity t) {
        if (Throws.friend(w.owner, t)) {
            if (w.lands != null) Throws.to(w.owner, t, w.lands, 2.5);
            else Throws.along(w.owner, t, w.facing(), AssemblyGeometry.SPRINGS * w.size, 1.6 + w.size * .7);
        } else Throws.up(w.owner, t, AssemblyGeometry.UP * w.size);
        w.wentAt = w.now(); w.tell = true; w.unseen = false;
    }

    // ---- Wheel
    /** Going round and round where it is: a friend who steps over it is away, and a foe's on their back. */
    private static void wheel(Work w) {
        w.turn += .5F;
        for (LivingEntity t : w.level.getEntitiesOfClass(LivingEntity.class, new AABB(w.at, w.at).inflate(.7, .1, .7).expandTowards(0, .9, 0), t -> t.isAlive() && !t.isSpectator() && !t.isPassenger())) {
            if (w.now() - w.had.getOrDefault(t, -1000L) < 30) continue;
            if (Throws.friend(w.owner, t)) {
                if (t.isShiftKeyDown() || t instanceof ServerPlayer q && Wheels.riding(q)) continue;
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 80, 2, false, false, true), w.owner);
            } else if (Casts.foe(w.owner, t)) {
                Machines.hit(w, t, AssemblyGeometry.trodden(AssemblyMoves.tier(w.owner)));
                Casts.move(t, w.facing().scale(.55).add(0, .3, 0));
                Captives.hold(w.owner, t, Captives.How.ROOTED, 24);
            } else continue;
            w.had.put(t, w.now()); w.wentAt = w.now(); w.tell = true;
            AssemblyMoves.sound(w.owner, w.at, SoundEvents.COPPER_STEP, 1, 1.5F);
        }
    }

    // ---- Eye
    static double watches(Work w) { return Machines.sight(w.owner, w.hung && !w.shoulder ? HANGS : WATCHES); }
    /** It only looks. Whoever's on its side sees what it sees (the drawing does that, {@code ClientWorks}). On guard, it says who came by. */
    private static void eye(Work w) {
        if (w.shoulder) {
            ServerPlayer p = w.owner;
            Vec3 side = AssemblyMoves.forward(p).yRot((float) -Math.PI / 2);
            w.at = p.position().add(side.scale(.62)).add(0, 1.55, 0).subtract(AssemblyMoves.forward(p).scale(.1));
            w.yaw = p.getYRot();
            if (w.now() % 2 == 0) w.tell = true;
        }
        w.turn = (float) watches(w);
        if (w.turned != Work.Turn.NOTHING) { AssemblyHidden.turned(w); return; }
        if (w.now() % 10 != 0) return;
        List<LivingEntity> now = Machines.sees(w, w.turn);
        for (LivingEntity t : now) AssemblySight.mark(w.owner, t, 14);
        // It turns to whoever's nearest, and opens wide the first time it sees somebody.
        if (!now.isEmpty()) { w.aim = Casts.centre(now.getFirst()); w.tell = true; if (!w.seen.containsKey(now.getFirst().getUUID())) w.wentAt = w.now(); }
        else if (w.aim != Vec3.ZERO) { w.aim = Vec3.ZERO; w.tell = true; }
        for (LivingEntity t : now) {
            Long last = w.seen.put(t.getUUID(), w.now());
            if (!w.guard || last != null && w.now() - last < 400) continue;
            w.wentAt = w.now(); w.tell = true;
            Vec3 off = w.at.subtract(w.owner.position());
            if (w.owner.level() == w.level) AssemblyMoves.say(w.owner, "assembly.heroesevolved.came_by", t.getDisplayName(), Math.round(off.horizontalDistance()), toward(off));
            else AssemblyMoves.say(w.owner, "assembly.heroesevolved.came_by_far", t.getDisplayName());
            w.owner.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), net.minecraft.sounds.SoundSource.PLAYERS, .7F, 1.4F);
            return;
        }
    }
    private static net.minecraft.network.chat.Component toward(Vec3 off) {
        Direction d = Direction.getNearest(off.x, 0, off.z);
        return net.minecraft.network.chat.Component.translatable("assembly.heroesevolved.way." + d.getName());
    }

    // ---- What's left of a Big Machine
    /** Walk over it, and it's yours again. */
    private static void lies(Work w) {
        if (w.owner.isAlive() && w.owner.level() == w.level && w.owner.position().distanceTo(w.at) < 1.5 && w.age() > 8) {
            Matter.returned(w.owner, w.at, w.paid);
            w.paid = 0;
            Works.apart(w, false, false);
        }
    }
    static boolean shares(ServerPlayer viewer, ServerPlayer owner) { return viewer == owner || Allies.allied(viewer, owner); }
}
