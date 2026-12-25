package com.jayptucker.heroesevolved.duplication;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * One of them, other than the one they are looking out of: a {@link ShapeDecoy} on its own feet. It never chooses a fight
 * and has no goals. Its hands are its owner's, its hearts a share of theirs ({@link Selves}), and it carries nothing.
 */
public final class One {
    /** What it has been told: nothing (it walks with them, and spreads out round whoever they fight), or one thing. */
    public enum Job {
        FOLLOW, FOE, FRIEND, HOLD, SPOT, SIT,
        /** Folded arms, waiting to open (Scatter). */
        FOLDED,
        /** On its way to a chest, or walking at somebody until the key is let go. */
        ERRAND, WALK,
        /** It goes on with what they were doing (Mind Elsewhere). */
        CARRY_ON;
        /** One that has been posted stops copying their hands, or it would let go of the lever because they swung a sword. */
        public boolean copies() { return this == FOLLOW || this == FOE; }
        public boolean stays() { return this == HOLD || this == SPOT || this == SIT || this == FOLDED; }
    }

    public final ServerPlayer p;
    public final ShapeDecoy body;
    public double hearts;
    public Job job = Job.FOLLOW;
    public LivingEntity mark;
    public Vec3 post;
    public BlockPos block;
    /** What it has taken since it stepped out (Fold In gives it back), and who it has seen. */
    double took;
    final Set<UUID> saw = new HashSet<>();
    final long born;
    long until = Long.MAX_VALUE, struckAt = -1000, hitBackAt = -1000;
    LivingEntity struckBy;
    int stuck;
    private Path path;
    private long pathAt = -1000;
    /** Where it is being thrown to by a move, which owns its feet until then. */
    private Vec3 from, to;
    private double lift;
    private int age, ticks;
    private boolean stepping;

    One(ServerPlayer p, ShapeDecoy body, double hearts) { this.p = p; this.body = body; this.hearts = hearts; born = now(); post = body.position(); }

    long now() { return p.getServer().overworld().getGameTime(); }
    public Vec3 at() { return body.position(); }
    public Vec3 centre() { return body.position().add(0, 1, 0); }
    public boolean here() { return body.isAlive() && !body.isRemoved() && body.level() == p.level(); }
    /** Whether it has finished opening out. */
    public boolean open() { return now() - born >= DupGeometry.SPLIT; }
    /** Whether its hands are theirs right now. */
    public boolean copies() { return job.copies() && open() && here() && to == null; }

    void told(Job job, LivingEntity mark, Vec3 post) {
        this.job = job; this.mark = mark; if (post != null) this.post = post;
        block = null; until = Long.MAX_VALUE; path = null; stuck = 0;
    }

    // ---- Its hands

    void pose(ArmPose pose, int ticks) {
        if (body.isRemoved()) return;
        PacketDistributor.sendToPlayersTrackingEntity(body, new ArmPosePayload(body.getId(), pose, ticks));
    }
    void swing() { body.swing(InteractionHand.MAIN_HAND, true); }
    /** Beside a Mirage's lie ({@code mirage/MirageReactions}): a shoulder against a wall that isn't there, or a hand behind a wolf's ears. */
    public void leans(Vec3 on, boolean wall) {
        if (!job.stays() && body.getDeltaMovement().horizontalDistanceSqr() > .01) return;
        if (wall) pose(ArmPose.DUP_WALL, 8);
        else if (body.tickCount % 15 < 5) { face(on); pose(ArmPose.DUP_LEAVE, 16); }
    }

    // ---- Its feet

    /** A move carries it from here to {@code spot} in {@code ticks}, over an arch {@code lift} high; it stands there after. */
    void carry(Vec3 spot, int ticks, double lift) { from = at(); to = spot; this.ticks = Math.max(1, ticks); this.lift = lift; age = 0; }
    boolean carried() { return to != null; }
    void put(Vec3 at) { body.setPos(at.x, at.y, at.z); to = null; path = null; }
    void face(Vec3 at) {
        Vec3 way = at.subtract(at());
        if (way.horizontalDistanceSqr() > 1e-3) body.face(DupGeometry.yaw(way));
    }

    /** One tick of its feet toward {@code goal}; true once it is there. */
    boolean walk(Vec3 goal, double pace, double near) {
        Vec3 to = goal.subtract(at());
        double far = to.horizontalDistance();
        if (far <= near && Math.abs(to.y) < 2.5) { stuck = 0; body.runToward(Vec3.ZERO); return true; }
        if ((far > 5 || stuck > 3) && now() - pathAt >= 10) {
            pathAt = now();
            body.setOnGround(true);
            path = body.getNavigation().createPath(BlockPos.containing(goal.x, goal.y + .1, goal.z), 0);
        }
        Vec3 aim = goal;
        if (path != null) {
            while (!path.isDone() && flat(path.getNextEntityPos(body)) < .6) path.advance();
            if (path.isDone()) path = null; else if (far > 2) aim = path.getNextEntityPos(body);
        }
        Vec3 way = aim.subtract(at()).multiply(1, 0, 1);
        if (way.lengthSqr() < 1e-4) way = to.multiply(1, 0, 1);
        double step = Math.min(pace, way.length());
        Vec3 was = at();
        body.runToward(way.normalize().scale(step));
        if (at().subtract(was).horizontalDistance() < step * .3) { stuck++; if (stuck > 3) door(); } else stuck = Math.max(0, stuck - 1);
        return false;
    }
    private double flat(Vec3 other) { return other.subtract(at()).horizontalDistance(); }
    /** A shut wooden door in its way is one it can open. */
    private void door() {
        for (BlockPos near : BlockPos.betweenClosed(body.blockPosition().offset(-1, 0, -1), body.blockPosition().offset(1, 1, 1))) {
            BlockState state = body.level().getBlockState(near);
            if (state.getBlock() instanceof DoorBlock door && DoorBlock.isWoodenDoor(state) && !door.isOpen(state)) { door.setOpen(body, body.level(), state, near.immutable(), true); return; }
        }
    }

    /** Each tick, whatever its job: a move's own carrying first. True if one had it. */
    boolean carrying() {
        if (to == null) return false;
        age++;
        double t = DupGeometry.ease(age / (double) ticks);
        Vec3 next = from.lerp(to, t).add(0, lift * 4 * t * (1 - t), 0);
        // Never into a wall: it stops against it, as anybody's feet do.
        Vec3 step = next.subtract(at());
        Vec3 got = SpeedService.swept(body, step);
        body.setPos(got.x, got.y, got.z);
        if (step.horizontalDistanceSqr() > 1e-3) body.face(DupGeometry.yaw(step));
        if (age >= ticks) { to = null; path = null; body.runToward(Vec3.ZERO); }
        return true;
    }

    /** Whether it can get at {@code t} from where it stands, with nothing solid between. */
    boolean reaches(LivingEntity t, double reach) {
        if (!here() || t.level() != body.level()) return false;
        double gap = Math.max(0, t.position().subtract(at()).horizontalDistance() - t.getBbWidth() * .5);
        return gap <= reach && Math.abs(t.getBoundingBox().getCenter().y - at().y - 1) < reach + t.getBbHeight() * .5 && StyleHits.exposed(p, body.getEyePosition(), t.getBoundingBox().getCenter());
    }

    ServerLevel level() { return (ServerLevel) body.level(); }
}
