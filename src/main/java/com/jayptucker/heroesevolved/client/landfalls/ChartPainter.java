package com.jayptucker.heroesevolved.client.landfalls;

import com.jayptucker.heroesevolved.landfalls.Chart;
import com.jayptucker.heroesevolved.landfalls.ChartLayout;
import com.jayptucker.heroesevolved.landfalls.ChartLayout.Kind;
import com.jayptucker.heroesevolved.landfalls.ChartLayout.Pinned;
import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

/**
 * Paints the Navigator's wall (docs/relics-and-dungeons.md, "The chart room"): the survey's own sheet of the country round everyone's
 * landing, with a pin where each of you struck, a red thread from it to your photograph, and what she has made of you pinned up between.
 * It is all worked out from a {@link Chart} and the skins people wear, on a thread of its own ({@link ChartPictures}); nothing here
 * touches the game. The words on it are part of the picture, as a painting's are: the lectern's book has them all as text.
 */
public final class ChartPainter {
    private ChartPainter() {}

    private static final int W = ChartLayout.W, H = ChartLayout.H, CELL = W / ChartLayout.COLS;
    /** The printed edge of the country on the paper. */
    private static final int X0 = 30, Y0 = 28, X1 = W - 30, Y1 = H - 66;
    private static final int INK = 0xFF2A1C10, BLACK = 0xFF1B1714, RED = 0xFFB01E1A, WHITE = 0xFFEDE4CC, BLUE = 0xFF34387E, PENCIL = 0xFFC8241C, PAPER = 0xFFE9E3D3;
    private static final int PIN_RED = 0xFFC3241F, PIN_BLUE = 0xFF2F55A8, PIN_YELLOW = 0xFFD9A925, PIN_WHITE = 0xFFE6E2DA, PIN_GREEN = 0xFF237A45;

    /** The whole picture, {@link ChartLayout#W} by {@link ChartLayout#H}, ARGB. {@code skins} knows what somebody wears, or null while it doesn't. */
    public static int[] paint(Chart chart, Function<UUID, Portrait.Skin> skins, Portrait.@Nullable Skin lily) {
        Ink on = new Ink(W, H);
        country(on, chart);
        print(on, chart);
        List<Pinned> pinned = ChartLayout.pinned(chart);
        threads(on, chart, pinned);
        for (Pinned p : pinned) {
            Ink sheet = switch (p.kind()) {
                case FACE -> photograph(chart.fallen().get(p.who()), chart, skins);
                case UNKNOWN -> unknown();
                case LILY -> card(lily == null ? Portrait.plain() : lily, "SHE WON'T SAY WHICH", 0x11C7, Chart.Land.PLAIN, 0);
                case SUN -> sun();
                case CLOCK -> clock();
                case DARK -> clipping("SUN GOES", "DARK", 5, false);
                case FIELD -> clipping("STAR FALLS", "IN WHEAT", 9, true);
            };
            on.stamp(sheet, p.x(), p.y(), p.turn(), p.size(), .55F);
        }
        // The question goes on whoever nothing has woken in yet; and once something has in everybody, on the one who isn't here.
        boolean asleep = chart.fallen().stream().anyMatch(f -> f.note() == Chart.Note.WHAT);
        for (Pinned p : pinned) {
            Chart.Note note = p.kind() == Kind.FACE ? chart.fallen().get(p.who()).note() : p.kind() == Kind.UNKNOWN && !asleep ? Chart.Note.WHAT : Chart.Note.NONE;
            if (note == Chart.Note.STEEL) stuck(on, p, sticky("ONE PIECE", "MISSING"));
            if (note == Chart.Note.WHAT) stuck(on, p, sticky("WHAT DOES", "THIS ONE DO?"));
        }
        for (Pinned p : pinned) {
            float[] at = pin(p);
            pin(on, at[0], at[1], 8.5F, switch (p.kind()) {
                case FACE -> PIN_RED;
                case UNKNOWN, LILY -> PIN_WHITE;
                case SUN, FIELD -> PIN_BLUE;
                default -> PIN_YELLOW;
            });
        }
        light(on);
        return on.px;
    }

    // ------------------------------------------------------------------ the sheet

    private static void country(Ink on, Chart chart) {
        int[] tones = {0xFF7E7640, 0xFF8B8248, 0xFFC79A58, 0xFFBE7C3C, 0xFFA2602E, 0xFFD09A4C, 0xFFCDBB92, 0xFF8E5230, 0xFF8C7A3E};
        int seed = 5;
        boolean known = chart.land().length > 0;
        float[] shore = new float[W * H];
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            // Where a square ends is where nobody has walked, so its edge wanders.
            float wx = x + 16 * (Ink.cloud(x, y, 30, seed) - .5F) + 9 * (Ink.noise(x, y, 7, seed + 3) - .5F), wy = y + 16 * (Ink.cloud(x, y, 30, seed + 7) - .5F) + 9 * (Ink.noise(x, y, 7, seed + 9) - .5F);
            float gx = wx / CELL - .5F, gy = wy / CELL - .5F;
            int cx = (int) Math.floor(gx), cy = (int) Math.floor(gy);
            float fx = gx - cx, fy = gy - cy, r = 0, g = 0, b = 0, land = 0;
            for (int k = 0; k < 4; k++) {
                Chart.Land l = chart.land(cx + (k & 1), cy + (k >> 1));
                float m = ((k & 1) == 0 ? 1 - fx : fx) * (k >> 1 == 0 ? 1 - fy : fy);
                int c = tones[l.ordinal()];
                r += (c >> 16 & 255) * m; g += (c >> 8 & 255) * m; b += (c & 255) * m;
                if (l != Chart.Land.DEEP && l != Chart.Land.SEA) land += m;
            }
            // Water and dry land never run into each other: the colour is one side's or the other's.
            boolean dry = land > .5F;
            Chart.Land near = chart.land((int) Math.floor(wx / CELL), (int) Math.floor(wy / CELL));
            boolean nearDry = near != Chart.Land.DEEP && near != Chart.Land.SEA;
            int c = Ink.rgb((int) r, (int) g, (int) b);
            if (nearDry == dry) { if (dry) c = Ink.mix(c, tones[near.ordinal()], .55F); } else c = Ink.mix(c, dry ? tones[3] : tones[1], .75F);
            on.px[y * W + x] = c;
            shore[y * W + x] = land;
        }
        // The coast in ink, and the water ruled round it.
        for (int y = 1; y < H - 1; y++) for (int x = 1; x < W - 1; x++) {
            float a = shore[y * W + x], dx = shore[y * W + x + 1] - shore[y * W + x - 1], dy = shore[(y + 1) * W + x] - shore[(y - 1) * W + x], steep = (float) Math.hypot(dx, dy) / 2;
            if (steep < .004F) continue;
            float d = Math.abs(a - .5F) / steep;
            on.over(x, y, INK, .8F * Math.clamp(1.7F - d, 0F, 1F));
            if (a < .5F) for (int line = 1; line <= 2; line++) on.over(x, y, INK, .24F / line * Math.clamp(1.1F - Math.abs(d - line * 2.6F), 0F, 1F));
        }
        // What stands on it: small hills, small trees, as a surveyor draws them.
        for (int row = 1; row < ChartLayout.ROWS - 1; row++) for (int col = 1; col < ChartLayout.COLS - 1; col++) {
            Chart.Land l = chart.land(col, row);
            float roll = Ink.hash(col, row, 31), x = (col + Ink.hash(col, row, 32)) * CELL, y = (row + Ink.hash(col, row, 33)) * CELL;
            if (!known || x < X0 + 8 || x > X1 - 8 || y < Y0 + 8 || y > Y1 - 8) continue;
            if (l == Chart.Land.HIGH && roll < .08F) {
                float s = 6 + 6 * Ink.hash(col, row, 34);
                on.line(x - s, y + s * .6F, x, y - s * .7F, 1.3F, INK, .65F);
                on.line(x, y - s * .7F, x + s, y + s * .6F, 1.3F, INK, .65F);
                for (int i = 1; i < 4; i++) on.line(x + s * i * .22F, y - s * .7F + s * i * .28F, x + s * i * .13F, y + s * .5F, 1, INK, .35F);
            } else if (l == Chart.Land.WOOD && roll < .12F) {
                on.disc(x, y - 3, 3.1F, 0xFF5A4020, .5F);
                on.ring(x, y - 3, 3.1F, 1, INK, .5F);
                on.line(x, y, x, y + 4, 1.1F, INK, .55F);
            } else if (l == Chart.Land.MARSH && roll < .12F) {
                on.line(x - 5, y, x + 5, y, 1, INK, .5F);
                for (int i = -1; i <= 1; i++) on.line(x + i * 2.5F, y - 1, x + i * 3.6F, y - 5, 1, INK, .5F);
            } else if (l == Chart.Land.DRY && roll < .2F) on.disc(x, y, .9F, INK, .5F);
            else if (l == Chart.Land.SNOW && roll < .1F) on.line(x - 2, y, x + 2, y, 1, INK, .35F);
        }
        // An old sheet: blotched, foxed, folded in eight, and gone at the edges.
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            boolean margin = x < X0 || x >= X1 || y < Y0 || y >= Y1;
            int c = margin ? 0xFFB79C66 : on.px[y * W + x];
            float blot = Ink.cloud(x, y, 190, 41), fine = Ink.noise(x, y, 3.2F, 45) * .5F + Ink.hash(x, y, 46) * .5F;
            float k = .84F + .3F * blot + .07F * (fine - .5F);
            float edge = Math.min(Math.min(x, W - 1 - x), Math.min(y, H - 1 - y)) + 16 * (Ink.cloud(x, y, 40, 48) - .5F);
            if (edge < 20) k *= .5F + .5F * Math.clamp(edge / 20, 0F, 1F);
            float fold = 9;
            for (int i = 1; i < 4; i++) fold = Math.min(fold, Math.abs(x - i * W / 4F + 2 * Ink.noise(y, i, 60, 50)));
            fold = Math.min(fold, Math.abs(y - H / 2F + 2 * Ink.noise(x, 9, 60, 51)));
            if (fold < 1.2F) k *= .8F; else if (fold < 4) k *= 1.05F;
            on.px[y * W + x] = Ink.times(c, k);
        }
        for (float[] s : new float[][]{{312, 560, 47}, {968, 214, 38}, {690, 90, 26}}) {
            on.ring(s[0], s[1], s[2], 3, 0xFF4A2E12, .16F);
            on.ring(s[0] + 1, s[1] + 1, s[2] - 4, 1.4F, 0xFF4A2E12, .12F);
        }
    }

    /** What the survey printed on it, and what she did to that. */
    private static void print(Ink on, Chart chart) {
        for (int i = 0; i < 2; i++) {
            float o = i * 5 - 5, wide = i == 0 ? 2.4F : 1.1F;
            on.line(X0 + o, Y0 + o, X1 - o, Y0 + o, wide, INK, .8F);
            on.line(X0 + o, Y1 - o, X1 - o, Y1 - o, wide, INK, .8F);
            on.line(X0 + o, Y0 + o, X0 + o, Y1 - o, wide, INK, .8F);
            on.line(X1 - o, Y0 + o, X1 - o, Y1 - o, wide, INK, .8F);
        }
        int scale = chart.scale(), step = 250;
        while (step / (float) scale < 95) step = step == 250 ? 500 : step == 500 ? 1000 : step * 2;
        for (int x = Math.ceilDiv(chart.midX() - W / 2 * scale, step) * step; chart.px(x) < X1 - 6; x += step) {
            float p = chart.px(x);
            if (p < X0 + 6) continue;
            on.line(p, Y0, p, Y1, 1, INK, .24F);
            Scrawl.middle(on, Integer.toString(x), p, 9, 9, 1.1F, INK, .8F, 0);
        }
        for (int z = Math.ceilDiv(chart.midZ() - H / 2 * scale, step) * step; chart.pz(z) < Y1 - 6; z += step) {
            float p = chart.pz(z);
            if (p < Y0 + 6) continue;
            on.line(X0, p, X1, p, 1, INK, .24F);
            Ink label = new Ink((int) (Scrawl.width(Integer.toString(z), 18) + 10), 26);
            Scrawl.write(label, Integer.toString(z), 5, 4, 18, 2.2F, INK, .8F, 0);
            on.stamp(label, 14, p, (float) -Math.PI / 2, 1, 0);
        }
        // The bureau's title, crossed out, with hers over it.
        String title = "BUREAU OF MERIDIAN SURVEY";
        float y = H - 46, wide = Scrawl.width(title, 17);
        Scrawl.write(on, title, 372, y, 17, 2.3F, INK, .7F, 0);
        on.line(364, y + 11, 372 + wide + 10, y + 6, 3, PENCIL, .85F);
        on.line(368, y + 5, 372 + wide + 4, y + 13, 2.4F, PENCIL, .8F);
        Scrawl.write(on, "LANDFALLS", 372 + wide + 34, y - 7, 30, 4.6F, PENCIL, .92F, .5F);
        // Its scale: as many of its steps as make a bar about this long.
        float bar = step / (float) scale, left = 124;
        for (int i = 0; i < 4; i++) on.rect(left + i * bar / 4, H - 34, left + (i + 1) * bar / 4, H - 28, i % 2 == 0 ? INK : 0xFFD9C89C, .85F);
        for (int i = 0; i < 2; i++) on.line(left, H - 34 + i * 6, left + bar, H - 34 + i * 6, 1.1F, INK, .85F);
        Scrawl.write(on, step + " BLOCKS", left, H - 49, 9, 1.2F, INK, .8F, 0);
        // North.
        float nx = 72, ny = H - 37;
        on.ring(nx, ny, 15, 1.2F, INK, .8F);
        on.line(nx, ny + 20, nx, ny - 20, 1.4F, INK, .85F);
        on.line(nx - 5, ny - 11, nx, ny - 21, 1.6F, INK, .85F);
        on.line(nx + 5, ny - 11, nx, ny - 21, 1.6F, INK, .85F);
        Scrawl.write(on, "N", nx + 9, ny - 22, 10, 1.5F, INK, .85F, 0);
    }

    // ------------------------------------------------------------------ threads and pins

    /** Where a pinned thing's pin goes in: near the top of it, turned with it. */
    private static float[] pin(Pinned p) {
        float up = p.halfH() - 9 * p.size(), side = (ChartLayout.hash(p.who() + 9, p.kind().ordinal()) - .5F) * 16;
        return new float[]{p.x() + side * (float) Math.cos(p.turn()) + up * (float) Math.sin(p.turn()), p.y() + side * (float) Math.sin(p.turn()) - up * (float) Math.cos(p.turn())};
    }

    private static void threads(Ink on, Chart chart, List<Pinned> pinned) {
        int count = Math.min(Chart.MOST, chart.fallen().size());
        float[][] land = new float[count][];
        for (int i = 0; i < count; i++) land[i] = new float[]{chart.px(chart.fallen().get(i).x()), chart.pz(chart.fallen().get(i).z())};
        float[] town = spot(chart, chart.town()), ship = spot(chart, chart.ship()), noon = chart.noon() == null ? null : ChartLayout.toward(chart, pinned, chart.noon()), field = spot(chart, chart.field());

        // Everywhere one of you has been seen since: from where you struck to the town, never by the short way.
        List<float[]> seen = new ArrayList<>();
        List<float[]> black = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            float[] from = land[i], to = town != null ? town : ship != null ? ship : new float[]{W / 2F, H / 2F};
            float dx = to[0] - from[0], dy = to[1] - from[1], len = Math.max(1, (float) Math.hypot(dx, dy));
            float[] last = from;
            int stops = Math.clamp((int) (len / 60), 1, 3);
            for (int s = 1; s <= stops; s++) {
                float t = s / (stops + 1F), off = (ChartLayout.hash(i * 17 + s, 77) - .5F) * Math.min(150, 40 + len * .6F);
                float[] p = {Math.clamp(from[0] + dx * t - dy / len * off, X0 + 20, X1 - 20), Math.clamp(from[1] + dy * t + dx / len * off, Y0 + 20, Y1 - 20)};
                black.add(new float[]{last[0], last[1], p[0], p[1]});
                seen.add(new float[]{p[0], p[1], ChartLayout.hash(i * 5 + s, 78)});
                last = p;
            }
            black.add(new float[]{last[0], last[1], to[0], to[1]});
            // And who she thinks belongs with whom.
            if (count > 1) black.add(new float[]{from[0], from[1], land[(i + 1) % count][0], land[(i + 1) % count][1]});
            if (count > 3 && i % 2 == 0) black.add(new float[]{from[0], from[1], land[(i + 2) % count][0], land[(i + 2) % count][1]});
            if (ship != null) black.add(new float[]{last[0], last[1], ship[0], ship[1]});
            // And further out, where they went and came back from.
            for (int s = 0; s < (count > 12 ? 1 : 2); s++) {
                double a = ChartLayout.hash(i * 11 + s, 81) * Math.PI * 2, far = 90 + 150 * ChartLayout.hash(i * 13 + s, 82);
                float[] p = {Math.clamp(from[0] + (float) (Math.cos(a) * far), X0 + 24, X1 - 24), Math.clamp(from[1] + (float) (Math.sin(a) * far) * .75F, Y0 + 24, Y1 - 24)};
                black.add(new float[]{from[0], from[1], p[0], p[1]});
                black.add(new float[]{p[0], p[1], to[0], to[1]});
                seen.add(new float[]{p[0], p[1], ChartLayout.hash(i * 7 + s, 83)});
            }
        }
        if (field != null && town != null) black.add(new float[]{field[0], field[1], town[0], town[1]});
        for (float[] l : black) string(on, l[0], l[1], l[2], l[3], 1.7F, BLACK, .86F);

        // From each photograph to where that one struck; from her papers to what they are about.
        for (Pinned p : pinned) {
            float[] at = pin(p);
            switch (p.kind()) {
                case FACE -> string(on, at[0], at[1], land[p.who()][0], land[p.who()][1], 2.5F, RED, .95F);
                case UNKNOWN -> {
                    // Tied to nothing: it hangs.
                    float sx = at[0], sy = at[1], inX = W / 2F - sx, inY = H / 2F - sy, l = (float) Math.hypot(inX, inY);
                    float ex = sx + inX / l * 205, ey = sy + inY / l * 190 + 26;
                    float px = sx, py = sy;
                    for (int i = 1; i <= 30; i++) {
                        float t = i / 30F, x = sx + (ex - sx) * t + 9 * (float) Math.sin(t * 9) * t, y = sy + (ey - sy) * t + 34 * (float) Math.sin(Math.PI * t) + 5 * (float) Math.sin(t * 14) * t;
                        on.line(px + 2, py + 3, x + 2, y + 3, 2.6F, 0xFF1A1008, .22F);
                        on.line(px, py, x, y, 2.4F, RED, .95F);
                        px = x; py = y;
                    }
                    for (int i = -1; i <= 1; i++) on.line(px, py, px + 5 * i, py + 7, 1.1F, RED, .8F);
                }
                case LILY -> { if (town != null) string(on, at[0], at[1], town[0], town[1], 2.2F, WHITE, .95F); }
                case FIELD -> { if (field != null) string(on, at[0], at[1], field[0], field[1], 2.2F, RED, .95F); }
                case SUN, CLOCK -> { if (noon != null) string(on, at[0], at[1], noon[0], noon[1], 2, BLACK, .9F); }
                default -> {}
            }
        }
        // The piece that isn't with the others; and the two she keeps apart, photograph to photograph.
        List<float[]> apart = new ArrayList<>();
        for (Pinned p : pinned) if (p.kind() == Kind.FACE) {
            Chart.Note note = chart.fallen().get(p.who()).note();
            if (note == Chart.Note.STEEL && town != null) string(on, pin(p)[0], pin(p)[1], town[0], town[1], 2.4F, WHITE, .95F);
            if (note == Chart.Note.APART) apart.add(pin(p));
        }
        for (float[] s : seen) pin(on, s[0], s[1], 4.6F, s[2] < .3F ? PIN_BLUE : s[2] < .55F ? PIN_YELLOW : s[2] < .8F ? PIN_WHITE : PIN_GREEN);
        if (field != null) pin(on, field[0], field[1], 5.6F, PIN_BLUE);

        // The town, ringed and ringed again. The ship. And where all of it is going.
        if (town != null) {
            on.circled(town[0], town[1], 34, 29, 3.2F, PENCIL, .9F, 3);
            pin(on, town[0], town[1], 7.5F, PIN_YELLOW);
        }
        if (ship != null) {
            on.line(ship[0] - 9, ship[1], ship[0] + 9, ship[1], 2.4F, PENCIL, .95F);
            on.line(ship[0], ship[1] - 9, ship[0], ship[1] + 9, 2.4F, PENCIL, .95F);
            on.ring(ship[0], ship[1], 11, 2.2F, PENCIL, .9F);
        }
        if (noon != null && noon[2] == 0) {
            on.line(noon[0] - 14, noon[1] - 13, noon[0] + 14, noon[1] + 13, 4, PENCIL, .95F);
            on.line(noon[0] + 13, noon[1] - 14, noon[0] - 14, noon[1] + 14, 4, PENCIL, .95F);
        } else if (noon != null) {
            // Further than she has paper for: an arrow, that way.
            float dx = noon[0] - W / 2F, dy = noon[1] - H / 2F, len = Math.max(1, (float) Math.hypot(dx, dy)), ux = dx / len, uy = dy / len, tx = noon[0] + ux * 16, ty = noon[1] + uy * 16;
            on.line(tx - ux * 46, ty - uy * 46, tx, ty, 4, PENCIL, .95F);
            for (int s = -1; s <= 1; s += 2) on.line(tx - ux * 17 - uy * 12 * s, ty - uy * 17 + ux * 12 * s, tx, ty, 4, PENCIL, .95F);
        }
        // Where each of you struck: a large red pin in a small scorched ring, and the number the book has you under.
        List<float[]> taken = new ArrayList<>();
        for (Pinned p : pinned) taken.add(new float[]{p.x(), p.y(), p.halfW() + 4, p.halfH() + 4});
        if (town != null) taken.add(new float[]{town[0], town[1], 24, 20});
        if (ship != null) taken.add(new float[]{ship[0], ship[1], 13, 13});
        if (noon != null) taken.add(new float[]{noon[0], noon[1], 16, 16});
        for (float[] l : land) {
            on.disc(l[0], l[1] + 3, 12, 0xFF2A130A, .4F);
            taken.add(new float[]{l[0], l[1], 10, 10});
        }
        for (float[] l : land) pin(on, l[0], l[1], 7.5F, PIN_RED);
        for (int i = 0; i < count; i++) {
            String n = Integer.toString(chart.fallen().get(i).number());
            float half = Scrawl.width(n, 13) / 2 + 6;
            float[] at = beside(land[i], half, 10, 9, taken);
            on.rect(at[0] - half + 2, at[1] - 8, at[0] + half + 2, at[1] + 13, 0xFF140C06, .35F);
            on.rect(at[0] - half, at[1] - 10, at[0] + half, at[1] + 10, 0xFFF0E9D8, 1);
            Scrawl.middle(on, n, at[0], at[1] - 6.5F, 13, 2.2F, INK, 1, 0);
        }
        if (town != null) say(on, "WHITE DOME", town, 13, 36, taken);
        if (ship != null) say(on, "WE ARE HERE", ship, 12, 16, taken);
        if (noon != null) say(on, "NOON", noon, 16, 18, taken);
        if (apart.size() == 2) {
            float ax = apart.get(0)[0], ay = apart.get(0)[1], bx = apart.get(1)[0], by = apart.get(1)[1], mx = (ax + bx) / 2, my = (ay + by) / 2;
            // By way of a note, as near to halfway as leaves the photographs and everyone's landing in sight.
            float[] best = {mx, my};
            double least = Double.MAX_VALUE;
            for (float x = X0 + 60; x < X1 - 60; x += 12) for (float y = Y0 + 50; y < Y1 - 50; y += 12) {
                double cost = Math.hypot(x - ax, y - ay) + Math.hypot(x - bx, y - by) + .3 * Math.hypot(x - mx, y - my);
                for (float[] t : taken) if (Math.abs(t[0] - x) < t[2] + 48 && Math.abs(t[1] - y) < t[3] + 34) cost += 600;
                if (cost < least) { least = cost; best = new float[]{x, y}; }
            }
            string(on, ax, ay, best[0], best[1] - 26, 2.4F, BLUE, .95F);
            string(on, bx, by, best[0], best[1] - 26, 2.4F, BLUE, .95F);
            on.stamp(sticky("KEEP THESE", "TWO APART"), best[0], best[1], -.07F, .92F, .5F);
            pin(on, best[0], best[1] - 28, 6, PIN_BLUE);
        }
    }
    private static float @Nullable [] spot(Chart chart, @Nullable BlockPos at) { return at != null && ChartLayout.shows(chart, at) ? new float[]{chart.px(at.getX()), chart.pz(at.getZ())} : null; }

    /** A thread pulled tight, a little off the paper, with its twist showing. */
    private static void string(Ink on, float x0, float y0, float x1, float y1, float wide, int color, float k) {
        float len = (float) Math.hypot(x1 - x0, y1 - y0);
        if (len < 2) return;
        on.line(x0 + 2.5F, y0 + 4, x1 + 2.5F, y1 + 4, wide + 1.2F, 0xFF1A1008, .26F);
        on.line(x0, y0, x1, y1, wide, color, k);
        for (float s = 0; s < len; s += 5) {
            float t = s / len, u = Math.min(1, (s + 2.4F) / len);
            on.line(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, x0 + (x1 - x0) * u, y0 + (y1 - y0) * u, wide * .5F, Ink.mix(color, 0xFFFFFFFF, color == BLACK ? .16F : .3F), .55F);
        }
    }
    private static void pin(Ink on, float x, float y, float r, int color) {
        on.disc(x + r * .45F, y + r * .65F, r * 1.05F, 0xFF140C06, .42F);
        on.disc(x, y, r, Ink.times(color, .62F), 1);
        on.disc(x - r * .1F, y - r * .12F, r * .82F, color, 1);
        on.disc(x - r * .33F, y - r * .38F, r * .3F, 0xFFFFFFFF, .75F);
    }
    /**
     * The middle of a label {@code halfW} by {@code halfH} beside a spot, {@code off} away from it: under it, over it or to either side,
     * wherever it covers least of what is there already ({@code taken}: middles and half sizes), which it then joins.
     */
    private static float[] beside(float[] spot, float halfW, float halfH, float off, List<float[]> taken) {
        float[] best = spot;
        double least = Double.MAX_VALUE;
        for (int i = 0; i < 32; i++) {
            double a = i * Math.PI / 8 - Math.PI / 4, far = i < 16 ? 1 : 1.9;
            float x = Math.clamp(spot[0] + (float) (Math.cos(a) * (halfW + off) * far), X0 + 8 + halfW, X1 - 8 - halfW), y = Math.clamp(spot[1] + (float) (Math.sin(a) * (halfH + off) * far), Y0 + 8 + halfH, Y1 - 8 - halfH);
            double cost = i * .01;
            for (float[] t : taken) {
                float w = halfW + t[2] - Math.abs(x - t[0]), h = halfH + t[3] - Math.abs(y - t[1]);
                if (w > 0 && h > 0) cost += 1 + Math.min(w, 2 * halfW) * Math.min(h, 2 * halfH) / (halfW * halfH);
            }
            if (cost < least) { least = cost; best = new float[]{x, y}; }
        }
        taken.add(new float[]{best[0], best[1], halfW, halfH});
        return best;
    }
    private static void say(Ink on, String text, float[] spot, float tall, float off, List<float[]> taken) {
        float w = Scrawl.width(text, tall) / 2 + 4;
        float[] at = beside(spot, w, tall / 2 + 3, off - 4, taken);
        on.rect(at[0] - w, at[1] - tall / 2 - 3, at[0] + w, at[1] + tall / 2 + 3, 0xFFE2D3A6, .62F);
        Scrawl.middle(on, text, at[0], at[1] - tall / 2, tall, 2.1F, PENCIL, .97F, .4F);
    }

    // ------------------------------------------------------------------ what is pinned up (drawn at twice the size)

    private static Ink photograph(Chart.Fallen who, Chart chart, Function<UUID, Portrait.Skin> skins) {
        Portrait.Skin skin = skins.apply(who.id());
        int col = (int) (chart.px(who.x()) / CELL), row = (int) (chart.pz(who.z()) / CELL);
        return card(skin == null ? Portrait.plain() : skin, who.name(), who.id().hashCode(), chart.land(col, row), who.number());
    }
    /** An instant photograph: the picture, its white border, and a name under it. */
    private static Ink card(Portrait.Skin skin, String name, int seed, Chart.Land land, int number) {
        Ink shot = new Ink(272, 272);
        Portrait.take(shot, skin, land, seed);
        return bordered(shot, name, number);
    }
    private static Ink unknown() {
        Ink shot = new Ink(272, 272);
        Portrait.falling(shot, 99);
        Ink card = bordered(shot, "???", 0);
        Ink band = new Ink(236, 40);
        band.fill(0xFFE6D9A8);
        Scrawl.middle(band, "STILL FALLING", 118, 10, 18.5F, 3.2F, PENCIL, 1, .4F);
        card.stamp(band, 172, 250, -.05F, 2, .3F);
        return card;
    }
    private static Ink bordered(Ink shot, String name, int number) {
        Ink card = new Ink(316, 376);
        for (int y = 0; y < card.h; y++) for (int x = 0; x < card.w; x++) {
            float k = .93F + .1F * Ink.cloud(x, y, 90, 61) + .03F * (Ink.hash(x, y, 62) - .5F);
            card.px[y * card.w + x] = Ink.times(PAPER, k);
        }
        for (int y = 0; y < shot.h; y++) System.arraycopy(shot.px, y * shot.w, card.px, (y + 22) * card.w + 22, shot.w);
        for (int i = 0; i < 2; i++) {
            card.line(21, 22 + i * 272, 295, 22 + i * 272, 1.6F, 0xFF6A6253, .5F);
            card.line(22 + i * 272, 21, 22 + i * 272, 295, 1.6F, 0xFF6A6253, .5F);
        }
        float room = number > 0 ? 226 : 280, tall = Math.min(27, room * 6 / (name.length() * 5.6F - 1.6F)), left = number > 0 ? 62 : 18;
        Scrawl.middle(card, name, left + room / 2, 333 - tall / 2, tall, Math.max(2.8F, tall * .19F), 0xFF1D1B22, .95F, .28F);
        if (number > 0) {
            card.ring(36, 333, 18, 2.6F, PENCIL, .95F);
            String n = Integer.toString(number);
            Scrawl.middle(card, n, 36, 323, n.length() > 1 ? 17 : 20, 3, PENCIL, .97F, .2F);
        }
        return card;
    }

    private static Ink paper(int w, int h, int color, int seed) {
        Ink on = new Ink(w, h);
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) on.px[y * w + x] = Ink.times(color, .9F + .14F * Ink.cloud(x, y, 80, seed) + .04F * (Ink.hash(x, y, seed) - .5F) - (y > h - 26 ? .08F * (y - h + 26) / 26 : 0));
        return on;
    }
    /** What they saw from the ship's rail before they fell, drawn on their first night: a light going into the sun, and the cut it would leave. */
    private static Ink sun() {
        Ink on = paper(224, 216, 0xFFE8CB55, 63);
        float cx = 120, cy = 92;
        for (int i = 0; i < 14; i++) {
            double a = i * Math.PI / 7 + .1;
            // (It comes in where there would be a ray or two.)
            if (Math.cos(a - Math.PI * 1.22) > .86) continue;
            float len = 14 + 9 * Ink.hash(i, 4, 64);
            on.line(cx + (float) Math.cos(a) * 53, cy + (float) Math.sin(a) * 53, cx + (float) Math.cos(a) * (53 + len), cy + (float) Math.sin(a) * (53 + len), 6, BLACK, .92F);
        }
        on.disc(cx, cy, 43, BLACK, .94F);
        // The cut, and what still falls out of it.
        float[][] cut = {{79, 62}, {106, 84}, {100, 97}, {130, 108}, {126, 122}, {158, 138}};
        for (int i = 1; i < cut.length; i++) on.line(cut[i - 1][0], cut[i - 1][1], cut[i][0], cut[i][1], 7.5F, 0xFFE8CB55, 1);
        for (float[] d : new float[][]{{174, 146, 6}, {187, 154, 4.5F}, {184, 139, 3.5F}, {200, 160, 4}, {197, 146, 3}, {211, 166, 3}}) on.disc(d[0], d[1], d[2], BLACK, .92F);
        // Strand on strand of it, from off the edge of the paper, as wide as the sun is and drawn in to a point.
        for (int i = 0; i < 6; i++) on.line(2, 2 + i * 9, 80 + 2 * (i % 2), 58 + i * 2.2F, 3.4F - .35F * Math.abs(i - 2.5F), i == 2 || i == 3 ? 0xFF8C1712 : BLACK, .88F);
        Scrawl.middle(on, "SEEN FROM THE RAIL", 104, 169, 12.5F, 2.2F, 0xFF1D1B22, .95F, .4F);
        Scrawl.middle(on, "NOT LONG", 104, 186, 21, 3.5F, 0xFF8C1712, .95F, .5F);
        return on;
    }
    /** A clock face with both hands up, on squared paper. */
    private static Ink clock() {
        Ink on = paper(260, 292, 0xFFDDD6C0, 65);
        for (int i = 20; i < 292; i += 20) { on.line(0, i, 260, i, 1, 0xFF7C93A6, .32F); if (i < 260) on.line(i, 0, i, 292, 1, 0xFF7C93A6, .32F); }
        float cx = 130, cy = 116;
        on.circled(cx, cy, 80, 80, 3.4F, 0xFF3A3630, .85F, 5);
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            float in = i % 3 == 0 ? 60 : 68;
            on.line(cx + (float) Math.sin(a) * in, cy - (float) Math.cos(a) * in, cx + (float) Math.sin(a) * 75, cy - (float) Math.cos(a) * 75, i % 3 == 0 ? 4.4F : 2.6F, 0xFF3A3630, .85F);
        }
        on.line(cx - 2, cy, cx - 3, cy - 62, 4, PENCIL, .95F);
        on.line(cx + 4, cy, cx + 4, cy - 44, 7, PENCIL, .95F);
        on.disc(cx + 1, cy, 7, PENCIL, .95F);
        for (int i = 1; i < 6; i++) on.line(cx + 70 - i * 2, cy + 74 + i * 5, cx + 100 - i * 6, cy + 66 + i * 7, 1.4F, 0xFF3A3630, .4F);
        Scrawl.middle(on, "NOON", 130, 214, 25, 4, 0xFF3A3630, .92F, .4F);
        Scrawl.middle(on, "WILL TELL", 130, 250, 25, 4, 0xFF3A3630, .92F, .4F);
        return on;
    }
    /** Cut out of a newspaper: its headline, lines of small print nobody could read across a room, and its picture. */
    private static Ink clipping(String first, String second, int seed, boolean old) {
        Ink on = paper(284, 236, old ? 0xFFC9B27C : 0xFFD0CAB8, 66 + seed);
        float tall = Math.min(23, 256 * 6 / (Math.max(first.length(), second.length()) * 5.6F - 1.6F));
        Scrawl.middle(on, first, 142, 42, tall, tall * .18F, INK, .95F, 0);
        Scrawl.middle(on, second, 142, 49 + tall, tall, tall * .18F, INK, .95F, 0);
        float top = 59 + 2 * tall;
        on.line(14, top, 270, top, 1.6F, INK, .7F);
        for (int col = 0; col < 3; col++) for (float y = top + 12; y < 226; y += 9) {
            float x = 14 + col * 88;
            if (col == 1 && y < top + 82) continue;
            on.line(x, y, x + 80 - (Ink.hash(col, (int) y, seed) < .2F ? 40 : 8 * Ink.hash(col, (int) y, seed + 1)), y, 3.2F, INK, .38F);
        }
        float x0 = 100, y0 = top + 8, x1 = 184, y1 = top + 74;
        on.rect(x0, y0, x1, y1, old ? 0xFF8A7850 : 0xFF6E6A62, .9F);
        if (old) {
            // Standing wheat, and a ring of it burnt flat.
            for (int row = 0; row < 5; row++) for (int i = 0; i < 28; i++) {
                float x = x0 + 2 + i * 3 + row % 2, y = y0 + 22 + row * 10, in = (float) Math.hypot((x - 142) / 24, (y - y0 - 42) / 13);
                if (in > 1) on.line(x, y, x + 3 * (Ink.hash(i, row, 9) - .5F), y - 9 - 5 * Ink.hash(i, row, 10), 1.3F, 0xFF3B2F18, .75F);
            }
            on.circled(142, y0 + 42, 22, 11, 5, 0xFF1F170B, .8F, 2);
            on.disc(142, y0 + 42, 7, 0xFF1F170B, .6F);
        } else {
            on.disc(142, y0 + 35, 20, 0xFFDAD5C6, .5F);
            on.disc(142, y0 + 35, 15, 0xFF15130F, 1);
        }
        on.rect(118, -4, 166, 9, 0xFFE9DFAE, .55F);
        return on;
    }
    private static Ink sticky(String first, String second) {
        Ink on = paper(196, 128, 0xFFE3BE5A, 81);
        float tall = Math.min(22, 176 * 6 / (Math.max(first.length(), second.length()) * 5.6F - 1.6F));
        Scrawl.middle(on, first, 98, 62 - tall - 5, tall, 3, 0xFF241A12, .95F, .4F);
        Scrawl.middle(on, second, 98, 62 + 7, tall, 3, 0xFF241A12, .95F, .4F);
        return on;
    }
    /** Stuck over the lower corner of a photograph, on whichever side is nearer the middle, clear of the face and the name. */
    private static void stuck(Ink on, Pinned p, Ink note) {
        float side = p.x() < W / 2F ? 1 : -1, dx = side * (p.halfW() - 6 * p.size()), dy = p.halfH() * .3F;
        on.stamp(note, p.x() + dx, p.y() + dy, p.turn() + side * .1F, p.size() * .86F, .45F);
    }

    /** The lamp in the corner: brighter up on the left, and the far corners dim. */
    private static void light(Ink on) {
        for (int y = 0; y < H; y++) for (int x = 0; x < W; x++) {
            float dx = (x - W * .42F) / W, dy = (y - H * .36F) / H, k = 1.08F - .5F * (dx * dx + dy * dy);
            int i = y * W + x, c = on.px[i];
            on.px[i] = 0xFF000000 | Ink.clamp((int) ((c >> 16 & 255) * k)) << 16 | Ink.clamp((int) ((c >> 8 & 255) * (k - .008F))) << 8 | Ink.clamp((int) ((c & 255) * (k - .03F)));
        }
    }
}
