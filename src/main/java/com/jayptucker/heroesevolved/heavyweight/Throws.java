package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.shade.LookUp;
import com.jayptucker.heroesevolved.aurora.AuroraField;
import com.jayptucker.heroesevolved.aurora.Iron;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.entity.HeftEntity;
import com.jayptucker.heroesevolved.mixin.CreeperSwellAccess;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.sunborn.Sunspot;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.worldwalking.Seams;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/**
 * Whatever a Heavyweight has let go of, until it lands. One hit for each foe in a throw, with all of the weight in it. A
 * creature is carried along by its own body, so walls stop it the way they stop anyone; a thing made of blocks is swept.
 */
final class Throws {
    /** ARC falls; STRAIGHT doesn't, and goes on through the first foe; DOWN is a spike; ROLL keeps to the ground, through a whole line; PATH flies a set arc (All Aboard, a caber). */
    enum Way { ARC, STRAIGHT, DOWN, ROLL, PATH }

    private Throws() {}

    /** Throws {@code h}. {@code weight} is everything behind it, asked before it left; {@code base} the blow before that. */
    static Flight fly(Load.Held h, Way way, Vec3 velocity, double weight, double base) {
        ServerPlayer p = h.owner;
        if (!Load.loose(h, true)) return null;
        if (h.body == null) h.heft.mode(way == Way.ROLL ? HeftEntity.ROLLED : HeftEntity.THROWN);
        if (h.hole != null) h.hole.close(GROUND_BACK);
        Flight f = new Flight(p, h, way, velocity, weight, base);
        Vec3 lands = way == Way.ARC || way == Way.STRAIGHT || way == Way.DOWN ? f.lands() : null;
        int ticks = f.ticks;
        // Somebody has its shadow: up it goes, high, so that the shadow is there and shut before it is.
        if (lands != null && way != Way.DOWN && h.body == null && LookUp.has(h)) { ticks = Math.max(LookUp.HIGH, ticks); f = new Flight(p, h, Way.PATH, velocity, weight, base).path(lands, room(p.serverLevel(), h.heft.position(), lands, 3.2 + .1 * ticks, h.heft.half() * 2 + .3), ticks); }
        if (h.body instanceof LivingEntity t) { StyleMotion.push(t, velocity); tumbles(p, t, velocity); }
        Casts.start(f);
        if (lands != null) LookUp.thrown(h, p.position(), lands, ticks, 1.3 + .22 * (h.weight + weight));
        if (lands != null && way != Way.DOWN) com.jayptucker.heroesevolved.mirage.MirageReactions.thrown(p, p.position().add(0, 2, 0), lands, ticks, 1.3 + .22 * (h.weight + weight));
        return f;
    }
    /** As high as {@code want} over the way from {@code a} to {@code b}, or as high as there is room for. */
    private static double room(net.minecraft.server.level.ServerLevel level, Vec3 a, Vec3 b, double want, double tall) {
        for (double k = .25; k < .8; k += .25) {
            Vec3 at = a.lerp(b, k);
            for (double up = 0; up < want * 4 * k * (1 - k) + tall; up += .5) if (!level.getBlockState(BlockPos.containing(at.x, at.y + up, at.z)).getCollisionShape(level, BlockPos.containing(at.x, at.y + up, at.z)).isEmpty()) { want = Math.max(.4, (up - tall) / (4 * k * (1 - k))); break; }
        }
        return want;
    }
    /** Sends somebody off without ever having held them. */
    static Flight kick(ServerPlayer p, LivingEntity t, Vec3 velocity, double base) {
        Load.Held h = new Load.Held(p, Load.Kind.FOE, t, new HeftEntity(com.jayptucker.heroesevolved.registry.ModEntities.HEFT.get(), p.level()), Weighing.of(t), HeftShape.NONE, null, null);
        StyleMotion.push(t, velocity);
        tumbles(p, t, velocity);
        return Casts.start(new Flight(p, h, Way.ARC, velocity, Load.weight(p), base));
    }
    /** A body in the air turns over; what is heavy does it slowly. */
    static void tumbles(ServerPlayer p, LivingEntity t, Vec3 velocity) {
        HeavyweightService.show(p, com.jayptucker.heroesevolved.styles.Piece.HEAVY_TUMBLE, t.position(), t.position().add(velocity), Math.clamp(.46 - .05 * Weighing.of(t), .16, .42), t);
    }
    /** The same for a block straight off the ground, from {@code at}. */
    static Flight kick(ServerPlayer p, HeftShape shape, Vec3 at, Ground.Hole hole, Vec3 velocity) {
        HeftEntity heft = new HeftEntity(com.jayptucker.heroesevolved.registry.ModEntities.HEFT.get(), p.level());
        heft.shape(shape); heft.mode(HeftEntity.THROWN); heft.setPos(at);
        p.serverLevel().addFreshEntity(heft);
        hole.close(GROUND_BACK);
        Load.Held h = new Load.Held(p, Load.Kind.BLOCK, null, heft, Weighing.of(p.level(), shape.first()), shape, hole, null);
        return Casts.start(new Flight(p, h, Way.ARC, velocity, Load.weight(p), base(h)));
    }
    /** What a throw of {@code h} hits for before any weight of the thrower's. */
    static double base(Load.Held h) { return 6 * (1 + .25 * (h.weight - 1)); }

    /** The nearest thing of {@code p}'s still in the air within {@code radius}: what Meet It There meets. */
    static Flight near(ServerPlayer p, Vec3 at, double radius) {
        Flight best = null;
        for (Flight f : Casts.all(Flight.class)) if (f.p == p && f.age > 2 && f.middle().distanceToSqr(at) < radius * radius
                && (best == null || f.middle().distanceToSqr(at) < best.middle().distanceToSqr(at))) best = f;
        return best;
    }

    static final class Flight extends Casts.Cast {
        final Load.Held h;
        Way way;
        final double weight, base;
        Vec3 velocity;
        final Entity thing;
        private final Set<UUID> hit = new HashSet<>();
        private Vec3 at;
        private double gone, range = 96, worse = 1;
        private int through;
        private boolean landed, hot, caber;
        /** PATH: where from, where to, how high and how long. */
        private Vec3 from, to; private double high; private int air = 1;
        /** Go With It and All Aboard: who is holding on. */
        private final List<LivingEntity> riders = new ArrayList<>();
        private double rides;
        /** What they are riding, as anybody rides anything: the block or the slab itself, or an empty seat behind a body. */
        private HeftEntity seat;

        Flight(ServerPlayer p, Load.Held h, Way way, Vec3 velocity, double weight, double base) {
            super(p, NewPowers.HEAVYWEIGHT);
            this.h = h; this.way = way; this.velocity = velocity; this.weight = weight; this.base = base;
            thing = h.body != null ? h.body : h.heft;
            at = thing.position(); from = at;
            if (way == Way.STRAIGHT) range = STRAIGHT_RANGE;
            if (way == Way.ROLL) range = ROLL_RANGE;
        }
        /** Sends it along a set arc instead. */
        Flight path(Vec3 to, double high, int air) { this.to = to; this.high = high; this.air = Math.max(2, air); return this; }
        /** Begins somewhere other than where it was held. */
        void start(Vec3 where) {
            at = where;
            if (h.body instanceof ServerPlayer other) StyleHits.blink(other, where); else thing.teleportTo(where.x, where.y, where.z);
        }
        /** Turns over once in the air, and comes down flat along a line. */
        Flight caber() { caber = true; return this; }
        Vec3 middle() { return thing.position().add(0, h.body == null ? h.heft.half() : h.body.getBbHeight() / 2, 0); }
        double reach() { return Math.clamp(h.reach(), .6, h.grows() == null ? 1.7 : 3); }
        /** How many ticks {@link #lands} worked out it will be in the air. */
        int ticks;
        /** Where it will come down: under the first foe in its way, as things stand. */
        Vec3 lands() {
            Vec3 from = middle(), v = velocity;
            double far = 0;
            for (ticks = 1; ticks < 120; ticks++) {
                Vec3 to = from.add(v);
                var hit = level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, thing));
                if (hit.getType() != net.minecraft.world.phys.HitResult.Type.MISS) return Ground.floor(level, hit.getLocation().subtract(v.normalize().scale(.2)), 6);
                List<LivingEntity> met = along(from, to);
                if (!met.isEmpty()) return Ground.floor(level, met.getFirst().position().add(0, .3, 0), 6);
                far += v.length();
                if (way != Way.STRAIGHT || far > range) v = v.add(0, -THROW_GRAVITY, 0);
                from = to;
            }
            return Ground.floor(level, from, 6);
        }

        @Override protected boolean loose() { return true; }
        /** Once it is in the air it is nobody's business whose hands it left. */
        @Override protected boolean allowed() { return true; }

        @Override protected boolean tick() {
            if (landed || thing.isRemoved() || !thing.isAlive() || age > 160) return false;
            Vec3 was = at;
            boolean stopped = false;
            if (h.body instanceof LivingEntity body) {
                // It moved by itself since last tick: how far it got says whether something was in the way.
                Vec3 now = body.position();
                stopped = age > 2 && (body.horizontalCollision || now.distanceTo(was) < velocity.length() * .4 || body.onGround() && way != Way.ROLL);
                at = now;
            } else {
                Vec3 step = way == Way.PATH ? flight(from, to, high, Math.min(1, age / (double) air)).subtract(at) : velocity;
                Vec3 reached = sweep(step);
                stopped = reached.distanceTo(at.add(step)) > .2 || way == Way.PATH && age >= air;
                thing.setPos(reached);
                if (h.body != null) thing.setDeltaMovement(Vec3.ZERO);
                at = reached;
            }
            gone += at.distanceTo(was);
            if (at.y < level.getMinBuildHeight() - 20) return false;
            Vec3 mid = middle(), wasMid = mid.add(was.subtract(at));
            if (!hot && Sunspot.through(level, wasMid, mid) instanceof ServerPlayer sun) {
                hot = true; sound(p, mid, SoundEvents.FIRECHARGE_USE, 1, 1.4F);
                Together.did(p, NewPowers.HEAVYWEIGHT, sun, NewPowers.SUNBORN, "too_hot_to_handle");
            }
            if (seam(wasMid, mid)) return true;
            carryRiders();
            for (LivingEntity t : along(wasMid, mid)) {
                if (!hit.add(t.getUUID())) continue;
                if (way == Way.ROLL) { bowl(t); continue; }
                if (way == Way.STRAIGHT && through++ == 0) { blow(t, 1, .8); continue; }
                land(t);
                return false;
            }
            if (stopped || gone > range && way == Way.ROLL) { land(null); return false; }
            if (gone > range && way == Way.STRAIGHT || way == Way.ARC || way == Way.DOWN) velocity = velocity.add(0, -THROW_GRAVITY, 0);
            home(mid);
            if (way == Way.ROLL) velocity = new Vec3(velocity.x * .985, thing.onGround() || h.body == null && !level.noCollision(new AABB(at, at).inflate(.3, .1, .3).move(0, -.15, 0)) ? -.02 : velocity.y - .08, velocity.z * .985);
            if (h.body instanceof LivingEntity body) {
                StyleMotion.push(body, velocity); body.resetFallDistance();
                // One whose mind something else has switched off never moves by itself.
                if (body instanceof net.minecraft.world.entity.Mob mob && mob.isNoAi()) mob.move(net.minecraft.world.entity.MoverType.SELF, velocity);
            }
            return true;
        }

        /** As far along {@code step} as it goes before something solid. */
        private Vec3 sweep(Vec3 step) {
            double r = h.body != null ? Math.min(.45, h.body.getBbWidth() / 2) : Math.min(.42, h.shape.reach()), tall = h.body != null ? h.body.getBbHeight() * .8 : .8;
            int n = Math.max(1, (int) Math.ceil(step.length() / .25));
            Vec3 last = at;
            for (int i = 1; i <= n; i++) {
                Vec3 next = at.add(step.scale(i / (double) n));
                AABB box = new AABB(next.x - r, next.y + .05, next.z - r, next.x + r, next.y + tall, next.z + r);
                if (!level.hasChunkAt(BlockPos.containing(next)) || !level.noBlockCollision(null, box)) {
                    // Rolling, it climbs a step on its way.
                    if (way == Way.ROLL && level.noBlockCollision(null, box.move(0, 1.05, 0))) { at = at.add(0, 1.05, 0); last = next.add(0, 1.05, 0); continue; }
                    if (way == Way.ROLL && step.y < 0 && level.noBlockCollision(null, box.move(0, last.y - next.y, 0))) { last = new Vec3(next.x, last.y, next.z); continue; }
                    break;
                }
                last = next;
            }
            return last;
        }
        private List<LivingEntity> along(Vec3 a, Vec3 b) {
            double r = reach();
            List<LivingEntity> out = level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(r + .5), t -> t != h.body && !riders.contains(t) && !Load.holds(p, t) && Casts.foe(p, t));
            out.removeIf(t -> { AABB box = t.getBoundingBox().inflate(r * .62); return !box.contains(a) && !box.contains(b) && box.clip(a, b).isEmpty(); });
            out.sort(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(a)));
            return out;
        }

        /** Iron that Aurora's field has something to pull it to bends that way. */
        private void home(Vec3 mid) {
            if (way == Way.ROLL || way == Way.PATH || velocity.lengthSqr() < .01) return;
            boolean iron = h.body == null ? h.material() != null && Iron.is(h.material()) : h.body instanceof LivingEntity t && Iron.armoured(t);
            if (!iron) return;
            LivingEntity to = AuroraField.nearestMagnetized(p, mid, 14);
            if (to == null || to == h.body) return;
            Vec3 want = Casts.centre(to).subtract(mid);
            if (want.normalize().dot(velocity.normalize()) < .1) return;
            Together.did(p, NewPowers.HEAVYWEIGHT, AuroraField.magnetizer(to), NewPowers.AURORA, "drawn_to_it");
            velocity = velocity.normalize().lerp(want.normalize(), .28).normalize().scale(velocity.length());
        }

        /** Into a seam in the air and out of its other end, twice as hard. */
        private boolean seam(Vec3 a, Vec3 b) {
            Seams.Way in = Seams.entered(level, a, b, null);
            if (in == null || worse > 1 || !Allies.allied(p, in.seam().owner)) return false;
            Seams.Seam out = Seams.exit(in.seam().owner, in.seam());
            if (out == null || out.level != level) return false;
            worse = 2;
            Vec3 there = out.out(velocity, 1.4).subtract(0, thing.getBbHeight() / 2, 0);
            if (h.body instanceof ServerPlayer other) StyleHits.blink(other, there); else thing.teleportTo(there.x, there.y, there.z);
            at = there;
            velocity = velocity.normalize().scale(Math.min(2.6, velocity.length() * 1.5));
            if (h.body instanceof LivingEntity t) StyleMotion.push(t, velocity);
            Seams.through(in.seam(), out);
            Together.did(p, NewPowers.HEAVYWEIGHT, in.seam().owner, NewPowers.WORLDWALKING, "twice_as_hard");
            return true;
        }

        private double dealt() { return damage(p, base, weight) * worse * (hot ? 1.3 : 1); }
        private void blow(LivingEntity t, double share, double shove) {
            Vec3 dir = velocity.lengthSqr() < .01 ? new Vec3(0, -1, 0) : velocity.normalize();
            strike(p, t, dealt() * share, dir, h.weight + weight / 2);
            if (hot) t.igniteForSeconds(4);
            Vec3 push = dir.multiply(1, .3, 1).scale(shove * shove(weight)).add(0, .28, 0);
            if (has(p, "domino") && share >= .9) Casts.hurl(p, t, push.scale(1.25), dealt() * .5); else Casts.move(t, push);
        }
        /** Knocked over as it goes through them. */
        private void bowl(LivingEntity t) {
            blow(t, .8, .45);
            OneMore.down(p, t, 25);
            sound(p, t.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, .9F, .7F);
        }

        private void land(LivingEntity struck) {
            landed = true;
            Vec3 mid = middle(), floor = Ground.floor(level, mid, 3);
            boolean ground = mid.y - floor.y < 2.2;
            if (struck != null) blow(struck, 1, .95);
            double wide = 1.3 + .22 * (h.weight + weight);
            if (caber) { flat(floor); }
            else for (LivingEntity t : foes(p, mid, wide)) if (t != struck && t != h.body && hit.add(t.getUUID())) blow(t, struck == null ? .8 : .45, .5);
            if (ground) {
                show(p, Piece.HEAVY_DENT, floor, floor, Math.min(7, wide), null, (int) Math.min(15, h.weight + weight) | (hot ? 64 : 0));
                shake(p, floor, 16, (float) Math.min(1, .25 + .07 * weight), 7);
            }
            thud(p, mid, h.weight + weight);
            landRiders(floor);
            settle(struck, mid, floor);
        }
        /** Toss the Caber: it comes down flat along the way it was going. */
        private void flat(Vec3 foot) {
            Vec3 dir = velocity.multiply(1, 0, 1).normalize();
            double length = Math.max(4, h.shape.reach() * 2);
            show(p, Piece.HEAVY_CABER, foot, foot.add(dir.scale(length)), 1, null, Block.getId(h.material()));
            for (LivingEntity t : foes(p, foot.add(dir.scale(length / 2)), length / 2 + 2)) {
                Vec3 off = t.position().subtract(foot);
                double along = off.dot(dir);
                if (along < -1 || along > length + 1 || Math.abs(off.x * dir.z - off.z * dir.x) > 1.6 || !hit.add(t.getUUID())) continue;
                blow(t, 1.15, .3); OneMore.down(p, t, 40);
            }
        }

        /** What is left of what was thrown. */
        private void settle(LivingEntity struck, Vec3 mid, Vec3 floor) {
            // A tree takes root where it comes down.
            if (h.grows() != null) { h.grows().roots(floor); h.heft.discard(); return; }
            if (h.body == null) {
                if (h.stored != null) { store(floor); }
                else {
                    show(p, Piece.HEAVY_BREACH, mid, mid.add(velocity.lengthSqr() < .01 ? new Vec3(0, 1, 0) : velocity.normalize()), Math.clamp(h.shape.reach(), .6, 2.5), null, Block.getId(h.material()));
                    sound(p, mid, h.material().getSoundType().getBreakSound(), 1.2F, .7F);
                }
                h.heft.discard();
                return;
            }
            if (h.body instanceof ServerPlayer other) { StyleMotion.cushion(other, 60); other.resetFallDistance(); }
            if (!(h.body instanceof LivingEntity t)) return;
            t.resetFallDistance();
            if (h.kind == Load.Kind.FRIEND) return;
            // A thrown player takes the blow, never the fall.
            Casts.hurt(p, t, dealt() * (struck != null ? .55 : .8));
            Vec3 back = velocity.multiply(-.18, 0, -.18);
            StyleMotion.push(t, new Vec3(back.x, .22, back.z));
            OneMore.down(p, t, 20);
            pockets(p, t);
            if (t instanceof Creeper c) { ((CreeperSwellAccess) c).heroesEvolved$setSwell(((CreeperSwellAccess) c).heroesEvolved$maxSwell()); c.ignite(); }
        }
        /** A chest comes down standing, with everything still in it, or goes home. */
        private void store(Vec3 floor) {
            BlockPos cell = BlockPos.containing(floor.x, floor.y + .1, floor.z);
            if (level.getBlockState(cell).canBeReplaced() && com.jayptucker.heroesevolved.effects.WorldMutationPolicy.canEdit(p, level, cell)) Stored.down(level, h.stored, cell);
            else Stored.back(level, h.stored);
        }

        // ---- Holding on

        /** Takes {@code who} along with it, up to {@code most} blocks. Their own game carries them, so they never lag behind it or shake; sneaking lets go. */
        boolean ride(LivingEntity who, double most) {
            if (landed || riders.contains(who) || who.isPassenger()) return false;
            if (seat == null) seat = h.body == null ? h.heft : HeftEntity.behind(level, middle(), reach());
            heading();
            who.setShiftKeyDown(false);
            if (!who.startRiding(seat, true)) return false;
            riders.add(who); rides = most;
            if (who instanceof ServerPlayer rider) pose(rider, com.jayptucker.heroesevolved.ability.ArmPose.HEAVY_RIDE, 100);
            if (who == p) flag(p, RIDE, true);
            sound(p, who.position(), cue(PowerCue.DODGE), 1, .9F);
            return true;
        }
        private void heading() {
            Vec3 flat = velocity.multiply(1, 0, 1);
            seat.heading = velocity.lengthSqr() < 1e-4 ? StyleHits.level(p) : flat.lengthSqr() < 1e-4 ? StyleHits.level(p) : velocity.normalize();
        }
        /** All Aboard: a slab with everyone who stood by it on top, over in one long arc, and they all land standing. */
        void aboard() {
            Vec3 look = p.getLookAngle();
            double far = ABOARD_RANGE * Math.clamp(.55 + look.y, .25, 1);
            Vec3 flat = StyleHits.level(p), end = at.add(flat.scale(far));
            int top = level.hasChunkAt(BlockPos.containing(end)) ? level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(end.x), (int) Math.floor(end.z)) : (int) at.y;
            // Nowhere to land out there: as far as there is ground.
            for (double d = far; d > 12; d -= 8) {
                end = at.add(flat.scale(d));
                if (!level.hasChunkAt(BlockPos.containing(end))) continue;
                top = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(end.x), (int) Math.floor(end.z));
                if (top > level.getMinBuildHeight() + 1 && level.getFluidState(new BlockPos((int) Math.floor(end.x), top - 1, (int) Math.floor(end.z))).isEmpty()) break;
            }
            far = end.subtract(at).horizontalDistance();
            way = Way.PATH; from = at; age = 0;
            // It doesn't turn over with people standing on it.
            h.heft.mode(HeftEntity.LEVEL);
            path(new Vec3(end.x, top, end.z), Math.clamp(far * .2, 5, 26), (int) Math.max(14, far / 2.4));
            for (LivingEntity f : Casts.friends(p, p.position(), 3.6, true)) if (f instanceof ServerPlayer || comes(f)) ride(f, ABOARD_RANGE * 2);
            sound(p, at, cue(PowerCue.HEAVY), 1.2F, 1.2F);
        }
        /** A creature of theirs that is up and about; one told to stay, stays. */
        private static boolean comes(LivingEntity f) { return Load.heldBy(f) == null && !f.isPassenger() && !(f instanceof net.minecraft.world.entity.TamableAnimal pet && pet.isOrderedToSit()); }
        boolean ridden() { return !riders.isEmpty(); }
        private void carryRiders() {
            if (riders.isEmpty()) return;
            heading();
            if (seat != h.heft) { Vec3 mid = middle(); seat.setPos(mid.x, mid.y - seat.half(), mid.z); }
            for (LivingEntity who : List.copyOf(riders)) {
                // They got off, or never made it on.
                if (!who.isAlive() || who.level() != level || who.getVehicle() != seat) { riders.remove(who); let(who); continue; }
                seat.positionRider(who);
                who.resetFallDistance(); soften(who, 60);
            }
            if (gone > rides && way != Way.PATH) landRiders(null);
        }
        private static void soften(LivingEntity who, int ticks) { if (who instanceof ServerPlayer rider) StyleMotion.cushion(rider, ticks); }
        private void let(LivingEntity who) {
            if (who instanceof ServerPlayer rider) com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(rider, com.jayptucker.heroesevolved.ability.ArmPose.HEAVY_RIDE);
            soften(who, 100);
            if (who == p) flag(p, RIDE, false);
        }
        private void landRiders(Vec3 floor) {
            for (LivingEntity who : List.copyOf(riders)) {
                Vec3 on = velocity.scale(.4), was = who.position();
                if (who.getVehicle() == seat) who.stopRiding();
                // Down on the ground where it landed. Their own game is a step behind what it was riding, and would leave them there.
                if (floor != null) {
                    Vec3 spot = Ground.floor(level, was, 4).add(0, .1, 0);
                    if (!level.noBlockCollision(who, who.getDimensions(who.getPose()).makeBoundingBox(spot))) spot = was;
                    if (who instanceof ServerPlayer rider) StyleHits.blink(rider, spot); else who.teleportTo(spot.x, spot.y, spot.z);
                }
                let(who);
                if (who == p && floor != null) pose(p, com.jayptucker.heroesevolved.ability.ArmPose.HEAVY_LAND, 14);
                // Landed is landed: a push up off the ground reads as a jump to the server, which sends back a whole one.
                if (floor != null) { who.setDeltaMovement(Vec3.ZERO); who.resetFallDistance(); continue; }
                if (!(who instanceof ServerPlayer rider)) { who.setDeltaMovement(on); who.resetFallDistance(); continue; }
                // Getting off anything stops a player dead, and their game hears of it a tick later: what they keep of it comes after.
                Casts.start(new Casts.Cast(rider, NewPowers.HEAVYWEIGHT) {
                    @Override protected boolean loose() { return true; }
                    @Override protected boolean allowed() { return true; }
                    @Override protected boolean tick() { if (age < 2) return true; if (!p.isPassenger()) StyleMotion.push(p, on); return false; }
                });
            }
            riders.clear();
            if (seat != null && seat != h.heft) seat.discard();
            seat = null;
        }
        @Override protected void end() {
            landRiders(null);
            if (h.body != null) { if (h.body instanceof ServerPlayer other) StyleMotion.cushion(other, 100); return; }
            if (!landed) { if (h.stored != null) Stored.back(level, h.stored); }
            h.heft.discard();
        }
        /** Met in the air by whoever threw it: it goes into the same blow. */
        void met() { landed = true; hit.clear(); settle(null, middle(), Ground.floor(level, middle(), 3)); stop(); }
    }

    /** Empty Your Pockets: what was in a foe's hands is on the floor. Never a player's. */
    static void pockets(ServerPlayer p, LivingEntity t) {
        if (!has(p, "empty_your_pockets") || !(t instanceof Mob mob) || Casts.boss(t)) return;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            ItemStack stack = mob.getItemBySlot(slot);
            if (stack.isEmpty()) continue;
            mob.setItemSlot(slot, ItemStack.EMPTY);
            mob.spawnAtLocation(stack);
        }
    }
}
