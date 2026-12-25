package com.jayptucker.heroesevolved.mirage;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;

/**
 * Don't Look Down: the ground goes on past its edge, for whoever is walking on it and doesn't check. One body's way over
 * nothing: a level stretch a cell at a time, a half step up for each cell walked with the look lifted, gone the moment
 * they look down for longer than a glance, and there again if they look up while they still remember it. How far they had
 * fallen by then still counts: this never touches a fall. Run by the client whose legs they are
 * ({@code client/ClientAirWalk}); the server only sees somebody standing on nothing, and charges for it ({@link AirWalk}).
 */
public final class AirPath {
    /** Something to stand on, and when it was last stood on. */
    public static final class Tile { public final int x, z; public final double y; public long at; public boolean walked; Tile(int x, int z, double y, long at) { this.x = x; this.z = z; this.y = y; this.at = at; } }
    /** An ordinary step or two down is only a step down. */
    static final double DROP = 2.6;

    private final Map<Long, Tile> tiles = new HashMap<>();
    /** Where the real ground was left, and how high it was. */
    private Vec3 edge;
    private double feet;
    private int down;
    private boolean ready, on, fell;

    public boolean on() { return on; }
    /** They have looked down, and it isn't there. */
    public boolean fallen() { return fell; }
    public Iterable<Tile> tiles() { return tiles.values(); }
    public double feet() { return feet; }
    public void clear() { tiles.clear(); edge = null; ready = on = fell = false; down = 0; }

    private static long key(int x, int z) { return (long) x << 32 | z & 0xFFFFFFFFL; }

    /** Whether the world itself is under these feet, within {@code deep}. */
    static boolean ground(Player p, double dx, double dz, double deep) {
        AABB box = p.getBoundingBox();
        return !p.level().noBlockCollision(p, new AABB(box.minX + dx, box.minY - deep, box.minZ + dz, box.maxX + dx, box.minY - 1e-3, box.maxZ + dz));
    }

    /**
     * One tick, after the body has moved. {@code may}: whether they are a Mirage who could walk on air now; {@code level}:
     * at what Level; {@code stop}: they can't keep it up any longer.
     */
    public void tick(Player p, boolean may, int level, boolean stop) {
        long now = p.level().getGameTime();
        tiles.values().removeIf(t -> now - t.at > FOOTSTEPS || now < t.at);
        down = p.getXRot() > DOWN ? down + 1 : 0;
        boolean real = p.onGround() && ground(p, 0, 0, .12);
        if (!may || p.getAbilities().flying || p.isInWaterOrBubble() || p.isInLava() || p.isPassenger() || p.isFallFlying() || p.onClimbable() || p.isSpectator()) { if (on || edge != null) clear(); return; }
        if (real) {
            // Home: whatever they had, they are on the ground now.
            edge = p.position(); feet = p.getY(); on = false; fell = false; ready = true;
            tiles.values().removeIf(t -> !t.walked);
            return;
        }
        if (edge == null) { ready = false; return; }
        boolean looks = down > GRACE || p.isShiftKeyDown() || stop;
        if (looks || flat(edge, p.position()) > goesOn(level) + .5) {
            if (on || ready) { fell = on || fell; on = false; ready = false; tiles.values().removeIf(t -> !t.walked); }
            if (stop) edge = null;
            return;
        }
        if (!ready) {
            // They looked up again: it catches them where they are now, however far that is down.
            if (!fell || down > 0 || p.getY() > feet) return;
            ready = true; tiles.clear(); feet = Math.floor(p.getY() * 2) / 2;
            if (feet > p.getY()) feet -= .5;
        }
        // A long way under what they stood on, they have simply fallen.
        if (p.getY() < feet - .8 && !fell) { edge = null; ready = false; on = false; return; }
        if (p.onGround()) {
            on = true; fell = false; feet = p.getY();
            Tile t = tiles.get(key(Mth.floor(p.getX()), Mth.floor(p.getZ())));
            if (t != null) { t.walked = true; t.at = now; }
            AABB box = p.getBoundingBox();
            for (Tile other : tiles.values()) if (box.intersects(other.x, box.minY - 1, other.z, other.x + 1, box.maxY, other.z + 1)) other.at = now;
        }
    }

    /** What there is under them for this move: asked while they move, so the next cell is there before their foot is. */
    public void solids(Player p, Vec3 move, Consumer<AABB> out) {
        if (!ready || edge == null || p.getY() < feet - .7) return;
        Level level = p.level();
        AABB box = p.getBoundingBox(), to = box.expandTowards(move.x, 0, move.z).inflate(.02, 0, .02);
        long now = level.getGameTime();
        if (!on && ground(p, move.x, move.z, DROP)) return;
        boolean climbs = p.getXRot() < -18 && on && move.horizontalDistanceSqr() > 1e-4;
        Vec3 look = p.getLookAngle().multiply(1, 0, 1).normalize();
        int hereX = Mth.floor(p.getX()), hereZ = Mth.floor(p.getZ());
        for (int x = Mth.floor(to.minX); x <= Mth.floor(to.maxX - 1e-6); x++) for (int z = Mth.floor(to.minZ); z <= Mth.floor(to.maxZ - 1e-6); z++) {
            Tile t = tiles.get(key(x, z));
            if (t == null || Math.abs(t.y - feet) > 1.6) {
                // Real ground a little way down is somewhere to step to.
                if (!level.noBlockCollision(p, new AABB(x + .1, feet - DROP, z + .1, x + .9, feet - .01, z + .9))) continue;
                double ahead = (x + .5 - p.getX()) * look.x + (z + .5 - p.getZ()) * look.z;
                boolean up = climbs && level(p) && ahead > .3 && (x != hereX || z != hereZ);
                t = new Tile(x, z, feet + (up ? .5 : 0), now);
                tiles.put(key(x, z), t);
            }
            if (p.getY() >= t.y - .62) out.accept(new AABB(x, t.y - .1, z, x + 1, t.y, z + 1));
        }
    }
    /** Whether stairs are open to them; set by whoever runs this. */
    public boolean stairs;
    private boolean level(Player p) { return stairs; }
}
