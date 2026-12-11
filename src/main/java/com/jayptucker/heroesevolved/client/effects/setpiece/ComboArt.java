package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ComboClient;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.network.ClientCombo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * The glow on a foe two players could combo, drawn live for every one in reach: once a second a thin gold ring rises up
 * the body from the feet to the crown, and two small glints wink on it between rings; the foe the key would take gets a
 * ring at its feet. Once a window is open on a foe, a gold ring lies around its feet and closes clockwise as the window
 * runs out, a bright bead at its end, so both players can read the time left without the HUD. The same for every pair,
 * so a player learns one signal. The outline itself is the vanilla glow, coloured by {@code GlowColourMixin}.
 */
final class ComboArt {
    private static final float[] HALO = rgb(0xE8A43C), GOLD = rgb(0xFFD27A), CORE = rgb(0xFFF8E6);

    private ComboArt() {}

    /**
     * Something to draw: a foe that glows, or a window open. Once only {@code armed()}, which is true all the time for
     * anyone past Power Level 3, so every set piece's pass ran every frame with nothing in it (December 2026 audit).
     */
    static boolean live() {
        return !ClientCombo.windows().isEmpty() || !foes().isEmpty();
    }

    private static net.minecraft.client.multiplayer.ClientLevel foundIn;
    private static long foundAt = Long.MIN_VALUE;
    private static List<LivingEntity> found = List.of();

    /** The foes that glow, searched for once a tick rather than in every frame's passes. */
    private static List<LivingEntity> foes() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || !ComboClient.armed()) { found = List.of(); foundIn = null; return found; }
        long tick = mc.level.getGameTime();
        if (foundIn != mc.level || foundAt != tick) {
            foundIn = mc.level;
            foundAt = tick;
            found = mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(PowerCombos.SEARCH),
                    ComboClient::glows);
        }
        return found;
    }

    static void drawLive(Canvas c) {
        if (!c.glow() || !live()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        float now = c.time();
        LivingEntity aimed = ComboClient.aimed();
        boolean thin = mc.options.particles().get() == ParticleStatus.MINIMAL;
        for (LivingEntity foe : foes()) {
            if (!foe.isAlive()) continue;
            // The body a combo strikes: a boss's is framed by PowerCombos (the Dragon's chest, the Rift Wither's middle).
            Vec3 feet = PowerCombos.feet(foe, c.partial);
            float h = PowerCombos.height(foe), r = PowerCombos.width(foe) * .62F + .12F;
            float bright = foe == aimed ? 1.35F : 1;
            // Each foe's ring starts at its own moment, so a crowd doesn't pulse in step.
            float p = frac(now / 20F + hash(foe.getId(), 3));
            float a = sin(PI * p) * .85F * bright;
            Vec3 at = feet.add(0, h * (.04 + .96 * p), 0);
            c.ring(at, UP, r, .085F, 0, TWO_PI, HALO, a * .3F);
            c.ring(at, UP, r, .03F, 0, TWO_PI, GOLD, a * .8F);
            c.ring(at, UP, r, .011F, 0, TWO_PI, CORE, a);
            if (!thin) for (int i = 0; i < 2; i++) {
                // A glint winks once between rings, at a seeded place on the body.
                float wink = frac(now / 20F + hash(foe.getId(), 10 + i) + .5F);
                float flash = smooth(0, .12F, wink) * (1 - smooth(.12F, .3F, wink));
                if (flash < .02F) continue;
                float ang = hash(foe.getId(), 20 + i + (int) (now / 20)) * TWO_PI;
                Vec3 spot = feet.add(cos(ang) * r * .9, h * (.3 + .6 * hash(foe.getId(), 30 + i + (int) (now / 20))), sin(ang) * r * .9);
                c.glow(spot, .16F, GOLD, flash * .6F * bright);
                c.glow(spot, .06F, CORE, flash * bright);
            }
            if (foe == aimed && ComboClient.windowOn(foe) == null) {
                // The one the key would take: a still ring at its feet.
                Vec3 floor = feet.add(0, .04, 0);
                float pulse = .75F + .25F * sin(now * .35F);
                c.ring(floor, UP, r + .35F, .07F, 0, TWO_PI, HALO, .35F * pulse);
                c.ring(floor, UP, r + .35F, .022F, 0, TWO_PI, GOLD, .9F * pulse);
            }
        }
        // The windows: a ring at the foe's feet that closes as the time runs out.
        for (ClientCombo.Window w : ClientCombo.windows()) {
            Entity foe = c.level.getEntity(w.target());
            if (foe == null || !foe.isAlive()) continue;
            float left = ClientCombo.left(w) / (float) PowerCombos.WINDOW;
            if (left <= 0) continue;
            Vec3 floor = PowerCombos.feet(foe, c.partial).add(0, .05, 0);
            float r = PowerCombos.width(foe) * .62F + .75F;
            // The last two seconds hurry: the ring beats faster.
            float beat = left < .25F ? .7F + .3F * sin(now * 1.4F) : .85F + .15F * sin(now * .4F);
            float sweep = TWO_PI * left;
            // Clockwise from the front of the foe (as seen from above), like the HUD ring.
            float start = -HALF_PI;
            c.ring(floor, UP, r, .14F, start, start + sweep, HALO, .3F * beat);
            c.ring(floor, UP, r, .05F, start, start + sweep, GOLD, .9F * beat);
            c.ring(floor, UP, r, .018F, start, start + sweep, CORE, beat);
            c.ring(floor, UP, r, .012F, 0, TWO_PI, GOLD, .18F);
            Vec3 bead = floor.add(cos(start + sweep) * r, 0, sin(start + sweep) * r);
            c.glow(bead, .3F, GOLD, .7F * beat);
            c.glow(bead, .1F, CORE, beat);
        }
    }
}
