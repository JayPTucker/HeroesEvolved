package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;

/**
 * High Wire: a double tap of Jump snaps a line from the hand to the block they look at, and they slide along it on both feet.
 * Real metal is better: a line that ends on a rail, a chain or a run of bars carries straight on along it, faster and for
 * nothing. Jump steps off; jump again and the next is thrown from the air, before the last speed is gone.
 */
public final class HighWire {
    /** From this Level walls and ceilings of metal carry them too, not only what they can stand on. */
    static final int WALLS = 6;
    private static final double DRAIN = .15, TIGHTROPE = 100;
    private static final Map<UUID, Wire> WIRES = new HashMap<>();
    /** Blocks gone by wire since they last stood on the ground, and how fast the last one was going. */
    private static final Map<UUID, double[]> RUN = new HashMap<>();

    private static final class Wire {
        final ServerPlayer p;
        final ServerLevel level;
        final List<Vec3> path;
        /** Where the path stops being a thrown line and is real metal: its length up to there. */
        final double metal, length;
        double along, speed;
        int age, stuck;
        Wire(ServerPlayer p, List<Vec3> path, double metal, double speed) {
            this.p = p; this.level = p.serverLevel(); this.path = path; this.metal = metal; this.speed = speed;
            double all = 0;
            for (int i = 1; i < path.size(); i++) all += path.get(i).distanceTo(path.get(i - 1));
            length = all;
        }
        Vec3 at(double d) {
            for (int i = 1; i < path.size(); i++) {
                double step = path.get(i).distanceTo(path.get(i - 1));
                if (d <= step) return step < 1e-6 ? path.get(i) : path.get(i - 1).lerp(path.get(i), d / step);
                d -= step;
            }
            return path.getLast();
        }
    }

    private HighWire() {}

    public static boolean mine(ServerPlayer p) { return NewPowers.wields(p, ModAbilities.ELECTROKINESIS_ID); }
    public static boolean on(ServerPlayer p) { Wire w = WIRES.get(p.getUUID()); return w != null && w.p == p; }
    /** How far along it they are, as a share (the previews and tests ask). */
    public static double along(ServerPlayer p) { Wire w = WIRES.get(p.getUUID()); return w == null ? 0 : w.along / Math.max(1e-6, w.length); }

    /** Jump, on a wire: they step off it. Twice, off one: the next is thrown. */
    public static boolean toggle(ServerPlayer p) {
        if (on(p)) { off(p, true); return true; }
        if (!mine(p) || !PowerRules.canAct(p) || p.isPassenger() || p.isSpectator() || p.isFallFlying() || !ElectroMoves.free(p) || p.isInWaterOrBubble() && !ElectroMoves.has(p, "insulated")) return false;
        return throwLine(p);
    }

    private static boolean throwLine(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        int power = ElectroMoves.level(p);
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        // Already standing on metal and looking along it: no line is needed.
        BlockPos under = Conduction.touching(p);
        List<Vec3> run = under == null ? List.of() : metal(p, level, under, look, power);
        List<Vec3> path = new ArrayList<>();
        path.add(p.position());
        double thrown = 0;
        Vec3 knot = null;
        if (run.size() >= 5) path.addAll(run);
        else {
            BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(wire(power))), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.BLOCK || hit.getLocation().distanceToSqr(eye) < 9) { ElectroMoves.say(p, "electro.heroesevolved.no_wire"); return false; }
            knot = hit.getLocation();
            Vec3 end = stand(p, level, hit);
            path.add(end);
            thrown = end.distanceTo(p.position());
            if (Conduction.conductive(level.getBlockState(hit.getBlockPos()))) {
                List<Vec3> on = metal(p, level, hit.getBlockPos(), look, power);
                if (on.size() >= 3) path.addAll(on);
            }
        }
        double[] was = RUN.computeIfAbsent(p.getUUID(), id -> new double[2]);
        boolean keeps = Techniques.found(p, ModAbilities.ELECTROKINESIS_ID, "tightrope");
        Wire w = new Wire(p, path, thrown, keeps ? Math.max(.2, was[1]) : .2);
        WIRES.put(p.getUUID(), w);
        ElectroMoves.flag(p, ElectroMoves.WIRE, true);
        if (knot != null) {
            ElectroMoves.show(p, Piece.ELECTRO_WIRE, p.position(), path.get(1), 1, p);
            ElectroMoves.show(p, Piece.ELECTRO_PULSE, knot, knot, .6, null);
        }
        for (int i = knot != null ? 2 : 1; i < path.size() && i < 90; i += 2) ElectroGeometry.show(level, Piece.ELECTRO_THREAD, path.get(i - 1).add(0, .1, 0), path.get(i).add(0, .1, 0), .8, null, i / 5);
        ElectroMoves.pose(p, ArmPose.ELECTRO_WIRE, 200);
        ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ARC.get(), .7F, 1.25F);
        ElectroMoves.sound(p, p.position(), SoundEvents.CHAIN_PLACE, .9F, 1.5F);
        StyleMotion.cushion(p, 400);
        p.resetFallDistance();
        return true;
    }

    /** Where the feet are when the line runs out: up on the block's top when that is a step above, or hanging against its face. */
    private static Vec3 stand(ServerPlayer p, ServerLevel level, BlockHitResult hit) {
        Vec3 at = hit.getLocation();
        if (hit.getDirection() == Direction.UP) return at;
        if (hit.getDirection() == Direction.DOWN) return at.subtract(0, p.getBbHeight() + .1, 0);
        for (int up = 1; up <= 2; up++) {
            Vec3 top = Vec3.atBottomCenterOf(hit.getBlockPos().above(up));
            if (SpeedService.safe(p, top)) return top;
        }
        Vec3 out = at.add(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(p.getBbWidth() * .5 + .1));
        return out.subtract(0, p.getBbHeight() * .7, 0);
    }

    /** The way along the metal at {@code from}, the way they look: where the feet go over (or beside, or under) each block of it. */
    private static List<Vec3> metal(ServerPlayer p, ServerLevel level, BlockPos from, Vec3 look, int power) {
        List<Vec3> out = new ArrayList<>();
        Vec3 last = null;
        for (BlockPos at : Riding.farEnd(p, level, from, look)) {
            Vec3 feet = null;
            double best = Double.MAX_VALUE;
            for (Vec3 near : Riding.beside(at)) {
                boolean over = near.y >= at.getY() + .9 || level.getBlockState(at).getCollisionShape(level, at).isEmpty() && near.y == at.getY();
                if (!over && power < WALLS || !SpeedService.safe(p, near)) continue;
                double far = (last == null ? p.position() : last).distanceToSqr(near) + (over ? 0 : .8);
                if (far < best) { best = far; feet = near; }
            }
            // The metal goes in under a wall, or leaves nothing to hold on by: that is the end of the ride.
            if (feet == null || last != null && feet.distanceToSqr(last) > 9) break;
            if (last == null || feet.distanceToSqr(last) > 1e-4) { out.add(feet); last = feet; }
        }
        return out;
    }

    static void off(ServerPlayer p, boolean jumps) {
        Wire w = WIRES.remove(p.getUUID());
        if (w == null) return;
        ElectroMoves.flag(p, ElectroMoves.WIRE, false);
        ElectroMoves.unpose(p);
        double[] run = RUN.computeIfAbsent(p.getUUID(), id -> new double[2]);
        run[1] = w.speed;
        if (!p.isAlive()) return;
        StyleMotion.cushion(p, 80);
        Vec3 v = w.at(Math.min(w.length, w.along + 1)).subtract(w.at(Math.max(0, w.along - .5)));
        v = v.lengthSqr() < 1e-6 ? Vec3.ZERO : v.normalize().scale(w.speed);
        StyleMotion.push(p, jumps ? new Vec3(v.x, Math.max(.46, v.y * .6 + .35), v.z) : v.scale(.6).add(0, .12, 0));
        ElectroMoves.sound(p, p.position(), SoundEvents.CHAIN_BREAK, .6F, 1.7F);
    }

    static void tick(MinecraftServer server) {
        for (Map.Entry<UUID, double[]> run : List.copyOf(RUN.entrySet())) {
            ServerPlayer p = server.getPlayerList().getPlayer(run.getKey());
            if (!WIRES.containsKey(run.getKey()) && (p == null || p.onGround() || p.isInWaterOrBubble())) RUN.remove(run.getKey());
        }
        for (Wire w : List.copyOf(WIRES.values())) {
            ServerPlayer p = w.p;
            if (!p.isAlive() || p.serverLevel() != w.level || !PowerRules.canAct(p) || !mine(p) || p.isPassenger()) { off(p, false); continue; }
            w.age++;
            boolean metal = w.along >= w.metal;
            double top = metal ? RAIL_SPEED : WIRE_SPEED;
            w.speed = w.speed < top ? Math.min(top, w.speed + .09) : Math.max(top, w.speed - .004);
            if (!metal && !OverexertionService.drain(p, DRAIN)) { off(p, false); continue; }
            Vec3 want = w.at(w.along + w.speed), gap = want.subtract(p.position());
            // Caught on something: a nudge up over it, and then it lets go.
            w.stuck = gap.length() > w.speed + 1.6 ? w.stuck + 1 : 0;
            if (w.stuck > 8) { off(p, false); continue; }
            if (w.stuck == 0) w.along += w.speed;
            double most = 1.7;
            StyleMotion.push(p, (gap.length() > most ? gap.normalize().scale(most) : gap).add(0, w.stuck > 2 ? .35 : 0, 0));
            p.resetFallDistance();
            double[] run = RUN.computeIfAbsent(p.getUUID(), id -> new double[2]);
            if (w.age > 3) run[0] += w.speed;
            if (run[0] >= TIGHTROPE) Techniques.find(p, ModAbilities.ELECTROKINESIS_ID, "tightrope");
            if (w.age % 8 == 0) ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_ZAP.get(), .22F, metal ? 1.4F : 1.1F);
            if (w.age % 3 == 0) ElectroMoves.show(p, Piece.ELECTRO_CONTACT, p.position(), p.position().add(0, 1, 0), .35, null, w.age);
            if (w.along >= w.length) off(p, false);
        }
    }

    static void forget(ServerPlayer p) { if (WIRES.remove(p.getUUID()) != null) ElectroMoves.flag(p, ElectroMoves.WIRE, false); RUN.remove(p.getUUID()); }
    static void clear() { WIRES.clear(); RUN.clear(); }
}
