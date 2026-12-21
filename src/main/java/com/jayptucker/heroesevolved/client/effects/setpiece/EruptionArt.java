package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.EruptionFilm;
import com.jayptucker.heroesevolved.flare.EruptionGeometry;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.lwjgl.opengl.GL11;

import static com.jayptucker.heroesevolved.flare.EruptionGeometry.*;
import static net.minecraft.util.Mth.*;

/**
 * The eruption film's stage (flare/EruptionGeometry, docs/time-travel-plan.md, "The eruption and the countdown"), drawn
 * over the whole frame after the world: black space and its stars, then the shot's set in shapes, never particles. One
 * palette: the gold of the Eclipse light, the white of the strike, the sun's orange, and the twenty gifts' own colours
 * in the threads of the wave until the sun takes it.
 * <ol>
 *   <li>Out of the End: the island and its pillars; the core swells in its heart and the wave tears up out of the void.</li>
 *   <li>Across space: chasing the wave's front, its threads streaming past, stars streaking by, the sun ahead.</li>
 *   <li>The strike: the sun's face; the wave sinks into it and it flares white, rings running over its surface.</li>
 *   <li>The eruption: a loop of plasma lifts off its edge and blows open into the ejection: a bright front, a dark
 *   hollow, a twisted bright core, with a fainter shock ahead.</li>
 *   <li>Toward Earth: Earth close by, lit from the side (seas, land, clouds), the sun small behind it; the ejection's front closing.</li>
 * </ol>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class EruptionArt {
    private static final float[] GOLD = Canvas.rgb(0xFFC94A), WHITE = Canvas.rgb(0xFFF7E4), ORANGE = Canvas.rgb(0xFF7A22), HOT = Canvas.rgb(0xFFD866),
            PLASMA = Canvas.rgb(0xFFAE45), DEEP = Canvas.rgb(0xC8361A), CORONA = Canvas.rgb(0xFFE6A6), STAR = Canvas.rgb(0xDCE6FF),
            VOID = Canvas.rgb(0x2A1440), STONE = Canvas.rgb(0xCFCF96), OBSIDIAN = Canvas.rgb(0x1C1428), SEA = Canvas.rgb(0x1A4A8E),
            LAND = Canvas.rgb(0x3F6E34), DESERT = Canvas.rgb(0xA88C5A), ICE = Canvas.rgb(0xE8F0F6), CLOUD = Canvas.rgb(0xF2F5FA),
            AIR = Canvas.rgb(0x6FAEFF), NIGHT = Canvas.rgb(0x0A1020), CITY = Canvas.rgb(0xFFC76A), AURORA = Canvas.rgb(0x5BFF9A);
    private static final int GIFTS = 21;
    private static final Canvas CANVAS = new Canvas();
    private static final Vec3 UP = new Vec3(0, 1, 0), EAST = new Vec3(1, 0, 0), SOUTH = new Vec3(0, 0, 1);

    private EruptionArt() {}

    private static float[] gift(int i) { return Canvas.rgb(MimicColors.color(i)); }

    // ------------------------------------------------------------------
    // The frame
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float t = EruptionFilm.t(partial);
        Minecraft mc = Minecraft.getInstance();
        if (t < 0 || mc.level == null) return;
        Vec3 eye = EruptionGeometry.camera(t)[0];
        Canvas c = CANVAS;
        c.cx = eye.x; c.cy = eye.y; c.cz = eye.z;
        c.partial = partial;
        c.level = mc.level;
        c.daylight = 1;
        c.effectTime = t;
        c.lag = 0;
        // Its own lens: the world's is as deep as the render distance (two chunks see 128 blocks), the stage reaches
        // thousands, and no bobbing or hurt tilt belongs in a film.
        Matrix4f world = new Matrix4f(RenderSystem.getProjectionMatrix());
        VertexSorting sorting = RenderSystem.getVertexSorting();
        Matrix4f proj = event.getProjectionMatrix();
        float fovy = (float) Math.toRadians(EruptionGeometry.LENS), aspect = proj.m11() / proj.m00();
        RenderSystem.setProjectionMatrix(new Matrix4f().setPerspective(fovy, aspect, .5F, 6000F), VertexSorting.DISTANCE_TO_ORIGIN);
        Matrix4fStack view = RenderSystem.getModelViewStack();
        view.pushMatrix();
        view.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();
        try {
            // Space over everything the world drew.
            RenderSystem.clearColor(0, 0, 0, 1);
            RenderSystem.clear(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
            RenderSystem.enableDepthTest();
            RenderSystem.disableCull();
            RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            pass(c, Canvas.Pass.SOLID, t);
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            pass(c, Canvas.Pass.SOFT, t);
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            pass(c, Canvas.Pass.GLOW, t);
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.warn("The eruption film failed to draw", broken);
        } finally {
            c.effectTime = Float.NaN;
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            view.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setProjectionMatrix(world, sorting);
        }
    }

    private static void pass(Canvas c, Canvas.Pass pass, float t) {
        c.pass = pass;
        c.out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        try {
            draw(c, t);
        } finally {
            MeshData mesh = c.out.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
            c.out = null;
        }
    }

    /** The film at {@code t}: the stars, then the shot's set. */
    static void draw(Canvas c, float t) {
        float s = into(t);
        Shot shot = shot(t);
        stars(c, shot);
        switch (shot) {
            case LEAVE -> leave(c, s);
            case CROSS -> cross(c, s);
            case STRIKE -> strike(c, s);
            case ERUPT -> erupt(c, s);
            case EARTH -> earth(c, s);
        }
    }

    // ------------------------------------------------------------------
    // Space
    // ------------------------------------------------------------------

    /** Far stars round the lens (they never slide: the lens drifts, not the sky), dim and violet over the End. */
    private static void stars(Canvas c, Shot shot) {
        if (!c.glow()) return;
        Vec3 eye = c.camera();
        boolean end = shot == Shot.LEAVE;
        for (int i = 0; i < 520; i++) {
            float u = Canvas.hash(701, i) * 2 - 1, a = Canvas.hash(703, i) * TWO_PI, r = sqrt(1 - u * u);
            Vec3 dir = new Vec3(r * cos(a), u, r * sin(a));
            float bright = .25F + .75F * Canvas.hash(707, i) * Canvas.hash(709, i);
            c.glow(eye.add(dir.scale(3000)), 3.2F + 5 * bright, end && i % 3 == 0 ? Canvas.mix(STAR, VOID, .4F) : STAR, (end ? .45F : .8F) * bright);
        }
        // The End's sky has a violet haze below the island; open space has none.
        if (end) c.glow(eye.add(0, -1600, 0), 1800, VOID, .35F);
    }

    // ------------------------------------------------------------------
    // 1. Out of the End
    // ------------------------------------------------------------------

    private static void leave(Canvas c, float s) {
        float swell = EruptionGeometry.smooth(SWELL, LIFT, s), lift = Math.max(0, s - LIFT);
        float front = frontHeight(s);
        // How brightly the core lights the island: swelling, held while the column stands, easing as the front leaves.
        float light = swell * (1 - .55F * EruptionGeometry.smooth(40, 100, s));
        if (c.solid()) island(c, light);
        Vec3 core = new Vec3(0, 3, 0);
        if (c.glow()) {
            float comfort = VisualComfort.reduceFlashing() ? .45F : 1;
            c.glow(core, 2 + 12 * swell + (lift > 0 ? 6 : 0), WHITE, (.4F + .6F * swell) * comfort);
            c.glow(core, 8 + 30 * swell, GOLD, .55F * swell);
            // The twenty gifts reaching out of him before it lifts.
            if (lift <= 0) for (int i = 0; i < GIFTS; i++) {
                float a = i * TWO_PI / GIFTS, tilt = (Canvas.hash(711, i) - .3F) * 1.2F;
                Vec3 dir = new Vec3(cos(a), tilt, sin(a)).normalize();
                c.line(core, core.add(dir.scale(4 + 26 * swell * (.6F + .4F * Canvas.hash(713, i)))), .5F + .8F * swell, gift(i), swell, 0);
            }
        }
        if (lift <= 0) return;
        float radius = frontRadius(front);
        Vec3 top = new Vec3(0, front, 0);
        // The column it leaves behind, widening as it climbs.
        float fade = 1 - .5F * EruptionGeometry.smooth(75, 100, s);
        if (c.soft()) c.revolve(new Vec3(0, 2, 0), front - 2, u -> 3 + u * radius * .55F, GOLD, .22F * fade, Canvas.PLAIN);
        if (c.glow()) c.revolve(new Vec3(0, 1, 0), front - 1, u -> 1.2F + u * radius * .16F, WHITE, .5F * fade, Canvas.PLAIN);
        if (c.glow()) {
            // Its front: a bright dome, white at its crown, the gifts' colours round its rim.
            cap(c, top.subtract(0, radius * .35, 0), UP, radius, 1.25F, GOLD, .75F, 2);
            c.glow(top, radius * 1.3F, WHITE, .7F);
            for (int i = 0; i < GIFTS; i++) {
                float a = i * TWO_PI / GIFTS + s * .04F;
                c.ring(top.subtract(0, radius * .2, 0), UP, radius * (.8F + .15F * Canvas.hash(717, i)), radius * .04F, a, a + TWO_PI / GIFTS * .7F, gift(i), .75F);
            }
            // The gifts' threads, wound round the column from the island to the front.
            int steps = 18;
            for (int i = 0; i < GIFTS; i++) {
                Vec3[] thread = new Vec3[steps];
                for (int k = 0; k < steps; k++) {
                    float u = k / (float) (steps - 1), h = 2 + u * (front - 2);
                    float a = i * TWO_PI / GIFTS + u * 1.3F + s * .05F, r = 2.5F + u * radius * .8F;
                    thread[k] = new Vec3(cos(a) * r, h, sin(a) * r);
                }
                c.ribbon(thread, .6F + radius * .03F, gift(i), .2F, .9F);
            }
            // The blast across the island's top.
            float out = lift * 3.4F;
            float blast = 1 - EruptionGeometry.smooth(0, 40, lift);
            c.ring(new Vec3(0, .8, 0), UP, out, 1.6F, 0, TWO_PI, GOLD, .8F * blast);
            c.ring(new Vec3(0, .8, 0), UP, out * .9F, .7F, 0, TWO_PI, WHITE, .6F * blast);
        }
    }

    /** The End's island: a pale top, a jagged underside tapering into the void, and its ring of dark pillars. */
    private static void island(Canvas c, float light) {
        int around = 48;
        float[] col = new float[3];
        for (int j = 0; j < around; j++) {
            float a0 = j * TWO_PI / around, a1 = (j + 1) * TWO_PI / around;
            float r0 = ISLAND_RADIUS * (.86F + .14F * Canvas.hash(721, j)), r1 = ISLAND_RADIUS * (.86F + .14F * Canvas.hash(721, (j + 1) % around));
            // The top: lit by the core, brightest round it.
            for (int ring = 0; ring < 6; ring++) {
                float u0 = ring / 6F, u1 = (ring + 1) / 6F;
                double x00 = cos(a0) * r0 * u0, z00 = sin(a0) * r0 * u0, x01 = cos(a1) * r1 * u0, z01 = sin(a1) * r1 * u0;
                double x10 = cos(a0) * r0 * u1, z10 = sin(a0) * r0 * u1, x11 = cos(a1) * r1 * u1, z11 = sin(a1) * r1 * u1;
                float k0 = .2F + light * 1.3F * (float) Math.exp(-u0 * 2.6F), k1 = .2F + light * 1.3F * (float) Math.exp(-u1 * 2.6F);
                float[] near = top(k0, col.clone()), far = top(k1, new float[3]);
                c.v(x00, 0, z00, near, 1); c.v(x10, 0, z10, far, 1); c.v(x11, 0, z11, far, 1);
                c.v(x00, 0, z00, near, 1); c.v(x11, 0, z11, far, 1); c.v(x01, 0, z01, near, 1);
            }
            // The underside: rings narrowing to a point far below, ragged.
            int rows = 8;
            for (int row = 0; row < rows; row++) {
                float u0 = row / (float) rows, u1 = (row + 1) / (float) rows;
                float w0 = (float) Math.pow(1 - u0, 1.4), w1 = (float) Math.pow(1 - u1, 1.4);
                float j0 = .8F + .25F * Canvas.hash(731 + row, j), j1 = .8F + .25F * Canvas.hash(731 + row, (j + 1) % around);
                float k0 = .2F + .15F * light * (1 - u0), k1 = .2F + .15F * light * (1 - u1);
                float[] upper = Canvas.mix(STONE, OBSIDIAN, .35F + .5F * u0).clone(), lower = Canvas.mix(STONE, OBSIDIAN, .35F + .5F * u1).clone();
                for (int q = 0; q < 3; q++) { upper[q] *= k0 / .35F; lower[q] *= k1 / .35F; }
                double y0 = -u0 * ISLAND_DEPTH, y1 = -u1 * ISLAND_DEPTH;
                double ax = cos(a0) * r0 * w0 * j0, az = sin(a0) * r0 * w0 * j0, bx = cos(a1) * r1 * w0 * j1, bz = sin(a1) * r1 * w0 * j1;
                double cx = cos(a1) * r1 * w1 * j1, cz = sin(a1) * r1 * w1 * j1, dx = cos(a0) * r0 * w1 * j0, dz = sin(a0) * r0 * w1 * j0;
                c.v(ax, y0, az, upper, 1); c.v(bx, y0, bz, upper, 1); c.v(cx, y1, cz, lower, 1);
                c.v(ax, y0, az, upper, 1); c.v(cx, y1, cz, lower, 1); c.v(dx, y1, dz, lower, 1);
            }
        }
        // The pillars, standing dark against the light.
        for (int i = 0; i < PILLARS; i++) {
            float a = i * TWO_PI / PILLARS + .3F, h = 14 + 16 * Canvas.hash(741, i);
            float[] dark = OBSIDIAN.clone();
            for (int q = 0; q < 3; q++) dark[q] = Math.min(1, dark[q] * (1 + 2.4F * light));
            c.box(new Vec3(cos(a) * PILLAR_RING, h / 2, sin(a) * PILLAR_RING), 2.2F, h / 2, 2.2F, a, 0, 0, dark, 1);
        }
    }

    private static float[] top(float k, float[] into) {
        float warm = Math.min(1, Math.max(0, k - .2F));
        for (int q = 0; q < 3; q++) into[q] = Math.min(1, Mth.lerp(warm * .5F, STONE[q], GOLD[q]) * k);
        return into;
    }

    // ------------------------------------------------------------------
    // 2. Across space
    // ------------------------------------------------------------------

    private static void cross(Canvas c, float s) {
        float sunR = crossSun(s);
        if (c.solid()) globe(c, CROSS_SUN, sunR, 24, 48, (nx, ny, nz, into) -> sunSkin(c, CROSS_SUN, nx, ny, nz, s, null, 0, into));
        if (c.glow()) {
            c.glow(CROSS_SUN, sunR * 1.6F, HOT, .5F);
            c.glow(CROSS_SUN, sunR * 3.4F, ORANGE, .22F);
            // Stars streaking past: the wave is that fast.
            for (int i = 0; i < 360; i++) {
                float a = Canvas.hash(751, i) * TWO_PI, r = 18 + 260 * Canvas.hash(753, i) * Canvas.hash(757, i) + 10;
                float z = STREAM_DEPTH - 60 - ((Canvas.hash(759, i) * STREAM_DEPTH + s * STREAM) % STREAM_DEPTH);
                float near = clamp((z + 60) / 120, 0, 1) * clamp((STREAM_DEPTH - 60 - z) / 300, 0, 1);
                Vec3 at = new Vec3(cos(a) * r, sin(a) * r, z);
                c.line(at, at.add(0, 0, STREAM * 3), .35F + r * .002F, STAR, .9F * near, 0);
            }
            // The front, just ahead: a bow of light with a white heart, the gifts' threads streaming back past the lens.
            float pulse = 1 + .05F * sin(s * .6F);
            Vec3 head = new Vec3(0, 0, CHASE);
            cap(c, head.subtract(0, 0, 14), SOUTH, 24 * pulse, 1.3F, GOLD, .7F, 2);
            c.glow(head.add(0, 0, 6), 8 * pulse, WHITE, .7F);
            c.glow(head, 28, GOLD, .22F);
            int steps = 14;
            for (int i = 0; i < GIFTS; i++) {
                Vec3[] thread = new Vec3[steps];
                float a0 = i * TWO_PI / GIFTS;
                for (int k = 0; k < steps; k++) {
                    float u = k / (float) (steps - 1), a = a0 + u * 1.4F + s * .03F, r = 16 + 18 * u + 2 * sin(s * .3F + i + u * 6);
                    thread[k] = new Vec3(cos(a) * r, sin(a) * r, CHASE - 6 - u * 120);
                }
                c.ribbon(thread, 1.1F, gift(i), .9F, 0);
            }
        }
    }

    // ------------------------------------------------------------------
    // 3. The strike
    // ------------------------------------------------------------------

    private static void strike(Canvas c, float s) {
        Vec3 sun = Vec3.ZERO;
        Vec3 at = IMPACT_AT, normal = at.normalize();
        float after = s - IMPACT;
        if (c.solid()) globe(c, sun, STRIKE_SUN, 40, 80, (nx, ny, nz, into) -> sunSkin(c, sun, nx, ny, nz, s, normal, after, into));
        if (c.glow()) corona(c, sun, STRIKE_SUN, s, after > 0 ? Math.max(0, 1 - after / 60) : 0);
        if (!c.glow()) return;
        if (after < 0) {
            // It comes in from behind the lens, white at its head, the gifts' threads trailing.
            float k = clamp(s / IMPACT, 0, 1), eased = k * k;
            Vec3 head = STRIKE_FROM.lerp(at, eased), back = STRIKE_FROM.lerp(at, Math.max(0, eased - .35F));
            c.glow(head, 9, WHITE, 1);
            c.glow(head, 22, GOLD, .6F);
            c.line(back, head, 5, GOLD, 0, .9F);
            for (int i = 0; i < GIFTS; i++) {
                Vec3 side = new Vec3(Canvas.hash(761, i) - .5, Canvas.hash(763, i) - .5, 0).scale(18);
                c.line(back.add(side), head, .9F, gift(i), 0, .8F);
            }
            return;
        }
        // The flare: a white flash, a hot patch where it went in, and rings running out over the surface.
        float comfort = VisualComfort.reduceFlashing() ? .4F : 1;
        float burst = 12 + Math.min(after, 24) * 1.8F;
        c.glow(lifted(c, at, burst), burst, WHITE, flash(s) * comfort);
        c.glow(lifted(c, at, 22), 22, WHITE, .35F + .45F * (float) Math.exp(-after / 30));
        c.glow(lifted(c, at, 45), 45, GOLD, .3F);
        for (int j = 0; j < 3; j++) {
            float spread = after * .018F - j * .12F;
            if (spread <= 0 || spread > 1.3F) continue;
            float fade = (1 - spread / 1.3F);
            surfaceRing(c, sun, STRIKE_SUN * 1.004F, normal, spread, 1.6F, j == 0 ? WHITE : GOLD, .8F * fade);
        }
        // A jet of plasma thrown straight back out of the wound.
        float jet = EruptionGeometry.smooth(0, 30, after) * (1 - EruptionGeometry.smooth(50, 100, after));
        c.line(at, at.add(normal.scale(8 + 50 * jet)), 6 * jet, PLASMA, .8F * jet, 0);
        c.line(at, at.add(normal.scale(6 + 34 * jet)), 2.2F * jet, WHITE, .9F * jet, 0);
    }

    // ------------------------------------------------------------------
    // 4. The eruption
    // ------------------------------------------------------------------

    private static void erupt(Canvas c, float s) {
        Vec3 sun = Vec3.ZERO;
        if (c.solid()) globe(c, sun, ERUPT_SUN, 40, 80, (nx, ny, nz, into) -> sunSkin(c, sun, nx, ny, nz, s + 400, null, 0, into));
        if (c.glow()) corona(c, sun, ERUPT_SUN, s, 0);
        float foot = .2F;
        Vec3 f1 = new Vec3(cos(foot), sin(foot), 0).scale(ERUPT_SUN), f2 = new Vec3(cos(-foot), sin(-foot), 0).scale(ERUPT_SUN);
        float broke = Math.max(0, s - BREAK);
        if (c.glow()) {
            // The loop, rising and straining; after it breaks, its legs still tie the ejection to the sun.
            float h = loopHeight(s), open = EruptionGeometry.smooth(BREAK - 6, BREAK + 20, s);
            int steps = 22;
            for (int strand = 0; strand < 4; strand++) {
                Vec3[] arc = new Vec3[steps];
                float lean = (strand - 1.5F) * 1.4F;
                for (int k = 0; k < steps; k++) {
                    float u = k / (float) (steps - 1);
                    Vec3 base = f1.lerp(f2, u);
                    float bulge = sin(PI * u) * (h + strand * 1.5F) * (1 - open);
                    // Once broken, the arc stretches out to the ejection's back.
                    Vec3 stretched = base.add(EAST.scale(bulge)).add(0, 0, lean);
                    if (open > 0) {
                        // Its far end in the same order as its feet (top to top), so the legs open into a funnel, not a figure eight.
                        Vec3 tail = new Vec3(ejectionOut(s) - ejectionRadius(s) * .6F, (.5F - u) * ejectionRadius(s) * .9F, lean * 2);
                        stretched = stretched.lerp(base.lerp(tail, sin(PI * u)), open);
                    }
                    arc[k] = stretched;
                }
                c.ribbon(arc, strand == 0 ? 2.2F : 4.6F - strand * .7F, strand == 0 ? WHITE : strand == 1 ? GOLD : PLASMA, .85F, .85F);
                // Hot plasma along it, not a wire.
                if (strand == 1) for (int k = 1; k < steps - 1; k += 2) c.glow(arc[k], 6, PLASMA, .22F);
            }
            // The footpoints flare as it lets go: two bright ribbons on the surface.
            float flare = EruptionGeometry.smooth(BREAK - 10, BREAK, s) * (1 - EruptionGeometry.smooth(BREAK + 20, BREAK + 90, s));
            for (Vec3 f : new Vec3[] {f1, f2}) {
                c.glow(lifted(c, f, 6 + 10 * flare), 6 + 10 * flare, WHITE, .3F + .6F * flare);
                c.line(f.add(0, 0, -7), f.add(0, 0, 7), 1.6F, WHITE, .8F * flare, .8F * flare);
            }
        }
        if (broke <= 0) return;
        Vec3 centre = new Vec3(ejectionOut(s), 0, 0);
        float r = ejectionRadius(s), grow = EruptionGeometry.smooth(0, 18, broke);
        if (c.soft()) {
            // Its body: a faint gold fill, and the dark hollow behind the front.
            cap(c, centre, EAST, r, 1.35F, PLASMA, .16F * grow, 0);
            cap(c, centre.subtract(r * .15, 0, 0), EAST, r * .7F, 1.1F, Canvas.rgb(0x05030A), .35F * grow, 0);
        }
        if (c.glow()) {
            // Its front, bright at the rim, and a fainter shock running ahead of it.
            cap(c, centre, EAST, r, 1.35F, GOLD, .9F * grow, 2.2F);
            cap(c, centre.add(r * .1, 0, 0), EAST, r * 1.28F, 1.2F, CORONA, .3F * grow, 3);
            c.glow(centre.add(r * .55, 0, 0), r * .6F, WHITE, .25F * grow);
            // Its bright core: the twisted rope of what was the loop.
            int steps = 40;
            Vec3 heart = centre.subtract(r * .35, 0, 0);
            for (int strand = 0; strand < 3; strand++) {
                Vec3[] rope = new Vec3[steps];
                for (int k = 0; k < steps; k++) {
                    float u = k / (float) (steps - 1) * TWO_PI, twist = u * 3 + strand * TWO_PI / 3 + s * .05F;
                    float ring = r * .3F, tube = r * .11F;
                    rope[k] = heart.add(Math.cos(twist) * tube, Math.cos(u) * (ring + Math.sin(twist) * tube), Math.sin(u) * (ring + Math.sin(twist) * tube));
                }
                c.ribbon(rope, 1.4F + r * .05F, strand == 0 ? WHITE : PLASMA, .9F, .9F);
            }
            // The gifts' light, still threaded through it.
            for (int i = 0; i < GIFTS; i += 2) {
                float a = i * TWO_PI / GIFTS + s * .02F;
                Vec3 dir = new Vec3(.55, cos(a), sin(a)).normalize();
                c.line(heart, centre.add(dir.scale(r * .95)), .5F + r * .01F, gift(i), .45F * grow, 0);
            }
        }
    }

    // ------------------------------------------------------------------
    // 5. Toward Earth
    // ------------------------------------------------------------------

    private static void earth(Canvas c, float s) {
        // Lit from between the far sun and the lens (a film's cheat): backlit, it was a dark disc with a rim; lit from the
        // side, its seas, land, clouds and the cities on its night side say it is Earth.
        Vec3 earth = Vec3.ZERO, light = EARTH_SUN.normalize().add(c.camera().normalize().scale(1.1)).normalize();
        float d = frontFromSun(s), near = clamp((d - 300) / 200, 0, 1);
        if (c.solid()) {
            globe(c, EARTH_SUN, FAR_SUN, 14, 28, (nx, ny, nz, into) -> sunSkin(c, EARTH_SUN, nx, ny, nz, s, null, 0, into));
            globe(c, earth, EARTH_RADIUS, 56, 112, (nx, ny, nz, into) -> earthSkin(nx, ny, nz, light, s, into));
        }
        if (c.soft()) {
            // Its clouds, lit on the day side.
            globe(c, earth, EARTH_RADIUS * 1.012F, 48, 96, (nx, ny, nz, into) -> {
                float lit = clamp((float) (nx * light.x + ny * light.y + nz * light.z) * 1.4F + .15F, 0, 1);
                float cloud = clamp((fbm(nx * 3.1F + s * .002F + 7, ny * 3.6F, nz * 3.1F - 2, 4) - .5F) * 3.2F, 0, 1);
                into[0] = CLOUD[0] * lit; into[1] = CLOUD[1] * lit; into[2] = CLOUD[2] * lit; into[3] = cloud * .75F * Math.max(.05F, lit);
            });
            // The ejection's body, faint behind its front.
            cap(c, EARTH_SUN, SOUTH.reverse(), d * .97F, .5F, PLASMA, .07F, 0);
        }
        if (!c.glow()) return;
        c.glow(EARTH_SUN, FAR_SUN * 5, CORONA, .7F);
        c.glow(EARTH_SUN, FAR_SUN * 14, ORANGE, .2F);
        // Earth's air: a thin blue rim on the lit side.
        globe(c, earth, EARTH_RADIUS * 1.05F, 24, 48, (nx, ny, nz, into) -> {
            Vec3 eye = c.camera();
            double vx = eye.x - nx * EARTH_RADIUS, vy = eye.y - ny * EARTH_RADIUS, vz = eye.z - nz * EARTH_RADIUS, l = Math.sqrt(vx * vx + vy * vy + vz * vz);
            float facing = (float) Math.abs((nx * vx + ny * vy + nz * vz) / l), rim = (1 - facing) * (1 - facing);
            float lit = clamp((float) (nx * light.x + ny * light.y + nz * light.z) + .35F, 0, 1);
            into[0] = AIR[0]; into[1] = AIR[1]; into[2] = AIR[2]; into[3] = .9F * rim * lit;
        });
        // The front: a vast bubble of the sun's own plasma, bright at its edge, closing on Earth.
        cap(c, EARTH_SUN, SOUTH.reverse(), d, .55F, GOLD, .75F, 2.5F);
        cap(c, EARTH_SUN, SOUTH.reverse(), d * 1.06F, .5F, CORONA, .25F, 3);
        // Streaks from the sun out to the front, showing how fast it comes.
        for (int i = 0; i < 70; i++) {
            float a = Canvas.hash(771, i) * TWO_PI, tilt = .42F * sqrt(Canvas.hash(773, i));
            Vec3 dir = new Vec3(sin(tilt) * cos(a), sin(tilt) * sin(a), -cos(tilt));
            float lead = (Canvas.hash(777, i) * .3F + s * .004F) % .3F;
            Vec3 tip = EARTH_SUN.add(dir.scale(d * (1 - lead))), tail = EARTH_SUN.add(dir.scale(d * Math.max(0, .78F - lead)));
            c.line(tail, tip, 1.5F + 2 * Canvas.hash(779, i), i % 7 == 0 ? gift(i % GIFTS) : PLASMA, 0, .55F);
        }
        // The first auroras at Earth's poles as the front nears.
        if (near > 0) for (int pole = -1; pole <= 1; pole += 2) {
            Vec3 at = new Vec3(0, pole * EARTH_RADIUS * .93, 0);
            c.ring(at, UP, EARTH_RADIUS * .36F, 1.1F, 0, TWO_PI, AURORA, .7F * near);
            c.ring(at.add(0, pole * .4, 0), UP, EARTH_RADIUS * .3F, .6F, 0, TWO_PI, Canvas.rgb(0xB070FF), .4F * near);
        }
    }

    // ------------------------------------------------------------------
    // Bodies
    // ------------------------------------------------------------------

    /** A colour (and alpha) for each point of a globe, from its outward normal. */
    interface Skin { void at(float nx, float ny, float nz, float[] into); }

    private static final float[] SA = new float[4], SB = new float[4], SC = new float[4], SD = new float[4];

    /** A sphere whose every point takes its own colour from {@code skin}: the sun's face, Earth, its air. */
    static void globe(Canvas c, Vec3 at, float radius, int rows, int cols, Skin skin) {
        for (int i = 0; i < rows; i++) {
            float p0 = PI * i / rows, p1 = PI * (i + 1) / rows;
            for (int j = 0; j < cols; j++) {
                float t0 = TWO_PI * j / cols, t1 = TWO_PI * (j + 1) / cols;
                float ax = sin(p0) * cos(t0), ay = cos(p0), az = sin(p0) * sin(t0);
                float bx = sin(p0) * cos(t1), by = ay, bz = sin(p0) * sin(t1);
                float cx = sin(p1) * cos(t1), cy = cos(p1), cz = sin(p1) * sin(t1);
                float dx = sin(p1) * cos(t0), dy = cy, dz = sin(p1) * sin(t0);
                skin.at(ax, ay, az, SA); skin.at(bx, by, bz, SB); skin.at(cx, cy, cz, SC); skin.at(dx, dy, dz, SD);
                vertex(c, at, radius, ax, ay, az, SA); vertex(c, at, radius, bx, by, bz, SB); vertex(c, at, radius, cx, cy, cz, SC);
                vertex(c, at, radius, ax, ay, az, SA); vertex(c, at, radius, cx, cy, cz, SC); vertex(c, at, radius, dx, dy, dz, SD);
            }
        }
    }

    private static void vertex(Canvas c, Vec3 at, float r, float nx, float ny, float nz, float[] col) {
        c.v(at.x + nx * r, at.y + ny * r, at.z + nz * r, col[0], col[1], col[2], col[3]);
    }

    /** The sun's face: hot gold where it faces you, deepening to orange and red at its edge, mottled; white where it was struck. */
    private static void sunSkin(Canvas c, Vec3 sun, float nx, float ny, float nz, float time, Vec3 struck, float after, float[] into) {
        Vec3 eye = c.camera();
        double vx = eye.x - sun.x, vy = eye.y - sun.y, vz = eye.z - sun.z, l = Math.sqrt(vx * vx + vy * vy + vz * vz);
        float mu = Math.max(0, (float) ((nx * vx + ny * vy + nz * vz) / l));
        // Darker toward the edge, as a real sun is, and boiling in broad cells (finer ones alias on the mesh as stripes).
        float limb = .5F + .5F * (float) Math.pow(mu, .4);
        float cells = .78F + .44F * fbm(nx * 6.5F + time * .004F, ny * 6.5F - time * .003F, nz * 6.5F + 11, 3);
        for (int q = 0; q < 3; q++) {
            float base = mu < .45F ? Mth.lerp(mu / .45F, DEEP[q], ORANGE[q]) : Mth.lerp((mu - .45F) / .55F, ORANGE[q], HOT[q]);
            into[q] = Math.min(1, base * limb * cells);
        }
        if (struck != null && after > 0) {
            float near = Math.max(0, (float) (nx * struck.x + ny * struck.y + nz * struck.z));
            float burn = (float) Math.pow(near, 30) * (.6F + .4F * (float) Math.exp(-after / 50));
            for (int q = 0; q < 3; q++) into[q] = Math.min(1, Mth.lerp(burn, into[q], WHITE[q]));
        }
        into[3] = 1;
    }

    /** Earth: blue seas, green and tan land, ice at the poles, lit from {@code light}; its dark side dotted with cities. */
    private static void earthSkin(float nx, float ny, float nz, Vec3 light, float time, float[] into) {
        float day = clamp((float) (nx * light.x + ny * light.y + nz * light.z) * 1.6F + .12F, 0, 1);
        float land = fbm(nx * 1.9F + 3.1F, ny * 1.9F - 1.7F, nz * 1.9F + .4F, 4);
        boolean ground = land > .54F, ice = Math.abs(ny) > .87F + .05F * noise(nx * 5, 3, nz * 5);
        float[] base;
        if (ice) base = ICE;
        else if (ground) base = Canvas.mix(LAND, DESERT, clamp((1 - Math.abs(ny) * 2.2F) * (land - .5F) * 6, 0, 1));
        else base = Canvas.mix(SEA, Canvas.rgb(0x2E7FB0), clamp((land - .48F) * 14, 0, 1));
        float cities = ground && !ice && day < .2F ? clamp((noise(nx * 46, ny * 46, nz * 46) - .66F) * 5, 0, 1) * (1 - day / .2F) : 0;
        for (int q = 0; q < 3; q++) into[q] = Math.min(1, base[q] * day + NIGHT[q] * (1 - day) + CITY[q] * cities);
        into[3] = 1;
    }

    /** A glow at a point on a body's surface, moved toward the lens by its own size so the body doesn't cut it off. */
    private static Vec3 lifted(Canvas c, Vec3 at, float radius) {
        return at.add(c.camera().subtract(at).normalize().scale(radius));
    }

    /** The sun's corona: a soft glow round it and a few loops of fire standing off its edge. */
    private static void corona(Canvas c, Vec3 sun, float radius, float s, float flare) {
        c.glow(sun, radius * 1.3F, HOT, .55F + .3F * flare);
        c.glow(sun, radius * 2.1F, GOLD, .3F + .2F * flare);
        c.glow(sun, radius * 4, ORANGE, .14F + .15F * flare);
        Vec3 eye = c.camera(), toEye = eye.subtract(sun).normalize();
        Vec3 side = toEye.cross(UP).normalize(), up = side.cross(toEye).normalize();
        for (int k = 0; k < 6; k++) {
            float at = k * 2.39996F + s * .004F * (k % 2 == 0 ? 1 : -1), span = .1F + .04F * (k % 3);
            float rise = radius * (.12F + .08F * sin(s * .05F + k * 1.3F));
            int steps = 12;
            Vec3[] arc = new Vec3[steps];
            for (int i = 0; i < steps; i++) {
                float u = i / (float) (steps - 1), a = at + (u - .5F) * span * 2, h = radius + sin(PI * u) * rise;
                arc[i] = sun.add(side.scale(cos(a) * h)).add(up.scale(sin(a) * h));
            }
            c.ribbon(arc, radius * .09F, ORANGE, .22F, .22F);
            c.ribbon(arc, radius * .035F, PLASMA, .8F, .8F);
        }
    }

    /**
     * A spherical cap round {@code centre}, facing along {@code axis}, out to {@code half} radians from it: bright at its
     * rim where you see it edge-on when {@code rim} is above 0 (the power of that falloff), even when it is 0.
     */
    static void cap(Canvas c, Vec3 centre, Vec3 axis, float radius, float half, float[] col, float alpha, float rim) {
        if (alpha <= .003F || radius <= 0) return;
        Vec3 n = axis.normalize(), u = Math.abs(n.y) > .9 ? n.cross(EAST).normalize() : n.cross(UP).normalize(), v = n.cross(u);
        int rows = 14, cols = 40;
        Vec3 eye = c.camera();
        double[][] p = new double[(rows + 1) * (cols + 1)][];
        float[] a = new float[(rows + 1) * (cols + 1)];
        for (int i = 0; i <= rows; i++) {
            float phi = half * i / rows;
            for (int j = 0; j <= cols; j++) {
                float th = TWO_PI * j / cols;
                Vec3 dir = n.scale(cos(phi)).add(u.scale(sin(phi) * cos(th))).add(v.scale(sin(phi) * sin(th)));
                Vec3 at = centre.add(dir.scale(radius));
                Vec3 toEye = eye.subtract(at);
                float facing = (float) Math.abs(dir.dot(toEye) / (toEye.length() + 1e-6));
                float edge = rim <= 0 ? 1 : .12F + .88F * (float) Math.pow(1 - facing, rim);
                // Fading toward the cap's own edge, so it ends soft instead of in a hard ring.
                float soft = 1 - EruptionGeometry.smooth(half * .7F, half, phi);
                int k = i * (cols + 1) + j;
                p[k] = new double[] {at.x, at.y, at.z};
                a[k] = alpha * edge * soft;
            }
        }
        for (int i = 0; i < rows; i++)
            for (int j = 0; j < cols; j++) {
                int k0 = i * (cols + 1) + j, k1 = k0 + 1, k2 = k0 + cols + 2, k3 = k0 + cols + 1;
                c.v(p[k0][0], p[k0][1], p[k0][2], col, a[k0]); c.v(p[k1][0], p[k1][1], p[k1][2], col, a[k1]); c.v(p[k2][0], p[k2][1], p[k2][2], col, a[k2]);
                c.v(p[k0][0], p[k0][1], p[k0][2], col, a[k0]); c.v(p[k2][0], p[k2][1], p[k2][2], col, a[k2]); c.v(p[k3][0], p[k3][1], p[k3][2], col, a[k3]);
            }
    }

    /** A ring drawn on a sphere's surface, {@code spread} radians round the point {@code normal} faces. */
    private static void surfaceRing(Canvas c, Vec3 centre, float radius, Vec3 normal, float spread, float width, float[] col, float alpha) {
        Vec3 u = normal.cross(UP).normalize(), v = normal.cross(u);
        int steps = 48;
        Vec3[] ring = new Vec3[steps + 1];
        for (int i = 0; i <= steps; i++) {
            float th = TWO_PI * i / steps;
            Vec3 dir = normal.scale(cos(spread)).add(u.scale(sin(spread) * cos(th))).add(v.scale(sin(spread) * sin(th)));
            ring[i] = centre.add(dir.scale(radius));
        }
        c.ribbon(ring, width, col, alpha, alpha);
    }

    /** Smooth value noise in 0..1: the sun's cells, Earth's land, clouds and cities. */
    static float noise(float x, float y, float z) {
        int ix = Mth.floor(x), iy = Mth.floor(y), iz = Mth.floor(z);
        float fx = x - ix, fy = y - iy, fz = z - iz;
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy); fz = fz * fz * (3 - 2 * fz);
        float x00 = Mth.lerp(fx, lattice(ix, iy, iz), lattice(ix + 1, iy, iz)), x10 = Mth.lerp(fx, lattice(ix, iy + 1, iz), lattice(ix + 1, iy + 1, iz));
        float x01 = Mth.lerp(fx, lattice(ix, iy, iz + 1), lattice(ix + 1, iy, iz + 1)), x11 = Mth.lerp(fx, lattice(ix, iy + 1, iz + 1), lattice(ix + 1, iy + 1, iz + 1));
        return Mth.lerp(fz, Mth.lerp(fy, x00, x10), Mth.lerp(fy, x01, x11));
    }

    /** {@link #noise} in octaves, each twice as fine and half as strong. */
    static float fbm(float x, float y, float z, int octaves) {
        float sum = 0, amp = 1, norm = 0;
        for (int i = 0; i < octaves; i++) {
            sum += amp * noise(x, y, z);
            norm += amp;
            x = x * 2.03F + 17; y = y * 2.03F - 5; z = z * 2.03F + 9;
            amp *= .5F;
        }
        return sum / norm;
    }

    private static float lattice(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535F;
    }
}
