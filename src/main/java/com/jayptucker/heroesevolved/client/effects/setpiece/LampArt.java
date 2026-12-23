package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.town.FirstTownClient;
import com.jayptucker.heroesevolved.town.LabGeometry;
import com.jayptucker.heroesevolved.town.TownAheadPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;

/**
 * The lamp on the first town's dome ({@link FirstTownClient}): by night a beam goes round the sky from it, as a
 * lighthouse's does, and it can be seen from much farther off than the world is drawn; its times and its turning are
 * {@link LabGeometry}'s. And the light that shows between the lab's floorboards then, where there is nothing to light.
 */
final class LampArt {
    private static final float[] BEAM = rgb(0xFFF0CC), WARM = rgb(0xFFC27A);
    /** Farther off than this it is only just seen, in blocks. */
    private static final double SEEN = 2600;

    private LampArt() {}

    static boolean live() { return FirstTownClient.town() != null && lit() > 0; }

    private static float lit() {
        var level = Minecraft.getInstance().level;
        return level == null ? 0 : LabGeometry.lit(level.getDayTime());
    }

    static void drawLive(Canvas c) {
        TownAheadPayload.Place town = FirstTownClient.town();
        if (town == null || !c.soft()) return;
        Minecraft mc = Minecraft.getInstance();
        float lit = lit() * (1 - .55F * mc.level.getRainLevel(c.partial()));
        if (lit <= .01F) return;
        Vec3 lamp = Vec3.atCenterOf(town.lamp()), eye = c.camera();
        double far = lamp.distanceTo(eye);
        // Past what the game draws, all of it is drawn nearer and as much smaller, so that it looks the same.
        double most = mc.gameRenderer.getRenderDistance() * 2.4, near = Math.min(1, most / (far + LabGeometry.BEAM));
        Vec3 at = eye.add(lamp.subtract(eye).scale(near));
        float s = (float) near, faint = lit * (float) Mth.clamp(1.15 - far / SEEN, 0, 1);
        double turn = LabGeometry.angle(mc.level.getGameTime(), c.partial());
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
            a[i] = faint * .62F * (1 - k) * (1 - k * .4F);
        }
        Radiance.column(c, line, w, a, BEAM, .25F, 41);
        // The lamp itself, brighter for the moment the beam comes round to you.
        float square = (float) Math.pow(Math.max(0, way.dot(to)), 60), flash = VisualComfort.reduceFlashing() ? .15F : 1;
        Radiance.glow(c, at, s * wide * (1.5F + 2.2F * square * flash), BEAM, faint * (.55F + .4F * square * flash), .5F, .12F, 42);
        if (town.hidden()) boards(c, town, lit);
    }

    /** Thin and warm, in the seams of the floor round the map table and a little way up its sides. */
    private static void boards(Canvas c, TownAheadPayload.Place town, float lit) {
        Vec3 table = Vec3.atBottomCenterOf(town.boards());
        double off = table.distanceTo(c.camera());
        if (off > 20) return;
        float a = lit * .9F * (float) Mth.clamp((20 - off) / 8, 0, 1) * (.85F + .15F * Mth.sin(c.time() * .06F));
        // Planks are laid along the world's x, four to a block: a thread of light in some of the seams round the table's foot.
        for (float z : new float[] {-1.25F, -.75F, .75F, 1, 1.25F}) {
            int n = 8;
            Vec3[] line = new Vec3[n + 1];
            float[] w = new float[n + 1], bright = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float k = i / (float) n, x = Mth.lerp(k, -1.4F, 1.4F);
                line[i] = table.add(x, .012, z);
                w[i] = .022F;
                bright[i] = a * Mth.sin(k * Mth.PI) * (.6F + .4F * Mth.sin(x * 5 + z * 9));
            }
            Radiance.column(c, line, w, bright, WARM, .6F, 60 + z);
        }
        for (int i = 0; i < 4; i++) {
            Vec3 out = new Vec3(i == 0 ? 1 : i == 1 ? -1 : 0, 0, i == 2 ? 1 : i == 3 ? -1 : 0), along = new Vec3(out.z, 0, out.x);
            Vec3 foot = table.add(out.scale(.52)).add(0, .01, 0);
            Radiance.panel(c, foot.add(0, .34, 0), foot, along, .44F, .47F, WARM, a * (i % 2 == 0 ? 1 : .6F), 1, .8F, 50 + i);
        }
    }
}
