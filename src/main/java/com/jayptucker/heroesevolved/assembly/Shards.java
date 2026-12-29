package com.jayptucker.heroesevolved.assembly;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.progression.EvolutionTrials;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Blades in the air. They bounce off anything of their maker's, harder each time: plates and bridges, face by face, and machines. One
 * thrown long goes through the first of them and sticks in whatever's behind, and there it is, a blade, to be put to something.
 */
public final class Shards {
    static final int MAX = 128, EACH = 16;

    static final class Shard {
        final ServerPlayer owner; final ServerLevel level; final float damage;
        Vec3 position, direction; double remaining = AssemblyGeometry.SHARD_RANGE, ignores; int bounces;
        /** It breaks in two where it hits; it goes through this many, and then it sticks; what it was thrown by, which it doesn't bounce off. */
        boolean splits, sticks; int through; @Nullable Work from;
        /** One with an eye in it: the first of its maker's on anybody counts double, and it turns after them. */
        LivingEntity after; boolean lifts, pins;
        final Set<UUID> struck = new HashSet<>();
        /** The Kaleidoscope that caught it, the bounces it has still to make inside, and its pattern. */
        Kaleidoscope.Ring caught; int rattle, pattern;
        Shard(ServerPlayer p, Vec3 origin, Vec3 direction, float damage) {
            owner = p; level = p.serverLevel(); position = origin; this.direction = direction.normalize(); this.damage = damage;
        }
        Shard splits() { splits = true; return this; }
        Shard sticks() { sticks = true; through = 1; return this; }
        Shard from(Work w) { from = w; return this; }
        /** Through a keyhole: nothing's in its way for this much of it. */
        Shard through(double blocks) { ignores = blocks; return this; }
        Shard far(double far) { remaining = far; return this; }
    }
    private static final List<Shard> FLYING = new ArrayList<>(), FRESH = new ArrayList<>();

    private Shards() {}

    static boolean room(ServerPlayer p, int more) { return FLYING.size() + FRESH.size() + more <= MAX && count(p) + more <= EACH; }
    static Shard throwOne(ServerPlayer p, Vec3 from, Vec3 way, float damage) {
        Shard s = new Shard(p, from, way, damage);
        if (room(p, 1)) FRESH.add(s);
        return s;
    }
    static int count(ServerPlayer p) { int n = 0; for (Shard s : FLYING) if (s.owner == p) n++; for (Shard s : FRESH) if (s.owner == p) n++; return n; }

    /** Home, the long way: one each at whoever's nearest. */
    static void longWay(ServerPlayer p, Vec3 from, int pieces) {
        int n = 0;
        for (LivingEntity t : enemies(p, from, 18)) {
            if (n >= pieces || !visible(p, from, t)) continue;
            throwOne(p, from, Casts.centre(t).subtract(from), 5);
            n++;
        }
    }
    static List<LivingEntity> enemies(ServerPlayer p, Vec3 at, double radius) {
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius), t -> MatterAssemblyService.canHarm(p, t) && Casts.foe(p, t))
                .stream().sorted(java.util.Comparator.comparingDouble(t -> t.distanceToSqr(at))).limit(16).toList();
    }
    static boolean visible(ServerPlayer p, Vec3 from, LivingEntity t) {
        return p.serverLevel().clip(new ClipContext(from, Casts.centre(t), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS;
    }

    static void tick() {
        FLYING.addAll(FRESH); FRESH.clear();
        FLYING.removeIf(s -> !MatterAssemblyService.valid(s.owner, s.level) || s.remaining <= 0 || !s.level.hasChunkAt(BlockPos.containing(s.position)));
        for (Shard s : List.copyOf(FLYING)) fly(s);
        FLYING.removeIf(s -> s.remaining <= 0);
    }

    private static int bounces(Shard s) { return s.sticks ? 0 : AssemblySkills.has(s.owner, AssemblySkills.BANK_SHOT) ? AssemblyGeometry.BANK_SHOT_BOUNCES : AssemblyGeometry.SHARD_BOUNCES; }

    private static void fly(Shard s) {
        if (s.caught != null) { rattle(s); return; }
        if (s.after != null && s.after.isAlive() && s.after.level() == s.level) s.direction = s.direction.scale(.7).add(Casts.centre(s.after).subtract(s.position).normalize().scale(.3)).normalize();
        Vec3 start = s.position, end = start.add(s.direction.scale(Math.min(AssemblyGeometry.SHARD_SPEED, s.remaining)));
        BlockHitResult block = s.level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, s.owner));
        boolean wall = block.getType() != HitResult.Type.MISS;
        if (s.ignores > 0) { wall = false; s.ignores -= AssemblyGeometry.SHARD_SPEED; }
        if (wall) end = block.getLocation();
        LivingEntity victim = null; double nearest = Double.MAX_VALUE; Vec3 impact = end;
        for (LivingEntity t : s.level.getEntitiesOfClass(LivingEntity.class, new AABB(start, end).inflate(.45), t -> !s.struck.contains(t.getUUID()) && MatterAssemblyService.canHarm(s.owner, t))) {
            var hit = t.getBoundingBox().inflate(.3).clip(start, end);
            if (hit.isPresent() && hit.get().distanceToSqr(start) < nearest) { nearest = hit.get().distanceToSqr(start); victim = t; impact = hit.get(); }
        }
        // A machine of theirs in the way turns it as a wall of theirs would.
        Work off = null; Vec3 face = null;
        if (victim == null && s.bounces < bounces(s)) for (Work w : Works.of(s.owner)) {
            if (w == s.from || w.level != s.level || !w.cells.isEmpty() || !w.machine() || w.box().contains(start)) continue;
            var hit = w.box().clip(start, end);
            if (hit.isPresent() && hit.get().distanceToSqr(start) < nearest) { nearest = hit.get().distanceToSqr(start); off = w; impact = hit.get(); face = normal(w.box(), hit.get()); }
        }
        // The blade in flight: a piece of its way at a time, brighter for every bounce it has taken.
        s.remaining -= AssemblyGeometry.SHARD_SPEED;
        flown(s, start, impact, victim == null && off == null && !wall && s.remaining > 0);
        if (victim != null) { strike(s, victim, impact, true); return; }
        if (off != null) { bounce(s, impact, face); return; }
        if (!wall) { s.position = end; return; }
        BlockPos cell = block.getBlockPos();
        Vec3 normal = Vec3.atLowerCornerOf(block.getDirection().getNormal());
        Kaleidoscope.Ring ring = Kaleidoscope.mirror(s.owner, s.level, cell);
        if (ring != null && !s.sticks) {
            // The mirrors catch their maker's blade, from outside or in, and it rattles round inside.
            s.caught = ring; s.position = end; s.remaining = Math.max(s.remaining, 1);
            s.rattle = Math.max(1, Math.min(AssemblyGeometry.KALEIDO_RATTLE, AssemblyGeometry.KALEIDO_BOUNCES - s.bounces));
            s.pattern = s.level.random.nextInt(4);
            SetPiecePayload.send(s.level, Piece.MATTER_BOUNCE, end, end.add(normal), Math.min(4, s.bounces + 1), null);
            AssemblyMoves.sound(s.owner, end, SoundEvents.AMETHYST_BLOCK_CHIME, .9F, 1.3F);
        } else if (s.bounces < bounces(s) && AssemblyTerrain.get(s.level).owned(s.level, cell, s.owner.getUUID())) bounce(s, end, normal);
        else {
            s.remaining = 0;
            if (s.sticks) stick(s, end, block.getDirection());
            else AssemblyMoves.sound(s.owner, end, SoundEvents.AMETHYST_BLOCK_BREAK, .4F, 1.6F);
        }
    }
    /** How it's told apart when it's drawn: end over end, straight as a spear, or flat and spinning; and that there's more of its way to come. */
    public static final int LONG = 8, FLAT = 16, GOES_ON = 32;
    private static void flown(Shard s, Vec3 from, Vec3 to, boolean on) {
        SetPiecePayload.send(s.level, Piece.MATTER_SHARD, from, to, 1 + Math.min(4, s.bounces) * .5F + (s.damage > 9 ? .25F : 0) + (s.sticks ? LONG : 0) + (on ? GOES_ON : 0), null);
    }
    private static Vec3 normal(AABB box, Vec3 at) {
        double[] off = {Math.abs(at.x - box.minX), Math.abs(at.x - box.maxX), Math.abs(at.y - box.minY), Math.abs(at.y - box.maxY), Math.abs(at.z - box.minZ), Math.abs(at.z - box.maxZ)};
        int best = 0;
        for (int i = 1; i < 6; i++) if (off[i] < off[best]) best = i;
        return switch (best) { case 0 -> new Vec3(-1, 0, 0); case 1 -> new Vec3(1, 0, 0); case 2 -> new Vec3(0, -1, 0); case 3 -> new Vec3(0, 1, 0); case 4 -> new Vec3(0, 0, -1); default -> new Vec3(0, 0, 1); };
    }
    /** Off something of theirs: turned about its face, and harder for it. */
    private static void bounce(Shard s, Vec3 at, Vec3 normal) {
        s.direction = s.direction.subtract(normal.scale(2 * s.direction.dot(normal))).normalize();
        s.position = at.add(normal.scale(.12)); s.bounces++; s.struck.clear();
        if (AssemblySkills.has(s.owner, AssemblySkills.RECALL_ANGLE)) for (LivingEntity next : enemies(s.owner, s.position, 12))
            if (visible(s.owner, s.position, next)) { s.direction = Casts.centre(next).subtract(s.position).normalize(); break; }
        SetPiecePayload.send(s.level, Piece.MATTER_BOUNCE, s.position, s.position.add(normal), Math.min(4, s.bounces), null);
        AssemblyMoves.sound(s.owner, s.position, SoundEvents.AMETHYST_BLOCK_HIT, .7F, 1.5F + .12F * s.bounces);
    }
    /** It stays where it went in, edge out: a blade, like any other they've put down. */
    private static void stick(Shard s, Vec3 at, Direction face) {
        AssemblyMoves.sound(s.owner, at, SoundEvents.TRIDENT_HIT_GROUND, .9F, 1.3F);
        if (Matter.of(s.owner) < Matter.PIECE || !com.jayptucker.heroesevolved.effects.WorldMutationPolicy.mayAffect(s.owner, s.level, BlockPos.containing(at))) return;
        Vec3 foot = face == Direction.UP ? at : at.add(Vec3.atLowerCornerOf(face.getNormal()).scale(.3)).subtract(0, .5, 0);
        Work with = Fit.touching(s.owner, BitKind.BLADE, foot);
        Works.put(s.owner, new Fit(BitKind.BLADE, foot, face.getAxis() == Direction.Axis.Y ? s.owner.getYRot() : face.toYRot(), false, face != Direction.UP, 1, List.of(), with, false));
    }

    /**
     * One tick of a blade caught in a Kaleidoscope: it flies to the next standing mirror's inner face and rings off it, a bounce harder
     * each time, and when it has done that enough it strikes the foe inside. The same two pieces as any bounce, so the drawing is exactly
     * the server's.
     */
    private static void rattle(Shard s) {
        Kaleidoscope.Ring k = s.caught;
        if (k.until() <= s.level.getGameTime()) { shatter(s); return; }
        if (s.rattle > 0) {
            for (int tries = 0; tries < 4; tries++) {
                AssemblyGeometry.Facet facet = AssemblyGeometry.rattle(k.middle(), s.bounces + tries, s.pattern);
                if (!k.cells().contains(facet.cell()) || !AssemblyTerrain.get(s.level).owned(s.level, facet.cell(), s.owner.getUUID())) continue;
                flown(s, s.position, facet.point(), false);
                s.position = facet.point(); s.bounces++; s.rattle--;
                SetPiecePayload.send(s.level, Piece.MATTER_BOUNCE, s.position, s.position.add(facet.normal()), Math.min(4, s.bounces), null);
                AssemblyMoves.sound(s.owner, s.position, SoundEvents.AMETHYST_BLOCK_HIT, .8F, 1.4F + .12F * s.bounces);
                return;
            }
            s.rattle = 0;
        }
        LivingEntity foe = k.target().isAlive() && !k.target().isRemoved() && k.target().level() == s.level && MatterAssemblyService.canHarm(s.owner, k.target())
                && k.target().getBoundingBox().intersects(k.inside()) ? k.target() : null;
        if (foe == null) for (LivingEntity other : s.level.getEntitiesOfClass(LivingEntity.class, k.inside(), t -> MatterAssemblyService.canHarm(s.owner, t))) { foe = other; break; }
        if (foe == null) { shatter(s); return; }
        Vec3 impact = Casts.centre(foe);
        flown(s, s.position, impact, false);
        s.direction = impact.subtract(s.position).normalize();
        strike(s, foe, impact, false);
    }
    private static void shatter(Shard s) {
        s.remaining = 0;
        AssemblyMoves.sound(s.owner, s.position, SoundEvents.AMETHYST_BLOCK_BREAK, .5F, 1.6F);
    }

    /** It lands: harder for every bounce. One thrown long goes on through. */
    private static void strike(Shard s, LivingEntity t, Vec3 impact, boolean knock) {
        float damage = s.damage * AssemblyGeometry.bounced(s.bounces, AssemblySkills.has(s.owner, AssemblySkills.BANK_SHOT));
        t.invulnerableTime = 0;
        if (t.hurt(s.owner.damageSources().playerAttack(s.owner), damage)) {
            if (!s.sticks) SetPiecePayload.send(s.level, Piece.MATTER_STUCK, impact, impact.add(s.direction), 1, t);
            if (knock) t.knockback(s.sticks ? .25 : .55, -s.direction.x, -s.direction.z);
            EvolutionTrials.advance(s.owner, ModAbilities.MATTER_ASSEMBLY_ID);
            if (s.lifts) Throws.up(s.owner, t, AssemblyGeometry.UP);
            if (s.pins) Casts.move(t, s.direction.multiply(1, 0, 1).scale(1.1).add(0, .2, 0));
            if (s.splits && AssemblySkills.has(s.owner, AssemblySkills.SPLINTER)) {
                int fragments = 0;
                for (LivingEntity next : enemies(s.owner, impact, 10)) if (next != t && fragments < 2 && visible(s.owner, impact.add(0, .2, 0), next)) {
                    Vec3 dir = Casts.centre(next).subtract(impact).normalize();
                    throwOne(s.owner, impact.add(dir.scale(.6)), dir, Math.max(4, s.damage * .4F));
                    fragments++;
                }
            }
        }
        AssemblyMoves.sound(s.owner, impact, SoundEvents.AMETHYST_CLUSTER_BREAK, .6F, 1.7F);
        if (s.through > 0) { s.through--; s.struck.add(t.getUUID()); s.position = impact.add(s.direction.scale(.4)); }
        else s.remaining = 0;
    }

    static void forget(ServerPlayer p) { FLYING.removeIf(s -> s.owner == p); FRESH.removeIf(s -> s.owner == p); }
    static void clear() { FLYING.clear(); FRESH.clear(); }
}
