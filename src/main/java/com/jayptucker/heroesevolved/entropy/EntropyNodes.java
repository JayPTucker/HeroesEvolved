package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.entropy.EntropyService.Look;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Cell;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.*;

/** The tree: its six actives, and the passives that wait for something to happen. */
public final class EntropyNodes {
    /** {@code told}: whose own copy of the wall is out of their way; everybody else, and the server, still has it. */
    private record Paper(ServerPlayer owner, ServerLevel level, Map<BlockPos, BlockState> cells, AABB box, long until, long clears, List<ServerPlayer> told) {
        void clear() {
            told.addAll(friends(this));
            for (ServerPlayer friend : told) for (BlockPos pos : cells.keySet()) if (level.getBlockState(pos) == cells.get(pos)) friend.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(pos, net.minecraft.world.level.block.Blocks.BARRIER.defaultBlockState()));
        }
        void back() { for (ServerPlayer friend : told) if (friend.level() == level && friend.connection != null) for (BlockPos pos : cells.keySet()) if (level.hasChunkAt(pos)) friend.connection.send(new net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket(level, pos)); told.clear(); }
    }
    private static List<ServerPlayer> friends(Paper of) { List<ServerPlayer> out = new ArrayList<>(); for (ServerPlayer f : of.level.players()) if (f == of.owner || Allies.allied(of.owner, f)) out.add(f); return out; }
    private static void lift(java.util.function.Predicate<Paper> when) { PAPER.removeIf(o -> { if (!when.test(o)) return false; o.back(); return true; }); }
    private record Left(ServerPlayer owner, ServerLevel level, BlockPos pos, long until) {}
    private record Carrier(ServerPlayer owner, LivingEntity body, long from, long until) {}
    private record Soil(ServerPlayer owner, ServerLevel level, Vec3 at, long until) {}
    private record Fall(ServerPlayer owner, ServerLevel level, Vec3 at, long began) {}

    private static final List<Paper> PAPER = new ArrayList<>();
    private static final List<Left> LEFT = new ArrayList<>();
    private static final List<Carrier> CARRIERS = new ArrayList<>();
    private static final List<Soil> SOILS = new ArrayList<>();
    private static final List<Fall> FALLS = new ArrayList<>();
    private static final Map<UUID, Long> SCRAPS = new HashMap<>(), CAUGHT = new HashMap<>();
    private static final Map<UUID, ServerPlayer> SCRAPPERS = new HashMap<>();
    /** Whose arm was trailed along: what it does next breaks what it holds. */
    private static final Map<UUID, Long> BRITTLE = new HashMap<>();

    private EntropyNodes() {}

    static boolean canUse(ServerPlayer p, String id) {
        if (TakenApart.waiting(p) || p.isSpectator()) return false;
        return switch (id) {
            case "carrier" -> { Look at = look(p, REACH + .5); if (at != null && Places.ages(p, at.body())) yield true; say(p, "entropy.heroesevolved.nobody"); yield false; }
            case "thin_walls" -> { BlockHitResult on = Handprint.wall(p); if (on != null && on.getDirection().getAxis() != Direction.Axis.Y) yield true; say(p, "entropy.heroesevolved.no_wall"); yield false; }
            case "undercut" -> { BlockHitResult on = Handprint.wall(p); if (on != null && !Surfaces.stands(p, on.getBlockPos(), 260).isEmpty()) yield true; say(p, "entropy.heroesevolved.no_foot"); yield false; }
            default -> true;
        };
    }

    static boolean activate(ServerPlayer p, String id) {
        Dust.stir(p);
        switch (id) {
            case "scrap" -> scrap(p);
            case "good_soil" -> soil(p);
            case "carrier" -> carrier(p);
            case "thin_walls" -> thin(p);
            case "undercut" -> undercut(p);
            case "ashfall" -> ashfall(p);
            default -> { return false; }
        }
        return true;
    }

    // ---- Rust

    /** What has fallen off them comes to the hand as one crooked blade. */
    private static void scrap(ServerPlayer p) {
        pose(p, ArmPose.ENT_HOLD_OUT, 20);
        Vec3 from = null;
        for (Places.Body b : Places.by(p)) if (b.count(Places.GONE) > 0 && b.body.distanceTo(p) < 20) { from = b.body.position(); break; }
        show(p, Piece.ENT_SCRAP, from == null ? p.position().add(StyleHits.level(p).scale(3)) : from, hand(p, true), 1, p);
        sound(p, p.position(), SoundEvents.CHAIN_PLACE, 1, .6F);
        later(p, 16, () -> {
            SCRAPS.put(p.getUUID(), Reserve.now(p) + EntropyGeometry.SCRAP); SCRAPPERS.put(p.getUUID(), p);
            flag(p, EntropyService.SCRAP, true);
            sound(p, p.position(), SoundEvents.ARMOR_EQUIP_IRON.value(), 1.2F, .5F);
        });
    }

    // ---- Rot

    private static void soil(ServerPlayer p) {
        Vec3 at = StyleOps.ground(p.serverLevel(), p.position().add(0, .5, 0));
        pose(p, ArmPose.ENT_CRUMBLE, 22);
        show(p, Piece.ENT_SOIL, at, at.add(0, 1, 0), SOIL_RADIUS, null);
        sound(p, at, SoundEvents.ROOTED_DIRT_PLACE, 1.4F, .7F);
        SOILS.removeIf(s -> s.owner == p);
        SOILS.add(new Soil(p, p.serverLevel(), at, p.serverLevel().getGameTime() + SOIL));
    }
    private static void soil(Soil s, long now) {
        int left = (int) (s.until - now);
        if (left % 20 == 0) for (LivingEntity f : Casts.friends(s.owner, s.at, SOIL_RADIUS + .5, true)) if (f.level() == s.level) StyleOps.heal(f, (float) (1 * NewPowers.grown(level(s.owner))));
        if (left % 40 != 20) return;
        int grown = 0;
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(s.at).offset(-5, -1, -5), BlockPos.containing(s.at).offset(5, 2, 5))) {
            if (pos.distToCenterSqr(s.at.x, pos.getY() + .5, s.at.z) > SOIL_RADIUS * SOIL_RADIUS || grown > 24) continue;
            BlockState state = s.level.getBlockState(pos);
            if (!(state.getBlock() instanceof CropBlock || state.getBlock() instanceof SaplingBlock || state.getBlock() instanceof StemBlock) || !(state.getBlock() instanceof BonemealableBlock plant)
                    || !plant.isValidBonemealTarget(s.level, pos, state) || !WorldMutationPolicy.mayAffect(s.owner, s.level, pos)) continue;
            // A step, not a harvest; a sapling needs luck the way it does with bone meal.
            if (state.getBlock() instanceof CropBlock crop) { if (crop.getAge(state) < crop.getMaxAge()) s.level.setBlock(pos, crop.getStateForAge(crop.getAge(state) + 1), 2); }
            else if (plant.isBonemealSuccess(s.level, s.level.random, pos, state)) plant.performBonemeal(s.level, s.level.random, pos.immutable(), state);
            grown++;
        }
    }

    /** It feels fine. The first time it is back among its friends, every one of them gets a print. */
    private static void carrier(ServerPlayer p) {
        Look at = look(p, REACH + .5);
        if (at == null) return;
        LivingEntity t = at.body();
        pose(p, ArmPose.ENT_QUIET, 12);
        show(p, Piece.ENT_PRINT, at.at(), p.getEyePosition(), .6, t);
        sound(p, at.at(), SoundEvents.MOSS_CARPET_STEP, .4F, .6F);
        long now = p.serverLevel().getGameTime();
        CARRIERS.removeIf(c -> c.body == t);
        CARRIERS.add(new Carrier(p, t, now + 30, now + CARRIES));
        if (t instanceof net.minecraft.world.entity.Mob mob) { mob.setTarget(null); mob.setLastHurtByMob(null); }
    }
    private static boolean carried(Carrier c, long now) {
        if (now < c.from || now % 5 != 0) return false;
        List<LivingEntity> among = new ArrayList<>();
        for (LivingEntity t : StyleHits.foes(c.owner, c.body.position(), 5)) if (t != c.body && Places.ages(c.owner, t)) among.add(t);
        if (among.isEmpty()) return false;
        Vec3 from = Casts.centre(c.body);
        sound(c.owner, from, SoundEvents.SAND_BREAK, 1.2F, .7F);
        for (LivingEntity t : among) { show(c.owner, Piece.ENT_LEAP, from, Casts.centre(t), 1, t); after(c.owner, 6, () -> Places.print(c.owner, t, Place.CHEST, Places.How.QUIET)); }
        Places.print(c.owner, c.body, Place.CHEST, Places.How.QUIET);
        return true;
    }

    // ---- Ruin

    /** A wall worn as thin as paper: friends see and shoot through it, and from the far side it is still a wall. */
    private static void thin(ServerPlayer p) {
        BlockHitResult on = Handprint.wall(p);
        if (on == null) return;
        pose(p, ArmPose.ENT_WALL, 18);
        Direction in = on.getDirection().getOpposite(), side = in.getClockWise();
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        List<Cell> sent = new ArrayList<>();
        ServerLevel level = p.serverLevel();
        for (int a = -2; a <= 2; a++) for (int b = -1; b <= 2; b++) for (int d = 0; d < 4; d++) {
            BlockPos pos = BlockPos.containing(on.getBlockPos().getX(), p.getY() + .1, on.getBlockPos().getZ()).relative(side, a).above(b).relative(in, d);
            BlockState state = level.getBlockState(pos);
            if (state.getCollisionShape(level, pos).isEmpty()) break;
            if (!Surfaces.ages(p, level, pos)) break;
            cells.put(pos.immutable(), state);
            sent.add(new Cell(pos.immutable(), (int) (Math.hypot(a, b) * 2.6) + d, state));
        }
        if (cells.isEmpty()) return;
        AABB box = null;
        for (BlockPos c : cells.keySet()) box = box == null ? new AABB(c) : box.minmax(new AABB(c));
        lift(o -> o.owner == p);
        Paper paper = new Paper(p, level, cells, box, level.getGameTime() + EntropyGeometry.PAPER + 12, level.getGameTime() + 13, new ArrayList<>());
        PAPER.add(paper);
        AgedBlocksPayload payload = new AgedBlocksPayload(Surfaces.id(), Kind.PAPER, on.getLocation(), EntropyGeometry.PAPER, sent);
        // Only their own side is told.
        for (ServerPlayer friend : friends(paper)) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(friend, payload);
        show(p, Piece.ENT_PRINT, on.getLocation(), on.getLocation().add(Vec3.atLowerCornerOf(on.getDirection().getNormal())), 1.4, null);
        sound(p, on.getLocation(), SoundEvents.BRUSH_GENERIC, 1.2F, .6F);
    }
    /** A friend's shot that would meet a paper wall first starts on the far side of it. */
    static void through(Projectile shot) {
        if (PAPER.isEmpty() || !(shot.getOwner() instanceof LivingEntity by) || !(shot.level() instanceof ServerLevel level)) return;
        for (Paper paper : PAPER) {
            if (paper.level != level || by != paper.owner && !Allies.allied(paper.owner, by)) continue;
            Vec3 from = shot.position(), v = shot.getDeltaMovement();
            if (v.lengthSqr() < .01) continue;
            Vec3 dir = v.normalize();
            var hit = level.clip(new net.minecraft.world.level.ClipContext(from, from.add(dir.scale(48)), net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, shot));
            if (hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK || !paper.cells.containsKey(hit.getBlockPos())) continue;
            Vec3 at = hit.getLocation();
            for (int i = 0; i < 60 && paper.cells.containsKey(BlockPos.containing(at.add(dir.scale(.05)))); i++) at = at.add(dir.scale(.1));
            if (paper.cells.containsKey(BlockPos.containing(at))) continue;
            shot.moveTo(at.x + dir.x * .1, at.y + dir.y * .1, at.z + dir.z * .1);
            shot.xo = shot.getX(); shot.yo = shot.getY(); shot.zo = shot.getZ();
            show(paper.owner, Piece.ENT_DUD, hit.getLocation(), hit.getLocation().add(dir), .5, null, 1);
            return;
        }
    }

    /** A print low down on a tree, a pillar or a tower: the whole of it comes down, the way you push it. */
    private static void undercut(ServerPlayer p) {
        BlockHitResult on = Handprint.wall(p);
        List<BlockPos> cells = on == null ? List.of() : Surfaces.stands(p, on.getBlockPos(), 260);
        if (cells.isEmpty()) return;
        pose(p, ArmPose.ENT_KNOCK, 14);
        Vec3 way = StyleHits.level(p), foot = Vec3.atBottomCenterOf(on.getBlockPos());
        show(p, Piece.ENT_PRINT, on.getLocation(), on.getLocation().subtract(way), 1.4, null);
        sound(p, foot, SoundEvents.WOOD_BREAK, 1.4F, .5F);
        int top = 0;
        for (BlockPos c : cells) top = Math.max(top, c.getY() - on.getBlockPos().getY());
        int high = top + 1;
        later(p, 8, () -> {
            // It leans on the hand it was touched by, so it goes away from it: from is behind the foot.
            if (Surfaces.crumble(p, foot.subtract(way.scale(2)), cells, 0, WALL_BACK, Kind.TOPPLE) == 0) return;
            sound(p, foot, SoundEvents.WOOD_FALL, 2, .4F);
            Set<UUID> hit = new HashSet<>();
            // It comes down over a second and a quarter, faster and faster, as the drawing's does.
            each(p, TOPPLE, age -> {
                double turn = topple(age);
                Vec3 up = new Vec3(way.x * Math.sin(turn), Math.cos(turn), way.z * Math.sin(turn));
                if (turn < .5) return;
                for (double s = 1; s <= high; s += .8) for (LivingEntity t : StyleHits.foes(p, foot.add(up.scale(s)), 1.7)) if (hit.add(t.getUUID())) {
                    StyleHits.hurt(p, t, (float) damage(p, 9));
                    Places.print(p, t, Place.HEAD, Places.How.QUIET);
                    if (!Casts.boss(t)) Captives.hold(p, t, Captives.How.HELD, 24);
                }
                if (age == TOPPLE) { Vec3 end = foot.add(way.scale(high * .7)); shake(p, end, 18, .7F, 14); sound(p, end, SoundEvents.GENERIC_EXPLODE.value(), .5F, .5F); sound(p, end, SoundEvents.GRAVEL_FALL, 1.8F, .5F); if (has(p, "dominoes")) for (LivingEntity t : StyleHits.foes(p, end, 3)) Places.fell(p, t); }
            });
        });
    }
    /** Ticks a felled thing takes to come down, and how far over it is at {@code age}. */
    public static final int TOPPLE = 24;
    public static double topple(double age) { double t = Math.clamp(age / TOPPLE, 0, 1); return Math.PI * .5 * t * t * (.35 + .65 * t); }

    /** Hand Me Down: a print left on a door, a lever or a step, for whoever touches it next. */
    static boolean leave(ServerPlayer p, BlockPos pos) {
        LEFT.removeIf(l -> l.owner == p && l.pos.equals(pos));
        while (LEFT.stream().filter(l -> l.owner == p).count() >= 6) LEFT.remove(LEFT.stream().filter(l -> l.owner == p).findFirst().orElseThrow());
        return LEFT.add(new Left(p, p.serverLevel(), pos.immutable(), p.serverLevel().getGameTime() + HAND_ME_DOWN));
    }
    /** Somebody's hand or foot on {@code pos}. */
    static void touched(LivingEntity t, BlockPos pos) {
        if (LEFT.isEmpty() || !(t.level() instanceof ServerLevel level)) return;
        for (Left l : List.copyOf(LEFT)) if (l.level == level && l.pos.closerThan(pos, 1.1) && Places.ages(l.owner, t)) {
            LEFT.remove(l);
            Places.print(l.owner, t, l.pos.getY() < t.getY() ? Place.LEGS : Place.HOLDS, Places.How.QUIET);
            show(l.owner, Piece.ENT_LEAP, Vec3.atCenterOf(l.pos), Casts.centre(t), .8, t);
            say(l.owner, "entropy.heroesevolved.took_it");
        }
    }

    // ---- Dust

    private static void ashfall(ServerPlayer p) {
        Vec3 at = StyleOps.ground(p.serverLevel(), StyleHits.aimed(p, 14, 1.2) instanceof LivingEntity t ? t.position().add(0, 1, 0) : p.position().add(StyleHits.level(p).scale(5)).add(0, 1, 0));
        pose(p, ArmPose.ENT_SHAKE_OUT, 24);
        show(p, Piece.ENT_ASHFALL, at, p.position().add(0, 1.4, 0), ASHFALL_RADIUS, null);
        sound(p, p.position(), SoundEvents.SAND_FALL, 1.4F, .6F);
        FALLS.removeIf(f -> f.owner == p);
        FALLS.add(new Fall(p, p.serverLevel(), at, p.serverLevel().getGameTime()));
    }
    private static boolean fall(Fall f, long now) {
        int age = (int) (now - f.began);
        if (age > 24 && age % 10 == 0) for (LivingEntity t : StyleHits.foes(f.owner, f.at.add(0, 1.5, 0), ASHFALL_RADIUS + .5)) {
            if (t.position().subtract(f.at).horizontalDistance() > ASHFALL_RADIUS || !Places.ages(f.owner, t)) continue;
            Captives.hold(f.owner, t, Captives.How.BLIND, 16);
            if (!Places.any(t) && t.getRandom().nextInt(3) == 0) { Places.print(f.owner, t, Place.HEAD, Places.How.QUIET); show(f.owner, Piece.ENT_SPLASH, t.position().add(0, t.getBbHeight(), 0), t.position().add(0, t.getBbHeight() + 1, 0), .6, t); }
        }
        return age < ASHFALL;
    }

    /** Old Hand: a blow they never saw is caught anyway, once every twelve seconds. */
    static boolean oldHand(ServerPlayer p, DamageSource harm) {
        if (!has(p, "old_hand") || harm.getSourcePosition() == null || Reserve.now(p) < CAUGHT.getOrDefault(p.getUUID(), 0L)) return false;
        Vec3 to = harm.getSourcePosition().subtract(p.position()).multiply(1, 0, 1).normalize();
        if (to.dot(StyleHits.level(p)) > .1) return false;
        CAUGHT.put(p.getUUID(), Reserve.now(p) + OLD_HAND);
        return true;
    }

    static void brittle(LivingEntity t) { BRITTLE.put(t.getUUID(), t.level().getGameTime() + 100); }
    static boolean isBrittle(LivingEntity t) { Long until = BRITTLE.get(t.getUUID()); return until != null && t.level().getGameTime() < until; }
    static void snapped(LivingEntity t) { BRITTLE.remove(t.getUUID()); }

    // ---- Each tick

    static void tick(MinecraftServer server) {
        lift(o -> o.level.getGameTime() > o.until);
        for (Paper o : PAPER) if (o.level.getGameTime() == o.clears) o.clear();
        LEFT.removeIf(l -> l.level.getGameTime() > l.until || l.owner.isRemoved() && !l.owner.isAlive());
        CARRIERS.removeIf(c -> !c.body.isAlive() || c.body.isRemoved() || c.body.level().getGameTime() > c.until || carried(c, c.body.level().getGameTime()));
        SOILS.removeIf(s -> s.level.getGameTime() > s.until);
        for (Soil s : SOILS) soil(s, s.level.getGameTime());
        FALLS.removeIf(f -> !fall(f, f.level.getGameTime()));
        for (Left l : List.copyOf(LEFT)) if (l.level.getGameTime() % 4 == 0)
            for (LivingEntity t : l.level.getEntitiesOfClass(LivingEntity.class, new AABB(l.pos).inflate(.3, .4, .3))) { touched(t, l.pos); break; }
        long now = server.overworld().getGameTime();
        for (ServerPlayer p : List.copyOf(SCRAPPERS.values())) if (now > SCRAPS.getOrDefault(p.getUUID(), 0L)) dropScrap(p);
        if (now % 100 == 0) BRITTLE.values().removeIf(until -> until < now - 200);
    }
    static void dropScrap(ServerPlayer p) { SCRAPS.remove(p.getUUID()); SCRAPPERS.remove(p.getUUID()); flag(p, EntropyService.SCRAP, false); }

    static void forget(ServerPlayer p) {
        lift(o -> o.owner == p); LEFT.removeIf(l -> l.owner == p); CARRIERS.removeIf(c -> c.owner == p); SOILS.removeIf(s -> s.owner == p); FALLS.removeIf(f -> f.owner == p);
        SCRAPS.remove(p.getUUID()); SCRAPPERS.remove(p.getUUID()); CAUGHT.remove(p.getUUID());
    }
    static void clear() { lift(o -> true); LEFT.clear(); CARRIERS.clear(); SOILS.clear(); FALLS.clear(); SCRAPS.clear(); SCRAPPERS.clear(); CAUGHT.clear(); BRITTLE.clear(); }

    static boolean paper(ServerPlayer p) { for (Paper o : PAPER) if (o.owner == p) return true; return false; }
    static boolean carries(Entity e) { for (Carrier c : CARRIERS) if (c.body == e) return true; return false; }
    static boolean left(BlockPos pos) { for (Left l : LEFT) if (l.pos.equals(pos)) return true; return false; }
}
