package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.mixin.ArrowAccess;
import com.jayptucker.heroesevolved.network.SeamPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.time.ProjectileTimeService;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Every seam there is: an opening in the air (or lying on the ground) held by one of its bearer's shards, onto
 * {@link OldLand}. Because all of them open on one place, whatever goes in one can come out of another: the bearer, their
 * friends' shots, a foe. The bearer says which by looking at it ({@link #exit}).
 *
 * <p>One hanging in the air turns its face to whoever looks at it, so it can be entered from any side; one lying flat is
 * entered from above. A shot is moved on the tick before it would cross (as {@code vibe/BreachProjectiles} does), so it is
 * never seen beyond the seam.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Seams {
    public static final class Seam {
        public final int id, shard, seed;
        public final ServerPlayer owner;
        public final ServerLevel level;
        public Vec3 along;
        public final double length, width;
        public final boolean flat;
        public long born, until;
        /** What it goes with (a shard stuck in a foe), and where on it. */
        public @Nullable LivingEntity on;
        private Vec3 at;
        boolean shut;
        /** Cut with the blade on its hilt: it needs no shard. A door leads to a waymark, not to the other seams. */
        boolean shardless, door;
        /** Held out to catch shots: they come out aimed, or ({@code back}) at whoever fired them. */
        boolean catches, back;
        /** Along the blade as it is held across them (Turn Aside): it goes where they look. */
        boolean guard;
        /** One of a set piece's: things go through it, but nobody walks into it by standing where it opened. */
        boolean still;
        /** Going slowly round its bearer (Other Side); {@link #at} is then where it began, from their feet. */
        boolean ring;
        final Set<UUID> seen = new HashSet<>();
        /** Who it has cut as they walked into it, for Keen Seam, and when. */
        final Map<UUID, Long> cut = new HashMap<>();

        private Seam(int id, ServerPlayer owner, ServerLevel level, Vec3 at, Vec3 along, double length, double width, boolean flat, int shard, int life) {
            this.id = id; this.owner = owner; this.level = level; this.at = at; this.along = along.normalize(); this.length = length; this.width = width;
            this.flat = flat; this.shard = shard; born = Reserve.now(owner); until = born + life; seed = 1 + Math.floorMod(id * 7919, 60);
        }
        public Vec3 at() { return ring ? owner.position().add(WorldwalkingGeometry.ring(at, age())) : guard ? WorldwalkingGeometry.guardAt(owner.getEyePosition(), owner.getLookAngle()) : on != null && on.isAlive() && !on.isRemoved() ? on.position().add(0, on.getBbHeight() * .55, 0).add(at) : at; }
        /** The end its shard pins. */
        public Vec3 pin() { return at().add(along.scale(length / 2)); }
        public int age() { return (int) (Reserve.now(owner) - born); }
        public boolean open() { return !shut && age() >= 2; }
        /** Where something comes out of it going {@code way}: clear of its rim, on the floor side for a body. */
        public Vec3 out(Vec3 way, double clear) { return at().add(way.normalize().scale(clear)); }
        /** Whether it is close enough to {@code point} to matter to it. */
        public double distance(Vec3 point) {
            double s = Math.clamp(point.subtract(at()).dot(along), -length / 2, length / 2);
            return point.distanceTo(at().add(along.scale(s)));
        }
    }

    private static final Map<Integer, Seam> ALL = new HashMap<>();
    /** Shots just out of a seam, and until when they pass every other one by. */
    private static final Map<UUID, Long> THROUGH = new HashMap<>();
    private static int next = 1;

    private Seams() {}

    public static Seam open(ServerPlayer p, Vec3 at, Vec3 along, double length, double widest, boolean flat, int shard, int life) {
        return open(p, at, along, length, widest, flat, shard, life, false);
    }
    /** One that no shard holds: cut with the blade on its hilt, or by all nine pieces as the power wakes. */
    static Seam shardless(ServerPlayer p, Vec3 at, Vec3 along, double length, double widest, int life) { return open(p, at, along, length, widest, false, -1, life, true); }
    private static Seam open(ServerPlayer p, Vec3 at, Vec3 along, double length, double widest, boolean flat, int shard, int life, boolean shardless) {
        Seam s = new Seam(next++, p, p.serverLevel(), at, along, length, WorldwalkingGeometry.width(length, widest) * WorldwalkingNodes.wider(p), flat, shard, WorldwalkingNodes.lasts(p, life));
        s.shardless = shardless;
        ALL.put(s.id, s);
        OldLand.use(p);
        OldLand.want(p, net.minecraft.core.BlockPos.containing(at));
        show(s);
        return s;
    }
    /** The mouth of a door, in either level ({@link Doors}): it leads to its other mouth, never into the old land. */
    static Seam door(ServerPlayer p, ServerLevel level, Vec3 at, Vec3 along, double length, double width, int life) {
        Seam s = new Seam(next++, p, level, at, along, length, width, false, -1, life);
        s.door = s.shardless = true;
        ALL.put(s.id, s);
        show(s);
        return s;
    }
    /** Along the blade held across the bearer: whatever is shot at them goes in. */
    static Seam guard(ServerPlayer p, int life) {
        Seam s = new Seam(next++, p, p.serverLevel(), p.getEyePosition(), WorldwalkingGeometry.guardAlong(p.getLookAngle(), p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT),
                WorldwalkingGeometry.GUARD_LENGTH, WorldwalkingGeometry.GUARD_WIDTH, false, -1, life);
        s.guard = s.catches = s.shardless = true;
        ALL.put(s.id, s);
        OldLand.use(p);
        show(s);
        return s;
    }
    /** One of the ring that goes round the bearer: whatever is sent at it goes back at whoever sent it. */
    static Seam ring(ServerPlayer p, Vec3 from, Vec3 along, double length, double width, int life) {
        Seam s = new Seam(next++, p, p.serverLevel(), from, along, length, width, false, -1, life);
        s.ring = s.catches = s.back = s.still = s.shardless = true;
        ALL.put(s.id, s);
        OldLand.use(p);
        show(s);
        return s;
    }
    /** One lying on the ground. */
    static Seam lay(ServerPlayer p, Vec3 at, Vec3 along, double length, double widest, int shard, int life) {
        Vec3 level = along.multiply(1, 0, 1);
        return open(p, at.add(0, .03, 0), level.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : level, length, widest, true, shard, life);
    }

    /** The bearer's own, oldest first: every one that opens on the old land. A door, and the one along a sword held across them, are not among them. */
    public static List<Seam> of(ServerPlayer p) {
        List<Seam> out = new ArrayList<>();
        for (Seam s : ALL.values()) if (s.owner == p && !s.shut && !s.door && !s.guard) out.add(s);
        out.sort(java.util.Comparator.comparingLong(s -> s.born));
        return out;
    }
    public static List<Seam> in(ServerLevel level) {
        List<Seam> out = new ArrayList<>();
        for (Seam s : ALL.values()) if (s.level == level && !s.shut) out.add(s);
        return out;
    }

    /** The oldest pinned seam shuts and gives its shard back to be cut with again; -1 if none is pinned. */
    static int recallOldest(ServerPlayer p) {
        for (Seam s : of(p)) if (s.shard >= 0) { shut(s, false); return s.shard; }
        return -1;
    }

    static void shut(Seam s, boolean slam) {
        if (s.shut) return;
        s.shut = true;
        ALL.remove(s.id);
        for (ServerPlayer viewer : s.level.players()) if (s.seen.contains(viewer.getUUID())) send(viewer, SeamPayload.shut(s.id, slam));
    }

    /** The one {@code p} is looking at, within {@code range}: by angle, so a far one can be picked as easily as a near one. */
    public static @Nullable Seam looked(ServerPlayer p, double range, @Nullable Seam not) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        Seam best = null;
        double least = Math.cos(Math.toRadians(11));
        for (Seam s : of(p)) {
            if (s == not || !s.open() || s.door) continue;
            // The nearest its line comes to the look.
            double most = -1, near = Double.MAX_VALUE;
            for (int i = -4; i <= 4; i++) {
                Vec3 to = s.at().add(s.along.scale(s.length * i / 8)).subtract(eye);
                near = Math.min(near, to.length());
                most = Math.max(most, to.normalize().dot(look));
            }
            if (near > range) continue;
            // Something as near as a step is wide in the view: judge it by its size.
            double give = Math.cos(Math.toRadians(Math.clamp(Math.toDegrees(Math.atan2(s.width + .45, near)), 4, 32)));
            if (most < Math.min(give, least) || !sees(p, eye, s)) continue;
            if (best == null || most > least) { best = s; least = Math.max(least, most); }
        }
        return best;
    }
    private static boolean sees(ServerPlayer p, Vec3 eye, Seam s) {
        for (double k : new double[]{0, .4, -.4}) if (StyleHits.exposed(p, eye, s.at().add(s.along.scale(s.length * k)))) return true;
        return false;
    }

    /** Where what went in {@code in} comes out: the seam the owner looks at, else the farthest other one; null if there is no other. */
    public static @Nullable Seam exit(ServerPlayer owner, @Nullable Seam in) {
        Seam looked = looked(owner, WorldwalkingGeometry.STEP_SEAM, in);
        if (looked != null) return looked;
        Seam best = null;
        for (Seam s : of(owner)) if (s != in && s.open() && !s.door && (in == null || best == null || s.at().distanceToSqr(in.at()) > best.at().distanceToSqr(in.at()))) best = s;
        return best;
    }

    /** The first seam of anyone's the way from {@code from} to {@code to} goes into, with where. */
    public record Way(Seam seam, Vec3 hit) {}
    public static @Nullable Way entered(ServerLevel level, Vec3 from, Vec3 to, @Nullable ServerPlayer owner) {
        Way first = null;
        for (Seam s : ALL.values()) {
            if (s.shut || s.level != level || !s.open() || s.door || owner != null && s.owner != owner) continue;
            // One held across a body stands for the whole of it.
            Vec3 hit = WorldwalkingGeometry.crossing(from, to, s.at(), s.along, s.guard ? 3.2 : s.length, s.guard ? 1.4 : s.width, s.flat);
            if (hit != null && (first == null || hit.distanceToSqr(from) < first.hit.distanceToSqr(from))) first = new Way(s, hit);
        }
        return first;
    }

    // ---- What other powers do to them

    /** The shard an Aurora of {@code p}'s aims at, anyone's: iron to her, seam and all. One stuck in a body goes with the body. */
    public static @Nullable Seam iron(ServerPlayer p, double range) {
        Seam best = null;
        double least = Math.cos(Math.toRadians(9));
        for (Seam s : in(p.serverLevel())) {
            if (s.shard < 0 || s.on != null || !s.open() || s.at().distanceTo(p.getEyePosition()) > range) continue;
            double near = s.at().subtract(p.getEyePosition()).normalize().dot(p.getLookAngle());
            if (near > least && sees(p, p.getEyePosition(), s)) { best = s; least = near; }
        }
        return best;
    }
    /** Draws it a step toward {@code to}; false once it is there, or something is in the way. */
    public static boolean drag(Seam s, Vec3 to, double step) {
        Vec3 way = to.subtract(s.at);
        double left = way.length();
        if (s.shut || s.on != null || left < .3) return false;
        Vec3 next = s.at.add(way.scale(Math.min(1, step / left)));
        if (s.level.clip(new ClipContext(s.at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, s.owner)).getType() != HitResult.Type.MISS) return false;
        s.at = next;
        for (ServerPlayer viewer : s.level.players()) if (s.seen.contains(viewer.getUUID())) send(viewer, packet(s));
        return true;
    }
    /** Whether one of them is stuck in {@code body}: iron for an Aurora to hold. */
    public static boolean stuck(Entity body) { for (Seam s : ALL.values()) if (s.on == body && !s.shut) return true; return false; }

    /** Another power's light went in one and came out of another: the panes ring. A held beam would count for hundreds, so none does. */
    public static void through(Seam in, Seam out) { WorldwalkingService.rang(in, out); }

    /** Light from {@code from} to {@code to} meeting a seam: where, and every other of its bearer's it comes out of. */
    public record Lit(Vec3 at, Seam in, List<Seam> out) {}
    /** The first seam that light goes into, or null. A friend's with no other to come out of lets it by; a stranger's swallows it. */
    public static @Nullable Lit lit(ServerPlayer p, Vec3 from, Vec3 to) {
        if (ALL.isEmpty()) return null;
        Way way = entered(p.serverLevel(), from, to, null);
        if (way == null || way.seam.guard) return null;
        List<Seam> out = of(way.seam.owner);
        out.removeIf(s -> s == way.seam || !s.open() || s.ring);
        return out.isEmpty() && Allies.allied(p, way.seam.owner) ? null : new Lit(way.hit, way.seam, out);
    }

    // ---- Shots

    @SubscribeEvent(priority = EventPriority.LOW)
    public static void shots(EntityTickEvent.Pre event) {
        if (ALL.isEmpty() || !(event.getEntity() instanceof Projectile shot) || !(shot.level() instanceof ServerLevel level) || shot.isRemoved()) return;
        if (route(level, shot)) event.setCanceled(true);
    }

    /** Takes a shot that would cross a seam this tick through it. True when this tick is all used up. */
    static boolean route(ServerLevel level, Projectile shot) {
        Vec3 from = shot.position(), motion = shot.getDeltaMovement();
        if (motion.lengthSqr() < 1e-6 || shot instanceof AbstractArrow && ((ArrowAccess) shot).heroes$inGround()) return false;
        if (level.getGameTime() < THROUGH.getOrDefault(shot.getUUID(), -1L)) return false;
        Way way = entered(level, from, from.add(motion), null);
        if (way == null || level.clip(new ClipContext(from, way.hit, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shot)).getType() != HitResult.Type.MISS) return false;
        ServerPlayer owner = way.seam.owner;
        Entity by = shot.getOwner();
        boolean ours = by == owner || by instanceof LivingEntity friend && Allies.allied(owner, friend);
        Seam out = exit(owner, way.seam);
        if (way.seam.catches) {
            if (ours) return false;
            if (out == null || way.seam.back) out = way.seam;
            Vec3 toward = way.seam.back && by != null && by.isAlive() ? by.getBoundingBox().getCenter().add(0, .2, 0).subtract(out.at())
                    : out == way.seam ? owner.getLookAngle() : WorldwalkingService.aimFrom(owner, out.at(), by);
            shot.setOwner(owner);
            return send(level, shot, way.seam, out, toward);
        }
        if (shot instanceof net.minecraft.world.entity.projectile.ThrownEnderpearl && by == owner && out != null)
            com.jayptucker.heroesevolved.newpower.Techniques.find(owner, NewPowers.WORLDWALKING, "pearl_through");
        if (out == null) {
            // Nowhere to come out: a foe's shot is gone behind the glass; a friend's passes the seam by.
            if (ours) return false;
            WorldwalkingService.answer(owner, way.hit, motion.scale(-1), .5);
            WorldwalkingService.swallowed(owner, shot);
            shot.discard();
            return true;
        }
        // The bearer's shots and their friends' come out at what the bearer looks at; a foe's keeps the way it was going.
        Vec3 direction = ours || WorldwalkingNodes.turns(owner, by) ? WorldwalkingService.aimFrom(owner, out.at(), by) : motion;
        return send(level, shot, way.seam, out, direction);
    }

    static boolean send(ServerLevel level, Projectile shot, Seam in, Seam out, Vec3 direction) {
        Vec3 motion = shot.getDeltaMovement(), way = direction.normalize(), velocity = way.scale(motion.length());
        Vec3 at = out.at().add(way.scale(.35));
        float yaw = (float) Math.toDegrees(Math.atan2(way.x, way.z)), pitch = (float) Math.toDegrees(Math.atan2(way.y, way.horizontalDistance()));
        if (PowerWeapons.isBullet(shot)) {
            var turn = new org.joml.Quaterniond().rotationTo(motion.x, motion.y, motion.z, way.x, way.y, way.z);
            java.util.function.UnaryOperator<Vec3> map = v -> { var r = turn.transform(new org.joml.Vector3d(v.x - in.at().x, v.y - in.at().y, v.z - in.at().z)); return at.add(r.x, r.y, r.z); };
            // The barrel's convention for a flying round: yaw as the game's looks, not as an arrow's.
            Projectile moved = PowerWeapons.breachBullet(shot, new DimensionTransition(level, at, velocity, -yaw, -pitch, DimensionTransition.DO_NOTHING), map);
            if (moved == null) return false;
            THROUGH.put(moved.getUUID(), level.getGameTime() + 6);
        } else {
            shot.absMoveTo(at.x, at.y, at.z, yaw, pitch);
            shot.setDeltaMovement(velocity);
            shot.hurtMarked = true;
            THROUGH.put(shot.getUUID(), level.getGameTime() + 6);
            ProjectileTimeService.throughBreach(shot, shot, v -> way.scale(v.length()));
        }
        WorldwalkingService.passed(in, out);
        return true;
    }

    // ---- Each tick

    public static void tick(MinecraftServer server) {
        if (ALL.isEmpty()) return;
        long now = server.overworld().getGameTime();
        THROUGH.values().removeIf(t -> t < now - 200);
        if (now % 200 == 0) FALLEN.clear();
        for (Seam s : List.copyOf(ALL.values())) {
            if (s.shut) continue;
            ServerPlayer p = s.owner;
            if (s.door) { if ((now + s.id) % 10 == 0) show(s); continue; }
            if (s.guard) s.along = WorldwalkingGeometry.guardAlong(p.getLookAngle(), p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT);
            if (p.isRemoved() && !p.isAlive() || p.level() != s.level || !NewPowers.wields(p, NewPowers.WORLDWALKING)) { shut(s, false); continue; }
            if (s.on != null && (!s.on.isAlive() || s.on.isRemoved())) { s.at = s.on.position().add(0, s.on.getBbHeight() * .55, 0).add(s.at); s.on = null; s.until = Math.min(s.until, now + 60); s.seen.clear(); show(s); }
            if (now >= s.until && !Shards.SHARDS.surging(p)) { Sheathe.fade(s); continue; }
            if (!s.guard) { if (s.flat) pit(s, now); walkers(s, now); WorldwalkingNodes.seam(s, now); }
            if ((now + s.id) % 10 == 0) show(s);
        }
    }

    // ---- Walking and falling in

    private record Stepped(Vec3 was, long at) {}
    private static final Map<UUID, Stepped> WAS = new HashMap<>();
    /** How far each body has fallen through a flat seam and out of one above it (The Long Drop). */
    private static final Map<UUID, Float> FALLEN = new HashMap<>();

    /** The bearer walks into one they cut and out of the one they look at; with Open House so do their friends, out of the farthest. */
    private static void walkers(Seam s, long now) {
        if (s.still || s.age() < 10 || of(s.owner).size() < 2) return;
        for (ServerPlayer p : s.level.players()) {
            boolean own = p == s.owner, runner = com.jayptucker.heroesevolved.redshift.Reactions.runs(p);
            // A friend who runs as fast as light needs no invitation.
            if (!own && !((WorldwalkingService.has(s.owner, "open_house") || runner) && Allies.allied(s.owner, p)) || p.isPassenger() || p.isSpectator() || Walk.walking(p) || Exile.is(p)) continue;
            if (p.distanceToSqr(s.at()) > 9 + s.length * s.length) continue;
            Vec3 to = p.position().add(0, .95, 0), from = new Vec3(p.xo, p.yo + .95, p.zo);
            Stepped last = WAS.get(p.getUUID());
            if (last != null && last.was != null) from = last.was;
            WAS.put(p.getUUID(), new Stepped(to, last == null ? -1000 : last.at));
            if (last != null && now - last.at < 20 || from.distanceToSqr(to) < .0016 || from.distanceToSqr(to) > 16) continue;
            if (s.flat && to.y - from.y > -.18) continue;
            Vec3 d = s.flat ? new Vec3(0, -.95, 0) : Vec3.ZERO;
            // Into it on purpose: a body only brushing past one goes by.
            Vec3 hit = WorldwalkingGeometry.crossing(from.add(d), to.add(d), s.at(), s.along, s.length, s.width * .8, s.flat);
            if (hit == null) continue;
            Seam out = own ? exit(p, s) : of(s.owner).stream().filter(o -> o != s && o.open() && !o.flat && !o.door).max(java.util.Comparator.comparingDouble(o -> o.at().distanceToSqr(s.at()))).orElse(null);
            if (out == null) continue;
            Vec3 speed = to.subtract(from), way = p.getLookAngle(), stand = StepAside.stand(p, out.at(), way);
            if (stand == null) continue;
            StyleHits.blink(p, stand);
            if (runner && !own) com.jayptucker.heroesevolved.newpower.Together.did(s.owner, NewPowers.WORLDWALKING, p, NewPowers.REDSHIFT, "right_through");
            if (runner) com.jayptucker.heroesevolved.newpower.Casts.launch(p, com.jayptucker.heroesevolved.redshift.Reactions.through(p, to.subtract(0, .95, 0), stand, way));
            else com.jayptucker.heroesevolved.newpower.Casts.launch(p, way.multiply(1, .6, 1).normalize().scale(Math.clamp(speed.length(), .2, 2.2)));
            WAS.put(p.getUUID(), new Stepped(null, now));
            WorldwalkingService.passed(s, out);
        }
    }

    /** One lying flat is a pit into the old land's sky; with another hung above it, a fall that never ends. */
    private static void pit(Seam s, long now) {
        if (s.age() < 4) return;
        for (LivingEntity t : StyleHits.foes(s.owner, s.at().add(0, .5, 0), s.length / 2 + 1)) {
            Vec3 feet = t.position(), off = feet.subtract(s.at());
            double along = off.dot(s.along) / (s.length / 2);
            if (Math.abs(along) >= 1 || off.y > .45 || off.y < -.9) continue;
            if (Math.abs(off.dot(new Vec3(-s.along.z, 0, s.along.x))) > WorldwalkingGeometry.half(s.width, along) + t.getBbWidth() * .25) continue;
            Seam above = of(s.owner).stream().filter(o -> !o.flat && o.open() && !o.door && o.at().y > s.at().y + 2.5 && o.at().subtract(s.at()).horizontalDistance() < 1.8).findFirst().orElse(null);
            Vec3 out = above == null ? null : above.at().add(0, -t.getBbHeight() * .5, 0);
            // No room under it for this one: it goes into the sky behind the glass, like any other.
            if (out == null || com.jayptucker.heroesevolved.newpower.Casts.boss(t) || !s.level.noCollision(t, t.getBoundingBox().move(out.subtract(feet)))) { Exile.enter(s.owner, t, new Vec3(0, -1, 0), 60); continue; }
            float fallen = FALLEN.merge(t.getUUID(), (float) (above.at().y - s.at().y), (a, b) -> Math.min(40, a + b));
            double fast = Math.min(3, Math.max(.4, -t.getDeltaMovement().y) * 1.12 + .1);
            t.teleportTo(out.x, out.y, out.z);
            com.jayptucker.heroesevolved.combat.StyleMotion.push(t, new Vec3(0, -fast, 0));
            t.fallDistance = fallen;
            com.jayptucker.heroesevolved.newpower.Techniques.find(s.owner, NewPowers.WORLDWALKING, "the_long_drop");
        }
    }

    /** Fixes a seam in {@code foe}: from here on its place is how far it stands off their middle. */
    static void pinTo(Seam s, LivingEntity foe) { s.on = foe; s.seen.clear(); show(s); }

    /** Sends it to whoever has come into view of it. */
    static void show(Seam s) {
        for (ServerPlayer viewer : s.level.players()) {
            if (s.seen.contains(viewer.getUUID()) || viewer.distanceToSqr(s.at()) > 112 * 112) continue;
            s.seen.add(viewer.getUUID());
            send(viewer, packet(s));
        }
    }
    private static SeamPayload packet(Seam s) {
        int flags = (s.flat ? SeamPayload.FLAT : 0) | (s.shard < 0 ? SeamPayload.LOOSE : 0) | (s.door ? SeamPayload.DOOR : 0) | (s.shardless ? SeamPayload.SHARDLESS : 0) | (s.guard ? SeamPayload.GUARD : 0) | (s.ring ? SeamPayload.RING : 0);
        return new SeamPayload(s.id, s.owner.getId(), s.at, s.along, (float) s.length, (float) s.width, flags, s.shard, (int) (s.until - s.born), s.age(),
                s.guard || s.ring ? s.owner.getId() : s.on == null ? -1 : s.on.getId(), s.seed);
    }

    private static void send(ServerPlayer viewer, SeamPayload payload) { if (viewer.connection != null) PacketDistributor.sendToPlayer(viewer, payload); }

    public static void forget(ServerPlayer p) { for (Seam s : List.copyOf(ALL.values())) if (s.owner == p && !s.door) shut(s, false); }
    public static void clear() { ALL.clear(); THROUGH.clear(); WAS.clear(); FALLEN.clear(); }
}
