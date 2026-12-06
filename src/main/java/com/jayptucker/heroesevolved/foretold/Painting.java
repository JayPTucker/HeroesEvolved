package com.jayptucker.heroesevolved.foretold;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * One of Isaac's paintings ({@link Foretold}): a locked map canvas painted with the real view from where it was found,
 * looking toward where it will happen. The land is the world's own (each column's height and its blocks' map colours, cast
 * out in a fan like a painter's eye, farther ground darker), so standing where it was found and looking the same way, the
 * hills match. Over the land, what is coming: a great meteor's streak, someone running with men in suits behind them, or
 * smoke over a village. The sky is the time it will happen (night with that night's moon, a dusk, a morning).
 */
public final class Painting {
    /** On the item: the prophecy's id (string), and what the tooltip reads. */
    public static final String TAG = "heroes_foretold";
    static final int SIZE = 128, HORIZON = 56;
    static final float FOV = (float) Math.toRadians(74);
    static final double FAR = 240;

    private Painting() {}

    /** The painting of {@code p}, found at {@code p.found()}: a locked map in the world, as an item. */
    static ItemStack make(ServerLevel level, Foretold.Prophecy p, String what) {
        ItemStack blank = MapItem.create(level, 0, 0, (byte) 0, false, false);
        MapId id = blank.get(DataComponents.MAP_ID);
        MapItemSavedData data = level.getMapData(id);
        if (data == null) return ItemStack.EMPTY;
        level.setMapData(id, data.locked());
        MapItemSavedData map = level.getMapData(id);
        byte[] px = render(level, p);
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) map.setColor(x, y, px[x + y * SIZE]);
        ItemStack stack = new ItemStack(Items.FILLED_MAP);
        stack.set(DataComponents.MAP_ID, id);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("An Unfinished Canvas").withStyle(ChatFormatting.GOLD));
        CompoundTag tag = new CompoundTag();
        tag.putString("id", p.id().toString());
        tag.putString("kind", p.kind().name());
        tag.putLong("day", p.day());
        tag.putInt("from", p.from());
        tag.putInt("to", p.to());
        tag.putString("what", what);
        CompoundTag root = new CompoundTag();
        root.put(TAG, tag);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        String dir = com.jayptucker.heroesevolved.company.Camp.direction(Vec3.atCenterOf(p.found()), Vec3.atCenterOf(p.at()));
        stack.set(DataComponents.LORE, new ItemLore(List.of(
                Component.literal("Signed I.M. The paint is still tacky.").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC),
                Component.literal("Painted looking " + dir + " from where it was found (" + p.found().getX() + ", " + p.found().getZ() + ").")
                        .withStyle(ChatFormatting.GRAY))));
        return stack;
    }

    /** The prophecy's id on a painting, or null if {@code stack} isn't one. */
    public static String id(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (!stack.is(Items.FILLED_MAP) || data == null) return null;
        CompoundTag t = data.copyTag();
        return t.contains(TAG) ? t.getCompound(TAG).getString("id") : null;
    }

    // ------------------------------------------------------------------
    // Painting it
    // ------------------------------------------------------------------

    /** The canvas's 128 by 128 map colours. */
    static byte[] render(ServerLevel level, Foretold.Prophecy p) {
        byte[] px = new byte[SIZE * SIZE];
        Vec3 found = Vec3.atBottomCenterOf(p.found());
        Vec3 target = Vec3.atBottomCenterOf(p.at());
        Land land = new Land(level);
        double eyeY = Math.max(found.y, land.height(p.found().getX(), p.found().getZ())) + 4;
        double look = Math.atan2(target.z - found.z, target.x - found.x);
        double focal = (SIZE / 2.0) / Math.tan(FOV / 2);
        Sky sky = Sky.of(p.kind());
        int[] top = new int[SIZE];
        for (int x = 0; x < SIZE; x++) {
            double a = look + (x - 63.5) / SIZE * FOV, cos = Math.cos(a), sin = Math.sin(a), straight = Math.cos(a - look);
            int floor = SIZE;
            double lastH = Double.NaN;
            for (double d = 3; d < FAR; d += 0.35 + d * 0.012) {
                int wx = Mth.floor(found.x + cos * d), wz = Mth.floor(found.z + sin * d);
                double h = land.height(wx, wz);
                int sy = (int) Math.floor(HORIZON + (eyeY - h) * focal / (d * straight));
                if (sy < floor) {
                    MapColor color = land.color(wx, wz);
                    int tier = tier(d, sky) + (Double.isNaN(lastH) ? 0 : h > lastH + .5 ? 1 : h < lastH - .5 ? -1 : 0);
                    for (int y = Math.max(0, sy); y < floor; y++) {
                        // Far ground fades into the haze of the sky behind it.
                        boolean haze = d > FAR * .7 && hash(x, y, 3) < (d - FAR * .7) / (FAR * .3);
                        px[x + y * SIZE] = haze ? sky.at(y, x) : shade(color, tier + (hash(x, y, 1) < .12 ? -1 : 0));
                    }
                    floor = Math.max(0, sy);
                }
                lastH = h;
                if (floor <= 0) break;
            }
            top[x] = floor;
            for (int y = 0; y < floor; y++) px[x + y * SIZE] = sky.at(y, x);
        }
        sky.bodies(px, top, p.day());
        // Where it will be, on the canvas.
        double dist = Math.max(4, Math.hypot(target.x - found.x, target.z - found.z));
        int tx = 64, ty = Mth.clamp((int) Math.floor(HORIZON + (eyeY - land.height(p.at().getX(), p.at().getZ())) * focal / dist), 8, SIZE - 12);
        switch (p.kind()) {
            case METEOR -> meteor(px, tx, ty);
            case FUGITIVE -> fugitive(px, tx, ty);
            case TROUBLE -> trouble(px, tx, ty);
        }
        brush(px);
        frame(px);
        return px;
    }

    /** How bright ground {@code d} blocks off is drawn: near and lit brightest, far and at night darkest. */
    private static int tier(double d, Sky sky) {
        int t = d < 30 ? 3 : d < 80 ? 2 : d < 150 ? 1 : 0;
        return t - sky.dim;
    }

    /** {@code color} at tier 0 (darkest) to 3 (brightest). */
    static byte shade(MapColor color, int tier) {
        MapColor.Brightness b = switch (Mth.clamp(tier, 0, 3)) {
            case 0 -> MapColor.Brightness.LOWEST;
            case 1 -> MapColor.Brightness.LOW;
            case 2 -> MapColor.Brightness.NORMAL;
            default -> MapColor.Brightness.HIGH;
        };
        return color.getPackedId(b);
    }

    /** Brush strokes: here and there a colour drags sideways into the next, as paint does. */
    private static void brush(byte[] px) {
        for (int y = 2; y < SIZE - 2; y++)
            for (int x = 3; x < SIZE - 2; x++)
                if (hash(x, y, 7) < .14) px[x + y * SIZE] = px[x - 1 + y * SIZE];
    }

    /** A dark wooden frame two pixels wide, and his initials in the corner. */
    private static void frame(byte[] px) {
        byte outer = shade(MapColor.COLOR_BROWN, 0), inner = shade(MapColor.WOOD, 1);
        for (int i = 0; i < SIZE; i++) {
            px[i] = px[i + (SIZE - 1) * SIZE] = px[i * SIZE] = px[SIZE - 1 + i * SIZE] = outer;
            px[i + SIZE] = px[i + (SIZE - 2) * SIZE] = px[1 + i * SIZE] = px[SIZE - 2 + i * SIZE] = inner;
        }
        byte ink = shade(MapColor.COLOR_BLACK, 2);
        // "I.M." in a 3-by-5 hand, bottom right.
        String[] glyphs = {"010010010010010", "000000000000010", "101111101101101", "000000000000010"};
        int x0 = SIZE - 20, y0 = SIZE - 9;
        for (String g : glyphs) {
            int w = g.equals(glyphs[1]) || g.equals(glyphs[3]) ? 2 : 4;
            for (int i = 0; i < 15; i++) if (g.charAt(i) == '1') put(px, x0 + i % 3, y0 + i / 3, ink);
            x0 += w;
        }
    }

    // ------------------------------------------------------------------
    // What is coming
    // ------------------------------------------------------------------

    /** A great meteor: a streak down from the upper left, smoke to fire to a white head, and the ground glowing under it. */
    private static void meteor(byte[] px, int tx, int ty) {
        int x0 = tx - 52, y0 = 3, x1 = tx - 4, y1 = Math.max(12, ty - 14);
        for (int i = 0; i <= 200; i++) {
            double t = i / 200.0;
            int cx = (int) Math.round(Mth.lerp(t, x0, x1)), cy = (int) Math.round(Mth.lerp(t, y0, y1));
            int r = (int) Math.round(.5 + t * 2.6);
            for (int dx = -r; dx <= r; dx++)
                for (int dy = -r; dy <= r; dy++) {
                    if (dx * dx + dy * dy > r * r) continue;
                    MapColor c = t < .35 ? MapColor.COLOR_GRAY : t < .7 ? MapColor.COLOR_ORANGE : t < .92 ? MapColor.FIRE : MapColor.SNOW;
                    int tier = t < .35 ? (hash(cx + dx, cy + dy, 5) < .5 ? 0 : 1) : 3;
                    if (t < .35 && hash(cx + dx, cy + dy, 6) < .35) continue;
                    put(px, cx + dx, cy + dy, shade(c, tier));
                }
        }
        // Its head, and the light it throws on the ground below.
        disc(px, x1, y1, 4, shade(MapColor.GOLD, 3));
        disc(px, x1, y1, 2, shade(MapColor.SNOW, 3));
        for (int dx = -9; dx <= 9; dx++)
            for (int dy = -2; dy <= 2; dy++)
                if (dx * dx / 81.0 + dy * dy / 4.0 <= 1 && hash(tx + dx, ty + dy, 8) < .7)
                    put(px, tx + dx, ty + dy, shade(MapColor.COLOR_ORANGE, dx * dx < 16 ? 3 : 2));
    }

    /** Someone running toward you, two men in dark suits behind them, and a drone's light over the men. */
    private static void fugitive(byte[] px, int tx, int ty) {
        figure(px, tx - 3, ty, MapColor.COLOR_LIGHT_GRAY, MapColor.COLOR_BROWN, true);
        figure(px, tx + 7, ty - 1, MapColor.COLOR_BLACK, MapColor.COLOR_BLACK, false);
        figure(px, tx + 12, ty - 1, MapColor.COLOR_BLACK, MapColor.COLOR_BLACK, false);
        int dx0 = tx + 10, dy0 = ty - 16;
        for (int i = 1; i <= 12; i++)
            for (int w = -i / 3; w <= i / 3; w++)
                if (hash(dx0 + w, dy0 + i, 9) < .55) put(px, dx0 + w, dy0 + i, shade(MapColor.SNOW, 1));
        for (int i = -2; i <= 2; i++) put(px, dx0 + i, dy0, shade(MapColor.COLOR_GRAY, 1));
        put(px, dx0, dy0 + 1, shade(MapColor.COLOR_RED, 3));
    }

    /** A small person seven pixels tall standing on {@code (x, foot)}: running (legs apart, an arm out) or striding. */
    private static void figure(byte[] px, int x, int foot, MapColor shirt, MapColor legs, boolean running) {
        byte skin = shade(MapColor.TERRACOTTA_WHITE, 2), top = shade(shirt, 2), low = shade(legs, 1);
        put(px, x, foot - 7, skin);
        put(px, x + 1, foot - 7, skin);
        for (int y = foot - 6; y <= foot - 4; y++) { put(px, x, y, top); put(px, x + 1, y, top); }
        if (running) { put(px, x - 1, foot - 6, top); put(px, x + 2, foot - 5, top); }
        put(px, x, foot - 3, low);
        put(px, x + 1, foot - 3, low);
        put(px, running ? x - 1 : x, foot - 2, low);
        put(px, running ? x - 1 : x, foot - 1, low);
        put(px, running ? x + 2 : x + 1, foot - 2, low);
        put(px, running ? x + 2 : x + 1, foot - 1, low);
    }

    /** Smoke over a village: three columns rising and leaning, fire at their feet, and a crimson ring on the ground. */
    private static void trouble(byte[] px, int tx, int ty) {
        for (int k = -1; k <= 1; k++) {
            int bx = tx + k * 9;
            for (int up = 0; up < 34; up++) {
                int cx = bx + up / 6, w = 1 + up / 7;
                for (int dx = -w; dx <= w; dx++)
                    if (hash(cx + dx, ty - up, 11 + k) < .8)
                        put(px, cx + dx, ty - 2 - up, shade(MapColor.COLOR_GRAY, hash(cx + dx, up, 12) < .5 ? 0 : 1));
            }
            for (int dx = -2; dx <= 2; dx++) {
                put(px, bx + dx, ty - 1, shade(MapColor.FIRE, 3));
                if (Math.abs(dx) < 2) put(px, bx + dx, ty - 2, shade(MapColor.COLOR_ORANGE, 3));
            }
        }
        for (int i = 0; i < 64; i++) {
            double a = i * Math.PI * 2 / 64;
            put(px, tx + (int) Math.round(Math.cos(a) * 16), ty + 2 + (int) Math.round(Math.sin(a) * 3), shade(MapColor.COLOR_RED, 2));
        }
    }

    // ------------------------------------------------------------------
    // Sky
    // ------------------------------------------------------------------

    /** The sky the event happens under: its bands top to bottom, how much darker it makes the land, what hangs in it. */
    record Sky(Foretold.Kind kind, MapColor[] bands, int[] tiers, int dim) {
        static Sky of(Foretold.Kind kind) {
            return switch (kind) {
                case METEOR -> new Sky(kind, new MapColor[] {MapColor.COLOR_BLACK, MapColor.COLOR_BLUE, MapColor.COLOR_BLUE, MapColor.TERRACOTTA_BLUE},
                        new int[] {1, 0, 1, 1}, 1);
                case FUGITIVE -> new Sky(kind, new MapColor[] {MapColor.COLOR_BLUE, MapColor.COLOR_PURPLE, MapColor.COLOR_PINK, MapColor.COLOR_ORANGE},
                        new int[] {1, 1, 2, 3}, 0);
                case TROUBLE -> new Sky(kind, new MapColor[] {MapColor.COLOR_BLUE, MapColor.COLOR_LIGHT_BLUE, MapColor.COLOR_LIGHT_BLUE, MapColor.SNOW},
                        new int[] {2, 2, 3, 2}, 0);
            };
        }

        /** The sky's colour at row {@code y} (dithered between its bands). */
        byte at(int y, int x) {
            double f = Mth.clamp(y / (double) HORIZON, 0, 1) * (bands.length - 1);
            int i = (int) Math.floor(f);
            if (i < bands.length - 1 && hash(x, y, 2) < f - i) i++;
            return shade(bands[i], tiers[i]);
        }

        /** Stars and that night's moon, a low sun at dusk, a few clouds by day; only where the land leaves sky. */
        void bodies(byte[] px, int[] top, long day) {
            switch (kind) {
                case METEOR -> {
                    for (int y = 3; y < HORIZON - 8; y++)
                        for (int x = 3; x < SIZE - 3; x++)
                            if (y < top[x] && hash(x, y, 4) < .018) px[x + y * SIZE] = shade(MapColor.SNOW, hash(x, y, 13) < .5 ? 3 : 2);
                    moon(px, top, 98, 15, 6, (int) Math.floorMod(day, 8));
                }
                case FUGITIVE -> {
                    for (int dy = -6; dy <= 6; dy++)
                        for (int dx = -6; dx <= 6; dx++)
                            if (dx * dx + dy * dy <= 36 && sky(top, 26 + dx, HORIZON - 4 + dy))
                                px[26 + dx + (HORIZON - 4 + dy) * SIZE] = shade(dx * dx + dy * dy <= 12 ? MapColor.SNOW : MapColor.GOLD, 3);
                }
                case TROUBLE -> {
                    for (int y = 8; y < HORIZON - 10; y++)
                        for (int x = 3; x < SIZE - 3; x++) {
                            double n = Math.sin(x * .11 + y * .05) + Math.sin(x * .043 - y * .17) * .8 + hash(x, y, 14) * .5;
                            if (n > 1.35 && sky(top, x, y)) px[x + y * SIZE] = shade(MapColor.SNOW, n > 1.6 ? 3 : 2);
                        }
                }
            }
        }

        /** The moon in phase {@code phase} (Minecraft's: 0 full, 4 new): the dark part drawn in night blue. */
        private static void moon(byte[] px, int[] top, int cx, int cy, int r, int phase) {
            double lit = (1 + Math.cos(phase * Math.PI / 4)) / 2;
            boolean waning = phase < 4;
            for (int dy = -r; dy <= r; dy++)
                for (int dx = -r; dx <= r; dx++) {
                    if (dx * dx + dy * dy > r * r || !sky(top, cx + dx, cy + dy)) continue;
                    double edge = Math.sqrt(r * r - dy * dy) * (1 - 2 * lit);
                    boolean bright = waning ? dx > edge : -dx > edge;
                    if (lit > .97) bright = true;
                    px[cx + dx + (cy + dy) * SIZE] = bright ? shade(MapColor.SNOW, 3) : shade(MapColor.COLOR_BLUE, 0);
                }
        }

        private static boolean sky(int[] top, int x, int y) { return x >= 0 && x < SIZE && y >= 0 && y < top[x]; }
    }

    // ------------------------------------------------------------------
    // The land
    // ------------------------------------------------------------------

    /**
     * The land's height and colour by column, remembered as it is read. Loaded ground is read as it stands (trees and
     * houses included); ground not loaded is the world generator's own surface, grass or water by sea level.
     */
    static final class Land {
        final ServerLevel level;
        final Map<Long, int[]> seen = new HashMap<>();
        Land(ServerLevel level) { this.level = level; }

        double height(int x, int z) { return read(x, z)[0]; }
        MapColor color(int x, int z) { return MapColor.byId(read(x, z)[1]); }

        private int[] read(int x, int z) {
            long key = BlockPos.asLong(x, 0, z);
            int[] hit = seen.get(key);
            if (hit != null) return hit;
            int[] out = look(x, z);
            seen.put(key, out);
            return out;
        }

        private int[] look(int x, int z) {
            {
                BlockPos column = new BlockPos(x, 0, z);
                if (level.hasChunkAt(column)) {
                    int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
                    BlockPos at = new BlockPos(x, y - 1, z);
                    BlockState s = level.getBlockState(at);
                    MapColor c = s.getMapColor(level, at);
                    if (c == MapColor.NONE) c = MapColor.GRASS;
                    return new int[] {y, c.id};
                }
                // Not loaded: the generator's surface, read coarsely (four blocks a sample) since it is slow to ask.
                long coarse = BlockPos.asLong(x >> 2, 1, z >> 2);
                int[] known = seen.get(coarse);
                if (known != null) return known;
                int y;
                try {
                    y = level.getChunkSource().getGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level,
                            level.getChunkSource().randomState());
                } catch (RuntimeException e) {
                    y = level.getSeaLevel();
                }
                int[] out = {Math.max(y, level.getSeaLevel()), (y <= level.getSeaLevel() ? MapColor.WATER : y > level.getSeaLevel() + 40 ? MapColor.STONE : MapColor.GRASS).id};
                seen.put(coarse, out);
                return out;
            }
        }
    }

    // ------------------------------------------------------------------

    private static void put(byte[] px, int x, int y, byte color) { if (x >= 2 && x < SIZE - 2 && y >= 2 && y < SIZE - 2) px[x + y * SIZE] = color; }

    private static void disc(byte[] px, int cx, int cy, int r, byte color) {
        for (int dy = -r; dy <= r; dy++) for (int dx = -r; dx <= r; dx++) if (dx * dx + dy * dy <= r * r) put(px, cx + dx, cy + dy, color);
    }

    /** A steady 0..1 from a pixel and a channel: the same canvas paints the same strokes every time. */
    static double hash(int x, int y, int channel) {
        long h = x * 73856093L ^ y * 19349663L ^ channel * 83492791L;
        h = (h ^ (h >>> 13)) * 0x5bd1e995L;
        return ((h ^ (h >>> 15)) & 0xFFFF) / 65536.0;
    }
}
