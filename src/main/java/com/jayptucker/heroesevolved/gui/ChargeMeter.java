package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.ability.PowerResources;
import com.jayptucker.heroesevolved.client.ClientCharge;
import com.jayptucker.heroesevolved.electro.ElectroGeometry;
import com.jayptucker.heroesevolved.network.ClientPowerState;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.List;

/**
 * Electrokinesis's stored Charge at a glance: a ring gauge in the row of every power's readouts under the ability keys
 * at the top left ({@link HudGauges}, built by {@link AbilitySlotHudOverlay}). Whoever can use Charge sees it (an
 * electrokinetic, or an empath carrying Electrokinesis: {@link ClientPowerState#holds}), and like the other rings only
 * while it has something to say: any Charge, or a spend or refusal still showing.
 *
 * <ul>
 *   <li>Fills smoothly clockwise from the top, blue, turning ion-bright from Charged (the notch at half, read from
 *   {@code ElectroGeometry}, as the server's).</li>
 *   <li>Full: the ring flashes white and ion, a ring of light bursts off it as it fills, and little sparks crackle off
 *   its rim while it stays full. The word under it reads OVERCHARGED.</li>
 *   <li>Spent: what went is left as a pale arc that shrinks away a moment later, and the middle flashes.</li>
 *   <li>A move refused for lack of Charge shakes it and reddens the number, as the stamina bar does for stamina.</li>
 * </ul>
 */
public final class ChargeMeter {
    private static final int BLUE = 0xFF5588FF, ION = 0xFF84D5FF, CORE = 0xFFEAF5FF, DIM = 0xFF6F86C8, REFUSED = 0xFFFF8A8A;

    private ChargeMeter() {}

    /** Whether the local player can use Charge: Electrokinesis of their own, or a set of it they carry as an empath. */
    public static boolean shown() {
        return ClientPowerState.holds(PowerResources.Resource.CHARGE);
    }

    /** Adds the Charge ring to the row of power readouts, when there is something to show. */
    public static void gauges(List<HudGauges.Gauge> gauges, float partial) {
        if (!shown()) return;
        ClientCharge.Body charge = ClientCharge.self();
        int refused = charge.sinceRefusal();
        if (charge.charge() == 0 && charge.trail() < .5F && charge.shown(partial) < .5F && refused >= 40 && charge.sinceSpend() >= 30)
            return;
        // A refusal shakes the ring for the first half second.
        int shake = refused < 12 ? Math.round(Mth.sin((refused + partial) * 2.4F) * (12 - refused) * .3F) : 0;
        float shown = charge.shown(partial);
        float fill = ElectroGeometry.chargeShare(shown), trail = ElectroGeometry.chargeShare(charge.trail());
        boolean full = charge.full(), charged = charge.charge() >= ElectroGeometry.CHARGED;
        boolean flash = HudGauges.flash();
        int color = full ? (flash ? CORE : ION) : charged ? ION : BLUE;
        String word = full ? "OVERCHARGED" : charged ? "CHARGED" : "CHARGE";
        int labelColor = full ? color : charged ? ION : HudGauges.LABEL;
        int middle = refused < 20 ? REFUSED : charge.charge() == 0 ? DIM : full ? CORE : 0xFFDCEBFF;
        // The trail fades as it shrinks.
        float age = Math.min(1, charge.sinceSpend() / 30F);
        int ghost = argb(.9F - .4F * age, CORE);
        gauges.add(HudGauges.Gauge.ring(fill, color).ghost(trail, ghost)
                .middle(Integer.toString(charge.charge()), middle).label(word, labelColor)
                .notches(ElectroGeometry.chargeShare(ElectroGeometry.CHARGED)).nudge(shake)
                .decorate((g, x, y) -> decorate(g, charge, x, y, partial, full)));
    }

    /** The flashes and sparks the plain ring has none of. */
    private static void decorate(GuiGraphics g, ClientCharge.Body charge, int x, int y, float partial, boolean full) {
        float cx = x + HudGauges.SIZE / 2F, cy = y + HudGauges.SIZE / 2F, outer = HudGauges.SIZE / 2F, inner = outer - HudGauges.THICK;
        Matrix4f pose = g.pose().last().pose();
        VertexConsumer out = g.bufferSource().getBuffer(RenderType.gui());
        boolean drew = false;
        // Just filled: a ring of light bursts off the rim and fades.
        float sinceFull = charge.sinceFull() + partial;
        if (full && sinceFull < 12) {
            float k = sinceFull / 12, r = outer + 1 + 6 * k;
            HudGauges.arc(out, pose, cx, cy, r - 1.2F, r, 0, 1, argb(.85F * (1 - k), CORE));
            drew = true;
        }
        // Just spent: the middle flashes pale and fades.
        float sinceSpend = charge.sinceSpend() + partial;
        if (sinceSpend < 8) {
            HudGauges.arc(out, pose, cx, cy, 0, inner, 0, 1, argb(.45F * (1 - sinceSpend / 8), CORE));
            drew = true;
        }
        // Refused: the track flashes white for a moment.
        float sinceRefusal = charge.sinceRefusal() + partial;
        if (sinceRefusal < 10) {
            HudGauges.arc(out, pose, cx, cy, inner, outer, 0, 1, argb(.7F * (1 - sinceRefusal / 10), 0xFFFFFFFF));
            drew = true;
        }
        // Full: a few jagged sparks crackle off the rim, struck again every other tick, each somewhere new.
        if (full) {
            var level = Minecraft.getInstance().level;
            long tick = level == null ? 0 : level.getGameTime();
            int strike = (int) (tick / 2);
            for (int i = 0; i < 3; i++) {
                int seed = strike * 31 + i * 7;
                if (hash(seed, 1) < .35F) continue;
                float angle = Mth.TWO_PI * hash(seed, 2), reach = 3 + 3 * hash(seed, 3);
                float ca = Mth.cos(angle), sa = Mth.sin(angle);
                float x0 = cx + ca * (outer - .5F), y0 = cy + sa * (outer - .5F);
                // Two kinks out from the rim.
                float kink = (hash(seed, 4) - .5F) * 2.4F;
                float x1 = cx + ca * (outer + reach * .5F) - sa * kink, y1 = cy + sa * (outer + reach * .5F) + ca * kink;
                float x2 = cx + ca * (outer + reach), y2 = cy + sa * (outer + reach);
                int c = argb(.9F, hash(seed, 5) < .5F ? CORE : ION);
                line(out, pose, x0, y0, x1, y1, .9F, c);
                line(out, pose, x1, y1, x2, y2, .7F, c);
            }
            drew = true;
        }
        if (drew) g.flush();
    }

    /** A straight line {@code width} wide, as a quad. */
    private static void line(VertexConsumer out, Matrix4f pose, float x0, float y0, float x1, float y1, float width, int color) {
        float dx = x1 - x0, dy = y1 - y0, len = Mth.sqrt(dx * dx + dy * dy);
        if (len < .01F) return;
        float nx = -dy / len * width / 2, ny = dx / len * width / 2;
        // Wound as HudGauges' arcs are (the GUI culls back faces).
        out.addVertex(pose, x0 - nx, y0 - ny, 0).setColor(color);
        out.addVertex(pose, x0 + nx, y0 + ny, 0).setColor(color);
        out.addVertex(pose, x1 + nx, y1 + ny, 0).setColor(color);
        out.addVertex(pose, x1 - nx, y1 - ny, 0).setColor(color);
    }

    private static int argb(float alpha, int rgb) {
        return Mth.clamp(Math.round(alpha * 255), 0, 255) << 24 | rgb & 0xFFFFFF;
    }

    private static float hash(int a, int b) {
        int h = a * 0x27D4EB2D ^ b * 0x165667B1;
        h ^= h >>> 15; h *= 0x85EBCA6B; h ^= h >>> 13;
        return (h & 0xFFFFFF) / (float) 0x1000000;
    }
}
