package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.newworld.VolumeTitle;
import com.jayptucker.heroesevolved.client.town.FirstTownClient;
import com.jayptucker.heroesevolved.town.LabGeometry;
import com.jayptucker.heroesevolved.town.TownAheadPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;

/**
 * The lamp on the first town's dome ({@link FirstTownClient}): by night a beam goes round the sky from it, as a
 * lighthouse's does, and it can be seen from much farther off than the world is drawn; its times and its turning are
 * {@link LabGeometry}'s. So can its street lamps, as points of light. And the light that shows between the lab's
 * floorboards then, where there is nothing to light.
 */
final class LampArt {
    private static final float[] BEAM = rgb(0xFFF0CC), WARM = rgb(0xFFC27A);
    /** Farther off than this it is only just seen, in blocks. */
    private static final double SEEN = 2600;

    private LampArt() {}

    /** (The volume's title draws it itself, over the finished picture: {@link TownArt}.) */
    static boolean live() { return FirstTownClient.town() != null && lit(Minecraft.getInstance().level) > 0 && !VolumeTitle.town(); }

    /** How bright they all burn now. */
    static float lit(@Nullable ClientLevel level) { return level == null ? 0 : LabGeometry.lit(level.getDayTime()); }

    /** What is this far off is drawn this many times nearer and smaller, to be inside what the game draws. */
    static double near(Minecraft mc, double far) { return Math.min(1, mc.gameRenderer.getRenderDistance() * 2.4 / (far + LabGeometry.BEAM)); }

    static void drawLive(Canvas c) {
        TownAheadPayload.Place town = FirstTownClient.town();
        if (town == null || c.solid() || VolumeTitle.town()) return;
        Minecraft mc = Minecraft.getInstance();
        float lit = lit(mc.level) * (1 - .55F * mc.level.getRainLevel(c.partial()));
        if (lit <= .01F) return;
        if (town.hidden()) boards(c, town, lit);
        draw(c, town, lit, LabGeometry.angle(mc.level.getGameTime(), c.partial()), 1);
    }

    /** The street lamps and the one on the dome, which points {@code turn} (radians) round and is {@code strong} times as bright as ever. */
    static void draw(Canvas c, TownAheadPayload.Place town, float lit, double turn, float strong) {
        if (!c.soft() || lit <= .01F) return;
        Vec3 lamp = Vec3.atCenterOf(town.lamp()), eye = c.camera();
        double far = lamp.distanceTo(eye);
        // Past what the game draws, all of it is drawn nearer and as much smaller, so that it looks the same.
        double near = near(Minecraft.getInstance(), far);
        streets(c, town, lit, near);
        if (town.dark()) return;   // he is out, and so is his lamp (reborn/Aftermath)
        Vec3 at = eye.add(lamp.subtract(eye).scale(near));
        float s = (float) near, faint = lit * strong * (float) Mth.clamp(1.15 - far / SEEN, 0, 1);
        Vec3 way = new Vec3(Math.cos(turn), .2, Math.sin(turn)).normalize(), to = eye.subtract(lamp).normalize();
        // Thicker the farther off it is seen from, or it would be a hair.
        float wide = (float) (1 + far / 420);
        int n = 12;
        Vec3[] line = new Vec3[n + 1];
        float[] w = new float[n + 1], a = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n;
            line[i] = at.add(way.scale((1.2 + (LabGeometry.BEAM - 1.2) * k) * near));
            w[i] = s * wide * (.55F + 7.5F * k);
            // Made stronger, its far end would show as an edge: it thins out sooner.
            a[i] = Math.min(1, faint * .62F * (float) Math.pow(1 - k, strong > 1 ? 1.8 : 1) * (1 - k * .4F));
        }
        Radiance.column(c, line, w, a, BEAM, .25F, 41);
        // The lamp itself, brighter for the moment the beam comes round to you.
        float square = (float) Math.pow(Math.max(0, way.dot(to)), 60), flash = VisualComfort.reduceFlashing() ? .15F : 1;
        Radiance.glow(c, at, s * wide * (1.5F + 2.2F * strong * strong * strong * square * flash), BEAM, Math.min(1, faint * (.55F + .4F * square * flash)), .5F, .12F, 42);
    }

    /** The town's street lamps past what the game draws of it: each fades in as the lantern itself is lost to sight. */
    private static void streets(Canvas c, TownAheadPayload.Place town, float lit, double near) {
        Vec3 eye = c.camera();
        double drawn = Minecraft.getInstance().gameRenderer.getRenderDistance();
        for (int i = 0; i < town.lights().size(); i++) {
            Vec3 at = Vec3.atCenterOf(town.lights().get(i));
            double far = at.distanceTo(eye);
            float a = lit * (float) (Mth.clamp((far - drawn * .75) / (drawn * .2), 0, 1) * Mth.clamp(1.1 - far / 1400, 0, 1));
            if (a <= .01F) continue;
            Radiance.glow(c, eye.add(at.subtract(eye).scale(near)), (float) ((.7 + far / 260) * near), WARM, a * .7F, .5F, .1F, 70 + i);
        }
    }

    /** Thin and warm, in the seams of the floor round the map table, and what little of it falls on the boards there. */
    private static void boards(Canvas c, TownAheadPayload.Place town, float lit) {
        Vec3 table = Vec3.atBottomCenterOf(town.boards());
        double off = table.distanceTo(c.camera());
        if (off > 20) return;
        float a = lit * (float) Mth.clamp((20 - off) / 8, 0, 1) * (.85F + .15F * Mth.sin(c.time() * .06F));
        if (c.soft()) { Radiance.lamp(c, table.add(0, .3, 0), 2.1F, WARM, a * .5F, false, 0, 60); return; }
        // The threads are a finger over the floor, nearer than the soft lights can be drawn to it: plain ones.
        // Planks are laid along the world's x, four to a block: a thread of light in some of the seams round the table's foot.
        for (float z : new float[] {-1.25F, -.75F, .75F, 1, 1.25F}) {
            int n = 8;
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], bright = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float k = i / (float) n, x = Mth.lerp(k, -1.4F, 1.4F);
                line[i] = table.add(x, .02, z);
                w[i] = .02F;
                bright[i] = a * .75F * Mth.sin(k * Mth.PI) * (.6F + .4F * Mth.sin(x * 5 + z * 9));
            }
            c.ribbon(line, w, WARM, bright);
        }
    }
}
