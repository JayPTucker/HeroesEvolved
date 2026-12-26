package com.jayptucker.heroesevolved.town;

import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * A street as a scene along it needs to know it, on the server and on every screen alike: where it begins, which way it runs, how high
 * its road is and where its lamps hang. {@code down} is how far along it something is and {@code right} how far to the right of its
 * middle, for somebody looking down it.
 *
 * @param origin the middle of its road where it begins (its height is not used)
 * @param from   how far down it the first of {@code heights} is, and those are the road's at each block from there, in half blocks
 * @param lamps  the cells its lamps' lights hang in, from the beginning to the end of it
 */
public record StreetView(BlockPos origin, Direction along, int from, List<Integer> heights, List<BlockPos> lamps) {
    public static final StreamCodec<ByteBuf, StreetView> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, StreetView::origin, Direction.STREAM_CODEC, StreetView::along, ByteBufCodecs.VAR_INT, StreetView::from,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(512)), StreetView::heights, BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(64)), StreetView::lamps, StreetView::new);

    public Vec3 way() { return Vec3.atLowerCornerOf(along.getNormal()); }
    public Vec3 side() { return Vec3.atLowerCornerOf(along.getClockWise().getNormal()); }
    /** How far down it its last lamp is. */
    public double end() { return from + heights.size() - 1; }

    /** How high the road is there, evenly between one block of it and the next. */
    public double high(double down) {
        int a = (int) Math.floor(down);
        return (half(a) + (half(a + 1) - half(a)) * (down - a)) / 2;
    }
    private int half(int down) { return heights.get(Math.clamp(down - from, 0, heights.size() - 1)); }

    /** A place on its road, {@code up} blocks over it. */
    public Vec3 at(double down, double right, double up) {
        Vec3 on = Vec3.atBottomCenterOf(origin).add(way().scale(down)).add(side().scale(right));
        return new Vec3(on.x, high(down) + up, on.z);
    }
    /** How far down it, and how far to the right of its middle, {@code at} is. */
    public double down(Vec3 at) { Vec3 way = way(), from = at.subtract(Vec3.atBottomCenterOf(origin)); return from.x * way.x + from.z * way.z; }
    public double right(Vec3 at) { Vec3 side = side(), from = at.subtract(Vec3.atBottomCenterOf(origin)); return from.x * side.x + from.z * side.z; }
}
