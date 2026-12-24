package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientTimeFlow;
import com.jayptucker.heroesevolved.network.TimeFlowPayload.Field;
import com.jayptucker.heroesevolved.time.TimeFlow;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.TimeShapes.*;
import static net.minecraft.util.Mth.*;

/**
 * The ground time has been slowed or stopped on. A field is one great clock laid on the land: its edge is the rim, a line of light that rises
 * and falls with the ground, and the hours and minutes stand up out of it as short posts, so whoever walks up sees the exact place where
 * time changes before they cross it. Slowed, it is gold and the posts sway, one after another, like something under water; stopped, it is
 * violet and not one of them moves. Inside, whatever was in the air is still in it, falling like sand or not at all.
 *
 * <p>Live from {@link ClientTimeFlow}'s picture, which reaches everyone; {@code TIME_PULSE} only puts a clock where the field began.
 */
final class TimeFieldArt {
    /** How far from the camera the edge is drawn, and how near its posts stand up. */
    private static final double SIGHT = 192, POSTS = 56;
    /** How high the line sits (above short grass and snow), and how tall an hour stands. */
    private static final double LIFT = .16;
    private static final float HOURS = 1.15F, MINUTES = .5F;
    /** How wide it is close by, and how much wider for every block away, or it would thin to nothing before the far side. */
    private static final float WIDE = .085F, PER_BLOCK = .0026F;

    /** One field's rim on the ground: a point every so often, NaN where there is no ground to see. */
    private static final class Rim { Vec3[] at; long made, seen; float radius; }
    private static final Map<Long, Rim> RIMS = new HashMap<>();

    private TimeFieldArt() {}

    static boolean live() { return ClientTimeFlow.everywhere() || !ClientTimeFlow.fields().isEmpty(); }

    static void drawLive(Canvas c) {
        if (c.solid() || c.level == null) return;
        if (ClientTimeFlow.everywhere()) { air(c, c.camera(), null, true); return; }
        boolean dusty = false;
        for (Field field : ClientTimeFlow.fields()) {
            // Held light has no edge of its own: its red ends where it ends (RedshiftView).
            if (field.kind() == TimeFlow.LIGHT || !field.dimension().equals(c.level.dimension().location())) continue;
            boolean stopped = field.interval() <= 0;
            rim(c, field, stopped);
            if (!dusty && TimeFlow.within(field.center(), field.radius() + 6, c.cx, c.cz)) { air(c, c.camera(), field, stopped); dusty = true; }
        }
        if (c.glow()) { long now = c.level.getGameTime(); RIMS.values().removeIf(r -> now - r.seen > 40 || now < r.seen); }
    }

    private static Rim of(Canvas c, Field field) {
        long now = c.level.getGameTime(), key = field.owner() * 31L + Double.hashCode(field.center().x) * 17L + Double.hashCode(field.center().z);
        Rim rim = RIMS.computeIfAbsent(key, k -> new Rim());
        rim.seen = now;
        if (rim.at != null && now - rim.made < 12 && now >= rim.made && Math.abs(rim.radius - field.radius()) < .01F) return rim;
        // A post every six degrees, and as many points between them as the land needs.
        int per = Mth.clamp((int) Math.ceil(field.radius() * TWO_PI / 60 / 1.1), 1, 12), n = 60 * per;
        rim.at = new Vec3[n]; rim.made = now; rim.radius = field.radius();
        for (int i = 0; i < n; i++) {
            double g = i * Math.PI * 2 / n, x = field.center().x + Math.cos(g) * field.radius(), z = field.center().z + Math.sin(g) * field.radius();
            int bx = Mth.floor(x), bz = Mth.floor(z);
            rim.at[i] = (x - c.cx) * (x - c.cx) + (z - c.cz) * (z - c.cz) > SIGHT * SIGHT || !c.level.hasChunk(bx >> 4, bz >> 4) ? null : new Vec3(x, ground(c.level, field, bx, bz) + LIFT, z);
        }
        return rim;
    }

    /** The land under a column: the block somebody would stand on there, from the middle of the field if that is under a roof. */
    private static double ground(ClientLevel level, Field field, int x, int z) {
        int top = surface(level, x, z), from = Mth.floor(field.center().y) + 4;
        if (top <= from + 6) return top;
        // Indoors or in a cave: the floor nearest the one it began on, never the roof over it.
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, from, z);
        for (int i = 0; i < 14; i++, at.move(0, -1, 0)) if (level.getBlockState(at).blocksMotion() && !level.getBlockState(at.above()).blocksMotion()) return at.getY() + 1;
        return field.center().y;
    }

    /**
     * The top of the ground at a column, as the client sees it: the first block down from the {@code MOTION_BLOCKING}
     * heightmap that blocks motion and isn't leaves, or holds a fluid. Clients are sent only {@code WORLD_SURFACE} and
     * {@code MOTION_BLOCKING}; asking for {@code MOTION_BLOCKING_NO_LEAVES} on the client put the edge far below the land.
     */
    static int surface(ClientLevel level, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z);
        int floor = Math.max(level.getMinBuildHeight(), at.getY() - 40);
        while (at.getY() > floor) {
            BlockState state = level.getBlockState(at);
            if (!state.getFluidState().isEmpty() || state.blocksMotion() && !state.is(BlockTags.LEAVES)) break;
            at.move(0, -1, 0);
        }
        return at.getY() + 1;
    }

    private static void rim(Canvas c, Field field, boolean stopped) {
        Vec3[] at = of(c, field).at;
        int n = at.length, per = n / 60;
        float run = stopped ? 0 : (float) (c.now() % 24000), day = day(c);
        boolean hot = !stopped;
        for (int i = 0; i < n; i++) {
            Vec3 a = at[i], b = at[(i + 1) % n];
            if (a == null) continue;
            float far = (float) Math.sqrt(a.distanceToSqr(c.camera())), wide = WIDE + PER_BLOCK * far, near = clear(c, a, .5F, 2);
            // It breaks at a cliff rather than cut through the rock.
            if (b != null && Math.abs(a.y - b.y) < 2.6) {
                if (c.soft()) c.line(a, b, wide * 2.1F, hot ? BRONZE : DUSK, unit(.5F * day * near), unit(.5F * day * near));
                else {
                    c.line(a, b, wide * 3, hot ? AMBER : DEEP, .4F * near, .4F * near);
                    c.line(a, b, wide, hot ? GOLD : VIOLET, .9F * near, .9F * near);
                    c.line(a, b, wide * .3F, hot ? PALE : ICE, near, near);
                }
            }
            if (i % per != 0 || far > POSTS) continue;
            int post = i / per;
            boolean hour = post % 5 == 0;
            if (!hour && minimal()) continue;
            float g = i * TWO_PI / n, up = (hour ? HOURS : MINUTES) * smooth((float) POSTS, (float) POSTS * .6F, far), sway = stopped ? 0 : .16F * sin(run * .055F + post * .52F);
            Vec3 top = a.add(-sin(g) * sway * up, up, cos(g) * sway * up);
            seam(c, a, top, hour ? .055F : .034F, hot, near);
            // A thin skin of it between one and the next, so the edge is a wall and not a fence.
            Vec3 next = at[(i + per) % n];
            if (next == null || Math.abs(next.y - a.y) > 2.6) continue;
            float skin = (c.soft() ? .3F * day : .16F) * near * smooth((float) POSTS * .7F, 8, far);
            Vec3 lift = new Vec3(0, MINUTES, 0);
            if (skin > .01F) quad(c, a, a.add(lift), next.add(lift), next, c.soft() ? (hot ? BRONZE : DUSK) : hot ? AMBER : DEEP, skin, 0, 0, skin);
        }
    }

    /** What was in the air: one speck to a cube of it, the same one every time you look there. */
    private static void air(Canvas c, Vec3 eye, Field field, boolean stopped) {
        if (!c.glow()) return;
        int reach = minimal() ? 2 : 4;
        double cell = 2.4;
        int cx = Mth.floor(eye.x / cell), cy = Mth.floor(eye.y / cell), cz = Mth.floor(eye.z / cell);
        float run = stopped ? 0 : (float) (c.now() % 24000);
        for (int x = cx - reach; x <= cx + reach; x++) for (int y = cy - 2; y <= cy + 2; y++) for (int z = cz - reach; z <= cz + reach; z++) {
            int seed = x * 73856093 ^ y * 19349663 ^ z * 83492791;
            if (hash(seed, 0) > .55F) continue;
            double fall = stopped ? 0 : run * (.006 + .008 * hash(seed, 4)) / cell;
            Vec3 at = new Vec3((x + hash(seed, 1)) * cell, (y + 1 - Mth.frac(hash(seed, 2) + fall)) * cell, (z + hash(seed, 3)) * cell);
            if (field != null && !TimeFlow.within(field.center(), field.radius(), at.x, at.z)) continue;
            float f = clear(c, at, 1, 3) * (1 - smooth((float) (cell * reach * .6), (float) (cell * reach), (float) at.distanceTo(eye)));
            if (!stopped) f *= sin(PI * (float) Mth.frac(hash(seed, 2) + fall));
            if (f > .02F) c.glow(at, .05F + .05F * hash(seed, 5), stopped ? speck(c) : GOLD, .75F * f);
        }
    }
}
