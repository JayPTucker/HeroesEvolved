package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * The tree: Loop the Loop and No-Fly Zone, and what the passives do at the moment somebody is passed, landed on or put down. Barrel
 * Roll, Rescue Rush, Jetstream and Thermal Lance are {@link FlightSkillService}'s; Cutback, Wind Shear and Windbreak have a class each.
 * Warm air is here too: it lifts anyone with the power, tree or no tree.
 */
public final class FlightNodes {
    public static final String RAM_AIR = "flight_1_0", CUTBACK = Cutback.NODE, DEAD_STICK = "flight_dead_stick", WHIPCRACK = "flight_whipcrack", AFTERBURNER = "flight_afterburner",
            TRAMPOLINE = "flight_trampoline", LONG_LANDING = "flight_long_landing", LOOP = "flight_loop_the_loop", HEDGEHOP = "flight_hedgehop", SECOND_WIND = "flight_second_wind",
            NEEDLE = "flight_needles_eye", ECHO = "flight_pressure_front";
    public static final String TAP = "flight_2_0", SHEAR = WindShear.NODE, LANCE = "flight_2_1", BACKWASH = "flight_backwash", TWINS = "flight_twins", KITE = "flight_kite",
            NO_FLY = "flight_no_fly_zone", BLOOM = "flight_sound_barrier";
    public static final String FEATHER = "flight_0_0", RUSH = "flight_0_1", TANDEM = "flight_0_2", TWO_HANDS = "flight_two_hands", TRAPEZE = "flight_trapeze", JETSTREAM = "flight_tailwind",
            WINDBREAK = Windbreak.NODE, WINGS = "flight_borrowed_wings", SAVE = "flight_guardian_angel";
    static final int LINE = 100, SAVES = 20 * 45;

    /** A length of air somebody has just flown through. */
    private record Flown(ServerPlayer p, ServerLevel level, Vec3 from, Vec3 to, double speed, long until) {}
    private static final List<Flown> LINES = new ArrayList<>();
    private static final class Now { Vec3 last; long needle = -1000, scanned = -1000; final Map<UUID, Long> washed = new HashMap<>(); final List<Vec3> warm = new ArrayList<>(); }
    private static final Map<UUID, Now> NOW = new HashMap<>();

    private FlightNodes() {}

    // ---- On a key
    static boolean canUse(ServerPlayer p, String node) { return switch (node) { case LOOP -> !p.onGround() || p.level().noCollision(p, p.getBoundingBox().expandTowards(0, FlightGeometry.LOOP_RADIUS * 2, 0)); default -> true; }; }
    static boolean activate(ServerPlayer p, String node) {
        return switch (node) {
            case LOOP -> { Casts.start(new Loop(p)); yield true; }
            case NO_FLY -> { Casts.start(new PullDown(p)); yield true; }
            default -> false;
        };
    }

    /** Up, over, and back to where they were in a second. Whoever was after them goes by underneath. */
    static final class Loop extends FlightMoves.Body {
        final Vec3 from = p.position(), way = FlightMoves.forward(p);
        Loop(ServerPlayer p) {
            super(p);
            Height.lift(p, FlightGeometry.LOOP_RADIUS * 2 + 2);
            com.jayptucker.heroesevolved.combat.StyleMotion.evade(p, FlightGeometry.LOOP - 4);
            FlightMoves.pose(p, ArmPose.FLIGHT_FLIP, FlightGeometry.LOOP);
            FlightMoves.sound(p, from, ModSounds.FLIGHT_BOOST.get(), .9F, 1.3F);
        }
        @Override protected boolean tick() {
            boolean clear = go(along(from.add(FlightGeometry.loop(way, Math.min(1, age / (double) FlightGeometry.LOOP)))));
            if (age == FlightGeometry.LOOP / 2) for (LivingEntity t : FlightMoves.foes(p, from.add(0, .9, 0), 7)) {
                if (Casts.boss(t)) continue;
                // On they go, past where they thought somebody was.
                Vec3 to = from.add(way.scale(3.5)).subtract(t.position());
                StyleHits.shove(t, FlightMoves.flat(to, p.getYRot()).scale(Math.min(1.1, .25 + to.horizontalDistance() * .16)).add(0, .1, 0));
                t.setYRot((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
                Bursts.flatten(t, 20);
            }
            // Right back to where it began, however far behind their client is.
            return clear && (age < FlightGeometry.LOOP || age < FlightGeometry.LOOP + 8 && p.position().distanceToSqr(from) > 1);
        }
        @Override protected void end() { super.end(); Height.count(p, 60); FlightService.setPlayerVelocity(p, way.scale(.4)); }
    }

    /** The sky, by the hem of it, and down. */
    static final class PullDown extends FlightMoves.Wind {
        PullDown(ServerPlayer p) {
            super(p);
            FlightMoves.pose(p, ArmPose.FLIGHT_CALL, 18);
            FlightMoves.show(p, Piece.FLIGHT_STILL, p.position().add(0, 1, 0), p.position().add(0, 24, 0), FlightGeometry.ZONE * .5, null);
            stands(Piece.FLIGHT_STILL, p.position().add(0, 1, 0), 30);
            FlightMoves.sound(p, p.position(), SoundEvents.BREEZE_INHALE, 1.4F, .6F);
        }
        @Override protected boolean loose() { return false; }
        @Override protected boolean tick() {
            if (age < FlightGeometry.FLY_ZONE) return true;
            Vec3 at = p.position();
            AABB sky = new AABB(at, at).inflate(FlightGeometry.ZONE, 0, FlightGeometry.ZONE).expandTowards(0, 24, 0).move(0, .6, 0);
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, sky, t -> FlightMoves.foe(p, t) && !t.onGround() && t.position().subtract(at).horizontalDistance() < FlightGeometry.ZONE)) {
                if (t instanceof ServerPlayer q) { q.stopFallFlying(); if (Wings.flying(q)) FlightService.grounded(q); }
                double up = t.getY() - at.y;
                if (!Casts.boss(t)) StyleHits.shove(t, new Vec3(0, -2.4, 0));
                FlightMoves.show(p, Piece.FLIGHT_SHOVE, Casts.centre(t), Casts.centre(t).add(0, -4, 0), 1.2, null);
                Casts.start(new SkyhookLift.Thrown(p, t, FlightMoves.damage(p, 4) + Math.min(8, up * .5)));
            }
            for (Projectile shot : level.getEntitiesOfClass(Projectile.class, sky, s -> s.getOwner() != p && !(s.getOwner() instanceof LivingEntity by && FlightSkillService.isFriend(p, by)))) {
                shot.setDeltaMovement(0, -1.5, 0); shot.hurtMarked = true;
            }
            FlightMoves.show(p, Piece.FLIGHT_SHOVE, at.add(0, 14, 0), at.add(0, 1, 0), FlightGeometry.ZONE * .4, null);
            FlightMoves.sound(p, at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 1.8F, .5F);
            com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(level, at, 24, .4F, 8);
            return false;
        }
    }

    // ---- What the rest do
    /** Hit in passing. Pressure Tap: the air behind them hits them again. */
    static void passed(ServerPlayer p, LivingEntity t, double damage) {
        if (!FlightMoves.has(p, TAP)) return;
        Vec3 way = Height.heading(p);
        FlightMoves.after(p, 10, () -> {
            if (!t.isAlive()) return;
            Vec3 at = Casts.centre(t);
            FlightMoves.show(p, Piece.FLIGHT_SHOVE, at.subtract(way.scale(2.5)), at.add(way), 1, null);
            FlightMoves.strike(p, t, damage / 3, way.multiply(1, 0, 1).scale(.6).add(0, .15, 0));
        });
    }
    /** Somebody has been put down. */
    static void putDown(ServerPlayer p) {
        if (!FlightMoves.has(p, SECOND_WIND) || !FlightService.hasActiveSession(p) && p.onGround()) return;
        FlightMoves.after(p, 2, () -> {
            FlightMoves.hop(p, 10, 12);
            Height.atLeast(p, 10);
            FlightMoves.show(p, Piece.FLIGHT_GUST, p.position().add(0, .1, 0), p.position().add(0, 1.1, 0), 2, null);
            FlightMoves.sound(p, p.position(), SoundEvents.BREEZE_JUMP, 1, 1.2F);
        });
    }
    /** Meteor Drop has come down: whatever its evolutions and the capstone make of that. */
    static void landed(ServerPlayer p, Vec3 at, double radius, double blow, double fell) {
        if (FlightMoves.has(p, BLOOM)) FlightMoves.after(p, 10, () -> {
            for (LivingEntity t : FlightMoves.foes(p, at.add(0, .5, 0), radius + 1)) FlightMoves.strike(p, t, blow * .5, FlightMoves.flat(t.position().subtract(at), 0).scale(.7).add(0, .35, 0));
            FlightMoves.show(p, Piece.FLIGHT_BOOM, at.add(0, 1.2, 0), at.add(0, 2.2, 0), radius * .7, null);
            FlightMoves.sound(p, at, ModSounds.SKYBURST_BOOM.get(), 1, .8F);
        });
        if (FlightMoves.has(p, TRAMPOLINE)) {
            double up = Math.clamp(fell * .75 - 3, 2, 24); // It coasts up the last three.
            FlightMoves.after(p, 1, () -> { FlightMoves.hop(p, up, (int) Math.clamp(up, 7, 16)); FlightMoves.pose(p, ArmPose.FLIGHT_CLIMB, 14); FlightMoves.sound(p, at, SoundEvents.BREEZE_JUMP, 1.1F, .9F); });
        }
        if (FlightMoves.has(p, LONG_LANDING)) {
            Vec3 way = FlightMoves.forward(p);
            var struck = new java.util.HashSet<UUID>();
            for (LivingEntity t : FlightMoves.foes(p, at.add(0, .5, 0), radius)) struck.add(t.getUUID());
            FlightMoves.show(p, Piece.FLIGHT_SHOVE, at.add(0, .7, 0), at.add(way.scale(FlightGeometry.LONG)).add(0, .7, 0), 1.8, null);
            Casts.start(new FlightMoves.Wind(p) {
                @Override protected boolean tick() {
                    Vec3 here = at.add(way.scale(2.0 * age));
                    if (!StyleHits.exposed(p, at.add(0, .8, 0), here.add(0, .8, 0))) return false;
                    for (LivingEntity t : FlightMoves.foes(p, here.add(0, .6, 0), 1.8)) if (struck.add(t.getUUID())) FlightMoves.strike(p, t, blow, way.scale(.9).add(0, .35, 0));
                    return age * 2 < FlightGeometry.LONG;
                }
            });
        }
    }
    /** Borrowed Wings: whoever has been carried or thrown can glide a while. */
    static void lendWings(ServerPlayer p, LivingEntity friend) { if (FlightMoves.has(p, WINGS)) Casts.start(new Glide(p, friend, 120, .62)); }
    /** Dead Stick: nothing left in them, and height still under them. */
    static boolean deadStick(ServerPlayer p) {
        if (!FlightMoves.has(p, DEAD_STICK) || p.onGround()) return false;
        FlightMoves.pose(p, ArmPose.FLIGHT_HANG, 200);
        Casts.start(new Glide(p, p, 1200, .9));
        FlightMoves.say(p, "flight.heroesevolved.dead_stick");
        return true;
    }
    static final class Glide extends FlightMoves.Wind {
        final LivingEntity who; final int life; final double pace;
        Glide(ServerPlayer p, LivingEntity who, int life, double pace) { super(p); this.who = who; this.life = life; this.pace = pace; who.removeEffect(MobEffects.SLOW_FALLING); }
        @Override protected boolean tick() {
            if (!who.isAlive() || who.level() != level || age > life || age > 4 && (who.onGround() || who.isInWaterOrBubble()) || who.isPassenger() || who instanceof ServerPlayer q && age > 2 && Wings.flying(q)) return false;
            who.resetFallDistance();
            Vec3 v = who.getDeltaMovement();
            if (v.y > .05) return true;
            Vec3 want = FlightMoves.flat(who.getLookAngle(), who.getYRot()).scale(pace);
            com.jayptucker.heroesevolved.combat.StyleMotion.push(who, new Vec3(v.x + (want.x - v.x) * .2, Math.max(-.2, v.y), v.z + (want.z - v.z) * .2));
            return true;
        }
        @Override protected void end() { if (who instanceof ServerPlayer q) com.jayptucker.heroesevolved.combat.StyleMotion.cushion(q, 40); if (who == p) com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.FLIGHT_HANG); }
    }

    // ---- Each tick
    static void tick(ServerPlayer p) {
        Now n = NOW.computeIfAbsent(p.getUUID(), id -> new Now());
        long now = Reserve.now(p);
        Vec3 at = p.position(), last = n.last == null || n.last.distanceToSqr(at) > 900 ? at : n.last;
        if (!FlightService.hasActiveSession(p) || Height.limp(p)) { n.last = at; return; }
        double speed = Height.speed(p);
        warm(p, n, now);
        if (speed > .8 && !p.onGround()) {
            if (now % 4 == 0 && FlightMoves.has(p, BACKWASH)) backwash(p, n, now);
            if (now - n.needle > 40 && FlightMoves.has(p, NEEDLE) && narrow(p)) {
                n.needle = now;
                Height.atLeast(p, 12);
                FlightMoves.show(p, Piece.FLIGHT_BOOM, FlightMoves.centre(p), FlightMoves.centre(p).add(Height.heading(p)), 1.1, p);
                FlightMoves.sound(p, at, ModSounds.FLIGHT_BOOST.get(), .8F, 1.5F);
            }
        }
        if (now % 4 == 0) {
            if (speed > .7 && !p.onGround() && FlightMoves.has(p, ECHO) && last.distanceTo(at) > .5) {
                LINES.add(new Flown(p, p.serverLevel(), last.add(0, .9, 0), at.add(0, .9, 0), Math.min(1.7, speed), now + (p.level().isThundering() ? LINE * 3 / 2 : LINE)));
                FlightMoves.show(p, Piece.FLIGHT_LINE, last.add(0, .9, 0), at.add(0, .9, 0), 1, null);
                while (LINES.size() > 200) LINES.removeFirst();
            }
            n.last = at;
        } else if (n.last == null) n.last = at;
    }
    private static void backwash(ServerPlayer p, Now n, long now) {
        n.washed.values().removeIf(t -> now - t > 40);
        Vec3 way = Height.heading(p);
        for (LivingEntity t : FlightMoves.foes(p, FlightMoves.centre(p), 2.6)) {
            if (Casts.boss(t) || n.washed.containsKey(t.getUUID())) continue;
            n.washed.put(t.getUUID(), now);
            StyleHits.shove(t, way.multiply(1, 0, 1).scale(1.15).add(0, .28, 0));
            Bursts.flatten(t, 16);
            FlightMoves.show(p, Piece.FLIGHT_SHOVE, Casts.centre(t), Casts.centre(t).add(way.scale(FlightGeometry.BACKWASH)), .8, null);
        }
    }
    /** Walls on both sides of them, and less than two blocks between. */
    private static boolean narrow(ServerPlayer p) {
        Vec3 way = Height.heading(p), mid = FlightMoves.centre(p);
        Vec3[] sides = Math.abs(way.y) > .8 ? new Vec3[]{new Vec3(1, 0, 0), new Vec3(0, 0, 1)} : new Vec3[]{StyleHits.right(FlightMoves.flat(way, p.getYRot())), new Vec3(0, 1, 0)};
        for (Vec3 side : sides) {
            double a = reach(p, mid, side), b = reach(p, mid, side.scale(-1));
            // Up and down, the body's own height is most of the gap already.
            if (a + b < (side.y > .5 ? FlightGeometry.NEEDLE + .3 : FlightGeometry.NEEDLE + .05)) return true;
        }
        return false;
    }
    private static double reach(ServerPlayer p, Vec3 from, Vec3 way) {
        var hit = p.level().clip(new ClipContext(from, from.add(way.scale(3)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        return hit.getType() == HitResult.Type.MISS ? 3 : hit.getLocation().distanceTo(from);
    }

    // ---- Warm air
    private static void warm(ServerPlayer p, Now n, long now) {
        if (now - n.scanned >= 40) {
            n.scanned = now;
            n.warm.clear();
            n.warm.addAll(columns(p.serverLevel(), p.position()));
            for (Vec3 at : n.warm) net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p, new com.jayptucker.heroesevolved.network.SetPiecePayload(Piece.FLIGHT_WARM.ordinal(), at,
                    at.add(0, FlightGeometry.WARM_HEIGHT, 0), (float) FlightGeometry.WARM_RADIUS, -1, p.getRandom().nextInt(), 0));
        }
        if (p.isShiftKeyDown() || FlightMoves.drives(p) || p.onGround() || Height.diving(p)) return;
        for (Vec3 at : n.warm) {
            Vec3 off = p.position().subtract(at);
            if (off.horizontalDistance() > FlightGeometry.WARM_RADIUS + .4 || off.y < -.5 || off.y > FlightGeometry.WARM_HEIGHT) continue;
            Height.warmed(p);
            Vec3 v = p.getDeltaMovement();
            FlightService.setPlayerVelocity(p, new Vec3(v.x, Math.max(v.y, Math.min(.55, v.y + .2)), v.z));
            if (now % 20 == 0) FlightMoves.sound(p, p.position(), SoundEvents.BREEZE_WHIRL, .3F, .7F);
            return;
        }
    }
    /** Where warm air goes up near here: over campfires, fires and lava, and in patches over a desert by day. */
    static List<Vec3> columns(ServerLevel level, Vec3 near) {
        List<Vec3> found = new ArrayList<>();
        BlockPos mid = BlockPos.containing(near), low = new BlockPos(mid.getX() - 10, Math.max(level.getMinBuildHeight(), mid.getY() - 18), mid.getZ() - 10);
        if (level.hasChunksAt(low, mid.offset(10, 2, 10))) for (BlockPos pos : BlockPos.betweenClosed(low, mid.offset(10, 2, 10))) {
            var state = level.getBlockState(pos);
            if (state.isAir()) continue;
            boolean hot = state.getBlock() instanceof BaseFireBlock || state.is(BlockTags.CAMPFIRES) && state.getValue(CampfireBlock.LIT) || state.getFluidState().is(FluidTags.LAVA) && level.getBlockState(pos.above()).isAir();
            if (!hot) continue;
            Vec3 at = Vec3.atBottomCenterOf(pos).add(0, .6, 0);
            if (found.stream().noneMatch(f -> f.subtract(at).horizontalDistance() < 6)) found.add(at);
            if (found.size() >= 6) return found;
        }
        if (level.isDay() && !level.isRaining() && level.canSeeSky(mid)) {
            int cell = 20, cx = Math.floorDiv(mid.getX(), cell), cz = Math.floorDiv(mid.getZ(), cell);
            for (int x = cx - 1; x <= cx + 1; x++) for (int z = cz - 1; z <= cz + 1; z++) {
                long h = x * 341873128712L ^ z * 132897987541L;
                h ^= h >>> 23;
                int px = x * cell + 4 + (int) Math.floorMod(h, 12), pz = z * cell + 4 + (int) Math.floorMod(h >> 7, 12);
                BlockPos at = new BlockPos(px, mid.getY(), pz);
                if (!level.hasChunkAt(at) || !level.getBiome(at).is(net.neoforged.neoforge.common.Tags.Biomes.IS_DESERT)) continue;
                found.add(new Vec3(px + .5, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, px, pz), pz + .5));
            }
        }
        found.sort(Comparator.comparingDouble(v -> v.distanceToSqr(near)));
        return found.size() > 6 ? found.subList(0, 6) : found;
    }

    // ---- Slipstream Echo
    /** Whoever is on a line somebody has flown goes along it. */
    static void tickWorld() {
        LINES.removeIf(f -> f.p.isRemoved() || f.level.getServer().overworld().getGameTime() > f.until);
        for (Flown f : LINES) {
            Vec3 way = f.to.subtract(f.from);
            double length = way.length();
            if (length < .1) continue;
            way = way.scale(1 / length);
            for (LivingEntity t : f.level.getEntitiesOfClass(LivingEntity.class, new AABB(f.from, f.to).inflate(1.4), t -> t != f.p && t.isAlive() && !t.isSpectator() && !t.isPassenger() && (FlightSkillService.isFriend(f.p, t) || FlightMoves.foe(f.p, t)))) {
                Vec3 off = Casts.centre(t).subtract(f.from);
                double along = off.dot(way);
                if (along < -.4 || along > length + .4 || off.subtract(way.scale(along)).length() > 1.5 || Casts.boss(t) || t instanceof ServerPlayer q && q.isShiftKeyDown()) continue;
                t.resetFallDistance();
                Vec3 pull = f.from.add(way.scale(Math.clamp(along, 0, length))).subtract(Casts.centre(t)).scale(.25);
                com.jayptucker.heroesevolved.combat.StyleMotion.push(t, way.scale(f.speed).add(pull));
            }
        }
    }
    static int lines(ServerPlayer p) { return (int) LINES.stream().filter(f -> f.p == p).count(); }

    static void forget(ServerPlayer p) { NOW.remove(p.getUUID()); LINES.removeIf(f -> f.p == p); }
    static void clear() { NOW.clear(); LINES.clear(); }
}
