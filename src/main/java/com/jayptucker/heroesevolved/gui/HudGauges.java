package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.BurnClient;
import com.jayptucker.heroesevolved.network.ClientMomentum;
import com.jayptucker.heroesevolved.network.ClientOverrun;
import com.jayptucker.heroesevolved.network.OverrunStatusPayload;
import com.jayptucker.heroesevolved.speed.SpeedFriction;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.List;

/**
 * The ability HUD's readouts as one compact row of ring gauges under the ability keys (wrapping if it ever runs out of
 * room). Each power adds its rings with {@link Gauge}; each ring is shown only while it has something to say. A ring
 * fills clockwise from the top (or both ways, for a two-sided dial), carries notches at the thresholds that matter, its
 * value in the middle, and a tiny label or a row of pips (for a setting) under it.
 * <p>
 * This class also builds the rings that aren't tied to one power: a speedster's Momentum, run speed and Overrun
 * ({@link #speed}), and anyone's friction heat and burnt skin ({@link #burn}).
 */
public final class HudGauges {
    /** Ring size and spacing, in GUI pixels. */
    public static final int SIZE = 22, STEP = 28, THICK = 3, ROW = SIZE + 11;
    public static final int LABEL = 0xFFCFC6B8;
    private static final int TRACK = 0x90201810, NOTCH = 0xE0FFF6D8;
    private static final int GOLD = 0xFFFFC23A, ORANGE = 0xFFFF8A1E, PALE = 0xFFFFF6D8, VIOLET = 0xFFB49CFF,
            VIOLET_DIM = 0xFF6A5C9A, AMBER = 0xFFFFC23A, RED = 0xFFFF3B1E, EMBER = 0xFFE2541E, GROWING = 0xFF7AD66A;
    private static float friction;

    private HudGauges() {}

    /** One ring. Build with {@link #ring} (or {@link #dial}) and the setters, which return the gauge. */
    public static final class Gauge {
        float from, to, ghost = -1;
        int color, middleColor, labelColor = LABEL, pips, pipsLit, pipColor, ghostColor, nudge;
        String middle = "", label = "";
        float[] notches = {};
        boolean rainbow;
        Decoration decoration;

        private Gauge() {}

        /** A ring filled {@code fill} of the way round (0 to 1), clockwise from the top. */
        public static Gauge ring(float fill, int color) {
            Gauge g = new Gauge();
            g.to = Mth.clamp(fill, 0, 1);
            g.color = color;
            g.middleColor = color;
            return g;
        }

        /** A two-sided dial: negative fills anticlockwise from the top, positive clockwise (-1 to 1, half the ring each way). */
        public static Gauge dial(float value, int color) {
            Gauge g = ring(0, color);
            float v = Mth.clamp(value, -1, 1) * 0.5F;
            g.from = Math.min(0, v);
            g.to = Math.max(0, v);
            return g;
        }

        public Gauge middle(String text) { middle = text; return this; }
        public Gauge middle(String text, int color) { middle = text; middleColor = color; return this; }
        public Gauge label(String text) { label = text; return this; }
        public Gauge label(String text, int color) { label = text; labelColor = color; return this; }
        /** The label under the ring (for the previews' checks). */
        public String labelText() { return label; }
        /** Notches at these fractions of the way round (negative for the anticlockwise side of a dial). */
        public Gauge notches(float... at) { notches = at; return this; }
        /** Pips under the ring for a setting ({@code lit} of {@code count}), with the label drawn small beneath them. */
        public Gauge pips(int count, int lit, int color) { pips = count; pipsLit = lit; pipColor = color; return this; }
        /** What was just spent: a pale arc from the fill on to {@code to} (0 to 1), which the caller shrinks away. */
        public Gauge ghost(float to, int color) { ghost = Mth.clamp(to, 0, 1); ghostColor = color; return this; }
        /** Draws this ring {@code dx} GUI pixels aside from its place in the row: a shake. */
        public Gauge nudge(int dx) { nudge = dx; return this; }
        /** Something more drawn over the ring once it is drawn (a burst, sparks), told where its top-left corner landed. */
        public Gauge decorate(Decoration then) { decoration = then; return this; }
        /** The filled arc runs through every colour, shifting with time. */
        public Gauge rainbow() { rainbow = true; return this; }
        /** The word under the ring (for checks: which rings are in the row). */
        public String label() { return label; }
    }

    /** Extra drawing over one ring, given the corner it was drawn at. */
    @FunctionalInterface
    public interface Decoration {
        void draw(GuiGraphics g, int x, int y);
    }

    /** The server's word on this speedster's friction heat. */
    public static void friction(float heat) { friction = Math.max(0, Math.min(SpeedFriction.MAX, heat)); }

    /** Whether to flash this tick (for readouts at their limit). */
    public static boolean flash() {
        var level = Minecraft.getInstance().level;
        return level != null && (level.getGameTime() / 3) % 2 == 0;
    }

    /** A time in ticks as m:ss. */
    public static String clock(long ticks) {
        long seconds = (ticks + 19) / 20;
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }

    // ------------------------------------------------------------------
    // The rings not tied to one power
    // ------------------------------------------------------------------

    /** A speedster's Momentum (with run-speed pips) and, when there's news, Overrun. */
    public static void speed(List<Gauge> gauges) {
        boolean flash = flash();
        int momentum = ClientMomentum.get();
        int color = momentum >= 100 ? (flash ? PALE : GOLD) : momentum >= 50 ? GOLD : ORANGE;
        int max = ClientMomentum.maximumSpeedStep();
        gauges.add(Gauge.ring(momentum / 100F, color).middle(Integer.toString(momentum))
                .label(max > 0 ? "SPEED " + ClientMomentum.speedStep() : "MOMENTUM")
                .notches(0.3F, 0.5F, 0.6F, 0.8F).pips(max, ClientMomentum.speedStep(), GOLD));
        if (com.jayptucker.heroesevolved.client.ClientCyclone.active()) {
            // Your Cyclone: its speed in pips (scroll to change), and what it is at that speed.
            int speed = com.jayptucker.heroesevolved.client.ClientCyclone.speed(), cmax = com.jayptucker.heroesevolved.client.ClientCyclone.maximum();
            int mode = com.jayptucker.heroesevolved.client.ClientCyclone.mode();
            String word = switch (mode) {
                case com.jayptucker.heroesevolved.network.CycloneStatusPayload.VACUUM -> "VACUUM";
                case com.jayptucker.heroesevolved.network.CycloneStatusPayload.TORNADO -> "TORNADO";
                case com.jayptucker.heroesevolved.network.CycloneStatusPayload.REACTOR -> "NO LIFT";
                default -> "WIND";
            };
            int c = mode == com.jayptucker.heroesevolved.network.CycloneStatusPayload.VACUUM ? 0xFFDCE6EC
                    : mode == com.jayptucker.heroesevolved.network.CycloneStatusPayload.REACTOR ? 0xFFB8E04A : GOLD;
            gauges.add(Gauge.ring(cmax <= 0 ? 0 : speed / (float) cmax, c).middle(Integer.toString(speed)).label(word, c)
                    .pips(cmax, speed, c));
        }
        int state = ClientOverrun.state(), value = ClientOverrun.value();
        switch (state) {
            case OverrunStatusPayload.LOCKED -> {
                // Not yet: Overrun needs run speed 5.
                if (momentum >= 90) gauges.add(Gauge.ring(0, VIOLET_DIM).middle("S5").label("OVERRUN"));
            }
            case OverrunStatusPayload.GATHERING, OverrunStatusPayload.COOLDOWN -> {
                int left = ClientOverrun.secondsLeft();
                gauges.add(Gauge.ring(0, VIOLET_DIM).middle(left >= 60 ? left / 60 + "m" : left + "s", VIOLET).label("OVERRUN"));
            }
            case OverrunStatusPayload.READY, OverrunStatusPayload.BREACH -> {
                boolean breach = state == OverrunStatusPayload.BREACH;
                float fill = breach ? 1 : value / 1000F;
                int c = breach ? (flash ? PALE : VIOLET) : VIOLET;
                gauges.add(Gauge.ring(fill, c).middle(breach ? "GO" : fill > 0 ? Integer.toString(Math.round(fill * 100)) : "OK").label("OVERRUN"));
            }
            default -> { }
        }
    }

    /** Friction heat, while there is any, and burnt skin, while any is burnt. */
    public static void burn(List<Gauge> gauges) {
        var mc = Minecraft.getInstance();
        boolean flash = flash();
        if (friction > 0.5F) {
            boolean burning = friction >= SpeedFriction.BURN, scorching = friction >= SpeedFriction.SCORCH;
            int color = burning ? (flash ? PALE : RED) : scorching ? ORANGE : AMBER;
            gauges.add(Gauge.ring(friction / SpeedFriction.MAX, color).middle(Math.round(friction) + "%")
                    .label(burning ? "EASE OFF!" : "HEAT").notches(SpeedFriction.SCORCH / SpeedFriction.MAX, SpeedFriction.BURN / SpeedFriction.MAX));
        }
        float skin = mc.player == null ? 0 : BurnClient.level(mc.player, 1);
        if (skin > 0.01F) {
            boolean growing = BurnClient.regrowing(mc.player);
            gauges.add(Gauge.ring(skin, growing ? GROWING : EMBER).middle(Math.round(skin * 100) + "%").label(growing ? "REGROW" : "SKIN"));
        }
    }

    /**
     * The solar flare's heat on this player (flare/SolarFlare), while there is any: amber as it rises in the open, red
     * and flashing once it burns ("TAKE COVER").
     */
    public static void flare(List<Gauge> gauges) {
        float heat = com.jayptucker.heroesevolved.client.FlareClient.heat();
        if (heat < 0.02F) return;
        boolean burning = heat >= 1;
        int color = burning ? (flash() ? PALE : RED) : heat > 0.7F ? ORANGE : AMBER;
        gauges.add(Gauge.ring(Math.min(1, heat), color).middle(Math.round(Math.min(1, heat) * 100) + "%")
                .label(burning ? "TAKE COVER" : "SUN", color).notches(0.7F));
    }

    /**
     * The Eclipse armour's Corona, while any piece of it is worn: how much of the worn set's charge is left, white-gold,
     * flashing as the last of it goes; grey and dark while it is dormant.
     */
    public static void corona(List<Gauge> gauges) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        int cap = com.jayptucker.heroesevolved.helix.EclipseArmour.capacity(player);
        if (cap <= 0) return;
        int charge = com.jayptucker.heroesevolved.helix.EclipseArmour.charge(player);
        float fill = charge / (float) cap;
        int color = charge <= 0 ? 0xFF5A5A60 : fill < 0.2F && flash() ? PALE : 0xFFFFD86A;
        gauges.add(Gauge.ring(fill, color).middle(charge <= 0 ? "-" : Integer.toString(charge)).label(charge <= 0 ? "DORMANT"
                : com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.on(com.jayptucker.heroesevolved.styles.Piece.TOTALITY, player.getId()) ? "TOTALITY" : "CORONA", color));
    }

    /**
     * The relic a player's key is for ({@code relic/RelicMoves}): the key itself while it answers, the time left while it rests or while
     * Hiro's hilt holds them apart. Whoever has the power it belongs to has no use for the key, and no ring.
     */
    public static void relic(List<Gauge> gauges) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;
        var stack = com.jayptucker.heroesevolved.network.ClientRelicsWorn.forKey(player);
        // The Red Signal Lamp, while it is holding something: a runner's own speed, or everybody near.
        var lamp = com.jayptucker.heroesevolved.item.RedSignalLampItem.on(player);
        float holds = com.jayptucker.heroesevolved.item.RedSignalLampItem.holds(lamp, player.level());
        if (holds > 0) { gauges.add(Gauge.ring(holds, 0xFFFF5A3C).middle(Integer.toString(com.jayptucker.heroesevolved.item.RedSignalLampItem.seconds(lamp, player.level()))).label("HELD", 0xFFFF5A3C)); return; }
        var move = com.jayptucker.heroesevolved.relic.RelicMoves.Move.of(stack);
        if (move == null) return;
        int color = switch (move) { case HILT -> VIOLET; case COMPASS -> 0xFFD8A552; case LENS -> 0xFFFFE7A8; case LAMP -> 0xFFFF5A3C; };
        String name = move.id.toUpperCase(java.util.Locale.ROOT);
        var apart = com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.boundTo(com.jayptucker.heroesevolved.styles.Piece.RELIC_APART, player.getId());
        var through = com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.boundTo(com.jayptucker.heroesevolved.styles.Piece.RELIC_THROUGH, player.getId());
        if (apart != null && (through == null || through.start() < apart.start())) {
            float left = com.jayptucker.heroesevolved.relic.RelicGeometry.APART_LASTS - apart.age(1);
            if (left > 0) { gauges.add(Gauge.ring(left / com.jayptucker.heroesevolved.relic.RelicGeometry.APART_LASTS, PALE).middle(Integer.toString((int) (left + 19) / 20)).label("APART", VIOLET)); return; }
        }
        long rests = com.jayptucker.heroesevolved.relic.RelicMoves.left(stack, player.level());
        String key = com.jayptucker.heroesevolved.input.ModKeyMappings.RELIC.getTranslatedKeyMessage().getString();
        gauges.add(rests > 0 ? Gauge.ring(1 - rests / (float) move.every, 0xFF8A8078).middle(rests >= 1200 ? clock(rests) : (rests + 19) / 20 + "s").label(name)
                : Gauge.ring(1, color).middle(key.length() <= 3 ? key : "OK").label(name, color));
    }

    // ------------------------------------------------------------------
    // Drawing
    // ------------------------------------------------------------------

    /**
     * Draws the rings in rows at {@code x, y}, each ring given room for its label (OVERCHARGED is wider than a ring),
     * wrapping at the screen's edge so several powers' rings (an empath carrying two) stack as neat rows under the
     * ability keys; returns the y below them.
     */
    public static int row(GuiGraphics g, int x, int y, List<Gauge> gauges) {
        if (gauges.isEmpty()) return y;
        var font = Minecraft.getInstance().font;
        int[][] at = layout(gauges.stream().mapToInt(gauge -> font.width(gauge.label)).toArray(), x, g.guiWidth() - x);
        int rows = 0;
        for (int i = 0; i < gauges.size(); i++) {
            draw(g, gauges.get(i), at[i][0], y + at[i][1] * ROW);
            rows = Math.max(rows, at[i][1] + 1);
        }
        return y + rows * ROW;
    }

    /** Room a ring takes in its row: a ring's step, or its label's width (drawn at half size) and a little air. */
    public static int width(int labelWidth) {
        return Math.max(STEP, (labelWidth + 1) / 2 + 6);
    }

    /**
     * Where each ring goes, as {x, row}: left to right from {@code left}, a ring wider than a step centred in its room, and
     * a new row when the next would pass {@code right}. Pure arithmetic, so a test can check it without a screen.
     */
    public static int[][] layout(int[] labelWidths, int left, int right) {
        int[][] at = new int[labelWidths.length][];
        int cursor = left, row = 0;
        for (int i = 0; i < labelWidths.length; i++) {
            int room = width(labelWidths[i]);
            if (cursor > left && cursor + Math.max(SIZE, room - 6) > right) { cursor = left; row++; }
            at[i] = new int[] {cursor + (room - STEP) / 2, row};
            cursor += room;
        }
        return at;
    }

    /** One ring on its own, its top-left corner at {@code x, y} (for a readout centred on the screen). */
    public static void at(GuiGraphics g, int x, int y, Gauge gauge) { draw(g, gauge, x, y); }

    private static void draw(GuiGraphics g, Gauge gauge, int x, int y) {
        var mc = Minecraft.getInstance();
        x += gauge.nudge;
        float cx = x + SIZE / 2F, cy = y + SIZE / 2F, outer = SIZE / 2F, inner = outer - THICK;
        Matrix4f pose = g.pose().last().pose();
        VertexConsumer out = g.bufferSource().getBuffer(RenderType.gui());
        // A dark disc behind, so the number reads over any sky.
        arc(out, pose, cx, cy, 0, inner, 0, 1, 0x70000000);
        arc(out, pose, cx, cy, inner, outer, 0, 1, TRACK);
        if (gauge.to - gauge.from > 0.001F) {
            if (gauge.rainbow) {
                long time = mc.level == null ? 0 : mc.level.getGameTime();
                int steps = Math.max(1, (int) Math.ceil((gauge.to - gauge.from) * 24));
                for (int i = 0; i < steps; i++) {
                    float a = gauge.from + (gauge.to - gauge.from) * i / steps, b = gauge.from + (gauge.to - gauge.from) * (i + 1) / steps;
                    arc(out, pose, cx, cy, inner, outer, a, b, 0xFF000000 | Mth.hsvToRgb(((a + time / 200F) % 1F + 1F) % 1F, 0.6F, 1F));
                }
            } else arc(out, pose, cx, cy, inner, outer, gauge.from, gauge.to, gauge.color);
        }
        if (gauge.ghost > gauge.to + 0.004F) arc(out, pose, cx, cy, inner, outer, gauge.to, gauge.ghost, gauge.ghostColor);
        for (float notch : gauge.notches) arc(out, pose, cx, cy, inner - 0.5F, outer + 0.5F, notch - 0.006F, notch + 0.006F, NOTCH);
        g.flush();
        // The value in the middle, small enough to fit.
        if (!gauge.middle.isEmpty()) {
            float scale = mc.font.width(gauge.middle) > 14 ? 0.5F : 0.75F;
            small(g, gauge.middle, cx, cy - 4 * scale, scale, gauge.middleColor);
        }
        // Under it, pips for a setting and a label.
        float under = y + SIZE + 2;
        if (gauge.pips > 0) {
            // More than fit under the ring stand in two rows.
            int rows = gauge.pips > 7 ? 2 : 1, row = (gauge.pips + rows - 1) / rows, w = 3, gap = 1, total = row * (w + gap) - gap;
            int px = Math.round(cx - total / 2F);
            for (int i = 0; i < gauge.pips; i++) {
                int x0 = px + i % row * (w + gap), y0 = (int) under + 1 + i / row * 3;
                g.fill(x0, y0, x0 + w, y0 + 2, i < gauge.pipsLit ? gauge.pipColor : 0x60FFFFFF);
            }
            small(g, gauge.label, cx, under + 4 * rows, 0.5F, gauge.labelColor);
        } else {
            small(g, gauge.label, cx, under + 1, 0.5F, gauge.labelColor);
        }
        if (gauge.decoration != null) gauge.decoration.draw(g, x, y);
    }

    /** Text centred on {@code cx}, at {@code scale}. */
    private static void small(GuiGraphics g, String text, float cx, float y, float scale, int color) {
        if (text.isEmpty()) return;
        var font = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().translate(cx, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, -font.width(text) / 2, 0, color, true);
        g.pose().popPose();
    }

    /** A ring segment from {@code from} to {@code to} of the way round (clockwise from the top), between two radii. */
    static void arc(VertexConsumer out, Matrix4f pose, float cx, float cy, float r0, float r1, float from, float to, int color) {
        int segments = Math.max(2, (int) Math.ceil((to - from) * 48));
        for (int i = 0; i < segments; i++) {
            float a0 = Mth.TWO_PI * (from + (to - from) * i / segments) - Mth.HALF_PI;
            float a1 = Mth.TWO_PI * (from + (to - from) * (i + 1) / segments) - Mth.HALF_PI;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0), c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            out.addVertex(pose, cx + c0 * r0, cy + s0 * r0, 0).setColor(color);
            out.addVertex(pose, cx + c1 * r0, cy + s1 * r0, 0).setColor(color);
            out.addVertex(pose, cx + c1 * r1, cy + s1 * r1, 0).setColor(color);
            out.addVertex(pose, cx + c0 * r1, cy + s0 * r1, 0).setColor(color);
        }
    }
}
