package com.jayptucker.heroesevolved.client.block;

import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.events.EclipseCalendarBlock;
import com.jayptucker.heroesevolved.events.EclipseCalendarBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Prints the Eclipse Calendar's page (Trello #294) over its plain model: the day and tonight's moon in the red header;
 * a grid of the cycle's days, the days gone crossed out in red, today ringed and the Eclipse's day a black sun in a gold
 * ring (a ring of fire's, a small one in a burning one); and at the foot how long until it ("IN 3 DAYS", "TODAY · NOON", "NOW"). The page is 112 units across (one unit
 * an eighth of a texel), drawn like a sign's text; nothing is drawn from further than {@link #READ} blocks away.
 */
public final class EclipseCalendarRenderer implements BlockEntityRenderer<EclipseCalendarBlockEntity> {
    private static final float PAGE = 112, SCALE = (14 / 16F) / PAGE;
    private static final double READ = 24;
    private static final int INK = 0xFF2B2420, MUTED = 0xFF8E8070, RED = 0xFFB0282A, WHITE = 0xFFF8EFE0,
            SUN = 0xFF141218, CORONA = 0xFFF0C454, FIRE = 0xFFE8641E, HOT = 0xFFFFE9B4, NIGHT = 0xFF3A3448, MOON = 0xFFF2EEDC;
    /** Days a row holds; a cycle longer than {@link #MOST_DAYS} shows only its countdown. */
    private static final int ROW = 5, MOST_DAYS = 30;

    private final Font font;

    public EclipseCalendarRenderer(BlockEntityRendererProvider.Context context) { this.font = context.getFont(); }

    @Override public boolean shouldRender(EclipseCalendarBlockEntity calendar, Vec3 camera) {
        return Vec3.atCenterOf(calendar.getBlockPos()).closerThan(camera, READ);
    }

    @Override public void render(EclipseCalendarBlockEntity calendar, float partial, PoseStack pose, MultiBufferSource buffers,
                                 int light, int overlay) {
        if (calendar.getLevel() == null) return;
        var facing = calendar.getBlockState().getValue(EclipseCalendarBlock.FACING);
        pose.pushPose();
        // Into the page's own space: its front faces +Z, x to the reader's right, the top-left corner at the origin.
        pose.translate(.5, .5, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));
        pose.translate(-7 / 16F, 7 / 16F, -7 / 16F + .0015F);
        pose.scale(SCALE, -SCALE, SCALE);
        Matrix4f m = pose.last().pose();
        VertexConsumer fill = buffers.getBuffer(RenderType.textBackground());
        // Every shape first, then the words: taking the font's buffer ends the shapes' one.
        java.util.List<Runnable> words = new java.util.ArrayList<>();

        long dayTime = calendar.getLevel().getDayTime();
        long today = EclipseCalendar.day(dayTime);
        long next = calendar.nextDay();
        int interval = calendar.interval();

        // The header: tonight's moon on the left, the day in the middle.
        moon(fill, m, 13, 20, 6, EclipseCalendar.moonPhase(com.jayptucker.heroesevolved.data.EclipseSky.of(calendar.getLevel()), dayTime), light);
        words.add(() -> text(buffers, m, "DAY " + (today + 1), PAGE / 2 + 6, 16, WHITE, 1.1F, light));

        // The cycle's days: the last is the Eclipse's.
        if (next >= 0 && interval <= MOST_DAYS) {
            long first = next - interval + 1;
            int rows = (interval + ROW - 1) / ROW;
            float cell = 20, top = 44, height = Math.min(22, 52F / rows);
            float left = (PAGE - ROW * cell) / 2;
            for (int i = 0; i < interval; i++) {
                long day = first + i;
                float x = left + (i % ROW) * cell, y = top + (i / ROW) * height;
                float cx = x + cell / 2, cy = y + height / 2;
                boolean eclipse = i == interval - 1;
                if (eclipse && calendar.ring()) {
                    disc(fill, m, cx, cy, height * .47F, BASE, FIRE, light);
                    disc(fill, m, cx, cy, height * .38F, (BASE + OVER) / 2, HOT, light);
                    disc(fill, m, cx, cy, height * .24F, OVER, SUN, light);
                } else if (eclipse) {
                    disc(fill, m, cx, cy, height * .42F, BASE, CORONA, light);
                    disc(fill, m, cx, cy, height * .30F, OVER, SUN, light);
                } else {
                    String number = String.valueOf(i + 1);
                    int ink = day < today ? MUTED : INK;
                    float size = height < 14 ? .7F : 1;
                    words.add(() -> text(buffers, m, number, cx, cy - 3.5F * size, ink, size, light));
                }
                if (day < today && !(eclipse && calendar.active())) cross(fill, m, cx, cy, height * .32F, light);
                if (day == today) ring(fill, m, cx, cy, height * .48F, RED, light);
            }
        }

        // The foot: how long until it.
        String foot = calendar.active() ? calendar.ring() ? "RING OF FIRE" : "ECLIPSE NOW" : next < 0 ? "" : next == today ? "TODAY · NOON"
                : "IN " + (next - today) + (next - today == 1 ? " DAY" : " DAYS");
        if (!foot.isEmpty()) {
            int ink = calendar.active() || next == today ? RED : INK;
            words.add(() -> text(buffers, m, foot, PAGE / 2, 99, ink, .95F, light));
        }
        words.forEach(Runnable::run);
        pose.popPose();
    }

    private void text(MultiBufferSource buffers, Matrix4f page, String text, float cx, float y, int color, float size, int light) {
        Matrix4f m = new Matrix4f(page).translate(cx - font.width(text) * size / 2, y, .1F).scale(size, size, 1);
        font.drawInBatch(text, 0, 0, color, false, m, buffers, Font.DisplayMode.NORMAL, 0, light);
    }

    /**
     * Shapes stack in layers a little apart, nearer the reader for each (+Z), so two drawn over each other never fight
     * for the same depth (the black sun over its gold ring came out striped): {@link #BASE} on the paper, {@link #OVER}
     * on a base shape, {@link #MARK} the pen marks over everything. The words go at +0.1.
     */
    private static final float BASE = -.12F, OVER = -.06F, MARK = 0;

    private static void quad(VertexConsumer v, Matrix4f m, float x0, float y0, float x1, float y1, float z, int color, int light) {
        v.addVertex(m, x0, y0, z).setColor(color).setLight(light);
        v.addVertex(m, x0, y1, z).setColor(color).setLight(light);
        v.addVertex(m, x1, y1, z).setColor(color).setLight(light);
        v.addVertex(m, x1, y0, z).setColor(color).setLight(light);
    }

    /** A filled disc as rows of one-unit strips, so it stays crisp like the page's pixels. */
    private static void disc(VertexConsumer v, Matrix4f m, float cx, float cy, float r, float z, int color, int light) {
        for (float y = -r; y < r; y += 1) {
            float mid = y + .5F, half = (float) Math.sqrt(Math.max(0, r * r - mid * mid));
            if (half > 0) quad(v, m, cx - half, cy + y, cx + half, cy + y + 1, z, color, light);
        }
    }

    /** A ring a unit and a half thick, like a pen circling the day. */
    private static void ring(VertexConsumer v, Matrix4f m, float cx, float cy, float r, int color, int light) {
        int steps = 28;
        for (int i = 0; i < steps; i++) {
            double a = i * Math.PI * 2 / steps;
            float x = cx + (float) Math.cos(a) * r, y = cy + (float) Math.sin(a) * r;
            quad(v, m, x - .8F, y - .8F, x + .8F, y + .8F, MARK, color, light);
        }
    }

    /** A red cross through a day gone. */
    private static void cross(VertexConsumer v, Matrix4f m, float cx, float cy, float r, int light) {
        for (float t = -r; t <= r; t += .7F) {
            quad(v, m, cx + t - .6F, cy + t - .6F, cx + t + .6F, cy + t + .6F, MARK, RED, light);
            quad(v, m, cx + t - .6F, cy - t - .6F, cx + t + .6F, cy - t + .6F, MARK, RED, light);
        }
    }

    /**
     * The moon as it will look tonight: vanilla's phases (0 full, 4 new; 5 to 7 waxing, lit on the right). Each strip of
     * the disc is lit from the terminator, an ellipse whose width follows the phase, to the lit limb.
     */
    private static void moon(VertexConsumer v, Matrix4f m, float cx, float cy, float r, int phase, int light) {
        disc(v, m, cx, cy, r, BASE, NIGHT, light);
        double angle = switch (phase) { case 0 -> Math.PI; case 1, 7 -> Math.PI * .75; case 2, 6 -> Math.PI / 2; case 3, 5 -> Math.PI / 4; default -> 0; };
        boolean waxing = phase >= 5;
        float k = (float) Math.cos(angle);
        for (float y = -r; y < r; y += 1) {
            float mid = y + .5F, half = (float) Math.sqrt(Math.max(0, r * r - mid * mid));
            if (half <= 0) continue;
            float edge = k * half;
            // Lit from the terminator to the limb: the right side waxing, the left waning.
            if (waxing) { if (half > edge) quad(v, m, cx + edge, cy + y, cx + half, cy + y + 1, OVER, MOON, light); }
            else if (half > edge) quad(v, m, cx - half, cy + y, cx - edge, cy + y + 1, OVER, MOON, light);
        }
    }
}
