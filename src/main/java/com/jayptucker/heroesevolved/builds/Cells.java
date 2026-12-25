package com.jayptucker.heroesevolved.builds;

import java.util.Arrays;

/**
 * A box of small numbers of any size, kept by the 16-block cube: a cube of nothing takes no room and one that is all alike
 * takes next to none, so a build as wide as a city costs what is in it and not what its box could hold. A cell's index is
 * {@code (x * sz + z) * sy + y}: one higher up is the next one.
 */
public final class Cells {
    @FunctionalInterface public interface Each { void at(int x, int y, int z, int value); }

    public final int sx, sy, sz;
    private final int cy, cz;
    /** Null: all 0. One long: all that. Otherwise 4096, x then z then y. */
    private final short[][] cubes;

    public Cells(int sx, int sy, int sz) {
        if (!fits(sx, sy, sz)) throw new IllegalArgumentException("No box of cells is " + sx + " by " + sy + " by " + sz);
        this.sx = sx; this.sy = sy; this.sz = sz;
        cy = sy + 15 >> 4; cz = sz + 15 >> 4;
        cubes = new short[(sx + 15 >> 4) * cz * cy][];
    }

    /** Whether a box can be counted at all: a cell's index is an int (some 2,300 blocks a side at the world's full height). */
    public static boolean fits(long sx, long sy, long sz) { return sx > 0 && sy > 0 && sz > 0 && sx <= 1 << 20 && sy <= 1 << 12 && sz <= 1 << 20 && sx * sy * sz <= Integer.MAX_VALUE - 64; }

    public int size() { return sx * sy * sz; }
    public int index(int x, int y, int z) { return (x * sz + z) * sy + y; }
    public int x(int i) { return i / sy / sz; }
    public int y(int i) { return i % sy; }
    public int z(int i) { return i / sy % sz; }
    public boolean in(int x, int y, int z) { return x >= 0 && y >= 0 && z >= 0 && x < sx && y < sy && z < sz; }

    private int cube(int x, int y, int z) { return ((x >> 4) * cz + (z >> 4)) * cy + (y >> 4); }

    public int get(int x, int y, int z) {
        short[] cube = cubes[cube(x, y, z)];
        return cube == null ? 0 : (cube.length == 1 ? cube[0] : cube[(x & 15) << 8 | (z & 15) << 4 | y & 15]) & 0xFFFF;
    }

    public int get(int i) { int column = i / sy; return get(column / sz, i - column * sy, column % sz); }

    /** 0 outside it. */
    public int or0(int x, int y, int z) { return in(x, y, z) ? get(x, y, z) : 0; }

    public void set(int x, int y, int z, int value) {
        int c = cube(x, y, z);
        short[] cube = cubes[c];
        if (cube == null) { if (value == 0) return; cube = cubes[c] = new short[4096]; }
        else if (cube.length == 1) {
            if ((cube[0] & 0xFFFF) == value) return;
            short all = cube[0];
            Arrays.fill(cube = cubes[c] = new short[4096], all);
        }
        cube[(x & 15) << 8 | (z & 15) << 4 | y & 15] = (short) value;
    }

    /** {@code n} cells from index {@code i} on. */
    void fill(int i, int n, int value) {
        if (value == 0) return;
        for (int end = i + n; i < end; i++) { int column = i / sy; set(column / sz, i - column * sy, column % sz, value); }
    }

    /** Everything that isn't 0, a cube at a time. */
    public void each(Each each) {
        for (int c = 0; c < cubes.length; c++) {
            short[] cube = cubes[c];
            if (cube == null) continue;
            int x0 = c / cy / cz << 4, y0 = c % cy << 4, z0 = c / cy % cz << 4, x1 = Math.min(16, sx - x0), y1 = Math.min(16, sy - y0), z1 = Math.min(16, sz - z0);
            for (int x = 0; x < x1; x++) for (int z = 0; z < z1; z++) for (int y = 0; y < y1; y++) {
                int value = (cube.length == 1 ? cube[0] : cube[x << 8 | z << 4 | y]) & 0xFFFF;
                if (value != 0) each.at(x0 + x, y0 + y, z0 + z, value);
            }
        }
    }

    /** Cubes that are all alike are kept as one. */
    Cells pack() {
        for (int c = 0; c < cubes.length; c++) {
            short[] cube = cubes[c];
            if (cube == null || cube.length == 1) continue;
            boolean alike = true;
            for (int k = 1; k < 4096 && alike; k++) alike = cube[k] == cube[0];
            if (alike) cubes[c] = cube[0] == 0 ? null : new short[]{cube[0]};
        }
        return this;
    }

    /** About how many bytes it takes. */
    public long bytes() { long n = cubes.length * 4L; for (short[] cube : cubes) if (cube != null) n += 16 + 2L * cube.length; return n; }
}
